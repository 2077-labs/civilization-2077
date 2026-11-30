package com.labs2077.civilization.core.api.commands

import com.labs2077.civilization.core.api.Command
import com.labs2077.civilization.core.models.BuildingDefinitionId
import com.labs2077.civilization.core.models.CityId

data class ConstructBuildingCommand(val typeId: BuildingDefinitionId, val cityId: CityId) : Command
