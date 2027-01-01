package ch.cluf.glossarium

import android.app.Application

class GlossariumApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContainer.get(this)
    }
}
