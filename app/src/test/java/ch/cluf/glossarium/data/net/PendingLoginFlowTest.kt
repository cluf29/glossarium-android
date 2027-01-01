package ch.cluf.glossarium.data.net

import ch.cluf.glossarium.data.api.ApiFailure
import ch.cluf.glossarium.data.api.ApiFailureException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class PendingLoginFlowTest {

    private val base = "https://nuage.example.test"
    private val endpoint = "$base/login/v2/poll"
    private val credentials = LoginCredentials(base, "eleve", "app-password-123")

    @Test
    fun `fromStored rebuilds a valid pending flow`() {
        val flow = PendingLoginFlow.fromStored(" $base/ ", " $endpoint ", " tok-123 ")
        assertEquals(PendingLoginFlow(base, endpoint, "tok-123"), flow)
        val session = flow!!.toSession()
        assertEquals(base, session.serverUrl)
        assertEquals(endpoint, session.pollEndpoint)
        assertEquals("tok-123", session.token)
    }

    @Test
    fun `fromStored rejects missing or blank fields`() {
        assertNull(PendingLoginFlow.fromStored(null, endpoint, "tok"))
        assertNull(PendingLoginFlow.fromStored(base, null, "tok"))
        assertNull(PendingLoginFlow.fromStored(base, endpoint, null))
        assertNull(PendingLoginFlow.fromStored("  ", endpoint, "tok"))
        assertNull(PendingLoginFlow.fromStored(base, "  ", "tok"))
        assertNull(PendingLoginFlow.fromStored(base, endpoint, "  "))
    }

    @Test
    fun `fromStored rejects non https server or foreign poll endpoint`() {
        assertNull(PendingLoginFlow.fromStored("http://nuage.example.test", endpoint, "tok"))
        assertNull(PendingLoginFlow.fromStored("nuage.example.test", endpoint, "tok"))
        assertNull(
            PendingLoginFlow.fromStored(base, "https://autre.example.test/login/v2/poll", "tok"),
        )
        assertNull(PendingLoginFlow.fromStored(base, "http://nuage.example.test/login/v2/poll", "tok"))
        assertNull(PendingLoginFlow.fromStored(base, "$base:8443/login/v2/poll", "tok"))
    }

    @Test
    fun `attempt maps 404 to pending`() {
        val outcome = LoginFlowPolling.attempt { throw LoginFlowPendingException() }
        assertEquals(LoginFlowPolling.Outcome.Pending, outcome)
    }

    @Test
    fun `attempt maps a poll result to authorized`() {
        val outcome = LoginFlowPolling.attempt { credentials }
        assertEquals(LoginFlowPolling.Outcome.Authorized(credentials), outcome)
    }

    @Test
    fun `attempt maps other errors to failed`() {
        assertEquals(
            LoginFlowPolling.Outcome.Failed,
            LoginFlowPolling.attempt { throw IOException("offline") },
        )
        assertEquals(
            LoginFlowPolling.Outcome.Failed,
            LoginFlowPolling.attempt { throw ApiFailureException(ApiFailure.Server) },
        )
    }

    @Test
    fun `attempt lets cancellation through`() {
        try {
            LoginFlowPolling.attempt { throw CancellationException("cancelled") }
            fail("Expected CancellationException")
        } catch (_: CancellationException) {
            // Cancellation must never be turned into a failed flow.
        }
    }

    @Test
    fun `pollUntilDecided polls immediately and stops on authorized`() {
        runBlocking {
            val triggers = Channel<Unit>(Channel.CONFLATED)
            var calls = 0
            val result = LoginFlowPolling.pollUntilDecided(
                poll = {
                    calls++
                    if (calls == 1) throw LoginFlowPendingException()
                    credentials
                },
                triggers = triggers,
                intervalMs = 1,
                timeoutMs = 5_000,
            )
            assertEquals(
                LoginFlowPolling.LoopResult.Decided(LoginFlowPolling.Outcome.Authorized(credentials)),
                result,
            )
            assertEquals(2, calls)
            triggers.close()
        }
    }

    @Test
    fun `pollUntilDecided stops on a definitive failure`() {
        runBlocking {
            val triggers = Channel<Unit>(Channel.CONFLATED)
            var calls = 0
            val result = LoginFlowPolling.pollUntilDecided(
                poll = {
                    calls++
                    throw IOException("offline")
                },
                triggers = triggers,
                intervalMs = 1,
                timeoutMs = 5_000,
            )
            assertEquals(LoginFlowPolling.LoopResult.Decided(LoginFlowPolling.Outcome.Failed), result)
            assertEquals(1, calls)
            triggers.close()
        }
    }

    @Test
    fun `pollUntilDecided returns timed out while still pending`() {
        runBlocking {
            val triggers = Channel<Unit>(Channel.CONFLATED)
            var calls = 0
            val result = LoginFlowPolling.pollUntilDecided(
                poll = {
                    calls++
                    throw LoginFlowPendingException()
                },
                triggers = triggers,
                intervalMs = 5,
                timeoutMs = 40,
            )
            assertEquals(LoginFlowPolling.LoopResult.TimedOut, result)
            assertTrue(calls >= 1)
            triggers.close()
        }
    }

    @Test
    fun `a trigger wakes the loop without waiting the full interval`() {
        runBlocking {
            val triggers = Channel<Unit>(Channel.CONFLATED)
            var calls = 0
            val result = withTimeout(1_000) {
                LoginFlowPolling.pollUntilDecided(
                    poll = {
                        calls++
                        if (calls == 1) {
                            // Simulates the "J'ai autorisé — continuer" button /
                            // ON_RESUME signal waking the loop immediately.
                            triggers.trySend(Unit)
                            throw LoginFlowPendingException()
                        }
                        credentials
                    },
                    triggers = triggers,
                    intervalMs = 60_000,
                    timeoutMs = 3_000,
                )
            }
            assertEquals(
                LoginFlowPolling.LoopResult.Decided(LoginFlowPolling.Outcome.Authorized(credentials)),
                result,
            )
            assertEquals(2, calls)
            triggers.close()
        }
    }
}
