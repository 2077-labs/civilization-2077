package com.labs2077.civilization.core.api

import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.values.id.CivilizationId

interface Event {
    val audience: Audience
    val location: Location
}

sealed interface Audience {

    data object Public : Audience

    data class Private(val recipients: Set<CivilizationId>) : Audience {
        constructor(recipient: CivilizationId) : this(setOf(recipient))
    }

    operator fun contains(recipient: CivilizationId) = when (this) {
        is Public -> true
        is Private -> recipient in recipients
    }
}

sealed interface Location {

    data object None : Location

    data class Exact(val positions: Set<Hexagon>) : Location {
        constructor(position: Hexagon) : this(setOf(position))
    }

    operator fun contains(position: Hexagon) = when (this) {
        is None -> true
        is Exact -> position in positions
    }
}
