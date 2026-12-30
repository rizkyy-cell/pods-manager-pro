package io.github.rizkyycell.podsmanager.art

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import android.view.animation.DecelerateInterpolator
import io.github.rizkyycell.podsmanager.core.BatteryTone
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.core.batteryTone

object BatteryPaint {
    fun color(level: PodLevel, dark: Boolean, good: Int): Int = when {
        level.charging -> good
        else -> when (batteryTone(level.percent)) {
            BatteryTone.GOOD -> good
            BatteryTone.WARN -> if (dark) 0xFFE0B25C.toInt() else 0xFFB07A14.toInt()
            BatteryTone.LOW -> if (dark) 0xFFE57A72.toInt() else 0xFFC2433B.toInt()
        }
    }

    fun draw(canvas: Canvas, box: RectF, fill: Float, charging: Boolean, tint: Int, outline: Int, paint: Paint) {
        val height = box.height()
        val stroke = height * 0.11f
        val tip = height * 0.16f
        val body = RectF(box.left + stroke / 2, box.top + stroke / 2, box.right - tip - stroke / 2, box.bottom - stroke / 2)
        val radius = height * 0.3f
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.color = outline
        canvas.drawRoundRect(body, radius, radius, paint)
        paint.style = Paint.Style.FILL
        val nub = RectF(box.right - tip * 0.75f, box.centerY() - height * 0.16f, box.right, box.centerY() + height * 0.16f)
        canvas.drawRoundRect(nub, tip * 0.4f, tip * 0.4f, paint)
        val gap = stroke * 1.4f
        val inner = RectF(body.left + gap, body.top + gap, body.right - gap, body.bottom - gap)
        paint.color = tint
        if (fill > 0f) {
            val right = inner.left + maxOf(inner.width() * fill.coerceIn(0f, 1f), inner.height() * 0.35f)
            canvas.drawRoundRect(RectF(inner.left, inner.top, right, inner.bottom), radius * 0.6f, radius * 0.6f, paint)
        }
        if (charging) bolt(canvas, box.centerX() - tip / 2, box.centerY(), height * 0.8f, Color.WHITE, paint)
    }

    fun bolt(canvas: Canvas, x: Float, y: Float, size: Float, tint: Int, paint: Paint) {
        val path = Path().apply {
            moveTo(x + size * 0.12f, y - size * 0.5f)
            lineTo(x - size * 0.3f, y + size * 0.08f)
            lineTo(x - size * 0.02f, y + size * 0.08f)
            lineTo(x - size * 0.12f, y + size * 0.5f)
            lineTo(x + size * 0.3f, y - size * 0.1f)
            lineTo(x + size * 0.02f, y - size * 0.1f)
            close()
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = size * 0.16f
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = Color.argb(150, 0, 0, 0)
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.FILL
        paint.color = tint
        canvas.drawPath(path, paint)
    }
}

class BatteryView(
    context: Context,
    private val level: PodLevel,
    private val tint: Int,
    private val outline: Int,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private var animator: ValueAnimator? = null
    private var blink: ValueAnimator? = null
    private var fill = (level.percent ?: 0) / 100f

    fun start() {
        if (!ValueAnimator.areAnimatorsEnabled()) return
        val target = fill
        animator = ValueAnimator.ofFloat(0f, target).apply {
            duration = 700
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                fill = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        if (!level.charging && level.percent != null && batteryTone(level.percent) == BatteryTone.LOW) {
            blink = ValueAnimator.ofFloat(1f, 0.35f).apply {
                duration = 800
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                addUpdateListener { alpha = it.animatedValue as Float }
                start()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        box.set(0f, 0f, width.toFloat(), height.toFloat())
        BatteryPaint.draw(canvas, box, fill, level.charging, tint, outline, paint)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        blink?.cancel()
        super.onDetachedFromWindow()
    }
}
