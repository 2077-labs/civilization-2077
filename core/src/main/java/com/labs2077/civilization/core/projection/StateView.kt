package com.labs2077.civilization.core.projection

import com.labs2077.civilization.core.models.CityId
import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.PlayerId
import com.labs2077.civilization.core.models.UnitId
import com.labs2077.civilization.core.projection.views.CityView
import com.labs2077.civilization.core.projection.views.CivilizationView
import com.labs2077.civilization.core.projection.views.PlayerView
import com.labs2077.civilization.core.projection.views.UnitView

data class StateView(
    val players: Map<PlayerId, PlayerView>,
    val civilizations: Map<CivilizationId, CivilizationView>,
    val cities: Map<CityId, CityView>,
    val units: Map<UnitId, UnitView>,
)
