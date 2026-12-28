package com.Labs2077.civgame

import com.Labs2077.civgame.client.assets.GameAssets
import com.Labs2077.civgame.client.assets.audio.GameAudio
import com.Labs2077.civgame.client.screens.MenuLoadingScreen
import com.badlogic.gdx.Game
import com.badlogic.gdx.Gdx
import ktx.async.KtxAsync

class CivilizationGame : Game() {

    lateinit var assets: GameAssets
        private set

    lateinit var audio: GameAudio
        private set

    override fun create() {
        KtxAsync.initiate()

        assets = GameAssets()
        audio = GameAudio(assets::sound)

        assets.queueBase() // Załadowanie wspólnych zasobów.

        setScreen(MenuLoadingScreen(this))
    }

    override fun resume() {
        super.resume()
        assets.onResume() // Odbudowa wypieczonych atlasów po utracie kontekstu OpenGL
    }

    override fun render() {
        super.render()
        audio.update(Gdx.graphics.deltaTime)
    }

    override fun dispose() {
        super.dispose()
        audio.dispose()
        assets.dispose()
    }
}
