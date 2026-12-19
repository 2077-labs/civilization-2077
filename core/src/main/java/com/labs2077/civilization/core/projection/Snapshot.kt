package com.labs2077.civilization.core.projection

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.projection.views.StateView

data class Snapshot(
    val state: StateView,
    val events: List<Event>,
)
