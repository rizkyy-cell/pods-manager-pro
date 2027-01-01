package io.github.rizkyycell.podsmanager

import android.app.Application
import android.content.res.Configuration
import io.github.rizkyycell.podsmanager.data.CrashLog
import io.github.rizkyycell.podsmanager.data.Exposure
import io.github.rizkyycell.podsmanager.data.HistoryStore
import io.github.rizkyycell.podsmanager.data.Languages
import io.github.rizkyycell.podsmanager.data.LastPlace
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.Snapshot
import io.github.rizkyycell.podsmanager.data.WidgetStore
import io.github.rizkyycell.podsmanager.service.Revive
import io.github.rizkyycell.podsmanager.system.BatteryWidget

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Languages.apply(this, Prefs.settings.value.language)
        Snapshot.init(this)
        LastPlace.init(this)
        HistoryStore.init(this)
        Exposure.init(this)
        CrashLog.init(this)
        WidgetStore.init(this)
        Revive.init(this)
        PodsRepository.rename(Prefs.settings.value.customName)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Languages.apply(this, Prefs.settings.value.language)
        BatteryWidget.refresh(this)
    }
}
