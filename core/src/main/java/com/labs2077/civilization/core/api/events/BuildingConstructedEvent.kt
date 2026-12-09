package com.labs2077.civilization.core.api.events

import com.labs2077.civilization.core.api.Audience
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.Location
import com.labs2077.civilization.core.models.BuildingId
import com.labs2077.civilization.core.models.CityId
import com.labs2077.civilization.core.models.CivilizationId

data class BuildingConstructedEvent(
    val buildingId: BuildingId,
    val cityId: CityId,
    val civilizationId: CivilizationId,
) : Event {
    override val audience = Audience.Private(civilizationId)
    override val location = Location.None
}
