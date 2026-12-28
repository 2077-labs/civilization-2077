package com.labs2077.civilization.core.api.events.attack

import com.labs2077.civilization.core.api.Audience
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.Location
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.values.id.UnitId

/** Jednostka [attackingUnitId] (obrońca, który przeżył) wykonała kontratak na jednostkę [targetedUnitPosition] (pierwotnego atakującego). */
data class UnitCounterAttackedEvent(
    val attackingUnitId: UnitId,
    val attackingUnitPosition: Hexagon,
    val targetedUnitId: UnitId,
    val targetedUnitPosition: Hexagon,
) : Event {
    override val audience = Audience.Public
    override val location = Location.Exact(setOf(attackingUnitPosition, targetedUnitPosition))
}
