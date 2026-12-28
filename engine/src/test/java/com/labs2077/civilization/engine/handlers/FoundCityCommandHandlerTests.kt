@file:Suppress("SameParameterValue")

package com.labs2077.civilization.engine.handlers

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.FoundCityCommand
import com.labs2077.civilization.core.api.errors.UnitMissingAbilityError
import com.labs2077.civilization.core.api.errors.UnitNotFoundError
import com.labs2077.civilization.core.api.errors.UnitNotOwnedError
import com.labs2077.civilization.core.api.errors.city.InvalidCityPlacementError
import com.labs2077.civilization.core.api.events.CityFoundedEvent
import com.labs2077.civilization.core.api.events.LandOwnershipUpdatedEvent
import com.labs2077.civilization.core.api.events.UnitConsumedEvent
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.City
import com.labs2077.civilization.core.models.CityResources
import com.labs2077.civilization.core.models.Civilization
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.models.Terrain
import com.labs2077.civilization.core.models.TerrainMap
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.core.models.UnitAbility
import com.labs2077.civilization.core.models.UnitDefinition
import com.labs2077.civilization.core.values.id.UnitDefinitionId
import com.labs2077.civilization.engine.handlers.shared.Definitions
import com.labs2077.civilization.engine.handlers.shared.createCivilization
import com.labs2077.civilization.engine.handlers.shared.createContext
import com.labs2077.civilization.engine.handlers.shared.createRules
import org.junit.jupiter.api.Assertions.assertAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.opentest4j.AssertionFailedError

@TestInstance(TestInstance.Lifecycle.PER_METHOD)
class FoundCityCommandHandlerTests {

    private companion object {
        private const val MAP_WIDTH = 5
        private const val MAP_HEIGHT = 5
        private val CENTER_TILE = Hexagon(2, 2)
        private val CORNER_TILE = Hexagon(2, 4)
        private val COLLIDING_CIVILIZATION_CENTER_TILE = Hexagon(1, 1)
    }

    private val ownedCivilization = createCivilization()
    private val enemyCivilization = createCivilization()

    val settlersUnitDefinition = Definitions.unit.copy(
        id = UnitDefinitionId("settlers-unit"),
        displayName = "Settlers",
        abilities = setOf(
            UnitAbility.FOUND_CITY,
        ),
    )

    private val rules = createRules(
        units = listOf(settlersUnitDefinition),
    )
    private val context = createContext(ownedCivilization)
    private val state = GameState(
        map = TerrainMap(
            tiles = HexagonGrid.create(MAP_WIDTH, MAP_HEIGHT) { position ->
                Terrain(Definitions.terrain, position)
            },
        ),
        players = listOf(
            ownedCivilization.player,
            enemyCivilization.player,
        ),
        civilizations = listOf(
            ownedCivilization,
            enemyCivilization,
        ),
    )

    @Nested
    @DisplayName("Unit validation")
    inner class UnitValidation {

        @Test
        fun `given unit does not exist then return UnitNotFoundError`() {
            val unit = createUnit()

            val error = assertFoundingFailsWith<UnitNotFoundError>(unit)

            assertEquals(unit.id, error.unitId)
        }

        @Test
        fun `given unit controlled by another civilization then return UnitNotOwnedError`() {
            val unit = createAndAddUnit(civilization = enemyCivilization)

            val error = assertFoundingFailsWith<UnitNotOwnedError>(unit)

            assertEquals(unit.id, error.unitId)
        }

        @Test
        fun `given unit does not have FOUND_CITY ability then return UnitNotOwnedError`() {
            val unit = createAndAddUnit(definition = Definitions.unit)

            val error = assertFoundingFailsWith<UnitMissingAbilityError>(unit)

            assertAll(
                { assertEquals(unit.id, error.unitId) },
                { assertEquals(UnitAbility.FOUND_CITY, error.ability) },
            )
        }
    }

    @Nested
    @DisplayName("Placement validation")
    inner class PlacementValidation {

        @Test
        fun `given city borders intersect with existing cities owned by owner's civilization then return InvalidCityPlacementError`() {
            createAndAddCity(
                position = CENTER_TILE,
                civilization = ownedCivilization,
            )
            val unit = createAndAddUnit(
                position = COLLIDING_CIVILIZATION_CENTER_TILE,
            )

            // Miasta przetną się na współrzędnych (2,1) i (1,2).
            val error = assertFoundingFailsWith<InvalidCityPlacementError>(unit)

            assertEquals(unit.position, error.position)
        }

        @Test
        fun `given city borders intersect with existing cities owned by enemy's civilization then return InvalidCityPlacementError`() {
            createAndAddCity(
                position = CENTER_TILE,
                civilization = enemyCivilization,
            )
            val unit = createAndAddUnit(
                position = COLLIDING_CIVILIZATION_CENTER_TILE,
            )

            // Miasta przetną się na współrzędnych (2,1) i (1,2).
            val error = assertFoundingFailsWith<InvalidCityPlacementError>(unit)

            assertEquals(unit.position, error.position)
        }
    }

    @Nested
    @DisplayName("Valid founding")
    inner class ValidFounding {

        @Test
        fun `then add city and emit CityFoundedEvent`() {
            val unit = createAndAddUnit(
                position = CORNER_TILE,
                civilization = ownedCivilization,
            )

            val events = assertFoundingSucceeds(unit)

            val foundedCity = ownedCivilization.cities.firstOrNull()
            val cityFoundedEvent = events.filterIsInstance<CityFoundedEvent>()
                .firstOrNull()

            assertAll(
                {
                    assertNotNull(foundedCity)
                },
                {
                    assertNotNull(cityFoundedEvent)
                    assertEquals(unit.position, cityFoundedEvent!!.position)
                    assertEquals(foundedCity?.id, cityFoundedEvent.cityId)
                },
            )
        }

        @Test
        fun `then emit LandOwnershipUpdatedEvent for each updated land`() {
            val unit = createAndAddUnit()

            val events = assertFoundingSucceeds(unit)

            val foundedCity = ownedCivilization.cities.first()
            val ownershipEvents = events.filterIsInstance<LandOwnershipUpdatedEvent>()

            assertAll(
                {
                    val coveredTerritory = ownershipEvents.mapTo(mutableSetOf()) {
                        it.position
                    }
                    assertEquals(foundedCity.territory, coveredTerritory)
                },
                {
                    assertTrue(ownershipEvents.all { it.ownerId == ownedCivilization.id })
                },
            )
        }

        @Test
        fun `then remove unit and emit UnitConsumedEvent`() {
            val unit = createAndAddUnit()

            val events = assertFoundingSucceeds(unit)

            val expected = UnitConsumedEvent(unit.id, unit.position)

            assertAll(
                { assertTrue(unit !in ownedCivilization.units) },
                { assertTrue(expected in events) },
            )
        }

        @Test
        fun `then founded city has valid settings`() {
            val unit = createAndAddUnit()

            assertFoundingSucceeds(unit)

            val foundedCity = ownedCivilization.cities.first()

            assertAll(
                { assertEquals(ownedCivilization.id, foundedCity.civilization.id) },
                { assertEquals(unit.position, foundedCity.position) },
                { assertEquals(CityResources(), foundedCity.resources) },
                { assertTrue(foundedCity.buildings.isEmpty()) },
                { assertEquals(unit.position.neighbors() + unit.position, foundedCity.territory) },
                { assertEquals(rules.cityLevelRuleset.initial.id, foundedCity.level.id) },
            )
        }
    }

    private fun createUnit(
        definition: UnitDefinition = settlersUnitDefinition,
        civilization: Civilization = ownedCivilization,
        position: Hexagon = CENTER_TILE
    ) = Unit(
        definition = definition,
        civilization = civilization,
        position = position,
    )

    private fun createAndAddUnit(
        definition: UnitDefinition = settlersUnitDefinition,
        civilization: Civilization = ownedCivilization,
        position: Hexagon = CENTER_TILE
    ) = createUnit(
        definition = definition,
        civilization = civilization,
        position = position,
    ).also {
        civilization.add(it)
    }

    private fun createCity(
        position: Hexagon,
        civilization: Civilization = ownedCivilization,
    ) = City(
        civilization = civilization,
        name = City.DEFAULT_NAME,
        level = rules.cityLevelRuleset.initial,
        position = position,
        territory = position.neighbors() + position,
    )

    private fun createAndAddCity(
        position: Hexagon,
        civilization: Civilization = ownedCivilization,
    ) = createCity(
        civilization = civilization,
        position = position,
    ).also {
        civilization.add(it)
    }

    private inline fun <reified E : Error> assertFoundingFailsWith(unit: Unit): E {
        val result = handle(unit)

        if (result !is Result.Error) {
            throw AssertionFailedError("Founding should fail.", Error::class.simpleName, result)
        }
        return assertInstanceOf(E::class.java, result.error)
    }

    private fun assertFoundingSucceeds(unit: Unit): List<Event> {
        val result = handle(unit)

        if (result !is Result.Success) {
            throw AssertionFailedError("Founding should succeed.", Error::class.simpleName, result)
        }
        return result.value
    }

    private fun handle(unit: Unit): Result<List<Event>, Error> {
        val handler = FoundCityCommandHandler(rules, context, state)
        val command = FoundCityCommand(unit.id)

        return handler.handle(command)
    }
}
