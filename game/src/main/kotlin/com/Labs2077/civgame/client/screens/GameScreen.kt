package com.Labs2077.civgame.client.screens

import com.Labs2077.civgame.CivilizationGame
import com.Labs2077.civgame.client.assets.audio.AudioCue
import com.Labs2077.civgame.client.assets.audio.GameAudio
import com.Labs2077.civgame.client.combat.CombatAnimator
import com.Labs2077.civgame.client.combat.GameCombatAudio
import com.Labs2077.civgame.client.combat.toCombatSnapshot
import com.Labs2077.civgame.client.combat.toSprite
import com.Labs2077.civgame.client.decoration.DecorationPlanner
import com.Labs2077.civgame.client.decoration.DecorationRuleset
import com.Labs2077.civgame.client.input.MapInputController
import com.Labs2077.civgame.client.rendering.CitySprite
import com.Labs2077.civgame.client.rendering.DecorationLayer
import com.Labs2077.civgame.client.rendering.HexLayout
import com.Labs2077.civgame.client.rendering.UnitSprite
import com.Labs2077.civgame.client.rendering.WorldRenderer
import com.Labs2077.civgame.client.rendering.camera.GameCamera
import com.Labs2077.civgame.client.ui.UiScreen
import com.Labs2077.civgame.client.ui.city.CityWindow
import com.Labs2077.civgame.client.ui.city.CityWindowModel
import com.Labs2077.civgame.client.ui.hud.BottomBarModel
import com.Labs2077.civgame.client.ui.hud.BottomHudBar
import com.Labs2077.civgame.client.ui.hud.InGameMenu
import com.Labs2077.civgame.client.ui.hud.UnitAction
import com.Labs2077.civgame.client.units.UnitAnimation
import com.badlogic.gdx.graphics.g2d.Animation
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.labs2077.civilization.core.api.Client
import com.labs2077.civilization.core.api.commands.AttackUnitCommand
import com.labs2077.civilization.core.api.commands.FoundCityCommand
import com.labs2077.civilization.core.api.commands.MoveUnitCommand
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.views.DetailedCityView
import com.labs2077.civilization.core.views.DetailedCivilizationView
import com.labs2077.civilization.core.views.DetailedUnitView
import com.labs2077.civilization.core.views.UnitView
import com.labs2077.civilization.core.views.WorldTileView
import kotlinx.coroutines.CoroutineScope
import ktx.async.RenderingScope

/**
 * Ekran rozgrywki wyświetlający siatkę heksagonalną z losowymi skupiskami terenów,
 * warstwę dekoracji generowaną przez [DecorationPlanner] i [DecorationLayer], miasta cywilizacji
 * oraz jednostki z uwzględnieniem przesłaniania przez dekoracje.
 *
 * TODO: Docelowo ekran zostanie w pełni zasilony stanem z silnika gry.
 * TODO: Gdy dojdzie kolejka z client.events i AI trzeba będzie przechowywać ręcznie cache snapshotów jednostek,
 * aby odpowiednio obsługiwać walkę w UI przy ataku naszej jednostki przez AI (taki cache mógłby być aktualizowany
 * po UnitSpawnedEvnet i UnitMovedEvent)
 */
class GameScreen(
    game: CivilizationGame,
    private val client: Client,
    private val decorationRuleset: DecorationRuleset, // FIXME: Jeżeli dekoracje nie istnieją dla silnika, to nie ma innej opcji niż przekazanie tu tego żywcem.
) : UiScreen(game), CoroutineScope by RenderingScope() {

    companion object {
        /** Promień heksagonu (odległość od środka do wierzchołka) w jednostkach świata gry. */
        private const val HEXAGON_SIZE = 3f
    }

    /** Całkowity czas działania ekranu w sekundach — służy do wybierania klatek animacji. */
    private var time = 0f

    private val worldCamera = GameCamera(viewportWidth = 40f, viewportHeight = 22.5f)
    private val worldRenderer = WorldRenderer(game.assets)

    init {
        // Każdy gracz na start otrzymuje jedną jednostkę.
        val unit = client.state.units.values.first { unit ->
            unit.civilizationId == client.civilizationId
        }

        val position = HexLayout.axialToWorld(unit.position, HEXAGON_SIZE)

        worldCamera.moveTo(position.x, position.y)
        worldCamera.changeZoom(1.4f)
    }

    /**
     * Odpowiada za wizualizację walki między jednostkami, w tym animacje ataku i obrażeń, ale też
     * śmierć, co przez naturę komend wykonywanych w silniku gry od razu by całkowicie usunęło jednostkę
     * z mapy, a my chcemy, aby jednostka zniknęła dopiero po zakończeniu animacji śmierci.
     */
    private val combatAnimator = CombatAnimator(
        attackDurationOf = { civilizationId, unitTypeId ->
            game.assets.unitAnimationDuration(civilizationId, unitTypeId, UnitAnimation.ATTACK.id)
        },
        audioListener = GameCombatAudio(
            audio = game.audio, assets = game.assets
        ),
        onSequenceFinished = {
            refreshHud()
        },
    )

    private var activeCityWindow: CityWindow? = null

    /** Jednostka aktualnie zaznaczona przez gracza. */
    private var selectedUnit: DetailedUnitView? = null

    private lateinit var inGameMenu: InGameMenu

    // Reprezentuje dolny pasek HUD z informacjami o zaznaczonej jednostce i jej akcjach.
    private val bottomBarModel = BottomBarModel()
    private lateinit var bottomBar: BottomHudBar

    /** Etykieta wyświetlająca aktualny numer tury. */
    private lateinit var turnLabel: Label

    // Animacja przycisku kończenia tury.
    private lateinit var endTurnAnimation: Animation<TextureRegion>
    private lateinit var endTurnButton: ImageButton
    private lateinit var endTurnDrawable: TextureRegionDrawable
    private var endTurnAnimationTime = 0f
    private var isEndTurnAnimating = false

    private var mapSeed = 2077L

    /**
     * Posortowana warstwa dekoracji.
     * przebudowywana wyłącznie przy zmianie mapy lub seeda, nie w render().
     */
    private var decorationSprites = buildDecorations()

    /**
     * Planuje rozmieszczenie dekoracji dla aktualnej mapy i zamienia plan na listę posortowaną
     * algorytmem malarza (od tyłu do przodu). Pola zajęte przez miasta są pomijane.
     */
    private fun buildDecorations() = DecorationLayer.build(
        plan = DecorationPlanner.planMap(
            tiles = client.state.world.mapNotNull { tile ->
                when (tile) {
                    is WorldTileView.Unexplored -> null
                    is WorldTileView.Explored -> tile.terrain
                    is WorldTileView.Visible -> tile.terrain
                }
            },
            ruleset = decorationRuleset,
            mapSeed = mapSeed,
            suppressed = citySprites().map { it.tile }.toSet(),
        ),
        hexSize = HEXAGON_SIZE,
    )

    /** Buduje listę [CitySprite] dla wszystkich miast cywilizacji przekazywaną do [WorldRenderer.renderWorldObjects]. */
    private fun citySprites(): List<CitySprite> {
        return client.state.cities.values.map { CitySprite(it) }
    }

    /**
     * Buduje listę [UnitSprite] dla wszystkich żywych jednostek oraz jednostek już usuniętych
     * przez silnik, które wciąż odgrywają animację trafienia lub śmierci w [combatAnimator].
     */
    private fun unitSprites(): List<UnitSprite> {
        val liveUnits = client.state.units.values.filter { it.isAlive }
        val liveUnitIds = liveUnits.mapTo(HashSet()) { it.id }

        val liveSprites = liveUnits.map { unit ->
            // Jeśli jednostka bierze udział w trwającej animacji walki, używamy jej stanu z animatora
            // (m.in. obrotu w stronę celu i błysku trafienia).
            val combatVisual = combatAnimator.visualFor(unit.id)
            if (combatVisual != null) {
                combatVisual.toSprite(
                    health = unit.health, maxHealth = unit.definition.health
                )
            } else {
                val position = HexLayout.axialToWorld(unit.position, HEXAGON_SIZE)

                UnitSprite(
                    civilizationId = unit.civilizationId,
                    unitTypeId = unit.definition.id,
                    x = position.x,
                    y = position.y,
                    flipX = false,
                    health = unit.health,
                    maxHealth = unit.definition.health
                )
            }
        }

        // Skoro jednostki zabite w wyniku operacji w silniku od razu znikają z listy jednostek
        // danej cywilizacji, to aby wyświetlać ich animacje śmierci korzystamy z snapshotów
        val phantomSprites = combatAnimator.phantomVisuals(liveUnitIds).map { visual ->
            visual.toSprite()
        }

        return liveSprites + phantomSprites
    }

    /** Aktualizuje elementy HUD po zmianie stanu gry. */
    private fun refreshHud() {
        // Sprawdzamy także obecność na liście cywilizacji.
        val unit = selectedUnit?.takeIf { it.isAlive }

        if (unit != null) {
            bottomBar.showUnit(
                unit, bottomBarModel.actionsFor(unit)
            )
        } else {
            selectedUnit = null
            bottomBar.clearUnit()
        }
    }

//    private fun refreshTurnLabel(turnNumber: Int) {
//        turnLabel.setText("Tura: $turnNumber")
//    }

    private fun playEndTurnAnimation() {
        endTurnAnimationTime = 0f
        isEndTurnAnimating = true
        endTurnButton.isDisabled = true
    }

    private fun openInGameMenu() {
        inGameMenu.isVisible = true
    }

    private fun onEndTurnClicked() {
        if (isEndTurnAnimating || combatAnimator.isPlaying) {
            return
        }
        playEndTurnAnimation()
    }

    override fun build(root: Table) {
        endTurnAnimation = game.assets.uiAnimation(
            id = "endturn", duration = 1f, mode = Animation.PlayMode.NORMAL,
        )

        val stack = Stack()
        root.add(stack).expand().fill()

        val game = createGameTable()
        val overlay = createOverlayTable()

        inGameMenu.isVisible = false

        stack.add(game)
        stack.add(overlay)
    }

    private fun createGameTable(): Table {
        val game = Table()

        val topBarPanel = createTopBarPanel()
        val bottomBarPanel = createBottomBarPanel()

        game.add(topBarPanel).left().top().pad(24f, 24f, 0f, 24f).row()
        // Środkowa część pozostaje pusta — pod spodem renderowana jest mapa.
        game.add().expand().fill().row()
        game.add(bottomBarPanel).growX().bottom()

        return game
    }

    private fun createOverlayTable(): Table {
        val overlay = Table()

        val menu = InGameMenu(
            skin = skin,
            onResumeGameClick = ::onResumeGameClick,
            onSaveGameClick = ::onSaveGameClick,
            onExitGameClick = ::onExitGameClick,
        )
        this.inGameMenu = menu

        overlay.add(menu).top().left().expand().fill()

        return overlay
    }

    /** Buduje górny pasek narzędziowy Scene2D nad obszarem renderowanej mapy. */
    private fun createTopBarPanel(): Table {
        val menuButton = createMenuButton()
        val turnLabel = createTurnLabel()

        val panel = Table().apply {
            add(menuButton)
            add(turnLabel).padLeft(20f)
        }

        this.turnLabel = turnLabel

        return panel
    }

    private fun createBottomBarPanel(): Table {
        val endTurnButton = createEndTurnButton()

        val panel = BottomHudBar(
            skin = skin,
            audio = game.audio,
            endTurnButton = endTurnButton,
            onAction = ::handleUnitAction,
            assets = game.assets
        )

        this.bottomBar = panel

        return panel
    }

    private fun createMenuButton(): TextButton {
        return TextButton("Menu", skin).apply {
            pad(10f, 30f, 10f, 30f)
            onClick { openInGameMenu() }
        }
    }

    private fun createTurnLabel(): Label {
        return label("Tura: 1")
    }

    private fun createEndTurnButton(): ImageButton {
        val drawable = TextureRegionDrawable(
            endTurnAnimation.keyFrames.first(),
        )
        val button = ImageButton(drawable).apply {
            onClick { onEndTurnClicked() }
        }

        this.endTurnButton = button
        this.endTurnDrawable = drawable

        return button
    }

    private fun onResumeGameClick() {
        inGameMenu.isVisible = false
    }

    private fun onSaveGameClick() {
        performSaveGame()
    }

    private fun onExitGameClick() {
        performSaveGame()
        navigateBackToMenu()
    }

    private fun navigateBackToMenu() {
        switchTo(MainMenuScreen(game))
    }

    override fun update(delta: Float) {
        time += delta
        combatAnimator.update(delta)

        if (!isEndTurnAnimating) {
            return
        }

        endTurnAnimationTime += delta

        if (endTurnAnimation.isAnimationFinished(endTurnAnimationTime)) {
            isEndTurnAnimating = false
            endTurnAnimationTime = 0f
            endTurnDrawable.region = endTurnAnimation.keyFrames.first()
            endTurnButton.isDisabled = false
        } else {
            endTurnDrawable.region = endTurnAnimation.getKeyFrame(
                endTurnAnimationTime, false
            )
        }
    }

    override fun onResize(width: Int, height: Int) {
        if (width == 0 || height == 0) {
            return
        }

        // Dopasowujemy wysokość widoku kamery świata do proporcji okna, utrzymując stałą szerokość logiczną.
        worldCamera.viewportWidth = 40f
        worldCamera.viewportHeight =
            worldCamera.viewportWidth * stage.viewport.worldHeight / stage.viewport.worldWidth

        worldCamera.update()
    }

    override fun onResume() {
        // Po utracie kontekstu OpenGL atlasy są odbudowywane, więc czyścimy cache animacji w rendererze.
        worldRenderer.onAssetsRebuilt()
    }

    override fun configureInputProcessors() {
        // Stage jest rejestrowany w UiScreen jako pierwszy, więc UI przechwytuje kliknięcia przed gestami mapy.
        inputs.addProcessor(
            MapInputController(worldCamera) { screenX, screenY ->
                handleMapTap(screenX, screenY)
            },
        )
    }

    /**
     * Sprawdza, czy na wskazanym przez gracza polu znajduje się jednostka lub miasto.
     *
     * Najpierw przelicza współrzędne ekranu na współrzędne świata gry,
     * następnie znajduje najbliższy heks i sprawdza obecność jednostki oraz miasta.
     */
    private fun handleMapTap(screenX: Int, screenY: Int) {
        // Aby nie nakładać akcji, ignorujemy wykonywane akcje w trakcie trwania animacji walki.
        if (combatAnimator.isPlaying) {
            return
        }

        // Zamieniamy współrzędne ekranu na współrzędne świata gry.
        val screenPosition = Vector3(
            screenX.toFloat(), screenY.toFloat(), 0f
        )

        val worldPosition = worldCamera.unproject(
            screenPosition,
            stage.viewport.screenX.toFloat(),
            stage.viewport.screenY.toFloat(),
            stage.viewport.screenWidth.toFloat(),
            stage.viewport.screenHeight.toFloat()
        )

        // Zamieniamy pozycję świata na współrzędne heksagonu.
        val hexCoordinate = worldRenderer.worldToAxial(
            worldPosition.x, worldPosition.y, HEXAGON_SIZE
        )

        val worldTile = client.state.world[hexCoordinate]

        val unitOnTile = when (worldTile) {
            is WorldTileView.Visible -> worldTile.unit
            else -> null
        }?.takeIf { it.isAlive }

        val cityOnTile = when (worldTile) {
            is WorldTileView.Explored -> worldTile.city
            is WorldTileView.Visible -> worldTile.city
            else -> null
        }

        val currentSelected = selectedUnit?.takeIf { it.isAlive }

        if (unitOnTile != null) {
            // Kliknięcie wrogiej jednostki przy zaznaczonej własnej -> próba ataku.
            if (currentSelected != null && unitOnTile.civilizationId != currentSelected.civilizationId) {
                performAttack(currentSelected, unitOnTile)
                return
            }

            // Ponowne kliknięcie w zaznaczoną jednostkę odznacza ją (lub otwiera miasto, jeśli na nim stoi).
            if (unitOnTile == currentSelected) {
                if (cityOnTile != null && cityOnTile is DetailedCityView) {
                    openCityWindow(cityOnTile)
                } else {
                    selectedUnit = null
                    refreshHud()
                }
                return
            }

            // Została wybrana inna jednostka, którą zarządza gracz.
            if (unitOnTile is DetailedUnitView && unitOnTile.isAlive) {
                selectedUnit = unitOnTile
                refreshHud()
                return
            }

            return
        }

        if (cityOnTile != null && cityOnTile is DetailedCityView) {
            openCityWindow(cityOnTile)
            return
        }

        if (currentSelected == null) {
            selectedUnit = null
            refreshHud()
            bottomBar.showStatus("Brak jednostki na tym polu (${hexCoordinate.q}, ${hexCoordinate.r})")
            return
        }

        when (val result = client.dispatch(MoveUnitCommand(currentSelected.id, hexCoordinate))) {
            is Result.Success -> refreshHud()
            is Result.Error -> {
                game.audio.play(AudioCue.ERROR, GameAudio.DEFAULT_UI_SOUND_VOLUME)
                bottomBar.showError(result.error.message)
            }
        }
    }

    private fun performSaveGame() {
        // TODO
    }

    /**
     * Wysyła do silnika polecenie ataku [attacker] na [target] i przekazuje wynikowe zdarzenia
     * do [combatAnimator]. Zrzut stanu obu jednostek jest pobierany przed wywołaniem dispatch(),
     * ponieważ silnik natychmiast aktualizuje HP oraz usuwa zniszczone jednostki.
     */
    private fun performAttack(attacker: UnitView, target: UnitView) {
        // Zapisujemy stan wizualny przed dispatch(), bo silnik natychmiast zmodyfikuje HP lub usunie jednostkę.
        val snapshots = mapOf(
            attacker.id to attacker.toCombatSnapshot(HEXAGON_SIZE),
            target.id to target.toCombatSnapshot(HEXAGON_SIZE),
        )

        when (val result = client.dispatch(AttackUnitCommand(attacker.id, target.id))) {
            is Result.Success -> {
                bottomBar.showStatus(
                    "${attacker.definition.displayName} atakuje ${target.definition.displayName}!"
                )
                // FIXME: Animator powinien obserwować eventy z clienta (client.updates), a nie wyniki wywołania komend.
                combatAnimator.play(result.value, snapshots)
            }

            is Result.Error -> {
                game.audio.play(AudioCue.ERROR, GameAudio.DEFAULT_UI_SOUND_VOLUME)
                bottomBar.showError(result.error.message)
            }
        }
    }

    /** Otwiera modalne okno zarządzania wybranym miastem nad mapą. */
    private fun openCityWindow(city: DetailedCityView) {
        closeCityWindow()
        val window = CityWindow(
            skin = skin,
            assets = game.assets,
            audio = game.audio,
            client = client,
            model = CityWindowModel(
                // TODO: Zamiast wyliczać takie rzeczy w rendererze, powinniśmy mieć do nich bezpośredni dostęp z widoków.
//                buildingRuleset = game.buildingRuleset,
//                unitRuleset = game.unitRuleset,
            ),
            civilization = client.state.civilizations[client.civilizationId] as DetailedCivilizationView,
            city = city,
            onStateChanged = { refreshHud() },
            onClose = { closeCityWindow() },
        )
        activeCityWindow = window
        stage.addActor(window)
    }

    /** Zamyka aktualnie otwarte okno miasta, jeśli istnieje. */
    private fun closeCityWindow() {
        activeCityWindow?.remove()
        activeCityWindow = null
    }

    /** Obsługuje akcję wybraną z dolnego paska dla aktualnie zaznaczonej jednostki. */
    private fun handleUnitAction(action: UnitAction) {
        if (combatAnimator.isPlaying) {
            return
        }
        val unit = selectedUnit ?: return

        when (action) {
            UnitAction.FoundCity -> performFoundCity(unit)
            UnitAction.Fortify -> performFortify(unit)
            UnitAction.Disband -> performDisband(unit)
        }
    }

    /**
     * Wysyła do silnika polecenie ufortyfikowania zaznaczonej jednostki.
     */
    private fun performFortify(unit: UnitView) {
        // TODO: Wywołać komendę silnika po jej dodaniu i na Result.Success odświeżyć HUD.
        bottomBar.showStatus("[MOCK] Ufortyfikowano jednostkę: ${unit.definition.displayName}")
        refreshHud()
    }

    /**
     * Wysyła do silnika polecenie rozwiązania zaznaczonej jednostki.
     */
    private fun performDisband(unit: UnitView) {
        // TODO: Wywołać komendę silnika po jej dodaniu,
        //       a po sukcesie zatrzymać ewentualne pętle audio jednostki (LoopSource.Unit(unit.id)), wyczyścić selectedUnit i odświeżyć HUD.
        bottomBar.showStatus("[MOCK] Rozwiązano jednostkę: ${unit.definition.displayName}")
        refreshHud()
    }

    /**
     * Wysyła do silnika polecenie założenia miasta przez zaznaczonego osadnika.
     * Po sukcesie odtwarza dźwięk, usuwa dekoracje z nowego pola miasta i odświeża HUD.
     */
    private fun performFoundCity(unit: UnitView) {
        when (val result = client.dispatch(FoundCityCommand(unit.id))) {
            is Result.Success -> {
                game.audio.play(AudioCue.CITY_FOUNDED, GameAudio.DEFAULT_UI_SOUND_VOLUME)
                selectedUnit = null
                // Przebudowujemy warstwę dekoracji, żeby usunąć je spod nowo założonego miasta.
                decorationSprites = buildDecorations()
                refreshHud()
                bottomBar.showSuccess("Założono nowe miasto!")
            }

            is Result.Error -> {
                game.audio.play(AudioCue.ERROR, GameAudio.DEFAULT_UI_SOUND_VOLUME)
                bottomBar.showError(result.error.message)
                refreshHud()
            }
        }
    }

    override fun drawBackground(delta: Float) {
        renderWorld()
    }

    private fun renderWorld() {
        renderWorldTiles()
        renderWorldObjects()
        renderCombatTexts()
    }

    private fun renderWorldTiles() {
        worldRenderer.renderTiles(
            world = client.state.world,
            camera = worldCamera,
            hexagonSize = HEXAGON_SIZE,
        )
    }

    /** Rysuje miasta, dekoracje i jednostki. */
    private fun renderWorldObjects() {
        worldRenderer.renderWorldObjects(
            cities = citySprites(),
            decorations = decorationSprites,
            units = unitSprites(),
            camera = worldCamera,
            hexSize = HEXAGON_SIZE,
            stateTime = time,
            fadeOccluders = true,
        )
    }

    private fun renderCombatTexts() {
        worldRenderer.renderCombatTexts(
            texts = combatAnimator.floatingTexts(),
            camera = worldCamera,
            hexSize = HEXAGON_SIZE,
        )
    }

    override fun hide() {
        closeCityWindow()
        worldRenderer.dispose()
        super.hide()
    }
}
