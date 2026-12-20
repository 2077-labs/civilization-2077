package com.labs2077.civilization.engine.handlers

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.EndTurnCommand
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.engine.Context
import com.labs2077.civilization.engine.dispatch.CommandHandler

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
        return null // TODO
    }

    private fun execute() = buildList<Event> {
        with(context) {
            // TODO
        }
    }
}
