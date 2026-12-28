package com.labs2077.civilization.core.api.errors

import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.values.id.BuildingDefinitionId
import com.labs2077.civilization.core.values.id.CityId

data class BuildingAlreadyPresentError(val cityId: CityId, val typeId: BuildingDefinitionId) :
    Error("Budynek tego typu należy już do miasta: $typeId.")
