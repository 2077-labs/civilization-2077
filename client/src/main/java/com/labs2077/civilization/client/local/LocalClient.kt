package com.labs2077.civilization.client.local

import com.labs2077.civilization.core.api.Client
import com.labs2077.civilization.core.api.Command
import com.labs2077.civilization.core.api.Engine
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.Snapshot
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.values.id.PlayerId
import com.labs2077.civilization.core.views.StateView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class LocalClient(
    override val playerId: PlayerId,
    private val engine: Engine,
    scope: CoroutineScope,
) : Client {

    private val _updates = MutableSharedFlow<Snapshot>(
        replay = 1, extraBufferCapacity = 1024, onBufferOverflow = BufferOverflow.SUSPEND,
    )

    override val civilizationId: CivilizationId

    override val state2 = engine.state2

    override val state: StateView get() = _updates.replayCache.last().state
    override val updates: SharedFlow<Snapshot> = _updates.asSharedFlow()

    init {
        val (civilizationId, subscription) = engine.subscribe(playerId)

        this.civilizationId = civilizationId

        scope.launch {
            subscription.collect { snapshot ->
                _updates.tryEmit(snapshot)
            }
        }
    }

    override fun dispatch(command: Command): Result<List<Event>, Error> {
        return engine.dispatch(civilizationId, command)
    }
}
