package ch.cluf.glossarium.core

import ch.cluf.glossarium.data.api.LessonExam
import ch.cluf.glossarium.data.api.LessonProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressFormatTest {

    private fun lessonProgress(
        id: Int,
        seen: Int,
        total: Int,
        locked: Boolean = false,
    ): LessonProgress = LessonProgress(
        lessonId = id,
        title = "Lesson $id",
        role = "shared",
        total = total,
        seen = seen,
        dueToday = 0,
        mastered = 0,
        byBox = mapOf(1 to 0, 2 to 0, 3 to 0, 4 to 0, 5 to 0),
        exam = if (locked) {
            LessonExam(
                unlocked = false,
                open = false,
                validated = false,
                validatedAt = null,
                attempts = 0,
                lastPercent = null,
                lastAttemptAt = null,
                bestPercent = null,
                canRetry = false,
                retryFrom = null,
                required = 4,
                passPercent = 80,
                locked = true,
            )
        } else {
            null
        },
    )

    @Test
    fun `box counts keep all five stages in order with missing keys as zero`() {
        val rows = boxCounts(mapOf(1 to 3, 5 to 2))
        assertEquals(
            listOf(BoxStage.FIRST, BoxStage.SECOND, BoxStage.THIRD, BoxStage.FOURTH, BoxStage.MASTERED),
            rows.map { it.stage },
        )
        assertEquals(listOf(3, 0, 0, 0, 2), rows.map { it.count })
    }

    @Test
    fun `box counts for an empty map are all zero`() {
        assertEquals(listOf(0, 0, 0, 0, 0), boxCounts(emptyMap()).map { it.count })
    }

    @Test
    fun `current lesson is the first one with unseen words`() {
        assertEquals(
            2,
            currentLessonId(
                listOf(
                    lessonProgress(id = 1, seen = 5, total = 5),
                    lessonProgress(id = 2, seen = 2, total = 5),
                    lessonProgress(id = 3, seen = 0, total = 4),
                ),
            ),
        )
        assertEquals(
            4,
            currentLessonId(
                listOf(
                    lessonProgress(id = 4, seen = 0, total = 4),
                ),
            ),
        )
    }

    @Test
    fun `current lesson skips lessons locked behind a previous exam`() {
        assertEquals(
            3,
            currentLessonId(
                listOf(
                    lessonProgress(id = 1, seen = 5, total = 5),
                    lessonProgress(id = 2, seen = 0, total = 4, locked = true),
                    lessonProgress(id = 3, seen = 0, total = 3),
                ),
            ),
        )
        assertNull(
            currentLessonId(
                listOf(
                    lessonProgress(id = 1, seen = 5, total = 5),
                    lessonProgress(id = 2, seen = 0, total = 4, locked = true),
                ),
            ),
        )
    }

    @Test
    fun `no current lesson when everything is seen or the list is empty`() {
        assertNull(currentLessonId(emptyList()))
        assertNull(currentLessonId(listOf(lessonProgress(id = 1, seen = 5, total = 5))))
        assertNull(currentLessonId(listOf(lessonProgress(id = 2, seen = 0, total = 0))))
    }
}
