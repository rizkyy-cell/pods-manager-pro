package io.github.rizkyycell.podsmanager.data

import android.content.Context
import java.io.File
import java.util.Date

object CrashLog {
    private const val LIMIT = 3_000
    private lateinit var file: File

    fun init(context: Context) {
        file = File(context.filesDir, "crash.txt")
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { file.writeText("${Date()}\n${error.stackTraceToString().take(LIMIT)}") }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(): String? = runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull()

    fun clear() {
        runCatching { file.delete() }
    }
}
