package com.labs2077.civilization.core.api.events

import com.labs2077.civilization.core.api.Audience
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.Location
import com.labs2077.civilization.core.values.id.BuildingId
import com.labs2077.civilization.core.values.id.CityId
import com.labs2077.civilization.core.values.id.CivilizationId

data class BuildingConstructedEvent(
    val buildingId: BuildingId,
    val cityId: CityId,
    val civilizationId: CivilizationId,
) : Event {
    override val audience = Audience.Private(civilizationId)
    override val location = Location.None
}
