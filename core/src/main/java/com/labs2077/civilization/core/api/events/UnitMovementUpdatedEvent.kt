package com.labs2077.civilization.core.api.events

import com.labs2077.civilization.core.api.Audience
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.Location
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.values.id.UnitId

data class UnitMovementUpdatedEvent(
    val updatedUnitId: UnitId,
    val newMovementPoints: Int,
    val ownerId: CivilizationId,
) : Event {
    override val audience = Audience.Private(ownerId)
    override val location = Location.None
}
