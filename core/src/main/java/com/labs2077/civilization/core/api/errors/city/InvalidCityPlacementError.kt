package com.labs2077.civilization.core.api.errors.city

import com.labs2077.civilization.core.models.CityId
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.Hexagon

/** Terytorium zakładanego miasta nie może przecinać się z innymi miastami. */
data class InvalidCityPlacementError(val position: Hexagon) :
    Error("Miasto nie może zostać założone w tym miejscu: $position.")
