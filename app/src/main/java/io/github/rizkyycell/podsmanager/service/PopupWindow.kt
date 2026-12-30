package io.github.rizkyycell.podsmanager.service

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.data.MediaFiles
import io.github.rizkyycell.podsmanager.data.MediaSlot
import io.github.rizkyycell.podsmanager.data.PodsState
import io.github.rizkyycell.podsmanager.data.PopupBackground
import io.github.rizkyycell.podsmanager.data.PopupPosition
import io.github.rizkyycell.podsmanager.data.PopupStyle
import io.github.rizkyycell.podsmanager.data.Settings
import io.github.rizkyycell.podsmanager.data.ThemeMode
import kotlin.concurrent.thread

class PopupWindow(private val context: Context) {
    private data class Tints(val text: Int, val muted: Int, val track: Int)

    private val manager = context.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val uiHandler = Handler(Looper.getMainLooper())
    private val density = context.resources.displayMetrics.density
    private var root: FrameLayout? = null
    private var video: LoopingVideo? = null
    private var hiddenOffset = 0f

    fun show(state: PodsState, settings: Settings) {
        hide()
        val background = usable(settings.popupBackground)
        val dark = isDark(settings, background)
        val tints = Tints(
            text = if (dark) Color.WHITE else Color.rgb(17, 17, 19),
            muted = if (dark) Color.argb(200, 255, 255, 255) else Color.argb(190, 0, 0, 0),
            track = if (dark) Color.argb(60, 255, 255, 255) else Color.argb(36, 0, 0, 0),
        )
        val container = FrameLayout(context)
        root = container
        val compact = settings.popupStyle == PopupStyle.COMPACT
        val content = if (compact) compactContent(state, tints) else cardContent(state, settings, tints, container)
        val media = background == PopupBackground.IMAGE || background == PopupBackground.VIDEO
        val panel = LayeredPanel(context, content, if (media && !compact) dp(250) else 0).apply {
            clipToOutline = true
            this.background = panelBackground(background, settings, dark)
        }
        addMedia(panel, background, settings, container)
        panel.addView(content)
        val metrics = context.resources.displayMetrics
        val side = dp(12)
        val width = minOf(metrics.widthPixels - side * 2, dp(440))
        container.setPadding(side, dp(if (settings.popupPosition == PopupPosition.TOP) 40 else 12), side, dp(28))
        container.addView(
            panel,
            FrameLayout.LayoutParams(width, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL),
        )
        container.setOnClickListener { dismiss() }
        if (runCatching { manager.addView(container, params(settings, background)) }.isFailure) {
            hide()
            return
        }
        hiddenOffset = when (settings.popupPosition) {
            PopupPosition.TOP -> -dp(220).toFloat()
            PopupPosition.CENTER -> dp(40).toFloat()
            PopupPosition.BOTTOM -> dp(260).toFloat()
        }
        panel.translationY = hiddenOffset
        panel.alpha = 0f
        panel.animate().translationY(0f).alpha(1f).setDuration(280).setInterpolator(DecelerateInterpolator()).start()
        if (settings.popupSeconds > 0) handler.postDelayed({ dismiss() }, settings.popupSeconds * 1_000L)
        if (settings.popupVibrate) vibrate()
    }

    private fun vibrate() {
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        runCatching { vibrator.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE)) }
    }

    fun hide() {
        handler.removeCallbacksAndMessages(null)
        video?.release()
        video = null
        root?.let { view -> runCatching { manager.removeViewImmediate(view) } }
        root = null
    }

    private fun dismiss() {
        val panel = root?.getChildAt(0) ?: return
        handler.removeCallbacksAndMessages(null)
        panel.animate().translationY(hiddenOffset).alpha(0f).setDuration(200).start()
        handler.postDelayed({ hide() }, 220)
    }

    private fun params(settings: Settings, background: PopupBackground) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = when (settings.popupPosition) {
            PopupPosition.TOP -> Gravity.TOP
            PopupPosition.CENTER -> Gravity.CENTER
            PopupPosition.BOTTOM -> Gravity.BOTTOM
        }
        val glass = background == PopupBackground.GLASS
        if (glass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && manager.isCrossWindowBlurEnabled) {
            flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            blurBehindRadius = dp(18)
        }
    }

    private fun usable(wanted: PopupBackground): PopupBackground = when {
        wanted == PopupBackground.IMAGE && !MediaFiles.exists(context, MediaSlot.IMAGE) -> PopupBackground.GLASS
        wanted == PopupBackground.VIDEO && !MediaFiles.exists(context, MediaSlot.VIDEO) -> PopupBackground.GLASS
        else -> wanted
    }

    private fun isDark(settings: Settings, background: PopupBackground): Boolean = when (background) {
        PopupBackground.IMAGE, PopupBackground.VIDEO -> true
        PopupBackground.COLOR -> {
            val middle = ColorUtils.blendARGB(settings.popupColorStart, settings.popupColorEnd, 0.5f)
            ColorUtils.calculateLuminance(middle or 0xFF000000.toInt()) < 0.4
        }
        PopupBackground.GLASS -> when (settings.theme) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        }
    }

    private fun panelBackground(background: PopupBackground, settings: Settings, dark: Boolean): GradientDrawable {
        val stroke = if (dark) Color.argb(40, 255, 255, 255) else Color.argb(24, 0, 0, 0)
        val drawable = when (background) {
            PopupBackground.COLOR -> GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(settings.popupColorStart, settings.popupColorEnd),
            )
            PopupBackground.GLASS -> GradientDrawable().apply {
                setColor(if (dark) Color.argb(235, 20, 20, 23) else Color.argb(240, 246, 246, 248))
            }
            else -> GradientDrawable().apply { setColor(Color.rgb(20, 20, 23)) }
        }
        return drawable.apply {
            cornerRadius = dp(28).toFloat()
            setStroke(dp(1), stroke)
        }
    }

    private fun addMedia(panel: FrameLayout, background: PopupBackground, settings: Settings, owner: View) {
        val view: View = when (background) {
            PopupBackground.IMAGE -> ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                load(this, MediaSlot.IMAGE, 1_080, owner)
            }
            PopupBackground.VIDEO -> LoopingVideo(context, MediaFiles.file(context, MediaSlot.VIDEO)).also { video = it }
            else -> return
        }
        if (settings.popupBlur > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val radius = dp(settings.popupBlur).toFloat()
            view.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
        }
        panel.addView(view)
        panel.addView(
            View(context).apply {
                this.background = ColorDrawable(Color.argb(settings.popupDim.coerceIn(0, 90) * 255 / 100, 0, 0, 0))
            },
        )
    }

    private fun load(target: ImageView, slot: MediaSlot, maxSide: Int, owner: View) {
        val file = MediaFiles.file(context, slot)
        thread(name = "popup-media") {
            val drawable = MediaFiles.decode(file, maxSide) ?: return@thread
            uiHandler.post {
                if (root === owner) {
                    target.setImageDrawable(drawable)
                    MediaFiles.animate(drawable)
                }
            }
        }
    }

    private fun cardContent(
        state: PodsState,
        settings: Settings,
        tints: Tints,
        owner: View,
    ): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.BOTTOM
        setPadding(dp(20), dp(20), dp(20), dp(20))
        if (settings.podsPhoto && MediaFiles.exists(context, MediaSlot.PODS)) {
            val photo = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                background = shape(tints.track, 20)
                load(this, MediaSlot.PODS, 512, owner)
            }
            addView(
                photo,
                LinearLayout.LayoutParams(dp(110), dp(110)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    bottomMargin = dp(14)
                },
            )
        }
        addView(label(state.deviceName ?: "TWS", 18f, tints.text, true))
        addView(label(if (state.connected) "Tersambung" else "Terputus", 13f, tints.muted, false))
        val row = LinearLayout(context).apply { setPadding(0, dp(18), 0, 0) }
        if (state.hasPods) {
            row.addView(column("Kiri", state.left, tints), weight())
            row.addView(column("Kanan", state.right, tints), weight())
            row.addView(column("Case", state.case, tints), weight())
        } else {
            row.addView(column("Baterai", PodLevel(state.single), tints), weight())
        }
        addView(row)
    }

    private fun compactContent(state: PodsState, tints: Tints): View = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(20), dp(14), dp(20), dp(14))
        addView(label(state.deviceName ?: "TWS", 15f, tints.text, true), weight())
        val parts = if (state.hasPods) {
            listOf("L" to state.left, "R" to state.right, "Case" to state.case).filter { it.second.percent != null }
        } else {
            listOf("" to PodLevel(state.single))
        }
        parts.forEach { (name, level) ->
            val value = level.percent?.let { "$it%" } ?: "–"
            val bolt = if (level.charging) "⚡" else ""
            addView(label("$name $bolt$value".trim(), 14f, tints.text, true).apply { setPadding(dp(12), 0, 0, 0) })
        }
    }

    private fun column(name: String, level: PodLevel, tints: Tints): View {
        val percent = level.percent ?: 0
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
            addView(label(level.percent?.let { "$it%" } ?: "–", 24f, tints.text, true))
            addView(label(if (level.charging) "$name · mengisi" else name, 12f, tints.muted, false))
            val bar = LinearLayout(context).apply {
                background = shape(tints.track, 4)
                weightSum = 100f
                addView(
                    View(context).apply { background = shape(tints.text, 4) },
                    LinearLayout.LayoutParams(0, dp(6), percent.toFloat()),
                )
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
        ellipsize = TextUtils.TruncateAt.END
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
