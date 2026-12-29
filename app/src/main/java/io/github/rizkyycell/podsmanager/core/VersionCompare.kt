package io.github.rizkyycell.podsmanager.core

object VersionCompare {
    fun isNewer(candidate: String, current: String): Boolean {
        val a = parts(candidate) ?: return false
        val b = parts(current) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun parts(value: String): List<Int>? {
        val numbers = value.trim().removePrefix("v").substringBefore("-").split(".").map { it.toIntOrNull() }
        return if (numbers.any { it == null }) null else numbers.filterNotNull()
    }
}
