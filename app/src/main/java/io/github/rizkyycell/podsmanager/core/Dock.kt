package io.github.rizkyycell.podsmanager.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

data class Blob(val x: Float, val y: Float, val wide: Float, val tall: Float) {
    fun grow(factor: Float): Blob = copy(wide = wide * factor, tall = tall * factor)
}

class Dock(private val width: Float, private val unit: Float, private val count: Int, private val rtl: Boolean) {
    val part: Float = (width - 2 * (SIDE + INNER) * unit) / count
    private val floor = (TOP + ORB + GAP + BAR) * unit

    fun bar(fold: Float): Blob {
        val wide = mix(width - 2 * SIDE * unit, PAIR * unit, fold)
        val tall = mix(BAR * unit, SMALL * unit, fold)
        return Blob(flip(width - SIDE * unit - wide / 2), floor - tall / 2, wide / 2, tall / 2)
    }

    fun orb(fold: Float): Blob {
        val size = mix(ORB * unit, INSIDE * unit, fold) / 2
        val x = mix(slot(count - 1f), width - (SIDE + SMALL / 2) * unit, fold)
        val y = mix((TOP + ORB / 2) * unit, floor - SMALL / 2 * unit, fold)
        return Blob(flip(x), y, size, size)
    }

    fun item(index: Float, fold: Float): Float = flip(mix(slot(index), width - (SIDE + PAIR - SMALL / 2) * unit, fold))

    fun bead(place: Float, fold: Float, wide: Float, tall: Float): Blob =
        Blob(item(place, fold), bar(fold).y, part / 2 * wide, BEAD / 2 * unit * tall)

    fun swell(press: Float): Float = 1f + SWELL * unit / (width - 2 * SIDE * unit) * press

    fun lean(share: Float): Float {
        val part = share.coerceIn(-1f, 1f)
        val rest = 1f - abs(part)
        return LEAN * unit * (1f - rest * rest) * if (part < 0) -1 else 1
    }

    fun melt(fold: Float): Float = MELT * unit * sin(fold.coerceIn(0f, 1f) * PI).toFloat()

    fun steps(distance: Float): Float = distance / part * if (rtl) -1 else 1

    private fun slot(index: Float): Float = (SIDE + INNER) * unit + part * (index + 0.5f)

    private fun flip(x: Float): Float = if (rtl) width - x else x

    private fun mix(from: Float, to: Float, amount: Float): Float = from + (to - from) * amount

    companion object {
        const val TOP = 26f
        const val ORB = 54f
        const val GAP = 10f
        const val BAR = 64f
        const val BOTTOM = 12f
        const val SIDE = 14f
        const val INNER = 4f
        const val SMALL = 58f
        const val PAIR = 112f
        const val INSIDE = 50f
        const val BEAD = 56f
        const val SWELL = 16f
        const val LEAN = 4f
        const val MELT = 30f
        const val HEIGHT = TOP + ORB + GAP + BAR + BOTTOM
    }
}

class FoldTrack(private val step: Float) {
    private var travel = 0f

    fun move(distance: Float): Boolean? {
        if (distance == 0f) return null
        if (travel * distance < 0) travel = 0f
        travel += distance
        if (abs(travel) < step) return null
        val up = travel < 0
        travel = 0f
        return up
    }
}
