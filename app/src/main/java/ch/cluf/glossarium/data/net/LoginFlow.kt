package ch.cluf.glossarium.data.net

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.IOException
import java.net.URI

/** Nextcloud Login Flow v2 session (browser hand-off). */
data class LoginFlowSession(
    val serverUrl: String,
    val loginUrl: String,
    val pollEndpoint: String,
    val token: String,
)

/** Credentials obtained from Login Flow v2 (Nextcloud app password). */
data class LoginCredentials(
    val serverUrl: String,
    val loginName: String,
    val appPassword: String,
)

/** The user has not finished the browser login yet (poll endpoint answered 404). */
class LoginFlowPendingException : Exception("Login Flow still pending")

/**
 * Non-secret state of a Login Flow v2 still waiting for the user's browser
 * authorisation. Persisted in preferences so polling resumes when the user
 * returns from the browser (recreated activity or restarted process).
 */
data class PendingLoginFlow(
    val serverUrl: String,
    val pollEndpoint: String,
    val token: String,
) {
    /** Session view for [GlossariumClient.pollLoginFlow]; the login URL is not needed to poll. */
    fun toSession(): LoginFlowSession = LoginFlowSession(serverUrl, "", pollEndpoint, token)

    companion object {
        /**
         * Rebuilds a pending flow from stored values; returns null when a field
         * is missing/blank or when the poll endpoint leaves the stored HTTPS
         * origin.
         */
        fun fromStored(serverUrl: String?, pollEndpoint: String?, token: String?): PendingLoginFlow? {
            val server = serverUrl?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() } ?: return null
            val endpoint = pollEndpoint?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val cleanToken = token?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return try {
                LoginFlowParser.requireSameHttpsOrigin(server, endpoint, "poll endpoint")
                PendingLoginFlow(server, endpoint, cleanToken)
            } catch (_: IOException) {
                null
            }
        }
    }
}

/**
 * Polling rules of Login Flow v2, independent of Compose so they are tested
 * on the JVM: a poll attempt either keeps waiting (HTTP 404), succeeds, or
 * fails definitively; the loop polls immediately, then every 2 s or as soon
 * as a trigger wakes it (app resumed, "J'ai autorisé — continuer").
 */
object LoginFlowPolling {
    const val POLL_INTERVAL_MS = 2_000L
    const val POLL_TIMEOUT_MS = 120_000L

    sealed interface Outcome {
        /** Authorisation still pending (HTTP 404): keep waiting. */
        data object Pending : Outcome

        data class Authorized(val credentials: LoginCredentials) : Outcome

        /** Definitive failure (server/network error or malformed answer). */
        data object Failed : Outcome
    }

    sealed interface LoopResult {
        data class Decided(val outcome: Outcome) : LoopResult
        data object TimedOut : LoopResult
    }

    /** Classifies one poll attempt. */
    fun attempt(poll: () -> LoginCredentials): Outcome = try {
        Outcome.Authorized(poll())
    } catch (c: CancellationException) {
        throw c
    } catch (_: LoginFlowPendingException) {
        Outcome.Pending
    } catch (_: Throwable) {
        Outcome.Failed
    }

    /**
     * Polls immediately, then again every [intervalMs] or as soon as [triggers]
     * receives a signal, until the authorisation is decided or [timeoutMs]
     * elapsed.
     */
    suspend fun pollUntilDecided(
        poll: () -> LoginCredentials,
        triggers: ReceiveChannel<Unit>,
        intervalMs: Long = POLL_INTERVAL_MS,
        timeoutMs: Long = POLL_TIMEOUT_MS,
    ): LoopResult {
        val deadlineNanos = System.nanoTime() + timeoutMs * 1_000_000L
        while (currentCoroutineContext().isActive) {
            when (val outcome = attempt(poll)) {
                Outcome.Pending -> {
                    val remainingMs = (deadlineNanos - System.nanoTime()) / 1_000_000L
                    if (remainingMs <= 0) return LoopResult.TimedOut
                    withTimeoutOrNull(minOf(intervalMs, remainingMs)) { triggers.receive() }
                }

                else -> return LoopResult.Decided(outcome)
            }
        }
        throw CancellationException("Login Flow polling cancelled")
    }
}

/**
 * Pure parsing and origin validation of the Nextcloud Login Flow v2
 * responses, kept free of Android and network so it is unit-tested on the JVM.
 */
object LoginFlowParser {

    /** Parses the `POST {server}/index.php/login/v2` response and validates its origins. */
    fun parseStart(serverUrl: String, body: String): LoginFlowSession {
        val base = GlossariumClient.normalizeBaseUrl(serverUrl)
        val json = parseObject(body, "Invalid Login Flow response")
        val poll = json.optJSONObject("poll")
            ?: throw IOException("Invalid Login Flow response: missing poll")
        val token = poll.nonBlankString("token")
            ?: throw IOException("Invalid Login Flow response: missing poll.token")
        val endpoint = poll.nonBlankString("endpoint")
            ?: throw IOException("Invalid Login Flow response: missing poll.endpoint")
        val loginUrl = json.nonBlankString("login")
            ?: throw IOException("Invalid Login Flow response: missing login URL")
        requireSameHttpsOrigin(base, loginUrl, "login URL")
        requireSameHttpsOrigin(base, endpoint, "poll endpoint")
        return LoginFlowSession(
            serverUrl = base,
            loginUrl = loginUrl,
            pollEndpoint = endpoint,
            token = token,
        )
    }

    /** Parses the poll response; the stored URL stays the one entered by the user. */
    fun parsePoll(session: LoginFlowSession, body: String): LoginCredentials {
        requireSameHttpsOrigin(session.serverUrl, session.pollEndpoint, "poll endpoint")
        val json = parseObject(body, "Invalid Login Flow poll response")
        val loginName = json.nonBlankString("loginName")
            ?: throw IOException("Invalid Login Flow poll response: missing loginName")
        val password = json.optionalString("appPassword")?.takeIf { it.isNotEmpty() }
            ?: throw IOException("Invalid Login Flow poll response: missing appPassword")
        val server = json.nonBlankString("server")
            ?: throw IOException("Invalid Login Flow poll response: missing server")
        requireSameHttpsOrigin(session.serverUrl, server, "server")
        // Never let a server response rewrite the user-chosen base origin.
        return LoginCredentials(
            serverUrl = GlossariumClient.normalizeBaseUrl(session.serverUrl),
            loginName = loginName,
            appPassword = password,
        )
    }

    /** Rejects any Login Flow URL that leaves the requested HTTPS origin (scheme, host, port). */
    fun requireSameHttpsOrigin(baseUrl: String, candidate: String, label: String) {
        val base = try {
            URI(GlossariumClient.normalizeBaseUrl(baseUrl))
        } catch (e: Exception) {
            throw IOException("Invalid Login Flow base URL", e)
        }
        val uri = try {
            URI(candidate)
        } catch (e: Exception) {
            throw IOException("Invalid Login Flow $label", e)
        }
        val sameScheme = uri.scheme.equals("https", ignoreCase = true)
        val sameHost = !uri.host.isNullOrBlank() && uri.host.equals(base.host, ignoreCase = true)
        if (!sameScheme || !sameHost || effectivePort(uri) != effectivePort(base)) {
            throw IOException("Login Flow $label points to an unexpected host")
        }
    }

    private fun effectivePort(uri: URI): Int =
        if (uri.port != -1) uri.port else if (uri.scheme.equals("https", ignoreCase = true)) 443 else 80

    private fun parseObject(body: String, message: String): JSONObject = try {
        JSONObject(body.trim())
    } catch (e: Exception) {
        throw IOException(message, e)
    }

    private fun JSONObject.nonBlankString(key: String): String? {
        val value = optionalString(key) ?: return null
        return value.trim().takeIf { it.isNotEmpty() }
    }

    private fun JSONObject.optionalString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key, "")
    }
}
