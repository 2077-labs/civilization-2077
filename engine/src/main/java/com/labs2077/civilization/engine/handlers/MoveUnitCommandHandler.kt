package com.labs2077.civilization.engine.handlers

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.MoveUnitCommand
import com.labs2077.civilization.core.api.errors.MoveUnitDestinationNotPassableError
import com.labs2077.civilization.core.api.errors.MoveUnitDestinationOccupiedError
import com.labs2077.civilization.core.api.errors.MoveUnitDestinationOutOfBoundsError
import com.labs2077.civilization.core.api.errors.MoveUnitNoPathError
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
import com.labs2077.civilization.core.services.navigation.findPathBetween
import com.labs2077.civilization.engine.Context
import com.labs2077.civilization.engine.dispatch.CommandHandler
import com.labs2077.civilization.engine.handlers.shared.currentCivilizationId
import com.labs2077.civilization.engine.handlers.shared.isControlledBy

internal class MoveUnitCommandHandler(
    val context: Context,
    val state: GameState
) : CommandHandler<MoveUnitCommand> {

    override fun handle(command: MoveUnitCommand): Result<List<Event>, Error> {
        val unit = state.findUnitById(command.unitId)
            ?: return Result.Error(UnitNotFoundError(command.unitId))

        val destination = command.destination

        validate(unit, destination)?.let { error ->
            return Result.Error(error)
        }

        if (unit.position == destination) {
            return Result.Success(emptyList())
        }

        val path = state.findPathBetween(unit.position, destination)
            ?: return Result.Error(MoveUnitNoPathError(unit.id, destination))

        val events = execute(unit, path)

        if (events.isEmpty()) {
            val nextPosition = path.getOrNull(1) ?: destination
            val movementCost = state.getMovementCostForPosition(nextPosition)

            return Result.Error(
                NotEnoughMovementPointsError(unit.id, movementCost)
            )
        }

        return Result.Success(events)
    }

    private fun validate(unit: Unit, destination: Hexagon): Error? {
        if (context.civilization.id != state.currentCivilizationId) {
            return TurnOrderViolationError(state.currentCivilizationId)
        }

        if (!unit.isControlledBy(context.civilization)) {
            return UnitNotOwnedError(unit.id)
        }

        val map = state.map.tiles

        if (!map.contains(destination)) {
            return MoveUnitDestinationOutOfBoundsError(unit.id, destination)
        }

        val terrain = map[destination].definition

        if (!terrain.passable) {
            return MoveUnitDestinationNotPassableError(
                unit.id,
                destination,
                terrain.id
            )
        }

        val units = state.findUnitsByPosition(destination)

        if (units.isNotEmpty()) {
            return MoveUnitDestinationOccupiedError(unit.id, destination, units)
        }

        return null
    }

    private fun execute(
        unit: Unit,
        path: List<Hexagon>
    ): List<Event> = buildList {
        for (position in path.drop(1)) {
            val movementCost = state.getMovementCostForPosition(position)

            if (!unit.hasEnoughMovementPoints(movementCost)) {
                break
            }

            addAll(unit.moveTo(position))
            addAll(unit.deductMovementPoints(movementCost))
        }
    }

    private fun GameState.getMovementCostForPosition(position: Hexagon): Int {
        return map.tiles[position].definition.movementCost
    }
}
