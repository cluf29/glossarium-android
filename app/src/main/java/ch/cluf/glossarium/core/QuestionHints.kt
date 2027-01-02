package ch.cluf.glossarium.core

import ch.cluf.glossarium.data.api.ExerciseKind
import ch.cluf.glossarium.data.api.QuestionDirection
import ch.cluf.glossarium.data.api.QuizQuestion

/** Instruction line displayed above the question. */
enum class QuestionInstruction { QCM, TYPING, DICTATION }

/**
 * Listening affordances of the question screen on first try. In an exam,
 * listening is the hint revealed by the feedback after a mistake: the
 * question shows no Listen button and a dictation is not read aloud
 * automatically. Daily sessions keep both.
 */
data class QuestionHints(
    val instruction: QuestionInstruction,
    val showPromptListen: Boolean,
    val autoSpeakDictation: Boolean,
    val showDictationListen: Boolean,
)

fun questionHints(
    question: QuizQuestion,
    isExam: Boolean,
    speakerAvailable: Boolean,
): QuestionHints {
    val canListen = speakerAvailable && !isExam
    val isDictation = question.exercise == ExerciseKind.DICTATION
    val hasSpokenText = !question.spokenText.isNullOrBlank()
    return QuestionHints(
        instruction = when {
            question.exercise == ExerciseKind.QCM -> QuestionInstruction.QCM
            isDictation && canListen -> QuestionInstruction.DICTATION
            else -> QuestionInstruction.TYPING
        },
        showPromptListen = canListen && question.direction == QuestionDirection.EN_FR,
        autoSpeakDictation = canListen && isDictation && hasSpokenText,
        showDictationListen = canListen && isDictation && hasSpokenText,
    )
}
