package com.labs2077.civilization.engine.handlers

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.commands.DisbandUnitCommand
import com.labs2077.civilization.core.api.errors.UnitNotFoundError
import com.labs2077.civilization.core.api.errors.UnitNotOwnedError
import com.labs2077.civilization.core.api.events.UnitDisbandedEvent
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Civilization
import com.labs2077.civilization.core.models.Error
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.models.Terrain
import com.labs2077.civilization.core.models.TerrainMap
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.engine.Context
import com.labs2077.civilization.engine.handlers.shared.Definitions
import com.labs2077.civilization.engine.handlers.shared.assertError
import com.labs2077.civilization.engine.handlers.shared.assertSuccess
import com.labs2077.civilization.engine.handlers.shared.createCivilization
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class DisbandUnitCommandHandlerTests {

    private companion object {
        private const val MAP_WIDTH = 10
        private const val MAP_HEIGHT = 10
        private val ORIGIN_TILE = Hexagon(0, 0)
    }

    private val ownedCivilization = createCivilization()
    private val enemyCivilization = createCivilization()

    private val context = Context(
        player = ownedCivilization.player,
        civilization = ownedCivilization,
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

    @Nested
    @DisplayName("Unit validation")
    inner class UnitValidation {

        @Test
        fun `given unit not in any civilization then return UnitNotFoundError`() {
            val unit = createUnit()

            val result = handle(unit)

            val error = result.assertError<UnitNotFoundError>()
            assertEquals(unit.id, error.unitId)
        }

        @Test
        fun `given unit controlled by another civilization then return UnitNotOwnedError`() {
            val unit = createAndAddUnit(civilization = enemyCivilization)

            val result = handle(unit)

            val error = result.assertError<UnitNotOwnedError>()
            assertEquals(unit.id, error.unitId)
        }
    }

    @Nested
    @DisplayName("Valid setup")
    inner class ValidSetup {

        @Test
        fun `then emit UnitDisbandedEvent`() {
            val unit = createAndAddUnit()

            val result = handle(unit)

            val events = result.assertSuccess()

            assertTrue {
                events.any { event ->
                    when {
                        event !is UnitDisbandedEvent -> false
                        event.unitId != unit.id -> false
                        event.position != unit.position -> false
                        else -> true
                    }
                }
            }
        }

        @Test
        fun `then remove unit from civilization`() {
            val unit = createAndAddUnit()

            val result = handle(unit)

            result.assertSuccess()
            assertTrue { !ownedCivilization.units.contains(unit) }
        }
    }

    private fun handle(unit: Unit): Result<List<Event>, Error> {
        val handler = DisbandUnitCommandHandler(context, state)
        val command = DisbandUnitCommand(unit.id)

        return handler.handle(command)
    }

    private fun createUnit(
        civilization: Civilization = ownedCivilization,
    ) = Unit(
        definition = Definitions.unit,
        civilization = civilization,
        position = ORIGIN_TILE,
    )

    private fun createAndAddUnit(
        civilization: Civilization = ownedCivilization,
    ) = createUnit(
        civilization = civilization,
    ).also {
        civilization.add(it)
    }
}
