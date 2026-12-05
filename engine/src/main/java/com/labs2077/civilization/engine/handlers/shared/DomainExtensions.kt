package com.labs2077.civilization.engine.handlers.shared

import com.labs2077.civilization.core.models.Civilization
import com.labs2077.civilization.core.models.Unit

internal fun Unit.isControlledBy(civilization: Civilization): Boolean {
    return this.civilization.id == civilization.id
}
