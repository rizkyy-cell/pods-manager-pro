package io.github.rizkyycell.podsmanager.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.LruCache
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.art.ArtKind
import io.github.rizkyycell.podsmanager.art.ArtView
import io.github.rizkyycell.podsmanager.art.BatteryPaint
import io.github.rizkyycell.podsmanager.art.BatteryView
import io.github.rizkyycell.podsmanager.core.DeviceKind
import io.github.rizkyycell.podsmanager.core.ImagePlace
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.MediaFiles
import io.github.rizkyycell.podsmanager.data.MediaSlot
import io.github.rizkyycell.podsmanager.data.PodsState
import io.github.rizkyycell.podsmanager.data.PopupBackground
import io.github.rizkyycell.podsmanager.data.PopupShape
import io.github.rizkyycell.podsmanager.data.PopupStyle
import io.github.rizkyycell.podsmanager.data.PopupTitle
import io.github.rizkyycell.podsmanager.data.Settings
import io.github.rizkyycell.podsmanager.data.ThemeMode
import kotlin.concurrent.thread

@SuppressLint("ViewConstructor")
class PopupCard(
    context: Context,
    private val state: PodsState,
    private val settings: Settings,
    private val onClose: (() -> Unit)? = null,
) : FrameLayout(context) {
    private data class Tints(val text: Int, val muted: Int, val track: Int, val good: Int)

    private val uiHandler = Handler(Looper.getMainLooper())
    private val density = context.resources.displayMetrics.density
    private val kind = usable(settings.popupBackground)
    private val dark = isDark()
    private val tints = Tints(
        text = if (dark) Color.WHITE else Color.rgb(17, 17, 19),
        muted = if (dark) Color.argb(200, 255, 255, 255) else Color.argb(190, 0, 0, 0),
        track = if (dark) Color.argb(110, 255, 255, 255) else Color.argb(90, 0, 0, 0),
        good = if (dark) 0xFF7FD6A0.toInt() else 0xFF2F8F57.toInt(),
    )
    private val videos = ArrayList<LoopingVideo>()
    private val batteries = ArrayList<BatteryView>()
    private val spinning = ArrayList<ArtView>()
    private val buds = ArrayList<View>()
    private var lid: ArtView? = null
    private var closed = false
    private val shape = if (kind == PopupBackground.IMAGE || kind == PopupBackground.VIDEO) settings.popupShape else PopupShape.WIDE
    private val place = ImagePlace.decode(settings.popupPlace)

    val glass: Boolean get() = kind == PopupBackground.GLASS

    init {
        val compact = settings.popupStyle == PopupStyle.COMPACT
        val content = if (compact) compactContent() else cardContent()
        val media = kind == PopupBackground.IMAGE || kind == PopupBackground.VIDEO
        val panel = LayeredPanel(context, content, if (media && !compact) dp(250) else 0, if (compact) 0f else shape.height).apply {
            clipToOutline = true
            background = panelBackground()
        }
        addMedia(panel)
        panel.addView(content)
        if (settings.introVideo && !compact && MediaFiles.exists(context, MediaSlot.INTRO)) addIntro(panel, content)
        addView(
            panel,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT),
        )
        onClose?.let { addClose(it, compact) }
    }

    private fun addClose(action: () -> Unit, compact: Boolean) {
        val button = ImageView(context).apply {
            setImageResource(R.drawable.ic_close)
            setColorFilter(tints.muted)
            contentDescription = tr("Tutup")
            val inset = dp(12)
            setPadding(inset, inset, inset, inset)
            setOnClickListener { action() }
        }
        val place = Gravity.END or if (compact) Gravity.CENTER_VERTICAL else Gravity.TOP
        addView(button, FrameLayout.LayoutParams(dp(44), dp(44), place).apply { if (!compact) setMargins(0, dp(4), dp(4), 0) })
    }

    fun start() {
        batteries.forEach { it.start() }
        spinning.forEach { it.spin() }
        lid?.open()
        if (lid == null && state.kind == DeviceKind.TWS) return
        if (!ValueAnimator.areAnimatorsEnabled()) return
        buds.forEachIndexed { index, view ->
            view.translationY = dp(34).toFloat()
            view.alpha = 0f
            view.animate()
                .translationY(0f)
                .alpha(1f)
                .setStartDelay(280L + index * 90L)
                .setDuration(420)
                .setInterpolator(OvershootInterpolator(1.4f))
                .start()
        }
    }

    fun settle() {
        batteries.forEach { it.start() }
        spinning.forEach { it.spin() }
        lid?.open()
    }

    fun release() {
        closed = true
        videos.forEach { it.release() }
        videos.clear()
        spinning.forEach { it.stop() }
    }

    override fun onDetachedFromWindow() {
        release()
        super.onDetachedFromWindow()
    }

    private fun usable(wanted: PopupBackground): PopupBackground = when {
        wanted == PopupBackground.IMAGE && !MediaFiles.exists(context, MediaSlot.IMAGE) -> PopupBackground.GLASS
        wanted == PopupBackground.VIDEO && !MediaFiles.exists(context, MediaSlot.VIDEO) -> PopupBackground.GLASS
        else -> wanted
    }

    private fun isDark(): Boolean = when (kind) {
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

    private fun panelBackground(): GradientDrawable {
        val stroke = if (dark) Color.argb(40, 255, 255, 255) else Color.argb(24, 0, 0, 0)
        val drawable = when (kind) {
            PopupBackground.COLOR -> GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(settings.popupColorStart, settings.popupColorEnd),
            )
            PopupBackground.GLASS -> GradientDrawable().apply {
                setColor(if (dark) Color.argb(225, 20, 20, 23) else Color.argb(232, 246, 246, 248))
            }
            else -> GradientDrawable().apply { setColor(Color.rgb(20, 20, 23)) }
        }
        return drawable.apply {
            cornerRadius = dp(30).toFloat()
            setStroke(dp(1), stroke)
        }
    }

    private fun addMedia(panel: ViewGroup) {
        val view: View = when (kind) {
            PopupBackground.IMAGE -> PlacedImage(context, place).apply {
                load(this, MediaSlot.IMAGE, 1_080)
            }
            PopupBackground.VIDEO ->
                LoopingVideo(context, MediaFiles.file(context, MediaSlot.VIDEO), place).also { videos.add(it) }
            else -> return
        }
        if (settings.popupBlur > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val radius = dp(settings.popupBlur).toFloat()
            view.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
        }
        panel.addView(view)
        panel.addView(
            View(context).apply {
                background = ColorDrawable(Color.argb(settings.popupDim.coerceIn(0, 90) * 255 / 100, 0, 0, 0))
            },
        )
    }

    private fun addIntro(panel: ViewGroup, content: View) {
        content.alpha = 0f
        var shown = false
        lateinit var video: LoopingVideo
        val reveal = {
            if (!shown) {
                shown = true
                content.animate().alpha(1f).setDuration(260).start()
                video.animate().alpha(0f).setDuration(260).start()
            }
        }
        video = LoopingVideo(context, MediaFiles.file(context, MediaSlot.INTRO), ImagePlace()) { uiHandler.post { reveal() } }
        videos.add(video)
        panel.addView(video)
        uiHandler.postDelayed({ reveal() }, INTRO_LIMIT)
    }

    private fun load(target: ImageView, slot: MediaSlot, maxSide: Int) {
        val file = MediaFiles.file(context, slot)
        val key = "${file.path}:${file.lastModified()}:$maxSide"
        stills.get(key)?.let {
            target.setImageBitmap(it)
            return
        }
        thread(name = "popup-media") {
            val drawable = MediaFiles.decode(file, maxSide) ?: return@thread
            (drawable as? BitmapDrawable)?.bitmap?.let { stills.put(key, it) }
            uiHandler.post {
                if (!closed) {
                    target.setImageDrawable(drawable)
                    MediaFiles.animate(drawable)
                }
            }
        }
    }

    private fun cardContent(): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.BOTTOM
        setPadding(dp(18), dp(20), dp(18), dp(20))
        if (settings.popupTitle == PopupTitle.TOP) heading(this, Gravity.CENTER)
        if (settings.popupTitle == PopupTitle.LEFT) heading(this, Gravity.START)
        if (shape != PopupShape.WIDE) addView(View(context), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        val photo = settings.podsPhoto && MediaFiles.exists(context, MediaSlot.PODS)
        if (photo) {
            val view = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                background = GradientDrawable().apply { cornerRadius = dp(20).toFloat() }
                load(this, MediaSlot.PODS, 640)
            }
            addView(view, LinearLayout.LayoutParams(dp(130), dp(130)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(12)
            })
        }
        val row = LinearLayout(context).apply {
            gravity = Gravity.BOTTOM
            setPadding(0, dp(14), 0, 0)
        }
        val solo = state.solo
        if (solo == null) {
            row.addView(column("L", state.left, if (photo) null else bud(false)), weight(1f))
            row.addView(column("R", state.right, if (photo) null else bud(true)), weight(1f))
            row.addView(column(tr("Case"), state.case, if (photo) null else box()), weight(1.35f))
        } else {
            row.addView(column("", solo, if (photo) null else soloPicture()), weight(1f))
        }
        addView(row, wide())
        if (settings.popupTitle == PopupTitle.BOTTOM) {
            addView(View(context), LinearLayout.LayoutParams(1, dp(10)))
            heading(this, Gravity.CENTER)
        }
    }

    private fun heading(target: LinearLayout, side: Int) {
        val top = settings.popupTitle != PopupTitle.BOTTOM
        val edge = if (onClose != null && top) dp(28) else 0
        val name = label(state.shownName ?: "TWS", 19f, tints.text, true)
        val status = label(tr(if (state.connected) "Tersambung" else "Terputus"), 13f, tints.muted, false)
        listOf(name, status).forEach { view ->
            view.gravity = side
            view.setPaddingRelative(if (side == Gravity.CENTER) edge else 0, 0, edge, 0)
            target.addView(view, wide())
        }
    }

    private fun bud(right: Boolean): View {
        val slot = if (right) MediaSlot.STICKER_RIGHT else MediaSlot.STICKER_LEFT
        val view = sticker(slot) ?: if (settings.popupSpin) {
            ArtView(context, settings.art, ArtKind.spinBud(settings.look), right).also { spinning.add(it) }
        } else {
            ArtView(context, settings.art, ArtKind.bud(settings.look), right)
        }
        buds.add(view)
        return view
    }

    private fun box(): View = sticker(MediaSlot.STICKER_CASE) ?: when {
        settings.popupSpin -> ArtView(context, settings.art, ArtKind.spinCase(settings.look)).also { spinning.add(it) }
        settings.popupIntro -> ArtView(context, settings.art, ArtKind.lid(settings.look)).also { lid = it }
        else -> ArtView(context, settings.art, ArtKind.case(settings.look))
    }

    private fun soloPicture(): View {
        if (state.kind == DeviceKind.TWS) return box()
        val view = sticker(MediaSlot.STICKER_CASE) ?: ArtView(context, settings.art, ArtKind.of(if (state.solo == null) DeviceKind.TWS else state.kind, settings.look))
        buds.add(view)
        return view
    }

    private fun sticker(slot: MediaSlot): View? {
        if (slot.name !in settings.stickers || !MediaFiles.exists(context, slot)) return null
        return ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            load(this, slot, 420)
        }
    }

    private fun column(name: String, level: PodLevel, picture: View?): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(3), 0, dp(3), 0)
        if (picture != null) {
            addView(picture, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(104)))
        }
        if (state.wired) return@apply
        val tone = BatteryPaint.color(level, dark, tints.good)
        val battery = BatteryView(context, level, tone, tints.track).also { batteries.add(it) }
        addView(battery, LinearLayout.LayoutParams(dp(36), dp(17)).apply { topMargin = dp(12) })
        val value = level.percent?.let { "$it%" } ?: "–"
        val low = tone != tints.good
        addView(
            label("$name $value".trim(), 14f, if (low) tone else tints.text, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(6), 0, 0)
                contentDescription = "$name $value" + if (level.charging) ", " + tr("Mengisi daya") else ""
            },
        )
    }

    private fun compactContent(): View = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPaddingRelative(dp(16), dp(12), dp(if (onClose != null) 44 else 18), dp(12))
        val picture = sticker(MediaSlot.STICKER_CASE) ?: ArtView(context, settings.art, ArtKind.of(if (state.solo == null) DeviceKind.TWS else state.kind, settings.look))
        addView(picture, LinearLayout.LayoutParams(dp(44), dp(36)).apply { rightMargin = dp(10) })
        addView(label(state.shownName ?: "TWS", 15f, tints.text, true), weight(1f))
        val solo = state.solo
        val parts = when {
            state.wired -> emptyList()
            solo != null -> listOf("" to solo)
            else -> listOf("L" to state.left, "R" to state.right, tr("Case") to state.case).filter { it.second.percent != null }
        }
        parts.forEach { (name, level) ->
            val tone = BatteryPaint.color(level, dark, tints.good)
            val value = level.percent?.let { "$it%" } ?: "–"
            val bolt = if (level.charging) "⚡" else ""
            val view = label("$name $bolt$value".trim(), 13f, if (tone == tints.good) tints.text else tone, true)
            addView(view.apply { setPadding(dp(10), 0, 0, 0) })
        }
    }

    private fun label(value: String, size: Float, tint: Int, bold: Boolean) = TextView(context).apply {
        text = value
        val zoom = resources.configuration.fontScale.coerceIn(0.85f, 1.15f)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, size * density * zoom * settings.popupText / 100f)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setTextColor(tint)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun wide() = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)

    private fun weight(value: Float) = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, value)

    private fun dp(value: Int): Int = (value * density).toInt()

    private companion object {
        const val INTRO_LIMIT = 6_000L
        val stills = LruCache<String, Bitmap>(4)
    }
}
