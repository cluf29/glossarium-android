package ch.cluf.glossarium.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class ConnectionStateTest {

    @Test
    fun `linked with full credentials is connected`() {
        val state = ConnectionState.resolve(
            linked = true,
            serverUrl = "  https://nuage.example.test/ ",
            loginName = " eleve ",
            appPassword = "app-password-123",
        )
        assertEquals(
            ConnectionState.Connected("https://nuage.example.test", "eleve"),
            state,
        )
    }

    @Test
    fun `clearing the link flag disconnects even with credentials`() {
        val state = ConnectionState.resolve(
            linked = false,
            serverUrl = "https://nuage.example.test",
            loginName = "eleve",
            appPassword = "app-password-123",
        )
        assertEquals(ConnectionState.Disconnected, state)
    }

    @Test
    fun `missing or blank credentials disconnect`() {
        val cases = listOf(
            Triple(null, "eleve", "pw"),
            Triple("https://nuage.example.test", null, "pw"),
            Triple("https://nuage.example.test", "eleve", null),
            Triple("https://nuage.example.test", "   ", "pw"),
            Triple("https://nuage.example.test", "eleve", ""),
            Triple("   ", "eleve", "pw"),
        )
        for ((url, login, password) in cases) {
            assertEquals(
                "Expected Disconnected for url=$url login=$login password=$password",
                ConnectionState.Disconnected,
                ConnectionState.resolve(true, url, login, password),
            )
        }
    }

    @Test
    fun `non https server urls disconnect`() {
        assertEquals(
            ConnectionState.Disconnected,
            ConnectionState.resolve(true, "http://nuage.example.test", "eleve", "pw"),
        )
        assertEquals(
            ConnectionState.Disconnected,
            ConnectionState.resolve(true, "nuage.example.test", "eleve", "pw"),
        )
    }
}
