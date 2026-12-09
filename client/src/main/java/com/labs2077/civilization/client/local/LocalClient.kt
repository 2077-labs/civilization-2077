package com.labs2077.civilization.client.local

import com.labs2077.civilization.core.api.Client
import com.labs2077.civilization.core.api.Command
import com.labs2077.civilization.core.api.Engine
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.Player
import com.labs2077.civilization.core.projection.PlayerView
import com.labs2077.civilization.core.projection.StateSnapshot
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class LocalClient(val player: Player, private val engine: Engine) : Client {

    override lateinit var state2: GameState

    private val _updates = MutableSharedFlow<StateSnapshot>(
        replay = 1, extraBufferCapacity = 1024, onBufferOverflow = BufferOverflow.SUSPEND,
    )

    override val state: PlayerView get() = _updates.replayCache.last().state
    override val updates: SharedFlow<StateSnapshot> = _updates.asSharedFlow()

    override fun dispatch(command: Command): Result<Unit, Error> {
        return engine.dispatch(player.id, command)
    }
}
