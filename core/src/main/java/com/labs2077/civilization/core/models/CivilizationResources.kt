package com.labs2077.civilization.core.models

data class CivilizationResources(
    val crystals: Int = 0,
    val metals: Int = 0,
) {
    operator fun plus(other: CivilizationResources) = CivilizationResources(
        crystals = crystals + other.crystals,
        metals = metals + other.metals,
    )

    operator fun minus(other: CivilizationResources) = CivilizationResources(
        crystals = crystals - other.crystals,
        metals = metals - other.metals,
    )

    fun isNegative(): Boolean {
        return crystals < 0 || metals < 0
    }
}
