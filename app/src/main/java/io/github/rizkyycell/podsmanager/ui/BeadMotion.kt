package io.github.rizkyycell.podsmanager.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BeadMotion(private val scope: CoroutineScope, private val last: Int) {
    private val spot = Animatable(0f, 0.001f)
    private val speed = Animatable(0f, 0.01f)
    private val push = Animatable(0f, 0.001f)
    private val wide = Animatable(1f, 0.001f)
    private val tall = Animatable(1f, 0.001f)
    private val pull = Animatable(0f, 0.5f)
    private val tracker = VelocityTracker()
    private var journey: Job? = null
    private var relax: Job? = null
    private var broken = false

    var free by mutableStateOf(true)
        private set
    var goal by mutableFloatStateOf(0f)
        private set

    val place: Float get() = spot.value
    val press: Float get() = push.value
    val lean: Float get() = pull.value
    val scaleX: Float get() = wide.value / (1f - (abs(speed.value) * 0.075f).coerceAtMost(STRETCH))
    val scaleY: Float get() = tall.value * (1f - (abs(speed.value) * 0.025f).coerceAtMost(STRETCH))

    fun grab(from: Float) {
        journey?.cancel()
        hold(from)
    }

    fun drag(steps: Float, pixels: Float, time: Long) {
        goal = (goal + steps).coerceIn(0f, last.toFloat())
        scope.launch { spot.animateTo(goal, spring(1f, 1_000f, 0.001f)) }
        tracker.addPosition(time, Offset(goal, 0f))
        scope.launch { pull.snapTo(pull.value + pixels) }
        scope.launch { speed.animateTo(tracker.calculateVelocity().x / last, spring(0.5f, 300f, 0.01f)) }
    }

    fun letGo(pages: suspend (Int) -> Unit) {
        if (broken) {
            settle(pages = pages)
            return
        }
        release()
        free = true
    }

    fun travel(from: Float, to: Int, pages: suspend (Int) -> Unit) {
        grab(from)
        settle(to, pages)
    }

    fun settle(to: Int = goal.roundToInt(), pages: suspend (Int) -> Unit) {
        goal = to.toFloat()
        journey?.cancel()
        journey = scope.launch {
            val turning = launch { pages(to) }
            launch { spot.animateTo(goal, spring(1f, 1_000f, 0.001f)) }
            launch { speed.animateTo(0f, spring(0.5f, 300f, 0.01f)) }
            launch { pull.animateTo(0f, spring(1f, 300f, 0.5f)) }
            snapshotFlow { spot.value }.first { abs(it - goal) < last * 0.025f }
            release()
            turning.join()
            free = true
        }
    }

    private fun hold(from: Float) {
        relax?.cancel()
        broken = !free
        if (free) {
            goal = from
            scope.launch(start = CoroutineStart.UNDISPATCHED) { spot.snapTo(from) }
            free = false
        }
        tracker.resetTracking()
        scope.launch { push.animateTo(1f, spring(1f, 1_000f, 0.001f)) }
        scope.launch { wide.animateTo(PRESSED, spring(0.6f, 250f, 0.001f)) }
        scope.launch { tall.animateTo(PRESSED, spring(0.7f, 250f, 0.001f)) }
    }

    private fun release() {
        relax?.cancel()
        relax = scope.launch {
            launch { push.animateTo(0f, spring(1f, 1_000f, 0.001f)) }
            launch { wide.animateTo(1f, spring(0.6f, 250f, 0.001f)) }
            launch { tall.animateTo(1f, spring(0.7f, 250f, 0.001f)) }
            launch { speed.animateTo(0f, spring(0.5f, 300f, 0.01f)) }
            launch { pull.animateTo(0f, spring(1f, 300f, 0.5f)) }
        }
    }

    private companion object {
        const val PRESSED = 78f / 56f
        const val STRETCH = 0.2f
    }
}
