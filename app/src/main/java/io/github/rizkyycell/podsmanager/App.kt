package io.github.rizkyycell.podsmanager

import android.app.Application
import io.github.rizkyycell.podsmanager.data.CrashLog
import io.github.rizkyycell.podsmanager.data.Exposure
import io.github.rizkyycell.podsmanager.data.HistoryStore
import io.github.rizkyycell.podsmanager.data.LastPlace
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.Snapshot

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Snapshot.init(this)
        LastPlace.init(this)
        HistoryStore.init(this)
        Exposure.init(this)
        CrashLog.init(this)
        PodsRepository.rename(Prefs.settings.value.customName)
    }
}
