package ai.antigem.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalServerDiagnosticsTest {

    @Test
    fun relocateHelperScriptContent_rewritesAntigemPathsForAntidev() {
        val raw = "#!/data/data/ai.antigem/files/usr/bin/sh\nHOME=/data/user/0/ai.antigem/files/home\n"
        val relocated = LocalServerManager.relocateHelperScriptContent(raw, "ai.antidev")
        assertTrue(relocated.contains("/data/data/ai.antidev/files/usr/bin/sh"))
        assertTrue(relocated.contains("/data/user/0/ai.antidev/files/home"))
    }

    @Test
    fun relocateHelperScriptContent_keepsReleaseUnchanged() {
        val raw = "PREFIX=/data/data/ai.antigem/files/usr"
        assertEquals(raw, LocalServerManager.relocateHelperScriptContent(raw, "ai.antigem"))
    }

    @Test
    fun bridgeRetryBackoffMs_growsMonotonically() {
        val first = LocalServerManager.bridgeRetryBackoffMs(0)
        val second = LocalServerManager.bridgeRetryBackoffMs(1)
        val third = LocalServerManager.bridgeRetryBackoffMs(2)
        assertTrue(first in 500L..2_000L)
        assertTrue(second > first)
        assertTrue(third > second)
    }

    @Test
    fun buildUniversalSshPath_prioritizesCurrentPackageOverFallbacks() {
        val path = buildUniversalSshPath("ai.antidev", "/data/user/0/ai.antidev/files")
        val ownIdx = path.indexOf("/data/user/0/ai.antidev/files/usr/bin")
        val pkgIdx = path.indexOf("/data/data/ai.antidev/files/usr/bin")
        val releaseIdx = path.indexOf("/data/data/ai.antigem/files/usr/bin")
        assertTrue("own bin dir should be present", ownIdx >= 0)
        assertTrue("package bin dir should be present", pkgIdx > ownIdx)
        assertTrue("release fallback should come after current package", releaseIdx > pkgIdx)
    }
}
