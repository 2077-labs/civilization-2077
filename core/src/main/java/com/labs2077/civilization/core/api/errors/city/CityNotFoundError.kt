package com.labs2077.civilization.core.api.errors.city

import com.labs2077.civilization.core.models.CityId
import com.labs2077.civilization.core.models.Error

data class CityNotFoundError(val cityId: CityId) : //
    Error("Miasto nie zostało odnalezione: ${cityId.value}.")
