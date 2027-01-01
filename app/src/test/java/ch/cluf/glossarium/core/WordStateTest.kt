package ch.cluf.glossarium.core

import ch.cluf.glossarium.data.api.Word
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WordStateTest {

    private val today = LocalDate.of(2027, 1, 1)

    private fun word(
        seen: Boolean,
        box: Int = 0,
        dueDate: String? = null,
    ): Word = Word(
        id = 1,
        lessonId = 1,
        sourceText = "cat",
        targetText = "chat",
        exampleSource = null,
        exampleTarget = null,
        sortOrder = 0,
        createdAt = null,
        box = box,
        dueDate = dueDate,
        lastReviewedAt = null,
        correctCount = 0,
        wrongCount = 0,
        seen = seen,
    )

    @Test
    fun `unseen word is to discover even with a due date or a box`() {
        assertEquals(WordState.TO_DISCOVER, wordState(word(seen = false), today))
        assertEquals(
            WordState.TO_DISCOVER,
            wordState(word(seen = false, box = 5, dueDate = "2000-01-01"), today),
        )
    }

    @Test
    fun `seen word due today or earlier is due`() {
        assertEquals(WordState.DUE, wordState(word(seen = true, box = 1, dueDate = "2027-01-01"), today))
        assertEquals(WordState.DUE, wordState(word(seen = true, box = 2, dueDate = "2026-12-31"), today))
    }

    @Test
    fun `due wins over the mastered box`() {
        val masteredButDue = word(seen = true, box = 5, dueDate = "2027-01-01")
        assertEquals(WordState.DUE, wordState(masteredButDue, today))
    }

    @Test
    fun `seen word not due in box five is mastered`() {
        assertEquals(
            WordState.MASTERED,
            wordState(word(seen = true, box = 5, dueDate = "2027-01-02"), today),
        )
        assertEquals(WordState.MASTERED, wordState(word(seen = true, box = 5, dueDate = null), today))
    }

    @Test
    fun `seen word not due below box five is learning`() {
        for (box in listOf(1, 2, 3, 4)) {
            assertEquals(
                WordState.LEARNING,
                wordState(word(seen = true, box = box, dueDate = "2027-01-02"), today),
            )
            assertEquals(WordState.LEARNING, wordState(word(seen = true, box = box, dueDate = null), today))
        }
    }

    @Test
    fun `blank or malformed due date is ignored`() {
        assertEquals(
            WordState.LEARNING,
            wordState(word(seen = true, box = 2, dueDate = "not-a-date"), today),
        )
        assertEquals(
            WordState.MASTERED,
            wordState(word(seen = true, box = 5, dueDate = " "), today),
        )
    }
}
