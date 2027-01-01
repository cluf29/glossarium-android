package ch.cluf.glossarium.core

import ch.cluf.glossarium.data.api.LessonProgress

/** Readable stage of a Leitner box (never shown as "boîte N" to the student). */
enum class BoxStage(val box: Int) {
    FIRST(1),
    SECOND(2),
    THIRD(3),
    FOURTH(4),
    MASTERED(5),
}

data class BoxCount(val stage: BoxStage, val count: Int)

/** All five stages in order; missing `byBox` keys count as 0. */
fun boxCounts(byBox: Map<Int, Int>): List<BoxCount> =
    BoxStage.entries.map { stage -> BoxCount(stage, byBox[stage.box] ?: 0) }

/**
 * The lesson being worked on: the first accessible lesson (server order) that
 * still has unseen words and is not locked behind a previous exam, same rule
 * as `/home.currentLesson`.
 */
fun currentLessonId(lessons: List<LessonProgress>): Int? =
    lessons.firstOrNull { it.seen < it.total && it.exam?.locked != true }?.lessonId
