package ai.antigem.ui.components

import android.content.Context
import android.database.ContentObserver
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import ai.antigem.theme.AppColors
import ai.antigem.theme.hasThemeWallpaper
import ai.antigem.theme.isAppInDarkTheme
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.max
import kotlin.math.min

/**
 * Shared backdrop [HazeState] provided by screen/app containers so glass chrome (TopAppBar,
 * ChatInputBar, approval sheets, floating switcher) blurs the live scrolling content behind it.
 */
val LocalHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Shared spring presets for intentional 60-120fps motion.
 * All callers pass [reducedMotion] to downgrade gracefully to [snap].
 */
object LiquidGlassMotion {
    fun <T> panelSpec(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = 0.84f, stiffness = 500f)

    fun <T> pillSpec(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 620f)

    fun screenSpec(reducedMotion: Boolean): FiniteAnimationSpec<Float> =
        if (reducedMotion) snap() else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 520f)

    fun sizeSpec(reducedMotion: Boolean): FiniteAnimationSpec<IntSize> =
        if (reducedMotion) snap() else spring(dampingRatio = 0.84f, stiffness = 520f)
}

/**
 * Single app-wide observer for Android's "Remove animations" setting (ANIMATOR_DURATION_SCALE == 0).
 * Avoids registering per-item ContentObservers inside LazyColumn rows (e.g. StepGroupPill) or chips.
 */
private object ReducedMotionTracker {
    @Volatile
    private var registered = false
    var enabled by mutableStateOf(false)
        private set

    fun observe(context: Context): Boolean {
        if (!registered) {
            synchronized(this) {
                if (!registered) {
                    val appContext = context.applicationContext ?: context
                    enabled = isAnimatorScaleZero(appContext)
                    try {
                        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
                        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                            override fun onChange(selfChange: Boolean) {
                                enabled = isAnimatorScaleZero(appContext)
                            }
                        }
                        appContext.contentResolver.registerContentObserver(uri, false, observer)
                    } catch (_: Throwable) {
                        // Restricted environments / preview
                    }
                    registered = true
                }
            }
        }
        return enabled
    }
}

/**
 * True when Android's system "Remove animations" / animator scale = 0 accessibility setting is active.
 * Backed by one process-wide observer so calling it in chips or LazyColumn items is O(1) with zero allocation.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return ReducedMotionTracker.observe(context)
}

internal fun isAnimatorScaleZero(context: Context): Boolean = try {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) <= 0f
} catch (_: Throwable) {
    false
}

/**
 * Tiered glass opacity floor that guarantees crisp text readability (WCAG AA) over both plain surfaces
 * and active chat wallpapers while keeping the translucent Liquid Glass look.
 */
internal fun liquidGlassBaseAlpha(
    isDark: Boolean,
    hasWallpaper: Boolean,
    apiLevel: Int = Build.VERSION.SDK_INT
): Float {
    val base = when {
        apiLevel >= Build.VERSION_CODES.TIRAMISU -> if (isDark) 0.82f else 0.86f
        apiLevel >= Build.VERSION_CODES.S -> if (isDark) 0.84f else 0.88f
        else -> if (isDark) 0.91f else 0.94f
    }
    return if (hasWallpaper) (base + 0.06f).coerceAtMost(0.96f) else base
}

/**
 * Translucent tint alpha used over a real live backdrop blur (Haze on API 32+), allowing scrolled
 * messages and wallpaper to bleed visibly through the frosted glass while preserving contrast.
 */
internal fun liquidGlassBackdropTintAlpha(
    isDark: Boolean,
    hasWallpaper: Boolean,
    hasRealBlur: Boolean,
    apiLevel: Int = Build.VERSION.SDK_INT
): Float {
    if (!hasRealBlur) return liquidGlassBaseAlpha(isDark, hasWallpaper, apiLevel)
    val base = if (isDark) 0.56f else 0.64f
    return if (hasWallpaper) (base + 0.06f).coerceAtMost(0.76f) else base
}

/**
 * WCAG 2.1 contrast ratio between [foreground] and opaque [background].
 */
internal fun wcagContrastRatio(foreground: Color, background: Color): Float {
    val l1 = foreground.luminance()
    val l2 = background.luminance()
    val bright = max(l1, l2)
    val dark = min(l1, l2)
    return (bright + 0.05f) / (dark + 0.05f)
}

/**
 * Ensures the effective glass fill keeps at least [minContrast] against [contentColor] when composited over
 * [backdropColor], raising opacity only if a very bright/dark custom theme would otherwise lose contrast.
 */
internal fun ensureGlassContrastAlpha(
    baseTint: Color,
    desiredAlpha: Float,
    contentColor: Color,
    backdropColor: Color,
    minContrast: Float = 4.5f
): Float {
    var alpha = desiredAlpha.coerceIn(0.6f, 0.98f)
    val effective = baseTint.copy(alpha = alpha).compositeOver(backdropColor)
    if (wcagContrastRatio(contentColor, effective) >= minContrast) return alpha
    val opaque = baseTint.copy(alpha = 1f)
    if (wcagContrastRatio(contentColor, opaque) < minContrast) return alpha
    // Step up gently until legible or capped
    while (alpha < 0.98f) {
        alpha = (alpha + 0.04f).coerceAtMost(0.98f)
        if (wcagContrastRatio(contentColor, baseTint.copy(alpha = alpha).compositeOver(backdropColor)) >= minContrast) {
            return alpha
        }
    }
    return alpha
}

@Immutable
data class LiquidGlassColors(
    val fill: Color,
    val specularTop: Color,
    val specularBottom: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val accentGlow: Color
)

@Composable
fun rememberLiquidGlassColors(
    tint: Color = AppColors.card,
    accentColor: Color = Color.Unspecified,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
): LiquidGlassColors {
    val isDark = isAppInDarkTheme()
    val wallpaper = hasThemeWallpaper()
    val backdrop = MaterialTheme.colorScheme.background
    val onSurface = MaterialTheme.colorScheme.onSurface
    return remember(tint, accentColor, contentColor, isDark, wallpaper, backdrop, onSurface) {
        val rawAlpha = liquidGlassBaseAlpha(isDark = isDark, hasWallpaper = wallpaper)
        val safeAlpha = ensureGlassContrastAlpha(
            baseTint = tint,
            desiredAlpha = rawAlpha,
            contentColor = contentColor,
            backdropColor = backdrop
        )
        val hasAccent = accentColor != Color.Unspecified
        val fillBase = if (hasAccent) {
            accentColor.copy(alpha = if (isDark) 0.08f else 0.06f).compositeOver(tint)
        } else {
            tint
        }
        val specularTop = if (isDark) {
            Color.White.copy(alpha = 0.11f)
        } else {
            Color.White.copy(alpha = 0.42f)
        }
        val specularBottom = if (isDark) {
            Color.Black.copy(alpha = 0.10f)
        } else {
            onSurface.copy(alpha = 0.03f)
        }
        val borderTop = when {
            hasAccent && isDark -> accentColor.copy(alpha = 0.46f).compositeOver(Color.White.copy(alpha = 0.18f))
            hasAccent -> accentColor.copy(alpha = 0.42f)
            isDark -> Color.White.copy(alpha = 0.20f)
            else -> Color.White.copy(alpha = 0.72f)
        }
        val borderBottom = when {
            hasAccent -> accentColor.copy(alpha = if (isDark) 0.16f else 0.18f)
            isDark -> Color.White.copy(alpha = 0.05f)
            else -> onSurface.copy(alpha = 0.14f)
        }
        LiquidGlassColors(
            fill = fillBase.copy(alpha = safeAlpha),
            specularTop = specularTop,
            specularBottom = specularBottom,
            borderTop = borderTop,
            borderBottom = borderBottom,
            accentGlow = if (hasAccent) accentColor.copy(alpha = if (isDark) 0.18f else 0.12f) else Color.Transparent
        )
    }
}

/**
 * Apple-style Liquid Glass surface with real live backdrop blur (via Haze when [hazeState] is
 * provided), specular top sheen, crisp 1dp refractive hairline rim, and zero-crash API 24-30 fallback:
 * - API 32+ with [hazeState]: real live backdrop blur (`hazeEffect` + optional [HazeProgressive]) +
 *   frosted translucent tint + specular edge sheen so messages & wallpaper blur behind chrome.
 * - Without [hazeState] on API 33+: cached AGSL RuntimeShader specular rim & frosted surface.
 * - API 24-31 fallback: high-contrast translucent scrim + top sheen + 1dp hairline border.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    tint: Color = AppColors.card,
    contentColor: Color = contentColorFor(tint).takeIf { it != Color.Unspecified } ?: MaterialTheme.colorScheme.onSurface,
    accentColor: Color = Color.Unspecified,
    borderWidth: Dp = 1.dp,
    shadowElevation: Dp = 0.dp,
    hazeState: HazeState? = LocalHazeState.current,
    blurRadius: Dp = 24.dp,
    progressive: HazeProgressive? = null,
    useBackdropBlur: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = isAppInDarkTheme()
    val hasWallpaper = hasThemeWallpaper()
    val screenBg = MaterialTheme.colorScheme.background
    val colors = rememberLiquidGlassColors(tint = tint, accentColor = accentColor, contentColor = contentColor)
    val shadowModifier = remember(shadowElevation, shape) {
        if (shadowElevation > 0.dp) Modifier.shadow(elevation = shadowElevation, shape = shape, clip = false)
        else Modifier
    }
    val useHaze = useBackdropBlur && hazeState != null
    val hazeStyle = remember(colors, isDark, hasWallpaper, screenBg, blurRadius, useHaze) {
        if (!useHaze) {
            HazeStyle.Unspecified
        } else {
            val blurTintAlpha = liquidGlassBackdropTintAlpha(
                isDark = isDark,
                hasWallpaper = hasWallpaper,
                hasRealBlur = true
            )
            HazeStyle(
                backgroundColor = screenBg,
                tint = HazeTint(colors.fill.copy(alpha = blurTintAlpha)),
                blurRadius = blurRadius,
                noiseFactor = if (isDark) 0.05f else 0.03f,
                fallbackTint = HazeTint(colors.fill)
            )
        }
    }
    // Cached per inputs so content recompositions never re-run drawWithCache or re-allocate shaders.
    val glassLayerModifier = remember(shape, colors, borderWidth, useHaze, hazeState, hazeStyle, progressive) {
        if (useHaze && hazeState != null) {
            Modifier
                .hazeEffect(state = hazeState, style = hazeStyle) {
                    if (progressive != null) {
                        this.progressive = progressive
                    }
                }
                .liquidGlassSpecularSheen(colors = colors)
                .liquidGlassHairlineBorder(shape = shape, colors = colors, borderWidth = borderWidth)
        } else {
            Modifier
                .liquidGlassHairlineBorder(shape = shape, colors = colors, borderWidth = borderWidth)
                .liquidGlassBackdrop(shape = shape, colors = colors)
        }
    }

    Box(
        modifier = modifier
            .then(shadowModifier)
            .clip(shape)
    ) {
        // Dedicated glass backdrop layer: blur/shader never touches foreground text or icons,
        // and the 1dp specular hairline border stays razor-sharp on all API levels.
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(glassLayerModifier)
        )
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

private fun Modifier.liquidGlassSpecularSheen(
    colors: LiquidGlassColors
): Modifier = this.drawWithCache {
    val sheenBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to colors.specularTop.copy(alpha = colors.specularTop.alpha * 0.75f),
            0.38f to Color.Transparent,
            1.0f to colors.accentGlow.copy(alpha = colors.accentGlow.alpha * 0.45f)
        )
    )
    onDrawBehind {
        drawRect(brush = sheenBrush)
    }
}

private fun Modifier.liquidGlassBackdrop(
    shape: Shape,
    colors: LiquidGlassColors
): Modifier = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
        this.then(LiquidGlassAgsl.modifier(shape, colors))
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
        this.then(LiquidGlassBlur.modifier(shape, colors))
    else ->
        this.then(liquidGlassFallbackModifier(colors))
}

private fun Modifier.liquidGlassHairlineBorder(
    shape: Shape,
    colors: LiquidGlassColors,
    borderWidth: Dp
): Modifier = if (borderWidth <= 0.dp) {
    this
} else {
    this.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val strokePx = borderWidth.toPx()
        val borderBrush = Brush.linearGradient(
            colors = listOf(colors.borderTop, colors.borderBottom),
            start = Offset.Zero,
            end = Offset(size.width * 0.35f, size.height)
        )
        onDrawWithContent {
            drawContent()
            drawOutline(
                outline = outline,
                brush = borderBrush,
                style = Stroke(width = strokePx)
            )
        }
    }
}

/**
 * API 33+ AGSL RuntimeShader backdrop:
 * Allocated once per cached draw pass (size/color change only), never per frame.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object LiquidGlassAgsl {
    private const val SHADER_SRC = """
        uniform float2 uSize;
        uniform float uRadius;
        uniform half4 uFill;
        uniform half4 uSpecTop;
        uniform half4 uSpecBottom;
        uniform half4 uAccent;

        float sdRoundRect(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + float2(r);
            return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
        }

        half4 main(float2 fragCoord) {
            float2 halfSize = max(uSize * 0.5, float2(1.0));
            float2 p = fragCoord - halfSize;
            float r = clamp(uRadius, 1.0, min(halfSize.x, halfSize.y));
            float2 uv = fragCoord / max(uSize, float2(1.0));

            // Distance inward from the glass edge for subtle optical Fresnel refraction rim
            float dist = sdRoundRect(p, halfSize, r);
            float edgeBand = exp(dist * 0.24) * step(dist, 0.5);

            // Top-left directional specular light + delicate diagonal caustic sheen
            float topLight = smoothstep(0.65, 0.0, uv.y);
            float diagSheen = smoothstep(0.85, 0.0, abs((uv.x * 0.55 + uv.y * 0.85) - 0.28)) * 0.28;
            float rimLight = edgeBand * (0.45 + 0.55 * smoothstep(0.9, 0.0, uv.y));

            half4 col = uFill;
            // Subtle vertical body refraction gradient
            col.rgb = mix(col.rgb, col.rgb + uSpecTop.rgb * uSpecTop.a, half(topLight * 0.55 + diagSheen));
            col.rgb = mix(col.rgb, col.rgb - uSpecBottom.rgb * uSpecBottom.a, half(uv.y * 0.35));
            // Specular edge caustic highlight + optional accent glow near rim
            col.rgb += uSpecTop.rgb * half(rimLight * uSpecTop.a * 1.15);
            col.rgb = mix(col.rgb, uAccent.rgb, half(edgeBand * uAccent.a * 0.65));
            return col;
        }
    """

    fun modifier(shape: Shape, colors: LiquidGlassColors): Modifier =
        Modifier
            .graphicsLayer {
                clip = true
                this.shape = shape
            }
            .drawWithCache {
                val radiusPx = resolveCornerRadiusPx(shape, size, layoutDirection, this)
                val shader = runCatching {
                    RuntimeShader(SHADER_SRC).apply {
                        setFloatUniform("uSize", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                        setFloatUniform("uRadius", radiusPx)
                        setFloatUniform("uFill", colors.fill.red, colors.fill.green, colors.fill.blue, colors.fill.alpha)
                        setFloatUniform("uSpecTop", colors.specularTop.red, colors.specularTop.green, colors.specularTop.blue, colors.specularTop.alpha)
                        setFloatUniform("uSpecBottom", colors.specularBottom.red, colors.specularBottom.green, colors.specularBottom.blue, colors.specularBottom.alpha)
                        setFloatUniform("uAccent", colors.accentGlow.red, colors.accentGlow.green, colors.accentGlow.blue, colors.accentGlow.alpha)
                    }
                }.getOrNull()
                val brush = shader?.let { ShaderBrush(it) }
                val fallbackBrush = Brush.verticalGradient(listOf(colors.fill, colors.fill))
                onDrawBehind {
                    drawRect(brush = brush ?: fallbackBrush)
                }
            }
}

/**
 * API 31-32 RenderEffect soft blur on the glass backdrop layer; hairline border draws crisp outside the blur.
 */
@RequiresApi(Build.VERSION_CODES.S)
private object LiquidGlassBlur {
    fun modifier(shape: Shape, colors: LiquidGlassColors): Modifier =
        Modifier
            .graphicsLayer {
                clip = true
                this.shape = shape
                val blurPx = 10.dp.toPx()
                renderEffect = RenderEffect
                    .createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                    .asComposeRenderEffect()
            }
            .drawWithCache {
                val fillBrush = Brush.linearGradient(
                    colors = listOf(
                        colors.specularTop.compositeOver(colors.fill),
                        colors.fill,
                        colors.accentGlow.compositeOver(colors.fill)
                    ),
                    start = Offset.Zero,
                    end = Offset(size.width * 0.4f, size.height)
                )
                onDrawBehind {
                    drawRect(brush = fillBrush)
                }
            }
}

/**
 * API 24-30 zero-crash translucent fallback with top sheen; hairline border draws on top.
 */
private fun liquidGlassFallbackModifier(
    colors: LiquidGlassColors
): Modifier = Modifier.drawWithCache {
    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            colors.specularTop.compositeOver(colors.fill),
            colors.fill
        )
    )
    onDrawBehind {
        drawRect(brush = fillBrush)
    }
}

private fun resolveCornerRadiusPx(
    shape: Shape,
    size: androidx.compose.ui.geometry.Size,
    layoutDirection: androidx.compose.ui.unit.LayoutDirection,
    density: androidx.compose.ui.unit.Density
): Float = when (val outline = shape.createOutline(size, layoutDirection, density)) {
    is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x.coerceAtLeast(1f)
    is Outline.Rectangle -> 1f
    else -> (min(size.width, size.height) * 0.5f).coerceAtLeast(1f)
}

/**
 * Tactile spring scale feedback read exclusively inside [graphicsLayer] (draw phase) so pressing a pill
 * or control button runs at 120fps without recomposing its subtree.
 */
@Composable
fun Modifier.pressSpringScale(
    interactionSource: InteractionSource,
    reducedMotion: Boolean = false,
    pressedScale: Float = 0.955f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState: State<Float> = animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) pressedScale else 1f,
        animationSpec = LiquidGlassMotion.pillSpec(reducedMotion),
        label = "press_spring_scale"
    )
    return this.graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
    }
}

/**
 * Smooth GPU-only screen transition for persistent screens (Chat, IDE, Terminal, Browser, Notes, Files, ...).
 * Preserves WebViews, Termux sessions, and IDE tabs without unmounting: while settled hidden ([progress] <= 0.001)
 * it parks the screen offscreen at ±20000px exactly like before; during switching it interpolates fade + subtle
 * slide/scale purely in [graphicsLayer] with zero recomposition of screen children.
 */
@Composable
fun Modifier.persistentScreenTransition(
    visible: Boolean,
    offscreenSign: Float = 1f,
    reducedMotion: Boolean = false
): Modifier {
    val slidePx = with(LocalDensity.current) { 14.dp.toPx() }
    val progressState: State<Float> = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = LiquidGlassMotion.screenSpec(reducedMotion),
        label = "screen_transition"
    )
    return this.graphicsLayer {
        val p = progressState.value
        if (p <= 0.001f) {
            alpha = 0f
            translationX = offscreenSign * 20000f
            scaleX = 1f
            scaleY = 1f
        } else if (p >= 0.999f) {
            alpha = 1f
            translationX = 0f
            scaleX = 1f
            scaleY = 1f
        } else {
            alpha = p
            translationX = offscreenSign * (1f - p) * slidePx
            val s = 0.986f + 0.014f * p
            scaleX = s
            scaleY = s
        }
    }
}
