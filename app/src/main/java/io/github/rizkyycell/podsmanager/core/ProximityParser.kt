package io.github.rizkyycell.podsmanager.core

data class PodLevel(
    val percent: Int? = null,
    val charging: Boolean = false,
    val inEar: Boolean = false,
)

data class PodsReading(
    val model: Int,
    val left: PodLevel,
    val right: PodLevel,
    val case: PodLevel,
    val lidOpen: Boolean?,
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
        val low = level(pods and 0x0F)
        val high = level(pods shr 4)
        val primary = PodLevel(low, flags.bit(0), status.bit(1))
        val secondary = PodLevel(high, flags.bit(1), status.bit(3))
        val inCase = status.bit(2) || status.bit(4) || status.bit(6)
        return PodsReading(
            model = model,
            left = if (leftIsPrimary) primary else secondary,
            right = if (leftIsPrimary) secondary else primary,
            case = PodLevel(level(payload[5] and 0x0F), flags.bit(2)),
            lidOpen = if (inCase) !lid.bit(3) else null,
        )
    }

    private fun level(raw: Int): Int? = if (raw in 0..10) raw * 10 else null

    private fun Int.bit(position: Int): Boolean = (this shr position) and 1 == 1
}
