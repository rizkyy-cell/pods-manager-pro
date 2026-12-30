package io.github.rizkyycell.podsmanager.data

import android.content.Context
import io.github.rizkyycell.podsmanager.core.Sample
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

object HistoryStore {
    private const val KEEP = 30L * 24 * 3_600_000
    private const val REPEAT = 10 * 60_000L
    private const val LIMIT = 6_000
    private lateinit var file: File
    private val items = MutableStateFlow<List<Sample>>(emptyList())
    val samples: StateFlow<List<Sample>> = items.asStateFlow()

    fun init(context: Context) {
        file = File(context.filesDir, "history.csv")
        val oldest = System.currentTimeMillis() - KEEP
        items.value = runCatching {
            file.readLines().mapNotNull { line -> parse(line) }.filter { it.time >= oldest }.takeLast(LIMIT)
        }.getOrDefault(emptyList())
        save()
    }

    fun add(sample: Sample) {
        if (sample.lowest == null) return
        val last = items.value.lastOrNull()
        val same = last != null && last.left == sample.left && last.right == sample.right && last.case == sample.case
        if (same && sample.time - last!!.time < REPEAT) return
        items.value = (items.value + sample).takeLast(LIMIT)
        runCatching { file.appendText(line(sample)) }
    }

    fun clear() {
        items.value = emptyList()
        save()
    }

    private fun save() {
        runCatching { file.writeText(items.value.joinToString("") { line(it) }) }
    }

    private fun line(sample: Sample) =
        "${sample.time},${sample.left ?: ""},${sample.right ?: ""},${sample.case ?: ""}\n"

    private fun parse(line: String): Sample? {
        val parts = line.split(",")
        if (parts.size != 4) return null
        val time = parts[0].toLongOrNull() ?: return null
        return Sample(time, parts[1].toIntOrNull(), parts[2].toIntOrNull(), parts[3].toIntOrNull())
    }
}
