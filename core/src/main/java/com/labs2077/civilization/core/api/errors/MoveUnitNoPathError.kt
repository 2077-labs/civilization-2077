package com.labs2077.civilization.core.api.errors

import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.UnitId

data class MoveUnitNoPathError(
    val unitId: UnitId,
    val destination: Hexagon,
) : Error("Nie znaleziono możliwej drogi do celu: $destination.")
