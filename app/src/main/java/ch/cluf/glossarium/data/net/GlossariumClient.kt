package ch.cluf.glossarium.data.net

import ch.cluf.glossarium.data.api.AnswerInput
import ch.cluf.glossarium.data.api.AnswerResult
import ch.cluf.glossarium.data.api.ApiParsers
import ch.cluf.glossarium.data.api.ExamStart
import ch.cluf.glossarium.data.api.GlossariumApi
import ch.cluf.glossarium.data.api.HomeSummary
import ch.cluf.glossarium.data.api.LessonDetail
import ch.cluf.glossarium.data.api.LessonSummary
import ch.cluf.glossarium.data.api.ProgressSummary
import ch.cluf.glossarium.data.api.SessionStart
import ch.cluf.glossarium.data.api.SessionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder

/** Raw JSON response with its HTTP status. */
class ApiResponse(val status: Int, val body: String) {
    fun jsonObjectOrNull(): JSONObject? = try {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) null else JSONObject(trimmed)
    } catch (_: Exception) {
        null
    }

    fun jsonObject(): JSONObject = JSONObject(body)
}

/**
 * Minimal Nextcloud client built on [HttpURLConnection] and `org.json` (no
 * third-party HTTP or serialization library), ported from cave-a-vin-mobile.
 * API calls carry Basic auth (login + app password), `OCS-APIRequest: true`
 * and `Accept: application/json`. No secret is ever logged.
 *
 * Base URL is the user-entered server URL (e.g. `https://host`); API calls
 * target `{url}/index.php/apps/glossarium/api/v1`.
 */
class GlossariumClient(
    serverUrl: String,
    private val login: String? = null,
    private val appPassword: String? = null,
) : GlossariumApi {
    private val baseUrl: String = normalizeBaseUrl(serverUrl)
    private val apiBase: String = baseUrl + API_PREFIX

    fun apiUrl(path: String): String {
        require(path.startsWith("/")) { "API path must be relative to the Nextcloud base URL" }
        return apiBase + path
    }

    override suspend fun getHome(): HomeSummary = io {
        ApiParsers.parseHome(requestJson("GET", "/home").body)
    }

    override suspend fun getProgress(): ProgressSummary = io {
        ApiParsers.parseProgress(requestJson("GET", "/progress").body)
    }

    override suspend fun getLessons(): List<LessonSummary> = io {
        ApiParsers.parseLessons(requestJson("GET", "/lessons").body)
    }

    override suspend fun getLesson(id: Int): LessonDetail = io {
        ApiParsers.parseLessonDetail(requestJson("GET", "/lessons/$id").body)
    }

    override suspend fun createSession(): SessionStart = io {
        ApiParsers.parseSessionStart(requestJson("POST", "/sessions", JSONObject()).body)
    }

    override suspend fun createExam(lessonId: Int): ExamStart = io {
        ApiParsers.parseExamStart(requestJson("POST", "/lessons/$lessonId/exam", JSONObject()).body)
    }

    override suspend fun getSession(id: Int): SessionState = io {
        ApiParsers.parseSessionState(requestJson("GET", "/sessions/$id").body)
    }

    override suspend fun submitAnswer(sessionId: Int, wordId: Int, answer: AnswerInput): AnswerResult = io {
        val payload = JSONObject().apply {
            put("wordId", wordId)
            when (answer) {
                is AnswerInput.Option -> put("answer", answer.wordId)
                is AnswerInput.Text -> put("answer", answer.value)
            }
        }
        ApiParsers.parseAnswerResult(
            requestJson("POST", "/sessions/$sessionId/answers", payload).body,
        )
    }

    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

    /**
     * Executes an API call and validates the response: non-2xx statuses and
     * non-JSON bodies raise [ch.cluf.glossarium.data.api.ApiFailureException].
     */
    fun requestJson(method: String, path: String, body: JSONObject? = null): ApiResponse {
        val payload = body?.toString()?.toByteArray(Charsets.UTF_8)
        val contentType = if (payload != null) "application/json; charset=utf-8" else null
        val response = executeRequest(
            method = method,
            url = apiUrl(path),
            body = payload,
            contentType = contentType,
            authLogin = login,
            authPassword = appPassword,
            accept = ACCEPT_JSON,
        )
        return HttpRules.requireJsonSuccess(response.status, response.body)
    }

    companion object {
        const val API_PREFIX = "/index.php/apps/glossarium/api/v1"
        const val LOGIN_FLOW_PATH = "/index.php/login/v2"
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 30_000
        private const val ACCEPT_JSON = "application/json"
        internal const val MAX_RESPONSE_BYTES = 16 * 1024 * 1024
        internal const val MAX_ERROR_BODY_BYTES = 256 * 1024

        /** Normalizes the user-entered Nextcloud URL (HTTPS only, no trailing slash). */
        fun normalizeBaseUrl(url: String): String {
            val trimmed = url.trim().trimEnd('/')
            require(trimmed.isNotEmpty()) { "Nextcloud URL is empty" }
            require(trimmed.startsWith("https://", ignoreCase = true)) {
                "Nextcloud URL must start with https://"
            }
            val uri = try {
                URI(trimmed)
            } catch (e: Exception) {
                throw IllegalArgumentException("Invalid Nextcloud URL", e)
            }
            require(!uri.host.isNullOrBlank()) { "Invalid Nextcloud URL" }
            return trimmed
        }

        /** Starts a Login Flow v2 session: POST `{server}/index.php/login/v2`. */
        fun startLoginFlow(serverUrl: String): LoginFlowSession {
            val base = normalizeBaseUrl(serverUrl)
            val response = executeRequest(
                method = "POST",
                url = "$base$LOGIN_FLOW_PATH",
                body = "{}".toByteArray(Charsets.UTF_8),
                contentType = "application/json; charset=utf-8",
                authLogin = null,
                authPassword = null,
                accept = ACCEPT_JSON,
            )
            val ok = HttpRules.requireJsonSuccess(response.status, response.body)
            return LoginFlowParser.parseStart(base, ok.body)
        }

        /**
         * Polls the Login Flow v2 endpoint (form-encoded `token=...`, no auth).
         * A 404 means the user has not finished the browser login yet.
         */
        fun pollLoginFlow(session: LoginFlowSession): LoginCredentials {
            LoginFlowParser.requireSameHttpsOrigin(session.serverUrl, session.pollEndpoint, "poll endpoint")
            val form = "token=" + URLEncoder.encode(session.token, Charsets.UTF_8.name())
            val response = executeRequest(
                method = "POST",
                url = session.pollEndpoint,
                body = form.toByteArray(Charsets.UTF_8),
                contentType = "application/x-www-form-urlencoded",
                authLogin = null,
                authPassword = null,
                accept = ACCEPT_JSON,
            )
            return pollOutcome(session, response.status, response.body)
        }

        /**
         * Pure outcome of a poll response: HTTP 404 is the normal "still waiting"
         * answer, other non-2xx statuses are API failures, 200 is parsed.
         */
        internal fun pollOutcome(session: LoginFlowSession, status: Int, body: String): LoginCredentials {
            if (status == 404) throw LoginFlowPendingException()
            HttpRules.requireJsonSuccess(status, body)
            return LoginFlowParser.parsePoll(session, body)
        }
    }
}

private fun executeRequest(
    method: String,
    url: String,
    body: ByteArray?,
    contentType: String?,
    authLogin: String?,
    authPassword: String?,
    accept: String,
): ApiResponse {
    val conn = URL(url).openConnection() as HttpURLConnection
    try {
        conn.requestMethod = method
        conn.connectTimeout = GlossariumClient.CONNECT_TIMEOUT_MS
        conn.readTimeout = GlossariumClient.READ_TIMEOUT_MS
        conn.useCaches = false
        // Never follow redirects automatically: Basic credentials must not be
        // replayed to another origin.
        conn.instanceFollowRedirects = false
        HttpRules.requestHeaders(accept, contentType, authLogin, authPassword).forEach { (name, value) ->
            conn.setRequestProperty(name, value)
        }
        if (body != null) {
            conn.doOutput = true
            conn.setFixedLengthStreamingMode(body.size)
            conn.outputStream.use { it.write(body) }
        }
        val code = conn.responseCode
        val raw = if (HttpRules.isSuccess(code)) {
            if (code == 204 || code == 205) {
                ByteArray(0)
            } else {
                conn.inputStream.use {
                    readLimited(it, GlossariumClient.MAX_RESPONSE_BYTES, "Response")
                }
            }
        } else {
            conn.errorStream?.use {
                readLimited(it, GlossariumClient.MAX_ERROR_BODY_BYTES, "Error body")
            } ?: ByteArray(0)
        }
        return ApiResponse(code, String(raw, Charsets.UTF_8))
    } finally {
        conn.disconnect()
    }
}

/** Reads a stream but refuses bodies larger than [maxBytes] (OOM guard). */
private fun readLimited(input: InputStream, maxBytes: Int, what: String): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    var total = 0
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        if (total > maxBytes) throw java.io.IOException("$what too large")
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}
