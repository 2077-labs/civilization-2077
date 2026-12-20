package com.labs2077.civilization.engine.projection.world

import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.views.WorldTileView
import com.labs2077.civilization.engine.projection.vision.WorldLayer

class UnexploredWorldLayer(width: Int, height: Int) : WorldLayer<WorldTileView.Unexplored> {

    override val view: HexagonGrid<WorldTileView.Unexplored> =
        HexagonGrid.create(width, height) { position -> WorldTileView.Unexplored(position) }
}
