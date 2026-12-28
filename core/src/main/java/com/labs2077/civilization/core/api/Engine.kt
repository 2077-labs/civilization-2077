package com.labs2077.civilization.core.api

import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.values.id.PlayerId
import kotlinx.coroutines.flow.Flow

interface Engine {

    @Deprecated(
        message = "state2 exposes game internals, which should not be accessed from the outside.",
    )
    val state2: GameState

    fun subscribe(playerId: PlayerId): Pair<CivilizationId, Flow<Snapshot>>

    // TODO: Wynikiem powinno być Result<Unit, Error> - zdarzenia bierzemy z [Client.updates].
    //       Po poprawieniu metody [GameScreen.performAttack] należy to zmienić.
    fun dispatch(civilizationId: CivilizationId, command: Command): Result<List<Event>, Error>
}
