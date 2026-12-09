package com.labs2077.civilization.engine

import com.labs2077.civilization.core.api.Command
import com.labs2077.civilization.core.api.commands.AttackUnitCommand
import com.labs2077.civilization.core.api.commands.ConstructBuildingCommand
import com.labs2077.civilization.core.api.commands.GreetingCommand
import com.labs2077.civilization.core.api.commands.MoveUnitCommand
import com.labs2077.civilization.core.api.commands.RecruitUnitCommand
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.PlayerId
import com.labs2077.civilization.core.projection.Snapshot
import com.labs2077.civilization.engine.dispatch.CommandHandlerFactoryRegistry
import com.labs2077.civilization.engine.handlers.AttackUnitCommandHandler
import com.labs2077.civilization.engine.handlers.ConstructBuildingCommandHandler
import com.labs2077.civilization.engine.handlers.GreetingCommandHandler
import com.labs2077.civilization.engine.handlers.MoveUnitCommandHandler
import com.labs2077.civilization.engine.handlers.RecruitUnitCommandHandler
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import com.labs2077.civilization.core.api.Engine as GameEngine

internal class Engine(
    private val rules: Rules,
    private val state: GameState,
    private val registry: CommandHandlerFactoryRegistry,
) : GameEngine {

    override val state2 = state

    private val subscriptions = mutableListOf<Pair<PlayerId, MutableSharedFlow<Snapshot>>>()

    override fun subscribe(playerId: PlayerId): Flow<Snapshot> {
        val flow = MutableSharedFlow<Snapshot>(
            replay = 1, extraBufferCapacity = 256, onBufferOverflow = BufferOverflow.SUSPEND,
        )
        val entry = playerId to flow

        return flow.onStart { subscriptions.add(entry) }
            .onCompletion { subscriptions.remove(entry) }
    }

    override fun dispatch(playerId: PlayerId, command: Command): Result<Unit, Error> {
        val factory = requireNotNull(registry.get(command::class)) {
            "Nie odnaleziono procedury obsługującej polecenie: ${command::class.simpleName}."
        }

        val context = createContext(playerId)
        val handler = factory.create(rules, context, state2)

        val result = handler.handle(command)

        // TODO: Emit results

        return Result.Success(Unit)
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
}

fun createEngine(rules: Rules, state: GameState): GameEngine {
    val registry = CommandHandlerFactoryRegistry().apply {
        // @formatter:off
        add(AttackUnitCommand::class) { _, context, state -> AttackUnitCommandHandler(context, state) }
        add(GreetingCommand::class) { _, _, _ -> GreetingCommandHandler() }
        add(MoveUnitCommand::class) { _, context, state -> MoveUnitCommandHandler(context, state) }
        add(RecruitUnitCommand::class, ::RecruitUnitCommandHandler)
        add(ConstructBuildingCommand::class, ::ConstructBuildingCommandHandler)
        // @formatter:on
    }
    return Engine(rules, state, registry)
}
