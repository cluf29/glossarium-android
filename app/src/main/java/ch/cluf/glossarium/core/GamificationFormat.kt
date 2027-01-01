package ch.cluf.glossarium.core

import ch.cluf.glossarium.data.api.Gamification
import ch.cluf.glossarium.data.api.LessonExam
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/** Readable state of a lesson's exam, derived from `/progress.lessons[].exam`. */
enum class ExamUiState {
    /** Words of the lesson not all discovered yet ("Découvre tous les mots d'abord"). */
    LOCKED,

    /** An earlier lesson of the same language pair is not validated yet (server 1.1.0). */
    PATH_LOCKED,
    OPEN,
    BLOCKED,
    VALIDATED,
    READY,
}

/**
 * Same precedence as the web MyLessonsView: path lock (previous lesson exam),
 * words not all seen, open attempt, blocked until tomorrow after today's
 * failure, validated, ready. Null exam (server 0.1.x) yields null so the UI
 * hides the exam line entirely.
 */
fun examUiState(exam: LessonExam?): ExamUiState? {
    if (exam == null) return null
    if (exam.locked) return ExamUiState.PATH_LOCKED
    if (!exam.unlocked) return ExamUiState.LOCKED
    if (exam.open) return ExamUiState.OPEN
    if (!exam.canRetry) return ExamUiState.BLOCKED
    if (exam.validated) return ExamUiState.VALIDATED
    return ExamUiState.READY
}

/** Fraction (0..1) of the current level's XP bar; max level is full. */
fun xpProgressFraction(gamification: Gamification): Float =
    xpProgressFraction(gamification.xp, gamification.levelMinXp, gamification.nextLevelXp)

fun xpProgressFraction(xp: Int, levelMinXp: Int, nextLevelXp: Int?): Float {
    if (nextLevelXp == null) return 1f
    val span = nextLevelXp - levelMinXp
    if (span <= 0) return 1f
    return ((xp - levelMinXp).toFloat() / span).coerceIn(0f, 1f)
}

/** Level label with a localized template ("Niveau %1$d"). */
fun levelLabel(level: Int, template: String): String =
    String.format(Locale.ROOT, template, level)

/** XP label with a localized template: progress or max level. */
fun xpProgressText(xp: Int, nextLevelXp: Int?, maxTemplate: String, progressTemplate: String): String =
    if (nextLevelXp == null) {
        String.format(Locale.ROOT, maxTemplate, xp)
    } else {
        String.format(Locale.ROOT, progressTemplate, xp, nextLevelXp)
    }

/** Streak label with localized templates (none / one / many). */
fun streakText(streak: Int, none: String, one: String, manyTemplate: String): String = when {
    streak <= 0 -> none
    streak == 1 -> one
    else -> String.format(Locale.ROOT, manyTemplate, streak)
}

/** Accessible badge label with localized templates. */
fun badgeLabel(unlocked: Boolean, title: String, unlockedTemplate: String, lockedTemplate: String): String =
    String.format(Locale.ROOT, if (unlocked) unlockedTemplate else lockedTemplate, title)

/**
 * Formats an API date (`YYYY-MM-DD` or ISO timestamp) as `dd.MM.yyyy` for the
 * student; unknown values are returned unchanged.
 */
fun formatExamDate(value: String?, zone: ZoneId = ZoneId.systemDefault()): String {
    val text = value?.trim()?.takeIf { it.isNotEmpty() } ?: return ""
    if (DATE_ONLY.matches(text)) {
        val (year, month, day) = DATE_ONLY.matchEntire(text)!!.destructured
        return "$day.$month.$year"
    }
    return try {
        val parsed = OffsetDateTime.parse(text).atZoneSameInstant(zone)
        parsed.format(DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ROOT))
    } catch (_: DateTimeParseException) {
        text
    }
}

private val DATE_ONLY = Regex("""^(\d{4})-(\d{2})-(\d{2})$""")
