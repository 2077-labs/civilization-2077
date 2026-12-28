package com.labs2077.civilization.core.views

import com.labs2077.civilization.core.models.Civilization
import com.labs2077.civilization.core.models.CivilizationResources
import com.labs2077.civilization.core.values.Color
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.values.id.PlayerId

interface CivilizationView {
    val id: CivilizationId
    val playerId: PlayerId
    val color: Color
}

fun Civilization.toView(viewer: CivilizationId): CivilizationView {
    return if (id == viewer) {
        toDetailedView()
    } else {
        toSimpleView()
    }
}

data class SimpleCivilizationView(
    override val id: CivilizationId,
    override val playerId: PlayerId,
    override val color: Color,
) : CivilizationView

fun Civilization.toSimpleView() = SimpleCivilizationView(
    id = id,
    playerId = player.id,
    color = color,
)

data class DetailedCivilizationView(
    override val id: CivilizationId,
    override val playerId: PlayerId,
    override val color: Color,
    val resources: CivilizationResources,
) : CivilizationView

fun Civilization.toDetailedView() = DetailedCivilizationView(
    id = id,
    playerId = player.id,
    color = color,
    resources = resources,
)
