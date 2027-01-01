package ch.cluf.glossarium.data.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NextcloudUrlsTest {

    @Test
    fun `normalize trims whitespace and trailing slash`() {
        assertEquals(
            "https://nuage.example.test",
            GlossariumClient.normalizeBaseUrl("  https://nuage.example.test/  "),
        )
        assertEquals(
            "https://nuage.example.test",
            GlossariumClient.normalizeBaseUrl("https://nuage.example.test///"),
        )
    }

    @Test
    fun `normalize keeps a subpath without its trailing slash`() {
        assertEquals(
            "https://nuage.example.test/cloud",
            GlossariumClient.normalizeBaseUrl("https://nuage.example.test/cloud/"),
        )
    }

    @Test
    fun `normalize rejects non https urls`() {
        assertThrows(IllegalArgumentException::class.java) {
            GlossariumClient.normalizeBaseUrl("http://nuage.example.test")
        }
        assertThrows(IllegalArgumentException::class.java) {
            GlossariumClient.normalizeBaseUrl("nuage.example.test")
        }
    }

    @Test
    fun `normalize rejects empty and hostless urls`() {
        assertThrows(IllegalArgumentException::class.java) {
            GlossariumClient.normalizeBaseUrl("   ")
        }
        assertThrows(IllegalArgumentException::class.java) {
            GlossariumClient.normalizeBaseUrl("https://")
        }
        assertThrows(IllegalArgumentException::class.java) {
            GlossariumClient.normalizeBaseUrl("https://nuage example.test")
        }
    }

    @Test
    fun `api url targets the glossarium v1 prefix`() {
        val client = GlossariumClient("https://nuage.example.test")
        assertEquals(
            "https://nuage.example.test/index.php/apps/glossarium/api/v1/home",
            client.apiUrl("/home"),
        )
    }

    @Test
    fun `api url keeps a Nextcloud subpath`() {
        val client = GlossariumClient("https://nuage.example.test/cloud/")
        assertEquals(
            "https://nuage.example.test/cloud/index.php/apps/glossarium/api/v1/home",
            client.apiUrl("/home"),
        )
    }

    @Test
    fun `api url requires a leading slash path`() {
        val client = GlossariumClient("https://nuage.example.test")
        assertThrows(IllegalArgumentException::class.java) {
            client.apiUrl("home")
        }
    }
}
