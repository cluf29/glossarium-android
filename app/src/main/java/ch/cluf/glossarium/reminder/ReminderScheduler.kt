package ch.cluf.glossarium.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import ch.cluf.glossarium.settings.AppPrefs
import java.time.ZoneId

/**
 * Schedules the daily local reminder with an inexact AlarmManager alarm (no
 * exact-alarm permission, may drift slightly): one alarm at the next chosen
 * time, rescheduled for the following day when it fires and restored on boot.
 */
object ReminderScheduler {
    private const val ALARM_REQUEST_CODE = 4001
    internal const val ACTION_REMINDER = "ch.cluf.glossarium.action.REMINDER"

    /** Applies the stored setting: schedules the next reminder or cancels it. */
    fun sync(context: Context) {
        val appContext = context.applicationContext
        val settings = AppPrefs(appContext).reminderSettings
        when (val plan = ReminderSchedule.plan(settings, System.currentTimeMillis(), ZoneId.systemDefault())) {
            ReminderPlan.Off -> cancel(appContext)
            is ReminderPlan.On -> schedule(appContext, plan.triggerAtMillis)
        }
    }

    /** Called by the alarm receiver: posts the notification and plans tomorrow's. */
    fun onReminderFired(context: Context) {
        val appContext = context.applicationContext
        val settings = AppPrefs(appContext).reminderSettings
        if (!settings.enabled) {
            cancel(appContext)
            return
        }
        ReminderNotifier.show(appContext)
        val next = ReminderSchedule.nextTriggerMillis(
            nowMillis = System.currentTimeMillis(),
            minuteOfDay = settings.minuteOfDay,
            zone = ZoneId.systemDefault(),
        )
        schedule(appContext, next)
    }

    /** Cancels any pending reminder alarm. */
    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            appContext,
            ALARM_REQUEST_CODE,
            reminderIntent(appContext),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pending)
        pending.cancel()
    }

    private fun schedule(context: Context, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            reminderPendingIntent(context),
        )
    }

    private fun reminderIntent(context: Context): Intent =
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMINDER)

    private fun reminderPendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            reminderIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
