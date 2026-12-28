package com.labs2077.civilization.engine.projection.world

import com.labs2077.civilization.core.models.City
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.core.models.emptyHexagonGrid
import com.labs2077.civilization.core.models.emptyMutableHexagonGrid
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.views.CityView
import com.labs2077.civilization.core.views.UnitView
import com.labs2077.civilization.core.views.WorldTileView
import com.labs2077.civilization.core.views.toDetailedView
import com.labs2077.civilization.core.views.toSimpleView
import com.labs2077.civilization.engine.projection.WorldTileProjection
import com.labs2077.civilization.engine.projection.vision.Vision
import com.labs2077.civilization.engine.projection.vision.WorldLayer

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
