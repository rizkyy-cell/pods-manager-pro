package io.github.rizkyycell.podsmanager.core

import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.tan

data class Tile(val zoom: Int, val x: Int, val y: Int)

data class MapPoint(val x: Double, val y: Double)

object Mercator {
    const val MIN_LEVEL = 3f
    const val MAX_LEVEL = 19f
    private const val LIMIT = 85.0
    private const val EARTH = 40_075_016.686

    fun point(latitude: Double, longitude: Double): MapPoint {
        val angle = latitude.coerceIn(-LIMIT, LIMIT) * PI / 180
        return MapPoint((longitude + 180) / 360, (1 - asinh(tan(angle)) / PI) / 2)
    }

    fun metersToWorld(meters: Double, latitude: Double): Double =
        meters / (EARTH * cos(latitude.coerceIn(-LIMIT, LIMIT) * PI / 180))

    fun visible(center: MapPoint, zoom: Int, tileSize: Double, width: Double, height: Double): List<Tile> {
        if (tileSize <= 0 || width <= 0 || height <= 0) return emptyList()
        val count = 2.0.pow(zoom).toInt()
        val left = floor(center.x * count - width / 2 / tileSize).toInt()
        val right = floor(center.x * count + width / 2 / tileSize).toInt()
        val top = floor(center.y * count - height / 2 / tileSize).toInt().coerceAtLeast(0)
        val bottom = floor(center.y * count + height / 2 / tileSize).toInt().coerceAtMost(count - 1)
        return (top..bottom).flatMap { y -> (left..right).map { x -> Tile(zoom, x, y) } }
            .filter { it.x in 0 until count }
            .sortedBy { (it.x + 0.5 - center.x * count).pow(2) + (it.y + 0.5 - center.y * count).pow(2) }
    }
}
