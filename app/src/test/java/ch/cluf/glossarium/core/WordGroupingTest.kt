package ch.cluf.glossarium.core

import ch.cluf.glossarium.data.api.LessonDetail
import ch.cluf.glossarium.data.api.LessonSummary
import ch.cluf.glossarium.data.api.Word
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WordGroupingTest {

    private val today = LocalDate.of(2027, 1, 1)

    private fun word(
        id: Int,
        lessonId: Int,
        sortOrder: Int,
        seen: Boolean,
        box: Int = 0,
        dueDate: String? = null,
    ): Word = Word(
        id = id,
        lessonId = lessonId,
        sourceText = "source$id",
        targetText = "cible$id",
        exampleSource = null,
        exampleTarget = null,
        sortOrder = sortOrder,
        createdAt = null,
        box = box,
        dueDate = dueDate,
        lastReviewedAt = null,
        correctCount = 0,
        wrongCount = 0,
        seen = seen,
    )

    private fun summary(id: Int, title: String): LessonSummary = LessonSummary(
        id = id,
        ownerUserId = "parent",
        title = title,
        description = null,
        sourceLang = "en",
        targetLang = "fr",
        sortOrder = id,
        createdAt = null,
        updatedAt = null,
        role = "shared",
        wordCount = 0,
    )

    private fun detail(id: Int, title: String, words: List<Word>): LessonDetail =
        LessonDetail(lesson = summary(id, title), words = words)

    @Test
    fun `groups every accessible word by lesson in server order`() {
        val colours = detail(
            id = 2,
            title = "Colours",
            words = listOf(
                word(id = 23, lessonId = 2, sortOrder = 2, seen = true, box = 3, dueDate = "2027-02-01"),
                word(id = 21, lessonId = 2, sortOrder = 1, seen = true, box = 5, dueDate = "2999-01-01"),
                word(id = 22, lessonId = 2, sortOrder = 0, seen = false),
                word(id = 20, lessonId = 2, sortOrder = 0, seen = true, box = 2, dueDate = "2026-12-31"),
            ),
        )
        val animals = detail(
            id = 1,
            title = "Animals",
            words = listOf(
                word(id = 10, lessonId = 1, sortOrder = 0, seen = false),
            ),
        )
        val empty = detail(id = 3, title = "Empty", words = emptyList())

        val groups = groupWordsByLesson(listOf(colours, animals, empty), today)

        assertEquals(2, groups.size)
        val first = groups[0]
        assertEquals(2, first.lessonId)
        assertEquals("Colours", first.title)
        assertEquals(4, first.totalCount)
        assertEquals(3, first.seenCount)
        assertEquals(listOf(20, 22, 21, 23), first.words.map { it.word.id })
        assertEquals(
            listOf(WordState.DUE, WordState.TO_DISCOVER, WordState.MASTERED, WordState.LEARNING),
            first.words.map { it.state },
        )

        val second = groups[1]
        assertEquals(1, second.lessonId)
        assertEquals("Animals", second.title)
        assertEquals(1, second.totalCount)
        assertEquals(0, second.seenCount)
        assertEquals(listOf(WordState.TO_DISCOVER), second.words.map { it.state })
    }

    @Test
    fun `empty input and lessons without words produce no group`() {
        assertTrue(groupWordsByLesson(emptyList(), today).isEmpty())
        val empty = detail(id = 1, title = "Empty", words = emptyList())
        assertTrue(groupWordsByLesson(listOf(empty), today).isEmpty())
    }
}
