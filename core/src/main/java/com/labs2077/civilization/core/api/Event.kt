package com.labs2077.civilization.core.api

import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.Hexagon

interface Event

interface Event2 {
    val audience: Audience
    val location: Location
}

sealed interface Audience {

    data object Public : Audience

    data class Private(val recipients: Set<CivilizationId>) : Audience {
        constructor(recipient: CivilizationId) : this(setOf(recipient))
    }
}

sealed interface Location {

    data object None : Location

    data class Exact(val positions: Set<Hexagon>) : Location {
        constructor(position: Hexagon) : this(setOf(position))
    }
}
