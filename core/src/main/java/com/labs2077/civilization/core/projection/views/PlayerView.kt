package com.labs2077.civilization.core.projection.views

import com.labs2077.civilization.core.models.Player
import com.labs2077.civilization.core.models.PlayerId

data class PlayerView(
    val id: PlayerId,
)

fun Player.toView() = PlayerView(
    id = id,
)
