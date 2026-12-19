package com.labs2077.civilization.core.projection

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.Hexagon

class EventFilter(private val civilizationId: CivilizationId) {

    fun filter(events: List<Event>, visibility: Set<Hexagon>): List<Event> {
        return events.filter { it.isApplicableTo(civilizationId, visibility) }
    }

    private fun Event.isApplicableTo(civilization: CivilizationId, vision: Set<Hexagon>) =
        civilization in audience && vision.any { it in location }
}
