package ch.cluf.glossarium.settings

/**
 * Connection state derived from the stored values: the `linked` flag, an
 * HTTPS server URL, a non-blank login and a non-blank (decrypted) app
 * password. Pure so the rule is unit-tested on the JVM; SharedPreferences and
 * the Android Keystore themselves are Android-only.
 */
sealed interface ConnectionState {
    data object Disconnected : ConnectionState

    data class Connected(val serverUrl: String, val loginName: String) : ConnectionState

    companion object {
        fun resolve(
            linked: Boolean,
            serverUrl: String?,
            loginName: String?,
            appPassword: String?,
        ): ConnectionState {
            if (!linked) return Disconnected
            val url = serverUrl?.trim()?.trimEnd('/').orEmpty()
            val login = loginName?.trim().orEmpty()
            if (!url.startsWith("https://", ignoreCase = true)) return Disconnected
            if (login.isEmpty() || appPassword.isNullOrEmpty()) return Disconnected
            return Connected(serverUrl = url, loginName = login)
        }
    }
}
