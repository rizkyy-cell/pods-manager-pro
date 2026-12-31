package io.github.rizkyycell.podsmanager.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import io.github.rizkyycell.podsmanager.data.PodsState
import io.github.rizkyycell.podsmanager.data.PopupMotion
import io.github.rizkyycell.podsmanager.data.PopupPosition
import io.github.rizkyycell.podsmanager.data.Settings
import kotlin.math.abs

class SwipeAway(private val direction: PopupPosition, private val limit: Float, private val onClose: (Float) -> Unit) :
    View.OnTouchListener {
    private var from = 0f
    private var moved = false

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(view: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                from = event.rawY
                moved = false
            }
            MotionEvent.ACTION_MOVE -> {
                val distance = event.rawY - from
                if (abs(distance) > limit / 6) moved = true
                view.translationY = when (direction) {
                    PopupPosition.TOP -> distance.coerceAtMost(limit / 8)
                    PopupPosition.CENTER -> distance
                    PopupPosition.BOTTOM -> distance.coerceAtLeast(-limit / 8)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val distance = view.translationY
                when {
                    !moved -> view.performClick()
                    abs(distance) > limit -> onClose(distance)
                    else -> view.animate().translationY(0f).setDuration(180).start()
                }
            }
        }
        return true
    }
}

class PopupWindow(private val context: Context) {
    private val manager = context.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val density = context.resources.displayMetrics.density
    private var root: FrameLayout? = null
    private var card: PopupCard? = null
    private var motion = PopupMotion.SLIDE
    private var hiddenOffset = 0f
    private var leaving = false
    val visible: Boolean get() = root != null && !leaving

    @SuppressLint("ClickableViewAccessibility")
    fun show(state: PodsState, settings: Settings) {
        hide()
        val container = FrameLayout(context)
        val panel = PopupCard(context, state, settings) { dismiss() }
        root = container
        card = panel
        motion = settings.popupMotion
        val metrics = context.resources.displayMetrics
        val side = dp(12)
        val width = minOf(metrics.widthPixels - side * 2, dp(440))
        container.setPadding(side, dp(if (settings.popupPosition == PopupPosition.TOP) 40 else 12), side, dp(28))
        container.clipToPadding = false
        container.addView(
            panel,
            FrameLayout.LayoutParams(width, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL),
        )
        panel.setOnClickListener { dismiss() }
        panel.setOnTouchListener(SwipeAway(settings.popupPosition, dp(56).toFloat()) { distance -> dismiss(distance) })
        if (runCatching { manager.addView(container, params(settings, panel.glass)) }.isFailure) {
            hide()
            return
        }
        hiddenOffset = when (settings.popupPosition) {
            PopupPosition.TOP -> -dp(260).toFloat()
            PopupPosition.CENTER -> dp(60).toFloat()
            PopupPosition.BOTTOM -> dp(320).toFloat()
        }
        enter(panel)
        Chime.play(settings.popupSound)
        renew(settings)
        if (settings.popupVibrate) vibrate()
    }

    fun renew(settings: Settings) {
        handler.removeCallbacksAndMessages(null)
        if (settings.popupSeconds > 0) handler.postDelayed({ dismiss() }, settings.popupSeconds * 1_000L)
    }

    fun hide() {
        leaving = false
        handler.removeCallbacksAndMessages(null)
        card?.release()
        card = null
        root?.let { view -> runCatching { manager.removeViewImmediate(view) } }
        root = null
    }

    private fun enter(panel: View) {
        if (ValueAnimator.areAnimatorsEnabled()) {
            panel.alpha = 0f
            when (motion) {
                PopupMotion.SLIDE, PopupMotion.BOUNCE -> panel.translationY = hiddenOffset
                PopupMotion.ZOOM -> {
                    panel.scaleX = 0.7f
                    panel.scaleY = 0.7f
                }
                PopupMotion.FADE -> Unit
            }
            val bounce = motion == PopupMotion.BOUNCE || motion == PopupMotion.ZOOM
            panel.animate()
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(if (bounce) 460 else 320)
                .setInterpolator(if (bounce) OvershootInterpolator(1.1f) else DecelerateInterpolator(1.6f))
                .start()
        }
        card?.start()
    }

    private fun dismiss(swiped: Float = 0f) {
        val panel = card ?: return
        handler.removeCallbacksAndMessages(null)
        leaving = true
        val exit = panel.animate().alpha(0f).setDuration(210).setInterpolator(DecelerateInterpolator())
        when {
            swiped != 0f -> exit.translationY(swiped * 3)
            motion == PopupMotion.ZOOM -> exit.scaleX(0.8f).scaleY(0.8f)
            motion == PopupMotion.FADE -> Unit
            else -> exit.translationY(hiddenOffset)
        }
        exit.start()
        handler.postDelayed({ hide() }, 230)
    }

    private fun vibrate() {
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        runCatching { vibrator.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE)) }
    }

    private fun params(settings: Settings, glass: Boolean) = WindowManager.LayoutParams(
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
        if (glass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && manager.isCrossWindowBlurEnabled) {
            flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            blurBehindRadius = dp(18)
        }
    }

    private fun dp(value: Int): Int = (value * density).toInt()
}
