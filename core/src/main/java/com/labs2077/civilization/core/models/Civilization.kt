package com.labs2077.civilization.core.models

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.events.CityFoundedEvent
import com.labs2077.civilization.core.api.events.CivilizationResourcesChangedEvent
import com.labs2077.civilization.core.api.events.LandOwnershipUpdatedEvent
import com.labs2077.civilization.core.api.events.UnitConsumedEvent
import com.labs2077.civilization.core.api.events.UnitDisbandedEvent
import com.labs2077.civilization.core.api.events.UnitSpawnedEvent
import com.labs2077.civilization.core.values.Color
import com.labs2077.civilization.core.values.id.CityId
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.values.id.UnitDefinitionId
import com.labs2077.civilization.core.values.id.UnitId
import kotlin.uuid.Uuid

class Civilization(
    val id: CivilizationId = CivilizationId(value = Uuid.random()),
    val player: Player,
    val color: Color,
    cities: List<City> = emptyList(),
    units: List<Unit> = emptyList(),
    resources: CivilizationResources = CivilizationResources(),
) {
    private val _cities = mutableMapOf<CityId, City>()
    private val _units = mutableMapOf<UnitId, Unit>()

    var resources: CivilizationResources = CivilizationResources()
        set(value) {
            require(!value.isNegative()) {
                "Zasoby cywilizacji muszą być nieujemne: $value."
            }
            field = value
        }

    init {
        cities.forEach(::add)
        units.forEach(::add)

        this.resources = resources
    }

    val cities: List<City> get() = _cities.values.toList()
    val units: List<Unit> get() = _units.values.toList()

    /** Cywilizacja upada, gdy straci wszystkie miasta i jednostki. */
    val isAlive: Boolean
        get() = units.isNotEmpty() || cities.isNotEmpty()

    /** Koszt utrzymania wszystkich jednostek na turę. */
    val upkeep: CivilizationResources
        get() = units.fold(CivilizationResources()) { accumulated, unit ->
            accumulated + unit.definition.upkeep
        }

    fun add(city: City) {
        require(city.civilization.id == this.id) {
            "Miasto należy do innej cywilizacji: ${city.civilization.id}."
        }
        require(city.id !in _cities) {
            "Miasto należy już do cywilizacji: ${city.id}."
        }
        _cities[city.id] = city
    }

    fun add(unit: Unit) {
        require(unit.civilization.id == this.id) {
            "Jednostka należy do innej cywilizacji: ${unit.civilization.id}."
        }
        require(unit.id !in _units) {
            "Jednostka należy już do cywilizacji: ${unit.id}."
        }
        _units[unit.id] = unit
    }

    fun remove(unitId: UnitId) {
        // TODO: Civilization.destroyUnit(): List<Event>
        _units.remove(unitId)
    }

    fun hasEnoughResources(amount: CivilizationResources): Boolean {
        return !(resources - amount).isNegative()
    }

    fun countUnitsOfType(typeId: UnitDefinitionId): Int {
        return _units.values.count { it.definition.id == typeId }
    }

    private fun removeUnit(unit: Unit) {
        require(unit.civilization.id == id) {
            "Jednostka należy do innej cywilizacji: ${unit.civilization.id}."
        }
        require(unit.id in _units) {
            "Jednostka nie należy już do cywilizacji: ${unit.id}."
        }

        _units.remove(unit.id)
    }

    fun deductResources(amount: CivilizationResources): List<Event> {
        require(!amount.isNegative()) {
            "Ilość zasobów cywilizacji do odjęcia nie może być ujemna: $amount."
        }
        require(hasEnoughResources(amount)) {
            "Cywilizacja nie posiada wystarczająco dużo zasobów: $amount (obecnie=$resources)."
        }

        resources -= amount

        return listOf(
            CivilizationResourcesChangedEvent(id, resources),
        )
    }

    fun grantResources(amount: CivilizationResources): Event {
        require(!amount.isNegative()) {
            "Ilość zasobów cywilizacji do odjęcia nie może być ujemna: $amount."
        }
        resources += amount

        return CivilizationResourcesChangedEvent(id, resources)
    }

    fun spawnUnit(unit: Unit): List<Event> {
        add(unit)

        return listOf(
            UnitSpawnedEvent(unit.id, unit.position),
        )
    }

    fun foundCity(city: City): List<Event> {
        add(city)

        val landOwnershipEvents = city.territory.map { land ->
            LandOwnershipUpdatedEvent(land, id)
        }

        return landOwnershipEvents + CityFoundedEvent(city.id, city.position)
    }

    fun consumeUnit(unit: Unit): List<Event> {
        removeUnit(unit)

        return listOf(
            UnitConsumedEvent(unit.id, unit.position)
        )
    }

    fun disbandUnit(unit: Unit): Event {
        removeUnit(unit)

        return UnitDisbandedEvent(unit.id, unit.position)
    }

    fun getVisibleArea(): Set<Hexagon> {
        val visibility = mutableSetOf<Hexagon>()

        for (city in cities) {
            visibility += city.visibleArea
        }
        for (unit in units) {
            visibility += unit.visibleArea
        }

        return visibility
    }
}
