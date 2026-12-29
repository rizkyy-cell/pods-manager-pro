package io.github.rizkyycell.podsmanager.core

data class PodLevel(
    val percent: Int? = null,
    val charging: Boolean = false,
    val inEar: Boolean = false,
    val inCase: Boolean = false,
    val estimated: Boolean = false,
)

data class PodsReading(
    val model: Int?,
    val left: PodLevel,
    val right: PodLevel,
    val case: PodLevel,
    val lidOpen: Boolean?,
    val caseTrusted: Boolean,
)

object ProximityParser {
    const val COMPANY_ID = 0x004C
    const val MESSAGE_TYPE = 0x07
    private const val PAIRED_PREFIX = 0x01
    private const val MIN_LENGTH = 7

    fun parse(data: ByteArray): PodsReading? {
        var index = 0
        while (index + 1 < data.size) {
            val type = data[index].toInt() and 0xFF
            val length = data[index + 1].toInt() and 0xFF
            val start = index + 2
            if (type == MESSAGE_TYPE) {
                val available = minOf(length, data.size - start)
                if (available < MIN_LENGTH) return null
                return decode(IntArray(available) { data[start + it].toInt() and 0xFF })
            }
            index = start + length
        }
        return null
    }

    private fun decode(payload: IntArray): PodsReading? {
        if (payload[0] != PAIRED_PREFIX) return null
        val model = (payload[1] shl 8) or payload[2]
        val status = payload[3]
        val pods = payload[4]
        val flags = payload[5] shr 4
        val lid = payload[6]
        val leftIsPrimary = status.bit(5)
        val primaryInCase = status.bit(6) || status.bit(2)
        val secondaryInCase = status.bit(2) || (status.bit(4) && !status.bit(6))
        val primaryEar = if (status.bit(6)) status.bit(3) else status.bit(1)
        val secondaryEar = if (status.bit(6)) status.bit(1) else status.bit(3)
        val primary = PodLevel(
            percent = level(pods and 0x0F),
            charging = flags.bit(0),
            inEar = primaryEar && !primaryInCase,
            inCase = primaryInCase,
        )
        val secondary = PodLevel(
            percent = level(pods shr 4),
            charging = flags.bit(1),
            inEar = secondaryEar && !secondaryInCase,
            inCase = secondaryInCase,
        )
        return PodsReading(
            model = model,
            left = if (leftIsPrimary) primary else secondary,
            right = if (leftIsPrimary) secondary else primary,
            case = PodLevel(level(payload[5] and 0x0F), flags.bit(2)),
            lidOpen = if (primaryInCase) !lid.bit(3) else null,
            caseTrusted = primaryInCase || secondaryInCase,
        )
    }

    private fun level(raw: Int): Int? = if (raw in 0..10) raw * 10 else null

    private fun Int.bit(position: Int): Boolean = (this shr position) and 1 == 1
}
