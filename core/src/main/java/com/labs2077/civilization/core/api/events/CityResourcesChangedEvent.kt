package com.labs2077.civilization.core.api.events

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.models.CityId
import com.labs2077.civilization.core.models.CityResources

data class CityResourcesChangedEvent(val cityId: CityId, val resources: CityResources) : Event
