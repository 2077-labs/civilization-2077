package com.labs2077.civilization.engine.handlers

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.MoveUnitCommand
import com.labs2077.civilization.core.api.errors.MoveUnitDestinationNotPassableError
import com.labs2077.civilization.core.api.errors.MoveUnitDestinationOccupiedError
import com.labs2077.civilization.core.api.errors.MoveUnitDestinationOutOfBoundsError
import com.labs2077.civilization.core.api.errors.MoveUnitDestinationTooFarAwayError
import com.labs2077.civilization.core.api.errors.NotEnoughMovementPointsError
import com.labs2077.civilization.core.api.errors.TurnOrderViolationError
import com.labs2077.civilization.core.api.errors.UnitNotFoundError
import com.labs2077.civilization.core.api.errors.UnitNotOwnedError
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.core.models.findUnitById
import com.labs2077.civilization.core.models.findUnitsByPosition
import com.labs2077.civilization.engine.Context
import com.labs2077.civilization.engine.dispatch.CommandHandler
import com.labs2077.civilization.engine.handlers.shared.currentCivilizationId
import com.labs2077.civilization.engine.handlers.shared.isControlledBy

internal class MoveUnitCommandHandler(val context: Context, val state: GameState) :
    CommandHandler<MoveUnitCommand> {

    override fun handle(command: MoveUnitCommand): Result<List<Event>, Error> {
        val unit = state.findUnitById(command.unitId)

        if (unit == null) {
            return Result.Error(UnitNotFoundError(command.unitId))
        }

        val destination = command.destination

        validate(unit, destination)?.let { error ->
            return Result.Error(error)
        }
        val events = execute(unit, destination)

        return Result.Success(events)
    }

    private fun validate(unit: Unit, destination: Hexagon): Error? {
        // Cywilizacja może wykonywać ruch jednostkami tylko w swojej turze.
        if (context.civilization.id != state.currentCivilizationId) {
            return TurnOrderViolationError(state.currentCivilizationId)
        }

        // Cywilizacja musi kontrolować jednostkę.
        if (!unit.isControlledBy(context.civilization)) {
            return UnitNotOwnedError(unit.id)
        }

        // Zakładamy, że jednostka może wykonywać ruch tylko o jedno pole w wybranym kierunku.
        if (unit.position.distanceTo(destination) != 1) {
            return MoveUnitDestinationTooFarAwayError(unit.id, destination)
        }

        val map = state.map.tiles

        // Jednostka nie może wejść na nieosiągalne pole
        if (!map.contains(destination)) {
            return MoveUnitDestinationOutOfBoundsError(unit.id, destination)
        }

        val terrain = map[destination].definition

        if (!terrain.passable) {
            return MoveUnitDestinationNotPassableError(unit.id, destination, terrain.id)
        }

        // Jednostka musi mieć wystarczająco dużo punktów ruchu.
        if (!unit.hasEnoughMovementPoints(terrain.movementCost)) {
            return NotEnoughMovementPointsError(unit.id, terrain.movementCost)
        }

        // Jednostka nie może kolidować z innymi jednostkami po wykonaniu ruchu.
        val units = state.findUnitsByPosition(destination)

        if (units.isNotEmpty()) {
            return MoveUnitDestinationOccupiedError(unit.id, destination, units)
        }

        return null
    }

    private fun execute(unit: Unit, destination: Hexagon) = buildList {

        val movementCost = state.getMovementCostForPosition(destination)

        addAll(unit.moveTo(destination))
        addAll(unit.deductMovementPoints(movementCost))
    }

    private fun GameState.getMovementCostForPosition(position: Hexagon): Int {
        return map.tiles[position].definition.movementCost
    }
}
