package ch.cluf.glossarium.core

/**
 * Whether Home keeps the daily session action (Start / Continue) when an exam
 * gate is set: daily review is never blocked by the exam lock, so the button
 * stays as soon as a session is open or review words are due.
 */
fun canStartDailySession(
    hasExamGate: Boolean,
    hasOpenSession: Boolean,
    dueToday: Int,
): Boolean = !hasExamGate || hasOpenSession || dueToday > 0
