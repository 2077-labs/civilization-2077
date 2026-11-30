package com.labs2077.civilization.core.api.errors

import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.UnitDefinitionId

data class UnitLimitPerCivilizationReachedError(
    val civilizationId: CivilizationId,
    val typeId: UnitDefinitionId,
    val count: Int,
    val limit: Int,
) : Error("Limit jednostek tego typu na cywilizację został osiągnięty: jednostka=${typeId.value} cywilizacja=${civilizationId.value} (obecnie=$count, limit=$limit).")
