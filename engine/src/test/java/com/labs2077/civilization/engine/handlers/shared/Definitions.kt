package com.labs2077.civilization.engine.handlers.shared

import com.labs2077.civilization.core.models.BuildingDefinition
import com.labs2077.civilization.core.models.BuildingRuleset
import com.labs2077.civilization.core.models.CityLevelDefinition
import com.labs2077.civilization.core.models.CityLevelRuleset
import com.labs2077.civilization.core.models.Civilization
import com.labs2077.civilization.core.models.Player
import com.labs2077.civilization.core.models.Resources
import com.labs2077.civilization.core.models.TerrainDefinition
import com.labs2077.civilization.core.models.TerrainProduction
import com.labs2077.civilization.core.models.TerrainRuleset
import com.labs2077.civilization.core.models.UnitDefinition
import com.labs2077.civilization.core.models.UnitRuleset
import com.labs2077.civilization.core.values.Color
import com.labs2077.civilization.core.values.id.BuildingDefinitionId
import com.labs2077.civilization.core.values.id.CityLevelDefinitionId
import com.labs2077.civilization.core.values.id.TerrainDefinitionId
import com.labs2077.civilization.core.values.id.UnitDefinitionId
import com.labs2077.civilization.engine.Context
import com.labs2077.civilization.engine.Rules

internal object Definitions {
    val building = BuildingDefinition(
        id = BuildingDefinitionId("dummy-building"),
        displayName = "Dummy Building",
        cost = Resources(),
    )

    val level = CityLevelDefinition(
        id = CityLevelDefinitionId("dummy-level"),
        level = 1,
        centerProduction = Resources(),
        maximumCityRadius = 1,
        maximumTerritorySize = 6,
    )

    val terrain = TerrainDefinition(
        id = TerrainDefinitionId("dummy-terrain"),
        displayName = "Dummy Terrain",
        passable = true,
        movementCost = 1,
        production = TerrainProduction.Fixed(
            resources = Resources(),
        ),
    )

    val unit = UnitDefinition(
        id = UnitDefinitionId(value = "dummy-unit"),
        displayName = "Dummy Unit",
        attack = 1,
        defense = 1,
        health = 1,
        movement = 1,
        vision = 1,
        cost = Resources(),
    )
}

internal fun createRules(
    buildings: List<BuildingDefinition> = emptyList(),
    levels: List<CityLevelDefinition> = emptyList(),
    terrains: List<TerrainDefinition> = emptyList(),
    units: List<UnitDefinition> = emptyList(),
) = Rules(
    buildingRuleset = BuildingRuleset(buildings + Definitions.building),
    cityLevelRuleset = CityLevelRuleset(levels + Definitions.level),
    terrainRuleset = TerrainRuleset(terrains + Definitions.terrain),
    unitRuleset = UnitRuleset(units + Definitions.unit),
)

internal fun createCivilization() = Civilization(
    player = Player(),
    color = Color(0x0),
)

internal fun createContext(civilization: Civilization) = Context(
    player = civilization.player,
    civilization = civilization,
)
