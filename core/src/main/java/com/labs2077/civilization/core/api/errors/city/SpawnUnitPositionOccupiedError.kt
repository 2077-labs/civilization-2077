package com.labs2077.civilization.core.api.errors.city

import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.core.models.UnitDefinitionId

data class SpawnUnitPositionOccupiedError(
    val unitDefinitionId: UnitDefinitionId,
    val destination: Hexagon,
    /** Jednostki, które znajdują się na polu docelowym. */
    val units: Collection<Unit>,
) : Error("Miejsce powstania jednostki jest zajęte: ${unitDefinitionId.value} (pozycja=$destination, jednostki=$units).")
