package io.github.rizkyycell.podsmanager.core

data class PlaceFrame(val left: Float, val top: Float, val width: Float, val height: Float)

data class ImagePlace(val zoom: Float = 1f, val x: Float = 0.5f, val y: Float = 0.5f, val fit: Boolean = false) {
    val smallest: Float get() = if (fit) MIN_FIT else 1f

    fun frame(imageWidth: Int, imageHeight: Int, boxWidth: Float, boxHeight: Float): PlaceFrame {
        if (imageWidth <= 0 || imageHeight <= 0) return PlaceFrame(0f, 0f, boxWidth, boxHeight)
        val across = boxWidth / imageWidth
        val down = boxHeight / imageHeight
        val scale = (if (fit) minOf(across, down) else maxOf(across, down)) * zoom
        val width = imageWidth * scale
        val height = imageHeight * scale
        return PlaceFrame((boxWidth - width) * x, (boxHeight - height) * y, width, height)
    }

    fun moved(dx: Float, dy: Float, change: Float, imageWidth: Int, imageHeight: Int, boxWidth: Float, boxHeight: Float): ImagePlace {
        val next = zoomed(zoom * change)
        val frame = next.frame(imageWidth, imageHeight, boxWidth, boxHeight)
        return next.copy(x = shifted(next.x, dx, boxWidth - frame.width), y = shifted(next.y, dy, boxHeight - frame.height))
    }

    fun zoomed(value: Float): ImagePlace = copy(zoom = value.coerceIn(smallest, MAX_ZOOM))

    fun fitted(value: Boolean): ImagePlace = ImagePlace(fit = value)

    fun encode(): String = listOf(zoom, x, y, if (fit) 1 else 0).joinToString(",")

    private fun shifted(value: Float, move: Float, free: Float): Float =
        if (free > -1f && free < 1f) value else (value + move / free).coerceIn(0f, 1f)

    companion object {
        const val MAX_ZOOM = 6f
        private const val MIN_FIT = 0.4f

        fun decode(text: String?): ImagePlace {
            val parts = text.orEmpty().split(",").mapNotNull { it.toFloatOrNull()?.takeIf { value -> value.isFinite() } }
            if (parts.size != 4) return ImagePlace()
            val fit = parts[3] == 1f
            return ImagePlace(1f, parts[1].coerceIn(0f, 1f), parts[2].coerceIn(0f, 1f), fit).zoomed(parts[0])
        }
    }
}
