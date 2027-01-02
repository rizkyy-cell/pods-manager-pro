package io.github.rizkyycell.podsmanager.core

enum class PodsLook(val label: String, val kind: DeviceKind?, private val named: Boolean) {
    AUTO("Otomatis", null, false),
    MINI("MINIBEST M8 Pro ANC", DeviceKind.TWS, true),
    PRO("AirPods Pro", DeviceKind.TWS, true),
    OPEN("AirPods", DeviceKind.TWS, true),
    MAX("AirPods Max", DeviceKind.HEADPHONE, true),
    STICK("TWS bertangkai", DeviceKind.TWS, false),
    ROUND("TWS bulat", DeviceKind.TWS, false),
    NECK("Kalung leher", DeviceKind.HEADSET, false),
    ;

    fun real(name: String?): PodsLook = if (this == AUTO && name?.contains("minibest", true) == true) MINI else this

    companion object {
        fun name(current: String, next: PodsLook): String = when {
            next.named -> next.label
            entries.any { it.named && it.label == current } -> ""
            else -> current
        }
    }
}
