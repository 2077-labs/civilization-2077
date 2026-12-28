package com.labs2077.civilization.core.api.events

import com.labs2077.civilization.core.api.Audience
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.Location
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.values.id.UnitId

data class UnitMovedEvent(
    val unitId: UnitId,
    val sourcePosition: Hexagon,
    val destinationPosition: Hexagon,
) : Event {
    override val audience = Audience.Public
    override val location = Location.Exact(setOf(sourcePosition, destinationPosition))
}
