package io.github.rizkyycell.podsmanager.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import io.github.rizkyycell.podsmanager.BuildConfig
import io.github.rizkyycell.podsmanager.core.Multipart
import io.github.rizkyycell.podsmanager.core.Report
import io.github.rizkyycell.podsmanager.core.tr
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import org.json.JSONObject

object ReportSender {
    private const val SERVICE = "https://formsubmit.co"
    private const val HOME = "https://github.com"
    private const val TIMEOUT = 40_000
    private const val MAX_SIDE = 1_600
    private const val MAX_BYTES = 700 * 1024

    val direct: Boolean get() = BuildConfig.REPORT_EMAIL.isNotEmpty()

    fun device(): String =
        "Pods Manager Pro ${BuildConfig.VERSION_NAME}, ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}"

    fun shrink(context: Context, uri: Uri): ByteArray? {
        val photo = MediaFiles.photo(context, uri, MAX_SIDE) ?: return null
        var image = Bitmap.createBitmap(photo.width, photo.height, Bitmap.Config.ARGB_8888)
        Canvas(image).apply {
            drawColor(Color.WHITE)
            drawBitmap(photo, 0f, 0f, null)
        }
        var quality = 82
        while (true) {
            val out = ByteArrayOutputStream()
            image.compress(Bitmap.CompressFormat.JPEG, quality, out)
            if (out.size() <= MAX_BYTES || image.width < 400) return out.toByteArray()
            if (quality > 60) {
                quality -= 11
            } else {
                image = Bitmap.createScaledBitmap(image, image.width * 3 / 4, image.height * 3 / 4, true)
            }
        }
    }

    fun send(report: Report, images: List<ByteArray>) {
        val boundary = "pods" + UUID.randomUUID().toString().replace("-", "")
        val body = Multipart.body(boundary, report.fields(), images)
        val connection = URL("$SERVICE/ajax/${BuildConfig.REPORT_EMAIL}").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = TIMEOUT
            connection.readTimeout = TIMEOUT
            connection.setFixedLengthStreamingMode(body.size)
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "PodsManagerPro/${BuildConfig.VERSION_NAME}")
            connection.setRequestProperty("Origin", HOME)
            connection.setRequestProperty("Referer", "$HOME/${BuildConfig.UPDATE_REPO}")
            connection.outputStream.use { it.write(body) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val answer = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val result = runCatching { JSONObject(answer) }.getOrNull()
            if (code in 200..299 && result?.optString("success") == "true") return
            val message = result?.optString("message").orEmpty()
            throw IOException(
                when {
                    message.contains("activat", true) -> tr("Formulir belum diaktifkan. Pemilik email perlu membuka tautan aktivasi dulu.")
                    message.isNotEmpty() -> message.take(160)
                    else -> tr("Server menjawab kode {0}", code)
                },
            )
        } finally {
            connection.disconnect()
        }
    }

    fun mail(context: Context, report: Report, images: List<ByteArray>): Intent {
        val folder = File(context.cacheDir, "laporan").apply {
            deleteRecursively()
            mkdirs()
        }
        val files = ArrayList(
            images.mapIndexed { index, image ->
                val file = File(folder, "gambar${index + 1}.jpg").apply { writeBytes(image) }
                FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            },
        )
        val intent = Intent(if (files.isEmpty()) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE)
            .setType(if (files.isEmpty()) "text/plain" else "image/jpeg")
            .putExtra(Intent.EXTRA_SUBJECT, report.subject)
            .putExtra(Intent.EXTRA_TEXT, report.text())
        if (direct) {
            intent.putExtra(Intent.EXTRA_EMAIL, arrayOf(BuildConfig.REPORT_EMAIL))
            intent.selector = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        }
        if (files.isNotEmpty()) {
            intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, files)
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            intent.clipData = ClipData.newRawUri(null, files[0]).apply { files.drop(1).forEach { addItem(ClipData.Item(it)) } }
        }
        return intent
    }
}
