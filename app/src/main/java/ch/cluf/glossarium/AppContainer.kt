package ch.cluf.glossarium

import android.content.Context
import ch.cluf.glossarium.data.library.LibraryRepository
import ch.cluf.glossarium.data.net.GlossariumClient
import ch.cluf.glossarium.settings.AppPrefs
import ch.cluf.glossarium.settings.ConnectionState

/**
 * Process-wide singleton wiring preferences, the Nextcloud client and the
 * in-memory library (no content stored on disk). UI code calls
 * `AppContainer.get(context)`; [GlossariumClient] API calls switch to
 * `Dispatchers.IO` themselves.
 */
class AppContainer private constructor(context: Context) {
    private val appContext = context.applicationContext

    val prefs: AppPrefs = AppPrefs(appContext)

    /** Accessible words kept in memory for the quiz feedback and the word lists. */
    val library: LibraryRepository = LibraryRepository()

    /**
     * Blocking API client for the stored connection, or null when
     * disconnected (no URL, login or decryptable app password).
     */
    fun clientOrNull(): GlossariumClient? {
        val state = prefs.connectionState as? ConnectionState.Connected ?: return null
        val password = prefs.appPassword ?: return null
        return GlossariumClient(state.serverUrl, state.loginName, password)
    }

    companion object {
        @Volatile
        private var instance: AppContainer? = null

        fun get(context: Context): AppContainer =
            instance ?: synchronized(this) {
                instance ?: AppContainer(context.applicationContext).also { instance = it }
            }
    }
}
