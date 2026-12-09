package com.labs2077.civilization.core.projection.views

import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.core.models.UnitDefinition
import com.labs2077.civilization.core.models.UnitId

interface UnitView {
    val id: UnitId
    val definition: UnitDefinition
    val civilizationId: CivilizationId
    val position: Hexagon
    val health: Int
}

data class SimpleUnitView(
    override val id: UnitId,
    override val definition: UnitDefinition,
    override val civilizationId: CivilizationId,
    override val position: Hexagon,
    override val health: Int,
) : UnitView

fun Unit.toSimpleView() = SimpleUnitView(
    id = id,
    definition = definition,
    civilizationId = civilization.id,
    position = position,
    health = health,
)

data class DetailedUnitView(
    override val id: UnitId,
    override val definition: UnitDefinition,
    override val civilizationId: CivilizationId,
    override val position: Hexagon,
    override val health: Int,
    val movementPoints: Int,
) : UnitView

fun Unit.toDetailedView() = DetailedUnitView(
    id = id,
    definition = definition,
    civilizationId = civilization.id,
    position = position,
    health = health,
    movementPoints = movement,
)
