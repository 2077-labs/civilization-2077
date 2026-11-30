package com.labs2077.civilization.core.api.events

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.CivilizationResources

data class CivilizationResourcesChangedEvent(
    val civilizationId: CivilizationId, val resources: CivilizationResources,
) : Event
