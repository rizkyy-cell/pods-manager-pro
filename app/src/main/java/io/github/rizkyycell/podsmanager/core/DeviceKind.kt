package io.github.rizkyycell.podsmanager.core

enum class DeviceKind(val label: String) {
    TWS("TWS"),
    HEADPHONE("Headphone"),
    HEADSET("Headset"),
    WIRED("Headset kabel"),
}

object Devices {
    private const val CLASS_HEADPHONES = 0x0418
    private val overEar = Regex("headphone|over.?ear|\\bmax\\b|studio|solo|\\bwh-|\\bqc ?\\d", RegexOption.IGNORE_CASE)
    private val neck = Regex("neck|\\bwi-|collar", RegexOption.IGNORE_CASE)
    private val buds = Regex("bud|pod|tws|\\bair|\\bear|dots|\\bwf-", RegexOption.IGNORE_CASE)
    private val names = mapOf(
        0x0220 to "AirPods",
        0x0F20 to "AirPods 2",
        0x1320 to "AirPods 3",
        0x1920 to "AirPods 4",
        0x1B20 to "AirPods 4 ANC",
        0x0E20 to "AirPods Pro",
        0x1420 to "AirPods Pro 2",
        0x2420 to "AirPods Pro 2",
        0x2720 to "AirPods Pro 3",
        0x0A20 to "AirPods Max",
        0x1F20 to "AirPods Max",
        0x0320 to "Powerbeats 3",
        0x0520 to "BeatsX",
        0x0620 to "Beats Solo 3",
        0x0920 to "Beats Studio 3",
        0x0B20 to "Powerbeats Pro",
        0x0C20 to "Beats Solo Pro",
        0x0D20 to "Powerbeats 4",
        0x1020 to "Beats Flex",
        0x1120 to "Beats Studio Buds",
        0x1220 to "Beats Fit Pro",
        0x1620 to "Beats Studio Buds+",
        0x1720 to "Beats Studio Pro",
        0x1D20 to "Powerbeats Pro 2",
        0x2520 to "Beats Solo 4",
        0x2620 to "Beats Solo Buds",
    )
    private val headphones = setOf(0x0A20, 0x1F20, 0x0620, 0x0920, 0x0C20, 0x1720, 0x2520)
    private val headsets = setOf(0x0320, 0x0520, 0x0D20, 0x1020)

    fun model(code: Int?): String? = names[code]

    fun detect(name: String, deviceClass: Int?, model: Int?): DeviceKind = when {
        model in headphones -> DeviceKind.HEADPHONE
        model in headsets -> DeviceKind.HEADSET
        model != null -> DeviceKind.TWS
        neck.containsMatchIn(name) -> DeviceKind.HEADSET
        buds.containsMatchIn(name) && !Regex("headphone", RegexOption.IGNORE_CASE).containsMatchIn(name) -> DeviceKind.TWS
        overEar.containsMatchIn(name) -> DeviceKind.HEADPHONE
        deviceClass == CLASS_HEADPHONES -> DeviceKind.HEADPHONE
        else -> DeviceKind.TWS
    }

    fun chosen(text: String, address: String?): DeviceKind? {
        val value = text.split(";").firstOrNull { it.substringBefore("=") == address } ?: return null
        return DeviceKind.entries.firstOrNull { it.name == value.substringAfter("=") }
    }

    fun choose(text: String, address: String, kind: DeviceKind?): String {
        val rest = text.split(";").filter { it.isNotEmpty() && it.substringBefore("=") != address }
        return (if (kind == null) rest else rest + "$address=${kind.name}").joinToString(";")
    }
}
