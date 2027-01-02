package io.github.rizkyycell.podsmanager.art

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.LruCache
import io.github.rizkyycell.podsmanager.R
import io.github.rizkyycell.podsmanager.core.DeviceKind
import io.github.rizkyycell.podsmanager.core.PodsLook
import io.github.rizkyycell.podsmanager.data.ArtColor
import io.github.rizkyycell.podsmanager.data.PodsRepository

enum class ArtKind(val white: Int, val black: Int, val frames: Int, val columns: Int) {
    BUD(R.drawable.art_bud_white, R.drawable.art_bud_black, 1, 1),
    MINI(R.drawable.art_mini_white, R.drawable.art_mini_black, 1, 1),
    OPEN(R.drawable.art_open_white, R.drawable.art_open_black, 1, 1),
    STICK(R.drawable.art_stick_white, R.drawable.art_stick_black, 1, 1),
    ROUND(R.drawable.art_round_white, R.drawable.art_round_black, 1, 1),
    CASE(R.drawable.art_case_white, R.drawable.art_case_black, 1, 1),
    PEBBLE(R.drawable.art_pebble_white, R.drawable.art_pebble_black, 1, 1),
    HEADPHONE(R.drawable.art_headphone_white, R.drawable.art_headphone_black, 1, 1),
    WIRED(R.drawable.art_wired_white, R.drawable.art_wired_black, 1, 1),
    NECK(R.drawable.art_neck_white, R.drawable.art_neck_black, 1, 1),
    LID(R.drawable.art_lid_white, R.drawable.art_lid_black, 8, 4),
    LID_PEBBLE(R.drawable.art_lid_pebble_white, R.drawable.art_lid_pebble_black, 8, 4),
    SPIN_BUD(R.drawable.art_spin_bud_white, R.drawable.art_spin_bud_black, 24, 6),
    SPIN_MINI(R.drawable.art_spin_mini_white, R.drawable.art_spin_mini_black, 24, 6),
    SPIN_OPEN(R.drawable.art_spin_open_white, R.drawable.art_spin_open_black, 24, 6),
    SPIN_STICK(R.drawable.art_spin_stick_white, R.drawable.art_spin_stick_black, 24, 6),
    SPIN_ROUND(R.drawable.art_spin_round_white, R.drawable.art_spin_round_black, 24, 6),
    SPIN_CASE(R.drawable.art_spin_case_white, R.drawable.art_spin_case_black, 24, 6),
    SPIN_PEBBLE(R.drawable.art_spin_pebble_white, R.drawable.art_spin_pebble_black, 24, 6),
    ;

    companion object {
        private fun real(look: PodsLook): PodsLook = look.real(PodsRepository.state.value.deviceName)

        fun bud(look: PodsLook): ArtKind = when (real(look)) {
            PodsLook.MINI -> MINI
            PodsLook.OPEN -> OPEN
            PodsLook.STICK -> STICK
            PodsLook.ROUND -> ROUND
            else -> BUD
        }

        fun spinBud(look: PodsLook): ArtKind = when (bud(look)) {
            MINI -> SPIN_MINI
            OPEN -> SPIN_OPEN
            STICK -> SPIN_STICK
            ROUND -> SPIN_ROUND
            else -> SPIN_BUD
        }

        private fun small(look: PodsLook): Boolean = real(look).let { it == PodsLook.ROUND || it == PodsLook.STICK }

        fun case(look: PodsLook): ArtKind = if (small(look)) PEBBLE else CASE

        fun spinCase(look: PodsLook): ArtKind = if (small(look)) SPIN_PEBBLE else SPIN_CASE

        fun lid(look: PodsLook): ArtKind = if (small(look)) LID_PEBBLE else LID

        fun of(kind: DeviceKind, look: PodsLook): ArtKind = when (kind) {
            DeviceKind.TWS -> case(look)
            DeviceKind.HEADPHONE -> HEADPHONE
            DeviceKind.HEADSET -> NECK
            DeviceKind.WIRED -> WIRED
        }
    }
}

object Art {
    private const val CACHE_KB = 24 * 1024
    private val cache = object : LruCache<Int, Bitmap>(CACHE_KB) {
        override fun sizeOf(key: Int, value: Bitmap): Int = value.allocationByteCount / 1024
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun sheet(context: Context, kind: ArtKind, color: ArtColor): Bitmap {
        val id = if (color == ArtColor.WHITE) kind.white else kind.black
        return cache.get(id) ?: BitmapFactory.decodeResource(
            context.resources,
            id,
            BitmapFactory.Options().apply { inScaled = false },
        ).also { cache.put(id, it) }
    }

    fun ratio(kind: ArtKind, sheet: Bitmap): Float {
        val rows = kind.frames / kind.columns
        return (sheet.width.toFloat() / kind.columns) / (sheet.height.toFloat() / rows)
    }

    fun draw(canvas: Canvas, sheet: Bitmap, kind: ArtKind, frame: Int, mirror: Boolean, box: RectF) {
        val index = frame.mod(kind.frames)
        val width = sheet.width / kind.columns
        val height = sheet.height / (kind.frames / kind.columns)
        val left = index % kind.columns * width
        val top = index / kind.columns * height
        val scale = minOf(box.width() / width, box.height() / height)
        val halfWidth = width * scale / 2
        val halfHeight = height * scale / 2
        val target = RectF(
            box.centerX() - halfWidth,
            box.centerY() - halfHeight,
            box.centerX() + halfWidth,
            box.centerY() + halfHeight,
        )
        canvas.save()
        if (mirror) canvas.scale(-1f, 1f, box.centerX(), box.centerY())
        canvas.drawBitmap(sheet, Rect(left, top, left + width, top + height), target, paint)
        canvas.restore()
    }

    fun fit(canvas: Canvas, image: Bitmap, box: RectF) {
        val scale = minOf(box.width() / image.width, box.height() / image.height)
        val halfWidth = image.width * scale / 2
        val halfHeight = image.height * scale / 2
        canvas.drawBitmap(
            image,
            null,
            RectF(
                box.centerX() - halfWidth,
                box.centerY() - halfHeight,
                box.centerX() + halfWidth,
                box.centerY() + halfHeight,
            ),
            paint,
        )
    }
}
