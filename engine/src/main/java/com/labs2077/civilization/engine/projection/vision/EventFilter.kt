package com.labs2077.civilization.engine.projection.vision

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.values.id.CivilizationId

class EventFilter(private val viewer: CivilizationId) {

    fun filter(events: List<Event>, vision: Vision.Delta): List<Event> {
        val affected = with(vision) { before + after }
        return events.filter { it.isApplicableTo(viewer, vision = affected) }
    }

    private fun Event.isApplicableTo(viewer: CivilizationId, vision: Set<Hexagon>) =
        viewer in audience && vision.any { it in location }
}
