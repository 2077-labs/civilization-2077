package com.labs2077.civilization.core.models

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AStarPathfinderTests {

    @Test
    fun `given start equals destination then return single hexagon`() {

        val start = Hexagon(0, 0)

        val definition = TerrainDefinition(
            id = TerrainDefinitionId("plains"),
            displayName = "Plains",
            passable = true,
            movementCost = 1,
            production = TerrainProduction.Fixed(Resources())
        )

        val grid = HexagonGrid.create(1, 1) { position ->
            Terrain(definition, position)
        }

        val terrainMap = TerrainMap(grid)

        val pathfinder = AStarPathfinder()

        val path = pathfinder.findPath(
            terrainMap,
            start,
            start
        )

        assertEquals(listOf(start), path)
    }
    @Test
    fun `given destination is adjacent to start then return direct path`() {

        val start = Hexagon(0, 0)
        val destination = Hexagon(1, 0)

        val definition = TerrainDefinition(
            id = TerrainDefinitionId("plains"),
            displayName = "Plains",
            passable = true,
            movementCost = 1,
            production = TerrainProduction.Fixed(Resources())
        )

        val grid = HexagonGrid.create(2, 1) { position ->
            Terrain(definition, position)
        }

        val terrainMap = TerrainMap(grid)

        val pathfinder = AStarPathfinder()

        val path = pathfinder.findPath(
            terrainMap,
            start,
            destination
        )

        assertEquals(
            listOf(start, destination),
            path
        )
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
            val definition = if (position == blocked) mountain else plains
            Terrain(definition, position)
        }

        val terrainMap = TerrainMap(grid)

        val pathfinder = AStarPathfinder()

        val path = pathfinder.findPath(
            terrainMap,
            start,
            destination
        )

        assertFalse(path.isEmpty())
        assertEquals(start, path.first())
        assertEquals(destination, path.last())
        assertFalse(blocked in path)
        assertEquals(4, path.size)

        assertTrue(
            path.zipWithNext().all { (from, to) ->
                to in from.neighbors()
            }
        )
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

        val expensiveTerrain = TerrainDefinition(
            id = TerrainDefinitionId("hills"),
            displayName = "Hills",
            passable = true,
            movementCost = 10,
            production = TerrainProduction.Fixed(Resources())
        )

        val grid = HexagonGrid.create(3, 2) { position ->
            val definition =
                if (position == expensiveTile) expensiveTerrain else plains

            Terrain(definition, position)
        }

        val terrainMap = TerrainMap(grid)

        val pathfinder = AStarPathfinder()

        val path = pathfinder.findPath(
            terrainMap,
            start,
            destination
        )

        assertEquals(start, path.first())
        assertEquals(destination, path.last())
        assertFalse(expensiveTile in path)

        val totalCost = path.drop(1).sumOf {
            terrainMap.tiles[it].definition.movementCost
        }

        assertEquals(3, totalCost)
    }
    @Test
    fun `given no possible route then return empty path`() {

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

            Terrain(definition, position)
        }

        val terrainMap = TerrainMap(grid)

        val pathfinder = AStarPathfinder()

        val path = pathfinder.findPath(
            terrainMap,
            start,
            destination
        )

        assertTrue(path.isEmpty())
    }
}
