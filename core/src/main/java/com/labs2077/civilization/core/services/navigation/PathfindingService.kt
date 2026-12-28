package com.labs2077.civilization.core.services.navigation

import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.models.getAllUnits
import java.util.PriorityQueue

fun HexagonGrid<ProjectedTile>.findPathBetween(
    origin: Hexagon, destination: Hexagon,
): List<Hexagon>? {
    class Node(val position: Hexagon, val spent: Int, val previous: Node?) {
        val estimated = spent + position.distanceTo(destination)
    }

    require(origin in this) {
        "Współrzędna początkowa znajduje się poza obszarem mapy."
    }
    require(destination in this) {
        "Współrzędna końcowa znajduje się poza obszarem mapy."
    }

    val queue = PriorityQueue<Node>(
        11, compareBy { it.estimated },
    )
    val visited = mutableSetOf<Hexagon>()
    var last: Node? = null

    queue.add(Node(origin, spent = 0, previous = null))

    while (queue.isNotEmpty()) {
        val current = queue.poll()

        if (!visited.add(current.position)) {
            continue
        }
        if (current.position == destination) {
            last = current
            break
        }

        for (position in current.position.neighbors()) {
            if (position !in this || position in visited) {
                continue
            }

            val neighbor = this[position]

            if (neighbor.blocked) {
                continue
            }

            val total = current.spent + neighbor.cost
            queue.add(Node(position, spent = total, previous = current))
        }
    }

    if (last == null) {
        return null
    }

    val result = generateSequence(last) {
        it.previous
    }

    return result.map { it.position }
        .toList()
        .asReversed()
}

fun GameState.findPathBetween(
    origin: Hexagon,
    destination: Hexagon
): List<Hexagon>? {

    val terrainGrid = map.tiles

    val unitsByPosition = getAllUnits().groupBy {
        it.position
    }

    val projectedGrid = HexagonGrid.create(
        terrainGrid.width,
        terrainGrid.height
    ) { position ->

        ProjectedTile(
            position = position,
            terrain = terrainGrid[position],
            units = unitsByPosition[position].orEmpty()
        )
    }

    return projectedGrid.findPathBetween(origin, destination)
}
