package com.labs2077.civilization.core.api.events

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.models.BuildingId
import com.labs2077.civilization.core.models.CityId

data class BuildingConstructedEvent(val buildingId: BuildingId, val cityId: CityId) : Event
