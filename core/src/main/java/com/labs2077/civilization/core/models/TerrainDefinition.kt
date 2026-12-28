package com.labs2077.civilization.core.models

import com.labs2077.civilization.core.values.id.TerrainDefinitionId

data class TerrainDefinition(
    val id: TerrainDefinitionId,
    val displayName: String,

    val passable: Boolean,
    val movementCost: Int,

    val production: TerrainProduction,
) {
    init {
        require(displayName.isNotBlank()) {
            "Nazwa terenu (displayName) nie może być pusta: $displayName."
        }
        require(movementCost > 0) {
            "Koszt ruchu (movementCost) musi być dodatni: $movementCost."
        }
    }
}
