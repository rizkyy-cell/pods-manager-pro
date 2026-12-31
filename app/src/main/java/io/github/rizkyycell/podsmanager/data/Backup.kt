package io.github.rizkyycell.podsmanager.data

import android.content.Context
import android.net.Uri
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.system.BatteryWidget
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object Backup {
    const val FILE_NAME = "pods-manager-pro.zip"
    private const val SETTINGS = "settings.json"
    private const val WIDGETS = "widgets.json"
    private const val MAX_FILES = 300
    private const val MAX_TEXT = 4L * 1024 * 1024
    private const val MAX_BYTES = 500L * 1024 * 1024
    private val allowed = Regex("(popup_|sticker_|theme_|widget_|widgetart_|pods_photo)[A-Za-z0-9_]*")

    fun save(context: Context, uri: Uri) {
        val output = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException(tr("File tidak bisa dibuka"))
        ZipOutputStream(output.buffered()).use { zip ->
            zip.text(SETTINGS, Prefs.export().toString())
            val placed = BatteryWidget.placed(context).map { SavedWidget("pasang${it.id}", it.size, WidgetStore.look(it.id, it.size)) }
            val looks = (WidgetStore.saved() + placed).distinctBy { it.size to it.look }
            zip.text(WIDGETS, WidgetStore.encodeAll(looks).toString())
            context.filesDir.listFiles().orEmpty().filter { it.isFile && allowed.matches(it.name) }.forEach { file ->
                zip.putNextEntry(ZipEntry("files/${file.name}"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    fun restore(context: Context, uri: Uri) {
        val room = File(context.cacheDir, "pulih").apply {
            deleteRecursively()
            mkdirs()
        }
        try {
            val (settings, widgets) = unpack(context, uri, room)
            if (settings == null) throw IOException(tr("Ini bukan file cadangan Pods Manager Pro"))
            val parsed = runCatching { JSONObject(settings) }.getOrNull() ?: throw IOException(tr("File cadangan rusak"))
            if (!Prefs.restore(parsed)) throw IOException(tr("File cadangan rusak"))
            room.listFiles().orEmpty().forEach { it.copyTo(File(context.filesDir, it.name), overwrite = true) }
            widgets?.let { text -> runCatching { WidgetStore.restore(JSONArray(text)) } }
        } finally {
            room.deleteRecursively()
        }
    }

    private fun unpack(context: Context, uri: Uri, room: File): Pair<String?, String?> {
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException(tr("File tidak bisa dibuka"))
        var settings: String? = null
        var widgets: String? = null
        var total = 0L
        var count = 0
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (++count > MAX_FILES) throw IOException(tr("File cadangan rusak"))
                val name = entry.name.removePrefix("files/")
                when {
                    entry.name == SETTINGS -> settings = zip.read(MAX_TEXT).decodeToString()
                    entry.name == WIDGETS -> widgets = zip.read(MAX_TEXT).decodeToString()
                    entry.name.startsWith("files/") && allowed.matches(name) -> File(room, name).outputStream().use { target ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val size = zip.read(buffer)
                            if (size < 0) break
                            total += size
                            if (total > MAX_BYTES) throw IOException(tr("File cadangan terlalu besar"))
                            target.write(buffer, 0, size)
                        }
                    }
                }
            }
        }
        return settings to widgets
    }

    private fun ZipOutputStream.text(name: String, value: String) {
        putNextEntry(ZipEntry(name))
        write(value.toByteArray())
        closeEntry()
    }

    private fun ZipInputStream.read(limit: Long): ByteArray {
        val result = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val size = read(buffer)
            if (size < 0) break
            result.write(buffer, 0, size)
            if (result.size() > limit) throw IOException(tr("File cadangan rusak"))
        }
        return result.toByteArray()
    }
}
