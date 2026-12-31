package com.labs2077.civilization.core.models

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.events.UnitHealthUpdatedEvent
import com.labs2077.civilization.core.api.events.UnitMovedEvent
import com.labs2077.civilization.core.api.events.UnitMovementUpdatedEvent
import com.labs2077.civilization.core.api.events.UnitRefreshedEvent
import com.labs2077.civilization.core.api.events.attack.UnitDamagedEvent
import com.labs2077.civilization.core.polyfill.derived
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.values.id.UnitId
import kotlin.properties.Delegates
import kotlin.uuid.Uuid

class Unit(
    val id: UnitId = UnitId(value = Uuid.random()),
    val definition: UnitDefinition,
    val civilization: Civilization,
    position: Hexagon,
    health: Int = definition.health,
    movement: Int = definition.movement,
) {
    var position: Hexagon = position
        private set

    var health: Int = 0
        private set(value) {
            field = value.coerceIn(0..definition.health)
        }

    var movement: Int = 0
        private set(value) {
            field = value.coerceIn(0..definition.movement)
        }

    init {
        this.health = health
        this.movement = movement
    }

    // TODO: Przy wprowadzaniu warunków pogodowych, należy
    //       dodać do jednostek pole vision (tak samo jak teraz jest movement),
    //       a następnie w visibleTiles ustawić source na { position to vision }.

    val visibleArea: Set<Hexagon> by Delegates.derived(source = { this.position }) {
        it.area(distance = definition.vision)
    }

    var hasMovedThisTurn: Boolean = false
        private set

    var hasAttackedThisTurn: Boolean = false
        private set

    val isAlive: Boolean
        get() = health > 0

    /**
     * Zadaje jednostce obrażenia. Punkty życia nie spadają poniżej zera,
     * a zdarzenie zawiera faktycznie zadane obrażenia.
     *
     * !!!Usunięcie zniszczonej jednostki z cywilizacji należy do obsługi polecenia!!!
     */
    fun takeDamage(damage: Int, attackerOwnerId: CivilizationId): List<Event> {
        require(damage >= 0) {
            "Obrażenia muszą być nieujemne: $damage."
        }
        require(isAlive) {
            "Jednostka została już zniszczona: $id."
        }

        health -= damage

        return listOf(
            UnitDamagedEvent(id, damage, attackerOwnerId, civilization.id),
            UnitHealthUpdatedEvent(id, position, health),
        )
    }

    /** Oznacza, że jednostka wykonała w tej turze atak. */
    // TODO: Można chyba przerobić na getter (return this.movement < definition.movement)?
    fun markAttacked() {
        hasAttackedThisTurn = true
    }

    fun moveTo(destination: Hexagon): List<Event> {
        val source = position

        position = destination
        hasMovedThisTurn = true

        return listOf(
            UnitMovedEvent(id, source, destination),
        )
    }

    fun hasEnoughMovementPoints(amount: Int): Boolean {
        return movement >= amount
    }

    fun deductMovementPoints(amount: Int): List<Event> {
        require(amount >= 0) {
            "Koszt punktów ruchu musi być dodatni: $amount."
        }
        require(hasEnoughMovementPoints(amount)) {
            "Jednostka posiada niewystarczającą ilość punków ruchu: $id (jest = $movement, wymagane = $amount)."
        }

        movement -= amount

        return listOf(
            UnitMovementUpdatedEvent(id, movement, civilization.id)
        )
    }

    private fun refreshMovementPoints(): Event {
        movement = definition.movement

        return UnitMovementUpdatedEvent(id, movement, civilization.id)
    }

    private fun resetTurnFlags() {
        hasMovedThisTurn = false
        hasAttackedThisTurn = false
    }

    /**
     * Przygotowuje jednostkę do kolejnej tury.
     */
    fun refresh() = buildList {
        add(refreshMovementPoints())
        resetTurnFlags()

        add(UnitRefreshedEvent(id, civilization.id))
    }
}
