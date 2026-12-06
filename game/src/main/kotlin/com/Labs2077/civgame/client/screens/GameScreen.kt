package com.Labs2077.civgame.client.screens

import com.Labs2077.civgame.CivGame
import com.Labs2077.civgame.client.decoration.DecorationPlanner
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
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.labs2077.civilization.client.Client
import com.labs2077.civilization.core.api.commands.MoveUnitCommand
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.map_generation.ClusterMapGenerator
import com.labs2077.civilization.core.map_generation.MapGenerationConfig
import com.labs2077.civilization.core.map_generation.MapGenerator
import com.labs2077.civilization.core.models.City
import com.labs2077.civilization.core.models.Civilization
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.TerrainMap
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.core.models.UnitDefinitionId
import com.labs2077.civilization.engine.Rules
import com.labs2077.civilization.engine.createEngine
import kotlin.math.max
import com.badlogic.gdx.graphics.g2d.Animation
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable

/**
 * Ekran rozgrywki wyświetlający siatkę heksagonalną z losowymi skupiskami terenów,
 * warstwę dekoracji generowaną przez [DecorationPlanner] i [DecorationLayer], miasta cywilizacji
 * oraz jednostki z uwzględnieniem przesłaniania przez dekoracje.
 *
 * TODO: Docelowo ekran zostanie w pełni zasilony stanem z silnika gry.
 */
class GameScreen(game: CivGame, initialCivilizations: List<Civilization>) : UiScreen(game) {
    private companion object {
        const val MAP_WIDTH = 14
        const val MAP_HEIGHT = 10
        const val MAP_SEED = 77L
    }

    /** Całkowity czas działania ekranu w sekundach — służy do wybierania klatek animacji. */
    private var time = 0f

    /** Promień heksagonu (odległość od środka do wierzchołka) w jednostkach świata gry. */
    private val hexSize = 3f

    private val worldCamera = GameCamera(viewportWidth = 40f, viewportHeight = 22.5f)
    private val worldRenderer = WorldRenderer(game.assets)

    /** TODO: Domyślnie oczywiście mapa generowana w silniku i jedynie wykorzystywana w ekranie gry */
    private val mapGenerator: MapGenerator = ClusterMapGenerator()
    private val worldMap: TerrainMap = mapGenerator.generate(
        config = MapGenerationConfig(MAP_WIDTH, MAP_HEIGHT, MAP_SEED),
        terrains = game.terrainRuleset
    )
    private val worldTiles = worldMap.tiles.toList()
    private var activeCityWindow: CityWindow? = null

    /** Lista wszystkich przechodnich współrzędnych mapy (używana do rozmieszczania miast). */
    private val passableList: List<Hexagon> =
        worldTiles.filter { it.definition.passable }
            .map { it.position }
            .also { check(it.isNotEmpty()) { "Demo mapa nie ma żadnego przechodniego kafelka" } }

    // Jednostka aktualnie zaznaczona przez gracza.
    private var selectedUnit: Unit? = null

    // Etykieta wyświetlająca informację o zaznaczonej jednostce.
    private lateinit var selectionLabel: Label

    // Etykieta wyświetlająca aktualny numer tury.
    private lateinit var turnLabel: Label
    // Animacja przycisku kończenia tury
    private lateinit var endTurnAnimation: Animation<TextureRegion>
    private lateinit var endTurnButton: ImageButton
    private lateinit var endTurnDrawable: TextureRegionDrawable
    // Czas odtwarzania animacji przycisku
    private var endTurnAnimationTime = 0f

    // Informacja, czy animacja jest aktualnie odtwarzana
    private var isEndTurnAnimating = false
    /*
     * Miasta startowe cywilizacji: pierwsza cywilizacja trafia na początek listy przechodnich
     * kafelków, a ostatnia na jej koniec, aby rozsunąć miasta na mapie.
     */
    private val civilizations: List<Civilization> =
        initialCivilizations.onEachIndexed { index, civilization ->
            val position =
                passableList[index * (passableList.size - 1) / max(
                    1,
                    initialCivilizations.size - 1
                )]
            val city = City(
                civilization = civilization,
                name = "Miasto ${index + 1}",
                level = game.cityLevelRuleset.initial,
                position = position
            )
            civilization.add(city)
        }

    private val units: List<Unit> = run {
        val scoutDefinition = requireNotNull(
            game.unitRuleset.definitions[UnitDefinitionId("scout")]
        ) {
            "Brak definicji Zwiadowcy w rulesecie"
        }

        val cityPositions = civilizations
            .flatMap { it.cities }
            .map { it.position }
            .toSet()

        val availablePositions = passableList.filterNot { it in cityPositions }

        check(availablePositions.size >= civilizations.size) {
            "Za mało wolnych pól na rozmieszczenie jednostek początkowych"
        }

        civilizations.mapIndexed { index, civilization ->
            val positionIndex = index * (availablePositions.size - 1) /
                    max(1, civilizations.size - 1)

            Unit(
                definition = scoutDefinition,
                civilization = civilization,
                position = availablePositions[positionIndex]
            ).also(civilization::add)
        }
    }

    private val rules = with(game) {
        Rules(
            buildingRuleset = buildingRuleset,
            cityLevelRuleset = cityLevelRuleset,
            unitRuleset = unitRuleset,
            terrainRuleset = terrainRuleset,
        )
    }

    private val gameState = GameState(
        map = worldMap,
        players = civilizations.map { it.player },
        civilizations = civilizations
    )

    private val engine = createEngine(rules, gameState)

    private val clients = civilizations.map { civilization ->
        Client(
            player = civilization.player,
            engine = engine
        )
    }

    // TODO: docelowo ziarno pochodzi z ustawień nowej gry lub wczytanego zapisu
    private var mapSeed = 2077L

    /** Posortowana warstwa dekoracji; przebudowywana wyłącznie przy zmianie mapy lub seeda, nie w render(). */
    private var decorationSprites = buildDecorations()

    // Roboczy wektor wielokrotnego użytku, żeby nie alokować co klatkę.
    private val unitWorldPosition = Vector2()

    init {
        // Ustawiamy kamerę na geometrycznym środku wygenerowanej mapy.
        val center = Vector2()
        var sumX = 0f
        var sumY = 0f
        worldTiles.forEach {
            HexLayout.axialToWorld(it.position, hexSize, center)
            sumX += center.x
            sumY += center.y
        }
        worldCamera.moveTo(sumX / worldTiles.size, sumY / worldTiles.size)
        worldCamera.changeZoom(1.4f)
    }

    /**
     * Planuje rozmieszczenie dekoracji dla aktualnej mapy i zamienia plan na listę posortowaną
     * algorytmem malarza (od tyłu do przodu). Pola zajęte przez miasta są pomijane.
     */
    private fun buildDecorations() = DecorationLayer.build(
        plan = DecorationPlanner.planMap(
            tiles = worldTiles,
            ruleset = game.decorationRuleset,
            mapSeed = mapSeed,
            suppressed = citySprites().map { it.tile }
                .toSet()
        ),
        hexSize = hexSize
    )

    /** Buduje listę [CitySprite] dla wszystkich miast cywilizacji przekazywaną do [WorldRenderer.renderWorldObjects]. */
    private fun citySprites(): List<CitySprite> = civilizations.flatMap { civ ->
        civ.cities.map { CitySprite(it) }
    }

    /** Buduje listę [UnitSprite] w bieżących pozycjach świata dla wszystkich żywych jednostek cywilizacji. */
    private fun unitSprites(): List<UnitSprite> = civilizations
        .flatMap { it.units }
        .filter { it.isAlive }
        .map { unit ->
            HexLayout.axialToWorld(unit.position, hexSize, unitWorldPosition)
            UnitSprite(
                civilizationId = unit.civilization.id,
                unitTypeId = unit.definition.id,
                x = unitWorldPosition.x,
                y = unitWorldPosition.y,
                moving = false,
                flipX = false
            )
        }

    private fun initializeEndTurnAnimation() {
        val frames = game.assets.uiFrames("endturn")

        endTurnAnimation = Animation(
            1f / frames.size,
            frames
        )

        endTurnAnimation.playMode = Animation.PlayMode.NORMAL
    }

    /** Aktualizuje elementy HUD (m.in. etykietę wybranej jednostki) po zmianie stanu gry. */
    private fun refreshHud() {
        val unit = selectedUnit
        if (unit != null && unit.isAlive) {
            selectionLabel.setText(
                "Wybrano jednostke ${unit.id} (gracz ${unit.civilization.id})"
            )
        } else {
            selectedUnit = null
            selectionLabel.setText("Nie wybrano jednostki")
        }
    }

    private fun refreshTurnLabel(turnNumber: Int) {
        turnLabel.setText("Tura: $turnNumber")
    }
    private fun playEndTurnAnimation() {
        endTurnAnimationTime = 0f
        isEndTurnAnimating = true
        endTurnButton.isDisabled = true
    }

    private fun onEndTurnClicked() {
        if (isEndTurnAnimating) return

        playEndTurnAnimation()
    }

    /** Buduje górny pasek narzędziowy Scene2D nad obszarem renderowanej mapy. */
    override fun build(root: Table) {
        initializeEndTurnAnimation()

        val menuButton = TextButton("Menu", skin).apply {
            pad(10f, 30f, 10f, 30f)
            onClick { switchTo(MenuScreen(game)) }
        }
        endTurnDrawable = TextureRegionDrawable(
            endTurnAnimation.keyFrames.first()
        )

        endTurnButton = ImageButton(endTurnDrawable).apply {
            onClick {
                onEndTurnClicked()
            }
        }
        selectionLabel = label("Nie wybrano jednostki").apply {
            setPosition(30f, 30f)
        }

        turnLabel = label("Tura: 1")

        val buttons = Table().apply {
            add(menuButton)
            add(turnLabel).padLeft(20f)
        }

        root.pad(30f)
            .top()
        root.add(buttons)
            .colspan(3)
            .left()
            .padTop(10f)
            .row()
        root.add(endTurnButton)
            .expand()
            .right()
            .bottom()
            .size(110f)
            .pad(20f)
            .row()

        stage.addActor(selectionLabel)
    }

    override fun update(delta: Float) {
        time += delta

        if (!isEndTurnAnimating) return

        endTurnAnimationTime += delta

        if (endTurnAnimation.isAnimationFinished(endTurnAnimationTime)) {
            isEndTurnAnimating = false
            endTurnAnimationTime = 0f
            endTurnDrawable.region = endTurnAnimation.keyFrames.first()
            endTurnButton.isDisabled = false
        } else {
            endTurnDrawable.region = endTurnAnimation.getKeyFrame(
                endTurnAnimationTime,
                false
            )
        }
    }

    override fun onResize(width: Int, height: Int) {
        if (width == 0 || height == 0) return
        // Dopasowujemy wysokość widoku kamery świata do proporcji okna, utrzymując stałą szerokość logiczną.
        worldCamera.viewportWidth = 40f
        worldCamera.viewportHeight = worldCamera.viewportWidth *
                stage.viewport.worldHeight / stage.viewport.worldWidth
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
            }
        )
    }

    /**
     * Sprawdza, czy na wskazanym przez gracza polu znajduje się jednostka lub miasto.
     *
     * Najpierw przelicza współrzędne ekranu na współrzędne świata gry,
     * następnie znajduje najbliższy heks i sprawdza obecność jednostki oraz miasta.
     */
    private fun handleMapTap(screenX: Int, screenY: Int) {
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
            worldPosition.x, worldPosition.y, hexSize
        )

        // Sprawdzamy, czy na wskazanym heksie znajduje się jednostka lub miasto.
        val unitOnTile = civilizations.flatMap { it.units }
            .firstOrNull { it.isAlive && it.position == hexCoordinate }
        val cityOnTile = civilizations.flatMap { it.cities }
            .firstOrNull { it.position == hexCoordinate }

        // Jeśli na polu stoi jednostka i nie była jeszcze wybrana, zaznaczamy ją.
        // Drugie kliknięcie w kafelek miasta (lub kliknięcie pustego miasta) otwiera okno miasta.
        if (unitOnTile != null) {
            if (unitOnTile != selectedUnit) {
                selectedUnit = unitOnTile
                refreshHud()
            }
            return
        }

        if (cityOnTile != null) {
            openCityWindow(cityOnTile)
            return
        }

        val unit = selectedUnit

        if (unit == null || !unit.isAlive) {
            selectedUnit = null
            selectionLabel.setText(
                "Brak jednostki na tym polu (${hexCoordinate.q}, ${hexCoordinate.r})"
            )
            return
        }

        val client = clients.firstOrNull {
            it.player.id == unit.civilization.player.id
        }

        if (client == null) {
            selectionLabel.setText("Nie znaleziono klienta dla jednostki")
            return
        }

        when (val result = client.dispatch(
            MoveUnitCommand(unit.id, hexCoordinate)
        )) {
            is Result.Success<*> -> {
                refreshHud()
            }

            is Result.Error<*> -> {
                selectionLabel.setText(result.error.message)
            }

            else -> {
                selectionLabel.setText("Nieznany wynik polecenia")
            }
        }
    }

    /** Otwiera modalne okno zarządzania wybranym miastem nad mapą. */
    private fun openCityWindow(city: City) {
        closeCityWindow()
        val window = CityWindow(
            skin = skin,
            assets = game.assets,
            audio = game.gameAudio,
            // TODO: docelowo klient będzie tworzony w silniku gry i przekazywany do ekranu, a nie tworzony w ekranie
            client = clients.first(),
            model = CityWindowModel(
                buildingRuleset = game.buildingRuleset,
                unitRuleset = game.unitRuleset
            ),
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

    override fun drawBackground(delta: Float) {
        /*
         * Zachowujemy kolejność warstw:
         * najpierw kafelki terenu, a następnie obiekty świata (miasta, dekoracje i jednostki)
         * scalane w jednym przebiegu z sortowaniem po osi Y.
         */
        worldRenderer.renderTiles(tiles = worldTiles, camera = worldCamera, hexSize = hexSize)
        worldRenderer.renderWorldObjects(
            cities = citySprites(),
            decorations = decorationSprites,
            units = unitSprites(),
            camera = worldCamera,
            hexSize = hexSize,
            stateTime = time,
            fadeOccluders = true
        )
    }

    override fun hide() {
        closeCityWindow()
        worldRenderer.dispose()
        super.hide()
    }
}
