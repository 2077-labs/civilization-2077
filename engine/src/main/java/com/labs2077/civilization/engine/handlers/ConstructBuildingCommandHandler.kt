package com.labs2077.civilization.engine.handlers

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.ConstructBuildingCommand
import com.labs2077.civilization.core.api.errors.BuildingDefinitionNotFoundError
import com.labs2077.civilization.core.api.errors.city.CityNotFoundError
import com.labs2077.civilization.core.api.errors.city.CityNotOwnedError
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.BuildingDefinition
import com.labs2077.civilization.core.models.City
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.findCityById
import com.labs2077.civilization.engine.Context
import com.labs2077.civilization.engine.Rules
import com.labs2077.civilization.engine.dispatch.CommandHandler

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
        if (city.civilization.id != context.civilization.id) {
            return CityNotOwnedError(city.id, city.civilization.id)
        }

        TODO("Not yet implemented")

        return null
    }

    private fun execute(definition: BuildingDefinition, city: City) = buildList<Event> {

    }
}
