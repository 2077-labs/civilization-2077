package com.labs2077.civilization.core.models

import com.labs2077.civilization.core.values.id.BuildingId
import kotlin.uuid.Uuid

class Building(
    val id: BuildingId = BuildingId(value = Uuid.random()),
    val definition: BuildingDefinition,
    val city: City,
)
