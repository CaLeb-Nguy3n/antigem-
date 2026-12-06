package ai.antigem.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthPreferencesPortTest {

    @Test
    fun isConflictingLoopbackPort_flagsReleasePortOnDevBuild() {
        assertTrue(
            AuthPreferences.isConflictingLoopbackPort(
                url = "http://127.0.0.1:1236",
                expectedPort = 1238,
                otherKnownLocalPorts = setOf(AuthPreferences.RELEASE_BRIDGE_PORT)
            )
        )
        assertTrue(
            AuthPreferences.isConflictingLoopbackPort(
                url = "http://localhost:1237",
                expectedPort = 1239,
                otherKnownLocalPorts = setOf(AuthPreferences.RELEASE_HUB_PORT)
            )
        )
    }

    @Test
    fun isConflictingLoopbackPort_ignoresRemoteOrMatchingPorts() {
        assertFalse(
            AuthPreferences.isConflictingLoopbackPort(
                url = "http://127.0.0.1:1238",
                expectedPort = 1238,
                otherKnownLocalPorts = setOf(AuthPreferences.RELEASE_BRIDGE_PORT)
            )
        )
        assertFalse(
            AuthPreferences.isConflictingLoopbackPort(
                url = "https://bridge.example.com:1236",
                expectedPort = 1238,
                otherKnownLocalPorts = setOf(AuthPreferences.RELEASE_BRIDGE_PORT)
            )
        )
    }

    @Test
    fun migrateBridgeUrl_movesAntidevAwayFromReleasePortInLocalMode() {
        assertEquals(
            "http://127.0.0.1:1238",
            AuthPreferences.migrateBridgeUrl(
                url = "http://127.0.0.1:1236",
                expectedPort = 1238,
                defaultUrl = "http://127.0.0.1:1238",
                isRemote = false
            )
        )
    }

    @Test
    fun migrateBridgeUrl_preservesReleasePortInRemoteOrReleaseMode() {
        assertEquals(
            "http://127.0.0.1:1236",
            AuthPreferences.migrateBridgeUrl(
                url = "http://127.0.0.1:1236",
                expectedPort = 1238,
                defaultUrl = "http://127.0.0.1:1238",
                isRemote = true
            )
        )
        assertEquals(
            "http://127.0.0.1:1236",
            AuthPreferences.migrateBridgeUrl(
                url = "http://127.0.0.1:1236",
                expectedPort = 1236,
                defaultUrl = "http://127.0.0.1:1236",
                isRemote = false
            )
        )
    }

    @Test
    fun migrateHubUrl_movesAntidevAwayFromReleasePortInLocalMode() {
        assertEquals(
            "http://127.0.0.1:1239",
            AuthPreferences.migrateHubUrl(
                url = "http://127.0.0.1:1237",
                expectedPort = 1239,
                defaultUrl = "http://127.0.0.1:1239",
                isRemote = false
            )
        )
    }
}
