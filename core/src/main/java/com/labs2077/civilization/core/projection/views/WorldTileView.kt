package com.labs2077.civilization.core.projection.views

import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.Terrain

sealed interface WorldTileView {
    data class Unexplored(
        val position: Hexagon
    ) : WorldTileView

    data class Explored(
        val position: Hexagon,
        val terrain: Terrain,
        val owner: CivilizationId? = null,
        val city: CityView? = null,
    ) : WorldTileView

    data class Visible(
        val position: Hexagon,
        val terrain: Terrain,
        val owner: CivilizationId? = null,
        val city: CityView? = null,
        val unit: UnitView? = null,
    ) : WorldTileView
}
