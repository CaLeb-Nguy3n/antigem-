package ai.antigem

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import ai.antigem.ui.chat.ChatScreen
import ai.antigem.ui.chat.ChatViewModel
import ai.antigem.ui.components.LiquidGlassMotion

/**
 * Shared lightweight screen enter/exit transitions (fade + subtle slide/scale) respecting Reduce Motion.
 * Persistent screens in [MainActivity] (Chat, IDE, Terminal, Browser, ...) use GPU-only
 * [ai.antigem.ui.components.persistentScreenTransition] so WebViews and Termux sessions stay alive.
 */
object AppScreenTransitions {
    fun enter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            fadeIn(LiquidGlassMotion.screenSpec(true))
        } else {
            fadeIn(LiquidGlassMotion.screenSpec(false)) +
                slideInHorizontally(LiquidGlassMotion.panelSpec(false)) { it / 28 } +
                scaleIn(initialScale = 0.986f, animationSpec = LiquidGlassMotion.screenSpec(false))
        }

    fun exit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            fadeOut(LiquidGlassMotion.screenSpec(true))
        } else {
            fadeOut(LiquidGlassMotion.screenSpec(false)) +
                slideOutHorizontally(LiquidGlassMotion.panelSpec(false)) { it / 28 } +
                scaleOut(targetScale = 0.986f, animationSpec = LiquidGlassMotion.screenSpec(false))
        }
}

@Composable
fun MainNavigation(viewModel: ChatViewModel? = null) {
    if (viewModel != null) {
        ChatScreen(viewModel = viewModel)
    } else {
        ChatScreen()
    }
}
