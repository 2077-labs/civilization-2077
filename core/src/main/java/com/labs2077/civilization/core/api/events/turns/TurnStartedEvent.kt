package com.labs2077.civilization.core.api.events.turns

import com.labs2077.civilization.core.api.Audience
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.Location
import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.CivilizationResources

data class TurnStartedEvent(
    val round: Int,
    val civilizationId: CivilizationId,
) : Event {
    override val audience = Audience.Public
    override val location = Location.None
}
