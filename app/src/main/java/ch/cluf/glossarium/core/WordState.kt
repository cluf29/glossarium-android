package ch.cluf.glossarium.core

import ch.cluf.glossarium.data.api.Word
import java.time.LocalDate

/** Readable mastery state of a word, computed client-side (never shows "box N"). */
enum class WordState {
    /** Never seen (`seen = false`). */
    TO_DISCOVER,

    /** Seen and due today or earlier. */
    DUE,

    /** Seen, not due yet, still being learned. */
    LEARNING,

    /** Seen, not due yet, reached the last box. */
    MASTERED,
}

/**
 * Mirrors the server rule (cadrage v2 §2.1): unseen -> « À découvrir »; seen
 * and `dueDate <= today` -> « À revoir »; otherwise `box == 5` -> « Su »; else
 * « En cours ». The aggregate "due today" counters come from the server, not
 * from this per-word calculation.
 */
fun wordState(word: Word, today: LocalDate): WordState {
    if (!word.seen) return WordState.TO_DISCOVER
    val due = parseDueDate(word.dueDate)
    if (due != null && !due.isAfter(today)) return WordState.DUE
    if (word.box >= MASTERED_BOX) return WordState.MASTERED
    return WordState.LEARNING
}

private const val MASTERED_BOX = 5

private fun parseDueDate(raw: String?): LocalDate? {
    val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return try {
        LocalDate.parse(text)
    } catch (_: Exception) {
        null
    }
}
