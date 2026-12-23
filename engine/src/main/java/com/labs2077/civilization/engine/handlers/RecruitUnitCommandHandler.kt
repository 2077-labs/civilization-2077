package com.labs2077.civilization.engine.handlers

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.RecruitUnitCommand
import com.labs2077.civilization.core.api.errors.NotEnoughCityResourcesError
import com.labs2077.civilization.core.api.errors.NotEnoughCivilizationResourcesError
import com.labs2077.civilization.core.api.errors.TurnOrderViolationError
import com.labs2077.civilization.core.api.errors.UnitDefinitionNotFoundError
import com.labs2077.civilization.core.api.errors.UnitLimitPerCivilizationReachedError
import com.labs2077.civilization.core.api.errors.city.CityNotFoundError
import com.labs2077.civilization.core.api.errors.city.CityNotOwnedError
import com.labs2077.civilization.core.api.errors.city.RequiredBuildingsNotPresentError
import com.labs2077.civilization.core.api.errors.city.SpawnUnitPositionOccupiedError
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.City
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.core.models.UnitDefinition
import com.labs2077.civilization.core.models.findCityById
import com.labs2077.civilization.core.models.findUnitsByPosition
import com.labs2077.civilization.engine.Context
import com.labs2077.civilization.engine.Rules
import com.labs2077.civilization.engine.dispatch.CommandHandler
import com.labs2077.civilization.engine.handlers.shared.currentCivilizationId

internal class RecruitUnitCommandHandler(
    val rules: Rules, val context: Context, val state: GameState,
) : CommandHandler<RecruitUnitCommand> {

    override fun handle(command: RecruitUnitCommand): Result<List<Event>, Error> {
        val definition = rules.unitRuleset.definitions[command.typeId]
        val city = state.findCityById(command.cityId)

        if (definition == null) {
            return Result.Error(UnitDefinitionNotFoundError(command.typeId))
        }
        if (city == null) {
            return Result.Error(CityNotFoundError(command.cityId))
        }

        validate(definition, city)?.let { error ->
            return Result.Error(error)
        }
        val events = execute(definition, city)

        return Result.Success(events)
    }

    private fun validate(definition: UnitDefinition, city: City): Error? {
        // Cywilizacja może rekrutować jednostki tylko w swojej turze.
        if (context.civilization.id != state.currentCivilizationId) {
            return TurnOrderViolationError(state.currentCivilizationId)
        }

        // Cywilizacja musi kontrolować miasto.
        if (city.civilization.id != context.civilization.id) {
            return CityNotOwnedError(city.id, city.civilization.id)
        }

        // Wszystkie wymagane budynki muszą być wybudowane.
        if (!city.hasAllBuildingsOfType(definition.requiredBuildingTypeIds)) {
            return RequiredBuildingsNotPresentError(city.id, definition.requiredBuildingTypeIds)
        }

        // Cywilizacja i miasto muszą posiadać sumarycznie wystarczającą ilość zasobów.
        val civilization = city.civilization
        val cost = definition.cost

        if (!civilization.hasEnoughResources(cost.civilization)) {
            return NotEnoughCivilizationResourcesError(
                civilization.id, civilization.resources, cost.civilization,
            )
        }
        if (!city.hasEnoughResources(cost.city)) {
            return NotEnoughCityResourcesError(
                city.id, city.resources, cost.city,
            )
        }

        // Niektóre jednostki posiadają limit, którego nie można przekroczyć.
        definition.limitPerCivilization?.let { limit ->
            val count = civilization.countUnitsOfType(definition.id)

            if (count < limit) {
                return@let
            }
            return UnitLimitPerCivilizationReachedError(
                civilization.id, definition.id, limit,
            )
        }

        // Na żadnym polu nie mogą pojawić się równocześnie dwie jednostki.
        val units = state.findUnitsByPosition(city.position)

        if (units.isNotEmpty()) {
            return SpawnUnitPositionOccupiedError(
                definition.id, city.position, units.map { it.id },
            )
        }

        return null
    }

    private fun execute(definition: UnitDefinition, city: City) = buildList {
        val civilization = city.civilization

        val unit = Unit(
            definition = definition,
            position = city.position,
            civilization = civilization,
        )

        addAll(civilization.spawnUnit(unit))
        addAll(civilization.deductResources(definition.cost.civilization))
        addAll(city.deductResources(definition.cost.city))
    }
}
