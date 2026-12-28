package com.labs2077.civilization.core.models

import com.labs2077.civilization.core.values.id.PlayerId
import kotlin.uuid.Uuid

class Player(
    val id: PlayerId = PlayerId(value = Uuid.random()),
    val isComputer: Boolean = false,
)
