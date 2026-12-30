package io.github.rizkyycell.podsmanager.core

enum class PodButton(val label: String, val detail: String) {
    TOGGLE("Putar/jeda", "Biasanya 1x tekan"),
    NEXT("Lagu berikutnya", "Biasanya 2x tekan"),
    PREVIOUS("Lagu sebelumnya", "Biasanya 3x tekan"),
}

enum class ButtonAction(val label: String) {
    DEFAULT("Bawaan"),
    TOGGLE("Putar atau jeda"),
    NEXT("Lagu berikutnya"),
    PREVIOUS("Lagu sebelumnya"),
    VOLUME_UP("Volume naik"),
    VOLUME_DOWN("Volume turun"),
    MUTE("Bisukan musik"),
    ASSISTANT("Asisten suara"),
    BATTERY("Bacakan baterai"),
    POPUP("Tampilkan popup"),
    AMBIENT("Suara latar"),
    FIND_PHONE("Bunyikan HP"),
    NOTHING("Tidak ada"),
}

object ButtonMap {
    private val keys = mapOf(
        79 to PodButton.TOGGLE,
        85 to PodButton.TOGGLE,
        86 to PodButton.TOGGLE,
        126 to PodButton.TOGGLE,
        127 to PodButton.TOGGLE,
        87 to PodButton.NEXT,
        90 to PodButton.NEXT,
        88 to PodButton.PREVIOUS,
        89 to PodButton.PREVIOUS,
    )

    fun button(keyCode: Int): PodButton? = keys[keyCode]

    fun resolve(button: PodButton, actions: Map<PodButton, ButtonAction>): ButtonAction {
        val chosen = actions[button] ?: ButtonAction.DEFAULT
        if (chosen != ButtonAction.DEFAULT) return chosen
        return when (button) {
            PodButton.TOGGLE -> ButtonAction.TOGGLE
            PodButton.NEXT -> ButtonAction.NEXT
            PodButton.PREVIOUS -> ButtonAction.PREVIOUS
        }
    }

    fun changed(actions: Map<PodButton, ButtonAction>): Boolean = actions.values.any { it != ButtonAction.DEFAULT }

    fun encode(actions: Map<PodButton, ButtonAction>): String =
        actions.entries.joinToString(",") { "${it.key.name}=${it.value.name}" }

    fun decode(text: String): Map<PodButton, ButtonAction> = text.split(",").mapNotNull { entry ->
        val parts = entry.split("=")
        val button = PodButton.entries.firstOrNull { it.name == parts.first() }
        val action = ButtonAction.entries.firstOrNull { it.name == parts.last() }
        if (parts.size == 2 && button != null && action != null) button to action else null
    }.toMap()
}
