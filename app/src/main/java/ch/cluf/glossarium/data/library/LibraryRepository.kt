package ch.cluf.glossarium.data.library

import ch.cluf.glossarium.data.api.GlossariumApi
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
     * process; later calls return immediately. Failures propagate so callers
     * decide whether they are fatal (they never are for the quiz feedback).
     */
    suspend fun ensureLoaded(api: GlossariumApi) {
        if (wordsById != null) return
        mutex.withLock {
            if (wordsById != null) return
            wordsById = load(api)
        }
    }

    private suspend fun load(api: GlossariumApi): Map<Int, Word> = coroutineScope {
        val lessons = api.getLessons()
        val details = lessons.map { lesson -> async { api.getLesson(lesson.id) } }.awaitAll()
        val map = HashMap<Int, Word>()
        for (detail in details) {
            for (word in detail.words) {
                map[word.id] = word
            }
        }
        map
    }
}
