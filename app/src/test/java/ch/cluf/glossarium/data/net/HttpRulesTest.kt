package ch.cluf.glossarium.data.net

import ch.cluf.glossarium.data.api.ApiFailure
import ch.cluf.glossarium.data.api.ApiFailureException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class HttpRulesTest {

    @Test
    fun `authenticated request carries basic auth and OCS header`() {
        val headers = HttpRules.requestHeaders(
            accept = "application/json",
            contentType = "application/json; charset=utf-8",
            authLogin = "eleve",
            authPassword = "app-password-123",
        )
        assertEquals("application/json", headers["Accept"])
        assertEquals("application/json; charset=utf-8", headers["Content-Type"])
        assertEquals("true", headers["OCS-APIRequest"])
        val authorization = headers["Authorization"]
        assertTrue(authorization != null && authorization.startsWith("Basic "))
        val decoded = Base64.getDecoder().decode(authorization!!.removePrefix("Basic "))
        assertEquals("eleve:app-password-123", String(decoded, Charsets.UTF_8))
    }

    @Test
    fun `login flow request carries no credentials`() {
        val headers = HttpRules.requestHeaders(
            accept = "application/json",
            contentType = null,
            authLogin = null,
            authPassword = null,
        )
        assertEquals(mapOf("Accept" to "application/json"), headers)
        assertFalse(headers.containsKey("Authorization"))
        assertFalse(headers.containsKey("OCS-APIRequest"))
        assertFalse(headers.containsKey("Content-Type"))
    }

    @Test
    fun `empty credentials never produce an authorization header`() {
        val headers = HttpRules.requestHeaders("application/json", null, "", "")
        assertFalse(headers.containsKey("Authorization"))
        assertFalse(headers.containsKey("OCS-APIRequest"))
        val partial = HttpRules.requestHeaders("application/json", null, "eleve", "")
        assertFalse(partial.containsKey("Authorization"))
    }

    @Test
    fun `basic auth handles utf-8 credentials`() {
        val header = HttpRules.basicAuthHeader("élève", "pw")
        val decoded = Base64.getDecoder().decode(header.removePrefix("Basic "))
        assertEquals("élève:pw", String(decoded, Charsets.UTF_8))
    }

    @Test
    fun `looksLikeJson accepts objects and arrays only`() {
        assertTrue(HttpRules.looksLikeJson("""{"dueToday":0}"""))
        assertTrue(HttpRules.looksLikeJson("""  [{"id":1}]"""))
        assertFalse(HttpRules.looksLikeJson("<html><body>Login</body></html>"))
        assertFalse(HttpRules.looksLikeJson("  <!DOCTYPE html>"))
        assertFalse(HttpRules.looksLikeJson(""))
        assertFalse(HttpRules.looksLikeJson("Internal Server Error"))
    }

    @Test
    fun `extractErrorMessage prefers the error field then message`() {
        assertEquals(
            "Cette session est terminée",
            HttpRules.extractErrorMessage("""{"error":"Cette session est terminée"}"""),
        )
        assertEquals(
            "Invalid query",
            HttpRules.extractErrorMessage("""{"error":"Invalid query","message":"Other"}"""),
        )
        assertEquals(
            "Merci de réessayer",
            HttpRules.extractErrorMessage("""{"message":"Merci de réessayer"}"""),
        )
    }

    @Test
    fun `extractErrorMessage ignores html and truncates plain text`() {
        assertNull(HttpRules.extractErrorMessage(""))
        assertNull(HttpRules.extractErrorMessage("   "))
        assertNull(HttpRules.extractErrorMessage("<html><body>Erreur Nextcloud</body></html>"))
        assertEquals("Bad gateway", HttpRules.extractErrorMessage("  Bad gateway  "))
        val longText = "x".repeat(300)
        assertEquals(200, HttpRules.extractErrorMessage(longText)?.length)
    }

    @Test
    fun `requireJsonSuccess accepts a 2xx json body`() {
        val response = HttpRules.requireJsonSuccess(200, """{"dueToday":2}""")
        assertEquals(200, response.status)
        assertEquals("""{"dueToday":2}""", response.body)
        assertEquals(2, response.jsonObject().getInt("dueToday"))
    }

    @Test
    fun `requireJsonSuccess rejects html on a 2xx response`() {
        assertEquals(ApiFailure.NotJson, failureOf(200, "<html>page de connexion</html>"))
        assertEquals(ApiFailure.NotJson, failureOf(200, ""))
    }

    @Test
    fun `requireJsonSuccess maps http statuses to ApiFailure`() {
        assertEquals(ApiFailure.Unauthorized, failureOf(401, """{"error":"Non authentifié"}"""))
        assertEquals(ApiFailure.Forbidden("Accès refusé"), failureOf(403, """{"error":"Accès refusé"}"""))
        assertEquals(ApiFailure.NotFound("Leçon introuvable"), failureOf(404, """{"error":"Leçon introuvable"}"""))
        assertEquals(ApiFailure.BadRequest("Réponse invalide"), failureOf(400, """{"error":"Réponse invalide"}"""))
        assertEquals(ApiFailure.BadRequest(null), failureOf(400, ""))
        assertEquals(ApiFailure.Server, failureOf(500, ""))
        assertEquals(ApiFailure.Server, failureOf(503, "Service Unavailable"))
        assertEquals(ApiFailure.Unexpected(412, "CSRF check failed"), failureOf(412, """{"message":"CSRF check failed"}"""))
    }

    private fun failureOf(status: Int, body: String): ApiFailure {
        try {
            HttpRules.requireJsonSuccess(status, body)
        } catch (e: ApiFailureException) {
            return e.failure
        }
        throw AssertionError("Expected ApiFailureException for status $status")
    }
}
