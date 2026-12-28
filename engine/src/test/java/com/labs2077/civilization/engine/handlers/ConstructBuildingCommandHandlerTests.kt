package com.labs2077.civilization.engine.handlers

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.ConstructBuildingCommand
import com.labs2077.civilization.core.api.errors.BuildingAlreadyPresentError
import com.labs2077.civilization.core.api.errors.BuildingDefinitionNotFoundError
import com.labs2077.civilization.core.api.errors.NotEnoughCityResourcesError
import com.labs2077.civilization.core.api.errors.NotEnoughCivilizationResourcesError
import com.labs2077.civilization.core.api.errors.city.CityNotFoundError
import com.labs2077.civilization.core.api.errors.city.CityNotOwnedError
import com.labs2077.civilization.core.api.errors.city.RequiredBuildingsNotPresentError
import com.labs2077.civilization.core.api.events.BuildingConstructedEvent
import com.labs2077.civilization.core.api.events.CityResourcesChangedEvent
import com.labs2077.civilization.core.api.events.CivilizationResourcesChangedEvent
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Building
import com.labs2077.civilization.core.models.BuildingDefinition
import com.labs2077.civilization.core.models.City
import com.labs2077.civilization.core.models.CityResources
import com.labs2077.civilization.core.models.Civilization
import com.labs2077.civilization.core.models.CivilizationResources
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.models.Resources
import com.labs2077.civilization.core.models.Terrain
import com.labs2077.civilization.core.models.TerrainMap
import com.labs2077.civilization.core.values.id.BuildingDefinitionId
import com.labs2077.civilization.engine.handlers.shared.Definitions
import com.labs2077.civilization.engine.handlers.shared.createCivilization
import com.labs2077.civilization.engine.handlers.shared.createContext
import com.labs2077.civilization.engine.handlers.shared.createRules
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.opentest4j.AssertionFailedError


class ConstructBuildingCommandHandlerTests {

    private companion object {
        private const val MAP_WIDTH = 5
        private const val MAP_HEIGHT = 5
        private val CENTER_TILE = Hexagon(2, 2)
    }

    private val ownedCivilization = createCivilization()
    private val enemyCivilization = createCivilization()

    private val buildingWithDependencies = Definitions.building.copy(
        id = BuildingDefinitionId(value = "dependent-building"),
        displayName = "Dependent Building",
        requiredBuildingTypeIds = setOf(
            Definitions.building.id,
        ),
    )

    private val buildingWithHighCost = Definitions.building.copy(
        id = BuildingDefinitionId(value = "costly-building"),
        displayName = "Costly Building",
        cost = Resources(
            food = 10,
            crystals = 10,
            metals = 10,
        ),
    )

    private val rules = createRules(
        buildings = listOf(buildingWithDependencies, buildingWithHighCost),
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
    @DisplayName("City validation")
    inner class CityValidation {
        @Test
        fun `given city does not exist then return CityNotFoundError`() {
            val city = createCity()

            val error = assertConstructionFailsWith<CityNotFoundError>(Definitions.building, city)

            assertEquals(city.id, error.cityId)
        }

        @Test
        fun `given city controlled by another civilization then return CityNotOwnedError`() {
            val city = createAndAddCity(civilization = enemyCivilization)

            val error = assertConstructionFailsWith<CityNotOwnedError>(Definitions.building, city)

            assertAll(
                { assertEquals(city.id, error.cityId) },
                { assertEquals(enemyCivilization.id, error.owner) },
            )
        }
    }

    @Nested
    @DisplayName("Building definition validation")
    inner class UnitDefinitionValidation {
        @Test
        fun `given building definition does not exist then return BuildingDefinitionNotFoundError`() {
            val buildingDefinition = Definitions.building.copy(
                id = BuildingDefinitionId("inexistent-building"),
                displayName = "Inexistent Building",
            )
            val city = createAndAddCity()

            val error = assertConstructionFailsWith<BuildingDefinitionNotFoundError>(
                buildingDefinition, city,
            )

            assertEquals(buildingDefinition.id, error.typeId)
        }
    }

    @Nested
    @DisplayName("Rule validation")
    inner class RuleValidation {
        @Test
        fun `given building of given type already present in city then return BuildingAlreadyPresentError`() {
            val city = createAndAddCity()
            val building = Building(
                definition = Definitions.building,
                city = city,
            )
            city.constructBuilding(building)

            val error = assertConstructionFailsWith<BuildingAlreadyPresentError>(
                building.definition, city,
            )

            assertAll(
                { assertEquals(city.id, error.cityId) },
                { assertEquals(building.definition.id, error.typeId) },
            )
        }

        @Test
        fun `given city missing required building then return RequiredBuildingsNotPresentError`() {
            val city = createAndAddCity()

            val error = assertConstructionFailsWith<RequiredBuildingsNotPresentError>(
                buildingWithDependencies, city,
            )

            // @formatter:off
            assertAll(
                { assertEquals(city.id, error.cityId) },
                { assertEquals(buildingWithDependencies.requiredBuildingTypeIds, error.buildingDefinitionIds) },
            )
            // @formatter:on
        }

        @Test
        fun `given civilization has not enough resources then return NotEnoughCivilizationResourcesError`() {
            val city = createAndAddCity(
                civilization = ownedCivilization,
            )

            city.resources = CityResources(food = 999)
            ownedCivilization.resources = CivilizationResources(crystals = 0, metals = 0)

            val error = assertConstructionFailsWith<NotEnoughCivilizationResourcesError>(
                buildingWithHighCost, city,
            )

            assertAll(
                { assertEquals(ownedCivilization.id, error.civilizationId) },
                { assertEquals(ownedCivilization.resources, error.current) },
                { assertEquals(buildingWithHighCost.cost.civilization, error.required) },
            )
        }

        @Test
        fun `given city has not enough resources then return NotEnoughCityResourcesError`() {
            val city = createAndAddCity()

            city.resources = CityResources(food = 0)
            ownedCivilization.resources = CivilizationResources(crystals = 999, metals = 999)

            val error = assertConstructionFailsWith<NotEnoughCityResourcesError>(
                buildingWithHighCost, city,
            )

            assertAll(
                { assertEquals(city.id, error.cityId) },
                { assertEquals(city.resources, error.current) },
                { assertEquals(buildingWithHighCost.cost.city, error.required) },
            )
        }
    }

    @Nested
    @DisplayName("Valid construction")
    inner class ValidConstruction {

        @Test
        fun `then add building to city and emit BuildingConstructedEvent`() {
            val city = createAndAddCity()
            val definition = Definitions.building

            val events = assertConstructionSucceeds(
                definition, city,
            )

            val constructedBuilding = city.buildings.firstOrNull()
            val buildingConstructedEvent = events.filterIsInstance<BuildingConstructedEvent>()
                .firstOrNull()

            // Added building
            assertNotNull(constructedBuilding)
            assertEquals(definition.id, constructedBuilding!!.definition.id)

            // Emitted event
            assertNotNull(buildingConstructedEvent)
            assertEquals(city.id, buildingConstructedEvent!!.cityId)
            assertEquals(constructedBuilding.id, buildingConstructedEvent.buildingId)
        }

        @Test
        fun `then deduct civilization resources and emit CivilizationResourcesChangedEvent`() {
            ownedCivilization.resources = CivilizationResources(crystals = 100, metals = 100)
            val city = createAndAddCity()
            val definition = Definitions.building

            val events = assertConstructionSucceeds(
                definition, city,
            )

            // Assert
            val resourcesChangedEvent = events.filterIsInstance<CivilizationResourcesChangedEvent>()
                .firstOrNull()
            val expectedCrystals = 100 - definition.cost.metals
            val expectedMetals = 100 - definition.cost.metals

            assertAll(
                {
                    // Civilization resources
                    with(ownedCivilization.resources) {
                        assertEquals(expectedMetals, metals)
                        assertEquals(expectedCrystals, crystals)
                    }
                },
                {
                    // Emitted event
                    assertNotNull(resourcesChangedEvent)
                    assertEquals(
                        ownedCivilization.id, resourcesChangedEvent!!.civilizationId,
                    )
                    assertEquals(expectedMetals, resourcesChangedEvent.resources.metals)
                    assertEquals(
                        expectedCrystals, resourcesChangedEvent.resources.crystals,
                    )
                },
            )
        }

        @Test
        fun `then deduct city resources and emit CityResourcesChangedEvent`() {
            val city = createAndAddCity().apply {
                resources = CityResources(food = 100)
            }
            val definition = Definitions.building

            val events = assertConstructionSucceeds(
                definition, city,
            )

            // Assert
            val resourcesChangedEvent = events.filterIsInstance<CityResourcesChangedEvent>()
                .firstOrNull()
            val expectedFood = 100 - definition.cost.food

            assertAll(
                {
                    // City resources
                    assertEquals(expectedFood, city.resources.food)
                },
                {
                    // Emitted event
                    assertNotNull(resourcesChangedEvent)
                    assertEquals(city.id, resourcesChangedEvent!!.cityId)
                    assertEquals(expectedFood, resourcesChangedEvent.resources.food)
                },
            )
        }

        @Test
        fun `then constructed building has valid settings`() {
            val city = createAndAddCity()
            val definition = Definitions.building

            assertConstructionSucceeds(definition, city)

            val building = city.buildings.first()

            assertAll(
                { assertEquals(city.id, building.city.id) },
                { assertEquals(definition.id, building.definition.id) },
            )
        }
    }

    // TODO: Test if the building can be actually created!

    private fun createCity(
        civilization: Civilization = ownedCivilization,
        position: Hexagon = CENTER_TILE,
    ) = City(
        civilization = civilization,
        name = "Created City",
        level = Definitions.level,
        position = position,
    )

    private fun createAndAddCity(
        civilization: Civilization = ownedCivilization,
        position: Hexagon = CENTER_TILE,
    ) = createCity(
        civilization = civilization,
        position = position,
    ).also {
        civilization.add(it)
    }

    private inline fun <reified E : Error> assertConstructionFailsWith(
        definition: BuildingDefinition, city: City,
    ): E {
        val result = handle(definition, city)

        if (result !is Result.Error) {
            throw AssertionFailedError("Construction should fail.", Error::class.simpleName, result)
        }
        return assertInstanceOf(E::class.java, result.error)
    }

    private fun assertConstructionSucceeds(
        definition: BuildingDefinition, city: City,
    ): List<Event> {
        val result = handle(definition, city)

        if (result !is Result.Success) {
            throw AssertionFailedError(
                "Construction should succeed.", Error::class.simpleName, result
            )
        }
        return result.value
    }

    private fun handle(definition: BuildingDefinition, city: City): Result<List<Event>, Error> {
        val handler = ConstructBuildingCommandHandler(rules, context, state)
        val command = ConstructBuildingCommand(definition.id, city.id)

        return handler.handle(command)
    }
}
