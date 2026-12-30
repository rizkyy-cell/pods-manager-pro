package io.github.rizkyycell.podsmanager.art

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.view.View
import android.view.animation.LinearInterpolator
import io.github.rizkyycell.podsmanager.data.ArtColor

class ArtView(
    context: Context,
    private val color: ArtColor,
    private var kind: ArtKind,
    private val mirror: Boolean = false,
) : View(context) {
    private var sheet = Art.sheet(context, kind, color)
    private val box = RectF()
    private var animator: ValueAnimator? = null
    private var frame = 0

    fun show(next: ArtKind, index: Int = 0) {
        kind = next
        sheet = Art.sheet(context, next, color)
        frame = index
        invalidate()
    }

    fun spin() = run(ArtKind.SPIN_BUD.frames, SPIN_TIME, ValueAnimator.INFINITE)

    fun open() = run(ArtKind.LID.frames, OPEN_TIME, 0)

    fun stop() {
        animator?.cancel()
        animator = null
    }

    private fun run(frames: Int, time: Long, repeat: Int) {
        stop()
        if (!ValueAnimator.areAnimatorsEnabled()) {
            frame = if (repeat == 0) frames - 1 else 0
            invalidate()
            return
        }
        animator = ValueAnimator.ofInt(0, if (repeat == 0) frames - 1 else frames).apply {
            duration = time
            repeatCount = repeat
            interpolator = LinearInterpolator()
            addUpdateListener {
                val next = it.animatedValue as Int
                if (next != frame) {
                    frame = next
                    invalidate()
                }
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        box.set(0f, 0f, width.toFloat(), height.toFloat())
        Art.draw(canvas, sheet, kind, frame, mirror, box)
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val SPIN_TIME = 3_200L
        const val OPEN_TIME = 650L
    }
}
