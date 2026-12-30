package io.github.rizkyycell.podsmanager

import android.app.ActivityManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.data.MediaHub
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.service.PodsService
import io.github.rizkyycell.podsmanager.ui.AppScreen
import io.github.rizkyycell.podsmanager.ui.AppTheme
import io.github.rizkyycell.podsmanager.ui.Welcome
import io.github.rizkyycell.podsmanager.update.Updater

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by Prefs.settings.collectAsStateWithLifecycle()
            LaunchedEffect(settings.hideRecents) { hideRecents(settings.hideRecents) }
            AppTheme {
                Crossfade(settings.onboarded, animationSpec = tween(500), label = "awal") { ready ->
                    if (ready) AppScreen() else Welcome { Prefs.update { it.copy(onboarded = true) } }
                }
            }
        }
    }

    private fun hideRecents(hidden: Boolean) {
        getSystemService(ActivityManager::class.java).appTasks.forEach { it.setExcludeFromRecents(hidden) }
    }

    override fun onStart() {
        super.onStart()
        PodsRepository.uiVisible.value = true
        PodsService.sync(this)
        MediaHub.start(this)
        Updater.check(manual = false)
    }

    override fun onStop() {
        PodsRepository.uiVisible.value = false
        super.onStop()
    }
}
