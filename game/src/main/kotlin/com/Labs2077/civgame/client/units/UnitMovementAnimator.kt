package com.Labs2077.civgame.client.units


import com.labs2077.civilization.core.api.events.UnitMovedEvent
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.UnitId
import kotlin.collections.lastIndex

data class UnitMovementFrame(
    val from: Hexagon,
    val to: Hexagon,
    val progress: Float,
)

class UnitMovementAnimator(
    private val segmentDuration: Float = 0.18f,
) {
    private data class Animation(
        val unitId: UnitId,
        val positions: List<Hexagon>,
        var segmentIndex: Int = 0,
        var elapsed: Float = 0f,
    )

    private var animation: Animation? = null

    fun start(unitId: UnitId, events: List<UnitMovedEvent>) {
        val unitEvents = events.filter { it.unitId == unitId }
        if (unitEvents.isEmpty()) return

        val positions = listOf(unitEvents.first().sourcePosition) +
                unitEvents.map { it.destinationPosition }

        if (positions.size < 2) return

        animation = Animation(
            unitId = unitId,
            positions = positions,
        )
    }

    fun update(delta: Float) {
        val current = animation ?: return

        current.elapsed += delta

        while (
            current.elapsed >= segmentDuration &&
            current.segmentIndex < current.positions.lastIndex - 1
        ) {
            current.elapsed -= segmentDuration
            current.segmentIndex++
        }

        if (
            current.segmentIndex == current.positions.lastIndex - 1 &&
            current.elapsed >= segmentDuration
        ) {
            animation = null
        }
    }

    fun frameFor(unitId: UnitId): UnitMovementFrame? {
        val current = animation ?: return null
        if (current.unitId != unitId) return null

        return UnitMovementFrame(
            from = current.positions[current.segmentIndex],
            to = current.positions[current.segmentIndex + 1],
            progress = (current.elapsed / segmentDuration).coerceIn(0f, 1f),
        )
    }

    val isPlaying: Boolean
        get() = animation != null
}
