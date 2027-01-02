package io.github.rizkyycell.podsmanager.system

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.BatteryManager
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.ColorUtils
import io.github.rizkyycell.podsmanager.art.Art
import io.github.rizkyycell.podsmanager.art.ArtKind
import io.github.rizkyycell.podsmanager.art.BatteryPaint
import io.github.rizkyycell.podsmanager.core.ImagePlace
import io.github.rizkyycell.podsmanager.core.PodLevel
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.ArtColor
import io.github.rizkyycell.podsmanager.data.MediaFiles
import io.github.rizkyycell.podsmanager.data.MediaSlot
import io.github.rizkyycell.podsmanager.data.NowPlaying
import io.github.rizkyycell.podsmanager.data.PodsState
import io.github.rizkyycell.podsmanager.data.Prefs
import io.github.rizkyycell.podsmanager.data.ThemeMode
import io.github.rizkyycell.podsmanager.data.WidgetLook
import io.github.rizkyycell.podsmanager.data.WidgetStyle
import java.io.File

private enum class Spot(val label: String) { PHONE("HP"), LEFT("L"), RIGHT("R"), CASE("Case"), SINGLE("") }

private data class Cell(val spot: Spot, val level: PodLevel)

class WidgetPainter(
    private val context: Context,
    private val look: WidgetLook,
    private val state: PodsState,
    private val now: NowPlaying?,
) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val words = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val dark = isDark()
    val ink = if (look.ink != 0) look.ink else if (dark) Color.WHITE else Color.rgb(17, 17, 19)
    private val muted = if (look.ink != 0) ColorUtils.setAlphaComponent(look.ink, 190) else if (dark) Color.argb(190, 255, 255, 255) else Color.argb(170, 0, 0, 0)
    private val track = if (dark) Color.argb(56, 255, 255, 255) else Color.argb(36, 0, 0, 0)
    private val good = if (look.bar != 0) look.bar else if (dark) 0xFF7FD6A0.toInt() else 0xFF2F8F57.toInt()
    private val art: ArtColor = Prefs.settings.value.art
    private var unit = 1f

    fun paint(widthDp: Int, heightDp: Int, scale: Float): Bitmap {
        unit = scale
        val width = (widthDp * scale).toInt().coerceAtLeast(8)
        val height = (heightDp * scale).toInt().coerceAtLeast(8)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val full = RectF(0f, 0f, width.toFloat(), height.toFloat())
        background(canvas, full)
        val pad = u(if (heightDp < 100) 10 else 14)
        val box = RectF(full.left + pad, full.top + pad, full.right - pad, full.bottom - pad)
        when (look.style) {
            WidgetStyle.RINGS -> rings(canvas, box)
            WidgetStyle.BARS -> bars(canvas, box)
            WidgetStyle.PICTURE -> picture(canvas, box)
            WidgetStyle.LIST -> list(canvas, box)
            WidgetStyle.STRIP -> strip(canvas, box)
            WidgetStyle.MINIMAL -> minimal(canvas, box)
            WidgetStyle.MUSIC -> music(canvas, box, false)
            WidgetStyle.VINYL -> music(canvas, box, true)
        }
        return bitmap
    }

    private fun isDark(): Boolean = when {
        look.photo != null || look.album -> true
        look.colored ->
            ColorUtils.calculateLuminance(ColorUtils.blendARGB(look.start, look.end, 0.5f) or 0xFF000000.toInt()) < 0.4
        look.theme == ThemeMode.DARK -> true
        look.theme == ThemeMode.LIGHT -> false
        else -> context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }

    private fun cells(): List<Cell> = buildList {
        if (look.phone) {
            val battery = context.getSystemService(BatteryManager::class.java)
            val percent = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }
            add(Cell(Spot.PHONE, PodLevel(percent, charging = battery?.isCharging == true)))
        }
        val solo = state.solo
        if (solo != null) {
            add(Cell(Spot.SINGLE, solo))
        } else {
            val all = !look.left && !look.right && !look.case && !look.phone
            if (look.left || all) add(Cell(Spot.LEFT, state.left))
            if (look.right || all) add(Cell(Spot.RIGHT, state.right))
            if (look.case || all) add(Cell(Spot.CASE, state.case))
        }
    }

    private fun background(canvas: Canvas, box: RectF) {
        val alpha = look.opacity.coerceIn(0, 100) * 255 / 100
        val radius = u(look.corner).coerceAtMost(box.height() / 2)
        paint.reset()
        paint.isAntiAlias = true
        paint.isFilterBitmap = true
        val photo = if (look.album) now?.cover else look.photo?.let { MediaFiles.cached(File(context.filesDir, it), 1_000) }
        when {
            photo != null -> {
                paint.color = Color.rgb(20, 20, 23)
                paint.alpha = alpha
                canvas.drawRoundRect(box, radius, radius, paint)
                val place = if (look.album) ImagePlace() else ImagePlace.decode(look.place)
                val frame = place.frame(photo.width, photo.height, box.width(), box.height())
                paint.shader = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                    setLocalMatrix(
                        Matrix().apply {
                            setScale(frame.width / photo.width, frame.height / photo.height)
                            postTranslate(box.left + frame.left, box.top + frame.top)
                        },
                    )
                }
                paint.alpha = alpha
                canvas.save()
                canvas.clipRect(
                    box.left + frame.left,
                    box.top + frame.top,
                    box.left + frame.left + frame.width,
                    box.top + frame.top + frame.height,
                )
                canvas.drawRoundRect(box, radius, radius, paint)
                canvas.restore()
                paint.shader = null
                paint.color = Color.argb(alpha * 90 / 255, 0, 0, 0)
            }
            look.colored -> {
                paint.shader = LinearGradient(0f, 0f, box.right, box.bottom, look.start, look.end, Shader.TileMode.CLAMP)
                paint.alpha = alpha
            }
            else -> {
                paint.color = if (dark) Color.rgb(20, 20, 23) else Color.rgb(246, 246, 248)
                paint.alpha = alpha
            }
        }
        canvas.drawRoundRect(box, radius, radius, paint)
        paint.shader = null
        paint.alpha = 255
    }

    private fun cover(image: Bitmap, box: RectF): BitmapShader {
        val scale = maxOf(box.width() / image.width, box.height() / image.height)
        return BitmapShader(image, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(
                Matrix().apply {
                    setScale(scale, scale)
                    postTranslate(
                        box.centerX() - image.width * scale / 2,
                        box.centerY() - image.height * scale / 2,
                    )
                },
            )
        }
    }

    private fun rings(canvas: Canvas, box: RectF) {
        val cells = cells()
        val oneRow = box.width() > box.height() * 1.7f || cells.size == 1
        val columns = if (oneRow) cells.size else 2
        val rows = (cells.size + columns - 1) / columns
        val gap = u(8)
        val side = minOf((box.width() - gap * (columns - 1)) / columns, (box.height() - gap * (rows - 1)) / rows)
        val cellWidth = box.width() / columns
        val top = box.centerY() - (side * rows + gap * (rows - 1)) / 2
        cells.forEachIndexed { index, cell ->
            val row = index / columns
            val inRow = if (row == rows - 1) cells.size - row * columns else columns
            val shift = (box.width() - inRow * cellWidth) / 2
            val x = box.left + shift + (index % columns + 0.5f) * cellWidth
            val y = top + row * (side + gap) + side / 2
            ring(canvas, cell, x, y, side / 2)
        }
    }

    private fun ring(canvas: Canvas, cell: Cell, x: Float, y: Float, radius: Float) {
        val stroke = radius * 0.17f
        val arc = RectF(x - radius + stroke / 2, y - radius + stroke / 2, x + radius - stroke / 2, y + radius - stroke / 2)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = track
        canvas.drawArc(arc, 0f, 360f, false, paint)
        paint.color = tone(cell.level)
        val percent = cell.level.percent ?: 0
        if (percent > 0) canvas.drawArc(arc, -90f, 3.6f * percent, false, paint)
        paint.style = Paint.Style.FILL
        val value = cell.level.percent?.let { "$it%" } ?: "–"
        if (look.picture) {
            val size = radius * if (look.percent) 0.42f else 0.56f
            val middle = if (look.percent) y - radius * 0.16f else y
            icon(canvas, cell.spot, RectF(x - size, middle - size, x + size, middle + size))
            if (look.percent) text(canvas, value, x, y + radius * 0.54f, radius * 0.36f, ink, true)
        } else {
            text(canvas, if (look.percent) value else tr(cell.spot.label), x, y + radius * 0.06f, radius * 0.5f, ink, true)
            if (look.percent) text(canvas, tr(cell.spot.label), x, y + radius * 0.48f, radius * 0.3f, muted, false)
        }
        if (cell.level.charging) BatteryPaint.bolt(canvas, x, y - radius + stroke / 2, radius * 0.42f, ink, paint)
    }

    private fun bars(canvas: Canvas, box: RectF) {
        val cells = cells()
        val gap = u(7)
        val height = ((box.height() - gap * (cells.size - 1)) / cells.size).coerceAtMost(u(40))
        val top = box.centerY() - (height * cells.size + gap * (cells.size - 1)) / 2
        cells.forEachIndexed { index, cell ->
            val y = top + index * (height + gap)
            val left = box.left + if (look.picture) height + u(6) else 0f
            if (look.picture) icon(canvas, cell.spot, RectF(box.left, y, box.left + height, y + height))
            val bar = RectF(left, y, box.right, y + height)
            val radius = height * 0.38f
            paint.color = track
            canvas.drawRoundRect(bar, radius, radius, paint)
            val percent = cell.level.percent ?: 0
            if (percent > 0) {
                canvas.save()
                canvas.clipRect(bar.left, bar.top, bar.left + bar.width() * percent / 100f, bar.bottom)
                paint.color = ColorUtils.setAlphaComponent(tone(cell.level), 170)
                canvas.drawRoundRect(bar, radius, radius, paint)
                canvas.restore()
            }
            val size = height * 0.44f
            val name = if (look.picture) "" else tr(cell.spot.label)
            if (name.isNotEmpty()) text(canvas, name, bar.left + u(10), bar.centerY() + size * 0.36f, size, ink, true, Paint.Align.LEFT)
            if (look.percent) {
                val value = cell.level.percent?.let { "$it%" } ?: "–"
                text(canvas, value, bar.right - u(10), bar.centerY() + size * 0.36f, size, ink, true, Paint.Align.RIGHT)
            }
            if (cell.level.charging) BatteryPaint.bolt(canvas, bar.centerX(), bar.centerY(), height * 0.55f, ink, paint)
        }
    }

    private fun picture(canvas: Canvas, box: RectF) {
        val tall = box.height() > u(90)
        val head = if (tall) u(22) else 0f
        if (tall) title(canvas, box, u(14))
        val cells = cells()
        val width = box.width() / cells.size
        val foot = u(if (look.percent) 34 else 16)
        cells.forEachIndexed { index, cell ->
            val left = box.left + index * width
            val area = RectF(left + u(2), box.top + head, left + width - u(2), box.bottom - foot)
            if (look.picture && area.height() > u(12)) {
                icon(canvas, cell.spot, area)
            } else {
                text(canvas, tr(cell.spot.label), area.centerX(), area.centerY() + u(5), u(15), muted, true)
            }
            val top = box.bottom - foot + u(3)
            battery(canvas, cell.level, area.centerX(), top + u(6), u(26), u(12))
            if (look.percent) {
                val value = cell.level.percent?.let { "$it%" } ?: "–"
                text(canvas, value, area.centerX(), box.bottom - u(1), u(14), low(cell.level), true)
            }
        }
    }

    private fun list(canvas: Canvas, box: RectF) {
        val tall = box.height() > u(110)
        val head = if (tall) u(24) else 0f
        if (tall) title(canvas, box, u(14))
        val cells = cells()
        val height = (box.height() - head) / cells.size
        cells.forEachIndexed { index, cell ->
            val y = box.top + head + (index + 0.5f) * height
            var left = box.left
            if (look.picture) {
                val size = (height * 0.8f).coerceAtMost(u(28))
                icon(canvas, cell.spot, RectF(left, y - size / 2, left + size, y + size / 2))
                left += size + u(8)
            }
            if (!look.picture || box.width() > u(150)) {
                text(canvas, tr(cell.spot.label), left, y + u(5), u(14), ink, false, Paint.Align.LEFT)
            }
            battery(canvas, cell.level, box.right - u(13), y, u(26), u(12))
            if (look.percent) {
                val value = cell.level.percent?.let { "$it%" } ?: "–"
                text(canvas, value, box.right - u(33), y + u(5), u(14), low(cell.level), true, Paint.Align.RIGHT)
            }
        }
    }

    private fun strip(canvas: Canvas, box: RectF) {
        val cells = cells()
        val width = box.width() / cells.size
        cells.forEachIndexed { index, cell ->
            val area = RectF(box.left + index * width, box.top, box.left + (index + 1) * width, box.bottom)
            val size = minOf(area.height(), width * 0.45f)
            var x = area.left
            if (look.picture) {
                icon(canvas, cell.spot, RectF(x, area.centerY() - size / 2, x + size, area.centerY() + size / 2))
                x += size + u(3)
            } else {
                text(canvas, tr(cell.spot.label), x, area.centerY() + u(5), u(13), muted, true, Paint.Align.LEFT)
                x += u(if (cell.spot == Spot.CASE) 34 else 16)
            }
            if (look.percent) {
                val value = cell.level.percent?.let { "$it%" } ?: "–"
                text(canvas, value, x, area.centerY() - u(1), u(14), low(cell.level), true, Paint.Align.LEFT)
                battery(canvas, cell.level, x + u(12), area.centerY() + u(11), u(24), u(10))
            } else {
                battery(canvas, cell.level, x + u(14), area.centerY(), u(28), u(13))
            }
        }
    }

    private fun minimal(canvas: Canvas, box: RectF) {
        val lowest = listOf(state.left, state.right).filter { it.percent != null }.minByOrNull { it.percent!! }
        val level = state.solo ?: lowest ?: PodLevel()
        val case = state.case.percent.takeIf { look.case && state.solo == null }
        val size = minOf(box.height() * 0.62f, box.width() * 0.32f)
        val value = level.percent?.toString() ?: "–"
        val y = box.centerY() + size * 0.3f
        text(canvas, value, box.left, y, size, low(level), true, Paint.Align.LEFT)
        words.textSize = size
        words.typeface = medium
        val x = box.left + words.measureText(value) + u(3)
        if (level.percent != null) text(canvas, "%", x, y, size * 0.45f, muted, true, Paint.Align.LEFT)
        if (look.percent && case != null) {
            text(canvas, tr("Case"), box.right, box.centerY() - u(3), u(12), muted, false, Paint.Align.RIGHT)
            text(canvas, "$case%", box.right, box.centerY() + u(14), u(15), ink, true, Paint.Align.RIGHT)
        }
    }

    private fun music(canvas: Canvas, box: RectF, disc: Boolean) {
        val square = box.width() < box.height() * 1.5f
        val controls = if (box.height() > u(80)) u(40) else 0f
        val side = if (square) box.height() - controls - u(20) else box.height()
        val area = if (square) {
            RectF(box.centerX() - side / 2, box.top, box.centerX() + side / 2, box.top + side)
        } else {
            RectF(box.left, box.top, box.left + side, box.top + side)
        }
        art(canvas, area, disc)
        val left = if (square) box.left else area.right + u(12)
        val width = if (square) box.width() else box.right - left
        val align = if (square) Paint.Align.CENTER else Paint.Align.LEFT
        val x = if (square) box.centerX() else left
        val top = if (square) area.bottom + u(15) else box.top + u(18)
        text(canvas, now?.title?.ifEmpty { null } ?: tr("Tidak ada musik"), x, top, u(14), ink, true, align, width)
        if (!square) {
            val artist = now?.artist?.ifEmpty { null } ?: tr("Putar lagu dulu")
            text(canvas, artist, x, top + u(16), u(12), muted, false, align, width)
        }
        if (!square && state.headline != null && controls > 0f) {
            text(canvas, "TWS ${state.headline}%", x, top + u(36), u(12), good, true, align, width)
        }
    }

    private fun art(canvas: Canvas, area: RectF, disc: Boolean) {
        val cover = now?.cover
        if (disc) {
            paint.color = Color.rgb(12, 12, 14)
            canvas.drawCircle(area.centerX(), area.centerY(), area.width() / 2, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = u(1) * 0.6f
            paint.color = Color.argb(40, 255, 255, 255)
            for (step in 1..4) canvas.drawCircle(area.centerX(), area.centerY(), area.width() / 2 * (1f - step * 0.085f), paint)
            paint.style = Paint.Style.FILL
        }
        val inset = if (disc) area.width() * 0.22f else 0f
        val inner = RectF(area.left + inset, area.top + inset, area.right - inset, area.bottom - inset)
        val radius = if (disc) inner.width() / 2 else u(14)
        if (cover != null) paint.shader = cover(cover, inner) else paint.color = track
        canvas.drawRoundRect(inner, radius, radius, paint)
        paint.shader = null
        if (cover == null) {
            val gap = inner.width() * 0.2f
            icon(canvas, Spot.LEFT, RectF(inner.left + gap, inner.top + gap, inner.right - gap, inner.bottom - gap))
        }
        if (disc) {
            paint.color = Color.rgb(12, 12, 14)
            canvas.drawCircle(area.centerX(), area.centerY(), area.width() * 0.035f, paint)
        }
    }

    private fun title(canvas: Canvas, box: RectF, size: Float) {
        val name = state.shownName ?: tr("Belum ada perangkat")
        val value = if (state.connected) name else "$name · " + tr("Terputus")
        text(canvas, value, box.left, box.top + size, size, muted, true, Paint.Align.LEFT, box.width())
    }

    private fun battery(canvas: Canvas, level: PodLevel, x: Float, y: Float, width: Float, height: Float) {
        val box = RectF(x - width / 2, y - height / 2, x + width / 2, y + height / 2)
        BatteryPaint.draw(canvas, box, (level.percent ?: 0) / 100f, level.charging, tone(level), muted, paint)
        paint.style = Paint.Style.FILL
    }

    private fun own(canvas: Canvas, spot: Spot, box: RectF): Boolean {
        if (!look.own) return false
        val slot = when (spot) {
            Spot.LEFT -> MediaSlot.WIDGET_LEFT
            Spot.RIGHT -> MediaSlot.WIDGET_RIGHT
            Spot.CASE, Spot.SINGLE -> MediaSlot.WIDGET_CASE
            Spot.PHONE -> return false
        }
        val file = MediaFiles.file(context, slot)
        val image = (if (file.length() > 0) MediaFiles.cached(file, 360) else null) ?: return false
        val frame = ImagePlace(fit = true).frame(image.width, image.height, box.width(), box.height())
        val left = box.left + frame.left
        val top = box.top + frame.top
        paint.alpha = 255
        canvas.drawBitmap(image, null, RectF(left, top, left + frame.width, top + frame.height), paint)
        return true
    }

    private fun icon(canvas: Canvas, spot: Spot, box: RectF) {
        if (own(canvas, spot, box)) return
        when (spot) {
            Spot.LEFT, Spot.RIGHT -> ArtKind.bud(Prefs.settings.value.look).let {
                Art.draw(canvas, Art.sheet(context, it, art), it, 0, spot == Spot.RIGHT, box)
            }
            Spot.CASE -> ArtKind.case(Prefs.settings.value.look).let { Art.draw(canvas, Art.sheet(context, it, art), it, 0, false, box) }
            Spot.SINGLE -> ArtKind.of(state.kind, Prefs.settings.value.look).let { Art.draw(canvas, Art.sheet(context, it, art), it, 0, false, box) }
            Spot.PHONE -> phone(canvas, box)
        }
    }

    private fun phone(canvas: Canvas, box: RectF) {
        val height = minOf(box.height(), box.width() * 1.9f) * 0.86f
        val width = height * 0.5f
        val body = RectF(box.centerX() - width / 2, box.centerY() - height / 2, box.centerX() + width / 2, box.centerY() + height / 2)
        val radius = width * 0.22f
        paint.color = if (dark) Color.rgb(225, 226, 231) else Color.rgb(60, 60, 66)
        canvas.drawRoundRect(body, radius, radius, paint)
        val edge = width * 0.08f
        val screen = RectF(body.left + edge, body.top + edge, body.right - edge, body.bottom - edge)
        paint.shader = LinearGradient(
            screen.left, screen.top, screen.right, screen.bottom,
            Color.rgb(38, 40, 48), Color.rgb(92, 97, 112), Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(screen, radius * 0.7f, radius * 0.7f, paint)
        paint.shader = null
    }

    private fun tone(level: PodLevel) = BatteryPaint.color(level, dark, good)

    private fun low(level: PodLevel) = tone(level).let { if (it == good) ink else it }

    private fun text(
        canvas: Canvas,
        value: String,
        x: Float,
        y: Float,
        size: Float,
        tint: Int,
        bold: Boolean,
        align: Paint.Align = Paint.Align.CENTER,
        limit: Float? = null,
    ) {
        words.textSize = size
        words.color = tint
        words.textAlign = align
        words.typeface = if (bold) medium else Typeface.DEFAULT
        val shown = if (limit == null) value else TextUtils.ellipsize(value, words, limit, TextUtils.TruncateAt.END).toString()
        canvas.drawText(shown, x, y, words)
    }

    private fun u(value: Int): Float = value * unit
}
