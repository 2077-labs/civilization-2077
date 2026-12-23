package com.labs2077.civilization.engine.handlers

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.EndTurnCommand
import com.labs2077.civilization.core.api.errors.TurnOrderViolationError
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.engine.Context
import com.labs2077.civilization.engine.dispatch.CommandHandler
import com.labs2077.civilization.engine.handlers.shared.currentCivilizationId

internal class EndTurnCommandHandler(
    val context: Context, val state: GameState,
) : CommandHandler<EndTurnCommand> {

    override fun handle(command: EndTurnCommand): Result<List<Event>, Error> {
        validate()?.let { error ->
            return Result.Error(error)
        }
        val events = execute()

        return Result.Success(events)
    }

    private fun validate(): Error? {
        if (context.civilization.id != state.currentCivilizationId) {
            return TurnOrderViolationError(state.currentCivilizationId)
        }
        return null
    }

    private fun execute() = buildList {
        addAll(state.nextTurn())

        val successor = state.turn.civilization

        addAll(successor.units.flatMap { unit -> unit.refresh() })

    }
}
