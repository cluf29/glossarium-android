package ch.cluf.glossarium.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Receives the daily reminder alarm and the boot/update broadcasts that
 * restore it. Declared in the manifest; no exported receiver.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ReminderScheduler.ACTION_REMINDER -> ReminderScheduler.onReminderFired(context)
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> ReminderScheduler.sync(context)
        }
    }
}
