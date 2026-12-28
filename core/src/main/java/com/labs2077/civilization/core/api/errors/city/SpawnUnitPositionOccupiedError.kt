package com.labs2077.civilization.core.api.errors.city

import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.values.id.UnitDefinitionId
import com.labs2077.civilization.core.values.id.UnitId

data class SpawnUnitPositionOccupiedError(
    val unitDefinitionId: UnitDefinitionId,
    val destination: Hexagon,
    /** Jednostki, które znajdują się na polu docelowym. */
    val unitIds: Collection<UnitId>,
) : Error("Miejsce powstania jednostki jest zajęte: ${unitDefinitionId.value} (pozycja=$destination, jednostki=$unitIds).")
