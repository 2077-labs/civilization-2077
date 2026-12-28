package com.labs2077.civilization.engine.projection

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.Snapshot
import com.labs2077.civilization.core.models.Civilization
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.views.WorldTileView
import com.labs2077.civilization.core.views.toView
import com.labs2077.civilization.engine.projection.vision.EventFilter
import com.labs2077.civilization.engine.projection.vision.Vision
import com.labs2077.civilization.engine.projection.vision.WorldLayer
import com.labs2077.civilization.engine.projection.world.CompositeWorldLayer
import com.labs2077.civilization.engine.projection.world.ExploredWorldLayer
import com.labs2077.civilization.engine.projection.world.UnexploredWorldLayer
import com.labs2077.civilization.engine.projection.world.VisibleWorldLayer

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
