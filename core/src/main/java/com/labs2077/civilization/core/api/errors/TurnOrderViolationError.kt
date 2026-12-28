package com.labs2077.civilization.core.api.errors

import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.values.id.CivilizationId

/**
 * @param currentCivilizationId Cywilizacja, do której należy ruch.
 */
data class TurnOrderViolationError(val currentCivilizationId: CivilizationId) :
    Error("Inna cywilizacja wykonuje teraz ruch: ${currentCivilizationId.value}.")
