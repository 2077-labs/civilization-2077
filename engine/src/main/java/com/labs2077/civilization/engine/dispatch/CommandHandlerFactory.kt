package com.labs2077.civilization.engine.dispatch

import com.labs2077.civilization.core.api.Command
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.engine.Context
import com.labs2077.civilization.engine.Rules

internal fun interface CommandHandlerFactory<C : Command> {
    fun create(rules: Rules, context: Context, state: GameState): CommandHandler<C>
}
