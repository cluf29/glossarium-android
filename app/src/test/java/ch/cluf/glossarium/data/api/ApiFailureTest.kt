package ch.cluf.glossarium.data.api

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ApiFailureTest {

    @Test
    fun `fromStatus maps each documented status`() {
        assertEquals(ApiFailure.Unauthorized, ApiFailure.fromStatus(401, "Non authentifié"))
        assertEquals(ApiFailure.Forbidden("Interdit"), ApiFailure.fromStatus(403, "Interdit"))
        assertEquals(ApiFailure.NotFound("Absent"), ApiFailure.fromStatus(404, "Absent"))
        assertEquals(ApiFailure.BadRequest("Invalide"), ApiFailure.fromStatus(400, "Invalide"))
        assertEquals(ApiFailure.Server, ApiFailure.fromStatus(500, null))
        assertEquals(ApiFailure.Server, ApiFailure.fromStatus(599, null))
        assertEquals(ApiFailure.Unexpected(418, "teapot"), ApiFailure.fromStatus(418, "teapot"))
    }

    @Test
    fun `fromException keeps a classified API failure`() {
        val failure = ApiFailure.NotFound("Leçon introuvable")
        val error = ApiFailureException(failure)
        assertEquals(failure, ApiFailure.fromException(error))
    }

    @Test
    fun `fromException keeps a malformed parser failure`() {
        val error = ApiFailureException(ApiFailure.Malformed)
        assertEquals(ApiFailure.Malformed, ApiFailure.fromException(error))
    }

    @Test
    fun `fromException maps io errors to offline`() {
        assertEquals(ApiFailure.Offline, ApiFailure.fromException(IOException("reset")))
        assertEquals(ApiFailure.Offline, ApiFailure.fromException(SocketTimeoutException("timeout")))
        assertEquals(ApiFailure.Offline, ApiFailure.fromException(UnknownHostException("nuage.example.test")))
    }

    @Test
    fun `fromException maps unknown errors to unexpected`() {
        assertEquals(ApiFailure.Unexpected(0, "boom"), ApiFailure.fromException(IllegalStateException("boom")))
    }
}
