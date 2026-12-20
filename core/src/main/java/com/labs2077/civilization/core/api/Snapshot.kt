package com.labs2077.civilization.core.api

import com.labs2077.civilization.core.views.StateView

data class Snapshot(
    val state: StateView,
    val events: List<Event>,
)
