package io.github.rizkyycell.podsmanager.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import io.github.rizkyycell.podsmanager.core.tr
import java.io.File
import java.io.IOException

enum class MediaSlot(val fileName: String) {
    IMAGE("popup_image"),
    VIDEO("popup_video"),
    PODS("pods_photo"),
    STICKER_LEFT("sticker_left"),
    STICKER_RIGHT("sticker_right"),
    STICKER_CASE("sticker_case"),
    INTRO("popup_intro"),
    WIDGET_LEFT("widgetart_left"),
    WIDGET_RIGHT("widgetart_right"),
    WIDGET_CASE("widgetart_case"),
}

object MediaFiles {
    private const val CACHE_KB = 12 * 1024
    private const val MAX_BYTES = 60L * 1024 * 1024

    private val memory = object : LruCache<String, Bitmap>(CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount / 1024
    }

    fun cached(file: File, maxSide: Int): Bitmap? {
        val key = "${file.path}:${file.lastModified()}:$maxSide"
        memory.get(key)?.let { return it }
        return bitmap(file, maxSide)?.also { memory.put(key, it) }
    }

    fun still(context: Context, slot: MediaSlot): Bitmap? {
        val file = file(context, slot)
        if (slot != MediaSlot.VIDEO) return bitmap(file, 1_200)
        val reader = MediaMetadataRetriever()
        return try {
            reader.setDataSource(file.path)
            reader.getFrameAtTime(0)
        } catch (_: RuntimeException) {
            null
        } finally {
            runCatching { reader.release() }
        }
    }

    fun file(context: Context, slot: MediaSlot): File = File(context.filesDir, slot.fileName)

    fun exists(context: Context, slot: MediaSlot): Boolean = file(context, slot).length() > 0

    fun import(context: Context, uri: Uri, slot: MediaSlot) {
        val temp = File(context.cacheDir, "${slot.fileName}.tmp")
        try {
            val input = context.contentResolver.openInputStream(uri) ?: throw IOException(tr("File tidak bisa dibuka"))
            input.use { source ->
                temp.outputStream().use { target ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_BYTES) throw IOException(tr("File terlalu besar, maksimal 60 MB"))
                        target.write(buffer, 0, count)
                    }
                }
            }
            val valid = if (slot == MediaSlot.VIDEO || slot == MediaSlot.INTRO) isVideo(temp) else decode(temp, 64) != null
            if (!valid) throw IOException(tr("Format file tidak didukung"))
            val target = file(context, slot)
            target.delete()
            if (!temp.renameTo(target)) temp.copyTo(target, overwrite = true)
        } finally {
            temp.delete()
        }
    }

    fun store(context: Context, image: Bitmap, target: File) {
        val temp = File(context.cacheDir, "${target.name}.tmp")
        try {
            val format = if (image.hasAlpha()) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            temp.outputStream().use { image.compress(format, 92, it) }
            target.delete()
            if (!temp.renameTo(target)) temp.copyTo(target, overwrite = true)
        } finally {
            temp.delete()
        }
    }

    fun mirror(context: Context, from: MediaSlot, to: MediaSlot): Boolean = runCatching {
        val image = bitmap(file(context, from), 1_000)!!
        val flip = Matrix().apply { postScale(-1f, 1f) }
        store(context, Bitmap.createBitmap(image, 0, 0, image.width, image.height, flip, true), file(context, to))
    }.isSuccess

    fun photo(context: Context, uri: Uri, maxSide: Int = 1_600): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scale = maxSide.toFloat() / maxOf(info.size.width, info.size.height)
                if (scale < 1f) {
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1),
                    )
                }
            }
        } else {
            val temp = File(context.cacheDir, "crop.tmp")
            try {
                context.contentResolver.openInputStream(uri)!!.use { source -> temp.outputStream().use { source.copyTo(it) } }
                bitmap(temp, maxSide)
            } finally {
                temp.delete()
            }
        }
    }.getOrNull()

    fun moving(context: Context, uri: Uri): Boolean = context.contentResolver.getType(uri) in setOf("image/gif", "image/webp")

    fun themeFile(context: Context, theme: String, slot: MediaSlot) = File(context.filesDir, "theme_${theme}_${slot.fileName}")

    fun copy(from: File, to: File) {
        if (from.length() > 0) from.copyTo(to, overwrite = true) else to.delete()
    }

    fun cacheSize(context: Context): Long = context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun clearCache(context: Context) {
        context.cacheDir.listFiles().orEmpty().forEach { it.deleteRecursively() }
    }

    fun importTo(context: Context, uri: Uri, target: File) {
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException(tr("File tidak bisa dibuka"))
        val temp = File(context.cacheDir, "${target.name}.tmp")
        try {
            input.use { source -> temp.outputStream().use { source.copyTo(it) } }
            val image = bitmap(temp, 900) ?: throw IOException(tr("Format file tidak didukung"))
            target.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            temp.delete()
        }
    }

    fun remove(context: Context, slot: MediaSlot) {
        file(context, slot).delete()
    }

    fun decode(file: File, maxSide: Int): Drawable? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) { decoder, info, _ ->
                val scale = maxSide.toFloat() / maxOf(info.size.width, info.size.height)
                if (scale < 1f) {
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1),
                    )
                }
            }
        } else {
            bitmap(file, maxSide)?.let { BitmapDrawable(null, it) }
        }
    }.getOrNull()

    fun bitmap(file: File, maxSide: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    fun animate(drawable: Drawable) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && drawable is AnimatedImageDrawable) {
            drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
            drawable.start()
        }
    }

    private fun isVideo(file: File): Boolean {
        val reader = MediaMetadataRetriever()
        return try {
            reader.setDataSource(file.path)
            reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
        } catch (_: RuntimeException) {
            false
        } finally {
            runCatching { reader.release() }
        }
    }
}
