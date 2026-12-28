package com.labs2077.civilization.core.models

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.events.BuildingConstructedEvent
import com.labs2077.civilization.core.api.events.CityLevelUpEvent
import com.labs2077.civilization.core.api.events.CityResourcesChangedEvent
import com.labs2077.civilization.core.polyfill.derived
import com.labs2077.civilization.core.values.id.BuildingDefinitionId
import com.labs2077.civilization.core.values.id.BuildingId
import com.labs2077.civilization.core.values.id.CityId
import kotlin.properties.Delegates
import kotlin.uuid.Uuid

class City(
    val id: CityId = CityId(value = Uuid.random()),
    val civilization: Civilization,
    name: String,
    level: CityLevelDefinition,
    val position: Hexagon,
    resources: CityResources = CityResources(),
    territory: Set<Hexagon> = emptySet(),
    buildings: List<Building> = emptyList(),
    private var totalResources: CityResources = resources,
) {
    companion object {
        const val DEFAULT_NAME = "Miasto"
    }

    var name: String = ""
        set(value) {
            require(value.isNotBlank()) {
                "Nazwa miasta nie może być pusta."
            }
            field = value
        }

    var level: CityLevelDefinition = level
        set(value) {
            require(value.level >= field.level) {
                "Miasto nie może awansować na niższy poziom: ${value.level} (obecnie ${field.level})."
            }
            require(value.level <= field.level + 1) {
                "Miasto może awansować jedynie na poziom o 1 większy: ${value.level} (obecnie ${field.level})."
            }
            require(canLevelUp()) {
                "Miasto nie posiada wymaganej ilości zasobów do awansu na kolejny poziom: ${field.levelUpRequirement} (obecnie ${resources})."
            }
            field = value
        }

    var resources: CityResources = CityResources()
        set(value) {
            require(!value.isNegative()) {
                "Zasoby miasta muszą być nieujemne: $value."
            }
            field = value
        }

    private val _territory = (territory + position).toMutableSet()
    private val _buildings = mutableMapOf<BuildingId, Building>()

    init {
        this.name = name
        this.resources = resources

        // TODO: Check if city territory is consistent (does not have gaps).
        buildings.forEach(::addBuilding)
    }

    val territory: Set<Hexagon> get() = _territory.toSet()
    val buildings: List<Building> get() = _buildings.values.toList()

    // Miasto widzi całe swoje terytorium oraz jeden dodatkowy rządek kafelków.
    val visibleArea by Delegates.derived({ _territory }) { it ->
        val visible = it.flatMapTo(mutableSetOf()) {
            it.neighbors()
        }
        // Dla miasta złożonego z minimum dwóch kafelków, każdy z nich jest sąsiadem innego,
        // dlatego `land.neighbors()` pokryje automatycznie również całe jego terytorium.
        // Jedynym wyjątkiem jest miasto zawierające tylko jeden kafelek (środek
        // nie ma sąsiadów) - stąd `+ position`.
        visible + position
    }

    fun add(land: Hexagon) {
        require(land !in territory) {
            "Ziemia należy już do terytorium miasta: $land."
        }
        require(territory.size < level.maximumTerritorySize) {
            "Miasto posiada już maksymalną ilość ziemi dla swojego poziomu."
        }
        require(land.isWithinAllowedDistanceFromCityCenter()) {
            "Odległość ziemi od środka miasta nie może przekraczać jego promienia: ${level.maximumCityRadius}."
        }
        require(checkLandBordersTerritory(land)) {
            "Ziemia musi przylegać do terytorium miasta: $land."
        }
        _territory.add(land)
    }

    /** Sprawdza, czy możliwy jest awans na kolejny poziom miasta na postawie zgromadzonej żywności. */
    fun canLevelUp(): Boolean {
        return (level.levelUpRequirement ?: return false) < totalResources
    }

    /** Pobiera typy budynków w mieście. */
    fun getBuildingTypes(): Set<BuildingDefinitionId> {
        return _buildings.values.mapTo(mutableSetOf()) { it.definition.id }
    }

    /** Sprawdza, czy miasto zawiera budynki danego typu. */
    fun hasBuildingOfType(type: BuildingDefinitionId): Boolean {
        return _buildings.values.any { it.definition.id == type }
    }

    /** Sprawdza, czy miasto zawiera wszystkie budynki wskazanych typów. */
    fun hasAllBuildingsOfType(requiredTypes: Collection<BuildingDefinitionId>): Boolean {
        val missingBuildingTypes = requiredTypes.toSet() - getBuildingTypes()
        return missingBuildingTypes.isEmpty()
    }

    /** Sprawdza, czy miasto zawiera budynki posiadające daną funkcjonalność. */
    fun hasBuildingWithFeature(feature: BuildingFeature): Boolean {
        return _buildings.values.any { feature in it.definition.features }
    }

    /** Sprawdza, czy miasto posiada nie mniej niż wskazaną ilość zasobów. */
    fun hasEnoughResources(amount: CityResources): Boolean {
        return !(resources - amount).isNegative()
    }

    /** Odejmuje miastu zasoby, jednocześnie generując zdarzenia. */
    fun deductResources(amount: CityResources): List<Event> {
        require(!amount.isNegative()) {
            "Ilość zasobów miasta do odjęcia nie może być ujemna: $amount."
        }
        require(hasEnoughResources(amount)) {
            "Miasto nie posiada wystarczająco dużo zasobów: $amount (obecnie=$resources)."
        }

        resources -= amount

        return listOf(
            CityResourcesChangedEvent(id, resources, civilization.id),
        )
    }

    fun grantResources(amount: CityResources): Event {
        require(!amount.isNegative()) {
            "Ilość zasobów cywilizacji do odjęcia nie może być ujemna: $amount."
        }

        resources += amount
        totalResources += amount

        return CityResourcesChangedEvent(id, resources, civilization.id)
    }

    fun levelUp(next: CityLevelDefinition): Event {
        require(canLevelUp()) {
            "Miasto nie posiada wystarczającej ilości zasobów, aby awansować na kolejny poziom: ${level.levelUpRequirement} (obecnie=$totalResources)."
        }
        level = next

        return CityLevelUpEvent(id, level, civilization.id)
    }

    /** Dodaje do miasta budynek. */
    private fun addBuilding(building: Building) {
        require(building.city.id == this.id) {
            "Budynek należy do innego miasta: ${building.city.id}."
        }
        require(building.id !in _buildings) {
            "Budynek należy już do miasta: ${building.id}."
        }
        require(!hasBuildingOfType(building.definition.id)) {
            "Budynek tego typu należy już do miasta: ${building.definition.id}."
        }

        _buildings[building.id] = building
    }

    /** Buduje w mieście budynek. */
    fun constructBuilding(building: Building): List<Event> {
        addBuilding(building)

        return listOf(
            BuildingConstructedEvent(building.id, this.id, civilization.id)
        )
    }

    /**
     * Oblicza łączny przychód zasobów miasta na turę
     * (produkcja centurm miasta + produkcja pól terytorium z uwzględnieniem efektów budynków).
     */
    fun calculateProduction(map: TerrainMap): Resources {
        val buildingTypes = getBuildingTypes()
        val tilesProduction = territory
            // Z centralnego pola miasta nie pobiera się produkcji, ponieważ jest ona już uwzględniona w produkcji miasta.
            .filter { it != position }.fold(Resources()) { acc, hex ->
                acc + map.tiles[hex].definition.production.calculateProduction(buildingTypes)
            }
        return level.centerProduction + tilesProduction
    }

    /** Sprawdza, czy wskazany kawałek ziemi graniczy z terytorium miasta. */
    private fun checkLandBordersTerritory(land: Hexagon): Boolean {
        return _territory.any { land in it.neighbors() }
    }

    /** Oblicza terytorium, które może zostać przez miasto zajęte.
     * Nie sprawdza natomiast, czy ziemia jest już zajęta przez innego gracza, lub czy jej przejęcie jest w ogóle możliwe. */
    private fun getClaimableLand(): Set<Hexagon> {
        val claimable = mutableSetOf<Hexagon>()

        if (territory.size >= level.maximumTerritorySize) {
            return claimable
        }

        // Dostępne terytorium może zawierać jedynie ziemię bezpośrednio przyległą do obszaru zajętego przez miasto.
        _territory.forEach { claimable.addAll(it.neighbors()) }
        // Dostępne terytorium nie może zawierać obszaru zajętego już przez miasto.
        _territory.forEach { claimable.remove(it) }

        claimable.removeIf { !it.isWithinAllowedDistanceFromCityCenter() }

        return claimable
    }

    private fun Hexagon.isWithinAllowedDistanceFromCityCenter(): Boolean {
        return distanceTo(position) <= level.maximumCityRadius
    }
}
