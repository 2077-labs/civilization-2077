package com.labs2077.civilization.core.views

import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.values.id.CityId
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.values.id.PlayerId
import com.labs2077.civilization.core.values.id.UnitId

private typealias WorldView = HexagonGrid<WorldTileView>

data class StateView(
    val players: Map<PlayerId, PlayerView>,
    val civilizations: Map<CivilizationId, CivilizationView>,

    val turn: TurnView,
    // TODO: Weather.

    val world: WorldView,

    val cities: Map<CityId, CityView>,
    val units: Map<UnitId, UnitView>,
)

fun GameState.toView(
    viewer: CivilizationId,
    world: WorldView,
) = StateView(
    players = players.associate { player ->
        player.id to player.toView()
    },
    civilizations = civilizations.associate { civilization ->
        civilization.id to civilization.toView(viewer)
    },
    turn = turn.toView(),
    world = world,
    cities = world.getAllCities().associateBy { city -> city.id },
    units = world.getAllUnits().associateBy { unit -> unit.id },
)

private fun WorldView.getAllCities(): List<CityView> = mapNotNull { tile ->
    when (tile) {
        is WorldTileView.Explored -> tile.city
        is WorldTileView.Visible -> tile.city
        else -> null
    }
}

private fun WorldView.getAllUnits(): List<UnitView> = mapNotNull { tile ->
    if (tile is WorldTileView.Visible) tile.unit else null
}
