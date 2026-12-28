//package com.Labs2077.civgame.client.ui.city
//
//import com.labs2077.civilization.core.models.BuildingDefinition
//import com.labs2077.civilization.core.models.BuildingRuleset
//import com.labs2077.civilization.core.models.GameState
//import com.labs2077.civilization.core.models.Resources
//import com.labs2077.civilization.core.models.UnitDefinition
//import com.labs2077.civilization.core.models.UnitRuleset
//import com.labs2077.civilization.core.views.DetailedCityView
//
///**
// * Określa status dostępności budynku lub jednostki w oknie miasta.
// */
//sealed interface Availability {
//    /** Pozycja spełnia wszystkie wymagania i może zostać od razu wykonana. */
//    data object Available : Availability
//
//    /** Budynek tego typu znajduje się już w mieście. */
//    data object AlreadyBuilt : Availability
//
//    /** Brakuje wymaganych budynków poprzedzających (lista ich nazw wyświetlanych). */
//    data class MissingBuildings(val names: List<String>) : Availability
//
//    /** Brakuje zasobów do pokrycia kosztu (przechowuje konkretny deficyt). */
//    data class InsufficientResources(val missing: Resources) : Availability
//
//    /** Cywilizacja osiągnęła maksymalny limit jednostek tego typu. */
//    data class LimitReached(val current: Int, val max: Int) : Availability
//
//    /** Na polu centrum miasta stoi już inna jednostka, co blokuje rekrutację. */
//    data object SpawnTileOccupied : Availability
//}
//
///**
// * Zwraca priorytet sortowania statusu dostępności na liście ofert
// * (od pozycji gotowych do wykonania, przez zablokowane zasobami, po brakujące budynki i zbudowane).
// */
//private fun Availability.sortPriority(): Int = when (this) {
//    Availability.Available -> 0
//    Availability.SpawnTileOccupied -> 1
//    is Availability.InsufficientResources -> 2
//    is Availability.MissingBuildings -> 3
//    is Availability.LimitReached -> 4
//    Availability.AlreadyBuilt -> 5
//}
//
///** Pozycja budynku przygotowana do wyświetlenia na liście w [CityWindow]. */
//data class BuildingOffer(
//    val definition: BuildingDefinition,
//    val availability: Availability,
//)
//
///**
// * Pozycja jednostki przygotowana do wyświetlenia na liście w [CityWindow].
// *
// * @property currentCount aktualna liczba jednostek tego typu posiadanych przez cywilizację.
// */
//data class UnitOffer(
//    val definition: UnitDefinition,
//    val currentCount: Int,
//    val availability: Availability,
//)
//
///**
// * Model prezentacji dla okna miasta ([CityWindow]).
// */
//class CityWindowModel(
//    private val buildingRuleset: BuildingRuleset,
//    private val unitRuleset: UnitRuleset
//) {
//    /**
//     * Buduje posortowaną listę ofert budynków dla wskazanego miasta
//     * (najpierw wg priorytetu dostępności, następnie alfabetycznie).
//     */
//    fun buildingOffers(/*city: City, civ: Civilization*/): List<BuildingOffer> =
//        buildingRuleset.definitions.values
//            .map { def -> BuildingOffer(def, /*evaluateBuilding(def, city, civ)*/ Availability.Available) }
//            .sortedWith(
//                compareBy<BuildingOffer> { it.availability.sortPriority() }
//                    .thenBy { it.definition.displayName }
//            )
//
//    /**
//     * Buduje posortowaną listę ofert jednostek dla wskazanego miasta
//     * (najpierw wg priorytetu dostępności, następnie alfabetycznie).
//     */
//    fun unitOffers(/*city: City, civ: Civilization, state: GameState*/): List<UnitOffer> =
//        unitRuleset.definitions.values
//            .map { def ->
////                val count = civilization.units.count { it.definition.id == def.id }
//                UnitOffer(def, 42, /*evaluateUnit(def, count, city, civ, state)*/ Availability.Available)
//            }
//            .sortedWith(
//                compareBy<UnitOffer> { it.availability.sortPriority() }
//                    .thenBy { it.definition.displayName }
//            )
//
//    /** Oblicza łączny przychód zasobów miasta na turę na podstawie aktualnego stanu mapy. */
//    fun cityIncome(city: DetailedCityView, state: GameState): Resources {
//        return city.income
//    }
//
////    /**
////     * Ocenia, czy dany budynek może zostać postawiony w mieście.
////     * Kolejność sprawdzeń: duplikat -> wymagane budynki -> zasoby.
////     */
////    private fun evaluateBuilding(
////        def: BuildingDefinition,
////        city: City,
////        civ: Civilization
////    ): Availability {
////        // W jednym mieście może stać maksymalnie jeden budynek danego typu.
////        if (city.hasBuildingOfType(def.id)) return Availability.AlreadyBuilt
////
////        def.requiredBuildingTypeIds.cityMissingBuildingNames(city, buildingRuleset)
////            ?.let {
////                return Availability.MissingBuildings(it)
////            }
////
////        // Sprawdzamy, czy żywność miasta oraz skarbiec cywilizacji pokrywają koszt.
////        val missing = def.cost.missingFrom(city.resources, civ.resources)
////        if (!missing.isEmpty) return Availability.InsufficientResources(missing)
////
////        return Availability.Available
////    }
////
////    /**
////     * Ocenia, czy jednostka danego typu może zostać zrekrutowana w mieście.
////     * Kolejność sprawdzeń: wymagane budynki -> limit cywilizacji -> wolne pole miasta -> zasoby.
////     */
////    private fun evaluateUnit(
////        def: UnitDefinition,
////        currentCount: Int,
////        city: City,
////        civ: Civilization,
////        state: GameState,
////    ): Availability {
////        def.requiredBuildingTypeIds.cityMissingBuildingNames(city, buildingRuleset)
////            ?.let {
////                return Availability.MissingBuildings(it)
////            }
////
////        val limit = def.limitPerCivilization
////        if (limit != null && currentCount >= limit) {
////            return Availability.LimitReached(currentCount, limit)
////        }
////
////        // Jednostka pojawia się na polu miasta, więc nie może na nim stać żadna inna jednostka.
////        val occupied = state.civilizations.any { c -> c.units.any { it.position == city.position } }
////        if (occupied) return Availability.SpawnTileOccupied
////
////        val missing = def.cost.missingFrom(city.resources, civ.resources)
////        if (!missing.isEmpty) return Availability.InsufficientResources(missing)
////
////        return Availability.Available
////    }
//}
