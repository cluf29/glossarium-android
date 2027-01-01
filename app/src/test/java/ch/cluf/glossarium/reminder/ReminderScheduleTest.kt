package ch.cluf.glossarium.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderScheduleTest {

    private val zone = ZoneId.of("Europe/Zurich")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `default reminder time is 18 00`() {
        assertEquals(18 * 60, ReminderSchedule.DEFAULT_MINUTE_OF_DAY)
        assertEquals("18:00", ReminderSchedule.formatTime(ReminderSchedule.DEFAULT_MINUTE_OF_DAY))
    }

    @Test
    fun `format time prints zero padded HH mm`() {
        assertEquals("00:00", ReminderSchedule.formatTime(0))
        assertEquals("07:05", ReminderSchedule.formatTime(7 * 60 + 5))
        assertEquals("23:59", ReminderSchedule.formatTime(23 * 60 + 59))
    }

    @Test
    fun `parse time accepts valid HH mm`() {
        assertEquals(0, ReminderSchedule.parseTime("00:00"))
        assertEquals(7 * 60 + 5, ReminderSchedule.parseTime("07:05"))
        assertEquals(18 * 60, ReminderSchedule.parseTime(" 18:00 "))
        assertEquals(23 * 60 + 59, ReminderSchedule.parseTime("23:59"))
    }

    @Test
    fun `parse time rejects malformed or out of range values`() {
        assertNull(ReminderSchedule.parseTime(null))
        assertNull(ReminderSchedule.parseTime(""))
        assertNull(ReminderSchedule.parseTime("18:00:00"))
        assertNull(ReminderSchedule.parseTime("7:05"))
        assertNull(ReminderSchedule.parseTime("24:00"))
        assertNull(ReminderSchedule.parseTime("18:60"))
        assertNull(ReminderSchedule.parseTime("18h00"))
    }

    @Test
    fun `stored settings default to 18 00 when time is absent or invalid`() {
        assertEquals(
            ReminderSettings(enabled = false, minuteOfDay = 18 * 60),
            ReminderSettings.fromStored(enabled = false, storedTime = null),
        )
        assertEquals(
            ReminderSettings(enabled = true, minuteOfDay = 18 * 60),
            ReminderSettings.fromStored(enabled = true, storedTime = "not-a-time"),
        )
        assertEquals(
            ReminderSettings(enabled = true, minuteOfDay = 7 * 60 + 30),
            ReminderSettings.fromStored(enabled = true, storedTime = "07:30"),
        )
        assertEquals("18:00", ReminderSettings(enabled = true, minuteOfDay = 99_999).timeText)
    }

    @Test
    fun `next trigger is today when the chosen time is still ahead`() {
        val now = millis(2027, 1, 1, 10, 0)
        val trigger = ReminderSchedule.nextTriggerMillis(now, 18 * 60, zone)
        assertEquals(millis(2027, 1, 1, 18, 0), trigger)
    }

    @Test
    fun `next trigger is tomorrow at the exact time or once it has passed`() {
        val exact = millis(2027, 1, 1, 18, 0)
        assertEquals(
            millis(2027, 1, 2, 18, 0),
            ReminderSchedule.nextTriggerMillis(exact, 18 * 60, zone),
        )
        val after = millis(2027, 1, 1, 19, 30)
        assertEquals(
            millis(2027, 1, 2, 18, 0),
            ReminderSchedule.nextTriggerMillis(after, 18 * 60, zone),
        )
    }

    @Test
    fun `next trigger crosses month and year boundaries`() {
        val now = millis(2027, 12, 31, 19, 0)
        assertEquals(
            millis(2028, 1, 1, 18, 0),
            ReminderSchedule.nextTriggerMillis(now, 18 * 60, zone),
        )
    }

    @Test
    fun `next trigger keeps local wall clock across DST change`() {
        // Europe/Zurich switches to summer time on 2027-03-28 at 02:00.
        val now = millis(2027, 3, 27, 19, 0)
        val trigger = ReminderSchedule.nextTriggerMillis(now, 18 * 60, zone)
        val local = java.time.Instant.ofEpochMilli(trigger).atZone(zone)
        assertEquals(2027, local.year)
        assertEquals(3, local.monthValue)
        assertEquals(28, local.dayOfMonth)
        assertEquals(18, local.hour)
        assertEquals(0, local.minute)
    }

    @Test
    fun `plan is off when reminder is disabled`() {
        val now = millis(2027, 1, 1, 10, 0)
        assertEquals(
            ReminderPlan.Off,
            ReminderSchedule.plan(ReminderSettings(enabled = false), now, zone),
        )
        assertEquals(
            ReminderPlan.Off,
            ReminderSchedule.plan(
                ReminderSettings(enabled = false, minuteOfDay = 7 * 60),
                now,
                zone,
            ),
        )
    }

    @Test
    fun `plan schedules the next occurrence when reminder is enabled`() {
        val now = millis(2027, 1, 1, 10, 0)
        assertEquals(
            ReminderPlan.On(millis(2027, 1, 1, 18, 0)),
            ReminderSchedule.plan(ReminderSettings(enabled = true), now, zone),
        )
        assertEquals(
            ReminderPlan.On(millis(2027, 1, 2, 7, 30)),
            ReminderSchedule.plan(
                ReminderSettings(enabled = true, minuteOfDay = 7 * 60 + 30),
                now,
                zone,
            ),
        )
    }

    @Test
    fun `plan falls back to 18 00 for an invalid stored minute`() {
        val now = millis(2027, 1, 1, 10, 0)
        assertEquals(
            ReminderSchedule.plan(ReminderSettings(enabled = true), now, zone),
            ReminderSchedule.plan(
                ReminderSettings(enabled = true, minuteOfDay = 50_000),
                now,
                zone,
            ),
        )
    }
}
