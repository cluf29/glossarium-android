package ch.cluf.glossarium.settings

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts secrets at rest (Nextcloud app password, pending login flow token)
 * with a non-exportable AES-256-GCM key stored in the Android Keystore.
 * Stored values always carry the `enc:v1:` prefix (IV + ciphertext, Base64);
 * any value without that prefix is refused, never returned as plaintext.
 */
internal object SecretCipher {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "glossarium_prefs_key"
    private const val PREFIX = "enc:v1:"
    private const val IV_LENGTH = 12
    private const val TAG_BITS = 128
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val packed = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, packed, 0, iv.size)
        System.arraycopy(ciphertext, 0, packed, iv.size, ciphertext.size)
        return wrap(packed)
    }

    /**
     * Returns the decrypted secret, or null when the stored value lacks the
     * `enc:v1:` prefix or cannot be decrypted.
     */
    fun decrypt(stored: String): String? {
        val packed = unpack(stored) ?: return null
        if (packed.size <= IV_LENGTH) return null
        return try {
            val iv = packed.copyOfRange(0, IV_LENGTH)
            val ciphertext = packed.copyOfRange(IV_LENGTH, packed.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    /** Packs IV + ciphertext bytes into the stored `enc:v1:` envelope. */
    internal fun wrap(packed: ByteArray): String =
        PREFIX + Base64.getEncoder().encodeToString(packed)

    /** Unpacks the stored envelope, or null when the value is not `enc:v1:` Base64. */
    internal fun unpack(stored: String): ByteArray? {
        if (!stored.startsWith(PREFIX)) return null
        return try {
            Base64.getDecoder().decode(stored.removePrefix(PREFIX))
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }
}
