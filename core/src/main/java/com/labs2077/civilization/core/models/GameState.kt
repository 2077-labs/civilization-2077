package com.labs2077.civilization.core.models

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.events.turns.TurnEndedEvent
import com.labs2077.civilization.core.api.events.turns.TurnStartedEvent

class GameState(
    map: TerrainMap,
    players: List<Player> = emptyList(),
    civilizations: List<Civilization> = emptyList(),
    val turn: Turn = Turn(civilizations),
) {
    private val _map = map
    private val _players = mutableMapOf<PlayerId, Player>()
    private val _civilizations = mutableMapOf<CivilizationId, Civilization>()

    init {
        // TODO: Test if all entities fit on the map.
        players.forEach(::add)
        civilizations.forEach(::add)
    }

    val map: TerrainMap get() = _map
    val players: List<Player> get() = _players.values.toList()
    val civilizations: List<Civilization> get() = _civilizations.values.toList()

    fun add(player: Player) {
        require(player.id !in _players) {
            "Gracz już istnieje: ${player.id}."
        }
        _players[player.id] = player
    }

    fun add(civilization: Civilization) {
        require(civilization.player.id in _players) {
            "Gracz nie istnieje: ${civilization.player.id}."
        }
        require(civilization.id !in _civilizations) {
            "Cywilizacja już istnieje: ${civilization.id}."
        }
        _civilizations[civilization.id] = civilization
    }

    fun nextTurn() = buildList {
        addAll(endCurrentCivilizationTurn())
        addAll(beginCurrentCivilizationTurn())
    }

    private fun endCurrentCivilizationTurn(): List<Event> {
        val civilization = turn.civilization

        // TODO:

        return listOf(
            // ...
            TurnEndedEvent(turn.round, civilization.id),
        )
    }

    private fun beginCurrentCivilizationTurn(): List<Event> {
        val civilization = turn.civilization

        // TODO:

        return listOf(
            TurnStartedEvent(turn.round, civilization.id),
            // ...
        )
    }
}

fun GameState.getAllCities(): List<City> = buildList {
    civilizations.forEach { civilization ->
        addAll(civilization.cities)
    }
}

fun GameState.findCityById(cityId: CityId): City? {
    return civilizations.firstNotNullOfOrNull { civilization ->
        civilization.cities.firstOrNull { it.id == cityId }
    }
}

fun GameState.getAllUnits(): List<Unit> = buildList {
    civilizations.forEach { civilization ->
        addAll(civilization.units)
    }
}

fun GameState.findUnitById(unitId: UnitId): Unit? {
    return civilizations.firstNotNullOfOrNull { civilization ->
        civilization.units.firstOrNull { it.id == unitId }
    }
}

fun GameState.findUnitsByPosition(position: Hexagon): List<Unit> {
    val result = mutableListOf<Unit>()
    civilizations.forEach { civilization ->
        civilization.units.filterTo(result) { it.position == position }
    }
    return result
}
