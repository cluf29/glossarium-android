package ch.cluf.glossarium.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import ch.cluf.glossarium.AppContainer
import ch.cluf.glossarium.R
import ch.cluf.glossarium.data.api.ApiFailure
import ch.cluf.glossarium.settings.ConnectionState
import ch.cluf.glossarium.ui.message
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface HomePreviewState {
    data object Loading : HomePreviewState
    data class Loaded(val raw: String) : HomePreviewState
    data class Failed(val failure: ApiFailure) : HomePreviewState
}

/**
 * Step 1 home preview: calls `GET /api/v1/home` with the stored connection
 * and shows the raw JSON response (or the mapped error). The real student
 * home screen replaces this in step 2. A 401 clears the link and returns to
 * the sign-in screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomePreviewScreen(
    container: AppContainer,
    onDisconnected: () -> Unit,
    onUnauthorized: () -> Unit,
) {
    val prefs = container.prefs
    val connected = remember { prefs.connectionState as? ConnectionState.Connected }
    var reloadToken by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<HomePreviewState>(HomePreviewState.Loading) }
    var confirmLogout by remember { mutableStateOf(false) }

    LaunchedEffect(reloadToken) {
        state = HomePreviewState.Loading
        val client = container.clientOrNull()
        if (client == null) {
            onDisconnected()
            return@LaunchedEffect
        }
        try {
            val raw = withContext(Dispatchers.IO) { client.getHomeRaw() }
            state = HomePreviewState.Loaded(raw)
        } catch (c: CancellationException) {
            throw c
        } catch (e: Throwable) {
            val failure = ApiFailure.fromException(e)
            if (failure == ApiFailure.Unauthorized) {
                onUnauthorized()
            } else {
                state = HomePreviewState.Failed(failure)
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.home_title)) },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            connected?.let { connection ->
                Text(
                    text = stringResource(
                        R.string.home_connected_as,
                        connection.serverUrl,
                        connection.loginName,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            when (val current = state) {
                HomePreviewState.Loading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = stringResource(R.string.home_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                is HomePreviewState.Failed -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = current.failure.message(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                    Button(
                        onClick = { reloadToken++ },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.action_retry))
                    }
                }

                is HomePreviewState.Loaded -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_raw_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        SelectionContainer {
                            Text(
                                text = current.raw,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { reloadToken++ },
                    enabled = state != HomePreviewState.Loading,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.home_reload))
                }
                TextButton(
                    onClick = { confirmLogout = true },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.home_logout))
                }
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text(stringResource(R.string.home_logout_title)) },
            text = { Text(stringResource(R.string.home_logout_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    prefs.clearLink()
                    onDisconnected()
                }) {
                    Text(stringResource(R.string.home_logout_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
