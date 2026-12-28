package com.Labs2077.civgame.client.screens

import com.Labs2077.civgame.CivGame
import com.Labs2077.civgame.client.assets.audio.AudioCue
import com.Labs2077.civgame.client.assets.audio.GameAudio
import com.Labs2077.civgame.client.combat.CombatAnimator
import com.Labs2077.civgame.client.combat.GameCombatAudio
import com.Labs2077.civgame.client.combat.toCombatSnapshot
import com.Labs2077.civgame.client.combat.toSprite
import com.Labs2077.civgame.client.decoration.DecorationPlanner
import com.Labs2077.civgame.client.input.MapInputController
import com.Labs2077.civgame.client.rendering.CitySprite
import com.Labs2077.civgame.client.rendering.DecorationLayer
import com.Labs2077.civgame.client.rendering.HexLayout
import com.Labs2077.civgame.client.rendering.TileVisibilityState
import com.Labs2077.civgame.client.rendering.UnitSprite
import com.Labs2077.civgame.client.rendering.WorldRenderer
import com.Labs2077.civgame.client.rendering.camera.GameCamera
import com.Labs2077.civgame.client.ui.UiScreen
import com.Labs2077.civgame.client.ui.city.CityWindow
import com.Labs2077.civgame.client.ui.city.CityWindowModel
import com.Labs2077.civgame.client.ui.hud.BottomBarModel
import com.Labs2077.civgame.client.ui.hud.BottomHudBar
import com.Labs2077.civgame.client.ui.hud.UnitAction
import com.Labs2077.civgame.client.units.UnitAnimation
import com.Labs2077.civgame.client.units.UnitMovementAnimator
import com.badlogic.gdx.graphics.g2d.Animation
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.labs2077.civilization.client.local.LocalClient
import com.labs2077.civilization.core.api.Client
import com.labs2077.civilization.core.api.commands.AttackUnitCommand
import com.labs2077.civilization.core.api.commands.FoundCityCommand
import com.labs2077.civilization.core.api.commands.MoveUnitCommand
import com.labs2077.civilization.core.api.events.UnitMovedEvent
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.City
import com.labs2077.civilization.core.models.Civilization
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.PlayerId
import com.labs2077.civilization.core.models.TerrainMap
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.core.models.UnitAbility
import com.labs2077.civilization.core.models.UnitDefinitionId
import com.labs2077.civilization.core.services.map.EntropyMapGenerator
import com.labs2077.civilization.core.services.map.MapGenerationConfig
import com.labs2077.civilization.core.services.map.MapGenerator
import com.labs2077.civilization.engine.Rules
import com.labs2077.civilization.engine.createEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.services.navigation.ProjectedTile
import com.labs2077.civilization.core.services.navigation.findMovementRange
import com.labs2077.civilization.core.services.navigation.findPathBetween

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
    private val movementAnimator = UnitMovementAnimator()
    /**
     * Odpowiada za wizualizację walki między jednostkami, w tym animacje ataku i obrażeń, ale też
     * śmierć, co przez naturę komend wykonywanych w silniku gry od razu by całkowicie usunęło jednostkę
     * z mapy, a my chcemy, aby jednostka zniknęła dopiero po zakończeniu animacji śmierci.
     */
    private val combatAnimator = CombatAnimator(
        attackDurationOf = { civId, unitTypeId ->
            game.assets.unitAnimationDuration(civId, unitTypeId, UnitAnimation.ATTACK.id)
        },
        audioListener = GameCombatAudio(
            audio = game.gameAudio, assets = game.assets
        ),
        onSequenceFinished = { refreshHud() },
    )

    /** TODO: Domyślnie oczywiście mapa generowana w silniku i jedynie wykorzystywana w ekranie gry */
    private val mapGenerator: MapGenerator = EntropyMapGenerator()
    private val generatedMap = mapGenerator.generate(
        config = MapGenerationConfig(
            MAP_WIDTH, MAP_HEIGHT, MAP_SEED, playerCount = initialCivilizations.size
        ), terrains = game.terrainRuleset
    )
    private val worldMap: TerrainMap = generatedMap.map
    private val worldTiles = worldMap.tiles.toList()
    private var activeCityWindow: CityWindow? = null

    /** Lista wszystkich przechodnich współrzędnych mapy (używana do rozmieszczania miast). */
    private val passableList: List<Hexagon> = worldTiles.filter { it.definition.passable }
        .map { it.position }
        .also { check(it.isNotEmpty()) { "Demo mapa nie ma żadnego przechodniego kafelka" } }

    // Jednostka aktualnie zaznaczona przez gracza.
    private var selectedUnit: Unit? = null
    private var hoveredHex: Hexagon? = null
    // Reprezentuje dolny pasek HUD z informacjami o zaznaczonej jednostce i jej akcjach.
    private val bottomBarModel = BottomBarModel()
    private lateinit var bottomBar: BottomHudBar


    // Etykieta wyświetlająca aktualny numer tury.
    private lateinit var turnLabel: Label

    // Animacja przycisku kończenia tury.
    private lateinit var endTurnAnimation: Animation<TextureRegion>
    private lateinit var endTurnButton: ImageButton
    private lateinit var endTurnDrawable: TextureRegionDrawable

    // Czas odtwarzania animacji.
    private var endTurnAnimationTime = 0f

    // Informacja, czy animacja jest aktualnie odtwarzana.
    private var isEndTurnAnimating = false

    private val civilizations: List<Civilization> =
        initialCivilizations.onEachIndexed { index, civilization ->
            val position = generatedMap.startPositions[index]
            val city = City(
                civilization = civilization,
                name = "Miasto ${index + 1}",
                level = game.cityLevelRuleset.initial,
                position = position
            )
            civilization.add(city)
        }

    private val visibilityCivilization: Civilization = civilizations.first()
    private val exploredTiles = mutableSetOf<Hexagon>()

    private val units: List<Unit> = createDemoUnits()

    private val rules = with(game) {
        Rules(
            buildingRuleset = buildingRuleset,
            cityLevelRuleset = cityLevelRuleset,
            unitRuleset = unitRuleset,
            terrainRuleset = terrainRuleset,
        )
    }

    private val gameState = GameState(
        map = worldMap, players = civilizations.map { it.player }, civilizations = civilizations
    )

    private val engine = createEngine(rules, gameState)

    private val clients: List<LocalClient>

    init {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        clients = civilizations.map { civilization ->
            LocalClient(playerId = civilization.player.id, engine, scope)
        }

        clients.forEach { client ->
            scope.launch {
                client.updates.collect { snapshot ->
                    println("client for ${client.playerId}:\t $snapshot")
                }
            }
        }
    }

    // TODO: docelowo ziarno pochodzi z ustawień nowej gry lub wczytanego zapisu
    private var mapSeed = 2077L

    /** Posortowana warstwa dekoracji; przebudowywana wyłącznie przy zmianie mapy lub seeda, nie w render(). */
    private var decorationSprites = buildDecorations()

    // Roboczy wektor wielokrotnego użytku, żeby nie alokować co klatkę.
    private val unitWorldPosition = Vector2()
    private val movementFromPosition = Vector2()
    private val movementToPosition = Vector2()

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
     * TODO: Docelowo jednostki będą tworzone w silniku gry, a nie w UI.
     * Tymczasowo rozmieszcza blisko środka mapy dwie pary jednostek bojowych:
     * z pełnym HP (atak + kontratak) oraz z 1 HP (śmiertelny atak bez kontrataku).
     */
    private fun createDemoUnits(): List<Unit> {
        val combatDefinition = game.unitRuleset.definitions[UnitDefinitionId("soldier")]
            ?: game.unitRuleset.definitions.values.firstOrNull { UnitAbility.ATTACK in it.abilities }
            ?: error("Brak jednostki bojowej w rulesecie jednostek")
        val settlerDefinition =
            game.unitRuleset.definitions.values.firstOrNull { UnitAbility.FOUND_CITY in it.abilities }

        val cityPositions = civilizations.flatMap { it.cities }.map { it.position }.toSet()
        val centerHex = worldMap.tiles.coordinateAt(MAP_WIDTH / 2, MAP_HEIGHT / 2)
        val free = passableList.filterNot { it in cityPositions }
            .sortedBy { it.distanceTo(centerHex) }
            .toMutableList()

        fun spawnPair(health: Int = combatDefinition.health): List<Unit> {
            val first = free.first { pos ->
                pos.neighbors().any { it in free }
            }
            val second = first.neighbors().first { it in free }
            free.remove(first)
            free.remove(second)

            return civilizations.zip(listOf(first, second)).map { (civ, pos) ->
                    Unit(
                        definition = combatDefinition,
                        civilization = civ,
                        position = pos,
                        health = health,
                    ).also(civ::add)
                }
        }

        val settlers = if (settlerDefinition != null) {
            val occupiedTerritories =
                civilizations.flatMap { it.cities }.flatMapTo(mutableSetOf()) { it.territory }
            val validSpot = free.firstOrNull { pos ->
                (pos.neighbors() + pos).none { it in occupiedTerritories }
            }
            if (validSpot != null) {
                free.remove(validSpot)
                listOf(
                    Unit(
                        definition = settlerDefinition,
                        civilization = civilizations.first(),
                        position = validSpot,
                    ).also(civilizations.first()::add)
                )
            } else {
                emptyList()
            }
        } else {
            emptyList()
        }

        return spawnPair() + spawnPair(health = 1) + settlers
    }

    /**
     * Planuje rozmieszczenie dekoracji dla aktualnej mapy i zamienia plan na listę posortowaną
     * algorytmem malarza (od tyłu do przodu). Pola zajęte przez miasta są pomijane.
     */
    private fun buildDecorations() =
        DecorationLayer.build(
            plan = DecorationPlanner.planMap(
                tiles = worldTiles,
                ruleset = game.decorationRuleset,
                mapSeed = mapSeed,
                suppressed = citySprites().map { it.tile }.toSet()), hexSize = hexSize)

    /** Buduje listę [CitySprite] dla wszystkich miast cywilizacji przekazywaną do [WorldRenderer.renderWorldObjects]. */
    private fun citySprites(): List<CitySprite> = civilizations.flatMap { civ ->
        civ.cities.map { CitySprite(it) }
    }

    /**
     * Buduje listę [UnitSprite] dla wszystkich żywych jednostek oraz jednostek już usuniętych
     * przez silnik, które wciąż odgrywają animację trafienia lub śmierci w [combatAnimator].
     */
    private fun unitSprites(): List<UnitSprite> {
        val liveUnits = civilizations.flatMap { it.units }.filter { it.isAlive }

        val liveIds = liveUnits.mapTo(HashSet()) { it.id }

        val liveSprites = liveUnits.map { unit ->
            // Jeśli jednostka bierze udział w trwającej animacji walki, używamy jej stanu z animatora
            // (m.in. obrotu w stronę celu i błysku trafienia).
            val combatVisual = combatAnimator.visualFor(unit.id)
            if (combatVisual != null) {
                combatVisual.toSprite(
                    health = unit.health, maxHealth = unit.definition.health
                )
            } else {
                val movementFrame = movementAnimator.frameFor(unit.id)

                if (movementFrame == null) {
                    HexLayout.axialToWorld(unit.position, hexSize, unitWorldPosition)
                } else {
                    HexLayout.axialToWorld(
                        movementFrame.from,
                        hexSize,
                        movementFromPosition
                    )

                    HexLayout.axialToWorld(
                        movementFrame.to,
                        hexSize,
                        movementToPosition
                    )

                    unitWorldPosition.set(movementFromPosition).lerp(
                        movementToPosition,
                        movementFrame.progress
                    )
                }

                UnitSprite(
                    civilizationId = unit.civilization.id,
                    unitTypeId = unit.definition.id,
                    x = unitWorldPosition.x,
                    y = unitWorldPosition.y,
                    flipX = false,
                    health = unit.health,
                    maxHealth = unit.definition.health
                )
            }
        }

        // Skoro jednostki zabite w wyniku operacji w silniku od razu znikają z listy jednostek
        // danej cywilizacji, to aby wyświetlać ich animacje śmierci korzystamy z snapshotów
        val phantomSprites = combatAnimator.phantomVisuals(liveIds).map { visual ->
                visual.toSprite()
            }

        return liveSprites + phantomSprites
    }

    private fun initializeEndTurnAnimation() {
        endTurnAnimation = game.assets.uiAnimation(
            id = "endturn", duration = 1f, mode = Animation.PlayMode.NORMAL
        )
    }

    /** Aktualizuje elementy HUD po zmianie stanu gry. */
    private fun refreshHud() {
        // Sprawdzamy także obecność na liście cywilizacji.
        val unit = selectedUnit?.takeIf { it.isAlive && it in it.civilization.units }
        if (unit != null) {
            bottomBar.showUnit(unit, bottomBarModel.actionsFor(unit))
        } else {
            selectedUnit = null
            bottomBar.clearUnit()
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
        if (isEndTurnAnimating || combatAnimator.isPlaying) return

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
        turnLabel = label("Tura: 1")

        val topBar = Table().apply {
            add(menuButton)
            add(turnLabel).padLeft(20f)
        }

        bottomBar = BottomHudBar(
            skin = skin,
            audio = game.gameAudio,
            endTurnButton = endTurnButton,
            onAction = ::handleUnitAction,
            assets = game.assets
        )

        root.add(topBar).left().top().pad(24f, 24f, 0f, 24f).row()

        // Środkowa część pozostaje pusta — pod spodem renderowana jest mapa.
        root.add().expand().fill().row()

        root.add(bottomBar).growX().bottom()
    }

    override fun update(delta: Float) {
        time += delta
        combatAnimator.update(delta)
        movementAnimator.update(delta)
        if (!isEndTurnAnimating) return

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
        if (width == 0 || height == 0) return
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
        inputs.addProcessor(
            MapInputController(
                camera = worldCamera,
                onHover = { screenX, screenY ->
                    val screenPosition = Vector3(
                        screenX.toFloat(),
                        screenY.toFloat(),
                        0f
                    )

                    val worldPosition = worldCamera.unproject(
                        screenPosition,
                        stage.viewport.screenX.toFloat(),
                        stage.viewport.screenY.toFloat(),
                        stage.viewport.screenWidth.toFloat(),
                        stage.viewport.screenHeight.toFloat()
                    )

                    hoveredHex = worldRenderer.worldToAxial(
                        worldPosition.x,
                        worldPosition.y,
                        hexSize
                    )
                }
            ) { screenX, screenY ->
                handleMapTap(screenX, screenY)
            })
    }

    /**
     * Sprawdza, czy na wskazanym przez gracza polu znajduje się jednostka lub miasto.
     *
     * Najpierw przelicza współrzędne ekranu na współrzędne świata gry,
     * następnie znajduje najbliższy heks i sprawdza obecność jednostki oraz miasta.
     */
    private fun handleMapTap(screenX: Int, screenY: Int) {
        // Ignorujemy wejście na mapie do zakończenia bieżącej animacji walki, aby nie nakładać akcji.
        if (combatAnimator.isPlaying) return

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
        val cityOnTile =
            civilizations.flatMap { it.cities }.firstOrNull { it.position == hexCoordinate }

        val currentSelected = selectedUnit?.takeIf { it.isAlive }

        if (unitOnTile != null) {
            // Kliknięcie wrogiej jednostki przy zaznaczonej własnej -> próba ataku.
            if (currentSelected != null && unitOnTile.civilization.id != currentSelected.civilization.id) {
                performAttack(currentSelected, unitOnTile)
                return
            }

            // Ponowne kliknięcie w zaznaczoną jednostkę odznacza ją (lub otwiera miasto, jeśli na nim stoi).
            if (unitOnTile == currentSelected) {
                if (cityOnTile != null) {
                    openCityWindow(cityOnTile)
                } else {
                    selectedUnit = null
                    refreshHud()
                }
                return
            }

            selectedUnit = unitOnTile
            refreshHud()
            return
        }

        if (cityOnTile != null) {
            openCityWindow(cityOnTile)
            return
        }

        if (currentSelected == null) {
            selectedUnit = null
            refreshHud()
            bottomBar.showStatus("Brak jednostki na tym polu (${hexCoordinate.q}, ${hexCoordinate.r})")
            return
        }

        val client = clientFor(currentSelected.civilization.player.id)
        if (client == null) {
            bottomBar.showError("Nie znaleziono klienta dla jednostki")
            return
        }

        when (val result = client.dispatch(MoveUnitCommand(currentSelected.id, hexCoordinate))) {
            is Result.Success -> {
                val movementEvents = result.value.filterIsInstance<UnitMovedEvent>()
                movementAnimator.start(currentSelected.id, movementEvents)
                refreshHud()
            }

            is Result.Error -> {
                game.gameAudio.play(AudioCue.ERROR, GameAudio.DEFAULT_UI_SOUND_VOLUME)
                bottomBar.showError(result.error.message)
            }
        }
    }

    /**
     * Zwraca klienta powiązanego z podanym graczem, jeśli istnieje.
     * TODO: Obsługa pozyskiwania tego klienta w oparciu o aktualną turę.
     */
    private fun clientFor(playerId: PlayerId): Client? {
        return clients.firstOrNull { it.playerId == playerId }
    }

    /**
     * Wysyła do silnika polecenie ataku [attacker] na [target] i przekazuje wynikowe zdarzenia
     * do [combatAnimator]. Zrzut stanu obu jednostek jest pobierany przed wywołaniem dispatch(),
     * ponieważ silnik natychmiast aktualizuje HP oraz usuwa zniszczone jednostki.
     */
    private fun performAttack(attacker: Unit, target: Unit) {
        // TODO: MOCK do czasu wprowadzenia tur: klientem jest właściciel aktualnie zaznaczonej jednostki.
        val client = clientFor(attacker.civilization.player.id)
        if (client == null) {
            bottomBar.showError("Nie znaleziono klienta dla atakującej jednostki")
            return
        }

        // Zapisujemy stan wizualny przed dispatch(), bo silnik natychmiast zmodyfikuje HP lub usunie jednostkę.
        val snapshots = mapOf(
            attacker.id to attacker.toCombatSnapshot(hexSize),
            target.id to target.toCombatSnapshot(hexSize),
        )

        when (val result = client.dispatch(AttackUnitCommand(attacker.id, target.id))) {
            is Result.Success -> {
                bottomBar.showStatus(
                    "${attacker.definition.displayName} atakuje ${target.definition.displayName}!"
                )
                // FIXME: Animator powinien obserwować zmiany z clienta (client.updates), a nie wyniki wywołania komend.
                combatAnimator.play(result.value, snapshots)
            }

            is Result.Error -> {
                game.gameAudio.play(AudioCue.ERROR, GameAudio.DEFAULT_UI_SOUND_VOLUME)
                bottomBar.showError(result.error.message)
            }
        }
    }

    /** Otwiera modalne okno zarządzania wybranym miastem nad mapą. */
    private fun openCityWindow(city: City) {
        // TODO: Odwoływanie się do aktualnego klienta w turze.
        val client = clientFor(city.civilization.player.id)
        if (client == null) {
            bottomBar.showError("Nie znaleziono klienta dla miasta")
            return
        }

        closeCityWindow()
        val window = CityWindow(
            skin = skin,
            assets = game.assets,
            audio = game.gameAudio,
            client = client,
            model = CityWindowModel(
                buildingRuleset = game.buildingRuleset, unitRuleset = game.unitRuleset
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

    /** Obsługuje akcję wybraną z dolnego paska dla aktualnie zaznaczonej jednostki. */
    private fun handleUnitAction(action: UnitAction) {
        if (combatAnimator.isPlaying) return
        val unit = selectedUnit?.takeIf { it.isAlive && it in it.civilization.units } ?: return

        when (action) {
            UnitAction.FoundCity -> performFoundCity(unit)
            UnitAction.Fortify -> performFortify(unit)
            UnitAction.Disband -> performDisband(unit)
        }
    }

    /**
     * Wysyła do silnika polecenie ufortyfikowania zaznaczonej jednostki.
     */
    private fun performFortify(unit: Unit) {
        // TODO: Znowu zmockowane pozyskiwanie klienta
        val client = clientFor(unit.civilization.player.id)
        if (client == null) {
            bottomBar.showError("Nie znaleziono klienta dla jednostki")
            return
        }

        // TODO: Wywołać komendę silnika po jej dodaniu i na Result.Success odświeżyć HUD.
        bottomBar.showStatus("[MOCK] Ufortyfikowano jednostkę: ${unit.definition.displayName}")
        refreshHud()
    }

    /**
     * Wysyła do silnika polecenie trwałego rozwiązania zaznaczonej jednostki.
     */
    private fun performDisband(unit: Unit) {
        // TODO: Znowu zmockowane pozyskiwanie klienta
        val client = clientFor(unit.civilization.player.id)
        if (client == null) {
            bottomBar.showError("Nie znaleziono klienta dla jednostki")
            return
        }

        // TODO: Wywołać komendę silnika po jej dodaniu,
        // a po sukcesie zatrzymać ewentualne pętle audio jednostki (LoopSource.Unit(unit.id)), wyczyścić selectedUnit i odświeżyć HUD.
        bottomBar.showStatus("[MOCK] Rozwiązano jednostkę: ${unit.definition.displayName}")
        refreshHud()
    }

    /**
     * Wysyła do silnika polecenie założenia miasta przez zaznaczonego osadnika.
     * Po sukcesie odtwarza dźwięk, usuwa dekoracje z nowego pola miasta i odświeża HUD.
     */
    private fun performFoundCity(unit: Unit) {
        // TODO: Znowu zmockowane pozyskiwanie klienta
        val client = clientFor(unit.civilization.player.id)
        if (client == null) {
            bottomBar.showError("Nie znaleziono klienta dla jednostki")
            return
        }

        when (val result = client.dispatch(FoundCityCommand(unit.id))) {
            is Result.Success -> {
                game.gameAudio.play(AudioCue.CITY_FOUNDED, GameAudio.DEFAULT_UI_SOUND_VOLUME)
                selectedUnit = null
                // Przebudowujemy warstwę dekoracji, żeby usunąć je spod nowo założonego miasta.
                decorationSprites = buildDecorations()
                refreshHud()
                bottomBar.showSuccess("Założono nowe miasto!")
            }

            is Result.Error -> {
                game.gameAudio.play(AudioCue.ERROR, GameAudio.DEFAULT_UI_SOUND_VOLUME)
                bottomBar.showError(result.error.message)
                refreshHud()
            }
        }
    }

    private fun isTileCurrentlyVisible(position: Hexagon): Boolean {
        return visibilityCivilization.units.any { unit ->
            unit.isAlive && unit.position.distanceTo(position) <= unit.definition.vision
        }
    }

    private fun updateExploredTiles() {
        worldTiles.forEach { tile ->
            if (isTileCurrentlyVisible(tile.position)) {
                exploredTiles.add(tile.position)
            }
        }
    }

    private fun tileVisibility(position: Hexagon): TileVisibilityState {
        return when {
            isTileCurrentlyVisible(position) -> TileVisibilityState.VISIBLE

            position in exploredTiles -> TileVisibilityState.EXPLORED

            else -> TileVisibilityState.UNEXPLORED
        }
    }

    /**
     * Zwraca wszystkie pola dostępne dla zaznaczonej jednostki.
     */
    private fun movementDestinations(): Set<Hexagon> {
        val unit = selectedUnit ?: return emptySet()

        if (!unit.isAlive || unit.civilization != visibilityCivilization) {
            return emptySet()
        }

        val aliveUnits = civilizations
            .flatMap { it.units }
            .filter { it.isAlive }

        val projectedMap = HexagonGrid.create(
            width = worldMap.tiles.width,
            height = worldMap.tiles.height
        ) { position ->
            ProjectedTile(
                position = position,
                terrain = worldMap.tiles[position],
                units = aliveUnits.filter { it.position == position }
            )
        }

        return projectedMap.findMovementRange(
            origin = unit.position,
            max = unit.movement
        ).filterTo(mutableSetOf()) { position ->
            position != unit.position &&
                    tileVisibility(position) == TileVisibilityState.VISIBLE
        }
    }
    /**
     * Zwraca trasę A* do pola wskazanego kursorem, jeśli jest ono
     * dostępne w aktualnym zasięgu ruchu zaznaczonej jednostki.
     */
    private fun movementPreviewPath(): List<Hexagon> {
        val unit = selectedUnit ?: return emptyList()
        val destination = hoveredHex ?: return emptyList()

        if (!unit.isAlive || unit.civilization != visibilityCivilization) {
            return emptyList()
        }

        if (destination !in movementDestinations()) {
            return emptyList()
        }

        return gameState.findPathBetween(unit.position, destination).orEmpty()
    }
    override fun drawBackground(delta: Float) {
        // Aktualizujemy pamięć odkrytych kafelków.
        updateExploredTiles()

        // Rysujemy teren z uwzględnieniem mgły wojny.
        worldRenderer.renderTiles(
            tiles = worldTiles,
            camera = worldCamera,
            hexSize = hexSize,
            visibilityOf = ::tileVisibility
        )

        worldRenderer.renderMovementHighlights(
            destinations = movementDestinations(),
            hoveredHex = hoveredHex,
            path = movementPreviewPath(),
            camera = worldCamera,
            hexSize = hexSize
        )

        // Rysujemy miasta, dekoracje i jednostki.
        worldRenderer.renderWorldObjects(
            cities = citySprites(),
            decorations = decorationSprites,
            units = unitSprites(),
            camera = worldCamera,
            hexSize = hexSize,
            stateTime = time,
            fadeOccluders = true,
            visibilityOf = ::tileVisibility
        )

        worldRenderer.renderCombatTexts(
            texts = combatAnimator.floatingTexts(),
            camera = worldCamera,
            hexSize = hexSize,
        )
    }

    override fun hide() {
        closeCityWindow()
        worldRenderer.dispose()
        super.hide()
    }
}
