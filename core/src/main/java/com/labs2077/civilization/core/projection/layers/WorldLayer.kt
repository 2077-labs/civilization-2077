package com.labs2077.civilization.core.projection.layers

import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.projection.projection.WorldProjection
import com.labs2077.civilization.core.projection.views.WorldTileView

interface WorldLayer<out T : WorldTileView> {

    val view: HexagonGrid<out T?>

    fun update(projection: WorldProjection, visibility: Set<Hexagon>) = Unit
}
