package io.github.rizkyycell.podsmanager.core

data class CropArea(val left: Int, val top: Int, val width: Int, val height: Int)

data class CropBox(val imageWidth: Int, val imageHeight: Int, val ratio: Float, val zoom: Float = 1f, val x: Float = 0.5f, val y: Float = 0.5f) {
    private val baseWidth: Float get() = minOf(imageWidth.toFloat(), imageHeight * ratio)
    val width: Float get() = baseWidth / zoom
    val height: Float get() = width / ratio

    fun moved(dx: Float, dy: Float, scale: Float): CropBox {
        val next = copy(zoom = (zoom * scale).coerceIn(1f, 6f))
        val halfX = next.width / 2 / imageWidth
        val halfY = next.height / 2 / imageHeight
        return next.copy(
            x = (x - dx * next.width / imageWidth).coerceIn(halfX, maxOf(halfX, 1 - halfX)),
            y = (y - dy * next.height / imageHeight).coerceIn(halfY, maxOf(halfY, 1 - halfY)),
        )
    }

    fun area(): CropArea {
        val wide = width.toInt().coerceIn(1, imageWidth)
        val tall = height.toInt().coerceIn(1, imageHeight)
        return CropArea(
            (x * imageWidth - wide / 2f).toInt().coerceIn(0, imageWidth - wide),
            (y * imageHeight - tall / 2f).toInt().coerceIn(0, imageHeight - tall),
            wide,
            tall,
        )
    }
}
