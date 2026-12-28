package com.labs2077.civilization.core.api.events.attack

import com.labs2077.civilization.core.api.Audience
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.Location
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.values.id.UnitId

/**
 * Jednostka [unitId] otrzymała obrażenia.
 *
 * @param damage faktycznie zadane obrażenia (nie większe niż punkty życia sprzed ataku).
 */
data class UnitDamagedEvent(
    val unitId: UnitId,
    val damage: Int,
    val attackingUnitOwnerId: CivilizationId,
    val targetedUnitOwnerId: CivilizationId,
) : Event {
    override val audience = Audience.Private(setOf(attackingUnitOwnerId, targetedUnitOwnerId))
    override val location = Location.None
}
