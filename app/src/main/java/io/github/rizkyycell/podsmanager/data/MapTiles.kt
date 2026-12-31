package io.github.rizkyycell.podsmanager.data

import android.content.Context
import android.graphics.Bitmap
import io.github.rizkyycell.podsmanager.BuildConfig
import io.github.rizkyycell.podsmanager.core.Tile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object MapTiles {
    private const val LIFE = 14 * 24 * 3_600_000L
    private const val MAX_FILES = 900
    private const val TIMEOUT = 12_000

    @OptIn(ExperimentalCoroutinesApi::class)
    private val lane = Dispatchers.IO.limitedParallelism(2)

    suspend fun load(context: Context, tile: Tile): Bitmap? = withContext(lane) {
        val file = File(room(context), "${tile.zoom}_${tile.x}_${tile.y}")
        val fresh = file.length() > 0 && System.currentTimeMillis() - file.lastModified() < LIFE
        if (!fresh) runCatching { fetch(tile, file) }
        MediaFiles.bitmap(file, 512)
    }

    suspend fun trim(context: Context) = withContext(lane) {
        val files = room(context).listFiles().orEmpty()
        if (files.size > MAX_FILES) files.sortedBy { it.lastModified() }.take(files.size - MAX_FILES / 2).forEach { it.delete() }
    }

    private fun room(context: Context) = File(context.cacheDir, "peta").apply { mkdirs() }

    private fun fetch(tile: Tile, target: File) {
        val address = URL("https://tile.openstreetmap.org/${tile.zoom}/${tile.x}/${tile.y}.png")
        val connection = address.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT
            connection.readTimeout = TIMEOUT
            connection.setRequestProperty("User-Agent", "PodsManagerPro/${BuildConfig.VERSION_NAME} (github.com/${BuildConfig.UPDATE_REPO})")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return
            val temp = File(target.parentFile, "${target.name}.tmp")
            connection.inputStream.use { source -> temp.outputStream().use { source.copyTo(it) } }
            if (!temp.renameTo(target)) temp.delete()
        } finally {
            connection.disconnect()
        }
    }
}
