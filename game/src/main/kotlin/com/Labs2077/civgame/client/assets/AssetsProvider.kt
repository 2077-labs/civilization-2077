package com.Labs2077.civgame.client.assets

import com.Labs2077.civgame.client.assets.audio.AudioCue
import com.Labs2077.civgame.client.assets.audio.SfxId
import com.Labs2077.civgame.client.decoration.DecorationId
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.graphics.g2d.Animation
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.utils.Array
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.values.id.TerrainDefinitionId
import com.labs2077.civilization.core.values.id.UnitDefinitionId

interface AssetProvider {

    fun icon(id: String): TextureRegion
    fun buildingIcon(id: String): TextureRegion
    fun resourceIcon(id: String): TextureRegion
    fun uiIcon(id: String): TextureRegion
    fun uiFrames(id: String): Array<out TextureRegion>

    fun uiAnimation(
        id: String,
        duration: Float,
        mode: Animation.PlayMode = Animation.PlayMode.LOOP,
    ): Animation<TextureRegion>

    fun sound(sound: SfxId): Sound
    val uiFont: BitmapFont

    fun fxFrames(id: String): Array<out TextureRegion>

    fun cityFrames(
        civilizationId: CivilizationId,
        level: Int,
    ): Array<out TextureRegion>

    fun cityAnimation(
        civilizationId: CivilizationId,
        level: Int,
    ): Animation<TextureRegion>

    fun unitFrames(
        civilizationId: CivilizationId,
        unitTypeId: UnitDefinitionId,
        animation: String,
    ): Array<out TextureRegion>

    fun unitAnimation(
        civilizationId: CivilizationId,
        unitTypeId: UnitDefinitionId,
        animation: String,
        mode: Animation.PlayMode = Animation.PlayMode.LOOP,
    ): Animation<TextureRegion>

    fun unitAnimationDuration(
        civilizationId: CivilizationId,
        unitTypeId: UnitDefinitionId,
        animation: String,
    ): Float

    fun determineAttackStartSound(unitTypeId: UnitDefinitionId): AudioCue

    fun terrain(id: TerrainDefinitionId): TextureRegion

    fun decorationFrames(id: DecorationId): Array<out TextureRegion>
}
