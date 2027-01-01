package io.github.rizkyycell.podsmanager.system

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import io.github.rizkyycell.podsmanager.MainActivity
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.NoiseMode
import io.github.rizkyycell.podsmanager.core.SoundMode
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.service.AmbientPlayer
import io.github.rizkyycell.podsmanager.service.DirectLink
import io.github.rizkyycell.podsmanager.service.LinkPhase
import io.github.rizkyycell.podsmanager.service.LiveListen
import io.github.rizkyycell.podsmanager.service.PodsService

abstract class PodsTile : TileService() {
    protected fun show(label: String, detail: String, active: Boolean) {
        val tile = qsTile ?: return
        val name = tr(label)
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.label = name
            tile.subtitle = detail
        } else {
            tile.label = detail
        }
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    protected fun open(type: Class<*>) {
        val intent = Intent(this, type).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, type.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            startActivityAndCollapse(intent)
        }
    }
}

class BatteryTile : PodsTile() {
    override fun onStartListening() {
        val state = PodsRepository.state.value
        val parts = listOf("L" to state.left, "R" to state.right, "C" to state.case)
            .filter { it.second.percent != null }
            .joinToString(" ") { (name, level) -> "$name${level.percent}" }
        val solo = state.solo
        val detail = when {
            state.wired -> tr("Tersambung")
            solo != null -> solo.percent?.let { "$it%" } ?: tr("Belum ada data")
            else -> parts.ifEmpty { tr("Belum ada data") }
        }
        show("Baterai TWS", detail, state.connected)
    }

    override fun onClick() = open(MainActivity::class.java)
}

class PopupTile : PodsTile() {
    override fun onStartListening() {
        val state = PodsRepository.state.value
        show("Popup TWS", tr(if (state.connected) "Tampilkan" else "Terputus"), false)
    }

    override fun onClick() {
        if (PodsRepository.state.value.ready) PodsService.popup(this) else open(MainActivity::class.java)
    }
}

class AmbientTile : PodsTile() {
    override fun onStartListening() = render()

    override fun onClick() {
        AmbientPlayer.toggle(this)
        render()
    }

    private fun render() {
        val kind = AmbientPlayer.playing.value
        show("Suara latar", tr(kind?.label ?: "Mati"), kind != null)
    }
}

abstract class ModeTile(private val mode: SoundMode, private val title: String) : PodsTile() {
    override fun onStartListening() = render()

    override fun onClick() {
        Prefs.toggle(mode)
        if (mode == SoundMode.GAME && Prefs.settings.value.soundMode == mode) LiveListen.stop()
        PodsService.sync(this)
        render()
        listOf(GameTile::class.java, MusicTile::class.java).forEach {
            requestListeningState(this, ComponentName(this, it))
        }
    }

    private fun render() {
        val active = Prefs.settings.value.soundMode == mode
        show(title, tr(if (active) "Aktif" else "Mati"), active)
    }
}

class GameTile : ModeTile(SoundMode.GAME, "Mode Game")

class MusicTile : ModeTile(SoundMode.MUSIC, "Mode Musik")

enum class TileKind(val type: Class<out TileService>, val label: String, @DrawableRes val icon: Int) {
    BATTERY(BatteryTile::class.java, "Baterai TWS", R.drawable.ic_buds),
    POPUP(PopupTile::class.java, "Popup TWS", R.drawable.ic_popup),
    AMBIENT(AmbientTile::class.java, "Suara latar", R.drawable.ic_sound),
    GAME(GameTile::class.java, "Mode Game", R.drawable.ic_game),
    MUSIC(MusicTile::class.java, "Mode Musik", R.drawable.ic_music),
}

object Pin {
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun tiles(context: Context, kinds: List<TileKind> = TileKind.entries, onDone: () -> Unit) {
        val kind = kinds.firstOrNull()
        if (kind == null) {
            onDone()
            return
        }
        runCatching {
            context.getSystemService(StatusBarManager::class.java).requestAddTileService(
                ComponentName(context, kind.type),
                tr(kind.label),
                Icon.createWithResource(context, kind.icon),
                context.mainExecutor,
            ) { tiles(context, kinds.drop(1), onDone) }
        }.onFailure { onDone() }
    }
}

class NoiseTile : PodsTile() {
    private val handler = Handler(Looper.getMainLooper())

    override fun onStartListening() = render()

    override fun onStopListening() = handler.removeCallbacksAndMessages(null)

    override fun onClick() {
        val link = DirectLink.status.value
        if (link.phase != LinkPhase.CONNECTED) {
            open(MainActivity::class.java)
            return
        }
        DirectLink.setNoise(if (link.noise == NoiseMode.CANCEL) NoiseMode.TRANSPARENT else NoiseMode.CANCEL)
        handler.postDelayed({ render() }, 600)
    }

    private fun render() {
        val link = DirectLink.status.value
        val ready = link.phase == LinkPhase.CONNECTED
        show("Mode suara TWS", tr(if (ready) link.noise?.label ?: "Siap" else "Belum aktif"), ready)
    }
}
