package com.labs2077.civilization.core.projection

import com.labs2077.civilization.core.api.Event

data class Snapshot(
    val state: StateView,
    val events: List<Event>,
)
