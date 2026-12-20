package com.labs2077.civilization.engine.projection

import com.labs2077.civilization.core.api.Snapshot
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class Feed {

    private val _updates = MutableSharedFlow<Snapshot>(
        replay = 1, extraBufferCapacity = 256, onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val updates: SharedFlow<Snapshot> = _updates.asSharedFlow()

    fun publish(snapshot: Snapshot) {
        _updates.tryEmit(snapshot)
    }
}
