package com.labs2077.civilization.core.api.events

import com.labs2077.civilization.core.api.Audience
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.Location
import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.Hexagon

data class LandOwnershipUpdatedEvent(val position: Hexagon, val ownerId: CivilizationId) : Event {
    override val audience = Audience.Public
    override val location = Location.Exact(position)
}
