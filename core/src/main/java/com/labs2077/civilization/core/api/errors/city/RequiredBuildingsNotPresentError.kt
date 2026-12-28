package com.labs2077.civilization.core.api.errors.city

import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.values.id.BuildingDefinitionId
import com.labs2077.civilization.core.values.id.CityId

data class RequiredBuildingsNotPresentError(
    val cityId: CityId,
    /** Wszystkie wymagane budynki. */
    val buildingDefinitionIds: Collection<BuildingDefinitionId>,
) : Error("Nie wszystkie wymagane budynki zostały wybudowane: $buildingDefinitionIds (miasto=${cityId.value}.")
