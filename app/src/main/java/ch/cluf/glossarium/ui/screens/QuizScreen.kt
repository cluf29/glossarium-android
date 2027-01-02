package ch.cluf.glossarium.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ch.cluf.glossarium.R
import ch.cluf.glossarium.core.MascotMood
import ch.cluf.glossarium.core.QuestionInstruction
import ch.cluf.glossarium.core.pickIndex
import ch.cluf.glossarium.core.questionHints
import ch.cluf.glossarium.core.streakText
import ch.cluf.glossarium.data.api.AnswerInput
import ch.cluf.glossarium.data.api.ApiFailure
import ch.cluf.glossarium.data.api.ExamGoal
import ch.cluf.glossarium.data.api.ExamSummary
import ch.cluf.glossarium.data.api.ExerciseKind
import ch.cluf.glossarium.data.api.QuestionDirection
import ch.cluf.glossarium.data.api.QuizQuestion
import ch.cluf.glossarium.data.api.SessionSummary
import ch.cluf.glossarium.quiz.QuizState
import ch.cluf.glossarium.quiz.QuizViewModel
import ch.cluf.glossarium.tts.Speaker
import ch.cluf.glossarium.ui.components.LevelBar
import ch.cluf.glossarium.ui.components.MascotBubble
import ch.cluf.glossarium.ui.components.mascotMessagesRes
import ch.cluf.glossarium.ui.message

private val CorrectGreen = Color(0xFF2E7D32)
private val WrongRed = Color(0xFFC62828)

private fun QuizState.failureOrNull(): ApiFailure? = when (this) {
    is QuizState.Error -> failure
    is QuizState.AnswerFailed -> failure
    else -> null
}

private fun QuizState.isActiveQuiz(): Boolean =
    this is QuizState.Question ||
        this is QuizState.Submitting ||
        this is QuizState.AnswerFailed ||
        this is QuizState.Resyncing ||
        this is QuizState.Feedback

private fun QuizState.questionOrNull(): QuizQuestion? = when (this) {
    is QuizState.Question -> question
    is QuizState.Submitting -> question
    is QuizState.AnswerFailed -> question
    is QuizState.Resyncing -> question
    is QuizState.Feedback -> question
    else -> null
}

private fun QuizState.isRetryQuestion(): Boolean = when (this) {
    is QuizState.Question -> isRetry
    is QuizState.Submitting -> isRetry
    is QuizState.AnswerFailed -> isRetry
    is QuizState.Resyncing -> isRetry
    is QuizState.Feedback -> isRetry
    else -> false
}

/**
 * Quiz/exam screen: one question per screen (QCM tiles, typed answer or
 * dictation read by TTS), immediate green/red feedback with the right answer
 * and optional example, Next, skipped feedback after a resync, end summary
 * (exam result, XP/level/streak, Coco, wrong words) and confirmed Quit
 * (server-kept session or exam attempt). TTS is optional and never blocking.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    viewModel: QuizViewModel,
    examLessonId: Int?,
    onGoLessons: () -> Unit,
    onGoHome: () -> Unit,
    onUnauthorized: () -> Unit,
) {
    val state = viewModel.state
    val isExam = examLessonId != null
    val context = LocalContext.current
    val speaker = remember { Speaker(context) }
    DisposableEffect(Unit) {
        onDispose { speaker.release() }
    }
    var confirmQuit by remember { mutableStateOf(false) }

    LaunchedEffect(examLessonId) {
        viewModel.startIfNeeded(examLessonId)
    }

    val stateFailure = state.failureOrNull()
    LaunchedEffect(stateFailure) {
        if (stateFailure == ApiFailure.Unauthorized) onUnauthorized()
    }

    val leaveToLessons: () -> Unit = {
        confirmQuit = false
        viewModel.leave()
        onGoLessons()
    }
    val leaveToHome: () -> Unit = {
        confirmQuit = false
        viewModel.leave()
        onGoHome()
    }
    val leave: () -> Unit = if (isExam) leaveToLessons else leaveToHome

    BackHandler {
        if (state.isActiveQuiz()) {
            confirmQuit = true
        } else {
            leave()
        }
    }

    val topTitle = if (isExam) {
        val lessonTitle = viewModel.examTitle
        if (lessonTitle.isNullOrBlank()) {
            stringResource(R.string.exam_title)
        } else {
            stringResource(R.string.exam_title_with_lesson, lessonTitle)
        }
    } else {
        stringResource(R.string.quiz_title)
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(topTitle) },
                navigationIcon = {
                    if (state.isActiveQuiz()) {
                        TextButton(onClick = { confirmQuit = true }) {
                            Text(stringResource(R.string.quiz_quit))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
        ) {
            when (val current = state) {
                QuizState.Idle,
                QuizState.Loading,
                -> CenteredPanel {
                    CircularProgressIndicator()
                    Text(
                        text = stringResource(R.string.quiz_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                is QuizState.Error -> CenteredPanel {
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
                        onClick = { viewModel.start() },
                        modifier = Modifier.heightIn(min = 52.dp),
                    ) {
                        Text(stringResource(R.string.action_retry))
                    }
                    TextButton(onClick = leave) {
                        Text(
                            stringResource(
                                if (isExam) R.string.quiz_back_lessons else R.string.quiz_back_home,
                            ),
                        )
                    }
                }

                QuizState.Empty -> CenteredPanel {
                    Text(
                        text = stringResource(
                            if (isExam) R.string.exam_cancelled_title else R.string.home_up_to_date,
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    if (isExam) {
                        Text(
                            text = stringResource(R.string.exam_lesson_unavailable),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Button(
                        onClick = leave,
                        modifier = Modifier.heightIn(min = 52.dp),
                    ) {
                        Text(
                            stringResource(
                                if (isExam) R.string.quiz_back_lessons else R.string.quiz_back_home,
                            ),
                        )
                    }
                }

                is QuizState.Summary -> SummaryContent(
                    summary = current.summary,
                    isExam = isExam,
                    speaker = speaker,
                    onGoLessons = leaveToLessons,
                    onGoHome = leaveToHome,
                )

                else -> ActiveQuiz(
                    state = current,
                    viewModel = viewModel,
                    speaker = speaker,
                    isExam = isExam,
                    examGoal = viewModel.examGoal,
                    onNext = viewModel::next,
                )
            }
        }
    }

    if (confirmQuit) {
        AlertDialog(
            onDismissRequest = { confirmQuit = false },
            title = {
                Text(
                    stringResource(
                        if (isExam) R.string.exam_quit_title else R.string.quiz_quit_title,
                    ),
                )
            },
            text = {
                Text(
                    stringResource(
                        if (isExam) R.string.exam_quit_body else R.string.quiz_quit_body,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = leave) {
                    Text(stringResource(R.string.quiz_quit_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmQuit = false }) {
                    Text(
                        stringResource(
                            if (isExam) R.string.exam_quit_cancel else R.string.quiz_quit_cancel,
                        ),
                    )
                }
            },
        )
    }
}

@Composable
private fun CenteredPanel(content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

@Composable
private fun ActiveQuiz(
    state: QuizState,
    viewModel: QuizViewModel,
    speaker: Speaker,
    isExam: Boolean,
    examGoal: ExamGoal?,
    onNext: () -> Unit,
) {
    val question = state.questionOrNull() ?: return
    val isRetry = state.isRetryQuestion()
    val spoken = question.spokenText?.takeIf { it.isNotBlank() }
    val hints = questionHints(question, isExam = isExam, speakerAvailable = speaker.available)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (isExam && examGoal != null) {
            Text(
                text = stringResource(R.string.exam_goal, examGoal.required, examGoal.total),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val fraction = if (question.total > 0) {
                (question.index.toFloat() / question.total).coerceIn(0f, 1f)
            } else {
                0f
            }
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.quiz_progress, question.index, question.total),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (isRetry) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ) {
                Text(
                    text = stringResource(R.string.quiz_retry_badge),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        Text(
            text = stringResource(
                when (hints.instruction) {
                    QuestionInstruction.QCM -> R.string.quiz_instruction_qcm
                    QuestionInstruction.DICTATION -> R.string.quiz_instruction_dictation
                    QuestionInstruction.TYPING -> R.string.quiz_instruction_typing
                },
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = question.prompt,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (hints.showPromptListen) {
                ListenButton(speaker = speaker, text = question.prompt)
            }
        }

        // Dictation: read the English word once when the question appears, then
        // let the child replay it with the big Listen button. Exam questions
        // stay silent until the feedback, where listening is the hint after a
        // mistake. `spokenText` is only ever passed to TTS, never rendered.
        if (hints.autoSpeakDictation && spoken != null) {
            LaunchedEffect(question.wordId, question.index, speaker.available) {
                speaker.speak(spoken)
            }
        }
        if (hints.showDictationListen && spoken != null) {
            OutlinedButton(
                onClick = { speaker.speak(spoken) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            ) {
                Text(
                    text = stringResource(R.string.quiz_listen),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        when (state) {
            is QuizState.Question -> {
                if (question.exercise == ExerciseKind.QCM) {
                    QcmOptions(
                        question = question,
                        selectedOption = null,
                        enabled = true,
                        onSelect = { wordId -> viewModel.submit(AnswerInput.Option(wordId)) },
                    )
                } else {
                    TypingQuestion(
                        question = question,
                        onSubmit = { text -> viewModel.submit(AnswerInput.Text(text)) },
                    )
                }
            }

            is QuizState.Submitting -> {
                AnswerDisplay(question, state.answer)
                ProgressNote(stringResource(R.string.quiz_submitting))
            }

            is QuizState.AnswerFailed -> {
                AnswerDisplay(question, state.answer)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = state.failure.message(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                Button(
                    onClick = { viewModel.retryAfterFailure() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                ) {
                    Text(
                        text = stringResource(R.string.action_retry),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }

            is QuizState.Resyncing -> {
                AnswerDisplay(question, state.answer)
                ProgressNote(stringResource(R.string.quiz_resyncing))
            }

            is QuizState.Feedback -> FeedbackContent(
                state = state,
                viewModel = viewModel,
                speaker = speaker,
                isExam = isExam,
                onNext = onNext,
            )

            else -> Unit
        }
    }
}

@Composable
private fun ProgressNote(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun QcmOptions(
    question: QuizQuestion,
    selectedOption: Int?,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        question.options.forEach { option ->
            OptionTile(
                text = option.text,
                selected = option.wordId == selectedOption,
                enabled = enabled,
                onClick = { onSelect(option.wordId) },
            )
        }
    }
}

@Composable
private fun OptionTile(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AnswerDisplay(question: QuizQuestion, answer: AnswerInput) {
    if (question.exercise == ExerciseKind.QCM) {
        QcmOptions(
            question = question,
            selectedOption = (answer as? AnswerInput.Option)?.wordId,
            enabled = false,
            onSelect = {},
        )
    } else {
        OutlinedTextField(
            value = (answer as? AnswerInput.Text)?.value.orEmpty(),
            onValueChange = {},
            enabled = false,
            singleLine = true,
            label = { Text(stringResource(R.string.quiz_typing_label)) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TypingQuestion(
    question: QuizQuestion,
    onSubmit: (String) -> Unit,
) {
    var typing by rememberSaveable(question.wordId, question.index) { mutableStateOf("") }
    val trimmed = typing.trim()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = typing,
            onValueChange = { typing = it },
            label = { Text(stringResource(R.string.quiz_typing_label)) },
            placeholder = { Text(stringResource(R.string.quiz_typing_placeholder)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = {
                if (trimmed.isNotEmpty()) onSubmit(trimmed)
            }),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { if (trimmed.isNotEmpty()) onSubmit(trimmed) },
            enabled = trimmed.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            Text(
                text = stringResource(R.string.quiz_validate),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

/** Small pop-in used by the feedback banner; Compose honours the system motion scale. */
@Composable
private fun PopIn(content: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
    ) {
        content()
    }
}

@Composable
private fun FeedbackContent(
    state: QuizState.Feedback,
    viewModel: QuizViewModel,
    speaker: Speaker,
    isExam: Boolean,
    onNext: () -> Unit,
) {
    // Reading libraryRevision recomposes as soon as the in-memory library loads.
    val revision = viewModel.libraryRevision
    val word = remember(state.question.wordId, revision) { viewModel.word(state.question.wordId) }
    val exampleSource = word?.exampleSource?.takeIf { it.isNotBlank() }
    val exampleTarget = word?.exampleTarget?.takeIf { it.isNotBlank() }
    val englishWord = word?.sourceText?.takeIf { it.isNotBlank() } ?: when (state.question.direction) {
        QuestionDirection.EN_FR -> state.question.prompt
        QuestionDirection.FR_EN -> state.expected
    }
    val background = if (state.correct) CorrectGreen else WrongRed
    val correctTitles = stringArrayResource(R.array.encouragement_correct)
    val feedbackTitle = if (state.correct) {
        correctTitles[pickIndex(state.question.wordId, correctTitles.size)]
    } else {
        stringResource(R.string.quiz_feedback_wrong)
    }

    PopIn {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = background,
            contentColor = Color.White,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = feedbackTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (state.correct) {
                    Text(
                        text = state.expected,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.quiz_feedback_expected),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = state.expected,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (exampleSource != null || exampleTarget != null) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            exampleSource?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontStyle = FontStyle.Italic,
                                )
                            }
                            exampleTarget?.let {
                                Text(text = it, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if (!state.correct && !isExam) {
                    Text(
                        text = stringResource(R.string.quiz_feedback_retry_note),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (speaker.available && englishWord.isNotBlank()) {
                        TextButton(
                            onClick = { speaker.speak(englishWord) },
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                        ) {
                            Text(stringResource(R.string.quiz_listen))
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = onNext,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF1B1B21),
                        ),
                        modifier = Modifier.heightIn(min = 52.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.quiz_next),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListenButton(speaker: Speaker, text: String) {
    OutlinedButton(
        onClick = { speaker.speak(text) },
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Text(stringResource(R.string.quiz_listen))
    }
}

@Composable
private fun SummaryContent(
    summary: SessionSummary?,
    isExam: Boolean,
    speaker: Speaker,
    onGoLessons: () -> Unit,
    onGoHome: () -> Unit,
) {
    val exam = summary?.exam
    val summaryTotal = summary?.total ?: 0
    val examCancelled = exam != null && summaryTotal <= 0
    val title = when {
        examCancelled -> stringResource(R.string.exam_cancelled_title)
        exam?.passed == true -> stringResource(R.string.exam_result_passed_title)
        exam != null || isExam -> stringResource(R.string.exam_result_failed_title)
        else -> stringResource(R.string.quiz_summary_title)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )

        if (summary != null) {
            if (examCancelled) {
                Text(
                    text = stringResource(R.string.exam_lesson_unavailable),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.quiz_summary_score,
                                summary.firstTryCorrect,
                                summary.total,
                            ),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (exam != null) {
                                stringResource(R.string.exam_score_percent, exam.percent)
                            } else {
                                pluralStringResource(
                                    R.plurals.quiz_summary_first_try,
                                    summary.total,
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                if (exam != null) {
                    ExamResultPanel(exam = exam, summary = summary)
                }

                val hasRewards = summary.gamification != null || summary.xpGained != null
                if (hasRewards) {
                    SummaryRewards(summary = summary)
                }

                if (summary.wrongWords.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.quiz_summary_wrong_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    summary.wrongWords.forEach { word ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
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
                                        text = stringResource(R.string.quiz_summary_target, word.targetText),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (speaker.available) {
                                    ListenButton(speaker = speaker, text = word.sourceText)
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.quiz_summary_perfect),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        if (isExam || exam != null) {
            Button(
                onClick = onGoLessons,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            ) {
                Text(
                    text = stringResource(R.string.quiz_back_lessons),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            OutlinedButton(
                onClick = onGoHome,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            ) {
                Text(
                    text = stringResource(R.string.tab_home),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        } else {
            Button(
                onClick = onGoHome,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            ) {
                Text(
                    text = stringResource(R.string.quiz_back_home),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun ExamResultPanel(
    exam: ExamSummary,
    summary: SessionSummary,
) {
    val container = if (exam.passed) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val content = if (exam.passed) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = container,
        contentColor = content,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when {
                !exam.passed -> {
                    Text(
                        text = stringResource(
                            R.string.exam_required_failed,
                            exam.required,
                            summary.total,
                            summary.firstTryCorrect,
                            summary.total,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.exam_failed_reset_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }

                !exam.alreadyValidated -> Text(
                    text = stringResource(R.string.exam_validated_badge),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )

                else -> Text(
                    text = stringResource(R.string.exam_again_passed),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun SummaryRewards(summary: SessionSummary) {
    val gamification = summary.gamification
    val exam = summary.exam
    val mood = when {
        exam != null -> if (exam.passed) MascotMood.EXAM_PASSED else MascotMood.EXAM_FAILED
        summary.total > 0 && summary.wrongWords.isEmpty() -> MascotMood.SUMMARY_PERFECT
        else -> MascotMood.SUMMARY_NORMAL
    }
    val messages = stringArrayResource(mascotMessagesRes(mood))
    val seed = if (exam != null) {
        exam.lessonId ?: 0
    } else {
        summary.firstTryCorrect + summary.total
    }
    val cocoMessage = messages[pickIndex(seed, messages.size)]

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        summary.xpGained?.let { gained ->
            Text(
                text = stringResource(R.string.quiz_summary_xp, gained),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (gamification != null) {
            LevelBar(gamification = gamification)
            val streakLabel = streakText(
                streak = gamification.streak,
                none = stringResource(R.string.gamification_streak_none),
                one = stringResource(R.string.gamification_streak_one),
                manyTemplate = stringResource(R.string.gamification_streak_many),
            )
            Text(
                text = "🔥 $streakLabel",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        MascotBubble(message = cocoMessage)
    }
}
