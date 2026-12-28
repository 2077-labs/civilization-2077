//package com.Labs2077.civgame.client.ui.hud
//
//import com.Labs2077.civgame.client.assets.GameAssets
//import com.Labs2077.civgame.client.assets.audio.GameAudio
//import com.badlogic.gdx.graphics.Color
//import com.badlogic.gdx.scenes.scene2d.Actor
//import com.badlogic.gdx.scenes.scene2d.Touchable
//import com.badlogic.gdx.scenes.scene2d.ui.Label
//import com.badlogic.gdx.scenes.scene2d.ui.ProgressBar
//import com.badlogic.gdx.scenes.scene2d.ui.Skin
//import com.badlogic.gdx.scenes.scene2d.ui.Table
//import com.labs2077.civilization.core.views.UnitView
//
///**
// * Dolny pasek interfejsu rozgrywki (HUD).
// *
// * Prezentuje nazwę, HP aktualnie zaznaczonej jednostki, kontekstowe przyciski akcji,
// * przycisk końca tury oraz wiersz komunikatów zwrotnych z silnika.
// */
//class BottomHudBar(
//    private val skin: Skin,
//    private val audio: GameAudio,
//    private val assets: GameAssets,
//    endTurnButton: Actor,
//    private val onAction: (UnitAction) -> Unit,
//) : Table(skin) {
//
//    private companion object {
//        val BAR_BG = Color(0.06f, 0.08f, 0.13f, 0.94f)
//        val SECTION_BG = Color(0.10f, 0.13f, 0.20f, 1f)
//        val STATUS_BG = Color(0.04f, 0.06f, 0.10f, 0.92f)
//        val SUCCESS_COLOR = Color(0.45f, 0.95f, 0.55f, 1f)
//        val ERROR_COLOR = Color(1f, 0.4f, 0.4f, 1f)
//    }
//
//    // Etykieta komunikatów zwrotnych (błędy silnika, potwierdzenia akcji, kliknięcia na puste pola).
//    private val statusLabel = Label("Wybierz jednostkę lub miasto na mapie.", skin).apply {
//        setFontScale(0.75f)
//        setWrap(true)
//        color = Color.LIGHT_GRAY
//    }
//
//    // Sekcja informacji o wybranej jednostce (hp + nazwa)
//    private val unitNameLabel = Label("Nie wybrano jednostki", skin).apply {
//        color = Color.CYAN
//        setFontScale(0.95f)
//    }
//    private val healthLabel = Label("", skin).apply {
//        color = Color.WHITE
//        setFontScale(0.8f)
//    }
//    private val healthBar = ProgressBar(0f, 1f, 0.01f, false, skin, "health").apply {
//        isVisible = false
//    }
//
//    // Kontener na dynamiczne przyciski akcji (środkowa część paska).
//    private val actionsContainer = Table(skin)
//
//    init {
//        // Przechwytujemy dotyk/kliknięcia, żeby nie trafiały do MapInputController pod paskiem.
//        touchable = Touchable.enabled
//        background = skin.newDrawable("white", BAR_BG)
//
//        // Górny pasek komunikatów statusowych.
//        val statusBar = Table(skin).apply {
//            background = skin.newDrawable("white", STATUS_BG)
//            pad(5f, 18f, 5f, 18f)
//            add(statusLabel).left().growX()
//        }
//
//        // Lewa karta: nazwa jednostki i HP
//        val healthRow = Table(skin).apply {
//            add(healthBar).width(190f).height(14f).padRight(10f)
//            add(healthLabel).left()
//        }
//
//        val unitInfoCard = Table(skin).apply {
//            background = skin.newDrawable("white", SECTION_BG)
//            pad(10f, 16f, 10f, 16f)
//            add(unitNameLabel).left().expandX().row()
//            add(healthRow).left().padTop(8f)
//        }
//
//        // Prawa karta: kontekstowe przyciski akcji dla wybranej jednostki.
//        val actionsCard = Table(skin).apply {
//            background = skin.newDrawable("white", SECTION_BG)
//            pad(10f, 14f, 10f, 14f)
//            add(actionsContainer).left().expand()
//        }
//
//        // Główny wiersz paska: jednostka | akcje | przycisk końca tury.
//        val contentRow = Table(skin).apply {
//            pad(10f, 16f, 10f, 16f)
//            add(unitInfoCard).width(340f).height(94f).padRight(14f)
//            add(actionsCard).growX().height(94f).padRight(14f)
//            add(endTurnButton).size(94f)
//        }
//
//        add(statusBar).growX().row()
//        add(contentRow).growX()
//
//        clearUnit()
//    }
//
//    /** Aktualizuje pasek danymi zaznaczonej jednostki oraz przebudowuje listę przycisków akcji. */
//    fun showUnit(unit: UnitView, actions: List<UnitActionOffer>) {
//        val def = unit.definition
//        unitNameLabel.setText(def.displayName)
//        healthBar.value = unit.health.toFloat() / def.health.toFloat()
//        healthBar.isVisible = true
//        healthLabel.setText("HP ${unit.health}/${def.health}")
//
//        rebuildActions(actions)
//    }
//
//    /** Czyści sekcję jednostki i przyciski akcji, gdy żadna jednostka nie jest zaznaczona. */
//    fun clearUnit() {
//        unitNameLabel.setText("Nie wybrano jednostki")
//        healthBar.value = 0f
//        healthBar.isVisible = false
//        healthLabel.setText("")
//
//        actionsContainer.clearChildren()
//        actionsContainer.add(
//            Label("Brak aktywnych akcji", skin).apply {
//                color = Color.GRAY
//                setFontScale(0.75f)
//            }).left()
//    }
//
//    /** Wyświetla neutralny komunikat informacyjny w wierszu statusu. */
//    fun showStatus(message: String) {
//        statusLabel.color = Color.LIGHT_GRAY
//        statusLabel.setText(message)
//    }
//
//    /** Wyświetla komunikat potwierdzający wykonanie akcji. */
//    fun showSuccess(message: String) {
//        statusLabel.color = SUCCESS_COLOR
//        statusLabel.setText(message)
//    }
//
//    /** Wyświetla komunikat błędu zwrócony przez silnik. */
//    fun showError(message: String) {
//        statusLabel.color = ERROR_COLOR
//        statusLabel.setText(message)
//    }
//
//    /** Przebudowuje wiersz kafelków akcji w środkowej sekcji paska. */
//    private fun rebuildActions(actions: List<UnitActionOffer>) {
//        actionsContainer.clearChildren()
//
//        if (actions.isEmpty()) {
//            actionsContainer.add(
//                Label("Brak dodatkowych akcji dla tej jednostki", skin).apply {
//                    color = Color.GRAY
//                    setFontScale(0.75f)
//                }).left()
//            return
//        }
//
//        actions.forEachIndexed { index, offer ->
//            val button = HudActionButton(
//                skin = skin,
//                iconRegion = assets.uiIcon(offer.iconId),
//                offer = offer,
//                audio = audio,
//                onTriggered = onAction,
//            )
//
//            actionsContainer.add(button).minWidth(104f).height(74f).padRight(10f)
//        }
//    }
//}
