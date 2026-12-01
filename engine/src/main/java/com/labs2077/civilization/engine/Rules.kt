package com.labs2077.civilization.engine

import com.labs2077.civilization.core.models.BuildingRuleset
import com.labs2077.civilization.core.models.CityLevelRuleset
import com.labs2077.civilization.core.models.TerrainRuleset
import com.labs2077.civilization.core.models.UnitRuleset

data class Rules(
    val buildingRuleset: BuildingRuleset,
    val cityLevelRuleset: CityLevelRuleset,
    val unitRuleset: UnitRuleset,
    val terrainRuleset: TerrainRuleset,
)
