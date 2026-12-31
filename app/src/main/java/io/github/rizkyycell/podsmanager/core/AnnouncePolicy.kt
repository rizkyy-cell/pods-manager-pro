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
        content: String? = null,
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
        if (isCall) return tr("Panggilan masuk")
        val detail = content?.trim()?.take(MAX_CONTENT).orEmpty()
        return if (detail.isEmpty()) tr("Notifikasi dari {0}", label) else "$label. $detail"
    }

    private companion object {
        const val MAX_CONTENT = 200
    }
}
