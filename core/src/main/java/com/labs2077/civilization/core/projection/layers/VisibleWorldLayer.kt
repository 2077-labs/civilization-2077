package com.labs2077.civilization.core.projection.layers

import com.labs2077.civilization.core.models.City
import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.core.models.emptyHexagonGrid
import com.labs2077.civilization.core.models.emptyMutableHexagonGrid
import com.labs2077.civilization.core.projection.Vision
import com.labs2077.civilization.core.projection.WorldLayer
import com.labs2077.civilization.core.projection.projection.WorldTileProjection
import com.labs2077.civilization.core.projection.views.CityView
import com.labs2077.civilization.core.projection.views.UnitView
import com.labs2077.civilization.core.projection.views.WorldTileView
import com.labs2077.civilization.core.projection.views.toDetailedView
import com.labs2077.civilization.core.projection.views.toSimpleView

class VisibleWorldLayer(width: Int, height: Int, private val viewer: CivilizationId) :
    WorldLayer<WorldTileView.Visible> {

    override var view: HexagonGrid<WorldTileView.Visible?> = emptyHexagonGrid(width, height)
        private set

    override fun update(projection: HexagonGrid<WorldTileProjection>, vision: Vision.Delta) {
        val view = with(projection) {
            emptyMutableHexagonGrid<WorldTileView.Visible?>(width, height)
        }
        for (position in vision.after) {
            view[position] = projection[position].toView()
        }
        this.view = view.toHexagonGrid()
    }

    private fun WorldTileProjection.toView() = WorldTileView.Visible(
        position = position,
        terrain = terrain,
        owner = owner,
        city = city?.toView(),
        unit = unit?.toView()
    )

    private fun City.toView(): CityView {
        if (this.civilization.id == viewer) {
            return toDetailedView()
        }
        return toSimpleView()
    }

    private fun Unit.toView(): UnitView {
        if (this.civilization.id == viewer) {
            return toDetailedView()
        }
        return toSimpleView()
    }
}
