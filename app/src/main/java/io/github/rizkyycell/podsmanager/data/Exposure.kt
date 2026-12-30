package io.github.rizkyycell.podsmanager.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

data class Listening(val day: Int = 0, val total: Int = 0, val loud: Int = 0)

object Exposure {
    private const val KEEP = 7
    private lateinit var store: SharedPreferences
    private val items = MutableStateFlow<List<Listening>>(emptyList())
    val days: StateFlow<List<Listening>> = items.asStateFlow()

    fun init(context: Context) {
        store = context.getSharedPreferences("exposure", Context.MODE_PRIVATE)
        items.value = store.getString("days", "").orEmpty().split(";").mapNotNull { entry ->
            val parts = entry.split(",").mapNotNull { it.toIntOrNull() }
            if (parts.size == 3) Listening(parts[0], parts[1], parts[2]) else null
        }
    }

    fun today(): Int {
        val now = Calendar.getInstance()
        return now.get(Calendar.YEAR) * 1_000 + now.get(Calendar.DAY_OF_YEAR)
    }

    fun minute(loud: Boolean) {
        val day = today()
        val old = items.value.lastOrNull { it.day == day } ?: Listening(day)
        val next = old.copy(total = old.total + 1, loud = old.loud + if (loud) 1 else 0)
        items.value = (items.value.filter { it.day != day } + next).takeLast(KEEP)
        store.edit().putString("days", items.value.joinToString(";") { "${it.day},${it.total},${it.loud}" }).apply()
    }
}
