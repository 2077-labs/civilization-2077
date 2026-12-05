package com.labs2077.civilization.core.api.errors

import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.Hexagon

data class OutOfBoundsError(val position: Hexagon) :
    Error("Miejsce docelowe znajduje się poza obszarem gry: $position.")
