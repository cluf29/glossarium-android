package ch.cluf.glossarium.settings

import android.content.Context

/**
 * App preferences in SharedPreferences("glossarium_prefs", MODE_PRIVATE):
 * only `nextcloud_url`, `nextcloud_login`, `nextcloud_app_password` (encrypted)
 * and `linked`. No lesson, word, progress or session is stored locally.
 * No secret is ever logged or exported.
 */
class AppPrefs(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var nextcloudUrl: String?
        get() = prefs.getString(KEY_NEXTCLOUD_URL, null)
        set(value) {
            val normalized = value?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
            prefs.edit().putNullableString(KEY_NEXTCLOUD_URL, normalized).apply()
        }

    var login: String?
        get() = prefs.getString(KEY_LOGIN, null)
        set(value) {
            val normalized = value?.trim()?.takeIf { it.isNotEmpty() }
            prefs.edit().putNullableString(KEY_LOGIN, normalized).apply()
        }

    /** Nextcloud app password, encrypted at rest with an Android Keystore key. */
    var appPassword: String?
        get() = prefs.getString(KEY_APP_PASSWORD, null)?.let { SecretCipher.decrypt(it) }
        set(value) {
            val normalized = value?.takeIf { it.isNotEmpty() }?.let { SecretCipher.encrypt(it) }
            prefs.edit().putNullableString(KEY_APP_PASSWORD, normalized).apply()
        }

    var linked: Boolean
        get() = prefs.getBoolean(KEY_LINKED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_LINKED, value).apply()
        }

    /** Connection state derived from the stored link flag and credentials. */
    val connectionState: ConnectionState
        get() = ConnectionState.resolve(linked, nextcloudUrl, login, appPassword)

    /**
     * Saves the Login Flow v2 result atomically: URL entered by the user,
     * login name, encrypted app password and the linked flag.
     */
    fun saveLink(serverUrl: String, loginName: String, appPassword: String) {
        val normalizedUrl = serverUrl.trim().trimEnd('/')
        val normalizedLogin = loginName.trim()
        val encrypted = SecretCipher.encrypt(appPassword)
        prefs.edit()
            .putString(KEY_NEXTCLOUD_URL, normalizedUrl)
            .putString(KEY_LOGIN, normalizedLogin)
            .putString(KEY_APP_PASSWORD, encrypted)
            .putBoolean(KEY_LINKED, true)
            .commit()
    }

    /** Clears the URL, login, app password and linked flag (logout / HTTP 401). */
    fun clearLink() {
        prefs.edit()
            .remove(KEY_NEXTCLOUD_URL)
            .remove(KEY_LOGIN)
            .remove(KEY_APP_PASSWORD)
            .remove(KEY_LINKED)
            .commit()
    }

    private fun android.content.SharedPreferences.Editor.putNullableString(
        key: String,
        value: String?,
    ): android.content.SharedPreferences.Editor =
        if (value == null) remove(key) else putString(key, value)

    companion object {
        const val PREFS_NAME = "glossarium_prefs"
        const val KEY_NEXTCLOUD_URL = "nextcloud_url"
        const val KEY_LOGIN = "nextcloud_login"
        const val KEY_APP_PASSWORD = "nextcloud_app_password"
        const val KEY_LINKED = "linked"
    }
}
