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
import io.github.rizkyycell.podsmanager.camera.CameraActivity
import io.github.rizkyycell.podsmanager.core.NoiseMode
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.service.DirectLink
import io.github.rizkyycell.podsmanager.service.LinkPhase

abstract class PodsTile : TileService() {
    protected fun show(label: String, detail: String, active: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.label = label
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
        val detail = parts.ifEmpty { state.single?.let { "$it%" } ?: "Belum ada data" }
        show("Baterai TWS", detail, state.connected)
    }

    override fun onClick() = open(MainActivity::class.java)
}

object Pin {
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun tile(context: Context, type: Class<out TileService>, label: String, @DrawableRes icon: Int) {
        context.getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(context, type),
            label,
            Icon.createWithResource(context, icon),
            context.mainExecutor,
        ) { }
    }
}

class CameraTile : PodsTile() {
    override fun onStartListening() = show("Kamera TWS", "Jepret lewat TWS", false)

    override fun onClick() = open(CameraActivity::class.java)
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
        show("Mode suara TWS", if (ready) link.noise?.label ?: "Siap" else "Belum aktif", ready)
    }
}
