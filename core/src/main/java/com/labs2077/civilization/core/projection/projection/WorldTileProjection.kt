package com.labs2077.civilization.core.projection.projection

import com.labs2077.civilization.core.models.City
import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.Terrain
import com.labs2077.civilization.core.models.Unit

data class WorldTileProjection(
    val position: Hexagon,
    val terrain: Terrain,
    val owner: CivilizationId? = null,
    val city: City? = null,
    val unit: Unit? = null,
)
