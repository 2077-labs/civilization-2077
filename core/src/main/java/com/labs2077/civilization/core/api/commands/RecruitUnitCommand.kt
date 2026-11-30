package com.labs2077.civilization.core.api.commands

import com.labs2077.civilization.core.api.Command
import com.labs2077.civilization.core.models.CityId
import com.labs2077.civilization.core.models.UnitDefinitionId

data class RecruitUnitCommand(val typeId: UnitDefinitionId, val cityId: CityId) : Command
