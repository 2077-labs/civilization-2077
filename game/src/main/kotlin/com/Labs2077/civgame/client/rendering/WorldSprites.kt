package com.Labs2077.civgame.client.rendering

import com.Labs2077.civgame.client.units.UnitAnimation
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.values.id.UnitDefinitionId
import com.labs2077.civilization.core.views.CityView

/**
 * Jednostka w pozycji świata, która podczas ruchu może znajdować się między kafelkami.
 *
 * @property animationTime lokalny czas animacji (np. dla jednorazowego [UnitAnimation.ATTACK]);
 *           wartość `null` oznacza użycie globalnego zegara ekranu.
 * @property tintR mnożnik kanału czerwonego (efekt trafienia / podświetlenia).
 * @property tintG mnożnik kanału zielonego.
 * @property tintB mnożnik kanału niebieskiego.
 * @property tintA kanał alfa (zanikanie jednostki w trakcie animacji śmierci).
 */
class UnitSprite(
    val civilizationId: CivilizationId,
    val unitTypeId: UnitDefinitionId,
    val x: Float,
    val y: Float,
    val flipX: Boolean,
    val animation: UnitAnimation = UnitAnimation.IDLE,
    // Lokalny czas animacji jednostki
    val animationTime: Float? = null,
    // Kolor nakładki na jednostkę wykorzystywany póki co przy zaznaczaniu uderzenia jednostki
    val tintR: Float = 1f,
    val tintG: Float = 1f,
    val tintB: Float = 1f,
    val tintA: Float = 1f,
    val health: Int? = null,
    val maxHealth: Int? = null,
)

/** Udostępnia rendererowi dane miasta potrzebne do jego wyświetlenia */
class CitySprite(
    val city: CityView
) {
    val civilizationId: CivilizationId
        get() = city.civilizationId

    val level: Int
        get() = city.level.level

    val tile: Hexagon
        get() = city.position
}
