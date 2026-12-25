package com.labs2077.civilization.engine.future.systems.turn

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.models.Civilization
import com.labs2077.civilization.core.models.CivilizationResources
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.engine.Rules
import com.labs2077.civilization.engine.handlers.shared.currentCivilization
import kotlin.random.Random
import com.labs2077.civilization.engine.future.systems.turn.ProductionCalculator.calculateForCity as calculateProductionForCity

internal class TurnSystem(
    private val rules: Rules,
    private val state: GameState,
    private val random: Random = Random,
) {

    fun moveToNextTurn(): List<Event> = buildList {
        addAll(endCurrentTurn(state.currentCivilization))
        state.turn.next()
        addAll(startCurrentTurn(state.currentCivilization))
    }

    @Suppress("unused")
    private fun endCurrentTurn(civilization: Civilization): List<Event> {
        return emptyList()
    }

    private fun startCurrentTurn(civilization: Civilization) = buildList {
        addAll(collectProduction(civilization))
        addAll(levelUpCities(civilization))
        addAll(processUnitUpkeep(civilization))
        addAll(refreshUnits(civilization))
    }

    private fun collectProduction(civilization: Civilization) = buildList {
        var resources = CivilizationResources()

        for (city in civilization.cities) {
            val production = calculateProductionForCity(city, state.map)

            add(city.grantResources(production.city))
            resources += production.civilization
        }

        add(civilization.grantResources(resources))
    }

    private fun levelUpCities(civilization: Civilization) = buildList {
        for (city in civilization.cities) {
            if (!city.canLevelUp()) {
                continue
            }

            val nextCityLevel = rules.cityLevelRuleset //
                .findNextLevel(current = city.level) ?: continue

            add(city.levelUp(nextCityLevel))
        }
    }

    private fun processUnitUpkeep(civilization: Civilization) = buildList {
        val units = civilization.units.shuffled(random)
        var resources = civilization.resources

        for (unit in units) {
            val remaining = resources - unit.definition.upkeep

            if (remaining.isNegative()) {
                add(civilization.disbandUnit(unit))
            } else {
                resources = remaining
            }
        }

        val cost = civilization.resources - resources
        addAll(civilization.deductResources(cost))
    }

    private fun refreshUnits(civilization: Civilization): List<Event> {
        return civilization.units.flatMap { it.refresh() }
    }
}
