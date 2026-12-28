package com.labs2077.civilization.engine

import com.labs2077.civilization.core.api.Command
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.Snapshot
import com.labs2077.civilization.core.api.commands.AttackUnitCommand
import com.labs2077.civilization.core.api.commands.ConstructBuildingCommand
import com.labs2077.civilization.core.api.commands.DisbandUnitCommand
import com.labs2077.civilization.core.api.commands.EndTurnCommand
import com.labs2077.civilization.core.api.commands.FoundCityCommand
import com.labs2077.civilization.core.api.commands.MoveUnitCommand
import com.labs2077.civilization.core.api.commands.RecruitUnitCommand
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.common.getOrElse
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.values.id.PlayerId
import com.labs2077.civilization.engine.dispatch.CommandHandlerFactoryRegistry
import com.labs2077.civilization.engine.future.Systems
import com.labs2077.civilization.engine.future.systems.turn.TurnSystem
import com.labs2077.civilization.engine.handlers.AttackUnitCommandHandler
import com.labs2077.civilization.engine.handlers.ConstructBuildingCommandHandler
import com.labs2077.civilization.engine.handlers.DisbandUnitCommandHandler
import com.labs2077.civilization.engine.handlers.EndTurnCommandHandler
import com.labs2077.civilization.engine.handlers.FoundCityCommandHandler
import com.labs2077.civilization.engine.handlers.MoveUnitCommandHandler
import com.labs2077.civilization.engine.handlers.RecruitUnitCommandHandler
import com.labs2077.civilization.engine.projection.Feed
import com.labs2077.civilization.engine.projection.Perspective
import com.labs2077.civilization.engine.projection.WorldTileProjection
import com.labs2077.civilization.engine.projection.toProjection
import kotlinx.coroutines.flow.Flow
import com.labs2077.civilization.core.api.Engine as GameEngine

internal class Engine(
    private val state: GameState,
    private val registry: CommandHandlerFactoryRegistry,
) : GameEngine {

    // Pole wykorzystywane jest w poprzednim systemie, w którym nie istniała mgła wojny.
    override val state2 = state

    private val perspectives: Map<CivilizationId, Perspective> = state.civilizations.associate {
        val perspective = with(state.map.tiles) {
            Perspective(it.id, width, height)
        }
        it.id to perspective
    }

    private val feeds: Map<CivilizationId, Feed> = //
        perspectives.keys.associateWith { Feed() }

    init {
        publish(state.toProjection(), events = emptyList())
    }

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

    override fun dispatch(
        civilizationId: CivilizationId, command: Command,
    ): Result<List<Event>, Error> {
        val events = execute(civilizationId, command) //
            .getOrElse { error -> return error }

        val projection = state.toProjection()

        publish(projection, events)

        return Result.Success(events)
    }

    private fun execute(
        civilizationId: CivilizationId, command: Command,
    ): Result<List<Event>, Error> {
        val factory = requireNotNull(registry.get(command::class)) {
            "Nie odnaleziono procedury obsługującej polecenie: ${command::class.simpleName}."
        }

        val context = createContext(civilizationId)
        val handler = factory.create(context, state)

        return handler.handle(command)
    }

    private fun publish(projection: HexagonGrid<WorldTileProjection>, events: List<Event>) {
        for ((civilizationId, perspective) in perspectives) {
            val snapshot = perspective.observe(state, projection, events)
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
    val systems = Systems(
        turn = TurnSystem(rules, state),
    )
    val registry = CommandHandlerFactoryRegistry().apply {
        // @formatter:off
        add(AttackUnitCommand::class, ::AttackUnitCommandHandler)
        add(ConstructBuildingCommand::class ) { context, state -> ConstructBuildingCommandHandler(rules, context, state) }
        add(DisbandUnitCommand::class) { context, state -> DisbandUnitCommandHandler(context, state) }
        add(EndTurnCommand::class) { context, state -> EndTurnCommandHandler(systems, context, state) }
        add(FoundCityCommand::class ) { context, state -> FoundCityCommandHandler(rules, context, state) }
        add(MoveUnitCommand::class, ::MoveUnitCommandHandler)
        add(RecruitUnitCommand::class ) { context, state -> RecruitUnitCommandHandler(rules, context, state) }
        // @formatter:on
    }
    return Engine(state, registry)
}
