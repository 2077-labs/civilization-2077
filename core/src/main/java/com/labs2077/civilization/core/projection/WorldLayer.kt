package com.labs2077.civilization.core.projection

import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.projection.projection.ProjectedWorldTile
import com.labs2077.civilization.core.projection.views.WorldTileView

interface WorldLayer<out T : WorldTileView> {

    val view: HexagonGrid<out T?>

    fun update(projection: HexagonGrid<ProjectedWorldTile>, visibility: Set<Hexagon>) = Unit
}
