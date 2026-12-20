package com.labs2077.civilization.engine.projection.vision

import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.views.WorldTileView
import com.labs2077.civilization.engine.projection.WorldTileProjection

interface WorldLayer<out T : WorldTileView> {

    val view: HexagonGrid<out T?>

    fun update(projection: HexagonGrid<WorldTileProjection>, vision: Vision.Delta) = Unit
}
