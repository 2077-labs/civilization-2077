package com.labs2077.civilization.engine

import com.labs2077.civilization.core.api.Command
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.AttackUnitCommand
import com.labs2077.civilization.core.api.commands.ConstructBuildingCommand
import com.labs2077.civilization.core.api.commands.FoundCityCommand
import com.labs2077.civilization.core.api.commands.MoveUnitCommand
import com.labs2077.civilization.core.api.commands.RecruitUnitCommand
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.models.PlayerId
import com.labs2077.civilization.core.projection.CivilizationFeed
import com.labs2077.civilization.core.projection.CivilizationFog
import com.labs2077.civilization.core.projection.Snapshot
import com.labs2077.civilization.core.projection.layers.CompositeWorldLayer
import com.labs2077.civilization.core.projection.layers.ExploredWorldLayer
import com.labs2077.civilization.core.projection.layers.UnexploredWorldLayer
import com.labs2077.civilization.core.projection.layers.VisibleWorldLayer
import com.labs2077.civilization.core.projection.projection.WorldTileProjection
import com.labs2077.civilization.core.projection.projection.toProjection
import com.labs2077.civilization.engine.dispatch.CommandHandlerFactoryRegistry
import com.labs2077.civilization.engine.handlers.AttackUnitCommandHandler
import com.labs2077.civilization.engine.handlers.ConstructBuildingCommandHandler
import com.labs2077.civilization.engine.handlers.FoundCityCommandHandler
import com.labs2077.civilization.engine.handlers.MoveUnitCommandHandler
import com.labs2077.civilization.engine.handlers.RecruitUnitCommandHandler
import kotlinx.coroutines.flow.Flow
import com.labs2077.civilization.core.api.Engine as GameEngine

internal class Engine(
    private val rules: Rules,
    private val state: GameState,
    private val registry: CommandHandlerFactoryRegistry,
) : GameEngine {

    // Pole wykorzystywane jest w poprzednim systemie, w którym nie istniała mgła wojny.
    override val state2 = state

    private val fog: Map<CivilizationId, CivilizationFog> = state.civilizations.associate {
        it.id to createCivilizationFog(it.id)
    }

    private fun createCivilizationFog(id: CivilizationId): CivilizationFog {
        val (width, height) = with(state.map.tiles) { width to height }

        return CivilizationFog(
            viewer = id,
            world = CompositeWorldLayer(
                VisibleWorldLayer(width, height, viewer = id),
                ExploredWorldLayer(width, height),
                UnexploredWorldLayer(width, height),
            ),
        )
    }

    private val feeds: Map<CivilizationId, CivilizationFeed> = //
        fog.keys.associateWith { CivilizationFeed() }

    override fun subscribe(playerId: PlayerId): Pair<CivilizationId, Flow<Snapshot>> {
        val civilization = state.civilizations.firstOrNull {
            it.player.id == playerId
        }
        requireNotNull(civilization) {
            "Gracz nie posiada żadnych cywilizacji."
        }
        val feed = requireNotNull(feeds[civilization.id]) {
            "Cywilizacja nie posiada skrzynki odbiorczej: ${civilization.id.value}."
        }
        return civilization.id to feed.updates
    }

    @Suppress("MoveVariableDeclarationIntoWhen")
    override fun dispatch(civilizationId: CivilizationId, command: Command): Result<Unit, Error> {
        val result = execute(civilizationId, command)

        val events = when (result) {
            is Result.Error -> return result
            is Result.Success -> result.value
        }

        val projection = state.toProjection()

        publish(projection, events)

        return Result.Success(Unit)
    }

    private fun execute(
        civilizationId: CivilizationId, command: Command,
    ): Result<List<Event>, Error> {
        val factory = requireNotNull(registry.get(command::class)) {
            "Nie odnaleziono procedury obsługującej polecenie: ${command::class.simpleName}."
        }

        val context = createContext(civilizationId)
        val handler = factory.create(rules, context, state)

        return handler.handle(command)
    }

    private fun publish(projection: HexagonGrid<WorldTileProjection>, events: List<Event>) {
        for ((civilizationId, fog) in fog) {
            val snapshot = fog.apply(state, projection, events)
            feeds[civilizationId]?.publish(snapshot)
        }
    }

    private fun createContext(civilizationId: CivilizationId): Context {
        val civilization = state.civilizations.firstOrNull {
            it.id == civilizationId
        }
        requireNotNull(civilization) {
            "Nie odnaleziono cywilizacji: ${civilizationId.value}."
        }
        return Context(civilization.player, civilization)
    }
}

fun createEngine(rules: Rules, state: GameState): GameEngine {
    val registry = CommandHandlerFactoryRegistry().apply {
        // @formatter:off
        add(AttackUnitCommand::class) { _, context, state -> AttackUnitCommandHandler(context, state) }
        add(MoveUnitCommand::class) { _, context, state -> MoveUnitCommandHandler(context, state) }
        add(RecruitUnitCommand::class, ::RecruitUnitCommandHandler)
        add(ConstructBuildingCommand::class, ::ConstructBuildingCommandHandler)
        add(FoundCityCommand::class, ::FoundCityCommandHandler)
        // @formatter:on
    }
    return Engine(rules, state, registry)
}
