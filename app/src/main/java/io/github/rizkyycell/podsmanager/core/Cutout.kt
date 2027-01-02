package io.github.rizkyycell.podsmanager.core

import kotlin.math.abs
import kotlin.math.roundToInt

data class Span(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

object Cutout {
    private const val SEEN = 24
    private const val MARGIN = 0.05f

    fun clear(pixels: IntArray): Boolean = pixels.count { it ushr 24 < 250 } > pixels.size / 50

    fun bounds(pixels: IntArray, width: Int, height: Int): Span? {
        var left = width
        var top = height
        var right = -1
        var bottom = -1
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (pixels[y * width + x] ushr 24 <= SEEN) continue
                if (x < left) left = x
                if (x > right) right = x
                if (y < top) top = y
                bottom = y
            }
        }
        return if (right < 0) null else Span(left, top, right + 1, bottom + 1)
    }

    fun frame(content: Span, ratio: Float): Pair<Int, Int> {
        val wide = content.width * (1 + 2 * MARGIN)
        val tall = content.height * (1 + 2 * MARGIN)
        return if (wide / tall > ratio) wide.roundToInt() to (wide / ratio).roundToInt() else (tall * ratio).roundToInt() to tall.roundToInt()
    }

    fun plain(pixels: IntArray, width: Int, height: Int, reach: Int = 42, step: Int = 14): IntArray {
        fun empty(index: Int) = pixels[index] ushr 24 <= SEEN
        val seeds = edges(pixels, width, height).filterNot { empty(it) }
        if (seeds.isEmpty()) return pixels.copyOf()
        val shades = groups(seeds.map { pixels[it] })
        val slopes = listOf(16, 8, 0).map { shift -> slope(seeds, pixels, width, height, shift) }
        fun off(index: Int): Int = slopes.withIndex().maxOf { (channel, plane) ->
            abs(plane.at(index % width, index / width) - (pixels[index] shr 16 - channel * 8 and 255)).roundToInt()
        }
        val spread = seeds.map { off(it) }.sorted().let { it[it.size * 8 / 10] }
        val smooth = spread <= 12
        val room = maxOf(12, spread * 2)
        val gone = BooleanArray(pixels.size)
        val queue = IntArray(pixels.size)
        var end = 0
        fun like(index: Int) = if (smooth) off(index) < room else shades.any { distance(it, pixels[index]) < reach }
        seeds.forEach { index ->
            if (!gone[index] && like(index)) {
                gone[index] = true
                queue[end++] = index
            }
        }
        pixels.indices.forEach { index ->
            if (empty(index) && !gone[index]) {
                gone[index] = true
                queue[end++] = index
            }
        }
        var start = 0
        while (start < end) {
            val index = queue[start++]
            val x = index % width
            val y = index / width
            for (side in 0..3) {
                val nx = x + intArrayOf(1, -1, 0, 0)[side]
                val ny = y + intArrayOf(0, 0, 1, -1)[side]
                if (nx !in 0 until width || ny !in 0 until height) continue
                val next = ny * width + nx
                if (gone[next] || !empty(index) && distance(pixels[index], pixels[next]) > step || !like(next)) continue
                gone[next] = true
                queue[end++] = next
            }
        }
        return IntArray(pixels.size) { index ->
            if (gone[index]) return@IntArray pixels[index] and 0xFFFFFF
            val x = index % width
            val y = index / width
            var near = 0
            for (ny in maxOf(0, y - 1)..minOf(height - 1, y + 1)) {
                for (nx in maxOf(0, x - 1)..minOf(width - 1, x + 1)) if (gone[ny * width + nx]) near++
            }
            val alpha = (pixels[index] ushr 24) * (9 - near) / 9
            (alpha shl 24) or (pixels[index] and 0xFFFFFF)
        }
    }

    private class Plane(val base: Double, val right: Double, val down: Double) {
        fun at(x: Int, y: Int): Double = base + right * x + down * y
    }

    private fun slope(seeds: List<Int>, pixels: IntArray, width: Int, height: Int, shift: Int): Plane {
        fun mean(items: List<Int>) = if (items.isEmpty()) 0.0 else items.sumOf { pixels[it] shr shift and 255 }.toDouble() / items.size
        val right = (mean(seeds.filter { it % width == width - 1 }) - mean(seeds.filter { it % width == 0 })) / (width - 1).coerceAtLeast(1)
        val down = (mean(seeds.filter { it / width == height - 1 }) - mean(seeds.filter { it / width == 0 })) / (height - 1).coerceAtLeast(1)
        return Plane(mean(seeds) - right * (width - 1) / 2 - down * (height - 1) / 2, right, down)
    }

    private fun edges(pixels: IntArray, width: Int, height: Int): List<Int> = buildList {
        for (x in 0 until width) {
            add(x)
            add((height - 1) * width + x)
        }
        for (y in 1 until height - 1) {
            add(y * width)
            add(y * width + width - 1)
        }
    }.filter { it < pixels.size }

    private fun groups(colors: List<Int>): List<Int> = colors
        .groupBy { (it shr 21 and 7 shl 6) or (it shr 13 and 7 shl 3) or (it shr 5 and 7) }
        .values
        .filter { it.size >= colors.size / 20 }
        .map { same ->
            fun mean(shift: Int) = same.sumOf { it shr shift and 255 } / same.size
            (mean(16) shl 16) or (mean(8) shl 8) or mean(0)
        }

    private fun distance(first: Int, second: Int): Int =
        maxOf(
            abs((first shr 16 and 255) - (second shr 16 and 255)),
            abs((first shr 8 and 255) - (second shr 8 and 255)),
            abs((first and 255) - (second and 255)),
        )
}
