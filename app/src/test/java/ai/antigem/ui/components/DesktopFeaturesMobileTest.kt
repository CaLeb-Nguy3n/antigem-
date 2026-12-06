package ai.antigem.ui.components

import ai.antigem.data.remote.SlashCommandItem
import ai.antigem.data.remote.SlashCommandsCache
import ai.antigem.ui.chat.AgentTimelinePhase
import ai.antigem.ui.chat.isVerificationCommand
import ai.antigem.ui.chat.resolveAgentTimelinePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopFeaturesMobileTest {

    @Test
    fun extractInlineContextMentions_extractsUniqueFileAndFolderTokens() {
        val text = "Refactor @app/src/Main.kt and @README.md (ignore foo@example.com and dup @app/src/Main.kt)"
        val mentions = extractInlineContextMentions(text)
        assertEquals(listOf("app/src/Main.kt", "README.md"), mentions)
    }

    @Test
    fun removeInlineContextMention_removesSelectedTokenCleanly() {
        val updated = removeInlineContextMention("Check @app/src/Main.kt and @README.md please", "app/src/Main.kt")
        assertEquals("Check and @README.md please", updated)
    }

    @Test
    fun mergeDesktopSlashCommands_addsMissingDesktopCommandsWithoutDuplicatingHubOnes() {
        val hubCompact = SlashCommandItem("compact", "/compact", "Hub compact", "command")
        val merged = SlashCommandsCache.mergeDesktopSlashCommands(listOf(hubCompact))
        val compactMatches = merged.filter { it.name.equals("compact", ignoreCase = true) }
        assertEquals("Hub /compact must not be duplicated", 1, compactMatches.size)
        assertEquals("Hub definition should win", "Hub compact", compactMatches.first().description)

        val names = merged.map { it.name.lowercase() }.toSet()
        assertTrue(names.containsAll(listOf("plan", "boost", "goal", "grill-me", "teamwork", "compact", "schedule", "learn")))
    }

    @Test
    fun computeUnifiedDiffStats_countsAddedAndRemovedExcludingHeaders() {
        val diff = """
            --- a/App.kt
            +++ b/App.kt
            @@ -1,3 +1,4 @@
             val a = 1
            -val b = 2
            +val b = 3
            +val c = 4
        """.trimIndent()
        assertEquals(2 to 1, computeUnifiedDiffStats(diff))
        assertNull(computeUnifiedDiffStats("Edited App.kt successfully"))
    }

    @Test
    fun agentTimelinePhase_progressesFromThinkingToToolsToVerificationToDone() {
        assertTrue(isVerificationCommand("./gradlew :app:testDebugUnitTest"))
        assertTrue(isVerificationCommand("go test ./pkg/..."))
        assertFalse(isVerificationCommand("ls -la"))

        assertEquals(
            AgentTimelinePhase.THINKING,
            resolveAgentTimelinePhase(live = true, thinking = true, runningTools = 0, hasTools = false, hasVerification = false)
        )
        assertEquals(
            AgentTimelinePhase.TOOL_CALLS,
            resolveAgentTimelinePhase(live = true, thinking = false, runningTools = 1, hasTools = true, hasVerification = false)
        )
        assertEquals(
            AgentTimelinePhase.VERIFICATION,
            resolveAgentTimelinePhase(live = true, thinking = false, runningTools = 1, hasTools = true, hasVerification = true)
        )
        assertEquals(
            AgentTimelinePhase.DONE,
            resolveAgentTimelinePhase(live = false, thinking = false, runningTools = 0, hasTools = true, hasVerification = true)
        )
    }
}
