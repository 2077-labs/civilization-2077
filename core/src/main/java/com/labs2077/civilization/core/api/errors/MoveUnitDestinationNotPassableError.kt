package com.labs2077.civilization.core.api.errors

import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.values.id.TerrainDefinitionId
import com.labs2077.civilization.core.values.id.UnitId

data class MoveUnitDestinationNotPassableError(
    val unitId: UnitId, val destination: Hexagon, val terrainDefinitionId: TerrainDefinitionId,
) : Error("Miejsce docelowe jest nieosiągalne: (cel = ${destination}).")
