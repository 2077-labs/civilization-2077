package com.labs2077.civilization.core.values.id

@JvmInline
value class CityLevelDefinitionId(
    val value: String,
) {
    init {
        require(value.isNotBlank()) {
            "Identyfikator definicji poziomu miasta nie może być pusty."
        }
    }
}
