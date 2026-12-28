package com.labs2077.civilization.core.views

import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.core.models.UnitDefinition
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.values.id.UnitId

interface UnitView {
    val id: UnitId
    val definition: UnitDefinition
    val civilizationId: CivilizationId
    val position: Hexagon
    val health: Int
    val isAlive: Boolean
}

data class SimpleUnitView(
    override val id: UnitId,
    override val definition: UnitDefinition,
    override val civilizationId: CivilizationId,
    override val position: Hexagon,
    override val health: Int,
    override val isAlive: Boolean,
) : UnitView

fun Unit.toSimpleView() = SimpleUnitView(
    id = id,
    definition = definition,
    civilizationId = civilization.id,
    position = position,
    health = health,
    isAlive = isAlive,
)

data class DetailedUnitView(
    override val id: UnitId,
    override val definition: UnitDefinition,
    override val civilizationId: CivilizationId,
    override val position: Hexagon,
    override val health: Int,
    override val isAlive: Boolean,
    val movementPoints: Int,
) : UnitView

fun Unit.toDetailedView() = DetailedUnitView(
    id = id,
    definition = definition,
    civilizationId = civilization.id,
    position = position,
    health = health,
    movementPoints = movement,
    isAlive = isAlive,
)
