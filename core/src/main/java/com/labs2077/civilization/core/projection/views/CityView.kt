package com.labs2077.civilization.core.projection.views

import com.labs2077.civilization.core.models.Building
import com.labs2077.civilization.core.models.City
import com.labs2077.civilization.core.models.CityId
import com.labs2077.civilization.core.models.CityLevelDefinition
import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.Hexagon

interface CityView {
    val id: CityId
    val civilizationId: CivilizationId
    val name: String
    val level: CityLevelDefinition
    val position: Hexagon
}

data class ExploredCityView(
    override val id: CityId,
    override val civilizationId: CivilizationId,
    override val name: String,
    override val level: CityLevelDefinition,
    override val position: Hexagon,
) : CityView

fun City.toExploredView() = ExploredCityView(
    id = id,
    civilizationId = civilization.id,
    name = name,
    level = level,
    position = position,
)

data class SimpleCityView(
    override val id: CityId,
    override val civilizationId: CivilizationId,
    override val name: String,
    override val level: CityLevelDefinition,
    override val position: Hexagon,
) : CityView

fun City.toSimpleView() = SimpleCityView(
    id = id,
    civilizationId = civilization.id,
    name = name,
    level = level,
    position = position,
)

data class DetailedCityView(
    override val id: CityId,
    override val civilizationId: CivilizationId,
    override val name: String,
    override val level: CityLevelDefinition,
    override val position: Hexagon,
    val territory: Set<Hexagon>,
    val buildings: List<Building>,
) : CityView

fun City.toDetailedView() = DetailedCityView(
    id = id,
    civilizationId = civilization.id,
    name = name,
    level = level,
    position = position,
    territory = territory,
    buildings = buildings,
)
