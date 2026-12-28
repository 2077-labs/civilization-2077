package com.labs2077.civilization.core.api.errors

import com.labs2077.civilization.core.models.CivilizationResources
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.values.id.CivilizationId

data class NotEnoughCivilizationResourcesError(
    val civilizationId: CivilizationId,
    val current: CivilizationResources,
    val required: CivilizationResources,
) : Error("Niewystarczająca ilość zasobów cywilizacji: ${civilizationId.value} (obecnie=$current, wymagane=$required).")
