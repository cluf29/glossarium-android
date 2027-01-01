package ch.cluf.glossarium.data.library

import ch.cluf.glossarium.data.api.AnswerInput
import ch.cluf.glossarium.data.api.AnswerResult
import ch.cluf.glossarium.data.api.ApiFailure
import ch.cluf.glossarium.data.api.ApiFailureException
import ch.cluf.glossarium.data.api.GlossariumApi
import ch.cluf.glossarium.data.api.HomeSummary
import ch.cluf.glossarium.data.api.LessonDetail
import ch.cluf.glossarium.data.api.LessonSummary
import ch.cluf.glossarium.data.api.ProgressSummary
import ch.cluf.glossarium.data.api.SessionStart
import ch.cluf.glossarium.data.api.SessionState
import ch.cluf.glossarium.data.api.Word
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class LibraryRepositoryTest {

    private fun word(
        id: Int,
        lessonId: Int,
        seen: Boolean = false,
        box: Int = 0,
        dueDate: String? = null,
    ): Word = Word(
        id = id,
        lessonId = lessonId,
        sourceText = "source$id",
        targetText = "cible$id",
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

    private fun summary(id: Int, title: String = "Lesson $id"): LessonSummary = LessonSummary(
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

    private fun detail(id: Int, words: List<Word>, title: String = "Lesson $id"): LessonDetail =
        LessonDetail(lesson = summary(id, title), words = words)

    private class FakeApi : GlossariumApi {
        /** Explicit `GET /lessons` answers, consumed in order; empty falls back to [details]. */
        val lessonLists = ArrayDeque<List<LessonSummary>>()
        val details = mutableMapOf<Int, LessonDetail>()
        var lessonsCalls = 0
        var detailCalls = 0
        var failure: Throwable? = null

        override suspend fun getLessons(): List<LessonSummary> {
            lessonsCalls++
            failure?.let { throw it }
            return lessonLists.removeFirstOrNull() ?: details.values.map { it.lesson }
        }

        override suspend fun getLesson(id: Int): LessonDetail {
            detailCalls++
            return details[id] ?: throw ApiFailureException(ApiFailure.NotFound("Leçon introuvable"))
        }

        override suspend fun getHome(): HomeSummary = unsupported()
        override suspend fun getProgress(): ProgressSummary = unsupported()
        override suspend fun createSession(): SessionStart = unsupported()
        override suspend fun createExam(lessonId: Int): ch.cluf.glossarium.data.api.ExamStart = unsupported()
        override suspend fun getSession(id: Int): SessionState = unsupported()
        override suspend fun submitAnswer(
            sessionId: Int,
            wordId: Int,
            answer: AnswerInput,
        ): AnswerResult = unsupported()

        private fun unsupported(): Nothing = throw UnsupportedOperationException("not used in this test")
    }

    @Test
    fun `refresh loads lessons and details and fills the shared word lookup`() = runBlocking {
        val api = FakeApi().apply {
            details[1] = detail(1, listOf(word(11, 1), word(12, 1)))
            details[2] = detail(2, listOf(word(21, 2)))
        }
        val repository = LibraryRepository()

        val loaded = repository.refresh(api)

        assertEquals(listOf(1, 2), loaded.map { it.lesson.id })
        assertEquals(2, api.detailCalls)
        assertNotNull(repository.word(11))
        assertEquals("source21", repository.word(21)?.sourceText)
        assertNull(repository.word(99))
    }

    @Test
    fun `ensureLoaded calls the API once and clear forces a reload`() = runBlocking {
        val api = FakeApi().apply {
            details[1] = detail(1, listOf(word(11, 1)))
        }
        val repository = LibraryRepository()

        repository.ensureLoaded(api)
        repository.ensureLoaded(api)
        assertEquals(1, api.lessonsCalls)
        assertEquals(1, api.detailCalls)

        repository.clear()
        assertNull(repository.word(11))
        repository.ensureLoaded(api)
        assertEquals(2, api.lessonsCalls)
        assertEquals(2, api.detailCalls)
    }

    @Test
    fun `refresh reloads fresh word states after a quiz`() = runBlocking {
        val api = FakeApi().apply {
            details[1] = detail(1, listOf(word(11, 1, seen = false)))
        }
        val repository = LibraryRepository()
        repository.ensureLoaded(api)
        assertEquals(false, repository.word(11)?.seen)

        api.details[1] = detail(
            1,
            listOf(word(11, 1, seen = true, box = 1, dueDate = "2027-01-02")),
        )
        val loaded = repository.refresh(api)

        assertEquals(true, loaded[0].words[0].seen)
        assertEquals(1, loaded[0].words[0].box)
        assertEquals("2027-01-02", repository.word(11)?.dueDate)
    }

    @Test
    fun `refresh retries once when a lesson detail returns 404`() = runBlocking {
        val api = FakeApi().apply {
            details[1] = detail(1, listOf(word(11, 1)))
            lessonLists.addLast(listOf(summary(1), summary(2)))
            lessonLists.addLast(listOf(summary(1)))
        }
        val repository = LibraryRepository()

        val loaded = repository.refresh(api)

        assertEquals(listOf(1), loaded.map { it.lesson.id })
        assertEquals(2, api.lessonsCalls)
        assertNotNull(repository.word(11))
    }

    @Test
    fun `refresh keeps the previous cache when the network fails`() = runBlocking {
        val api = FakeApi().apply {
            details[1] = detail(1, listOf(word(11, 1, seen = true)))
        }
        val repository = LibraryRepository()
        repository.refresh(api)
        assertNotNull(repository.word(11))

        api.failure = IOException("offline")
        try {
            repository.refresh(api)
            fail("Expected IOException")
        } catch (_: IOException) {
            // Expected: the screen shows the offline error and a Retry button.
        }
        assertNotNull(repository.word(11))
        repository.ensureLoaded(api)
        assertEquals(2, api.lessonsCalls)
    }

    @Test
    fun `refresh does not retry non-404 failures and leaves the cache empty`() = runBlocking {
        val api = FakeApi().apply {
            failure = ApiFailureException(ApiFailure.Unauthorized)
        }
        val repository = LibraryRepository()

        try {
            repository.refresh(api)
            fail("Expected ApiFailureException")
        } catch (e: ApiFailureException) {
            assertTrue(e.failure == ApiFailure.Unauthorized)
        }
        assertEquals(1, api.lessonsCalls)
        assertNull(repository.word(11))

        api.failure = null
        api.details[1] = detail(1, listOf(word(11, 1)))
        repository.ensureLoaded(api)
        assertNotNull(repository.word(11))
    }
}
