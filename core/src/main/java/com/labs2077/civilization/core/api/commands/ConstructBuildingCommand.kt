package com.labs2077.civilization.core.api.commands

import com.labs2077.civilization.core.api.Command
import com.labs2077.civilization.core.values.id.BuildingDefinitionId
import com.labs2077.civilization.core.values.id.CityId

data class ConstructBuildingCommand(val typeId: BuildingDefinitionId, val cityId: CityId) : Command
