package ch.cluf.glossarium.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ch.cluf.glossarium.AppContainer
import ch.cluf.glossarium.R
import ch.cluf.glossarium.core.BoxStage
import ch.cluf.glossarium.core.ExamUiState
import ch.cluf.glossarium.core.boxCounts
import ch.cluf.glossarium.core.currentLessonId
import ch.cluf.glossarium.core.examUiState
import ch.cluf.glossarium.core.formatExamDate
import ch.cluf.glossarium.data.api.ApiFailure
import ch.cluf.glossarium.data.api.LessonExam
import ch.cluf.glossarium.data.api.LessonProgress
import ch.cluf.glossarium.data.api.ProgressSummary
import ch.cluf.glossarium.data.api.ProgressTotals
import ch.cluf.glossarium.ui.components.FailureState
import ch.cluf.glossarium.ui.components.LoadingState
import kotlinx.coroutines.CancellationException

private sealed interface LessonsUiState {
    data object Loading : LessonsUiState
    data class Loaded(val progress: ProgressSummary) : LessonsUiState
    data class Failed(val failure: ApiFailure) : LessonsUiState
}

/**
 * Mes leçons (`GET /progress` only): global progress synthesis (seen/total,
 * due today, mastered, readable box stages), validated-lesson count, then one
 * card per accessible lesson with the current lesson highlighted and its exam
 * state (locked / ready / open / blocked until tomorrow / validated). No
 * separate progress screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonsScreen(
    container: AppContainer,
    bottomBar: @Composable () -> Unit,
    onStartExam: (Int) -> Unit,
    onUnauthorized: () -> Unit,
) {
    var reloadToken by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<LessonsUiState>(LessonsUiState.Loading) }

    LaunchedEffect(reloadToken) {
        state = LessonsUiState.Loading
        val api = container.clientOrNull()
        if (api == null) {
            onUnauthorized()
            return@LaunchedEffect
        }
        try {
            state = LessonsUiState.Loaded(api.getProgress())
        } catch (c: CancellationException) {
            throw c
        } catch (e: Throwable) {
            val failure = ApiFailure.fromException(e)
            if (failure == ApiFailure.Unauthorized) {
                onUnauthorized()
            } else {
                state = LessonsUiState.Failed(failure)
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.home_lessons)) },
            )
        },
        bottomBar = bottomBar,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
        ) {
            when (val current = state) {
                LessonsUiState.Loading -> LoadingState(stringResource(R.string.lessons_loading))
                is LessonsUiState.Failed -> FailureState(
                    failure = current.failure,
                    onRetry = { reloadToken++ },
                )
                is LessonsUiState.Loaded -> LessonsContent(
                    progress = current.progress,
                    onStartExam = onStartExam,
                )
            }
        }
    }
}

@Composable
private fun LessonsContent(
    progress: ProgressSummary,
    onStartExam: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SummaryCard(progress.totals)

        if (progress.lessons.isEmpty()) {
            Text(
                text = stringResource(R.string.lessons_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            if (progress.lessons.any { it.exam != null }) {
                val validated = progress.lessons.count { it.exam?.validated == true }
                Text(
                    text = stringResource(
                        R.string.lessons_validated_count,
                        validated,
                        progress.lessons.size,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val currentId = currentLessonId(progress.lessons)
            progress.lessons.forEach { lesson ->
                LessonCard(
                    lesson = lesson,
                    isCurrent = lesson.lessonId == currentId,
                    onStartExam = onStartExam,
                )
            }
        }
    }
}

@Composable
private fun SummaryCard(totals: ProgressTotals) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.lessons_summary_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            val fraction = if (totals.total > 0) {
                (totals.seen.toFloat() / totals.total).coerceIn(0f, 1f)
            } else {
                0f
            }
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = stringResource(R.string.lessons_summary_seen, totals.seen, totals.total),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummaryTile(
                    count = totals.dueToday,
                    label = pluralStringResource(R.plurals.lessons_summary_due_label, totals.dueToday),
                    modifier = Modifier.weight(1f),
                )
                SummaryTile(
                    count = totals.mastered,
                    label = pluralStringResource(
                        R.plurals.lessons_summary_mastered_label,
                        totals.mastered,
                    ),
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = stringResource(R.string.lessons_boxes_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            boxCounts(totals.byBox).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(row.stage.labelRes()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = row.count.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryTile(
    count: Int,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineSmall,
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

@Composable
private fun LessonCard(
    lesson: LessonProgress,
    isCurrent: Boolean,
    onStartExam: (Int) -> Unit,
) {
    val modifier = Modifier.fillMaxWidth()
    if (isCurrent) {
        Card(
            modifier = modifier,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        ) {
            LessonCardBody(lesson, isCurrent, onStartExam)
        }
    } else {
        Card(modifier = modifier) {
            LessonCardBody(lesson, isCurrent, onStartExam)
        }
    }
}

@Composable
private fun LessonCardBody(
    lesson: LessonProgress,
    isCurrent: Boolean,
    onStartExam: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = lesson.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (isCurrent) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Text(
                        text = stringResource(R.string.lessons_current_badge),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        val fraction = if (lesson.total > 0) {
            (lesson.seen.toFloat() / lesson.total).coerceIn(0f, 1f)
        } else {
            0f
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(
                    R.string.words_seen_progress,
                    lesson.seen,
                    lesson.total,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (lesson.dueToday == 0) {
                    stringResource(R.string.lessons_due_none)
                } else {
                    pluralStringResource(
                        R.plurals.lessons_due_today,
                        lesson.dueToday,
                        lesson.dueToday,
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (lesson.dueToday > 0) FontWeight.SemiBold else FontWeight.Normal,
                color = if (lesson.dueToday > 0) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.End,
            )
        }

        lesson.exam?.let { exam ->
            ExamRow(
                exam = exam,
                lessonId = lesson.lessonId,
                onStartExam = onStartExam,
            )
        }
    }
}

@Composable
private fun ExamRow(
    exam: LessonExam,
    lessonId: Int,
    onStartExam: (Int) -> Unit,
) {
    val state = examUiState(exam)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (exam.validated) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ) {
                    Text(
                        text = stringResource(R.string.lessons_exam_validated_badge),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                val validatedDate = formatExamDate(exam.validatedAt)
                if (validatedDate.isNotEmpty()) {
                    Text(
                        text = validatedDate,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (exam.attempts > 0 && exam.bestPercent != null) {
            Text(
                text = stringResource(R.string.lessons_exam_best, exam.bestPercent),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when (state) {
            ExamUiState.OPEN -> OutlinedButton(
                onClick = { onStartExam(lessonId) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.exam_action_continue))
            }

            ExamUiState.VALIDATED -> OutlinedButton(
                onClick = { onStartExam(lessonId) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.exam_action_retake))
            }

            ExamUiState.READY -> Button(
                onClick = { onStartExam(lessonId) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.exam_action_ready))
            }

            ExamUiState.BLOCKED -> {
                Button(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.exam_action_retry_tomorrow))
                }
                val retryDate = formatExamDate(exam.retryFrom)
                if (retryDate.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.lessons_exam_retry_from, retryDate),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            ExamUiState.LOCKED -> Text(
                text = stringResource(R.string.exam_locked_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            ExamUiState.PATH_LOCKED -> Text(
                text = stringResource(R.string.lessons_exam_locked_previous),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            null -> Unit
        }
    }
}

@StringRes
private fun BoxStage.labelRes(): Int = when (this) {
    BoxStage.FIRST -> R.string.box_stage_1
    BoxStage.SECOND -> R.string.box_stage_2
    BoxStage.THIRD -> R.string.box_stage_3
    BoxStage.FOURTH -> R.string.box_stage_4
    BoxStage.MASTERED -> R.string.box_stage_5
}
