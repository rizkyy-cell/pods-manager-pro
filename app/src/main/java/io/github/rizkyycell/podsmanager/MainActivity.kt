package io.github.rizkyycell.podsmanager

import android.animation.ValueAnimator
import android.app.ActivityManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rizkyycell.podsmanager.data.MediaHub
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.service.ButtonRemap
import io.github.rizkyycell.podsmanager.service.PodsService
import io.github.rizkyycell.podsmanager.ui.AppScreen
import io.github.rizkyycell.podsmanager.ui.AppTheme
import io.github.rizkyycell.podsmanager.ui.Intro
import io.github.rizkyycell.podsmanager.ui.Replay
import io.github.rizkyycell.podsmanager.ui.Welcome
import io.github.rizkyycell.podsmanager.ui.fadeStart
import io.github.rizkyycell.podsmanager.update.Updater

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val opening = savedInstanceState == null && Prefs.settings.value.intro && ValueAnimator.areAnimatorsEnabled()
        setContent {
            val settings by Prefs.settings.collectAsStateWithLifecycle()
            LaunchedEffect(settings.hideRecents) { hideRecents(settings.hideRecents) }
            AppTheme {
                var intro by rememberSaveable { mutableStateOf(opening) }
                val again by Replay.welcome.collectAsStateWithLifecycle()
                val memory = rememberSaveableStateHolder()
                Crossfade(settings.onboarded && !again, Modifier.fadeStart(), tween(500), "awal") { ready ->
                    if (ready) {
                        memory.SaveableStateProvider("aplikasi") { AppScreen() }
                    } else {
                        val close: (() -> Unit)? = if (settings.onboarded) ({ Replay.welcome.value = false }) else null
                        Welcome(close) {
                            Prefs.update { it.copy(onboarded = true) }
                            Replay.welcome.value = false
                        }
                    }
                }
                if (intro) Intro { intro = false }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val volume = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        val outside = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && event.device?.isExternal == true
        if (volume && !outside) ButtonRemap.onPhoneKey()
        return super.dispatchKeyEvent(event)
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
