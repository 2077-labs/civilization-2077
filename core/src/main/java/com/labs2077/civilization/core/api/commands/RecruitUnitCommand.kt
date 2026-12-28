package com.labs2077.civilization.core.api.commands

import com.labs2077.civilization.core.api.Command
import com.labs2077.civilization.core.values.id.CityId
import com.labs2077.civilization.core.values.id.UnitDefinitionId

data class RecruitUnitCommand(val typeId: UnitDefinitionId, val cityId: CityId) : Command
