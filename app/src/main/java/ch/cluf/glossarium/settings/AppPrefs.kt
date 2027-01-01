package ch.cluf.glossarium.settings

import android.content.Context
import ch.cluf.glossarium.data.net.PendingLoginFlow
import ch.cluf.glossarium.reminder.ReminderSchedule
import ch.cluf.glossarium.reminder.ReminderSettings

/**
 * App preferences in SharedPreferences("glossarium_prefs", MODE_PRIVATE):
 * `nextcloud_url`, `nextcloud_login`, `nextcloud_app_password` (encrypted)
 * and `linked`, the state of a Login Flow v2 in progress
 * (`login_flow_server`, `login_flow_poll_endpoint`, `login_flow_token`
 * encrypted) while the user authorises in the browser, plus the daily
 * reminder setting (`reminder_enabled`, `reminder_time` as `HH:mm`). No
 * lesson, word, progress or session is stored locally. No secret is ever
 * logged or exported.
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
     * Login Flow v2 waiting for the browser authorisation, persisted so polling
     * resumes when the user returns from the browser (recreated activity,
     * restarted process). Null when no flow is in progress or when the stored
     * values are incomplete or leave the stored HTTPS origin.
     */
    var pendingLoginFlow: PendingLoginFlow?
        get() = PendingLoginFlow.fromStored(
            prefs.getString(KEY_LOGIN_FLOW_SERVER, null),
            prefs.getString(KEY_LOGIN_FLOW_ENDPOINT, null),
            prefs.getString(KEY_LOGIN_FLOW_TOKEN, null)?.let { SecretCipher.decrypt(it) },
        )
        set(value) {
            val editor = prefs.edit()
            if (value == null) {
                editor.remove(KEY_LOGIN_FLOW_SERVER)
                    .remove(KEY_LOGIN_FLOW_ENDPOINT)
                    .remove(KEY_LOGIN_FLOW_TOKEN)
            } else {
                editor.putString(KEY_LOGIN_FLOW_SERVER, value.serverUrl)
                    .putString(KEY_LOGIN_FLOW_ENDPOINT, value.pollEndpoint)
                    .putString(KEY_LOGIN_FLOW_TOKEN, SecretCipher.encrypt(value.token))
            }
            // Synchronous write: the app goes to the browser right after saving,
            // and the poll must survive a process restart while it is open.
            editor.commit()
        }

    /** Daily local reminder setting (disabled by default, 18:00 by default). */
    var reminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_REMINDER_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_REMINDER_ENABLED, value).apply()
        }

    /** Daily reminder time in minutes since midnight; defaults to 18:00. */
    var reminderMinuteOfDay: Int
        get() = reminderSettings.minuteOfDay
        set(value) {
            prefs.edit()
                .putString(KEY_REMINDER_TIME, ReminderSchedule.formatTime(value))
                .apply()
        }

    val reminderSettings: ReminderSettings
        get() = ReminderSettings.fromStored(
            enabled = reminderEnabled,
            storedTime = prefs.getString(KEY_REMINDER_TIME, null),
        )

    /**
     * Saves the Login Flow v2 result atomically: URL entered by the user,
     * login name, encrypted app password and the linked flag. Clears the
     * pending Login Flow state at the same time.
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
            .remove(KEY_LOGIN_FLOW_SERVER)
            .remove(KEY_LOGIN_FLOW_ENDPOINT)
            .remove(KEY_LOGIN_FLOW_TOKEN)
            .commit()
    }

    /** Clears the URL, login, app password, linked flag and pending Login Flow (logout / HTTP 401). */
    fun clearLink() {
        prefs.edit()
            .remove(KEY_NEXTCLOUD_URL)
            .remove(KEY_LOGIN)
            .remove(KEY_APP_PASSWORD)
            .remove(KEY_LINKED)
            .remove(KEY_LOGIN_FLOW_SERVER)
            .remove(KEY_LOGIN_FLOW_ENDPOINT)
            .remove(KEY_LOGIN_FLOW_TOKEN)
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
        const val KEY_LOGIN_FLOW_SERVER = "login_flow_server"
        const val KEY_LOGIN_FLOW_ENDPOINT = "login_flow_poll_endpoint"
        const val KEY_LOGIN_FLOW_TOKEN = "login_flow_token"
        const val KEY_REMINDER_ENABLED = "reminder_enabled"
        const val KEY_REMINDER_TIME = "reminder_time"
    }
}
