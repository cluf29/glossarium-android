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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ch.cluf.glossarium.AppContainer
import ch.cluf.glossarium.R
import ch.cluf.glossarium.core.MascotMood
import ch.cluf.glossarium.core.canStartDailySession
import ch.cluf.glossarium.core.formatExamDate
import ch.cluf.glossarium.core.pickIndex
import ch.cluf.glossarium.data.api.ApiFailure
import ch.cluf.glossarium.data.api.HomeGate
import ch.cluf.glossarium.data.api.HomeSummary
import ch.cluf.glossarium.ui.components.GamificationCard
import ch.cluf.glossarium.ui.components.MascotBubble
import ch.cluf.glossarium.ui.components.mascotMessagesRes
import ch.cluf.glossarium.ui.message
import kotlinx.coroutines.CancellationException

private sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Loaded(val home: HomeSummary) : HomeUiState
    data class Failed(val failure: ApiFailure) : HomeUiState
}

/**
 * Student home (`GET /home`): gamification block (Coco, level + XP bar,
 * streak, badges), today's review count, new words, current lesson progress,
 * open session and the big Start/Continue button, the ready exam card, plus
 * shortcuts to the Mes leçons / Mes mots tabs and the entry to Réglages.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    bottomBar: @Composable () -> Unit,
    onStartQuiz: () -> Unit,
    onStartExam: (Int) -> Unit,
    onOpenLessons: () -> Unit,
    onOpenWords: () -> Unit,
    onOpenSettings: () -> Unit,
    onUnauthorized: () -> Unit,
) {
    var reloadToken by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<HomeUiState>(HomeUiState.Loading) }

    LaunchedEffect(reloadToken) {
        state = HomeUiState.Loading
        val api = container.clientOrNull()
        if (api == null) {
            onUnauthorized()
            return@LaunchedEffect
        }
        try {
            state = HomeUiState.Loaded(api.getHome())
        } catch (c: CancellationException) {
            throw c
        } catch (e: Throwable) {
            val failure = ApiFailure.fromException(e)
            if (failure == ApiFailure.Unauthorized) {
                onUnauthorized()
            } else {
                state = HomeUiState.Failed(failure)
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.home_title)) },
                actions = {
                    TextButton(onClick = onOpenSettings) {
                        Text(stringResource(R.string.settings_title))
                    }
                },
            )
        },
        bottomBar = bottomBar,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
        ) {
            when (val current = state) {
                HomeUiState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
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

                is HomeUiState.Failed -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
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
                }

                is HomeUiState.Loaded -> HomeContent(
                    home = current.home,
                    onStartQuiz = onStartQuiz,
                    onStartExam = onStartExam,
                    onOpenLessons = onOpenLessons,
                    onOpenWords = onOpenWords,
                )
            }
        }
    }
}

@Composable
private fun HomeContent(
    home: HomeSummary,
    onStartQuiz: () -> Unit,
    onStartExam: (Int) -> Unit,
    onOpenLessons: () -> Unit,
    onOpenWords: () -> Unit,
) {
    val gamification = home.gamification
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (gamification != null) {
            MascotBubble(message = cocoHomeMessage(home))
            GamificationCard(gamification = gamification)
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_today_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )

                val showWork = home.openSession != null || !home.upToDate
                val gate = home.gate
                if (showWork) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CountTile(
                            count = home.dueToday,
                            label = pluralStringResource(R.plurals.home_due_label, home.dueToday),
                            container = MaterialTheme.colorScheme.primaryContainer,
                            content = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        CountTile(
                            count = home.newAvailable,
                            label = pluralStringResource(R.plurals.home_new_label, home.newAvailable),
                            container = MaterialTheme.colorScheme.tertiaryContainer,
                            content = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    home.currentLesson?.let { lesson ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = lesson.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(
                                    R.string.home_lesson_progress,
                                    lesson.seen,
                                    lesson.total,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val fraction = if (lesson.total > 0) {
                                (lesson.seen.toFloat() / lesson.total).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    home.openSession?.let { session ->
                        Text(
                            text = stringResource(
                                R.string.home_session_progress,
                                session.index,
                                session.total,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (
                        canStartDailySession(
                            hasExamGate = gate != null,
                            hasOpenSession = home.openSession != null,
                            dueToday = home.dueToday,
                        )
                    ) {
                        Button(
                            onClick = onStartQuiz,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    if (home.openSession != null) R.string.home_continue else R.string.home_start,
                                ),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                if (gate != null) {
                    ExamGateNotice(gate)
                } else if (!showWork) {
                    Text(
                        text = stringResource(R.string.home_up_to_date),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        home.examReady?.let { ready ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_exam_ready_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = ready.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.home_exam_ready_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { onStartExam(ready.lessonId) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (ready.open) R.string.exam_action_continue else R.string.exam_action_start,
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        Text(
            text = stringResource(
                R.string.home_totals,
                home.totals.seen,
                home.totals.words,
                home.totals.mastered,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            text = stringResource(R.string.home_lists_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        OutlinedButton(
            onClick = onOpenLessons,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            Text(
                text = stringResource(R.string.home_lessons),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        OutlinedButton(
            onClick = onOpenWords,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            Text(
                text = stringResource(R.string.home_words),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

/**
 * Exam gate message shown in the "Aujourd'hui" card: the exam card is the
 * action while the exam can be taken, otherwise the retry date is shown with
 * no action.
 */
@Composable
private fun ExamGateNotice(gate: HomeGate) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (gate.canRetry) {
            Text(
                text = stringResource(R.string.home_exam_gate_hint, gate.title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        } else {
            Text(
                text = stringResource(R.string.home_exam_gate_retry_tomorrow),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            val retryDate = formatExamDate(gate.retryFrom)
            if (retryDate.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.lessons_exam_retry_from, retryDate),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun cocoHomeMessage(home: HomeSummary): String {
    val gamification = home.gamification
    val showWork = home.openSession != null || !home.upToDate
    val streakCheer = if (gamification != null && gamification.streak >= 2) {
        stringResource(R.string.mascot_streak_cheer, gamification.streak)
    } else {
        null
    }
    val mood = if (showWork) MascotMood.SESSION else MascotMood.HOME
    val messages = stringArrayResource(mascotMessagesRes(mood))
    val seed = if (showWork) {
        home.dueToday + home.newAvailable
    } else {
        (gamification?.daysActive ?: 0) + (gamification?.sessionsFinished ?: 0)
    }
    return streakCheer ?: messages[pickIndex(seed, messages.size)]
}

@Composable
private fun CountTile(
    count: Int,
    label: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = container,
        contentColor = content,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}
