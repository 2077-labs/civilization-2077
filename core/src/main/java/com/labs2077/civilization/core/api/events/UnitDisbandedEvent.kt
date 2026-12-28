package com.labs2077.civilization.core.api.events

import com.labs2077.civilization.core.api.Audience
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.Location
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.values.id.UnitId

// TODO: Może powinniśmy to rozdzielić na unit destroyed (zniknięcie postaci) + unit consumed (animacja zużycia jednostki)?
data class UnitDisbandedEvent(val unitId: UnitId, val position: Hexagon) : Event {
    override val audience = Audience.Public
    override val location = Location.Exact(position)
}
