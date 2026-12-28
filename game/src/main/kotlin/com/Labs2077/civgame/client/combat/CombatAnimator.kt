package com.Labs2077.civgame.client.combat

import com.Labs2077.civgame.client.rendering.HexLayout
import com.Labs2077.civgame.client.rendering.UnitSprite
import com.Labs2077.civgame.client.units.UnitAnimation
import com.badlogic.gdx.math.Vector2
import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.api.events.attack.UnitAttackedEvent
import com.labs2077.civilization.core.api.events.attack.UnitCounterAttackedEvent
import com.labs2077.civilization.core.api.events.attack.UnitDamagedEvent
import com.labs2077.civilization.core.api.events.attack.UnitDestroyedEvent
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.values.id.UnitDefinitionId
import com.labs2077.civilization.core.values.id.UnitId
import com.labs2077.civilization.core.views.UnitView

/** Zrzut danych jednostki sprzed mutacji stanu przez silnik. */
data class CombatUnitSnapshot(
    val unitId: UnitId,
    val civilizationId: CivilizationId,
    val unitTypeId: UnitDefinitionId,
    val worldX: Float,
    val worldY: Float,
)

fun UnitView.toCombatSnapshot(hexSize: Float): CombatUnitSnapshot {
    val unitWorldPosition = Vector2()
    HexLayout.axialToWorld(position, hexSize, unitWorldPosition)
    return CombatUnitSnapshot(
        unitId = id,
        civilizationId = civilizationId,
        unitTypeId = definition.id,
        worldX = unitWorldPosition.x,
        worldY = unitWorldPosition.y,
    )
}

/** Stan wizualny jednostki biorącej udział w walce. */
data class CombatUnitVisual(
    val unitId: UnitId,
    val civilizationId: CivilizationId,
    val unitTypeId: UnitDefinitionId,
    val worldX: Float,
    val worldY: Float,
    val animation: UnitAnimation,
    val animationTime: Float?,
    val flipX: Boolean,
    val hitFlash: Boolean,
    val alpha: Float,
)

fun CombatUnitVisual.toSprite(
    health: Int? = null, maxHealth: Int? = null
) = UnitSprite(
    civilizationId = civilizationId,
    unitTypeId = unitTypeId,
    x = worldX,
    y = worldY,
    flipX = flipX,
    animation = animation,
    animationTime = animationTime,
    tintR = 1f,
    tintG = if (hitFlash) 0.35f else 1f,
    tintB = if (hitFlash) 0.35f else 1f,
    tintA = alpha,
    health = health,
    maxHealth = maxHealth,
)

/** Unoszący się nad jednostką komunikat o otrzymanych obrażeniach. */
data class FloatingCombatText(
    val text: String, val worldX: Float, val worldY: Float, val alpha: Float
)

/** Zdarzenia dźwiękowe zsynchronizowane z fazami animacji walki. */
interface CombatAudioListener {
    fun onAttackStart(unitTypeId: UnitDefinitionId)
    fun onUnitHit(unitId: UnitId)
    fun onUnitDestroyed(unitId: UnitId)
}

/**
 * Odtwarza sekwencję zdarzeń walki zwróconych przez silnik z zachowaniem odstępów czasowych.
 * Istota problemu polega na tym, że nie chcemy od razu uruchamiać wszystkich animacji, bo wówczas
 * mogłoby dojść do sytuacji, w której jednostka zostaje zniszczona zanim zdąży się wyświetlić animacja ataku.
 *
 * Klasa musi też przechowywać lokalne kopie wizualne uczestników, dzięki czemu zniszczona jednostka pozostaje
 * widoczna do zakończenia animacji ataku, a następnie płynnie znika. W innym wypadku jednostka w czasie
 * obsługi danej komendy znika z silnika, a co za tym idzie z widoku gracza, zanim zdąży się wyświetlić
 * animacja ataku i śmierci.
 */
class CombatAnimator(
    private val attackDurationOf: (CivilizationId, UnitDefinitionId) -> Float,
    private val audioListener: CombatAudioListener? = null,
    private val onSequenceFinished: () -> Unit = {}
) {
    private companion object {
        const val MIN_ATTACK_DURATION = 0.45f
        const val COUNTER_ATTACK_DELAY = 0.18f
        const val DEATH_DURATION = 0.45f
        const val HIT_FLASH_DURATION = 0.18f
        const val IMPACT_PROGRESS = 0.5f
        const val FLOATING_TEXT_DURATION = 0.9f
        const val FLOATING_TEXT_RISE_WORLD_UNITS = 2.2f
    }

    /** Pojedynczy krok animacji walki. */
    private sealed interface Step {
        val duration: Float

        data class Strike(
            val attackerId: UnitId,
            val targetId: UnitId,
            val damageEvent: UnitDamagedEvent?,
            override val duration: Float,
        ) : Step

        data class Pause(override val duration: Float) : Step

        data class Destroy(
            val unitId: UnitId,
            override val duration: Float,
        ) : Step
    }

    private class UnitTrack(snapshot: CombatUnitSnapshot) {
        val unitId = snapshot.unitId
        val civilizationId = snapshot.civilizationId
        val unitTypeId = snapshot.unitTypeId
        val worldX = snapshot.worldX
        val worldY = snapshot.worldY

        var animation = UnitAnimation.IDLE
        var animationTime: Float? = null
        var flipX = false
        var hitFlashRemaining = 0f
        var alpha = 1f
        var removed = false

        fun toVisual() = CombatUnitVisual(
            unitId = unitId,
            civilizationId = civilizationId,
            unitTypeId = unitTypeId,
            worldX = worldX,
            worldY = worldY,
            animation = animation,
            animationTime = animationTime,
            flipX = flipX,
            hitFlash = hitFlashRemaining > 0f,
            alpha = alpha,
        )
    }

    private class ActiveText(
        val text: String,
        val startX: Float,
        val startY: Float,
    ) {
        var elapsed = 0f
    }

    private val tracks = LinkedHashMap<UnitId, UnitTrack>()

    /** Kolejka kroków animacji do odtworzenia. */
    private val steps = ArrayDeque<Step>()
    private val activeTexts = ArrayList<ActiveText>()

    private var currentStep: Step? = null
    private var stepElapsed = 0f
    private var impactTriggered = false

    /** Będziemy chcieli blokować wszelkie możliwe akcje dopóki nie zakończy się odtwarzanie całej walki. */
    val isPlaying: Boolean
        get() = currentStep != null || steps.isNotEmpty()

    /** Dodaje zdarzenia jednej walki do kolejki odtwarzania. */
    fun play(events: Collection<Event>, snapshots: Map<UnitId, CombatUnitSnapshot>) {
        snapshots.forEach { (id, snapshot) ->
            tracks.putIfAbsent(id, UnitTrack(snapshot))
        }

        val list = events.toList()
        var i = 0
        while (i < list.size) {
            when (val event = list[i]) {
                is UnitAttackedEvent -> {
                    // W przypadku zdarzenia wykonania ataku zawsze spodziewamy się, że w kolejnym
                    // zdarzeniu będzie opisany efekt ataku (a przynajmniej tak zaprojektowałem handler).
                    val dmg =
                        (list.getOrNull(i + 1) as? UnitDamagedEvent)?.takeIf { it.unitId == event.targetedUnitId }
                    if (dmg != null) i++
                    steps.addLast(
                        Step.Strike(
                            attackerId = event.attackingUnitId,
                            targetId = event.targetedUnitId,
                            damageEvent = dmg,
                            duration = resolveAttackDuration(event.attackingUnitId),
                        )
                    )
                }

                is UnitCounterAttackedEvent -> {
                    // Krótki odstęp przed kontratakiem, żeby wyraźnie oddzielić oba ciosy.
                    steps.addLast(Step.Pause(COUNTER_ATTACK_DELAY))
                    // Pozyskiwanie obrażeń kontrataku w tym samym stylu co przy ataku.
                    val dmg =
                        (list.getOrNull(i + 1) as? UnitDamagedEvent)?.takeIf { it.unitId == event.targetedUnitId }
                    if (dmg != null) i++
                    steps.addLast(
                        Step.Strike(
                            attackerId = event.attackingUnitId,
                            targetId = event.targetedUnitId,
                            damageEvent = dmg,
                            duration = resolveAttackDuration(event.attackingUnitId),
                        )
                    )
                }

                is UnitDestroyedEvent -> {
                    steps.addLast(Step.Destroy(event.unitId, DEATH_DURATION))
                }
            }
            i++
        }

        if (currentStep == null) {
            advanceToNextStep()
        }
    }

    /** Aktualizuje zegary kroków animacji i unoszących się liczb obrażeń (do wywołania w GameScreen.update()). */
    fun update(delta: Float) {
        tracks.values.forEach { track ->
            if (track.hitFlashRemaining > 0f) {
                track.hitFlashRemaining = (track.hitFlashRemaining - delta).coerceAtLeast(0f)
            }
        }

        val textIterator = activeTexts.iterator()
        while (textIterator.hasNext()) {
            val item = textIterator.next()
            item.elapsed += delta
            // Komunikaty o zadanych obrażeniach znikają po pewnym czasie, żeby nie zaśmiecały ekranu.
            if (item.elapsed >= FLOATING_TEXT_DURATION) {
                textIterator.remove()
            }
        }

        val step = currentStep ?: return
        stepElapsed += delta

        when (step) {
            is Step.Strike -> {
                tracks[step.attackerId]?.animationTime = stepElapsed

                // W połowie animacji ataku wywołujemy efekt trafienia, aby dać wrażenie, że cios
                // został zadany w trakcie animacji ataku, a nie po jej zakończeniu.
                // IMPACT_PROGRESS = 0.5f decyduje o tym, w którym momencie animacji ataku wywołujemy efekt trafienia.
                if (!impactTriggered && stepElapsed >= step.duration * IMPACT_PROGRESS) {
                    impactTriggered = true
                    triggerImpact(step)
                }

                if (stepElapsed >= step.duration) {
                    tracks[step.attackerId]?.apply {
                        animation = UnitAnimation.IDLE
                        animationTime = null
                    }
                    advanceToNextStep()
                }
            }

            is Step.Pause -> {
                if (stepElapsed >= step.duration) {
                    advanceToNextStep()
                }
            }

            is Step.Destroy -> {
                val track = tracks[step.unitId]
                val progress = (stepElapsed / step.duration).coerceIn(0f, 1f)
                track?.alpha = 1f - progress

                if (stepElapsed >= step.duration) {
                    track?.removed = true
                    advanceToNextStep()
                }
            }
        }
    }

    /** Zwraca nadpisanie wizualne dla żywej jednostki uczestniczącej w walce. */
    fun visualFor(unitId: UnitId): CombatUnitVisual? =
        tracks[unitId]?.takeUnless { it.removed }?.toVisual()

    /**
     * Zwraca jednostki już usunięte z modelu silnika, które wciąż czekają na zakończenie
     * animacji ataku lub są w trakcie animacji śmierci.
     */
    fun phantomVisuals(liveUnitIds: Set<UnitId>): List<CombatUnitVisual> =
        tracks.values.filter { !it.removed && it.unitId !in liveUnitIds }.map { it.toVisual() }

    /** Zwraca aktualne unoszące się komunikaty obrażeń do narysowania w przestrzeni świata. */
    fun floatingTexts(): List<FloatingCombatText> = activeTexts.map { item ->
        val progress = (item.elapsed / FLOATING_TEXT_DURATION).coerceIn(0f, 1f)
        FloatingCombatText(
            text = item.text,
            worldX = item.startX,
            worldY = item.startY + progress * FLOATING_TEXT_RISE_WORLD_UNITS,
            alpha = 1f - progress,
        )
    }

    private fun advanceToNextStep() {
        stepElapsed = 0f
        impactTriggered = false
        val next = steps.removeFirstOrNull()
        currentStep = next

        if (next == null) {
            tracks.clear()
            onSequenceFinished()
            return
        }

        when (next) {
            is Step.Strike -> {
                val attacker = tracks[next.attackerId]
                val target = tracks[next.targetId]
                if (attacker != null && target != null) {
                    val dx = target.worldX - attacker.worldX
                    if (dx < -0.01f) attacker.flipX = true
                    else if (dx > 0.01f) attacker.flipX = false
                }
                attacker?.apply {
                    animation = UnitAnimation.ATTACK
                    animationTime = 0f
                    audioListener?.onAttackStart(unitTypeId)
                }
            }

            is Step.Destroy -> {
                audioListener?.onUnitDestroyed(next.unitId)
            }

            is Step.Pause -> Unit
        }
    }

    /** Wywołuje efekt trafienia jednostki w wyniku ataku. */
    private fun triggerImpact(step: Step.Strike) {
        val target = tracks[step.targetId] ?: return
        target.hitFlashRemaining = HIT_FLASH_DURATION
        audioListener?.onUnitHit(step.targetId)

        val dmg = step.damageEvent ?: return
        activeTexts += ActiveText(
            text = "-${dmg.damage}",
            startX = target.worldX,
            startY = target.worldY,
        )
    }

    private fun resolveAttackDuration(unitId: UnitId): Float {
        val track = tracks[unitId] ?: return MIN_ATTACK_DURATION
        return attackDurationOf(track.civilizationId, track.unitTypeId).coerceAtLeast(
            MIN_ATTACK_DURATION
        )
    }
}
