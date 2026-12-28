package com.labs2077.civilization.core.api.errors.city

import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.values.id.CityId
import com.labs2077.civilization.core.values.id.CivilizationId

data class CityNotOwnedError(val cityId: CityId, val owner: CivilizationId) :
    Error("Miasto należy do innej cywilizacji: $cityId (właściciel=$owner).")
