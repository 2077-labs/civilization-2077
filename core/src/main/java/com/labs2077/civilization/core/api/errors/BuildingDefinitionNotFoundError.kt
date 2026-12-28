package com.labs2077.civilization.core.api.errors

import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.values.id.BuildingDefinitionId

data class BuildingDefinitionNotFoundError(val typeId: BuildingDefinitionId) :
    Error("Definicja budynku nie została odnaleziona: $typeId.")
