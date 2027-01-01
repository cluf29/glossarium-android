package ch.cluf.glossarium.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ch.cluf.glossarium.AppContainer
import ch.cluf.glossarium.R
import ch.cluf.glossarium.core.WordEntry
import ch.cluf.glossarium.core.WordGroup
import ch.cluf.glossarium.core.WordState
import ch.cluf.glossarium.core.groupWordsByLesson
import ch.cluf.glossarium.data.api.ApiFailure
import ch.cluf.glossarium.tts.Speaker
import ch.cluf.glossarium.ui.components.FailureState
import ch.cluf.glossarium.ui.components.LoadingState
import kotlinx.coroutines.CancellationException
import java.time.LocalDate

private sealed interface WordsUiState {
    data object Loading : WordsUiState
    data class Loaded(val groups: List<WordGroup>) : WordsUiState
    data class Failed(val failure: ApiFailure) : WordsUiState
}

/**
 * Mes mots (`GET /lessons` then every `GET /lessons/{id}` in parallel, through
 * the shared in-memory library): every accessible word grouped by lesson,
 * including unseen words (« À découvrir »), with readable state, translation,
 * optional example and the English TTS Listen button when available.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordsScreen(
    container: AppContainer,
    bottomBar: @Composable () -> Unit,
    onUnauthorized: () -> Unit,
) {
    val context = LocalContext.current
    val speaker = remember { Speaker(context) }
    DisposableEffect(Unit) {
        onDispose { speaker.release() }
    }

    var reloadToken by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<WordsUiState>(WordsUiState.Loading) }

    LaunchedEffect(reloadToken) {
        state = WordsUiState.Loading
        val api = container.clientOrNull()
        if (api == null) {
            onUnauthorized()
            return@LaunchedEffect
        }
        try {
            val details = container.library.refresh(api)
            state = WordsUiState.Loaded(groupWordsByLesson(details, LocalDate.now()))
        } catch (c: CancellationException) {
            throw c
        } catch (e: Throwable) {
            val failure = ApiFailure.fromException(e)
            if (failure == ApiFailure.Unauthorized) {
                onUnauthorized()
            } else {
                state = WordsUiState.Failed(failure)
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.home_words)) },
            )
        },
        bottomBar = bottomBar,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (val current = state) {
                WordsUiState.Loading -> LoadingState(stringResource(R.string.words_loading))
                is WordsUiState.Failed -> FailureState(
                    failure = current.failure,
                    onRetry = { reloadToken++ },
                )
                is WordsUiState.Loaded -> WordsContent(
                    groups = current.groups,
                    speaker = speaker,
                )
            }
        }
    }
}

@Composable
private fun WordsContent(
    groups: List<WordGroup>,
    speaker: Speaker,
) {
    if (groups.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.words_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        groups.forEach { group ->
            item(key = "lesson-${group.lessonId}") {
                LessonHeader(group)
            }
            items(group.words, key = { entry -> entry.word.id }) { entry ->
                WordCard(entry = entry, speaker = speaker)
            }
        }
    }
}

@Composable
private fun LessonHeader(group: WordGroup) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = group.title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(
                R.string.words_seen_progress,
                group.seenCount,
                group.totalCount,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WordCard(
    entry: WordEntry,
    speaker: Speaker,
) {
    val word = entry.word
    val exampleSource = word.exampleSource?.takeIf { it.isNotBlank() }
    val exampleTarget = word.exampleTarget?.takeIf { it.isNotBlank() }

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = word.sourceText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = word.targetText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (exampleSource != null) {
                    Text(
                        text = exampleSource,
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (exampleTarget != null) {
                    Text(
                        text = exampleTarget,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WordStateBadge(entry.state)
                if (speaker.available && word.sourceText.isNotBlank()) {
                    OutlinedButton(
                        onClick = { speaker.speak(word.sourceText) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.quiz_listen))
                    }
                }
            }
        }
    }
}

@Composable
private fun WordStateBadge(state: WordState) {
    val container = when (state) {
        WordState.TO_DISCOVER -> MaterialTheme.colorScheme.surfaceVariant
        WordState.DUE -> MaterialTheme.colorScheme.errorContainer
        WordState.LEARNING -> MaterialTheme.colorScheme.primaryContainer
        WordState.MASTERED -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val content = when (state) {
        WordState.TO_DISCOVER -> MaterialTheme.colorScheme.onSurfaceVariant
        WordState.DUE -> MaterialTheme.colorScheme.onErrorContainer
        WordState.LEARNING -> MaterialTheme.colorScheme.onPrimaryContainer
        WordState.MASTERED -> MaterialTheme.colorScheme.onTertiaryContainer
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = container,
        contentColor = content,
    ) {
        Text(
            text = stringResource(state.labelRes()),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@StringRes
private fun WordState.labelRes(): Int = when (this) {
    WordState.TO_DISCOVER -> R.string.word_state_to_discover
    WordState.DUE -> R.string.word_state_due
    WordState.LEARNING -> R.string.word_state_learning
    WordState.MASTERED -> R.string.word_state_mastered
}
