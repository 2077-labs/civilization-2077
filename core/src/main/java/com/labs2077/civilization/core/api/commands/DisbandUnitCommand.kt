package com.labs2077.civilization.core.api.commands

import com.labs2077.civilization.core.api.Command
import com.labs2077.civilization.core.values.id.UnitId

data class DisbandUnitCommand(val unitId: UnitId) : Command
