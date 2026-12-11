package com.labs2077.civilization.core.services.navigation

import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.models.Terrain
import com.labs2077.civilization.core.models.Unit
import java.util.PriorityQueue

// TODO: To będzie wykorzystane przy mgle wojny.
data class ProjectedTile(
    val position: Hexagon,
    val terrain: Terrain,
    val units: List<Unit>,
) {
    /** Sprawdza, czy dane pole jest przekraczalne. */
    val passable: Boolean
        get() = terrain.definition.passable

    /** Sprawdza, czy na danym polu znajduje się jednostka. */
    val occupied: Boolean
        get() = units.isNotEmpty()

    /** Koszt ruchu podczas wchodzenia na pole. */
    val cost: Int
        get() = terrain.definition.movementCost

    /** Sprawdza, czy dane pole jest nieprzekraczalne, lub czy znajdują się na nim jednostki. */
    val blocked
        get() = !passable || occupied
}

fun HexagonGrid<ProjectedTile>.findMovementRange(
    origin: Hexagon, max: Int,
): Set<Hexagon> {
    class Node(val position: Hexagon, val spent: Int)

    require(origin in this) {
        "Współrzędna znajduje się poza obszarem mapy."
    }
    require(max >= 0) {
        "Ilość punktów ruchu musi być nieujemna."
    }

    val queue = PriorityQueue<Node>(
        11, compareBy { it.spent },
    )
    val visited = mutableSetOf<Hexagon>()

    queue.add(Node(origin, spent = 0))

    while (queue.isNotEmpty()) {
        val current = queue.poll()

        if (!visited.add(current.position)) {
            continue
        }

        for (position in current.position.neighbors()) {
            if (position !in this || position in visited) {
                continue
            }

            val neighbor = this[position]

            if (neighbor.blocked || current.spent + neighbor.cost > max) {
                continue
            }

            queue.add(Node(position, current.spent + neighbor.cost))
        }
    }

    return visited
}
