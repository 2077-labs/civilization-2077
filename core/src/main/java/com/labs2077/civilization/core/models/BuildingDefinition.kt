package com.labs2077.civilization.core.models

@JvmInline
value class BuildingDefinitionId(
    val value: String,
) {
    init {
        require(value.isNotBlank()) {
            "Identyfikator definicji budynku nie może być pusty."
        }
    }
}

data class BuildingDefinition(
    val id: BuildingDefinitionId,
    val displayName: String,

    val features: Set<BuildingFeature> = emptySet(),

    val cost: Resources,
    /** Lista rodzajów budynków, które są wymagane do odblokowania budynku danego typu. */
    val requiredBuildingTypeIds: Set<BuildingDefinitionId> = emptySet(),
) {
    init {
        require(displayName.isNotBlank()) {
            "Nazwa budynku (displayName) nie może być pusta: $displayName."
        }
        require(!cost.isNegative) {
            "Koszt zakupu budynku (cost) musi być nieujemny: $cost."
        }
    }
}

/**
 * Zwraca identyfikatory brakujących budynków w mieście wymaganych do odblokowania danej pozycji
 * lub `null`, jeśli wszystkie wymagania są spełnione.
 */
fun Set<BuildingDefinitionId>.cityMissingBuildings(
    city: City,
): Set<BuildingDefinitionId>? {
    val missing = this - city.getBuildingTypes()
    if (missing.isEmpty()) return null
    return missing
}

/**
 * Zwraca nazwy brakujących budynków w mieście wymaganych do odblokowania danej pozycji
 * lub `null`, jeśli wszystkie wymagania są spełnione.
 */
fun Set<BuildingDefinitionId>.cityMissingBuildingNames(
    city: City,
    buildingRuleset: BuildingRuleset,
): List<String>? {
    val missing = this.cityMissingBuildings(city) ?: return null
    return missing.map { id -> buildingRuleset.definitions[id]?.displayName ?: id.value }
}
