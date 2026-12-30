package io.github.rizkyycell.podsmanager.core

class AnnouncePolicy(private val gap: Long = 10_000L) {
    private val spoken = HashMap<String, Long>()

    fun text(
        now: Long,
        app: String,
        label: String,
        isCall: Boolean,
        chosen: Set<String>,
        calls: Boolean,
        ongoing: Boolean,
    ): String? {
        val key = if (isCall) "call" else app
        if (isCall) {
            if (!calls) return null
        } else if (ongoing || app !in chosen) {
            return null
        }
        val last = spoken[key]
        if (last != null && now - last < gap) return null
        spoken[key] = now
        return if (isCall) "Panggilan masuk" else "Notifikasi dari $label"
    }
}
