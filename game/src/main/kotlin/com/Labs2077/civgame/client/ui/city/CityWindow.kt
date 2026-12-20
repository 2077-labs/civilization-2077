package com.Labs2077.civgame.client.ui.city

import com.Labs2077.civgame.client.assets.AssetProvider
import com.Labs2077.civgame.client.assets.audio.AudioCue
import com.Labs2077.civgame.client.assets.audio.GameAudio
import com.Labs2077.civgame.client.units.UnitAnimation
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane
import com.badlogic.gdx.scenes.scene2d.ui.Skin
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.utils.Scaling
import com.labs2077.civilization.core.api.Client
import com.labs2077.civilization.core.api.Command
import com.labs2077.civilization.core.api.commands.ConstructBuildingCommand
import com.labs2077.civilization.core.api.commands.RecruitUnitCommand
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.City
import com.labs2077.civilization.core.models.CivilizationResources
import com.labs2077.civilization.core.models.Resources

/**
 * Modalne okno zarządzania miastem wyświetlane nad mapą w ramach Scene2D.
 *
 * Umożliwia podgląd zasobów oraz przychodów miasta, budowę budynków i rekrutację jednostek.
 * Wypełnia cały ekran półprzezroczystym tłem przechwytującym wejście, dzięki czemu blokuje
 * kliknięcia i gesty mapy znajdującej się pod spodem.
 */
class CityWindow(
    private val skin: Skin,
    private val assets: AssetProvider,
    private val audio: GameAudio,
    private val client: Client,
    private val model: CityWindowModel,
    private val city: City,
    private val onStateChanged: () -> Unit,
    private val onClose: () -> Unit,
) : Table(skin) {

    companion object {
        val MODAL_WIDTH = 1080f
        val MODAL_HEIGHT = 640f
    }

    /** Dostępne zakładki panelu miasta. */
    private enum class Tab { BUILDINGS, UNITS }

    private var activeTab = Tab.BUILDINGS

    // Etykiety paska zasobów oraz komunikatu zwrotnego na dole okna.
    private val foodLabel = Label("", skin).apply { setFontScale(0.9f) }
    private val metalsLabel = Label("", skin).apply { setFontScale(0.9f) }
    private val crystalsLabel = Label("", skin).apply { setFontScale(0.9f) }
    private val statusLabel = Label("", skin).apply {
        setWrap(true)
        setFontScale(0.9f)
    }

    /** Wewnętrzna tabela przechowująca aktualnie wyświetlaną listę kart budynków lub jednostek. */
    private val listTable = Table(skin)

    private lateinit var buildingsTabBtn: TextButton
    private lateinit var unitsTabBtn: TextButton

    init {
        // Pełnoekranowy backdrop przechwytujący zdarzenia dotyku/myszy przed MapInputController.
        setFillParent(true)
        touchable = Touchable.enabled
        background = skin.newDrawable("white", Color(0f, 0f, 0f, 0.6f))

        // Główny kontener okna
        val modal = Table(skin).apply {
            background = skin.newDrawable("white", Color(0.06f, 0.08f, 0.13f, 0.97f))
            pad(24f)
            // Zapobiega wychodzeniu zawartości poza tło okna
            clip = true
        }

        // Górny pasek: nazwa miasta po lewej, przycisk zamknięcia po prawej.
        val titleRow = Table(skin)
        val title = Label("${city.name} (Poz. ${city.level.level})", skin).apply {
            color = Color.CYAN
            setFontScale(1.3f)
        }
        val closeButton = TextButton("X", skin).apply {
            pad(6f, 16f, 6f, 16f)
            onTap { onClose() }
        }
        titleRow.add(title)
            .left()
            .expandX()
        titleRow.add(closeButton)
            .right()

        // Osobny pasek zasobów i aktualnego przychodu miasta na turę.
        val resourcesBar = Table(skin).apply {
            background = skin.newDrawable("white", Color(0.10f, 0.13f, 0.20f, 1f))
            pad(10f, 16f, 10f, 16f)
            add(foodLabel).left()
                .expandX()
                .padRight(16f)
            add(metalsLabel).center()
                .expandX()
                .padRight(16f)
            add(crystalsLabel).right()
                .expandX()
        }

        // Przyciski przełączania zakładek (budynki / jednostki).
        val tabsRow = Table(skin)
        buildingsTabBtn = TextButton("BUDYNKI", skin, "primary").apply {
            pad(8f, 24f, 8f, 24f)
            onTap { switchTab(Tab.BUILDINGS) }
        }
        unitsTabBtn = TextButton("JEDNOSTKI", skin, "default").apply {
            pad(8f, 24f, 8f, 24f)
            onTap { switchTab(Tab.UNITS) }
        }
        tabsRow.add(buildingsTabBtn)
            .padRight(10f)
        tabsRow.add(unitsTabBtn)
            .left()

        // Przewijana lista ofert (przewijanie wyłącznie w pionie).
        val scrollPane = ScrollPane(listTable, skin).apply {
            setFadeScrollBars(false)
            setScrollingDisabled(true, false)
        }

        // Układ modala - ScrollPane zajmuje całą pozostałą wysokość bez przepełniania tła.
        modal.add(titleRow)
            .growX()
            .padBottom(10f)
            .row()
        modal.add(resourcesBar)
            .growX()
            .padBottom(12f)
            .row()
        modal.add(tabsRow)
            .left()
            .padBottom(12f)
            .row()
        modal.add(scrollPane)
            .grow()
            .padBottom(10f)
            .row()
        modal.add(statusLabel)
            .growX()
            .left()
            .minHeight(24f)

        add(modal)
            .width(MODAL_WIDTH)
            .height(MODAL_HEIGHT)
            .center()
        refresh()
    }

    /** Zmienia aktywną zakładkę, aktualizuje style przycisków i odświeża listę ofert. */
    private fun switchTab(tab: Tab) {
        activeTab = tab
        buildingsTabBtn.style = skin.get(
            if (tab == Tab.BUILDINGS) "primary" else "default",
            TextButton.TextButtonStyle::class.java,
        )
        unitsTabBtn.style = skin.get(
            if (tab == Tab.UNITS) "primary" else "default",
            TextButton.TextButtonStyle::class.java,
        )
        refresh()
    }

    /** Odświeża pasek zasobów, przychód na turę oraz przebudowuje listę kart w aktywnej zakładce. */
    fun refresh() {
        val civ = city.civilization
        val income = model.cityIncome(city, client.state2)
        val nextFood = city.level.levelUpRequirement?.food?.let { "/$it" } ?: " (MAX)"

        // Aktualizujemy stan zapasów oraz przychód generowany przez miasto.
        foodLabel.setText("Żywność: ${city.resources.food}$nextFood (${formatIncome(income.food)})")
        metalsLabel.setText("Metale: ${civ.resources.metals} (${formatIncome(income.metals)})")
        crystalsLabel.setText("Kryształy: ${civ.resources.crystals} (${formatIncome(income.crystals)})")

        // Czyścimy poprzednie karty i zostawiamy prawy margines pod pasek przewijania.
        listTable.clearChildren()
        listTable.top()
            .left()
            .padRight(14f)

        when (activeTab) {
            Tab.BUILDINGS -> model.buildingOffers(city, civ)
                .forEach { offer ->
                    listTable.add(buildingRow(offer))
                        .growX()
                        .padBottom(8f)
                        .row()
                }

            Tab.UNITS -> model.unitOffers(city, civ, client.state2)
                .forEach { offer ->
                    listTable.add(unitRow(offer))
                        .growX()
                        .padBottom(8f)
                        .row()
                }
        }
    }

    /** Tworzy wiersz pojedynczego budynku wraz z ikoną, kosztem, powodem blokady i przyciskiem akcji. */
    private fun buildingRow(offer: BuildingOffer): Table = cardTable().apply {
        val def = offer.definition

        val iconRegion = assets.buildingIcon(def.id.value)
        val icon = Image(iconRegion).apply { setScaling(Scaling.fit) }

        val info = Table(skin)
        info.add(Label(def.displayName, skin).apply { color = Color.CYAN })
            .growX()
            .left()
            .row()
        info.add(Label("Koszt: ${formatCost(def.cost)}", skin).apply {
            color = Color.LIGHT_GRAY
            setWrap(true)
            setFontScale(0.9f)
        })
            .growX()
            .left()
            .padTop(4f)
            .row()

        // Jeśli budynek jest zablokowany, wyświetlamy przyczynę pod kosztem.
        reasonText(offer.availability)?.let { reason ->
            info.add(Label(reason, skin).apply {
                color = Color(1f, 0.55f, 0.4f, 1f)
                setWrap(true)
                setFontScale(0.9f)
            })
                .growX()
                .left()
                .padTop(4f)
        }

        val actionButton = TextButton(
            if (offer.availability == Availability.AlreadyBuilt) "ZBUDOWANO" else "BUDUJ",
            skin,
            if (offer.availability == Availability.Available) "primary" else "default",
        ).apply {
            isDisabled = offer.availability != Availability.Available
            pad(8f, 16f, 8f, 16f)
            onTap {
                dispatchAndRefresh(
                    ConstructBuildingCommand(def.id, city.id),
                    "Zbudowano budynek ${def.displayName} w mieście ${city.name}.",
                )
            }
        }

        add(icon).size(56f)
            .padRight(14f)
        add(info).growX()
            .left()
            .padRight(16f)
        add(actionButton).right()
            .width(160f)
            .height(44f)
    }

    /** Tworzy wiersz pojedynczej jednostki wraz z podglądem sprite'a, statystykami i przyciskiem rekrutacji. */
    private fun unitRow(offer: UnitOffer): Table = cardTable().apply {
        val def = offer.definition

        // Pobieramy pierwszą klatkę animacji IDLE w kolorze frakcji właściciela miasta.
        val previewRegion = assets.unitFrames(city.civilization.id, def.id, UnitAnimation.IDLE.id)
            .first()
        val preview = Image(previewRegion).apply { setScaling(Scaling.fit) }

        val info = Table(skin)
        val limitSuffix = def.limitPerCivilization?.let { " [${offer.currentCount}/$it]" } ?: ""
        info.add(Label("${def.displayName}$limitSuffix", skin).apply { color = Color.CYAN })
            .growX()
            .left()
            .row()
        info.add(
            Label(
                "HP ${def.health}  ATK ${def.attack}  DEF ${def.defense}  RUCH ${def.movement.toInt()}",
                skin,
            ).apply {
                color = Color.WHITE
                setFontScale(0.85f)
            }
        )
            .growX()
            .left()
            .padTop(2f)
            .row()
        info.add(
            Label(
                "Koszt: ${formatCost(def.cost)}  |  Utrzymanie: ${formatUpkeep(def.upkeep)}",
                skin,
            ).apply {
                color = Color.LIGHT_GRAY
                setWrap(true)
                setFontScale(0.85f)
            }
        )
            .growX()
            .left()
            .padTop(2f)
            .row()

        reasonText(offer.availability)?.let { reason ->
            info.add(Label(reason, skin).apply {
                color = Color(1f, 0.55f, 0.4f, 1f)
                setWrap(true)
                setFontScale(0.85f)
            })
                .growX()
                .left()
                .padTop(4f)
        }

        val recruitButton = TextButton(
            "REKRUTUJ",
            skin,
            if (offer.availability == Availability.Available) "primary" else "default",
        ).apply {
            isDisabled = offer.availability != Availability.Available
            pad(8f, 16f, 8f, 16f)
            onTap {
                dispatchAndRefresh(
                    RecruitUnitCommand(def.id, city.id),
                    "Zrekrutowano jednostkę ${def.displayName} w mieście ${city.name}.",
                )
            }
        }

        add(preview).size(56f)
            .padRight(14f)
        add(info).growX()
            .left()
            .padRight(16f)
        add(recruitButton).right()
            .width(160f)
            .height(44f)
    }

    /**
     * Wysyła polecenie do silnika przez [client], odtwarza odpowiedni dźwięk,
     * wyświetla komunikat zwrotny i odświeża widok okna oraz HUD.
     */
    private fun dispatchAndRefresh(command: Command, successMsg: String) {
        when (val result = client.dispatch(command)) {
            is Result.Success -> {
                audio.play(AudioCue.BUILD_COMPLETED, GameAudio.DEFAULT_UI_SOUND_VOLUME)
                statusLabel.color = Color(0.45f, 0.95f, 0.55f, 1f)
                statusLabel.setText(successMsg)
                refresh()
                onStateChanged()
            }

            is Result.Error -> {
                audio.play(AudioCue.ERROR, GameAudio.DEFAULT_UI_SOUND_VOLUME)
                statusLabel.color = Color(1f, 0.4f, 0.4f, 1f)
                statusLabel.setText(result.error.message)
                refresh()
            }
        }
    }

    /** Tworzy wspólną bazę wizualną dla pojedynczej karty na liście. */
    private fun cardTable() = Table(skin).apply {
        background = skin.newDrawable("white", Color(0.10f, 0.13f, 0.20f, 1f))
        pad(12f, 16f, 12f, 16f)
    }

    /** Formatuje wartość przychodu na turę ze znakiem plus dla wartości nieujemnych. */
    private fun formatIncome(value: Int): String = if (value >= 0) "+$value/t" else "$value/t"

    /** Formatuje koszt zasobów do czytelnego tekstu, pomijając zasoby o wartości 0. */
    private fun formatCost(r: Resources): String = buildList {
        if (r.metals > 0) add("${r.metals} Metalu")
        if (r.crystals > 0) add("${r.crystals} Kryształów")
        if (r.food > 0) add("${r.food} Żywności")
    }.ifEmpty { listOf("Darmowe") }
        .joinToString(", ")

    /** Formatuje koszt utrzymania jednostki na turę w skróconym zapisie (np. `2M/1K`). */
    private fun formatUpkeep(r: CivilizationResources): String = buildList {
        if (r.metals > 0) add("${r.metals}M")
        if (r.crystals > 0) add("${r.crystals}K")
    }.ifEmpty { listOf("0") }
        .joinToString("/")

    /** Zamienia status blokady [Availability] na komunikat dla gracza lub `null`, gdy nie ma powodu do wyświetlenia. */
    private fun reasonText(a: Availability): String? = when (a) {
        Availability.Available, Availability.AlreadyBuilt -> null
        is Availability.MissingBuildings -> "Wymaga: ${a.names.joinToString(", ")}"
        is Availability.InsufficientResources -> "Brakuje: ${formatCost(a.missing)}"
        is Availability.LimitReached -> "Osiągnięto limit (${a.current}/${a.max})"
        Availability.SpawnTileOccupied -> "Pole miasta jest zajęte przez jednostkę"
    }

    /** Podpina akcję kliknięcia z dźwiękiem UI, ignorując wyłączone przyciski. */
    private fun TextButton.onTap(action: () -> Unit) {
        addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                if (isDisabled) return
                audio.play(AudioCue.UI_CLICK, GameAudio.DEFAULT_UI_CLICK_VOLUME)
                action()
            }
        })
    }
}
