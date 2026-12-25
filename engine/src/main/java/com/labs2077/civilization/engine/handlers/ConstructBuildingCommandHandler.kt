package com.labs2077.civilization.engine.handlers

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.ConstructBuildingCommand
import com.labs2077.civilization.core.api.errors.BuildingAlreadyPresentError
import com.labs2077.civilization.core.api.errors.BuildingDefinitionNotFoundError
import com.labs2077.civilization.core.api.errors.NotEnoughCityResourcesError
import com.labs2077.civilization.core.api.errors.NotEnoughCivilizationResourcesError
import com.labs2077.civilization.core.api.errors.TurnOrderViolationError
import com.labs2077.civilization.core.api.errors.city.CityNotFoundError
import com.labs2077.civilization.core.api.errors.city.CityNotOwnedError
import com.labs2077.civilization.core.api.errors.city.RequiredBuildingsNotPresentError
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Building
import com.labs2077.civilization.core.models.BuildingDefinition
import com.labs2077.civilization.core.models.City
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.findCityById
import com.labs2077.civilization.engine.Context
import com.labs2077.civilization.engine.Rules
import com.labs2077.civilization.engine.dispatch.CommandHandler
import com.labs2077.civilization.engine.handlers.shared.currentCivilizationId

internal class ConstructBuildingCommandHandler(
    val rules: Rules, val context: Context, val state: GameState,
) : CommandHandler<ConstructBuildingCommand> {

    override fun handle(command: ConstructBuildingCommand): Result<List<Event>, Error> {
        val definition = rules.buildingRuleset.definitions[command.typeId]
        val city = state.findCityById(command.cityId)

        if (definition == null) {
            return Result.Error(BuildingDefinitionNotFoundError(command.typeId))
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

    private fun validate(definition: BuildingDefinition, city: City): Error? {
        // Cywilizacja może budować tylko w swojej turze.
        if (context.civilization.id != state.currentCivilizationId) {
            return TurnOrderViolationError(state.currentCivilizationId)
        }

        // Cywilizacja musi kontrolować miasto.
        if (city.civilization.id != context.civilization.id) {
            return CityNotOwnedError(city.id, city.civilization.id)
        }

        // Budynek tego typu nie może należeć już do miasta.
        if (city.hasBuildingOfType(definition.id)) {
            return BuildingAlreadyPresentError(city.id, definition.id)
        }

        // Wszystkie wymagane budynki muszą być wybudowane.
        if (!city.hasAllBuildingsOfType(definition.requiredBuildingTypeIds)) {
            return RequiredBuildingsNotPresentError(city.id, definition.requiredBuildingTypeIds)
        }

        // Cywilizacja musi posiadać wystarczającą ilość zasobów.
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

        return null
    }

    private fun execute(definition: BuildingDefinition, city: City) = buildList {
        val civilization = city.civilization

        val building = Building(
            definition = definition,
            city = city,
        )

        addAll(city.constructBuilding(building))
        addAll(civilization.deductResources(definition.cost.civilization))
        addAll(city.deductResources(definition.cost.city))
    }
}
