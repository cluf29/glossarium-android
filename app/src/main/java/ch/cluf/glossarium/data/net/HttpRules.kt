package ch.cluf.glossarium.data.net

import ch.cluf.glossarium.data.api.ApiFailure
import ch.cluf.glossarium.data.api.ApiFailureException
import org.json.JSONObject
import java.util.Base64

/**
 * Pure HTTP rules of the Glossarium client: headers, success detection, error
 * message extraction and HTML detection. Kept free of Android and network so
 * the request behaviour is unit-tested on the JVM.
 */
internal object HttpRules {

    fun isSuccess(status: Int): Boolean = status in 200..299

    /** True when the body starts like a JSON object or array (all API answers are JSON). */
    fun looksLikeJson(body: String): Boolean {
        val trimmed = body.trimStart()
        return trimmed.startsWith("{") || trimmed.startsWith("[")
    }

    /**
     * Builds the request headers. Basic auth (login + app password) and
     * `OCS-APIRequest: true` (otherwise Nextcloud answers 412 CSRF) are only
     * sent on authenticated API calls, never on the Login Flow handshake.
     */
    fun requestHeaders(
        accept: String,
        contentType: String?,
        authLogin: String?,
        authPassword: String?,
    ): Map<String, String> {
        val headers = LinkedHashMap<String, String>()
        headers["Accept"] = accept
        if (!authLogin.isNullOrEmpty() && !authPassword.isNullOrEmpty()) {
            headers["Authorization"] = basicAuthHeader(authLogin, authPassword)
            headers["OCS-APIRequest"] = "true"
        }
        if (contentType != null) headers["Content-Type"] = contentType
        return headers
    }

    fun basicAuthHeader(login: String, password: String): String {
        val credentials = "$login:$password".toByteArray(Charsets.UTF_8)
        return "Basic " + Base64.getEncoder().encodeToString(credentials)
    }

    /** Reads the server error message (`error` then `message`) from an error body. */
    fun extractErrorMessage(body: String): String? {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return null
        try {
            val json = JSONObject(trimmed)
            val error = json.optString("error", "").trim()
            if (error.isNotEmpty()) return error
            val message = json.optString("message", "").trim()
            if (message.isNotEmpty()) return message
        } catch (_: Exception) {
            // Not JSON: fall through to the textual fallback.
        }
        if (trimmed.startsWith("<")) return null
        return trimmed.take(200)
    }

    /**
     * Validates a response: a 2xx with a JSON body passes; any other status
     * and a non-JSON 2xx body become a classified [ApiFailureException].
     */
    fun requireJsonSuccess(status: Int, body: String): ApiResponse {
        if (!isSuccess(status)) {
            throw ApiFailureException(ApiFailure.fromStatus(status, extractErrorMessage(body)))
        }
        if (!looksLikeJson(body)) {
            throw ApiFailureException(ApiFailure.NotJson)
        }
        return ApiResponse(status, body)
    }
}
