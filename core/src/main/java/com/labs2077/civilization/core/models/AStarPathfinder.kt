package com.labs2077.civilization.core.models

class AStarPathfinder {

    fun findPath(
        terrainMap: TerrainMap,
        start: Hexagon,
        destination: Hexagon
    ): List<Hexagon> {
        val map = terrainMap.tiles

        if (start !in map) return emptyList()

        if (destination !in map) return emptyList()

        if (!map[destination].definition.passable) return emptyList()

        val openSet = mutableSetOf(start)

        val cameFrom = mutableMapOf<Hexagon, Hexagon>()

        val gScore = mutableMapOf(start to 0)

        val fScore = mutableMapOf(start to start.distanceTo(destination))

        val closedSet = mutableSetOf<Hexagon>()


        while (openSet.isNotEmpty()) {

            val current = openSet.minByOrNull {
                fScore[it] ?: Int.MAX_VALUE
            } ?: break

            openSet.remove(current)

            if (current == destination) {
                return reconstructPath(cameFrom, current)
            }

            closedSet.add(current)

            for (neighbor in current.neighbors()) {

                if (neighbor !in map) continue

                val terrain = map[neighbor]

                if (!terrain.definition.passable) continue

                if (neighbor in closedSet) continue

                val tentativeGScore =
                    gScore.getValue(current) + terrain.definition.movementCost

                if (tentativeGScore < (gScore[neighbor] ?: Int.MAX_VALUE)) {

                    gScore[neighbor] = tentativeGScore

                    cameFrom[neighbor] = current

                    fScore[neighbor] =
                        tentativeGScore + neighbor.distanceTo(destination)

                    openSet.add(neighbor)
                }
            }
        }

        return emptyList()
    }
    private fun reconstructPath(
        cameFrom: Map<Hexagon, Hexagon>,
        destination: Hexagon
    ): List<Hexagon> {

        val path = mutableListOf<Hexagon>()
        var current = destination

        while (current in cameFrom) {
            path.add(current)
            current = cameFrom.getValue(current)
        }

        path.add(current)
        path.reverse()

        return path
    }
}
