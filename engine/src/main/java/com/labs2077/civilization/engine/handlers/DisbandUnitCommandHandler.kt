package com.labs2077.civilization.engine.handlers

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.DisbandUnitCommand
import com.labs2077.civilization.core.api.errors.TurnOrderViolationError
import com.labs2077.civilization.core.api.errors.UnitNotFoundError
import com.labs2077.civilization.core.api.errors.UnitNotOwnedError
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.core.models.findUnitById
import com.labs2077.civilization.engine.Context
import com.labs2077.civilization.engine.dispatch.CommandHandler
import com.labs2077.civilization.engine.handlers.shared.currentCivilizationId
import com.labs2077.civilization.engine.handlers.shared.isControlledBy

internal class DisbandUnitCommandHandler(
    val context: Context, val state: GameState,
) : CommandHandler<DisbandUnitCommand> {

    override fun handle(command: DisbandUnitCommand): Result<List<Event>, Error> {
        val unit = state.findUnitById(command.unitId) //
            ?: return Result.Error(UnitNotFoundError(command.unitId))

        validate(unit)?.let { error ->
            return Result.Error(error)
        }
        val events = execute(unit)

        return Result.Success(events)
    }

    private fun validate(unit: Unit): Error? {
        // Cywilizacja może wykonywać ruch jednostkami tylko w swojej turze.
        if (context.civilization.id != state.currentCivilizationId) {
            return TurnOrderViolationError(state.currentCivilizationId)
        }

        // Cywilizacja musi kontrolować jednostkę.
        if (!unit.isControlledBy(context.civilization)) {
            return UnitNotOwnedError(unit.id)
        }

        return null
    }

    private fun execute(unit: Unit) = buildList {
        val civilization = unit.civilization

        add(civilization.disbandUnit(unit))
    }
}
