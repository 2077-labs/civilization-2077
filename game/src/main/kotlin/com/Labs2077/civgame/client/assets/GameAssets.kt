package com.Labs2077.civgame.client.assets

import com.Labs2077.civgame.client.assets.audio.AudioCue
import com.Labs2077.civgame.client.assets.audio.SfxId
import com.Labs2077.civgame.client.decoration.DecorationId
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.assets.AssetManager
import com.badlogic.gdx.assets.loaders.BitmapFontLoader
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Animation
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.utils.Array
import com.badlogic.gdx.utils.Disposable
import com.labs2077.civilization.core.models.Civilization
import com.labs2077.civilization.core.values.id.CivilizationId
import com.labs2077.civilization.core.values.id.TerrainDefinitionId
import com.labs2077.civilization.core.values.id.UnitDefinitionId

/**
 * Renderer i UI pytają tę klasę o zasoby po id ("tank", "desert_terrain"), a silnik w ogóle jej nie widzi.
 */
class GameAssets : Disposable, AssetProvider {

    private companion object {
        const val COMMON_ATLAS = "atlas/common.atlas"

        // Jednostki i miasta są w jednym atlasie, bo miasta mają sztandar w magencie, więc razem z jednostkami przechodzą wypiekanie kolorów graczy.
        const val UNITS_ATLAS = "atlas/units.atlas"

        // region zastępczy w common.atlas (szachownica magenta-czerń)
        const val MISSING = "missing"
        const val UI_FONT = "fonts/ui.fnt"
        const val FRAME_TIME = 0.12f
    }

    private val am = AssetManager()
    val skins = FactionSkins(Gdx.files.internal(UNITS_ATLAS))

    private lateinit var common: TextureAtlas
    private val missing: TextureAtlas.AtlasRegion by lazy {
        common.findRegion(MISSING)
            ?: error("Brak regionu '$MISSING' w $COMMON_ATLAS (dodaj raw/common/missing.png i spakuj atlas)")
    }
    private var baseReady = false
    private var fallbackFont: BitmapFont? = null

    /** ładowanie wspólnych zasobów (atlas common, dźwięki, czcionka). Wywoływane w create() gry przed ekranem ładowania */
    fun queueBase() {
        am.load(COMMON_ATLAS, TextureAtlas::class.java)
        SfxId.ALL.forEach { am.load((it.path), Sound::class.java) }
        queueFont()
    }

    private fun fallback(): BitmapFont = fallbackFont ?: BitmapFont().apply { data.setScale(1.4f) }
        .also { fallbackFont = it }

    private fun queueFont() {
        if (!Gdx.files.internal(UI_FONT)
                .exists()
        ) {
            Gdx.app.error(
                "GameAssets",
                "Brak czcionki UI: $UI_FONT. Uzywanie domyslnej czcionki (bez polskich znakow)"
            )
            return
        }
        val params = BitmapFontLoader.BitmapFontParameter()
            .apply {
                minFilter = Texture.TextureFilter.Linear
                magFilter = Texture.TextureFilter.Linear
            }
        am.load(UI_FONT, BitmapFont::class.java, params)
    }

    /** Wołać co klatkę na ekranie ładowania. Zwraca true, gdy wszystko gotowe. */
    fun updateLoading(): Boolean {
        val done = am.update()
        if (done && !baseReady) {
            common = am.get(COMMON_ATLAS, TextureAtlas::class.java)
            baseReady = true
        }
        return done
    }

    val progress: Float get() = am.progress

    /** Start gry. Wołać po zakończeniu ładowania i wybraniu danych graczy w menu. */
    fun startGame(civilizations: List<Civilization>) {
        skins.bake(civilizations)
    }

    /** Atlasy z AssetManager odtworzą się same, wypieczone trzeba odbudować. */
    fun onResume() = skins.rebuild()

    override fun cityFrames(
        civilizationId: CivilizationId,
        level: Int,
    ): Array<out TextureRegion> {
        return framesOrMissing(skins.frames(civilizationId, "settlement_lvl$level"))
    }

    override fun cityAnimation(
        civilizationId: CivilizationId,
        level: Int,
    ): Animation<TextureRegion> {
        val frames = cityFrames(civilizationId, level)
        return Animation<TextureRegion>(FRAME_TIME, frames, Animation.PlayMode.LOOP)
    }

    override fun unitFrames(
        civilizationId: CivilizationId,
        unitTypeId: UnitDefinitionId,
        animation: String,
    ): Array<out TextureRegion> {
        val frames = skins.frames(civilizationId, "${unitTypeId.value}_$animation")
        return framesOrMissing(frames)
    }

    /** Animacje powinny być tworzone raz (np. w show() ekranu), a nie w render(). attack i efekty zwykle z PlayMode.NORMAL. */
    override fun unitAnimation(
        civilizationId: CivilizationId,
        unitTypeId: UnitDefinitionId,
        animation: String,
        mode: Animation.PlayMode,
    ): Animation<TextureRegion> {
        val frames = unitFrames(civilizationId, unitTypeId, animation)
        return Animation<TextureRegion>(FRAME_TIME, frames, mode)
    }

    /** Zwraca łączny czas trwania animacji jednostki w sekundach na podstawie liczby klatek. */
    override fun unitAnimationDuration(
        civilizationId: CivilizationId,
        unitTypeId: UnitDefinitionId,
        animation: String
    ): Float {
        return unitAnimation(
            civilizationId,
            unitTypeId,
            animation,
            Animation.PlayMode.NORMAL
        ).animationDuration
    }

    override fun determineAttackStartSound(unitTypeId: UnitDefinitionId): AudioCue {
        return when (unitTypeId.value) {
            "tank", "armored_vehicle" -> AudioCue.TANK_FIRE
            "rocket_artillery", "artillery" -> AudioCue.ROCKET_FIRE
            "titan", "mech", "laser_trooper" -> AudioCue.LASER_FIRE
            else -> AudioCue.RIFLE_FIRE
        }
    }

    /** Dostęp dla renderera (zawsze po id). Brak grafiki daje region "missing" */
    override fun terrain(id: TerrainDefinitionId): TextureRegion {
        return common.findRegion("terrain_${id.value}") ?: missing
    }

    override fun icon(id: String): TextureRegion {
        return common.findRegion("icon_$id") ?: missing
    }

    override fun buildingIcon(id: String): TextureRegion {
        return common.findRegion("icon_building_$id") ?: missing
    }

    override fun resourceIcon(id: String): TextureRegion {
        return common.findRegion("icon_resource_$id") ?: missing
    }

    override fun uiIcon(id: String): TextureRegion {
        return common.findRegion("icon_ui_$id") ?: missing
    }

    override fun uiFrames(id: String): Array<out TextureRegion> =
        framesOrMissing(common.findRegions("icon_ui_$id"))

    override fun uiAnimation(
        id: String,
        duration: Float,
        mode: Animation.PlayMode,
    ): Animation<TextureRegion> {
        val frames = uiFrames(id)
        return Animation(duration / frames.size, frames, mode)
    }

    override fun sound(sound: SfxId): Sound {
        return am.get(sound.path, Sound::class.java)
    }

    override fun decorationFrames(id: DecorationId): Array<out TextureRegion> =
        framesOrMissing(common.findRegions("deco_${id.value}"))

    /** Wspólna czcionka UI - jedna dla wszystkich ekranów. Odtwarza się po utracie kontekstu OpenGL oraz jest zwalniana razem z GameAssets. */
    override val uiFont: BitmapFont
        get() = if (am.isLoaded(UI_FONT)) {
            am.get(UI_FONT, BitmapFont::class.java)
        } else {
            fallback()
        }

    override fun fxFrames(id: String): Array<out TextureRegion> =
        framesOrMissing(common.findRegions("fx_$id"))

    /**
     * Łączy dwa niezależne światy: id jednostek z reguł gry (silnik) i regiony w atlasie (klient).
     * required: id jednostki -> animacje, które ma mieć (jednostki cywilne bez attack).
     * Zwraca nazwy brakujących regionów. Do wywołania po startGame() przed rozpoczęciem rozgrywki.
     */
    fun missingArt(required: Map<UnitDefinitionId, Collection<String>>): List<String> =
        required.flatMap { (unit, animations) -> animations.map { "${unit.value}_$it" } }
            .filterNot { skins.hasFrames(it) }

    fun missingDecorations(ids: Set<DecorationId>): List<DecorationId> =
        ids.filter { common.findRegions("deco_${it.value}").size == 0 }

    private fun framesOrMissing(frames: Array<out TextureRegion>): Array<out TextureRegion> =
        if (frames.size > 0) frames else Array.with(missing)

    override fun dispose() {
        skins.dispose()
        fallbackFont?.dispose()
        am.dispose()
    }
}
