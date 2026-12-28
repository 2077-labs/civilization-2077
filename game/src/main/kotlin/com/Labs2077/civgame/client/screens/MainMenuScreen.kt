package com.Labs2077.civgame.client.screens

import com.Labs2077.civgame.CivilizationGame
import com.Labs2077.civgame.client.decoration.DecorationRuleset
import com.Labs2077.civgame.client.rendering.HexMenuBackground
import com.Labs2077.civgame.client.ui.UiScreen
import com.Labs2077.civgame.data.repository.rulesets.BuildingDefinitionGdxFilesRepository
import com.Labs2077.civgame.data.repository.rulesets.CityLevelDefinitionGdxFilesRepository
import com.Labs2077.civgame.data.repository.rulesets.DecorationDefinitionGdxFilesRepository
import com.Labs2077.civgame.data.repository.rulesets.TerrainDefinitionGdxFilesRepository
import com.Labs2077.civgame.data.repository.rulesets.UnitDefinitionGdxFilesRepository
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.labs2077.civilization.client.local.LocalClient
import com.labs2077.civilization.core.models.BuildingRuleset
import com.labs2077.civilization.core.models.CityLevelRuleset
import com.labs2077.civilization.core.models.Civilization
import com.labs2077.civilization.core.models.GameState
import com.labs2077.civilization.core.models.Player
import com.labs2077.civilization.core.models.TerrainRuleset
import com.labs2077.civilization.core.models.Turn
import com.labs2077.civilization.core.models.Unit
import com.labs2077.civilization.core.models.UnitAbility
import com.labs2077.civilization.core.models.UnitRuleset
import com.labs2077.civilization.core.services.map.EntropyMapGenerator
import com.labs2077.civilization.core.services.map.MapGenerationConfig
import com.labs2077.civilization.core.views.toSimpleView
import com.labs2077.civilization.engine.Rules
import com.labs2077.civilization.engine.createEngine
import ktx.async.KtxAsync
import com.labs2077.civilization.core.values.Color as DomainColor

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
        TODOChangeMeItsBadAndShouldntBeThere()
    }

    private fun TODOChangeMeItsBadAndShouldntBeThere() {
        // TODO: Poniższa logika musi:
        //  1. po pierwsze, znaleźć się poza tą klasą (w tej metodzie powinno zostać to co wyżej),
        //  2. po drugie zostać w większości przeniesiona do silnika ("serwera").
        //     Docelowo będzie ```kt
        //                     val client: Client = server.connect();
        //                     switchTo(GameScreen(game, client);
        //                     ```

        val buildingRepository = BuildingDefinitionGdxFilesRepository("rules/buildings.json")
        val cityLevelRepository = CityLevelDefinitionGdxFilesRepository("rules/city_levels.json")
        val unitRepository = UnitDefinitionGdxFilesRepository("rules/units.json")
        val terrainRepository = TerrainDefinitionGdxFilesRepository("rules/terrains.json")
        val decorationRepository = DecorationDefinitionGdxFilesRepository("rules/decorations.json")

        val buildingRuleset = BuildingRuleset(buildingRepository.getAll())
        val cityLevelRuleset = CityLevelRuleset(cityLevelRepository.getAll())
        val unitRuleset = UnitRuleset(unitRepository.getAll())
        val terrainRuleset = TerrainRuleset(terrainRepository.getAll())
        val decorationRuleset = DecorationRuleset(decorationRepository.getAll())

        val rules = Rules(
            buildingRuleset = buildingRuleset,
            cityLevelRuleset = cityLevelRuleset,
            unitRuleset = unitRuleset,
            terrainRuleset = terrainRuleset,
        )

        val players = listOf(
            Player(),
            Player(isComputer = true),
        )

        val map = EntropyMapGenerator().generate(
            config = MapGenerationConfig(
                width = 20,
                height = 20,
                seed = 42,
                playerCount = players.size,
            ),
            terrains = rules.terrainRuleset,
        )

        val civilizations = listOf(
            Civilization(
                player = players.first(),
                color = DomainColor(0xFFFF00),
            ),
            Civilization(
                player = players.first(),
                color = DomainColor(0x00FFFF),
            ),
        )

        val settler = unitRuleset.definitions.values.first {
            UnitAbility.FOUND_CITY in it.abilities
        }

        map.startPositions.forEachIndexed { index, position ->
            val civilization = civilizations[index]

            val unit = Unit(
                definition = settler,
                civilization = civilization,
                position = position,
            )

            civilizations[index].add(unit)
        }

        val state = GameState(
            map = map.map,
            players = players,
            civilizations = civilizations,
            turn = Turn(civilizations),
        )

        val currentPlayerId = players.first().id

        val engine = createEngine(rules, state)
        val client = LocalClient(currentPlayerId, engine, KtxAsync)

        game.assets.startGame(civilizations.map { it.toSimpleView() })

        switchTo(GameScreen(game, client, decorationRuleset, 42))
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
