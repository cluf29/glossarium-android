package ch.cluf.glossarium.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ch.cluf.glossarium.AppContainer
import ch.cluf.glossarium.R
import ch.cluf.glossarium.data.net.GlossariumClient
import ch.cluf.glossarium.data.net.LoginFlowPendingException
import ch.cluf.glossarium.data.net.LoginFlowSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val POLL_INTERVAL_MS = 2_000L
private const val MAX_POLL_ATTEMPTS = 60 // ~2 minutes

/** Sentinel meaning "no Login Flow in progress"; keeps the saved state non-null. */
private val NoPendingSession = LoginFlowSession("", "", "", "")

private val LoginFlowSessionSaver: Saver<LoginFlowSession, Any> = Saver(
    save = { session ->
        if (session.token.isEmpty()) {
            emptyList<String>()
        } else {
            listOf(session.serverUrl, session.loginUrl, session.pollEndpoint, session.token)
        }
    },
    restore = { saved ->
        val parts = saved as? List<*>
        if (parts == null || parts.size != 4) {
            NoPendingSession
        } else {
            val serverUrl = parts[0] as? String
            val loginUrl = parts[1] as? String
            val pollEndpoint = parts[2] as? String
            val token = parts[3] as? String
            if (serverUrl == null || loginUrl == null || pollEndpoint == null || token == null) {
                NoPendingSession
            } else {
                LoginFlowSession(serverUrl, loginUrl, pollEndpoint, token)
            }
        }
    },
)

/**
 * Nextcloud sign-in screen: the user enters the server URL, the app starts
 * Login Flow v2 and opens the system browser; the poll endpoint is queried
 * every 2 s until the user grants access (HTTP 404 means still waiting).
 */
@Composable
fun LoginScreen(
    container: AppContainer,
    @StringRes notice: Int?,
    onConnected: () -> Unit,
) {
    val prefs = container.prefs
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var url by rememberSaveable { mutableStateOf(prefs.nextcloudUrl.orEmpty()) }
    var errorRes by rememberSaveable { mutableStateOf<Int?>(null) }
    var starting by remember { mutableStateOf(false) }
    var pending by rememberSaveable(stateSaver = LoginFlowSessionSaver) {
        mutableStateOf(NoPendingSession)
    }
    val waiting = pending.token.isNotEmpty()

    // Polls the Login Flow endpoint while the user signs in in the browser.
    LaunchedEffect(pending.token) {
        if (pending.token.isEmpty()) return@LaunchedEffect
        val session = pending
        var attempts = 0
        while (isActive && attempts < MAX_POLL_ATTEMPTS) {
            delay(POLL_INTERVAL_MS)
            attempts++
            try {
                val credentials = withContext(Dispatchers.IO) {
                    GlossariumClient.pollLoginFlow(session)
                }
                prefs.saveLink(credentials.serverUrl, credentials.loginName, credentials.appPassword)
                pending = NoPendingSession
                onConnected()
                return@LaunchedEffect
            } catch (c: CancellationException) {
                throw c
            } catch (_: LoginFlowPendingException) {
                // Still waiting for the user in the browser (HTTP 404).
            } catch (_: Throwable) {
                pending = NoPendingSession
                errorRes = R.string.login_error_failed
                return@LaunchedEffect
            }
        }
        if (isActive) {
            pending = NoPendingSession
            errorRes = R.string.login_error_timeout
        }
    }

    fun startLogin() {
        if (starting || waiting) return
        val cleanUrl = runCatching { GlossariumClient.normalizeBaseUrl(url) }.getOrNull()
        if (cleanUrl == null) {
            errorRes = R.string.login_url_invalid
            return
        }
        errorRes = null
        starting = true
        scope.launch {
            try {
                val session = try {
                    withContext(Dispatchers.IO) { GlossariumClient.startLoginFlow(cleanUrl) }
                } catch (c: CancellationException) {
                    throw c
                } catch (_: Throwable) {
                    errorRes = R.string.login_error_start
                    return@launch
                }
                val loginUri = Uri.parse(session.loginUrl)
                if (!loginUri.scheme.equals("https", ignoreCase = true) || loginUri.host.isNullOrBlank()) {
                    errorRes = R.string.login_browser_error
                    return@launch
                }
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, loginUri))
                } catch (_: Throwable) {
                    errorRes = R.string.login_browser_error
                    return@launch
                }
                url = cleanUrl
                pending = session
            } finally {
                starting = false
            }
        }
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.login_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            notice?.let { messageRes ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(messageRes),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            errorRes?.let { messageRes ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(messageRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            if (waiting) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                        Text(
                            text = stringResource(R.string.login_waiting),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = pending.serverUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        TextButton(onClick = {
                            pending = NoPendingSession
                            errorRes = null
                        }) {
                            Text(stringResource(R.string.login_cancel))
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(stringResource(R.string.login_server_label)) },
                    placeholder = { Text(stringResource(R.string.login_server_placeholder)) },
                    singleLine = true,
                    enabled = !starting,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (starting) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = stringResource(R.string.login_starting),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Button(
                        onClick = { startLogin() },
                        enabled = url.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.login_connect),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
    }
}
