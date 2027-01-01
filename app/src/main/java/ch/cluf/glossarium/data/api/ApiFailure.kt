package ch.cluf.glossarium.data.api

import java.io.IOException

/**
 * Classified failure of a Glossarium API call. The UI maps each case to a
 * French message; no secret is ever part of a failure.
 */
sealed interface ApiFailure {
    /** Network error, timeout or DNS failure: the request may be retried as-is. */
    data object Offline : ApiFailure

    /** HTTP 401: the Nextcloud app password was revoked or is invalid. */
    data object Unauthorized : ApiFailure

    /** HTTP 403 with the optional server message. */
    data class Forbidden(val message: String?) : ApiFailure

    /** HTTP 404 with the optional server message. */
    data class NotFound(val message: String?) : ApiFailure

    /** HTTP 400 with the optional server message. */
    data class BadRequest(val message: String?) : ApiFailure

    /** HTTP 5xx: the server did not answer properly. */
    data object Server : ApiFailure

    /** 2xx response that is not JSON (HTML error page, Glossarium app disabled). */
    data object NotJson : ApiFailure

    /** JSON body that does not match the documented API shape. */
    data object Malformed : ApiFailure

    /** Any other non-2xx status. */
    data class Unexpected(val status: Int, val message: String?) : ApiFailure

    companion object {
        /** Classifies a non-2xx HTTP status with the message extracted from its body. */
        fun fromStatus(status: Int, message: String?): ApiFailure = when {
            status == 401 -> Unauthorized
            status == 403 -> Forbidden(message)
            status == 404 -> NotFound(message)
            status == 400 -> BadRequest(message)
            status in 500..599 -> Server
            else -> Unexpected(status, message)
        }

        /** Classifies an exception thrown by a client call or a parser. */
        fun fromException(error: Throwable): ApiFailure = when (error) {
            is ApiFailureException -> error.failure
            is IOException -> Offline
            else -> Unexpected(0, error.message)
        }
    }
}

/** Thrown when a response cannot be used; carries the classified [ApiFailure]. */
class ApiFailureException(val failure: ApiFailure) : IOException(failure.toString())
