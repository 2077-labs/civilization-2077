package com.labs2077.civilization.core.api

import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.projection.PlayerView
import com.labs2077.civilization.core.projection.StateSnapshot
import kotlinx.coroutines.flow.SharedFlow

interface Client {

    @Deprecated(
        "state2 exposes game internals, which should not be accessed from the outside.",
        replaceWith = ReplaceWith("state"),
    )
    val state2: GameState

    val state: PlayerView
    val updates: SharedFlow<StateSnapshot>

    fun dispatch(command: Command): Result<Unit, Error>
}
