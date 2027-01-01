package ch.cluf.glossarium

import android.app.Application
import ch.cluf.glossarium.reminder.ReminderNotifier
import ch.cluf.glossarium.reminder.ReminderScheduler

class GlossariumApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContainer.get(this)
        ReminderNotifier.ensureChannel(this)
        ReminderScheduler.sync(this)
    }
}
