package com.labs2077.civilization.core.api.errors

import com.labs2077.civilization.core.models.BuildingDefinitionId
import com.labs2077.civilization.core.models.CityId
import com.labs2077.civilization.core.models.Error

data class BuildingAlreadyPresentError(val cityId: CityId, val typeId: BuildingDefinitionId) :
    Error("Budynek tego typu należy już do miasta: $typeId (miasto=$cityId).")
