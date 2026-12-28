package com.Labs2077.civgame.client.combat

import com.Labs2077.civgame.client.assets.GameAssets
import com.Labs2077.civgame.client.assets.audio.AudioCue
import com.Labs2077.civgame.client.assets.audio.GameAudio
import com.Labs2077.civgame.client.assets.audio.LoopSource
import com.labs2077.civilization.core.values.id.UnitDefinitionId
import com.labs2077.civilization.core.values.id.UnitId

/**
 * Domyślna implementacja [CombatAudioListener] spinająca zdarzenia [CombatAnimator] z [GameAudio].
 *
 * Dobiera odpowiedni dźwięk wystrzału na podstawie typu atakującej jednostki
 * oraz zatrzymuje jej ewentualne zapętlone dźwięki w chwili zniszczenia.
 */
class GameCombatAudio(
    private val audio: GameAudio,
    private val volume: Float = GameAudio.DEFAULT_COMBAT_SOUND_VOLUME,
    private val assets: GameAssets
) : CombatAudioListener {

    override fun onAttackStart(unitTypeId: UnitDefinitionId) {
        audio.play(assets.determineAttackStartSound(unitTypeId), volume)
    }

    override fun onUnitHit(unitId: UnitId) {
        audio.play(AudioCue.UNIT_HIT, volume)
    }

    override fun onUnitDestroyed(unitId: UnitId) {
        // Zatrzymujemy pętle jednostki (np. silnik czołgu), żeby nie grały po jej zniszczeniu.
        audio.stopLoopsOf(LoopSource.Unit(unitId))
        audio.play(AudioCue.EXPLOSION, volume)
    }
}
