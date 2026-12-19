package com.labs2077.civilization.core.projection

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.Hexagon

class EventFilter(private val viewer: CivilizationId) {

    fun filter(events: List<Event>, visibility: Set<Hexagon>): List<Event> {
        return events.filter { it.isApplicableTo(viewer, visibility) }
    }

    private fun Event.isApplicableTo(viewer: CivilizationId, vision: Set<Hexagon>) =
        viewer in audience && vision.any { it in location }
}
