package com.labs2077.civilization.core.api.errors

import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.UnitAbility
import com.labs2077.civilization.core.values.id.UnitId

data class UnitMissingAbilityError(val unitId: UnitId, val ability: UnitAbility) :
    Error("Jednostka nie posiada wymaganej umiejętności: $unitId (umiejętność=$ability).")
