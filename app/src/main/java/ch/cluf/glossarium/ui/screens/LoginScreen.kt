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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ch.cluf.glossarium.AppContainer
import ch.cluf.glossarium.R
import ch.cluf.glossarium.data.net.GlossariumClient
import ch.cluf.glossarium.data.net.LoginFlowPolling
import ch.cluf.glossarium.data.net.PendingLoginFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Nextcloud sign-in screen: the user enters the server URL, the app starts
 * Login Flow v2 and opens the system browser. The pending flow is persisted in
 * [AppPrefs] so it survives a pause, an activity recreation or a process
 * restart. Polling runs on its own IO scope driven by the lifecycle (an
 * immediate poll on ON_RESUME, then every 2 s while the screen is in the
 * foreground; HTTP 404 means still waiting); the "J'ai autorisé — continuer"
 * button forces an immediate poll.
 */
@Composable
fun LoginScreen(
    container: AppContainer,
    @StringRes notice: Int?,
    onConnected: () -> Unit,
) {
    val prefs = container.prefs
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val currentOnConnected by rememberUpdatedState(onConnected)

    var url by rememberSaveable { mutableStateOf(prefs.nextcloudUrl.orEmpty()) }
    var errorRes by rememberSaveable { mutableStateOf<Int?>(null) }
    var starting by remember { mutableStateOf(false) }
    // AppPrefs is the single source of truth: a recreated screen or a
    // restarted process resumes the waiting flow where it stopped.
    var pending by remember { mutableStateOf(prefs.pendingLoginFlow) }

    // Polling is scheduled on its own IO scope, not on the Compose frame
    // clock, so a paused composition cannot keep it from running on return.
    val pollScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    val pollTriggers = remember { Channel<Unit>(Channel.CONFLATED) }
    DisposableEffect(Unit) {
        onDispose { pollScope.cancel() }
    }

    fun handlePollResult(result: LoginFlowPolling.LoopResult) {
        when (result) {
            LoginFlowPolling.LoopResult.TimedOut -> {
                prefs.pendingLoginFlow = null
                pending = null
                errorRes = R.string.login_error_timeout
            }

            is LoginFlowPolling.LoopResult.Decided -> when (val outcome = result.outcome) {
                is LoginFlowPolling.Outcome.Authorized -> {
                    // saveLink also clears the persisted pending flow.
                    prefs.saveLink(
                        outcome.credentials.serverUrl,
                        outcome.credentials.loginName,
                        outcome.credentials.appPassword,
                    )
                    pending = null
                    errorRes = null
                    currentOnConnected()
                }

                LoginFlowPolling.Outcome.Failed -> {
                    prefs.pendingLoginFlow = null
                    pending = null
                    errorRes = R.string.login_error_failed
                }

                LoginFlowPolling.Outcome.Pending -> Unit
            }
        }
    }

    DisposableEffect(lifecycleOwner, pending) {
        val flow = pending
        if (flow == null) {
            onDispose { }
        } else {
            var job: Job? = null

            fun startPolling() {
                if (job != null) {
                    // Already polling (e.g. resumed without a pause): poll now.
                    pollTriggers.trySend(Unit)
                    return
                }
                // Drop stale triggers so this loop starts with one immediate poll.
                while (pollTriggers.tryReceive().isSuccess) {
                    // Drain.
                }
                job = pollScope.launch {
                    val result = LoginFlowPolling.pollUntilDecided(
                        poll = { GlossariumClient.pollLoginFlow(flow.toSession()) },
                        triggers = pollTriggers,
                    )
                    withContext(Dispatchers.Main) {
                        handlePollResult(result)
                    }
                }
            }

            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    // Returning from the browser: poll right away.
                    Lifecycle.Event.ON_RESUME -> startPolling()
                    // Browser in the foreground: stop the 2 s loop until we resume.
                    Lifecycle.Event.ON_PAUSE -> {
                        job?.cancel()
                        job = null
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                startPolling()
            }
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                job?.cancel()
            }
        }
    }

    fun cancelPending() {
        prefs.pendingLoginFlow = null
        pending = null
        errorRes = null
    }

    fun startLogin() {
        if (starting || pending != null) return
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
                val flow = PendingLoginFlow(
                    serverUrl = session.serverUrl,
                    pollEndpoint = session.pollEndpoint,
                    token = session.token,
                )
                // Persist before leaving for the browser: the pending flow
                // survives the pause and any process restart while it is open.
                prefs.pendingLoginFlow = flow
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, loginUri))
                } catch (_: Throwable) {
                    prefs.pendingLoginFlow = null
                    errorRes = R.string.login_browser_error
                    return@launch
                }
                url = cleanUrl
                pending = flow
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

            val waitingFlow = pending
            if (waitingFlow != null) {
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
                            text = waitingFlow.serverUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = { pollTriggers.trySend(Unit) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.login_continue))
                        }
                        TextButton(onClick = { cancelPending() }) {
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
