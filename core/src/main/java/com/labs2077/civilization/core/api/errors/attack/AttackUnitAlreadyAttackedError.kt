package com.labs2077.civilization.core.api.errors

import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.values.id.UnitId

data class AttackUnitAlreadyAttackedError(val unitId: UnitId) :
    Error("Jednostka wykonała już atak w tej turze: $unitId.")
