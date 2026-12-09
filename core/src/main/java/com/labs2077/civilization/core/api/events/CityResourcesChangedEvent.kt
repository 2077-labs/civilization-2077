package com.labs2077.civilization.core.api.events

import com.labs2077.civilization.core.api.Audience
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.Location
import com.labs2077.civilization.core.models.CityId
import com.labs2077.civilization.core.models.CityResources
import com.labs2077.civilization.core.models.CivilizationId

data class CityResourcesChangedEvent(
    val cityId: CityId,
    val resources: CityResources,
    val ownerId: CivilizationId,
) : Event {
    override val audience = Audience.Private(ownerId)
    override val location = Location.None
}
