package io.github.rizkyycell.podsmanager.core

enum class NoiseMode(val code: Int, val label: String) {
    OFF(1, "Mati"),
    CANCEL(2, "ANC"),
    TRANSPARENT(3, "Transparan"),
    ADAPTIVE(4, "Adaptif"),
}

object AapCodec {
    const val PSM = 0x1001
    val handshake = bytes(0x00, 0x00, 0x04, 0x00, 0x01, 0x00, 0x02, 0x00, 0, 0, 0, 0, 0, 0, 0, 0)
    val features = bytes(0x04, 0x00, 0x04, 0x00, 0x4D, 0x00, 0xFF, 0, 0, 0, 0, 0, 0, 0)
    val notifications = bytes(0x04, 0x00, 0x04, 0x00, 0x0F, 0x00, 0xFF, 0xFF, 0xFF, 0xFF)

    fun noise(mode: NoiseMode): ByteArray = bytes(0x04, 0x00, 0x04, 0x00, 0x09, 0x00, 0x0D, mode.code, 0, 0, 0)

    fun split(data: ByteArray): List<IntArray> {
        val values = IntArray(data.size) { data[it].toInt() and 0xFF }
        val starts = ArrayList<Int>()
        var position = 0
        while (position + HEADER.size <= values.size) {
            if (HEADER.indices.all { values[position + it] == HEADER[it] }) {
                starts += position
                position += MIN_PACKET
            } else {
                position++
            }
        }
        return starts.mapIndexed { index, start ->
            values.copyOfRange(start, starts.getOrElse(index + 1) { values.size })
        }
    }

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    private const val MIN_PACKET = 7
    private val HEADER = intArrayOf(0x04, 0x00, 0x04, 0x00)
}

class AapDecoder {
    private var leftIsPrimary = true
    private var left = PodLevel()
    private var right = PodLevel()
    private var case = PodLevel()
    private var caseSeen = false
    var noiseMode: NoiseMode? = null
        private set

    fun accept(packet: IntArray): PodsReading? {
        if (packet.size < 7 || packet[5] != 0) return null
        return when (packet[4]) {
            BATTERY -> battery(packet)
            EAR -> ear(packet)
            CONTROL -> {
                if (packet[6] == NOISE && packet.size > 7) {
                    noiseMode = NoiseMode.entries.firstOrNull { it.code == packet[7] } ?: noiseMode
                }
                null
            }
            else -> null
        }
    }

    private fun battery(packet: IntArray): PodsReading? {
        val count = packet[6]
        if (count !in 1..3 || packet.size < 7 + count * ENTRY) return null
        var first: Int? = null
        caseSeen = false
        for (index in 0 until count) {
            val start = 7 + index * ENTRY
            val component = packet[start]
            val level = packet[start + 2]
            val status = packet[start + 3]
            val known = status != DISCONNECTED && level in 0..100
            val charging = status == CHARGING
            when (component) {
                LEFT, RIGHT -> {
                    if (first == null) first = component
                    val old = if (component == LEFT) left else right
                    val next = if (known) old.copy(percent = level, charging = charging) else old.copy(charging = false)
                    if (component == LEFT) left = next else right = next
                }
                CASE -> if (known) {
                    case = PodLevel(level, charging)
                    caseSeen = true
                }
            }
        }
        first?.let { leftIsPrimary = it == LEFT }
        return reading()
    }

    private fun ear(packet: IntArray): PodsReading? {
        if (packet.size < 8) return null
        val primary = packet[6]
        val secondary = packet[7]
        left = left.placed(if (leftIsPrimary) primary else secondary)
        right = right.placed(if (leftIsPrimary) secondary else primary)
        return reading().takeIf { left.percent != null || right.percent != null }
    }

    private fun PodLevel.placed(status: Int) = copy(inEar = status == IN_EAR, inCase = status == IN_CASE)

    private fun reading() = PodsReading(null, left, right, case, lidOpen = null, caseTrusted = caseSeen)

    private companion object {
        const val BATTERY = 0x04
        const val EAR = 0x06
        const val CONTROL = 0x09
        const val NOISE = 0x0D
        const val ENTRY = 5
        const val RIGHT = 0x02
        const val LEFT = 0x04
        const val CASE = 0x08
        const val CHARGING = 0x01
        const val DISCONNECTED = 0x04
        const val IN_EAR = 0x00
        const val IN_CASE = 0x02
    }
}
