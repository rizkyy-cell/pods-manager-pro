package io.github.rizkyycell.podsmanager

import android.app.Application
import io.github.rizkyycell.podsmanager.data.Prefs

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
    }
}
