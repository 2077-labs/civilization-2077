//package com.Labs2077.civgame.client.ui.hud
//
//import com.Labs2077.civgame.client.assets.audio.AudioCue
//import com.Labs2077.civgame.client.assets.audio.GameAudio
//import com.badlogic.gdx.graphics.Color
//import com.badlogic.gdx.graphics.g2d.TextureRegion
//import com.badlogic.gdx.math.Interpolation
//import com.badlogic.gdx.scenes.scene2d.Action
//import com.badlogic.gdx.scenes.scene2d.Actor
//import com.badlogic.gdx.scenes.scene2d.InputEvent
//import com.badlogic.gdx.scenes.scene2d.actions.Actions
//import com.badlogic.gdx.scenes.scene2d.ui.Button
//import com.badlogic.gdx.scenes.scene2d.ui.Image
//import com.badlogic.gdx.scenes.scene2d.ui.Label
//import com.badlogic.gdx.scenes.scene2d.ui.Skin
//import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
//import com.badlogic.gdx.utils.Align
//import com.badlogic.gdx.utils.Scaling
//
///**
// * Kafelek akcji na dolnym pasku HUD łączący ikonę, podpis oraz mikroanimacje dla urozmaicenia HUD'a.
// *
// * Dla akcji oznaczonych flagą [UnitActionOffer.requiresConfirmation] pierwsze kliknięcie
// * przełącza przycisk w stan potwierdzenia, a dopiero drugie wywołuje [onTriggered].
// */
//class HudActionButton(
//    skin: Skin,
//    iconRegion: TextureRegion,
//    private val offer: UnitActionOffer,
//    private val audio: GameAudio,
//    private val onTriggered: (UnitAction) -> Unit,
//) : Button(skin, offer.style.hudStyleName) {
//
//    private companion object {
//        const val ICON_SIZE = 34f
//        const val HOVER_SCALE = 1.05f
//        const val PRESS_SCALE = 0.94f
//        const val PULSE_SCALE = 1.04f
//        const val CONFIRM_TIMEOUT_SECONDS = 2.5f
//        const val CONFIRM_TEXT = "NA PEWNO?"
//        val CONFIRM_COLOR = Color(1f, 0.85f, 0.35f, 1f)
//    }
//
//    private val captionLabel = Label(offer.label, skin).apply {
//        setFontScale(0.62f)
//        setAlignment(Align.center)
//    }
//
//    private var pointerOver = false
//    private var pointerDown = false
//    private var awaitingConfirmation = false
//
//    // Osobne referencje akcji pozwalają anulować wybrany efekt bez przerywania pozostałych (np. timera potwierdzenia).
//    private var scaleAction: Action? = null
//    private var pulseAction: Action? = null
//    private var shakeAction: Action? = null
//    private var confirmTimeoutAction: Action? = null
//
//    init {
//        isTransform = true
//        pad(6f, 10f, 6f, 10f)
//
//        val icon = Image(iconRegion).apply {
//            setScaling(Scaling.fit)
//        }
//
//        // Układ kafelka: ikona + podpis, w pionie.
//        add(icon)
//            .size(ICON_SIZE)
//            .padBottom(4f)
//            .row()
//        add(captionLabel).center()
//
//        addListener(object : ClickListener() {
//            // Animacje skalowania przy najechaniu.
//            override fun enter(
//                event: InputEvent?,
//                x: Float,
//                y: Float,
//                pointer: Int,
//                fromActor: Actor?,
//            ) {
//                super.enter(event, x, y, pointer, fromActor)
//                if (pointer != -1) return
//                pointerOver = true
//                // Nie skalujemy przy wciśniętym przycisku, bo to by kolidowało z animacją wciśnięcia.
//                if (!pointerDown) {
//                    stopPulse()
//                    animateScale(HOVER_SCALE)
//                }
//            }
//
//            // Animacje skalowania przy opuszczeniu przycisku.
//            override fun exit(
//                event: InputEvent?,
//                x: Float,
//                y: Float,
//                pointer: Int,
//                toActor: Actor?,
//            ) {
//                super.exit(event, x, y, pointer, toActor)
//                if (pointer != -1) return
//                pointerOver = false
//                // Tutaj także nie skalujemy przy wciśniętym przycisku, bo to by kolidowało z animacją wciśnięcia.
//                if (!pointerDown) {
//                    animateScale(1f, onDone = ::startPulseIfIdle)
//                }
//            }
//
//            // Animacje skalowania przy wciśnięciu przycisku.
//            override fun touchDown(
//                event: InputEvent?,
//                x: Float,
//                y: Float,
//                pointer: Int,
//                button: Int,
//            ): Boolean {
//                val handled = super.touchDown(event, x, y, pointer, button)
//                if (handled) {
//                    pointerDown = true
//                    stopPulse()
//                    animateScale(PRESS_SCALE, duration = 0.06f)
//                }
//                return handled
//            }
//
//            // Animacje skalowania przy puszczeniu przycisku po uprzednim wciśnięciu.
//            override fun touchUp(
//                event: InputEvent?,
//                x: Float,
//                y: Float,
//                pointer: Int,
//                button: Int,
//            ) {
//                super.touchUp(event, x, y, pointer, button)
//                pointerDown = false
//                // To raczej może zajść tylko na komputerze, bo na dotyku nie ma hovera. Ale w razie czego przywracamy skalę.
//                val targetScale = if (pointerOver) HOVER_SCALE else 1f
//                animateScale(
//                    target = targetScale,
//                    duration = 0.12f,
//                    interpolation = Interpolation.swingOut,
//                    onDone = ::startPulseIfIdle,
//                )
//            }
//
//            override fun clicked(event: InputEvent?, x: Float, y: Float) {
//                handleClick()
//            }
//        })
//    }
//
//    override fun sizeChanged() {
//        super.sizeChanged()
//        // Skalowanie i kołysanie zawsze względem środka przycisku.
//        setOrigin(Align.center)
//    }
//
//    private fun handleClick() {
//        audio.play(AudioCue.UI_CLICK, GameAudio.DEFAULT_UI_CLICK_VOLUME)
//        if (offer.requiresConfirmation && !awaitingConfirmation) {
//            enterConfirmation()
//            return
//        }
//        resetConfirmation()
//        onTriggered(offer.action)
//    }
//
//    /** Animuje skalowanie przycisku do docelowej wartości z opcjonalnym wywołaniem po zakończeniu. */
//    private fun animateScale(
//        target: Float,
//        duration: Float = 0.08f,
//        interpolation: Interpolation = Interpolation.smooth,
//        onDone: (() -> Unit)? = null,
//    ) {
//        scaleAction?.let(::removeAction)
//        val scale = Actions.scaleTo(target, target, duration, interpolation)
//        scaleAction = if (onDone != null) {
//            Actions.sequence(scale, Actions.run(onDone))
//        } else {
//            scale
//        }.also(::addAction)
//    }
//
//    /** Uruchamia delikatny puls dla akcji głównej, gdy przycisk nie jest dotykany ani w trakcie potwierdzania. */
//    private fun startPulseIfIdle() {
//        if (!offer.pulse || awaitingConfirmation || pointerOver || pointerDown) return
//        stopPulse()
//        pulseAction = Actions.forever(
//            Actions.sequence(
//                Actions.scaleTo(PULSE_SCALE, PULSE_SCALE, 0.75f, Interpolation.sine),
//                Actions.scaleTo(1f, 1f, 0.75f, Interpolation.sine),
//            )
//        )
//            .also(::addAction)
//    }
//
//    private fun stopPulse() {
//        pulseAction?.let(::removeAction)
//        pulseAction = null
//    }
//
//    /** Przełącza przycisk w stan potwierdzenia z dodatkową animacją podkreślającą akcję. */
//    private fun enterConfirmation() {
//        awaitingConfirmation = true
//        stopPulse()
//        captionLabel.setText(CONFIRM_TEXT)
//        captionLabel.color = CONFIRM_COLOR
//
//        shakeAction?.let(::removeAction)
//        shakeAction = Actions.sequence(
//            Actions.rotateTo(-5f, 0.04f),
//            Actions.rotateTo(5f, 0.06f),
//            Actions.rotateTo(-3f, 0.05f),
//            Actions.rotateTo(0f, 0.04f),
//        )
//            .also(::addAction)
//
//        confirmTimeoutAction?.let(::removeAction)
//        confirmTimeoutAction = Actions.sequence(
//            Actions.delay(CONFIRM_TIMEOUT_SECONDS),
//            Actions.run { resetConfirmation() },
//        )
//            .also(::addAction)
//    }
//
//    private fun resetConfirmation() {
//        awaitingConfirmation = false
//        confirmTimeoutAction?.let(::removeAction)
//        confirmTimeoutAction = null
//        captionLabel.setText(offer.label)
//        captionLabel.color = Color.WHITE
//        startPulseIfIdle()
//    }
//}
