package ch.cluf.glossarium.data.library

import ch.cluf.glossarium.data.api.ApiFailure
import ch.cluf.glossarium.data.api.ApiFailureException
import ch.cluf.glossarium.data.api.GlossariumApi
import ch.cluf.glossarium.data.api.LessonDetail
import ch.cluf.glossarium.data.api.Word
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * In-memory library (all accessible words by id) shared between the quiz
 * feedback, Mes leçons and Mes mots. No disk cache: it lives for the process,
 * is cleared on logout or HTTP 401 and is rebuilt on demand.
 */
class LibraryRepository {
    private val mutex = Mutex()
    @Volatile
    private var wordsById: Map<Int, Word>? = null

    fun word(wordId: Int): Word? = wordsById?.get(wordId)

    fun clear() {
        wordsById = null
    }

    /**
     * Loads `GET /lessons` then every `GET /lessons/{id}` in parallel once per
     * process (quiz feedback); later calls return immediately. Failures
     * propagate so callers decide whether they are fatal (they never are for
     * the quiz feedback).
     */
    suspend fun ensureLoaded(api: GlossariumApi) {
        if (wordsById != null) return
        mutex.withLock {
            if (wordsById != null) return
            store(load(api))
        }
    }

    /**
     * Always reloads lessons and their words from the server (`GET /lessons`
     * then `GET /lessons/{id}` in parallel) and refreshes the shared cache.
     * Used by Mes mots so word states are fresh after a quiz. A 404 on a
     * lesson detail re-fetches the lesson list once (lesson deleted meanwhile).
     */
    suspend fun refresh(api: GlossariumApi): List<LessonDetail> = mutex.withLock {
        val loaded = load(api)
        store(loaded)
        loaded
    }

    private fun store(loaded: List<LessonDetail>) {
        val map = HashMap<Int, Word>()
        for (detail in loaded) {
            for (word in detail.words) {
                map[word.id] = word
            }
        }
        wordsById = map
    }

    private suspend fun load(api: GlossariumApi): List<LessonDetail> = try {
        fetchAll(api)
    } catch (e: ApiFailureException) {
        if (e.failure is ApiFailure.NotFound) fetchAll(api) else throw e
    }

    private suspend fun fetchAll(api: GlossariumApi): List<LessonDetail> = coroutineScope {
        val lessons = api.getLessons()
        lessons.map { lesson -> async { api.getLesson(lesson.id) } }.awaitAll()
    }
}
