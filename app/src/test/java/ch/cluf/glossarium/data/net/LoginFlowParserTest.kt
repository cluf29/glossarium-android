package ch.cluf.glossarium.data.net

import ch.cluf.glossarium.data.api.ApiFailure
import ch.cluf.glossarium.data.api.ApiFailureException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class LoginFlowParserTest {

    private val base = "https://nuage.example.test"

    private fun startBody(
        login: String = "$base/login/v2/abc",
        endpoint: String = "$base/login/v2/poll",
        token: String = "tok-123",
    ): String = """{"login":${JSONObject.quote(login)},"poll":{"token":${JSONObject.quote(token)},"endpoint":${JSONObject.quote(endpoint)}}}"""

    private fun pollBody(
        server: String = base,
        loginName: String = "eleve",
        appPassword: String = "app-password-123",
    ): String = """{"server":${JSONObject.quote(server)},"loginName":${JSONObject.quote(loginName)},"appPassword":${JSONObject.quote(appPassword)}}"""

    private fun session(
        serverUrl: String = base,
        loginUrl: String = "$base/login/v2/abc",
        pollEndpoint: String = "$base/login/v2/poll",
        token: String = "tok-123",
    ) = LoginFlowSession(serverUrl, loginUrl, pollEndpoint, token)

    private fun assertInvalidStart(body: String) {
        try {
            LoginFlowParser.parseStart(base, body)
        } catch (_: IOException) {
            return
        }
        fail("Expected an IOException for start body: $body")
    }

    private fun assertInvalidPoll(body: String, session: LoginFlowSession = session()) {
        try {
            LoginFlowParser.parsePoll(session, body)
        } catch (_: IOException) {
            return
        }
        fail("Expected an IOException for poll body: $body")
    }

    @Test
    fun `parseStart reads login url, poll endpoint and token`() {
        val result = LoginFlowParser.parseStart(base, startBody())
        assertEquals(base, result.serverUrl)
        assertEquals("$base/login/v2/abc", result.loginUrl)
        assertEquals("$base/login/v2/poll", result.pollEndpoint)
        assertEquals("tok-123", result.token)
    }

    @Test
    fun `parseStart accepts an explicit default https port`() {
        val explicit = "https://nuage.example.test:443"
        val result = LoginFlowParser.parseStart(
            explicit,
            startBody(
                login = "$explicit/login/v2/abc",
                endpoint = "$explicit/login/v2/poll",
            ),
        )
        assertEquals(explicit, result.serverUrl)
        assertEquals("$explicit/login/v2/abc", result.loginUrl)
    }

    @Test
    fun `parseStart rejects missing fields`() {
        assertInvalidStart("""{"poll":{"token":"tok","endpoint":"$base/login/v2/poll"}}""")
        assertInvalidStart("""{"login":"$base/login/v2/abc"}""")
        assertInvalidStart("""{"login":"$base/login/v2/abc","poll":{"endpoint":"$base/login/v2/poll"}}""")
        assertInvalidStart("""{"login":"$base/login/v2/abc","poll":{"token":"tok"}}""")
        assertInvalidStart("""{"login":"  ","poll":{"token":"tok","endpoint":"$base/login/v2/poll"}}""")
        assertInvalidStart("""{"login":"$base/login/v2/abc","poll":{"token":"tok","endpoint":"   "}}""")
        assertInvalidStart("")
        assertInvalidStart("<html>login</html>")
    }

    @Test
    fun `parseStart rejects a login url on another origin`() {
        assertInvalidStart(startBody(login = "https://autre.example.test/login/v2/abc"))
        assertInvalidStart(startBody(login = "http://nuage.example.test/login/v2/abc"))
        assertInvalidStart(startBody(login = "https://nuage.example.test:8443/login/v2/abc"))
    }

    @Test
    fun `parseStart rejects a poll endpoint on another origin`() {
        assertInvalidStart(startBody(endpoint = "https://autre.example.test/login/v2/poll"))
        assertInvalidStart(startBody(endpoint = "http://nuage.example.test/login/v2/poll"))
        assertInvalidStart(startBody(endpoint = "https://nuage.example.test:8443/login/v2/poll"))
    }

    @Test
    fun `parsePoll returns the app password and the user-entered server`() {
        val result = LoginFlowParser.parsePoll(session(), pollBody())
        assertEquals(base, result.serverUrl)
        assertEquals("eleve", result.loginName)
        assertEquals("app-password-123", result.appPassword)
    }

    @Test
    fun `parsePoll never lets the server response rewrite the base url`() {
        // Same origin, but with a trailing slash: the stored URL stays the one entered.
        val result = LoginFlowParser.parsePoll(session(), pollBody(server = "$base/"))
        assertEquals(base, result.serverUrl)
    }

    @Test
    fun `parsePoll rejects missing fields`() {
        assertInvalidPoll("""{"loginName":"eleve","appPassword":"pw"}""")
        assertInvalidPoll("""{"server":"$base","appPassword":"pw"}""")
        assertInvalidPoll("""{"server":"$base","loginName":"eleve"}""")
        assertInvalidPoll("""{"server":"$base","loginName":"eleve","appPassword":""}""")
        assertInvalidPoll("""{"server":"$base","loginName":"  ","appPassword":"pw"}""")
        assertInvalidPoll("<html>error</html>")
    }

    @Test
    fun `parsePoll rejects a server on another origin`() {
        assertInvalidPoll(pollBody(server = "https://autre.example.test"))
        assertInvalidPoll(pollBody(server = "http://nuage.example.test"))
        assertInvalidPoll(pollBody(server = "https://nuage.example.test:8443"))
    }

    @Test
    fun `parsePoll rejects a tampered poll endpoint`() {
        assertInvalidPoll(
            pollBody(),
            session(pollEndpoint = "https://autre.example.test/login/v2/poll"),
        )
    }

    @Test
    fun `pollOutcome maps http 404 to pending`() {
        try {
            GlossariumClient.pollOutcome(session(), 404, "")
            fail("Expected LoginFlowPendingException")
        } catch (_: LoginFlowPendingException) {
            // Normal case while the user has not finished in the browser.
        }
    }

    @Test
    fun `pollOutcome parses a 200 response`() {
        val result = GlossariumClient.pollOutcome(session(), 200, pollBody())
        assertEquals("eleve", result.loginName)
        assertEquals("app-password-123", result.appPassword)
        assertEquals(base, result.serverUrl)
    }

    @Test
    fun `pollOutcome maps non-2xx statuses and html to ApiFailure`() {
        assertEquals(ApiFailure.Forbidden("Accès refusé"), failureOf(403, """{"error":"Accès refusé"}"""))
        assertEquals(ApiFailure.Server, failureOf(503, ""))
        assertEquals(ApiFailure.NotJson, failureOf(200, "<html>page de connexion</html>"))
    }

    private fun failureOf(status: Int, body: String): ApiFailure {
        try {
            GlossariumClient.pollOutcome(session(), status, body)
        } catch (e: ApiFailureException) {
            return e.failure
        }
        throw AssertionError("Expected ApiFailureException for status $status")
    }

    @Test
    fun `parsePoll keeps the app password characters untouched`() {
        val result = LoginFlowParser.parsePoll(session(), pollBody(appPassword = "AbC-123_xyz"))
        assertEquals("AbC-123_xyz", result.appPassword)
        assertTrue(result.appPassword.isNotEmpty())
    }
}
