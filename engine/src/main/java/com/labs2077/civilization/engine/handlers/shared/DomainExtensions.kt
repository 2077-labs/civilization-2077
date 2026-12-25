package com.labs2077.civilization.engine.handlers.shared

import com.labs2077.civilization.core.models.Civilization
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.Unit

internal val GameState.currentCivilization
    get() = this.turn.civilization

internal val GameState.currentCivilizationId
    get() = this.turn.civilization.id

internal fun Unit.isControlledBy(civilization: Civilization): Boolean {
    return this.civilization.id == civilization.id
}
