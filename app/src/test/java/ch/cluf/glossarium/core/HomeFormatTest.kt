package ch.cluf.glossarium.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFormatTest {

    @Test
    fun `without an exam gate the daily session action is always shown`() {
        assertTrue(canStartDailySession(hasExamGate = false, hasOpenSession = false, dueToday = 0))
        assertTrue(canStartDailySession(hasExamGate = false, hasOpenSession = true, dueToday = 0))
        assertTrue(canStartDailySession(hasExamGate = false, hasOpenSession = false, dueToday = 3))
    }

    @Test
    fun `with an exam gate daily review stays startable when words are due or a session is open`() {
        assertTrue(canStartDailySession(hasExamGate = true, hasOpenSession = false, dueToday = 2))
        assertTrue(canStartDailySession(hasExamGate = true, hasOpenSession = true, dueToday = 0))
        assertTrue(canStartDailySession(hasExamGate = true, hasOpenSession = true, dueToday = 2))
    }

    @Test
    fun `with an exam gate and nothing to review the daily session action is hidden`() {
        assertFalse(canStartDailySession(hasExamGate = true, hasOpenSession = false, dueToday = 0))
    }
}
