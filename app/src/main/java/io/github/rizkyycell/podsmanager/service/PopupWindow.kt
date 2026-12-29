package io.github.rizkyycell.podsmanager.service

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.data.PodsState
import io.github.rizkyycell.podsmanager.data.Settings
import io.github.rizkyycell.podsmanager.data.ThemeMode

class PopupWindow(private val context: Context) {
    private val manager = context.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val density = context.resources.displayMetrics.density
    private var root: View? = null

    fun show(state: PodsState, settings: Settings) {
        hide()
        val dark = when (settings.theme) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        }
        val panel = panel(state, dark)
        val container = FrameLayout(context).apply {
            setPadding(dp(12), dp(12), dp(12), dp(28))
            addView(panel)
            setOnClickListener { dismiss() }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && manager.isCrossWindowBlurEnabled) {
                flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                blurBehindRadius = dp(18)
            }
        }
        if (runCatching { manager.addView(container, params) }.isFailure) return
        root = container
        panel.translationY = dp(260).toFloat()
        panel.alpha = 0f
        panel.animate().translationY(0f).alpha(1f).setDuration(280).setInterpolator(DecelerateInterpolator()).start()
        handler.postDelayed({ dismiss() }, settings.popupSeconds * 1_000L)
    }

    fun hide() {
        handler.removeCallbacksAndMessages(null)
        root?.let { view -> runCatching { manager.removeViewImmediate(view) } }
        root = null
    }

    private fun dismiss() {
        val view = root as? FrameLayout ?: return
        handler.removeCallbacksAndMessages(null)
        view.getChildAt(0).animate().translationY(dp(260).toFloat()).alpha(0f).setDuration(200).start()
        handler.postDelayed({ hide() }, 220)
    }

    private fun panel(state: PodsState, dark: Boolean): View {
        val text = if (dark) Color.WHITE else Color.rgb(17, 17, 19)
        val muted = if (dark) Color.rgb(154, 154, 162) else Color.rgb(98, 98, 106)
        val surface = if (dark) Color.argb(235, 20, 20, 23) else Color.argb(240, 246, 246, 248)
        val stroke = if (dark) Color.argb(40, 255, 255, 255) else Color.argb(24, 0, 0, 0)
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
            background = shape(surface, 28).apply { setStroke(dp(1), stroke) }
            addView(label(state.deviceName ?: "TWS", 18f, text, true))
            addView(label("Tersambung", 13f, muted, false))
            val row = LinearLayout(context).apply { setPadding(0, dp(18), 0, 0) }
            if (state.hasPods) {
                row.addView(column("Kiri", state.left, text, muted, dark), weight())
                row.addView(column("Kanan", state.right, text, muted, dark), weight())
                row.addView(column("Case", state.case, text, muted, dark), weight())
            } else {
                row.addView(column("Baterai", PodLevel(state.single), text, muted, dark), weight())
            }
            addView(row)
        }
    }

    private fun column(name: String, level: PodLevel, text: Int, muted: Int, dark: Boolean): View {
        val track = if (dark) Color.argb(40, 255, 255, 255) else Color.argb(28, 0, 0, 0)
        val percent = level.percent ?: 0
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
            addView(label(level.percent?.let { "$it%" } ?: "–", 24f, text, true))
            addView(label(if (level.charging) "$name · mengisi" else name, 12f, muted, false))
            val bar = LinearLayout(context).apply {
                background = shape(track, 4)
                weightSum = 100f
                addView(View(context).apply { background = shape(text, 4) }, LinearLayout.LayoutParams(0, dp(6), percent.toFloat()))
            }
            addView(
                bar,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6)).apply { topMargin = dp(8) },
            )
        }
    }

    private fun label(value: String, size: Float, tint: Int, bold: Boolean) = TextView(context).apply {
        text = value
        textSize = size
        maxLines = 1
        setTextColor(tint)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun shape(fill: Int, radius: Int) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radius).toFloat()
    }

    private fun weight() = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

    private fun dp(value: Int): Int = (value * density).toInt()
}
