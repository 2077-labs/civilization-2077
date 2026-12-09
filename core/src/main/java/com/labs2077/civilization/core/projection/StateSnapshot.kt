package com.labs2077.civilization.core.projection

import com.labs2077.civilization.core.api.Event

class StateSnapshot(
    val state: PlayerView,
    val events: List<Event>,
)
