package com.labs2077.civilization.core.api.events

import com.labs2077.civilization.core.api.Audience
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.Location
import com.labs2077.civilization.core.models.CivilizationResources
import com.labs2077.civilization.core.values.id.CivilizationId

data class CivilizationResourcesChangedEvent(
    val civilizationId: CivilizationId,
    val resources: CivilizationResources,
) : Event {
    override val audience = Audience.Private(civilizationId)
    override val location = Location.None
}
