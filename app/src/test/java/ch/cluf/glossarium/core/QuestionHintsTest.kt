package ch.cluf.glossarium.core

import ch.cluf.glossarium.data.api.ExerciseKind
import ch.cluf.glossarium.data.api.QuestionDirection
import ch.cluf.glossarium.data.api.QuizQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionHintsTest {

    private fun question(
        exercise: ExerciseKind,
        direction: QuestionDirection,
        spokenText: String? = null,
    ) = QuizQuestion(
        wordId = 42,
        exercise = exercise,
        direction = direction,
        prompt = "la chaise",
        options = emptyList(),
        index = 1,
        total = 5,
        spokenText = spokenText,
    )

    @Test
    fun `exam dictation has no listen button, no automatic read and no listen instruction`() {
        val hints = questionHints(
            question(ExerciseKind.DICTATION, QuestionDirection.FR_EN, spokenText = "chair"),
            isExam = true,
            speakerAvailable = true,
        )
        assertEquals(QuestionInstruction.TYPING, hints.instruction)
        assertFalse(hints.showPromptListen)
        assertFalse(hints.autoSpeakDictation)
        assertFalse(hints.showDictationListen)
    }

    @Test
    fun `daily dictation keeps its listen button and automatic read`() {
        val hints = questionHints(
            question(ExerciseKind.DICTATION, QuestionDirection.FR_EN, spokenText = "chair"),
            isExam = false,
            speakerAvailable = true,
        )
        assertEquals(QuestionInstruction.DICTATION, hints.instruction)
        assertFalse(hints.showPromptListen)
        assertTrue(hints.autoSpeakDictation)
        assertTrue(hints.showDictationListen)
    }

    @Test
    fun `without a speech engine dictation falls back to typing in both modes`() {
        val daily = questionHints(
            question(ExerciseKind.DICTATION, QuestionDirection.FR_EN, spokenText = "chair"),
            isExam = false,
            speakerAvailable = false,
        )
        assertEquals(QuestionInstruction.TYPING, daily.instruction)
        assertFalse(daily.autoSpeakDictation)
        assertFalse(daily.showDictationListen)

        val exam = questionHints(
            question(ExerciseKind.DICTATION, QuestionDirection.FR_EN, spokenText = "chair"),
            isExam = true,
            speakerAvailable = false,
        )
        assertEquals(QuestionInstruction.TYPING, exam.instruction)
        assertFalse(exam.autoSpeakDictation)
        assertFalse(exam.showDictationListen)
    }

    @Test
    fun `exam hides the prompt listen button even for an English prompt`() {
        val hints = questionHints(
            question(ExerciseKind.QCM, QuestionDirection.EN_FR),
            isExam = true,
            speakerAvailable = true,
        )
        assertEquals(QuestionInstruction.QCM, hints.instruction)
        assertFalse(hints.showPromptListen)
    }

    @Test
    fun `daily keeps the prompt listen button for an English prompt`() {
        val hints = questionHints(
            question(ExerciseKind.QCM, QuestionDirection.EN_FR),
            isExam = false,
            speakerAvailable = true,
        )
        assertEquals(QuestionInstruction.QCM, hints.instruction)
        assertTrue(hints.showPromptListen)
    }

    @Test
    fun `exam typing has no listening affordance`() {
        val hints = questionHints(
            question(ExerciseKind.TYPING, QuestionDirection.FR_EN),
            isExam = true,
            speakerAvailable = true,
        )
        assertEquals(QuestionInstruction.TYPING, hints.instruction)
        assertFalse(hints.showPromptListen)
        assertFalse(hints.autoSpeakDictation)
        assertFalse(hints.showDictationListen)
    }

    @Test
    fun `daily typing keeps its instruction and has no dictation audio`() {
        val hints = questionHints(
            question(ExerciseKind.TYPING, QuestionDirection.FR_EN),
            isExam = false,
            speakerAvailable = true,
        )
        assertEquals(QuestionInstruction.TYPING, hints.instruction)
        assertFalse(hints.showPromptListen)
        assertFalse(hints.autoSpeakDictation)
        assertFalse(hints.showDictationListen)
    }

    @Test
    fun `dictation without spoken text never plays audio`() {
        val hints = questionHints(
            question(ExerciseKind.DICTATION, QuestionDirection.FR_EN, spokenText = " "),
            isExam = false,
            speakerAvailable = true,
        )
        assertEquals(QuestionInstruction.DICTATION, hints.instruction)
        assertFalse(hints.autoSpeakDictation)
        assertFalse(hints.showDictationListen)
    }
}
