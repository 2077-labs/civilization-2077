package com.labs2077.civilization.core.api.errors

import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.values.id.UnitId

data class MoveUnitDestinationTooFarAwayError(val unitId: UnitId, val destination: Hexagon) :
    Error("Miejsce docelowe znajduje się zbyt daleko jednostki: (cel = $destination).")
