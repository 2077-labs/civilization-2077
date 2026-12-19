package com.labs2077.civilization.core.projection.layers

import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.projection.WorldLayer
import com.labs2077.civilization.core.projection.views.WorldTileView

class UnexploredWorldLayer(width: Int, height: Int) : WorldLayer<WorldTileView.Unexplored> {

    override val view: HexagonGrid<WorldTileView.Unexplored> =
        HexagonGrid.create(width, height) { position -> WorldTileView.Unexplored(position) }
}
