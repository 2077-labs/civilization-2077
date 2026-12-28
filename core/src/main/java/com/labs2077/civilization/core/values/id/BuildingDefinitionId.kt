package com.labs2077.civilization.core.values.id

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
