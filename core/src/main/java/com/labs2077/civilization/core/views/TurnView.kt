package com.labs2077.civilization.core.views

import com.labs2077.civilization.core.models.Turn
import com.labs2077.civilization.core.values.id.CivilizationId

data class TurnView(val round: Int, val turn: Int, val current: CivilizationId)

fun Turn.toView() = TurnView(
    round = round,
    turn = turn,
    current = civilization.id,
)
