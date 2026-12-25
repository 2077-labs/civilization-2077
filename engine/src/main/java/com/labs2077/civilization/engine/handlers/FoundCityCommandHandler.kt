package com.labs2077.civilization.engine.handlers

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.FoundCityCommand
import com.labs2077.civilization.core.api.errors.OutOfBoundsError
import com.labs2077.civilization.core.api.errors.TurnOrderViolationError
import com.labs2077.civilization.core.api.errors.UnitMissingAbilityError
import com.labs2077.civilization.core.api.errors.UnitNotFoundError
import com.labs2077.civilization.core.api.errors.UnitNotOwnedError
import com.labs2077.civilization.core.api.errors.city.InvalidCityPlacementError
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.City
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.core.models.UnitAbility
import com.labs2077.civilization.core.models.findUnitById
import com.labs2077.civilization.engine.Context
import com.labs2077.civilization.engine.Rules
import com.labs2077.civilization.engine.dispatch.CommandHandler
import com.labs2077.civilization.engine.handlers.shared.currentCivilizationId
import com.labs2077.civilization.engine.handlers.shared.isControlledBy

internal class FoundCityCommandHandler(
    val rules: Rules, val context: Context, val state: GameState,
) : CommandHandler<FoundCityCommand> {

    override fun handle(command: FoundCityCommand): Result<List<Event>, Error> {
        val unit = state.findUnitById(command.unitId)

        if (unit == null) {
            return Result.Error(UnitNotFoundError(command.unitId))
        }

        val city = createBlankCity(unit.position)

        validate(unit, city)?.let { error ->
            return Result.Error(error)
        }
        val events = execute(unit, city)

        return Result.Success(events)
    }

    private fun validate(unit: Unit, city: City): Error? {
        // Cywilizacja może zakładać miasta tylko w swojej turze.
        if (context.civilization.id != state.currentCivilizationId) {
            return TurnOrderViolationError(state.currentCivilizationId)
        }

        // Cywilizacja musi kontrolować jednostkę.
        if (!unit.isControlledBy(context.civilization)) {
            return UnitNotOwnedError(unit.id)
        }

        // Jednostka musi mieć możliwość zakładania miast.
        if (UnitAbility.FOUND_CITY !in unit.definition.abilities) {
            return UnitMissingAbilityError(unit.id, UnitAbility.FOUND_CITY)
        }

        // Miasto nie może zostać założone w niedozwolonym miejscu.
        if (city.position !in state.map.tiles) {
            return OutOfBoundsError(city.position)
        }

        // Terytorium nie może przecinać się z terytoriami innych miast.
        val occupied = state.civilizations.flatMap { it.cities }
            .flatMapTo(mutableSetOf()) { it.territory }

        if (city.territory.any { it in occupied }) {
            return InvalidCityPlacementError(city.position)
        }

        return null
    }

    private fun execute(unit: Unit, city: City) = buildList {
        with(context) {
            addAll(civilization.foundCity(city))
            addAll(civilization.consumeUnit(unit))
        }
    }

    private fun createBlankCity(position: Hexagon): City {
        val level = rules.cityLevelRuleset.initial
        val territory = position.neighbors() + position

        return City(
            civilization = context.civilization,
            name = City.DEFAULT_NAME,
            level = level,
            position = position,
            territory = territory,
        )
    }
}
