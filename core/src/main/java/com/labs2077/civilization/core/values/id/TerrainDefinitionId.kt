package com.labs2077.civilization.core.values.id

@JvmInline
value class TerrainDefinitionId(
    val value: String,
) {
    init {
        require(value.isNotBlank()) {
            "Identyfikator definicji terenu nie może być pusty."
        }
    }
}
