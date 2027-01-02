package io.github.rizkyycell.podsmanager.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import io.github.rizkyycell.podsmanager.core.Cutout
import java.io.IOException
import java.util.concurrent.TimeUnit

object Cutter {
    private const val ANSWER = 30L
    private const val DOWNLOAD = 45_000L

    fun clear(image: Bitmap): Boolean = Cutout.clear(pixels(image))

    fun subject(context: Context, image: Bitmap): Bitmap? = runCatching {
        val options = SubjectSegmenterOptions.Builder().enableForegroundBitmap().build()
        SubjectSegmentation.getClient(options).use { client ->
            val modules = ModuleInstall.getClient(context)
            fun ready() = Tasks.await(modules.areModulesAvailable(client), ANSWER, TimeUnit.SECONDS).areModulesAvailable()
            if (!ready()) {
                Tasks.await(modules.installModules(ModuleInstallRequest.newBuilder().addApi(client).build()), ANSWER, TimeUnit.SECONDS)
                val limit = SystemClock.elapsedRealtime() + DOWNLOAD
                while (!ready()) {
                    if (SystemClock.elapsedRealtime() > limit) throw IOException("model belum terunduh")
                    Thread.sleep(1_200)
                }
            }
            val found = Tasks.await(client.process(InputImage.fromBitmap(image, 0)), ANSWER, TimeUnit.SECONDS).foregroundBitmap
            found?.takeIf { it.width == image.width && it.height == image.height && Cutout.bounds(pixels(it), it.width, it.height) != null }
                ?.copy(Bitmap.Config.ARGB_8888, true)
        }
    }.onFailure { PodsRepository.log("hapus latar: ${it.message}") }.getOrNull()

    fun plain(image: Bitmap): Bitmap {
        val result = Cutout.plain(pixels(image), image.width, image.height)
        return Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888).apply {
            setPixels(result, 0, width, 0, 0, width, height)
        }
    }

    fun fit(images: List<Bitmap>, ratio: Float): List<Bitmap>? {
        val first = images.first()
        val area = Cutout.bounds(pixels(first), first.width, first.height) ?: return null
        val (wide, tall) = Cutout.frame(area, ratio)
        val left = (wide - area.width) / 2f
        val top = (tall - area.height) / 2f
        return images.map { image ->
            Bitmap.createBitmap(wide, tall, Bitmap.Config.ARGB_8888).also { target ->
                Canvas(target).drawBitmap(
                    image,
                    Rect(area.left, area.top, area.right, area.bottom),
                    RectF(left, top, left + area.width, top + area.height),
                    Paint(Paint.FILTER_BITMAP_FLAG),
                )
            }
        }
    }

    private fun pixels(image: Bitmap): IntArray =
        IntArray(image.width * image.height).also { image.getPixels(it, 0, image.width, 0, 0, image.width, image.height) }
}
