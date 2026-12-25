package com.labs2077.civilization.engine.future.systems.turn

import com.labs2077.civilization.core.models.City
import com.labs2077.civilization.core.models.Resources
import com.labs2077.civilization.core.models.TerrainMap

object ProductionCalculator {

    // TODO: Zastanowić się, czy city nie powinno posiadać referencji do terenów (terrain).
    //       Ta funkcja mogłaby wówczas zostać tam przeniesiona.
    fun calculateForCity(city: City, map: TerrainMap): Resources {
        val territory = city.territory - city.position
        val buildings = city.getBuildingTypes()

        val production = territory.fold(Resources()) { accumulated, position ->
            val definition = map.tiles[position].definition
            val production = definition.production.calculateProduction(buildings)

            accumulated + production
        }
        return production
    }
}
