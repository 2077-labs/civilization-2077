package com.labs2077.civilization.core.api.errors

import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.UnitDefinitionId

data class UnitDefinitionNotFoundError(val typeId: UnitDefinitionId) : //
    Error("Definicja jednostki nie została odnaleziona: $typeId.")
