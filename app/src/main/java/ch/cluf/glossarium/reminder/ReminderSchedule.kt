package ch.cluf.glossarium.reminder

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * Daily local reminder setting, stored in preferences as `reminder_enabled`
 * plus a `reminder_time` string (`HH:mm`). Defaults to 18:00; an absent or
 * invalid stored time falls back to the default.
 */
data class ReminderSettings(
    val enabled: Boolean = false,
    val minuteOfDay: Int = ReminderSchedule.DEFAULT_MINUTE_OF_DAY,
) {
    val timeText: String
        get() = ReminderSchedule.formatTime(ReminderSchedule.normalizeMinuteOfDay(minuteOfDay))

    companion object {
        fun fromStored(enabled: Boolean, storedTime: String?): ReminderSettings =
            ReminderSettings(
                enabled = enabled,
                minuteOfDay = ReminderSchedule.parseTime(storedTime)
                    ?: ReminderSchedule.DEFAULT_MINUTE_OF_DAY,
            )
    }
}

/** What the scheduler must do for the current reminder setting. */
sealed interface ReminderPlan {
    /** No reminder: cancel any scheduled alarm and do not notify. */
    data object Off : ReminderPlan

    /** Schedule the next daily notification at [triggerAtMillis] (epoch ms). */
    data class On(val triggerAtMillis: Long) : ReminderPlan
}

/**
 * Pure daily reminder calculations (no Android types) so the setting and the
 * scheduling rules are unit-tested on the JVM. The reminder fires once a day
 * at the chosen local time; an inexact alarm is allowed to drift a little.
 */
object ReminderSchedule {
    const val DEFAULT_MINUTE_OF_DAY = 18 * 60
    private const val MINUTE_OF_DAY_MAX = 24 * 60 - 1
    private val TIME_PATTERN = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$")

    /** Parses a stored `HH:mm` time; returns null when malformed or out of range. */
    fun parseTime(text: String?): Int? {
        val match = TIME_PATTERN.matchEntire(text?.trim().orEmpty()) ?: return null
        val hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].toInt()
        return hour * 60 + minute
    }

    fun formatTime(minuteOfDay: Int): String {
        val normalized = normalizeMinuteOfDay(minuteOfDay)
        return "%02d:%02d".format(normalized / 60, normalized % 60)
    }

    /** Keeps a valid minute-of-day, otherwise falls back to the 18:00 default. */
    fun normalizeMinuteOfDay(minuteOfDay: Int?): Int =
        minuteOfDay?.takeIf { it in 0..MINUTE_OF_DAY_MAX } ?: DEFAULT_MINUTE_OF_DAY

    /**
     * Next occurrence of [minuteOfDay] strictly after [nowMillis] in [zone]:
     * today when the time is still ahead, otherwise tomorrow. Using
     * [zone] keeps the reminder at the same local wall-clock time across DST.
     */
    fun nextTriggerMillis(nowMillis: Long, minuteOfDay: Int, zone: ZoneId): Long {
        val minutes = normalizeMinuteOfDay(minuteOfDay)
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val time = LocalTime.of(minutes / 60, minutes % 60)
        val today = now.toLocalDate().atTime(time).atZone(zone)
        val target = if (today.toInstant().toEpochMilli() > nowMillis) today else today.plusDays(1)
        return target.toInstant().toEpochMilli()
    }

    /** Resolves the notification/scheduling state of [settings] at [nowMillis]. */
    fun plan(settings: ReminderSettings, nowMillis: Long, zone: ZoneId): ReminderPlan {
        if (!settings.enabled) return ReminderPlan.Off
        val minutes = normalizeMinuteOfDay(settings.minuteOfDay)
        return ReminderPlan.On(nextTriggerMillis(nowMillis, minutes, zone))
    }
}
