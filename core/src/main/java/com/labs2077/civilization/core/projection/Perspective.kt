package com.labs2077.civilization.core.projection

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.models.Civilization
import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.projection.layers.CompositeWorldLayer
import com.labs2077.civilization.core.projection.layers.ExploredWorldLayer
import com.labs2077.civilization.core.projection.layers.UnexploredWorldLayer
import com.labs2077.civilization.core.projection.layers.VisibleWorldLayer
import com.labs2077.civilization.core.projection.projection.WorldTileProjection
import com.labs2077.civilization.core.projection.views.WorldTileView
import com.labs2077.civilization.core.projection.views.toView

class Perspective(
    private val viewer: CivilizationId,
    private val world: WorldLayer<WorldTileView>,
) {
    private val vision: Vision = Vision()
    private val filter: EventFilter = EventFilter(viewer)

    constructor(viewer: CivilizationId, width: Int, height: Int) : this(
        viewer = viewer,
        world = CompositeWorldLayer(
            VisibleWorldLayer(width, height, viewer = viewer),
            ExploredWorldLayer(width, height),
            UnexploredWorldLayer(width, height),
        ),
    )

    fun observe(
        state: GameState, projection: HexagonGrid<WorldTileProjection>, events: List<Event>,
    ): Snapshot {
        val civilization = state.getViewerCivilization()

        val visibility = civilization.getVisibleArea() //
            .filterTo(mutableSetOf()) { it in world.view }
        val delta = vision.advance(next = visibility)

        world.update(projection, vision = delta)

        @Suppress("UNCHECKED_CAST")
        val world = world.view as HexagonGrid<WorldTileView>

        val state = state.toView(viewer, world)
        val events = filter.filter(events, vision = delta)

        return Snapshot(state, events)
    }

    private fun GameState.getViewerCivilization(): Civilization {
        return civilizations.first { it.id == viewer }
    }
}
