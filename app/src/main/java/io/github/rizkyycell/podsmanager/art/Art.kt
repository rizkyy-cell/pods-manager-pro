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

enum class ArtKind(val white: Int, val black: Int, val frames: Int, val columns: Int) {
    BUD(R.drawable.art_bud_white, R.drawable.art_bud_black, 1, 1),
    CASE(R.drawable.art_case_white, R.drawable.art_case_black, 1, 1),
    LID(R.drawable.art_lid_white, R.drawable.art_lid_black, 8, 4),
    SPIN_BUD(R.drawable.art_spin_bud_white, R.drawable.art_spin_bud_black, 24, 6),
    SPIN_CASE(R.drawable.art_spin_case_white, R.drawable.art_spin_case_black, 24, 6),
    OPEN(R.drawable.art_open_white, R.drawable.art_open_black, 1, 1),
    SPIN_OPEN(R.drawable.art_spin_open_white, R.drawable.art_spin_open_black, 24, 6),
    HEADPHONE(R.drawable.art_headphone_white, R.drawable.art_headphone_black, 1, 1),
    WIRED(R.drawable.art_wired_white, R.drawable.art_wired_black, 1, 1),
    ;

    companion object {
        fun bud(look: PodsLook): ArtKind = if (look == PodsLook.OPEN) OPEN else BUD

        fun spinBud(look: PodsLook): ArtKind = if (look == PodsLook.OPEN) SPIN_OPEN else SPIN_BUD

        fun of(kind: DeviceKind): ArtKind = when (kind) {
            DeviceKind.TWS -> CASE
            DeviceKind.HEADPHONE -> HEADPHONE
            DeviceKind.HEADSET, DeviceKind.WIRED -> WIRED
        }
    }
}

object Art {
    private val cache = LruCache<Int, Bitmap>(6)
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
