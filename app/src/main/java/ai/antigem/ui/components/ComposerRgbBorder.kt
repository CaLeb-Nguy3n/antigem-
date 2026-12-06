package ai.antigem.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.SweepGradient
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ai.antigem.theme.ClaudeTerracotta
import ai.antigem.theme.isAppInDarkTheme

/**
 * Live visual state of the agent driving the Apple Intelligence–inspired RGB border glow
 * around [ChatInputBar].
 */
@Immutable
enum class ComposerAgentState {
    IDLE,
    THINKING,
    STREAMING,
    WAITING_APPROVAL,
    ERROR_DISCONNECTED
}

/**
 * Pure priority resolver from live chat/agent flags to [ComposerAgentState].
 * Priority: waiting approval > disconnected error > active streaming/tool execution > thinking/planning > idle.
 */
internal fun resolveComposerAgentState(
    hasPendingApproval: Boolean,
    isDisconnected: Boolean,
    isStreamingTextOrTools: Boolean,
    isThinking: Boolean,
    isRunning: Boolean
): ComposerAgentState = when {
    hasPendingApproval -> ComposerAgentState.WAITING_APPROVAL
    isDisconnected -> ComposerAgentState.ERROR_DISCONNECTED
    isThinking && !isStreamingTextOrTools -> ComposerAgentState.THINKING
    isStreamingTextOrTools || isRunning -> ComposerAgentState.STREAMING
    else -> ComposerAgentState.IDLE
}

/**
 * Convenience resolver for [ChatScreen] from live messages + flags without adding lambda captures.
 */
fun resolveComposerAgentStateFromMessages(
    hasPendingApproval: Boolean,
    isDisconnected: Boolean,
    isRunning: Boolean,
    lastMessage: ai.antigem.domain.model.ChatMessage?
): ComposerAgentState {
    val assistantStreaming = lastMessage != null &&
        lastMessage.role == ai.antigem.domain.model.MessageRole.ASSISTANT &&
        lastMessage.isStreaming
    val isStreamingTextOrTools = assistantStreaming &&
        (lastMessage!!.content.isNotBlank() || lastMessage.toolCalls.isNotEmpty())
    val isThinking = assistantStreaming && !lastMessage!!.thoughtText.isNullOrBlank() && !isStreamingTextOrTools
    return resolveComposerAgentState(
        hasPendingApproval = hasPendingApproval,
        isDisconnected = isDisconnected,
        isStreamingTextOrTools = isStreamingTextOrTools,
        isThinking = isThinking,
        isRunning = isRunning
    )
}

internal fun shouldAnimateRgbBorder(
    state: ComposerAgentState,
    reducedMotion: Boolean
): Boolean = !reducedMotion && state != ComposerAgentState.IDLE

internal fun rgbBorderColorsFor(
    state: ComposerAgentState,
    isDark: Boolean
): List<Color> = when (state) {
    ComposerAgentState.IDLE -> if (isDark) {
        listOf(
            Color.White.copy(alpha = 0.28f),
            ClaudeTerracotta.copy(alpha = 0.45f),
            Color.White.copy(alpha = 0.22f),
            Color.White.copy(alpha = 0.28f)
        )
    } else {
        listOf(
            ClaudeTerracotta.copy(alpha = 0.35f),
            Color(0xFF6366F1).copy(alpha = 0.26f),
            ClaudeTerracotta.copy(alpha = 0.35f)
        )
    }
    ComposerAgentState.THINKING -> listOf(
        Color(0xFF9B72F8), // Violet
        Color(0xFF5B7CFA), // Indigo
        Color(0xFF38BDF8), // Cyan
        Color(0xFF818CF8), // Periwinkle
        Color(0xFF9B72F8)
    )
    ComposerAgentState.STREAMING -> listOf(
        Color(0xFF38BDF8), // Sky Cyan
        Color(0xFF6366F1), // Indigo
        Color(0xFFD946EF), // Magenta
        Color(0xFFF97316), // Coral Orange
        Color(0xFFFBBF24), // Warm Amber
        Color(0xFF38BDF8)
    )
    ComposerAgentState.WAITING_APPROVAL -> listOf(
        Color(0xFFF59E0B), // Amber
        Color(0xFFFB923C), // Warm Orange
        Color(0xFFFDE047), // Soft Gold
        Color(0xFFF59E0B)
    )
    ComposerAgentState.ERROR_DISCONNECTED -> listOf(
        Color(0xFFEF4444), // Crimson
        Color(0xFFF87171), // Soft Rose
        Color(0xFFDC2626), // Deep Red
        Color(0xFFEF4444)
    )
}

/**
 * Draw-phase isolated Apple Intelligence RGB / reactive glowing border.
 *
 * Performance contract:
 * - Zero infinite animations when [state] is [ComposerAgentState.IDLE] or [reducedMotion] is true.
 * - Animated angle & pulse [State] values are read exclusively inside [drawWithCache]'s
 *   `onDrawWithContent`, rotating a cached [SweepGradient] with a reusable [Matrix] — zero per-frame
 *   allocations and zero recompositions of the TextField or chat list.
 */
@Composable
fun Modifier.agentReactiveRgbBorder(
    state: ComposerAgentState,
    isFocused: Boolean,
    shape: Shape = RoundedCornerShape(24.dp),
    reducedMotion: Boolean = false,
    strokeWidth: Dp = 1.75.dp
): Modifier {
    if (state == ComposerAgentState.IDLE && !isFocused) return this

    val isDark = isAppInDarkTheme()
    val colors = rgbBorderColorsFor(state, isDark)
    val animate = shouldAnimateRgbBorder(state, reducedMotion)

    val angleState: State<Float>?
    val pulseState: State<Float>?

    if (animate) {
        val transition = rememberInfiniteTransition(label = "composer_rgb_border")
        val sweepDurationMs = when (state) {
            ComposerAgentState.STREAMING -> 2600
            ComposerAgentState.THINKING -> 4200
            ComposerAgentState.WAITING_APPROVAL -> 3600
            ComposerAgentState.ERROR_DISCONNECTED -> 4400
            ComposerAgentState.IDLE -> 4000
        }
        angleState = transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = sweepDurationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rgb_sweep_angle"
        )
        val pulseDurationMs = when (state) {
            ComposerAgentState.WAITING_APPROVAL -> 1500
            ComposerAgentState.ERROR_DISCONNECTED -> 1700
            ComposerAgentState.THINKING -> 2000
            else -> 1800
        }
        val minPulse = when (state) {
            ComposerAgentState.STREAMING -> 0.78f
            ComposerAgentState.THINKING -> 0.52f
            ComposerAgentState.WAITING_APPROVAL -> 0.45f
            ComposerAgentState.ERROR_DISCONNECTED -> 0.42f
            ComposerAgentState.IDLE -> 1f
        }
        pulseState = transition.animateFloat(
            initialValue = minPulse,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = pulseDurationMs, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "rgb_pulse"
        )
    } else {
        angleState = null
        pulseState = null
    }

    return this.drawWithCache {
        val colorInts = IntArray(colors.size) { colors[it].toArgb() }
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val shader = SweepGradient(cx, cy, colorInts, null)
        val matrix = Matrix()
        val outline = shape.createOutline(size, layoutDirection, this)
        val androidPath = Path().apply { addOutline(outline) }.asAndroidPath()

        val baseStrokePx = when (state) {
            ComposerAgentState.STREAMING -> (strokeWidth + 0.35.dp).toPx()
            ComposerAgentState.IDLE -> 1.25.dp.toPx()
            else -> strokeWidth.toPx()
        }
        val glowStrokePx = when (state) {
            ComposerAgentState.STREAMING -> 6.5.dp.toPx()
            ComposerAgentState.THINKING, ComposerAgentState.WAITING_APPROVAL -> 5.dp.toPx()
            ComposerAgentState.ERROR_DISCONNECTED -> 4.5.dp.toPx()
            ComposerAgentState.IDLE -> 3.dp.toPx()
        }

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = baseStrokePx
            this.shader = shader
        }
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = glowStrokePx
            this.shader = shader
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                maskFilter = BlurMaskFilter(glowStrokePx * 0.9f, BlurMaskFilter.Blur.NORMAL)
            }
        }
        val maxGlowAlpha = when (state) {
            ComposerAgentState.STREAMING -> if (isDark) 0.44f else 0.30f
            ComposerAgentState.THINKING -> if (isDark) 0.34f else 0.24f
            ComposerAgentState.WAITING_APPROVAL -> if (isDark) 0.38f else 0.26f
            ComposerAgentState.ERROR_DISCONNECTED -> if (isDark) 0.32f else 0.22f
            ComposerAgentState.IDLE -> if (isDark) 0.16f else 0.12f
        }
        val maxStrokeAlpha = when (state) {
            ComposerAgentState.IDLE -> if (isDark) 0.72f else 0.65f
            else -> if (isDark) 0.96f else 0.88f
        }

        onDrawWithContent {
            drawContent()
            val angle = angleState?.value ?: 35f
            val pulse = pulseState?.value ?: 1f
            matrix.setRotate(angle, cx, cy)
            shader.setLocalMatrix(matrix)

            glowPaint.alpha = ((maxGlowAlpha * pulse) * 255f).toInt().coerceIn(0, 255)
            strokePaint.alpha = ((maxStrokeAlpha * (0.72f + 0.28f * pulse)) * 255f).toInt().coerceIn(0, 255)

            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawPath(androidPath, glowPaint)
                canvas.nativeCanvas.drawPath(androidPath, strokePaint)
            }
        }
    }
}
