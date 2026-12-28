package com.labs2077.civilization.core.api

import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.values.id.PlayerId
import com.labs2077.civilization.core.views.StateView
import kotlinx.coroutines.flow.SharedFlow

interface Client {

    val playerId: PlayerId
    val civilizationId: CivilizationId

    @Deprecated(
        "state2 exposes game internals, which should not be accessed from the outside.",
        replaceWith = ReplaceWith("state"),
    )
    val state2: GameState

    val state: StateView
    val updates: SharedFlow<Snapshot>

    // TODO: Wynikiem powinno być Result<Unit, Error> - zdarzenia bierzemy z [Client.updates].
    //       Po poprawieniu metody [GameScreen.performAttack] należy to zmienić.
    fun dispatch(command: Command): Result<List<Event>, Error>
}
