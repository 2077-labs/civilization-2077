package com.Labs2077.civgame.client.screens

import com.Labs2077.civgame.CivilizationGame
import com.Labs2077.civgame.client.combat.CombatAnimator
import com.Labs2077.civgame.client.combat.GameCombatAudio
import com.Labs2077.civgame.client.combat.toSprite
import com.Labs2077.civgame.client.decoration.DecorationPlanner
import com.Labs2077.civgame.client.decoration.DecorationRuleset
import com.Labs2077.civgame.client.rendering.CitySprite
import com.Labs2077.civgame.client.rendering.DecorationLayer
import com.Labs2077.civgame.client.rendering.HexLayout
import com.Labs2077.civgame.client.rendering.UnitSprite
import com.Labs2077.civgame.client.rendering.WorldRenderer
import com.Labs2077.civgame.client.rendering.camera.GameCamera
import com.Labs2077.civgame.client.ui.UiScreen
import com.Labs2077.civgame.client.units.UnitAnimation
import com.badlogic.gdx.graphics.g2d.Animation
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.labs2077.civilization.core.api.Client
import com.labs2077.civilization.core.views.DetailedUnitView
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
    private val worldSeed: Long, // Na potrzeby dekoracji, może w przyszłości jakoś wrzucić w client.state.world?
) : UiScreen(game), CoroutineScope by RenderingScope() {

    companion object {
        /** Promień heksagonu (odległość od środka do wierzchołka) w jednostkach świata gry. */
        private const val HEXAGON_SIZE = 3f
    }

    /** Całkowity czas działania ekranu w sekundach — służy do wybierania klatek animacji. */
    private var time = 0f

    /** Jednostka aktualnie zaznaczona przez gracza. */
    private var selectedUnit: DetailedUnitView? = null

    private val camera = GameCamera(viewportWidth = 40f, viewportHeight = 22.5f)

    init {
        // Każdy gracz na start otrzymuje jedną jednostkę.
        val unit = client.state.units.values.first { unit ->
            unit.civilizationId == client.civilizationId
        }

        val position = HexLayout.axialToWorld(unit.position, HEXAGON_SIZE)

        camera.moveTo(position.x, position.y)
        camera.changeZoom(1.4f)
    }

    /** Posortowana warstwa dekoracji; przebudowywana wyłącznie przy zmianie mapy lub seeda, nie w render(). */
    private var decorationSprites = buildDecorations()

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

    private val worldRenderer = WorldRenderer(game.assets)

    private lateinit var turnLabel: Label

    private lateinit var endTurnAnimation: Animation<TextureRegion>

    override fun build(root: Table) {
        endTurnAnimation = game.assets.uiAnimation(
            id = "endturn", duration = 1f, mode = Animation.PlayMode.NORMAL,
        )

        val topBarPanel = createTopBarPanel()
        val bottomBarPanel = createBottomBarPanel()

        root.add(topBarPanel).left().top().pad(24f, 24f, 0f, 24f).row()
        // Środkowa część pozostaje pusta — pod spodem renderowana jest mapa.
        root.add().expand().fill().row()
        root.add(bottomBarPanel).growX().bottom()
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

        val panel = Table().apply {
            add(endTurnButton)
        }
        // TODO: BottomHudBar
        // bottomBar = BottomHudBar(
        //     skin = skin,
        //     audio = game.gameAudio,
        //     endTurnButton = endTurnButton,
        //     onAction = ::handleUnitAction,
        //     assets = game.assets
        // )

        return panel
    }

    private fun createMenuButton(): TextButton {
        return TextButton("Menu", skin).apply {
            pad(10f, 30f, 10f, 30f)
            onClick { openMenuScreen() }
        }
    }

    private fun createTurnLabel(): Label {
        return label("Tura: 1")
    }

    private fun createEndTurnButton(): ImageButton {
        val drawable = TextureRegionDrawable(
            endTurnAnimation.keyFrames.first(),
        )
        return ImageButton(drawable).apply {
            onClick { onEndTurnClicked() }
        }
    }

    private fun openMenuScreen() {
//        switchTo(GameMenuScreen(game)) // TODO
    }

    private fun onEndTurnClicked() {
        // TODO
    }

    override fun onResume() {
        // Po utracie kontekstu OpenGL atlasy są odbudowywane, więc czyścimy cache animacji w rendererze.
        worldRenderer.onAssetsRebuilt()
    }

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
            mapSeed = worldSeed,
            suppressed = citySprites().map { it.tile }.toSet(),
        ),
        hexSize = HEXAGON_SIZE,
    )

    /** Aktualizuje elementy HUD po zmianie stanu gry. */
    private fun refreshHud() {
        // Sprawdzamy także obecność na liście cywilizacji.
        // FIXME: Może lepiej ten warunek sprawdzić przy wybieraniu unita?
        val unit = selectedUnit?.takeIf { it.isAlive }

        if (unit != null) {
            // TODO
//            bottomBar.showUnit(
//                unit.toDetailedView(), bottomBarModel.actionsFor(unit.toDetailedView())
//            )
        } else {
            // TODO
            selectedUnit = null
//            bottomBar.clearUnit()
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
            camera = camera,
            hexagonSize = HEXAGON_SIZE,
        )
    }

    /** Rysuje miasta, dekoracje i jednostki. */
    private fun renderWorldObjects() {
        worldRenderer.renderWorldObjects(
            cities = citySprites(),
            decorations = decorationSprites,
            units = unitSprites(),
            camera = camera,
            hexSize = HEXAGON_SIZE,
            stateTime = time,
            fadeOccluders = true,
        )
    }

    private fun renderCombatTexts() {
        worldRenderer.renderCombatTexts(
            texts = combatAnimator.floatingTexts(),
            camera = camera,
            hexSize = HEXAGON_SIZE,
        )
    }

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

    override fun hide() {
//        closeCityWindow() // TODO
        worldRenderer.dispose()
        super.hide()
    }
}

//    /** TODO: Domyślnie oczywiście mapa generowana w silniku i jedynie wykorzystywana w ekranie gry */
//    private val worldMap: TerrainMap = generatedMap.map
//    private val worldTiles = worldMap.tiles.toList()
//    private var activeCityWindow: CityWindow? = null
//
//    /** Lista wszystkich przechodnich współrzędnych mapy (używana do rozmieszczania miast). */
//    private val passableList: List<Hexagon> = worldTiles.filter { it.definition.passable }
//        .map { it.position }
//        .also { check(it.isNotEmpty()) { "Demo mapa nie ma żadnego przechodniego kafelka" } }
//
//    // Reprezentuje dolny pasek HUD z informacjami o zaznaczonej jednostce i jej akcjach.
//    private val bottomBarModel = BottomBarModel()
//    private lateinit var bottomBar: BottomHudBar
//
//    // Etykieta wyświetlająca aktualny numer tury.
//    private lateinit var turnLabel: Label
//
//    // Animacja przycisku kończenia tury.
//    private lateinit var endTurnAnimation: Animation<TextureRegion>
//    private lateinit var endTurnButton: ImageButton
//    private lateinit var endTurnDrawable: TextureRegionDrawable
//
//    // Czas odtwarzania animacji.
//    private var endTurnAnimationTime = 0f
//
//    // Informacja, czy animacja jest aktualnie odtwarzana.
//    private var isEndTurnAnimating = false
//
//    private val civilizations: List<Civilization> =
//        initialCivilizations.onEachIndexed { index, civilization ->
//            val position = generatedMap.startPositions[index]
//            val city = City(
//                civilization = civilization,
//                name = "Miasto ${index + 1}",
//                level = game.cityLevelRuleset.initial,
//                position = position
//            )
//            civilization.add(city)
//        }
//
//    private val visibilityCivilization: Civilization = civilizations.first()
//    private val exploredTiles = mutableSetOf<Hexagon>()
//
//    init {
//        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
//
//        clients = civilizations.map { civilization ->
//            LocalClient(playerId = civilization.player.id, engine, scope)
//        }
//
//        clients.forEach { client ->
//            scope.launch {
//                client.updates.collect { snapshot ->
//                    println("client for ${client.playerId}:\t $snapshot")
//                }
//            }
//        }
//    }
//
//    private fun refreshTurnLabel(turnNumber: Int) {
//        turnLabel.setText("Tura: $turnNumber")
//    }
//
//    private fun playEndTurnAnimation() {
//        endTurnAnimationTime = 0f
//        isEndTurnAnimating = true
//        endTurnButton.isDisabled = true
//    }
//
//    private fun onEndTurnClicked() {
//        if (isEndTurnAnimating || combatAnimator.isPlaying) return
//
//        playEndTurnAnimation()
//    }
//
//
//    override fun update(delta: Float) {
//        time += delta
//        combatAnimator.update(delta)
//
//        if (!isEndTurnAnimating) return
//
//        endTurnAnimationTime += delta
//
//        if (endTurnAnimation.isAnimationFinished(endTurnAnimationTime)) {
//            isEndTurnAnimating = false
//            endTurnAnimationTime = 0f
//            endTurnDrawable.region = endTurnAnimation.keyFrames.first()
//            endTurnButton.isDisabled = false
//        } else {
//            endTurnDrawable.region = endTurnAnimation.getKeyFrame(
//                endTurnAnimationTime, false
//            )
//        }
//    }
//
//    override fun onResize(width: Int, height: Int) {
//        if (width == 0 || height == 0) return
//        // Dopasowujemy wysokość widoku kamery świata do proporcji okna, utrzymując stałą szerokość logiczną.
//        worldCamera.viewportWidth = 40f
//        worldCamera.viewportHeight =
//            worldCamera.viewportWidth * stage.viewport.worldHeight / stage.viewport.worldWidth
//        worldCamera.update()
//    }
//
//    override fun configureInputProcessors() {
//        // Stage jest rejestrowany w UiScreen jako pierwszy, więc UI przechwytuje kliknięcia przed gestami mapy.
//        inputs.addProcessor(
//            MapInputController(worldCamera) { screenX, screenY ->
//                handleMapTap(screenX, screenY)
//            })
//    }
//
//    /**
//     * Sprawdza, czy na wskazanym przez gracza polu znajduje się jednostka lub miasto.
//     *
//     * Najpierw przelicza współrzędne ekranu na współrzędne świata gry,
//     * następnie znajduje najbliższy heks i sprawdza obecność jednostki oraz miasta.
//     */
//    private fun handleMapTap(screenX: Int, screenY: Int) {
//        // Ignorujemy wejście na mapie do zakończenia bieżącej animacji walki, aby nie nakładać akcji.
//        if (combatAnimator.isPlaying) return
//
//        // Zamieniamy współrzędne ekranu na współrzędne świata gry.
//        val screenPosition = Vector3(
//            screenX.toFloat(), screenY.toFloat(), 0f
//        )
//
//        val worldPosition = worldCamera.unproject(
//            screenPosition,
//            stage.viewport.screenX.toFloat(),
//            stage.viewport.screenY.toFloat(),
//            stage.viewport.screenWidth.toFloat(),
//            stage.viewport.screenHeight.toFloat()
//        )
//
//        // Zamieniamy pozycję świata na współrzędne heksagonu.
//        val hexCoordinate = worldRenderer.worldToAxial(
//            worldPosition.x, worldPosition.y, hexSize
//        )
//
//        // Sprawdzamy, czy na wskazanym heksie znajduje się jednostka lub miasto.
//        val unitOnTile = civilizations.flatMap { it.units }
//            .firstOrNull { it.isAlive && it.position == hexCoordinate }
//        val cityOnTile =
//            civilizations.flatMap { it.cities }.firstOrNull { it.position == hexCoordinate }
//
//        val currentSelected = selectedUnit?.takeIf { it.isAlive }
//
//        if (unitOnTile != null) {
//            // Kliknięcie wrogiej jednostki przy zaznaczonej własnej -> próba ataku.
//            if (currentSelected != null && unitOnTile.civilization.id != currentSelected.civilization.id) {
//                performAttack(currentSelected, unitOnTile)
//                return
//            }
//
//            // Ponowne kliknięcie w zaznaczoną jednostkę odznacza ją (lub otwiera miasto, jeśli na nim stoi).
//            if (unitOnTile == currentSelected) {
//                if (cityOnTile != null) {
//                    openCityWindow(cityOnTile)
//                } else {
//                    selectedUnit = null
//                    refreshHud()
//                }
//                return
//            }
//
//            selectedUnit = unitOnTile
//            refreshHud()
//            return
//        }
//
//        if (cityOnTile != null) {
//            openCityWindow(cityOnTile)
//            return
//        }
//
//        if (currentSelected == null) {
//            selectedUnit = null
//            refreshHud()
//            bottomBar.showStatus("Brak jednostki na tym polu (${hexCoordinate.q}, ${hexCoordinate.r})")
//            return
//        }
//
//        val client = clientFor(currentSelected.civilization.player.id)
//        if (client == null) {
//            bottomBar.showError("Nie znaleziono klienta dla jednostki")
//            return
//        }
//
//        when (val result = client.dispatch(MoveUnitCommand(currentSelected.id, hexCoordinate))) {
//            is Result.Success -> refreshHud()
//            is Result.Error -> {
//                game.gameAudio.play(AudioCue.ERROR, GameAudio.DEFAULT_UI_SOUND_VOLUME)
//                bottomBar.showError(result.error.message)
//            }
//        }
//    }
//
//    /**
//     * Wysyła do silnika polecenie ataku [attacker] na [target] i przekazuje wynikowe zdarzenia
//     * do [combatAnimator]. Zrzut stanu obu jednostek jest pobierany przed wywołaniem dispatch(),
//     * ponieważ silnik natychmiast aktualizuje HP oraz usuwa zniszczone jednostki.
//     */
//    private fun performAttack(attacker: Unit, target: Unit) {
//        // TODO: MOCK do czasu wprowadzenia tur: klientem jest właściciel aktualnie zaznaczonej jednostki.
//        val client = clientFor(attacker.civilization.player.id)
//        if (client == null) {
//            bottomBar.showError("Nie znaleziono klienta dla atakującej jednostki")
//            return
//        }
//
//        // Zapisujemy stan wizualny przed dispatch(), bo silnik natychmiast zmodyfikuje HP lub usunie jednostkę.
//        val snapshots = mapOf(
//            attacker.id to attacker.toCombatSnapshot(hexSize),
//            target.id to target.toCombatSnapshot(hexSize),
//        )
//
//        when (val result = client.dispatch(AttackUnitCommand(attacker.id, target.id))) {
//            is Result.Success -> {
//                bottomBar.showStatus(
//                    "${attacker.definition.displayName} atakuje ${target.definition.displayName}!"
//                )
//                // FIXME: Animator powinien obserwować zmiany z clienta (client.updates), a nie wyniki wywołania komend.
//                combatAnimator.play(result.value, snapshots)
//            }
//
//            is Result.Error -> {
//                game.gameAudio.play(AudioCue.ERROR, GameAudio.DEFAULT_UI_SOUND_VOLUME)
//                bottomBar.showError(result.error.message)
//            }
//        }
//    }
//
//    /** Otwiera modalne okno zarządzania wybranym miastem nad mapą. */
//    private fun openCityWindow(city: City) {
//        // TODO: Odwoływanie się do aktualnego klienta w turze.
//        val client = clientFor(city.civilization.player.id)
//        if (client == null) {
//            bottomBar.showError("Nie znaleziono klienta dla miasta")
//            return
//        }
//
//        closeCityWindow()
//        val window = CityWindow(
//            skin = skin,
//            assets = game.assets,
//            audio = game.gameAudio,
//            client = client,
//            model = CityWindowModel(
//                buildingRuleset = game.buildingRuleset, unitRuleset = game.unitRuleset
//            ),
//            civilization = city.civilization.toDetailedView(),
//            city = city.toDetailedView(),
//            onStateChanged = { refreshHud() },
//            onClose = { closeCityWindow() },
//        )
//        activeCityWindow = window
//        stage.addActor(window)
//    }
//
//    /** Zamyka aktualnie otwarte okno miasta, jeśli istnieje. */
//    private fun closeCityWindow() {
//        activeCityWindow?.remove()
//        activeCityWindow = null
//    }
//
//    /** Obsługuje akcję wybraną z dolnego paska dla aktualnie zaznaczonej jednostki. */
//    private fun handleUnitAction(action: UnitAction) {
//        if (combatAnimator.isPlaying) return
//        val unit = selectedUnit?.takeIf { it.isAlive && it in it.civilization.units } ?: return
//
//        when (action) {
//            UnitAction.FoundCity -> performFoundCity(unit)
//            UnitAction.Fortify -> performFortify(unit)
//            UnitAction.Disband -> performDisband(unit)
//        }
//    }
//
//    /**
//     * Wysyła do silnika polecenie ufortyfikowania zaznaczonej jednostki.
//     */
//    private fun performFortify(unit: Unit) {
//        // TODO: Znowu zmockowane pozyskiwanie klienta
//        val client = clientFor(unit.civilization.player.id)
//        if (client == null) {
//            bottomBar.showError("Nie znaleziono klienta dla jednostki")
//            return
//        }
//
//        // TODO: Wywołać komendę silnika po jej dodaniu i na Result.Success odświeżyć HUD.
//        bottomBar.showStatus("[MOCK] Ufortyfikowano jednostkę: ${unit.definition.displayName}")
//        refreshHud()
//    }
//
//    /**
//     * Wysyła do silnika polecenie trwałego rozwiązania zaznaczonej jednostki.
//     */
//    private fun performDisband(unit: Unit) {
//        // TODO: Znowu zmockowane pozyskiwanie klienta
//        val client = clientFor(unit.civilization.player.id)
//        if (client == null) {
//            bottomBar.showError("Nie znaleziono klienta dla jednostki")
//            return
//        }
//
//        // TODO: Wywołać komendę silnika po jej dodaniu,
//        // a po sukcesie zatrzymać ewentualne pętle audio jednostki (LoopSource.Unit(unit.id)), wyczyścić selectedUnit i odświeżyć HUD.
//        bottomBar.showStatus("[MOCK] Rozwiązano jednostkę: ${unit.definition.displayName}")
//        refreshHud()
//    }
//
//    /**
//     * Wysyła do silnika polecenie założenia miasta przez zaznaczonego osadnika.
//     * Po sukcesie odtwarza dźwięk, usuwa dekoracje z nowego pola miasta i odświeża HUD.
//     */
//    private fun performFoundCity(unit: Unit) {
//        // TODO: Znowu zmockowane pozyskiwanie klienta
//        val client = clientFor(unit.civilization.player.id)
//        if (client == null) {
//            bottomBar.showError("Nie znaleziono klienta dla jednostki")
//            return
//        }
//
//        when (val result = client.dispatch(FoundCityCommand(unit.id))) {
//            is Result.Success -> {
//                game.gameAudio.play(AudioCue.CITY_FOUNDED, GameAudio.DEFAULT_UI_SOUND_VOLUME)
//                selectedUnit = null
//                // Przebudowujemy warstwę dekoracji, żeby usunąć je spod nowo założonego miasta.
//                decorationSprites = buildDecorations()
//                refreshHud()
//                bottomBar.showSuccess("Założono nowe miasto!")
//            }
//
//            is Result.Error -> {
//                game.gameAudio.play(AudioCue.ERROR, GameAudio.DEFAULT_UI_SOUND_VOLUME)
//                bottomBar.showError(result.error.message)
//                refreshHud()
//            }
//        }
//    }
//
//    private fun isTileCurrentlyVisible(position: Hexagon): Boolean {
//        return visibilityCivilization.units.any { unit ->
//            unit.isAlive && unit.position.distanceTo(position) <= unit.definition.vision
//        }
//    }
//
//    private fun updateExploredTiles() {
//        worldTiles.forEach { tile ->
//            if (isTileCurrentlyVisible(tile.position)) {
//                exploredTiles.add(tile.position)
//            }
//        }
//    }
//
//    private fun tileVisibility(position: Hexagon): TileVisibilityState {
//        return when {
//            isTileCurrentlyVisible(position) -> TileVisibilityState.VISIBLE
//
//            position in exploredTiles -> TileVisibilityState.EXPLORED
//
//            else -> TileVisibilityState.UNEXPLORED
//        }
//    }
//
