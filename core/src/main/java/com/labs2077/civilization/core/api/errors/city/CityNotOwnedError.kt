package com.labs2077.civilization.core.api.errors.city

import com.labs2077.civilization.core.models.CityId
import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.Error

data class CityNotOwnedError(val cityId: CityId, val owner: CivilizationId) :
    Error("Miasto należy do innej cywilizacji: $cityId (właściciel=$owner).")
