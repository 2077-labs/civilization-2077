package com.labs2077.civilization.core.api.commands

import com.labs2077.civilization.core.api.Command
import com.labs2077.civilization.core.models.UnitId

data class FoundCityCommand(val unitId: UnitId) : Command
