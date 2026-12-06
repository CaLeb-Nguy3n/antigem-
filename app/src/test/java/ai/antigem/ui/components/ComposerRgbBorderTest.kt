package ai.antigem.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposerRgbBorderTest {

    @Test
    fun resolveComposerAgentState_respectsPriorityOrder() {
        assertEquals(
            ComposerAgentState.WAITING_APPROVAL,
            resolveComposerAgentState(
                hasPendingApproval = true,
                isDisconnected = true,
                isStreamingTextOrTools = true,
                isThinking = true,
                isRunning = true
            )
        )
        assertEquals(
            ComposerAgentState.ERROR_DISCONNECTED,
            resolveComposerAgentState(
                hasPendingApproval = false,
                isDisconnected = true,
                isStreamingTextOrTools = true,
                isThinking = false,
                isRunning = true
            )
        )
        assertEquals(
            ComposerAgentState.THINKING,
            resolveComposerAgentState(
                hasPendingApproval = false,
                isDisconnected = false,
                isStreamingTextOrTools = false,
                isThinking = true,
                isRunning = true
            )
        )
        assertEquals(
            ComposerAgentState.STREAMING,
            resolveComposerAgentState(
                hasPendingApproval = false,
                isDisconnected = false,
                isStreamingTextOrTools = true,
                isThinking = true,
                isRunning = true
            )
        )
        assertEquals(
            ComposerAgentState.IDLE,
            resolveComposerAgentState(
                hasPendingApproval = false,
                isDisconnected = false,
                isStreamingTextOrTools = false,
                isThinking = false,
                isRunning = false
            )
        )
    }

    @Test
    fun shouldAnimateRgbBorder_disablesOnIdleAndReducedMotion() {
        assertFalse(shouldAnimateRgbBorder(ComposerAgentState.IDLE, reducedMotion = false))
        assertFalse(shouldAnimateRgbBorder(ComposerAgentState.STREAMING, reducedMotion = true))
        assertFalse(shouldAnimateRgbBorder(ComposerAgentState.THINKING, reducedMotion = true))
        assertTrue(shouldAnimateRgbBorder(ComposerAgentState.STREAMING, reducedMotion = false))
        assertTrue(shouldAnimateRgbBorder(ComposerAgentState.THINKING, reducedMotion = false))
        assertTrue(shouldAnimateRgbBorder(ComposerAgentState.WAITING_APPROVAL, reducedMotion = false))
        assertTrue(shouldAnimateRgbBorder(ComposerAgentState.ERROR_DISCONNECTED, reducedMotion = false))
    }

    @Test
    fun rgbBorderColors_provideMultiStopGradientForEveryState() {
        for (state in ComposerAgentState.entries) {
            assertTrue("Dark palette for $state needs >= 3 stops", rgbBorderColorsFor(state, isDark = true).size >= 3)
            assertTrue("Light palette for $state needs >= 3 stops", rgbBorderColorsFor(state, isDark = false).size >= 3)
        }
    }
}
