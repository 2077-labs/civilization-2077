package com.labs2077.civilization.core.polyfill

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import kotlin.properties.Delegates

class DelegatesTests {

    @Suppress("CanBeVal")
    @Nested
    @DisplayName("derived tests")
    inner class DerivedTests {

        @Test
        fun `when source property initialized then derived calculates value`() {
            var property = "first_property"
            val value by Delegates.derived(source = { property }) {
                it.length
            }

            assertEquals(property.length, value)
        }

        @Test
        fun `given property initialized when source property changes then derived calculates new value`() {
            var property = "second_property"
            val value by Delegates.derived(source = { property }) {
                it.length
            }

            property = "new_text"

            assertEquals(property.length, value)
        }

        @Test
        fun `given property initialized when source property does not change then value is not recalculated`() {
            val expectedRecalculations = 1 // Inicjalizacja i potem bez zmian.
            var actualRecalculations = 0

            var property = "second_property"
            Delegates.derived(source = { property }) {
                actualRecalculations += 1
                it.length
            }
            // JVM kompiluje String-i, więc jest to dokładnie ta sama wartość.
            property = "second_property"

            assertEquals(expectedRecalculations, actualRecalculations)
        }
    }
}
