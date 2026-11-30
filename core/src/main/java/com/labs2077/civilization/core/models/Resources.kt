package com.labs2077.civilization.core.models

data class Resources(
    val food: Int = 0,
    val crystals: Int = 0,
    val metals: Int = 0,
) {
    operator fun plus(other: Resources) = Resources(
        food = food + other.food,
        crystals = crystals + other.crystals,
        metals = metals + other.metals,
    )

    val isNegative: Boolean
        get() = food < 0 || crystals < 0 || metals < 0

    val isEmpty: Boolean
        get() = food == 0 && crystals == 0 && metals == 0

    /**
     * Zwraca brakującą ilość zasobów potrzebną do pokrycia tego kosztu
     * przy posiadanych [available] zasobach (same zera, jeśli zasobów wystarcza).
     */
    fun missingFrom(available: Resources): Resources = Resources(
        food = (food - available.food).coerceAtLeast(0),
        crystals = (crystals - available.crystals).coerceAtLeast(0),
        metals = (metals - available.metals).coerceAtLeast(0),
    )

    /**
     * Zwraca brakującą ilość zasobów danej cywilizacji do pokrycia tego kosztu.
     */
    fun missingFrom(
        cityResources: CityResources,
        civilizationResources: CivilizationResources,
    ): Resources = missingFrom(
        Resources(
            food = cityResources.food,
            crystals = civilizationResources.crystals,
            metals = civilizationResources.metals,
        )
    )

    /**
     * Sprawdza, czy posiadane zasoby wystarczą do pokrycia tego kosztu.
     */
    fun isCoveredBy(
        cityResources: CityResources,
        civilizationResources: CivilizationResources,
    ): Boolean = missingFrom(cityResources, civilizationResources).isEmpty

    val civilization: CivilizationResources
        get() = CivilizationResources(
            crystals = crystals,
            metals = metals,
        )

    val city: CityResources
        get() = CityResources(
            food = food,
        )
}
