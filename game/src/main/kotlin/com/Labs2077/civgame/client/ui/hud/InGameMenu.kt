package com.Labs2077.civgame.client.ui.hud

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Skin
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import ktx.actors.onClick

class InGameMenu(
    private val skin: Skin,
    private val onResumeGameClick: () -> Unit,
    private val onSaveGameClick: () -> Unit,
    private val onExitGameClick: () -> Unit,
) : Table(skin) {

    companion object {
        private val backgroundTint = Color(0.08f, 0.10f, 0.16f, 0.88f)
    }

    init {
        setFillParent(true)

        touchable = Touchable.enabled
        background = skin.newDrawable("white", backgroundTint)

        // Kliknięcie tła poza panelem zamyka menu.
        addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                if (event?.target == this@InGameMenu) {
                    onResumeGameClick()
                }
            }
        })

        val panel = createInGameMenuPanel().apply {
            // Nie chcemy, żeby kliknięcie pustej przestrzeni między przyciskami zamknęło menu.
            touchable = Touchable.enabled
        }

        add(panel).center()
    }

    private fun createInGameMenuPanel(): Table {
        val resumeGameButton = createResumeGameButton()
        val saveGameButton = createSaveGameButton()
        val createExitGameButton = createExitGameButton()

        val panel = Table(skin).apply {
            pad(48f)

            add(resumeGameButton).width(360f).height(70f).padBottom(32f).row()
            add(saveGameButton).width(360f).height(54f).padBottom(18f).row()
            add(createExitGameButton).width(360f).height(54f).row()
        }

        return panel
    }

    private fun createResumeGameButton(): TextButton {
        return button("WRÓĆ DO GRY", onResumeGameClick)
    }

    private fun createSaveGameButton(): TextButton {
        return button("ZAPISZ", onSaveGameClick)
    }

    private fun createExitGameButton(): TextButton {
        return button("ZAPISZ I WYJDŹ", onExitGameClick)
    }

    private fun button(text: String, onClick: () -> Unit): TextButton {
        return TextButton(text, skin, "primary").apply {
            onClick { onClick() }
        }
    }
}
