package ch.cluf.glossarium.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ch.cluf.glossarium.AppContainer
import ch.cluf.glossarium.R
import ch.cluf.glossarium.settings.ConnectionState
import ch.cluf.glossarium.ui.screens.HomePreviewScreen
import ch.cluf.glossarium.ui.screens.LoginScreen

/**
 * Root switch between the Nextcloud sign-in screen and the step 1 home
 * preview. The connection state is derived from the stored preferences.
 */
@Composable
fun GlossariumAppRoot(container: AppContainer) {
    val prefs = container.prefs
    var connection by remember { mutableStateOf(prefs.connectionState) }
    var notice by remember { mutableStateOf<Int?>(null) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (connection) {
            is ConnectionState.Disconnected -> LoginScreen(
                container = container,
                notice = notice,
                onConnected = {
                    notice = null
                    connection = prefs.connectionState
                },
            )

            is ConnectionState.Connected -> HomePreviewScreen(
                container = container,
                onDisconnected = {
                    prefs.clearLink()
                    notice = null
                    connection = prefs.connectionState
                },
                onUnauthorized = {
                    prefs.clearLink()
                    notice = R.string.login_expired
                    connection = prefs.connectionState
                },
            )
        }
    }
}
