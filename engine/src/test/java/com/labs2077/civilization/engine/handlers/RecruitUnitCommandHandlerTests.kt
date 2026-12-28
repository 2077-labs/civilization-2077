package com.labs2077.civilization.engine.handlers

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.RecruitUnitCommand
import com.labs2077.civilization.core.api.errors.NotEnoughCityResourcesError
import com.labs2077.civilization.core.api.errors.NotEnoughCivilizationResourcesError
import com.labs2077.civilization.core.api.errors.UnitDefinitionNotFoundError
import com.labs2077.civilization.core.api.errors.UnitLimitPerCivilizationReachedError
import com.labs2077.civilization.core.api.errors.city.CityNotFoundError
import com.labs2077.civilization.core.api.errors.city.CityNotOwnedError
import com.labs2077.civilization.core.api.errors.city.RequiredBuildingsNotPresentError
import com.labs2077.civilization.core.api.errors.city.SpawnUnitPositionOccupiedError
import com.labs2077.civilization.core.api.events.CityResourcesChangedEvent
import com.labs2077.civilization.core.api.events.CivilizationResourcesChangedEvent
import com.labs2077.civilization.core.api.events.UnitSpawnedEvent
import com.labs2077.civilization.core.common.Result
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
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.core.models.UnitDefinition
import com.labs2077.civilization.core.values.id.UnitDefinitionId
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

class RecruitUnitCommandHandlerTests {

    private companion object {
        private const val MAP_WIDTH = 5
        private const val MAP_HEIGHT = 5
        private val ORIGIN_TILE = Hexagon(0, 0)
        private val CENTER_TILE = Hexagon(2, 2)
    }

    private val ownedCivilization = createCivilization()
    private val enemyCivilization = createCivilization()
    private val context = createContext(ownedCivilization)

    private val unitDefinitionWithRequiredBuildings = Definitions.unit.copy(
        id = UnitDefinitionId(value = "demanding-unit"),
        displayName = "Demanding Unit",
        requiredBuildingTypeIds = setOf(
            Definitions.building.id,
        ),
    )

    private val singletonUnitDefinition = Definitions.unit.copy(
        id = UnitDefinitionId(value = "singleton-unit"),
        displayName = "Singleton Unit",
        limitPerCivilization = 1,
    )

    private val costlyUnitDefinition = Definitions.unit.copy(
        id = UnitDefinitionId(value = "costly-unit"),
        displayName = "Costly Unit",
        cost = Resources(food = 10, crystals = 10, metals = 10),
    )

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

    private val rules = createRules(
        units = listOf(
            unitDefinitionWithRequiredBuildings,
            singletonUnitDefinition,
            costlyUnitDefinition,
        )
    )

    @Nested
    @DisplayName("City validation")
    inner class CityValidation {
        @Test
        fun `given city does not exist then return CityNotFoundError`() {
            val city = createCity()

            val error = assertRecruitmentFailsWith<CityNotFoundError>(Definitions.unit, city)

            Assertions.assertEquals(city.id, error.cityId)
        }

        @Test
        fun `given city controlled by another civilization then return CityNotOwnedError`() {
            val city = createAndAddCity(civilization = enemyCivilization)

            val error = assertRecruitmentFailsWith<CityNotOwnedError>(Definitions.unit, city)

            Assertions.assertAll(
                { Assertions.assertEquals(city.id, error.cityId) },
                { Assertions.assertEquals(enemyCivilization.id, error.owner) },
            )
        }
    }

    @Nested
    @DisplayName("Unit definition validation")
    inner class UnitDefinitionValidation {
        @Test
        fun `given unit definition does not exist then return UnitDefinitionNotFoundError`() {
            val unitDefinition = Definitions.unit.copy(
                id = UnitDefinitionId("inexistent-unit"),
                displayName = "Inexistent Unit",
            )
            val city = createAndAddCity()

            val error = assertRecruitmentFailsWith<UnitDefinitionNotFoundError>(
                unitDefinition, city,
            )

            Assertions.assertEquals(unitDefinition.id, error.typeId)
        }
    }

    @Nested
    @DisplayName("Rule validation")
    inner class RuleValidation {
        @Test
        fun `given city is missing required buildings then return RequiredBuildingsNotPresentError`() {
            val city = createAndAddCity()

            val error = assertRecruitmentFailsWith<RequiredBuildingsNotPresentError>(
                unitDefinitionWithRequiredBuildings, city,
            )

            assertAll(
                { Assertions.assertEquals(city.id, error.cityId) },
                {
                    Assertions.assertEquals(
                        unitDefinitionWithRequiredBuildings.requiredBuildingTypeIds,
                        error.buildingDefinitionIds
                    )
                },
            )
        }

        @Test
        fun `given civilization has not enough resources then return NotEnoughCivilizationResourcesError`() {
            val city = createAndAddCity(
                civilization = ownedCivilization,
            )

            city.resources = CityResources(food = 999)
            ownedCivilization.resources = CivilizationResources(crystals = 0, metals = 0)

            val error = assertRecruitmentFailsWith<NotEnoughCivilizationResourcesError>(
                costlyUnitDefinition, city,
            )

            assertAll(
                { Assertions.assertEquals(ownedCivilization.id, error.civilizationId) },
                { Assertions.assertEquals(ownedCivilization.resources, error.current) },
                { Assertions.assertEquals(costlyUnitDefinition.cost.civilization, error.required) },
            )
        }

        @Test
        fun `given city has not enough resources then return NotEnoughCityResourcesError`() {
            val city = createAndAddCity()

            city.resources = CityResources(food = 0)
            ownedCivilization.resources = CivilizationResources(crystals = 999, metals = 999)

            val error = assertRecruitmentFailsWith<NotEnoughCityResourcesError>(
                costlyUnitDefinition, city,
            )

            assertAll(
                { Assertions.assertEquals(city.id, error.cityId) },
                { Assertions.assertEquals(city.resources, error.current) },
                { Assertions.assertEquals(costlyUnitDefinition.cost.city, error.required) },
            )
        }

        @Test
        fun `given unit limit is reached then return UnitLimitPerCivilizationReachedError`() {
            val city = createAndAddCity(
                civilization = ownedCivilization,
            )
            createAndAddUnit(
                singletonUnitDefinition,
                civilization = city.civilization,
            )

            val error = assertRecruitmentFailsWith<UnitLimitPerCivilizationReachedError>(
                singletonUnitDefinition, city,
            )

            assertAll(
                { Assertions.assertEquals(error.civilizationId, city.civilization.id) },
                { Assertions.assertEquals(error.typeId, singletonUnitDefinition.id) },
                {
                    Assertions.assertEquals(
                        error.limit, singletonUnitDefinition.limitPerCivilization
                    )
                },
            )
        }

        @Test
        fun `given another unit occupies destination then return SpawnUnitPositionOccupiedError`() {
            val city = createAndAddCity(
                position = CENTER_TILE,
            )
            val blocking = createAndAddUnit(
                Definitions.unit,
                civilization = ownedCivilization,
                position = city.position,
            )

            val error = assertRecruitmentFailsWith<SpawnUnitPositionOccupiedError>(
                Definitions.unit, city,
            )

            assertAll(
                { Assertions.assertEquals(error.unitDefinitionId, Definitions.unit.id) },
                { Assertions.assertEquals(error.destination, blocking.position) },
                { Assertions.assertEquals(error.unitIds, listOf(blocking.id)) },
            )
        }
    }

    @Nested
    @DisplayName("Valid recruitment")
    inner class ValidRecruitment {
        @Test
        fun `then emit UnitSpawnedEvent`() {
            val city = createAndAddCity(civilization = ownedCivilization)

            val events = assertRecruitmentSucceeds(Definitions.unit, city)

            val spawnedEvent = events.firstOrNull { it is UnitSpawnedEvent } as? UnitSpawnedEvent

            Assertions.assertNotNull(spawnedEvent)
            Assertions.assertEquals(spawnedEvent?.position, city.position)
        }

        @Test
        fun `then emit CivilizationResourcesChangedEvent`() {
            val city = createAndAddCity(civilization = ownedCivilization)
            city.resources = CityResources(food = 999)
            ownedCivilization.resources = CivilizationResources(crystals = 10, metals = 10)

            val events = assertRecruitmentSucceeds(costlyUnitDefinition, city)

            val resourcesChangedEvent =
                events.firstOrNull { it is CivilizationResourcesChangedEvent } as? CivilizationResourcesChangedEvent

            Assertions.assertNotNull(resourcesChangedEvent)
            Assertions.assertEquals(
                resourcesChangedEvent?.civilizationId,
                ownedCivilization.id,
            )
            // costlyUnit pobiera po 10 sztuk z każdego zasobu.
            Assertions.assertEquals(
                resourcesChangedEvent?.resources,
                CivilizationResources(crystals = 0, metals = 0),
            )
        }

        @Test
        fun `then emit CityResourcesChangedEvent`() {
            val city = createAndAddCity(civilization = ownedCivilization)
            city.resources = CityResources(food = 10)
            ownedCivilization.resources = CivilizationResources(crystals = 999, metals = 999)

            val events = assertRecruitmentSucceeds(costlyUnitDefinition, city)

            val resourcesChangedEvent =
                events.firstOrNull { it is CityResourcesChangedEvent } as? CityResourcesChangedEvent

            Assertions.assertNotNull(resourcesChangedEvent)
            Assertions.assertEquals(
                resourcesChangedEvent?.cityId,
                city.id,
            )
            // costlyUnit pobiera po 10 sztuk z każdego zasobu.
            Assertions.assertEquals(
                resourcesChangedEvent?.resources,
                CityResources(food = 0),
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

    private fun createUnit(
        definition: UnitDefinition,
        civilization: Civilization = ownedCivilization,
        position: Hexagon = ORIGIN_TILE,
    ) = Unit(
        definition = definition,
        civilization = civilization,
        position = position,
    )

    private fun createAndAddUnit(
        definition: UnitDefinition,
        civilization: Civilization = ownedCivilization,
        position: Hexagon = ORIGIN_TILE,
    ) = createUnit(
        definition = definition,
        civilization = civilization,
        position = position,
    ).also {
        civilization.add(it)
    }

    private inline fun <reified E : Error> assertRecruitmentFailsWith(
        definition: UnitDefinition, city: City,
    ): E {
        val result = handle(definition, city)

        if (result !is Result.Error) {
            throw AssertionFailedError("Recruitment should fail.", Error::class.simpleName, result)
        }
        return Assertions.assertInstanceOf(E::class.java, result.error)
    }

    private fun assertRecruitmentSucceeds(
        definition: UnitDefinition, city: City,
    ): List<Event> {
        val result = handle(definition, city)

        if (result !is Result.Success) {
            throw AssertionFailedError(
                "Recruitment should succeed.", Error::class.simpleName, result
            )
        }
        return result.value
    }

    private fun handle(definition: UnitDefinition, city: City): Result<List<Event>, Error> {
        val handler = RecruitUnitCommandHandler(rules, context, state)
        val command = RecruitUnitCommand(definition.id, city.id)

        return handler.handle(command)
    }
}
