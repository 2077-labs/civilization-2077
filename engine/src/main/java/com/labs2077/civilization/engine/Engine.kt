package com.labs2077.civilization.engine

import com.labs2077.civilization.core.api.Command
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.AttackUnitCommand
import com.labs2077.civilization.core.api.commands.ConstructBuildingCommand
import com.labs2077.civilization.core.api.commands.FoundCityCommand
import com.labs2077.civilization.core.api.commands.GreetingCommand
import com.labs2077.civilization.core.api.commands.MoveUnitCommand
import com.labs2077.civilization.core.api.commands.RecruitUnitCommand
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.PlayerId
import com.labs2077.civilization.engine.dispatch.CommandHandlerFactoryRegistry
import com.labs2077.civilization.engine.handlers.AttackUnitCommandHandler
import com.labs2077.civilization.engine.handlers.ConstructBuildingCommandHandler
import com.labs2077.civilization.engine.handlers.FoundCityCommandHandler
import com.labs2077.civilization.engine.handlers.GreetingCommandHandler
import com.labs2077.civilization.engine.handlers.MoveUnitCommandHandler
import com.labs2077.civilization.engine.handlers.RecruitUnitCommandHandler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import com.labs2077.civilization.core.api.Engine as GameEngine

internal class Engine(
    private val rules: Rules,
    override val state: GameState, // TODO: To ponownie stanie się prywatne po wprowadzeniu mgły wojny.
    private val registry: CommandHandlerFactoryRegistry,
) : GameEngine {

    // TODO: Zdarzenia będą musiały być filtrowane + raczej powstanie jakiś ClientView/PlayerView który będzie wystawiał listę eventów dla gracza.
    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 64)
    override val events get() = _events.asSharedFlow()

    override fun dispatch(playerId: PlayerId, command: Command): Result<List<Event>, Error> {
        val factory = requireNotNull(registry.get(command::class)) {
            "Nie odnaleziono procedury obsługującej polecenie: ${command::class.simpleName}."
        }

        val context = createContext(playerId)
        val handler = factory.create(rules, context, state)

        val result = handler.handle(command)

        if (result is Result.Success) {
            _events.tryEmitAll(result.value)
        }

        return result
    }

    private fun createContext(playerId: PlayerId): Context = with(state) {
        val player = players.firstOrNull {
            it.id == playerId
        }
        val civilization = civilizations.firstOrNull {
            it.player.id == playerId
        }

        requireNotNull(player) {
            "Nie odnaleziono gracza: ${playerId.value}."
        }
        requireNotNull(civilization) {
            "Nie odnaleziono cywilizacji gracza: ${playerId.value}."
        }

        Context(player, civilization)
    }

    private fun <T> MutableSharedFlow<T>.tryEmitAll(collection: Collection<T>) {
        collection.forEach { tryEmit(value = it) }
    }
}

fun createEngine(rules: Rules, state: GameState): GameEngine {
    val registry = CommandHandlerFactoryRegistry().apply {
        // @formatter:off
        add(AttackUnitCommand::class) { _, context, state -> AttackUnitCommandHandler(context, state) }
        add(GreetingCommand::class) { _, _, _ -> GreetingCommandHandler() }
        add(MoveUnitCommand::class) { _, context, state -> MoveUnitCommandHandler(context, state) }
        add(RecruitUnitCommand::class, ::RecruitUnitCommandHandler)
        add(ConstructBuildingCommand::class, ::ConstructBuildingCommandHandler)
        add(FoundCityCommand::class, ::FoundCityCommandHandler)
        // @formatter:on
    }
    return Engine(rules, state, registry)
}
