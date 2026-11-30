package com.labs2077.civilization.engine.handlers

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.RecruitUnitCommand
import com.labs2077.civilization.core.api.errors.UnitDefinitionNotFoundError
import com.labs2077.civilization.core.api.errors.city.CityNotFoundError
import com.labs2077.civilization.core.api.errors.city.CityNotOwnedError
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.findCityById
import com.labs2077.civilization.engine.Context
import com.labs2077.civilization.engine.Rules
import com.labs2077.civilization.engine.dispatch.CommandHandler

internal class RecruitUnitCommandHandler(
    val rules: Rules, val context: Context, val state: GameState,
) : CommandHandler<RecruitUnitCommand> {

    override fun handle(command: RecruitUnitCommand): Result<List<Event>, Error> {
        val city = state.findCityById(command.cityId)
        val definition = rules.unitRuleset.definitions[command.typeId]

        if (city == null) {
            return Result.Error(CityNotFoundError(command.cityId))
        }
        if (city.civilization.id != context.civilization.id) {
            return Result.Error(CityNotOwnedError(city.id))
        }
        if (definition == null) {
            return Result.Error(UnitDefinitionNotFoundError(command.typeId))
        }

        TODO("Implement command handler.")

        return Result.Success(emptyList())
    }
}
