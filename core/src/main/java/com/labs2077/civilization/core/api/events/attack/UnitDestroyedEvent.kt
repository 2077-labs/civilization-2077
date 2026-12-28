package com.labs2077.civilization.core.api.events.attack

import com.labs2077.civilization.core.api.Audience
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.Location
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.values.id.UnitId

// TODO: Czy tym zdarzeniem oznaczamy wszystkie zniknięcia jednostki (śmierć w walce, zużycie - np. przy budowniczych), czy tylko w walce?
//       Jeżeli to pierwsze, to przydałoby się to przenieść do wspólnych zdarzeń jednostki (core.api.events), lub jakiś nowy package.
/**
 * Jednostka [unitId] została zniszczona i usunięta z gry.
 *
 * @param position pole, na którym jednostka została zniszczona (jednostka nie istnieje już w stanie gry).
 * @param destroyedBy jednostka, która zadała śmiertelne obrażenia.
 */
data class UnitDestroyedEvent(
    val unitId: UnitId,
    val position: Hexagon,
    val destroyedBy: UnitId,
) : Event {
    override val audience = Audience.Public
    override val location = Location.Exact(position)
}
