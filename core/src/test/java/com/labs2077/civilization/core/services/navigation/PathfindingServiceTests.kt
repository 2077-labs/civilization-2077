package com.labs2077.civilization.core.services.navigation

import com.labs2077.civilization.core.models.Civilization
import com.labs2077.civilization.core.models.Color
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.models.Player
import com.labs2077.civilization.core.models.Resources
import com.labs2077.civilization.core.models.Terrain
import com.labs2077.civilization.core.models.TerrainDefinition
import com.labs2077.civilization.core.models.TerrainDefinitionId
import com.labs2077.civilization.core.models.TerrainMap
import com.labs2077.civilization.core.models.TerrainProduction
import com.labs2077.civilization.core.models.UnitDefinition
import com.labs2077.civilization.core.models.UnitDefinitionId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import com.labs2077.civilization.core.models.Unit
import org.junit.jupiter.api.Assertions.assertNull

class PathfindingServiceTests {

    @Test
    fun `given origin equals destination then return single hexagon`() {

        val position = Hexagon(0, 0)

        val definition = TerrainDefinition(
            id = TerrainDefinitionId("plains"),
            displayName = "Plains",
            passable = true,
            movementCost = 1,
            production = TerrainProduction.Fixed(Resources())
        )

        val grid = HexagonGrid.create(1, 1) { coordinate ->
            val terrain = Terrain(definition, coordinate)

            ProjectedTile(
                position = coordinate,
                terrain = terrain,
                units = emptyList()
            )
        }

        val path = grid.findPathBetween(position, position)

        assertEquals(listOf(position), path)
    }
    @Test
    fun `given direct route is blocked then find a detour`() {

        val start = Hexagon(0, 0)
        val blocked = Hexagon(1, 0)
        val destination = Hexagon(2, 0)

        val plains = TerrainDefinition(
            id = TerrainDefinitionId("plains"),
            displayName = "Plains",
            passable = true,
            movementCost = 1,
            production = TerrainProduction.Fixed(Resources())
        )

        val mountain = TerrainDefinition(
            id = TerrainDefinitionId("mountain"),
            displayName = "Mountain",
            passable = false,
            movementCost = 1,
            production = TerrainProduction.Fixed(Resources())
        )

        val grid = HexagonGrid.create(3, 2) { position ->

            val definition =
                if (position == blocked) mountain else plains

            val terrain = Terrain(definition, position)

            ProjectedTile(
                position = position,
                terrain = terrain,
                units = emptyList()
            )
        }

        val path = grid.findPathBetween(start, destination)

        assertEquals(start, path?.firstOrNull())
        assertEquals(destination, path?.lastOrNull())
        assertFalse(path?.contains(blocked) ?: false)
        assertEquals(4, path?.size)
    }
    @Test
    fun `given route is occupied then find a detour`() {

        val start = Hexagon(0, 0)
        val occupied = Hexagon(1, 0)
        val destination = Hexagon(2, 0)

        val plains = TerrainDefinition(
            id = TerrainDefinitionId("plains"),
            displayName = "Plains",
            passable = true,
            movementCost = 1,
            production = TerrainProduction.Fixed(Resources())
        )

        val player = Player()

        val civilization = Civilization(
            player = player,
            color = Color(0xFFFFFF)
        )

        val unitDefinition = UnitDefinition(
            id = UnitDefinitionId("scout"),
            displayName = "Scout",
            attack = 0,
            defense = 0,
            health = 10,
            movement = 2,
            vision = 2,
            cost = Resources()
        )

        val blockingUnit = Unit(
            definition = unitDefinition,
            civilization = civilization,
            position = occupied
        )

        civilization.add(blockingUnit)

        val grid = HexagonGrid.create(3, 2) { position ->

            val terrain = Terrain(plains, position)

            ProjectedTile(
                position = position,
                terrain = terrain,
                units = if (position == occupied) {
                    listOf(blockingUnit)
                } else {
                    emptyList()
                }
            )
        }

        val path = grid.findPathBetween(start, destination)

        assertEquals(start, path?.firstOrNull())
        assertEquals(destination, path?.lastOrNull())
        assertFalse(path?.contains(occupied) ?: false)
        assertEquals(4, path?.size)
    }

    @Test
    fun `given longer route is cheaper then choose cheaper route`() {

        val start = Hexagon(0, 0)
        val expensiveTile = Hexagon(1, 0)
        val destination = Hexagon(2, 0)

        val plains = TerrainDefinition(
            id = TerrainDefinitionId("plains"),
            displayName = "Plains",
            passable = true,
            movementCost = 1,
            production = TerrainProduction.Fixed(Resources())
        )

        val hills = TerrainDefinition(
            id = TerrainDefinitionId("hills"),
            displayName = "Hills",
            passable = true,
            movementCost = 10,
            production = TerrainProduction.Fixed(Resources())
        )

        val grid = HexagonGrid.create(3, 2) { position ->

            val definition =
                if (position == expensiveTile) hills else plains

            val terrain = Terrain(definition, position)

            ProjectedTile(
                position = position,
                terrain = terrain,
                units = emptyList()
            )
        }

        val path = grid.findPathBetween(start, destination)

        assertEquals(start, path?.firstOrNull())
        assertEquals(destination, path?.lastOrNull())
        assertFalse(path?.contains(expensiveTile) ?: false)

        val totalCost = path!!.drop(1).sumOf {
            grid[it].cost
        }

        assertEquals(3, totalCost)
    }
    @Test
    fun `given no possible route then return null`() {

        val start = Hexagon(0, 0)
        val blocked = Hexagon(1, 0)
        val destination = Hexagon(2, 0)

        val plains = TerrainDefinition(
            id = TerrainDefinitionId("plains"),
            displayName = "Plains",
            passable = true,
            movementCost = 1,
            production = TerrainProduction.Fixed(Resources())
        )

        val mountain = TerrainDefinition(
            id = TerrainDefinitionId("mountain"),
            displayName = "Mountain",
            passable = false,
            movementCost = 1,
            production = TerrainProduction.Fixed(Resources())
        )

        val grid = HexagonGrid.create(3, 1) { position ->

            val definition =
                if (position == blocked) mountain else plains

            val terrain = Terrain(definition, position)

            ProjectedTile(
                position = position,
                terrain = terrain,
                units = emptyList()
            )
        }

        val path = grid.findPathBetween(start, destination)

        assertNull(path)
    }
    @Test
    fun `given game state contains unit on route then find a detour`() {

        val start = Hexagon(0, 0)
        val occupied = Hexagon(1, 0)
        val destination = Hexagon(2, 0)

        val plains = TerrainDefinition(
            id = TerrainDefinitionId("plains"),
            displayName = "Plains",
            passable = true,
            movementCost = 1,
            production = TerrainProduction.Fixed(Resources())
        )

        val player = Player()

        val civilization = Civilization(
            player = player,
            color = Color(0xFFFFFF)
        )

        val unitDefinition = UnitDefinition(
            id = UnitDefinitionId("scout"),
            displayName = "Scout",
            attack = 0,
            defense = 0,
            health = 10,
            movement = 2,
            vision = 2,
            cost = Resources()
        )

        val blockingUnit = Unit(
            definition = unitDefinition,
            civilization = civilization,
            position = occupied
        )

        civilization.add(blockingUnit)

        val terrainGrid = HexagonGrid.create(3, 2) { position ->
            Terrain(plains, position)
        }

        val gameState = GameState(
            map = TerrainMap(terrainGrid),
            players = listOf(player),
            civilizations = listOf(civilization)
        )

        val path = gameState.findPathBetween(start, destination)

        assertEquals(start, path?.firstOrNull())
        assertEquals(destination, path?.lastOrNull())
        assertFalse(path?.contains(occupied) ?: false)
        assertEquals(4, path?.size)
    }
    @Test
    fun `given destination is adjacent to origin then return direct path`() {

        val origin = Hexagon(0, 0)
        val destination = Hexagon(1, 0)

        val plains = TerrainDefinition(
            id = TerrainDefinitionId("plains"),
            displayName = "Plains",
            passable = true,
            movementCost = 1,
            production = TerrainProduction.Fixed(Resources())
        )

        val grid = HexagonGrid.create(2, 1) { position ->
            val terrain = Terrain(plains, position)

            ProjectedTile(
                position = position,
                terrain = terrain,
                units = emptyList()
            )
        }

        val path = grid.findPathBetween(origin, destination)

        assertEquals(
            listOf(origin, destination),
            path
        )
    }
}
