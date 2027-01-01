package ch.cluf.glossarium.settings

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SecretCipherTest {

    @Test
    fun `decrypt refuses a value without the encrypted prefix`() {
        assertNull(SecretCipher.decrypt("app-password-123"))
        assertNull(SecretCipher.decrypt(""))
        assertNull(SecretCipher.decrypt("v1:AAAA"))
        assertNull(SecretCipher.decrypt("enc:v2:AAAA"))
    }

    @Test
    fun `decrypt returns null for malformed or truncated encrypted payloads`() {
        assertNull(SecretCipher.decrypt("enc:v1:"))
        assertNull(SecretCipher.decrypt("enc:v1:not-base64!!"))
        assertNull(SecretCipher.decrypt("enc:v1:AAAA"))
    }

    @Test
    fun `unpack refuses values without the encrypted prefix`() {
        assertNull(SecretCipher.unpack("plain-password"))
        assertNull(SecretCipher.unpack(""))
        assertNull(SecretCipher.unpack("v1:AAAA"))
    }

    @Test
    fun `unpack returns null for invalid base64`() {
        assertNull(SecretCipher.unpack("enc:v1:%%%"))
    }

    @Test
    fun `wrap and unpack round trip the encrypted envelope`() {
        val payload = ByteArray(28) { (it + 1).toByte() }
        val stored = SecretCipher.wrap(payload)
        assertEquals("enc:v1:", stored.take(7))
        assertArrayEquals(payload, SecretCipher.unpack(stored))
    }
}
