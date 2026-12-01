package com.labs2077.civilization.core.api.errors

import com.labs2077.civilization.core.models.BuildingDefinitionId
import com.labs2077.civilization.core.models.Error

data class BuildingDefinitionNotFoundError(val typeId: BuildingDefinitionId) :
    Error("Definicja budynku nie została odnaleziona: $typeId.")
