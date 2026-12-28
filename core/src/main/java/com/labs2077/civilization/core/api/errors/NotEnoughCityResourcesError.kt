package com.labs2077.civilization.core.api.errors

import com.labs2077.civilization.core.models.CityResources
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.values.id.CityId

data class NotEnoughCityResourcesError(
    val cityId: CityId, val current: CityResources, val required: CityResources,
) : Error("Niewystarczająca ilość zasobów miasta: ${cityId.value} (obecnie=$current, wymagane=$required).")
