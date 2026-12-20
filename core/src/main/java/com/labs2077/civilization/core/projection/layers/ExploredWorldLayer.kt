package com.labs2077.civilization.core.projection.layers

import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.models.MutableHexagonGrid
import com.labs2077.civilization.core.models.emptyHexagonGrid
import com.labs2077.civilization.core.projection.Vision
import com.labs2077.civilization.core.projection.WorldLayer
import com.labs2077.civilization.core.projection.projection.WorldTileProjection
import com.labs2077.civilization.core.projection.views.WorldTileView
import com.labs2077.civilization.core.projection.views.toExploredView

class ExploredWorldLayer(initial: HexagonGrid<WorldTileView.Explored?>) :
    WorldLayer<WorldTileView.Explored> {

    constructor(width: Int, height: Int) : this(initial = emptyHexagonGrid(width, height))

    private val _view: MutableHexagonGrid<WorldTileView.Explored?> = //
        initial.toMutableHexagonGrid()

    override var view: HexagonGrid<WorldTileView.Explored?> = _view.toHexagonGrid()
        private set

    override fun update(projection: HexagonGrid<WorldTileProjection>, vision: Vision.Delta) {
        for (position in (vision.disappeared + vision.appeared)) {
            _view[position] = projection[position].toView()
        }
        view = _view.toHexagonGrid()
    }

    private fun WorldTileProjection.toView() = WorldTileView.Explored(
        position = position,
        terrain = terrain,
        owner = owner,
        city = city?.toExploredView(),
    )
}
