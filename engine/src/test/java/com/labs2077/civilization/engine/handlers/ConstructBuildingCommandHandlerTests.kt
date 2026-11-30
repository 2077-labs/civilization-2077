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
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Building
import com.labs2077.civilization.core.models.BuildingDefinition
import com.labs2077.civilization.core.models.BuildingDefinitionId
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
import com.labs2077.civilization.engine.handlers.shared.Definitions
import com.labs2077.civilization.engine.handlers.shared.createCivilization
import com.labs2077.civilization.engine.handlers.shared.createContext
import com.labs2077.civilization.engine.handlers.shared.createRules
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.opentest4j.AssertionFailedError


class ConstructBuildingCommandHandlerTests {

    private companion object {
        private const val MAP_WIDTH = 5
        private const val MAP_HEIGHT = 5
        private val ORIGIN_TILE = Hexagon(0, 0)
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

            Assertions.assertEquals(city.id, error.cityId)
        }

        @Test
        fun `given city controlled by another civilization then return CityNotOwnedError`() {
            val city = createAndAddCity(civilization = enemyCivilization)

            val error = assertConstructionFailsWith<CityNotOwnedError>(Definitions.building, city)

            Assertions.assertAll(
                { Assertions.assertEquals(city.id, error.cityId) },
                { Assertions.assertEquals(enemyCivilization.id, error.owner) },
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

            Assertions.assertEquals(buildingDefinition.id, error.typeId)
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

            Assertions.assertAll(
                { Assertions.assertEquals(city.id, error.cityId) },
                { Assertions.assertEquals(building.definition.id, error.typeId) },
            )
        }

        @Test
        fun `given city missing required building then return RequiredBuildingsNotPresentError`() {
            val city = createAndAddCity()

            val error = assertConstructionFailsWith<RequiredBuildingsNotPresentError>(
                buildingWithDependencies, city,
            )

            // @formatter:off
            Assertions.assertAll(
                { Assertions.assertEquals(city.id, error.cityId) },
                { Assertions.assertEquals(buildingWithDependencies.requiredBuildingTypeIds, error.buildingDefinitionIds) },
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
                { Assertions.assertEquals(ownedCivilization.id, error.civilizationId) },
                { Assertions.assertEquals(ownedCivilization.resources, error.current) },
                { Assertions.assertEquals(buildingWithHighCost.cost.civilization, error.required) },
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
                { Assertions.assertEquals(city.id, error.cityId) },
                { Assertions.assertEquals(city.resources, error.current) },
                { Assertions.assertEquals(buildingWithHighCost.cost.city, error.required) },
            )
        }
    }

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
            throw AssertionFailedError("Recruitment should fail.", Error::class.simpleName, result)
        }
        return Assertions.assertInstanceOf(E::class.java, result.error)
    }

    private fun handle(definition: BuildingDefinition, city: City): Result<List<Event>, Error> {
        val handler = ConstructBuildingCommandHandler(rules, context, state)
        val command = ConstructBuildingCommand(definition.id, city.id)

        return handler.handle(command)
    }
}
