package com.labs2077.civilization.core.models

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class HexagonTests {

    @Nested
    @DisplayName("area tests")
    inner class AreaTests {

        @Test
        fun `given distance is negative then throw IllegalArgumentException`() {
            val center = Hexagon(1, 1)
            val distance = -1

            val exception = assertThrows(IllegalArgumentException::class.java) {
                center.area(distance)
            }

            val message = exception.message ?: ""
            assertTrue("$distance" in message)
        }

        @Test
        fun `given distance equals zero then return middle hexagon`() {
            val center = Hexagon(1, 1)
            val distance = 0

            val area = center.area(distance)

            assertEquals(1, area.size)
            assertEquals(center, area.single())
        }

        @Test
        fun `given distance is positive then return valid area`() {
            val center = Hexagon(1, 1)
            val distance = 4

            val area = center.area(distance)

            val wantedSize = 1 + 3 * distance * (distance + 1)
            assertEquals(wantedSize, area.size)
            assertTrue { area.all { it.distanceTo(center) <= distance } }
        }
    }
}
