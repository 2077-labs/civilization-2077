package com.labs2077.civilization.core.api.events

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.models.CityId
import com.labs2077.civilization.core.models.Hexagon

data class CityFoundedEvent(val cityId: CityId, val position: Hexagon) : Event
