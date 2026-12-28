package com.labs2077.civilization.core.api.errors.city

import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.values.id.CityId

data class CityNotFoundError(val cityId: CityId) : //
    Error("Miasto nie zostało odnalezione: ${cityId.value}.")
