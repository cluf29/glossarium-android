package ch.cluf.glossarium.core

import ch.cluf.glossarium.data.api.LessonDetail
import ch.cluf.glossarium.data.api.Word
import java.time.LocalDate

data class WordEntry(val word: Word, val state: WordState)

data class WordGroup(
    val lessonId: Int,
    val title: String,
    val words: List<WordEntry>,
) {
    val seenCount: Int get() = words.count { it.word.seen }
    val totalCount: Int get() = words.size
}

/**
 * Groups every accessible word by lesson (server lesson order, words by
 * `sortOrder` then `id`). Unseen words are kept as « À découvrir » so the
 * student can read the whole list before a test; empty lessons are skipped.
 */
fun groupWordsByLesson(lessons: List<LessonDetail>, today: LocalDate): List<WordGroup> =
    lessons.map { detail ->
        WordGroup(
            lessonId = detail.lesson.id,
            title = detail.lesson.title,
            words = detail.words
                .sortedWith(compareBy<Word> { it.sortOrder }.thenBy { it.id })
                .map { word -> WordEntry(word, wordState(word, today)) },
        )
    }.filter { it.words.isNotEmpty() }
