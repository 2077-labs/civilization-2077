package com.Labs2077.civgame.client.screens

import GameScreen
import com.Labs2077.civgame.CivilizationGame
import com.Labs2077.civgame.client.rendering.HexMenuBackground
import com.Labs2077.civgame.client.ui.UiScreen
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton

class MainMenuScreen(game: CivilizationGame) : UiScreen(game) {

    // Renderer odpowiedzialny za rysowanie heksów w tle menu.
    private val hexMenuBackground = HexMenuBackground(game.assets)

    override fun build(root: Table) {
        val panel = createMainMenuPanel()

        root.center()
        root.add(panel).width(680f).pad(30f)
    }

    private fun createMainMenuPanel(): Table {
        val title = createTitleLabel()
        val newGameButton = createNewGameButton()
        val gameListButton = createGameListButton()
        val settingsButton = createSettingsButton()
        val exitButton = createExitButton()

        val panel = Table(skin).apply {
            background = skin.newDrawable("white", Color(0.08f, 0.10f, 0.16f, 0.88f))
            pad(48f)

            add(title).center().padBottom(48f).row()
            add(newGameButton).width(360f).height(70f).padBottom(18f).row()
            add(gameListButton).width(360f).height(70f).padBottom(18f).row()
            add(settingsButton).width(360f).height(54f).padBottom(18f).row()
            add(exitButton).width(360f).height(54f).row()
        }

        return panel
    }

    private fun createTitleLabel(): Label {
        return label("CYWILIZACJA 2077", color = Color.CYAN).apply {
            setFontScale(2.2f)
        }
    }

    private fun createNewGameButton(): TextButton {
        return TextButton("NOWA GRA", skin, "primary").apply {
            onClick { openNewGameScreen() }
        }
    }

    private fun createGameListButton(): TextButton {
        return TextButton("KONTYNUUJ GRĘ", skin, "primary").apply {
            isDisabled = true
            onClick { openGameListScreen() }
        }
    }

    private fun createSettingsButton(): TextButton {
        // TODO: Funkcjonalność dodamy później.
        return TextButton("USTAWIENIA", skin).apply {
            isDisabled = true
            onClick { openSettingsScreen() }
        }
    }

    private fun createExitButton(): TextButton {
        return TextButton("WYJŚCIE", skin, "primary").apply {
            onClick { exitGame() }
        }
    }

    private fun openNewGameScreen() {
//        switchTo(CreateNewGameScreen(game)) // TODO:
        // TODO: Poniższa logika musi:
        //  1. po pierwsze, znaleźć się poza tą klasą (w tej metodzie powinno zostać to co wyżej),
        //  2. po drugie zostać w większości przeniesiona do silnika ("serwera").
        //     Docelowo będzie ```kt
        //                     val client: Client = server.connect();
        //                     switchTo(GameScreen(game, client);
        //                     ```
        switchTo(GameScreen(game))
    }

    private fun openGameListScreen() {
//        switchTo(GameListScreen(game)) // TODO:
    }

    private fun openSettingsScreen() {
//        switchTo(SettingsScreen(game)) // TODO:
    }

    private fun exitGame() {
        Gdx.app.exit()
    }

    // Rysujemy heksy przed wyświetleniem elementów interfejsu.
    override fun drawBackground(delta: Float) {
        hexMenuBackground.render(
            stage.camera.combined,
            stage.root.color.a,
        )
    }

    override fun hide() {
        hexMenuBackground.dispose()
        super.hide()
    }
}
