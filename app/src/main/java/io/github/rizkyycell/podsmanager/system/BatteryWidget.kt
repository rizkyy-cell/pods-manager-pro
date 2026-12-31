package io.github.rizkyycell.podsmanager.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.RemoteViews
import io.github.rizkyycell.podsmanager.MainActivity
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.data.MediaHub
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.WidgetSize
import io.github.rizkyycell.podsmanager.data.WidgetStore
import kotlin.math.sqrt

data class PlacedWidget(val id: Int, val size: WidgetSize)

abstract class BatteryWidget(private val size: WidgetSize) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { WidgetStore.claim(it, size) }
        refresh(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        refresh(context)

    override fun onDeleted(context: Context, ids: IntArray) = ids.forEach { WidgetStore.forget(context, it) }

    companion object {
        private const val GATHER = 150L
        private const val MAX_PIXELS = 420_000f

        fun provider(size: WidgetSize): Class<out BatteryWidget> = when (size) {
            WidgetSize.SMALL -> SmallWidget::class.java
            WidgetSize.WIDE -> WideWidget::class.java
            WidgetSize.STRIP -> StripWidget::class.java
            WidgetSize.TINY -> TinyWidget::class.java
        }

        fun placed(context: Context): List<PlacedWidget> {
            val manager = AppWidgetManager.getInstance(context) ?: return emptyList()
            return WidgetSize.entries.flatMap { size ->
                manager.getAppWidgetIds(ComponentName(context, provider(size))).map { PlacedWidget(it, size) }
            }
        }

        fun pin(context: Context, size: WidgetSize): Boolean {
            val manager = AppWidgetManager.getInstance(context) ?: return false
            if (!manager.isRequestPinAppWidgetSupported) return false
            return manager.requestPinAppWidget(ComponentName(context, provider(size)), null, null)
        }

        private val handler = Handler(Looper.getMainLooper())
        private var waiting: Runnable? = null

        fun refresh(context: Context) {
            val app = context.applicationContext
            handler.post {
                if (waiting != null) return@post
                val task = Runnable {
                    waiting = null
                    draw(app)
                }
                waiting = task
                handler.postDelayed(task, GATHER)
            }
        }

        private fun draw(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            placed(context).forEach { widget ->
                runCatching { manager.updateAppWidget(widget.id, build(context, manager, widget)) }
                    .onFailure { PodsRepository.log("widget gagal: ${it.message}") }
            }
        }

        private fun build(context: Context, manager: AppWidgetManager, widget: PlacedWidget): RemoteViews {
            val look = WidgetStore.look(widget.id, widget.size)
            val options = manager.getAppWidgetOptions(widget.id)
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 40 } ?: widget.size.width
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 30 } ?: widget.size.height
            val density = context.resources.displayMetrics.density
            val scale = minOf(density, sqrt(MAX_PIXELS / (width * height)))
            val now = MediaHub.now.value
            val painter = WidgetPainter(context, look, PodsRepository.state.value, now)
            val picture = painter.paint(width, height, scale)
            val views = RemoteViews(context.packageName, R.layout.widget_canvas)
            views.setImageViewBitmap(R.id.widget_image, picture)
            views.setContentDescription(R.id.widget_image, PodsRepository.state.value.summary())
            views.setOnClickPendingIntent(R.id.widget_root, open(context))
            val controls = look.style.music && height > 100
            views.setViewVisibility(R.id.widget_controls, if (controls) View.VISIBLE else View.GONE)
            if (controls) {
                val icon = if (now?.playing == true) R.drawable.ic_pause else R.drawable.ic_play
                views.setImageViewResource(R.id.widget_toggle, icon)
                listOf(R.id.widget_previous, R.id.widget_toggle, R.id.widget_next).forEach {
                    views.setInt(it, "setColorFilter", painter.ink)
                }
                views.setOnClickPendingIntent(R.id.widget_previous, media(context, WidgetAction.PREVIOUS, 1))
                views.setOnClickPendingIntent(R.id.widget_toggle, media(context, WidgetAction.TOGGLE, 2))
                views.setOnClickPendingIntent(R.id.widget_next, media(context, WidgetAction.NEXT, 3))
            }
            return views
        }

        private fun media(context: Context, action: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
            context,
            code,
            Intent(context, WidgetAction::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE,
        )

        private fun open(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class WidgetAction : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        MediaHub.start(context.applicationContext)
        val audio = context.getSystemService(AudioManager::class.java)
        when (intent.action) {
            PREVIOUS -> MediaHub.previous(audio)
            TOGGLE -> MediaHub.toggle(audio)
            NEXT -> MediaHub.next(audio)
        }
    }

    companion object {
        const val PREVIOUS = "sebelumnya"
        const val TOGGLE = "putar"
        const val NEXT = "berikutnya"
    }
}

class WideWidget : BatteryWidget(WidgetSize.WIDE)

class SmallWidget : BatteryWidget(WidgetSize.SMALL)

class StripWidget : BatteryWidget(WidgetSize.STRIP)

class TinyWidget : BatteryWidget(WidgetSize.TINY)
