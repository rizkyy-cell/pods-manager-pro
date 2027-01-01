package io.github.rizkyycell.podsmanager.core

data class Ending(val time: Long, val byUser: Boolean)

object KillCheck {
    private const val UPDATE_MARGIN = 10_000L

    fun killed(endings: List<Ending>, seenAt: Long, updatedAt: Long, swiped: Boolean): Boolean =
        swiped || endings.any { it.byUser && it.time > seenAt && it.time > updatedAt + UPDATE_MARGIN }
}
