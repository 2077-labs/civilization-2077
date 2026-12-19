package com.labs2077.civilization.core.projection.projection

import com.labs2077.civilization.core.models.City
import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.models.Terrain
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.core.models.getAllCities
import com.labs2077.civilization.core.models.getAllUnits

data class WorldTileProjection(
    val position: Hexagon,
    val terrain: Terrain,
    val owner: CivilizationId? = null,
    val city: City? = null,
    val unit: Unit? = null,
)

fun GameState.toProjection(): HexagonGrid<WorldTileProjection> {
    val terrain = map.tiles

    val owners = getAllOwners()
    val cities = getAllCities().associateBy { it.position }
    val units = getAllUnits().associateBy { it.position }

    return HexagonGrid.create(terrain.width, terrain.height) { position ->
        WorldTileProjection(
            position = position,
            terrain = terrain[position],
            owner = owners[position],
            city = cities[position],
            unit = units[position],
        )
    }
}

private fun GameState.getAllOwners() = buildMap {
    for (civilization in civilizations) {
        for (city in civilization.cities) {
            for (position in city.territory) {
                put(position, civilization.id)
            }
        }
    }
}
