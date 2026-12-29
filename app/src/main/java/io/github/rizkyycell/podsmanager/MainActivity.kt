package io.github.rizkyycell.podsmanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.ThemeMode
import io.github.rizkyycell.podsmanager.service.PodsService
import io.github.rizkyycell.podsmanager.ui.AppScreen
import io.github.rizkyycell.podsmanager.ui.PodsTheme
import io.github.rizkyycell.podsmanager.update.Updater

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by Prefs.settings.collectAsStateWithLifecycle()
            val dark = when (settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            DisposableEffect(dark) {
                val clear = android.graphics.Color.TRANSPARENT
                val style = SystemBarStyle.auto(clear, clear) { dark }
                enableEdgeToEdge(style, style)
                onDispose { }
            }
            PodsTheme(dark) { AppScreen() }
        }
    }

    override fun onStart() {
        super.onStart()
        PodsRepository.uiVisible.value = true
        PodsService.sync(this)
        Updater.check(manual = false)
    }

    override fun onStop() {
        PodsRepository.uiVisible.value = false
        super.onStop()
    }
}
