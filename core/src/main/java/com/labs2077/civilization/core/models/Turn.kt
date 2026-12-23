package com.labs2077.civilization.core.models

class Turn(private val civilizations: List<Civilization>, turn: Int = 0) {

    init {
        require(civilizations.isNotEmpty()) {
            "Musi istnieć co najmniej jedna cywilizacja."
        }
    }

    val round: Int
        get() = turn / civilizations.size

    var turn = turn
        private set

    val civilization: Civilization
        get() = civilizations[turn % civilizations.size]

    fun next() {
        turn += 1
    }
}
