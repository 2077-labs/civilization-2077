package com.labs2077.civilization.engine.projection.vision

import com.labs2077.civilization.core.models.Hexagon

class Vision {

    var visible = setOf<Hexagon>()
        private set

    fun advance(next: Set<Hexagon>): Delta {
        val before = visible

        visible = next.toSet()

        return Delta(before, after = next)
    }

    data class Delta(val before: Set<Hexagon>, val after: Set<Hexagon>) {
        val disappeared by lazy { before - after }
        val appeared by lazy { after - before }
    }
}
