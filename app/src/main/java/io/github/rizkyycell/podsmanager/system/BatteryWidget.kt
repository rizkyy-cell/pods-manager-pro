package io.github.rizkyycell.podsmanager.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import io.github.rizkyycell.podsmanager.MainActivity
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.PodsState

abstract class BatteryWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val state = PodsRepository.state.value
            draw(context, manager, WideWidget::class.java, state, ::wide)
            draw(context, manager, SmallWidget::class.java, state, ::small)
            draw(context, manager, StripWidget::class.java, state, ::strip)
        }

        private fun draw(
            context: Context,
            manager: AppWidgetManager,
            type: Class<*>,
            state: PodsState,
            build: (Context, PodsState) -> RemoteViews,
        ) {
            val component = ComponentName(context, type)
            if (manager.getAppWidgetIds(component).isEmpty()) return
            runCatching { manager.updateAppWidget(component, build(context, state)) }
        }

        private fun wide(context: Context, state: PodsState): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_wide)
            views.setTextViewText(R.id.widget_name, title(state))
            if (state.hasPods || state.single == null) {
                column(views, state.left, "Kiri", R.id.left_value, R.id.left_bar, R.id.left_label)
                column(views, state.right, "Kanan", R.id.right_value, R.id.right_bar, R.id.right_label)
                column(views, state.case, "Case", R.id.case_value, R.id.case_bar, R.id.case_label)
                views.setViewVisibility(R.id.right_column, View.VISIBLE)
                views.setViewVisibility(R.id.case_column, View.VISIBLE)
            } else {
                column(views, PodLevel(state.single), "Baterai", R.id.left_value, R.id.left_bar, R.id.left_label)
                views.setViewVisibility(R.id.right_column, View.GONE)
                views.setViewVisibility(R.id.case_column, View.GONE)
            }
            views.setOnClickPendingIntent(R.id.widget_root, open(context))
            return views
        }

        private fun small(context: Context, state: PodsState): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_small)
            views.setTextViewText(R.id.widget_name, title(state))
            views.setTextViewText(R.id.small_value, state.headline?.let { "$it%" } ?: "–")
            val case = state.case.percent
            views.setTextViewText(R.id.small_case, if (case != null) "Case $case%" else "")
            views.setProgressBar(R.id.small_bar, 100, state.headline ?: 0, false)
            views.setOnClickPendingIntent(R.id.widget_root, open(context))
            return views
        }

        private fun strip(context: Context, state: PodsState): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_strip)
            fun text(name: String, level: PodLevel) =
                "$name ${level.percent?.let { "$it%" } ?: "–"}${if (level.charging) " ⚡" else ""}"
            val single = !state.hasPods && state.single != null
            val left = if (single) text("TWS", PodLevel(state.single)) else text("L", state.left)
            views.setTextViewText(R.id.strip_left, left)
            views.setTextViewText(R.id.strip_right, if (single) "" else text("R", state.right))
            views.setTextViewText(R.id.strip_case, if (single) "" else text("Case", state.case))
            views.setOnClickPendingIntent(R.id.widget_root, open(context))
            return views
        }

        private fun column(views: RemoteViews, level: PodLevel, name: String, value: Int, bar: Int, label: Int) {
            views.setTextViewText(value, level.percent?.let { "$it%" } ?: "–")
            views.setProgressBar(bar, 100, level.percent ?: 0, false)
            views.setTextViewText(label, if (level.charging) "$name ⚡" else name)
        }

        private fun title(state: PodsState): String {
            val name = state.shownName ?: return "Belum ada TWS"
            return if (state.connected) name else "$name · terputus"
        }

        private fun open(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class WideWidget : BatteryWidget()

class SmallWidget : BatteryWidget()

class StripWidget : BatteryWidget()
