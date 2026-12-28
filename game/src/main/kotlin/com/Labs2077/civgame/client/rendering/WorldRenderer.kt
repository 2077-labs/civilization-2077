package com.Labs2077.civgame.client.rendering

import com.Labs2077.civgame.client.assets.AssetProvider
import com.Labs2077.civgame.client.combat.FloatingCombatText
import com.Labs2077.civgame.client.decoration.DecorationId
import com.Labs2077.civgame.client.rendering.camera.GameCamera
import com.Labs2077.civgame.client.units.UnitAnimation
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.Animation
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.PolygonSpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.Array
import com.labs2077.civilization.core.models.CivilizationId
import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.Terrain
import com.labs2077.civilization.core.models.TerrainDefinitionId
import com.labs2077.civilization.core.models.UnitDefinitionId
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class WorldRenderer(
    private val assets: AssetProvider
) {
    private val batch = PolygonSpriteBatch()
    private val cityBadgeRenderer = ShapeRenderer()
    private val previousCityLevelFontColor = Color()
    private val cityLevelLayout = GlyphLayout()
    private val worldPosition = Vector2()
    private val terrainShader = TerrainShader()

    /*
     * Cache animacji jednostek.
     *
     * Klucz składa się z ID właściciela, ID typu jednostki oraz nazwy animacji (np. "idle", "move").
     * dzięki czemu każdy gracz może korzystać z animacji
     * przygotowanej dla swojej frakcji.
     *
     * Animacje są pobierane z GameAssets tylko wtedy,
     * gdy nie ma ich jeszcze w cache.
     */
    private val stateAnimations =
        mutableMapOf<Triple<CivilizationId, UnitDefinitionId, UnitAnimation>, Animation<TextureRegion>>()

    // analogiczny cache wariantów dekoracji: id -> klatki z atlasu
    private val decorationFrames = mutableMapOf<DecorationId, Array<out TextureRegion>>()

    // analogiczny cache animacji miast: (właściciel, poziom) -> animacja
    private val cityAnimations = mutableMapOf<Pair<CivilizationId, Int>, Animation<TextureRegion>>()

    // Bufor do grupowania widocznych kafelków według typu terenu, żeby ograniczyć liczbę flushy.
    private val visibleTilesByTerrain = mutableMapOf<TerrainDefinitionId, MutableList<Terrain>>()

    private companion object {
        const val TILE_TEXTURE_WIDTH_PX = 128f

        /** Stopy jednostki leżą tyle (w hexSize) poniżej środka kafelka. Do strojenia. */
        const val UNIT_FOOT_OFFSET = 0.35f

        const val CITY_LEVEL_BADGE_RADIUS = 0.18f
        const val CITY_LEVEL_BADGE_OFFSET = 0.43f

        /** Większa wartość = grubsza ramka. */
        const val CITY_LEVEL_BADGE_BORDER_RATIO = 0.25f

        /** Wysokość cyfry jako wielokrotność promienia plakietki */
        const val CITY_LEVEL_DIGIT_HEIGHT_RATIO = 1.15f

        /** Przesunięcie dla efektu pogrubienia cyfry */
        const val CITY_LEVEL_DIGIT_BOLD_RATIO = 0.06f

        /** Korekta poziomego centrowania cyfry - rekompensuje asymetryczny bearing fontu */
        const val CITY_LEVEL_DIGIT_X_BIAS = 0.05f

        /** Wysokość i przesunięcie unoszących się obrażeń wyrażone względem hexSize. */
        const val COMBAT_TEXT_HEIGHT_RATIO = 0.45f
        const val COMBAT_TEXT_OFFSET_Y_RATIO = 0.9f
        const val UNIT_HEALTH_BAR_WIDTH_RATIO = 0.75f
        const val UNIT_HEALTH_BAR_HEIGHT_RATIO = 0.07f
        const val UNIT_HEALTH_BAR_OFFSET_RATIO = 0.08f
    }

    /**
     * Rysuje na ekranie wszystkie widoczne kafelki
     * @param tiles zbiór kafelków
     * @param camera kamera, która wyświetli widoczne kafelki
     * @param hexSize promień heksagonu (odległość od środka do wierzchołka)
     *                wyrażony w jednostkach świata gry.
     */
    fun renderTiles(
        tiles: Iterable<Terrain>,
        camera: GameCamera,
        hexSize: Float,
        visibilityOf: (Hexagon) -> TileVisibilityState = {
            TileVisibilityState.VISIBLE
        }
    ) {
        // Promień hexa nie może być mniejszy lub równy 0
        require(hexSize > 0f)

        val sqrtOfThree = sqrt(3f)
        val tileWidth = sqrtOfThree * hexSize
        val tileHeight = 2f * hexSize
        val pixelScale = tileWidth / TILE_TEXTURE_WIDTH_PX

        /*
            Oblicza połowę szerokości i wysokości obszaru,
            który aktualnie obejmuje kamera, uwzględniając jej przybliżenie
         */
        val halfWidth = camera.viewportWidth * camera.zoom / 2f
        val halfHeight = camera.viewportHeight * camera.zoom / 2f

        /*
            Wyznacza dokładne współrzędne czterech krawędzi ekranu
            w świecie gry (od środka kamery odejmuje lub dodaje połowę jej wymiarów)
         */
        val cameraLeft = camera.position.x - halfWidth
        val cameraRight = camera.position.x + halfWidth

        val cameraBottom = camera.position.y - halfHeight
        val cameraTop = camera.position.y + halfHeight

        // Czyścimy listy z poprzedniej klatki bez alokowania nowych kolekcji.
        visibleTilesByTerrain.values.forEach { it.clear() }

        // Zbieramy wyłącznie widoczne kafleki i grupujemy je według typu terenu.
        // Zbieramy kafelki widoczne na ekranie i wcześniej odkryte.
        for (tile in tiles) {
            val center = axialToWorld(tile.position, hexSize, worldPosition)

            if (!isVisible(
                    center.x,
                    center.y,
                    tileWidth,
                    tileHeight,
                    cameraLeft,
                    cameraRight,
                    cameraBottom,
                    cameraTop
                )
            ) continue

            when (visibilityOf(tile.position)) {
                TileVisibilityState.VISIBLE ->
                    batch.setColor(Color.WHITE)

                TileVisibilityState.EXPLORED ->
                    batch.setColor(0.35f, 0.38f, 0.45f, 1f)

                TileVisibilityState.UNEXPLORED ->
                    batch.setColor(0.12f, 0.15f, 0.22f, 1f)
            }

            visibleTilesByTerrain
                .getOrPut(tile.definition.id) { mutableListOf() }
                .add(tile)
        }

        /*
        Przekazuje do SpriteBatch macierz kamery,
        dzięki której współrzędne obiektów podawane w świecie gry
        są poprawnie przekształcane do przestrzeni widoku.
        */
        batch.projectionMatrix = camera.combined
        batch.shader = terrainShader.program
        batch.begin()

        try {
            for ((terrainId, groupTiles) in visibleTilesByTerrain) {
                if (groupTiles.isEmpty()) continue

                // Pobieranie odpowiedniej grafiki dla danego terenu
                val region = assets.terrain(terrainId)
                val hexMask = HexMask.of(region)
                // Wyznaczenie skali wysokości regionu tekstury do wysokości kafelka w świecie gry
                val scale = tileHeight / region.regionHeight
                // Na podstawie tej skali wiemy, jak duży obszar w świecie gry zajmie grafika
                val drawW = region.regionWidth * scale
                val drawH = region.regionHeight * scale

                // Wyznaczenie rozmiaru jednego powtórzenia wzoru tekstury w jednostkach świata
                val patternWorldWidth = region.regionWidth * pixelScale
                val patternWorldHeight = region.regionHeight * pixelScale

                // Przekazanie do shadera granic regionu w atlasie oraz skali wzoru dla bieżącego terenu
                terrainShader.setRegion(region, patternWorldWidth, patternWorldHeight)

                for (tile in groupTiles) {
                    // Zamiana współrzędnych heksa z axial na pozycję świata
                    val center = axialToWorld(tile.position, hexSize, worldPosition)

                    when (visibilityOf(tile.position)) {
                        TileVisibilityState.VISIBLE ->
                            batch.setColor(Color.WHITE)

                        TileVisibilityState.EXPLORED ->
                            batch.setColor(0.35f, 0.38f, 0.45f, 1f)

                        TileVisibilityState.UNEXPLORED ->
                            batch.setColor(0.12f, 0.15f, 0.22f, 1f)
                    }



                    // Rysowanie grafiki na ekranie
                    batch.draw(
                        hexMask,
                        center.x - drawW / 2f,
                        center.y - drawH / 2f,
                        drawW,
                        drawH
                    )


                    batch.setColor(Color.WHITE)
                }



                // Opróżnienie bufora przed zmianą zmiennych uniform shadera dla kolejnego rodzaju terenu
                batch.flush()
            }
        } finally {
            // Kończy rozpoczętą partię rysowania.
            // SpriteBatch opróżnia bufor zgromadzonych operacji rysowania
            // i przekazuje je do przetworzenia przez kartę graficzną.
            batch.end()
            // Przywracamy domyślny shader dla kolejnych warstw (miasta, dekoracje, jednostki),
            batch.shader = null
        }
    }


    private fun renderCityLevelBadges(
        cities: List<CitySprite>,
        camera: GameCamera,
        hexSize: Float,
        visibilityOf: (Hexagon) -> TileVisibilityState
    ) {
        val radius = hexSize * CITY_LEVEL_BADGE_RADIUS
        val borderThickness = radius * CITY_LEVEL_BADGE_BORDER_RATIO
        val outerRadius = radius + borderThickness
        val offset = hexSize * CITY_LEVEL_BADGE_OFFSET

        // Tło plakietki i złota obwódka w jednym przebiegu: najpierw większe, wypełnione
        // złote koło, a na nim mniejsze ciemne koło. Widoczny pierścień ma grubość
        // dokładnie (outerRadius - radius)
        cityBadgeRenderer.projectionMatrix = camera.combined
        cityBadgeRenderer.begin(ShapeRenderer.ShapeType.Filled)

        try {
            for (city in cities) {
                val cityVisibility = visibilityOf(city.tile)
                if (cityVisibility == TileVisibilityState.UNEXPLORED) continue


                val center = axialToWorld(city.tile, hexSize, worldPosition)
                val badgeX = center.x + offset
                val badgeY = center.y + offset

                val explored = cityVisibility == TileVisibilityState.EXPLORED

                if (explored) {
                    cityBadgeRenderer.setColor(0.38f, 0.34f, 0.24f, 1f)
                } else {
                    cityBadgeRenderer.setColor(0.92f, 0.78f, 0.42f, 1f)
                }
                cityBadgeRenderer.circle(badgeX, badgeY, outerRadius, 24)

                if (explored) {
                    cityBadgeRenderer.setColor(0.035f, 0.04f, 0.055f, 0.96f)
                } else {
                    cityBadgeRenderer.setColor(0.055f, 0.065f, 0.085f, 0.96f)
                }
                cityBadgeRenderer.circle(badgeX, badgeY, radius, 24)
            }
        } finally {
            cityBadgeRenderer.end()
        }

        // Przygotowanie czcionki
        val font = assets.uiFont

        val previousScaleX = font.data.scaleX
        val previousScaleY = font.data.scaleY
        val previousUseIntegerPositions = font.usesIntegerPositions()
        previousCityLevelFontColor.set(font.color)

        // Skala liczona dynamicznie: wysokość cyfry ma być proporcjonalna do promienia
        // plakietki (a więc i do hexSize), zamiast opierać się na zgadniętej stałej.
        // font.data.capHeight to wysokość wielkiej litery w pikselach bitmapy,
        // niezależna od aktualnie ustawionej skali.
        val targetDigitHeight = radius * CITY_LEVEL_DIGIT_HEIGHT_RATIO
        val fontScale = targetDigitHeight / font.data.capHeight
        font.data.setScale(fontScale)
            font.setColor(Color.WHITE)
        // Wyłączamy zaokrąglanie pozycji glifów do liczb całkowitych - rysujemy w świecie
        // gry (camera.combined).
        // useIntegerPositions = true potrafi przy małej skali skolapsować szerokość
        // glifu do zera i całkowicie ukryć tekst.
        font.setUseIntegerPositions(false)

        val boldOffset = targetDigitHeight * CITY_LEVEL_DIGIT_BOLD_RATIO

        // Przygotowanie rysowania tekstu
        batch.projectionMatrix = camera.combined
        batch.begin()

        try {
            for (city in cities) {
                val cityVisibility = visibilityOf(city.tile)
                if (cityVisibility == TileVisibilityState.UNEXPLORED) continue

                font.setColor(
                    if (cityVisibility == TileVisibilityState.EXPLORED) {
                        Color.LIGHT_GRAY
                    } else {
                        Color.WHITE
                    }
                )

                val center = axialToWorld(city.tile, hexSize, worldPosition)
                val badgeX = center.x + offset
                val badgeY = center.y + offset

                // Pobranie aktualnego poziomu miasta
                val levelText = city.level.toString()

                // Obliczenie wymiarów tekstu
                cityLevelLayout.setText(font, levelText)

                // Wyśrodkowanie numeru w plakietce
                val textX =
                    badgeX - cityLevelLayout.width / 2f - targetDigitHeight * CITY_LEVEL_DIGIT_X_BIAS
                val textY = badgeY + cityLevelLayout.height / 2f

                // Tekst dorysowany kilkukrotnie z małym przesunięciem
                // w czterech kierunkach pogrubia kreski cyfry bez osobnego, pogrubionego fontu.
                font.draw(batch, levelText, textX - boldOffset, textY)
                font.draw(batch, levelText, textX + boldOffset, textY)
                font.draw(batch, levelText, textX, textY - boldOffset)
                font.draw(batch, levelText, textX, textY + boldOffset)
                font.draw(batch, levelText, textX, textY)
            }
        } finally {
            batch.end()

            // Przywrócenie poprzednich ustawień czcionki
            font.setColor(previousCityLevelFontColor)
            font.data.setScale(previousScaleX, previousScaleY)
            font.setUseIntegerPositions(previousUseIntegerPositions)
        }
    }

    private fun renderUnitHealthBars(
        units: List<UnitSprite>,
        camera: GameCamera,
        hexSize: Float,
        visibilityOf: (Hexagon) -> TileVisibilityState
    ) {
        val unitSize = sqrt(3f) * hexSize
        val barWidth = unitSize * UNIT_HEALTH_BAR_WIDTH_RATIO
        val barHeight = unitSize * UNIT_HEALTH_BAR_HEIGHT_RATIO
        val barOffset = unitSize * UNIT_HEALTH_BAR_OFFSET_RATIO

        cityBadgeRenderer.projectionMatrix = camera.combined
        cityBadgeRenderer.begin(ShapeRenderer.ShapeType.Filled)

        try {
            for (unit in units) {
                val unitTile = worldToAxial(unit.x, unit.y, hexSize)
                if (visibilityOf(unitTile) != TileVisibilityState.VISIBLE) continue
                val health = unit.health ?: continue
                val maxHealth = unit.maxHealth ?: continue

                // Pomijamy jednostki z pełnym lub zerowym zdrowiem
                if (maxHealth <= 0 || health <= 0 || health >= maxHealth) continue

                val healthRatio = (health.toFloat() / maxHealth).coerceIn(0f, 1f)

                val barX = unit.x - barWidth / 2f
                val barY = unit.y + unitSize / 2f + barOffset

                // Ciemne tło paska
                cityBadgeRenderer.setColor(0.08f, 0.08f, 0.08f, 0.95f)
                cityBadgeRenderer.rect(barX, barY, barWidth, barHeight)

                // Zielone wypełnienie odpowiadające aktualnemu HP
                cityBadgeRenderer.setColor(0.2f, 0.8f, 0.25f, 1f)
                cityBadgeRenderer.rect(
                    barX,
                    barY,
                    barWidth * healthRatio,
                    barHeight
                )
            }
        } finally {
            cityBadgeRenderer.end()
        }
    }
    /**
     * Rysuje unoszące się wartości obrażeń (np. `-10`) w przestrzeni świata gry.
     *
     * Tymczasowo przeskalowuje wspólną czcionkę UI do jednostek świata i wyłącza przyciąganie
     * glifów do pełnych pikseli, a po zakończeniu przywraca poprzedni stan czcionki.
     */
    fun renderCombatTexts(
        texts: List<FloatingCombatText>,
        camera: GameCamera,
        hexSize: Float
    ) {
        if (texts.isEmpty()) return

        val font = assets.uiFont
        val prevScaleX = font.data.scaleX
        val prevScaleY = font.data.scaleY
        val prevIntPos = font.usesIntegerPositions()
        previousCityLevelFontColor.set(font.color)

        // Skalujemy czcionkę proporcjonalnie do hexSize, podobnie jak w plakietkach poziomu miasta.
        val targetHeight = hexSize * COMBAT_TEXT_HEIGHT_RATIO
        font.data.setScale(targetHeight / font.data.capHeight)
        font.setUseIntegerPositions(false)

        batch.projectionMatrix = camera.combined
        batch.begin()
        try {
            for (item in texts) {
                font.setColor(1f, 0.35f, 0.3f, item.alpha)
                cityLevelLayout.setText(font, item.text)
                font.draw(
                    batch,
                    item.text,
                    item.worldX - cityLevelLayout.width / 2f,
                    item.worldY + hexSize * COMBAT_TEXT_OFFSET_Y_RATIO,
                )
            }
        } finally {
            batch.end()
            font.setColor(previousCityLevelFontColor)
            font.data.setScale(prevScaleX, prevScaleY)
            font.setUseIntegerPositions(prevIntPos)
        }
    }

    /**
     * Rysuje na ekranie widoczne miasta, dekoracje i jednostki w jednym przebiegu.
     *
     * Miasta rysowane są pod pozostałymi obiektami. Dekoracje (posortowane od tyłu do przodu)
     * są scalane w locie z jednostkami po współrzędnej Y stóp, aby zachować poprawną głębię.
     *
     * @param cities lista miast do wyrenderowania.
     * @param decorations lista dekoracji posortowana malejąco po współrzędnej Y stóp.
     * @param units lista jednostek do wyrenderowania.
     * @param camera kamera określająca aktualny obszar widzenia na mapie.
     * @param hexSize promień heksagonu (odległość od środka do wierzchołka)
     *                wyrażony w jednostkach świata gry.
     * @param stateTime całkowity czas animacji (w sekundach) służący do wybrania odpowiedniej klatki.
     * @param fadeOccluders określa, czy dekoracje zasłaniające jednostki mają być półprzezroczyste.
     * @param visibilityOf funkcja zwracająca stan widoczności wskazanego kafelka.
     */
    fun renderWorldObjects(
        cities: List<CitySprite>,
        decorations: List<DecorationSprite>,
        units: List<UnitSprite>,
        camera: GameCamera,
        hexSize: Float,
        stateTime: Float,
        fadeOccluders: Boolean,
        visibilityOf: (Hexagon) -> TileVisibilityState = {
            TileVisibilityState.VISIBLE
        }
    ) {
        require(hexSize > 0f)

        val pixelScale = sqrt(3f) * hexSize / TILE_TEXTURE_WIDTH_PX
        val unitSize = sqrt(3f) * hexSize
        val halfWidth = camera.viewportWidth * camera.zoom / 2f
        val halfHeight = camera.viewportHeight * camera.zoom / 2f
        val cameraLeft = camera.position.x - halfWidth
        val cameraRight = camera.position.x + halfWidth
        val cameraBottom = camera.position.y - halfHeight
        val cameraTop = camera.position.y + halfHeight

        // Sortujemy jednostki od najwyższego Y (najdalej od kamery), aby scalić je z dekoracjami.
        val sorted = units.sortedByDescending { it.y }
        var next = 0



        fun drawUnit(u: UnitSprite) {
            if (!isVisible(
                    u.x,
                    u.y,
                    unitSize,
                    unitSize,
                    cameraLeft,
                    cameraRight,
                    cameraBottom,
                    cameraTop
                )
            ) return

            val unitTile = worldToAxial(u.x, u.y, hexSize)

            if (visibilityOf(unitTile) != TileVisibilityState.VISIBLE) {
                return
            }

            // Animacja ataku odtwarzana jest jednorazowo (NORMAL), pozostałe są zapętlane (LOOP).
            val playMode = if (u.animation == UnitAnimation.ATTACK) {
                Animation.PlayMode.NORMAL
            } else {
                Animation.PlayMode.LOOP
            }
            val region =
                stateAnimations.getOrPut(Triple(u.civilizationId, u.unitTypeId, u.animation)) {
                    assets.unitAnimation(u.civilizationId, u.unitTypeId, u.animation.id, playMode)
                }
                    .getKeyFrame(u.animationTime ?: stateTime)

            // Nadpisujemy kolor batcha tylko przy aktywnym efekcie (flash trafienia lub zanikanie).
            val customColor = u.tintR != 1f || u.tintG != 1f || u.tintB != 1f || u.tintA != 1f
            if (customColor) batch.setColor(u.tintR, u.tintG, u.tintB, u.tintA)

            // Odbicie poziome przy ruchu lub ataku w lewo (ujemna szerokość rysowania).
            if (u.flipX) batch.draw(
                region,
                u.x + unitSize / 2f,
                u.y - unitSize / 2f,
                -unitSize,
                unitSize
            )
            else batch.draw(region, u.x - unitSize / 2f, u.y - unitSize / 2f, unitSize, unitSize)

            if (customColor) batch.setColor(Color.WHITE)
        }

        // Sprawdza, czy prostokąt dekoracji nachodzi na korpus (~60% rozmiaru) narysowanej jednostki.
        fun occludesDrawnUnit(left: Float, bottom: Float, right: Float, top: Float): Boolean {
            val half = unitSize * 0.3f
            for (i in 0 until next) {
                val u = sorted[i]

                val unitTile = worldToAxial(u.x, u.y, hexSize)
                if (visibilityOf(unitTile) != TileVisibilityState.VISIBLE) continue

                if (u.x + half > left && u.x - half < right &&
                    u.y + half > bottom && u.y - half < top
                ) return true
            }
            return false
        }

        batch.projectionMatrix = camera.combined
        batch.begin()
        try {
            // Miasta rysujemy w pierwszej kolejności pod wszystkimi pozostałymi obiektami.
            for (city in cities) {
                val cityVisibility = visibilityOf(city.tile)

                if (cityVisibility == TileVisibilityState.UNEXPLORED) continue
                val c = axialToWorld(city.tile, hexSize, worldPosition)
                val region = cityAnimations.getOrPut(city.civilizationId to city.level) {
                    assets.cityAnimation(city.civilizationId, city.level)
                }
                    .getKeyFrame(stateTime)
                val w = unitSize
                val h = unitSize * region.regionHeight / region.regionWidth
                if (!isVisible(
                        c.x,
                        c.y,
                        w,
                        h,
                        cameraLeft,
                        cameraRight,
                        cameraBottom,
                        cameraTop
                    )
                ) continue
                if (cityVisibility == TileVisibilityState.EXPLORED) {
                    batch.setColor(0.35f, 0.38f, 0.45f, 1f)
                } else {
                    batch.setColor(Color.WHITE)
                }
                batch.draw(region, c.x - w / 2f, c.y - h / 2f, w, h)
                batch.setColor(Color.WHITE)
            }

            // Dekoracje i jednostki przeplatamy według pozycji stóp (algorytm malarza).
            for (sprite in decorations) {
                // Jednostki leżące "za" bieżącą dekoracją (wyższe Y stóp) rysujemy przed nią.
                while (next < sorted.size && sorted[next].y - UNIT_FOOT_OFFSET * hexSize > sprite.footY) {
                    drawUnit(sorted[next++])
                }

                val decorationVisibility = visibilityOf(sprite.tile)
                if (decorationVisibility == TileVisibilityState.UNEXPLORED) continue

                val frames = decorationFrames.getOrPut(sprite.decorationId) {
                    assets.decorationFrames(sprite.decorationId)
                }
                val region = frames[Math.floorMod(sprite.variant, frames.size)]
                val width = region.regionWidth * pixelScale
                val height = region.regionHeight * pixelScale
                if (!isVisible(
                        sprite.footX, sprite.footY + height / 2f, width, height,
                        cameraLeft, cameraRight, cameraBottom, cameraTop
                    )
                ) continue

                // Przygaszamy dekorację, jeśli zasłania narysowaną wcześniej jednostkę.
                val faded = fadeOccluders && occludesDrawnUnit(
                    sprite.footX - width / 2f,
                    sprite.footY,
                    sprite.footX + width / 2f,
                    sprite.footY + height
                )
                when {
                    decorationVisibility == TileVisibilityState.EXPLORED && faded ->
                        batch.setColor(0.35f, 0.38f, 0.45f, 0.5f)

                    decorationVisibility == TileVisibilityState.EXPLORED ->
                        batch.setColor(0.35f, 0.38f, 0.45f, 1f)

                    faded ->
                        batch.setColor(1f, 1f, 1f, 0.5f)

                    else ->
                        batch.setColor(Color.WHITE)
                }

                batch.draw(region, sprite.footX - width / 2f, sprite.footY, width, height)
                batch.setColor(Color.WHITE)
            }
            // reszta jednostek (w modelu A: wszystkie)
            while (next < sorted.size) drawUnit(sorted[next++])
        } finally {
            batch.end()
        }
        renderCityLevelBadges(cities, camera, hexSize, visibilityOf)
        renderUnitHealthBars(units, camera, hexSize, visibilityOf)
    }

    /**
     * Sprawdza, czy prostokąt reprezentujący obiekt przecina się
     * z prostokątem widocznego obszaru kamery.
     *
     * Wykorzystuje algorytm AABB,
     * polegający na sprawdzaniu przecięcia dwóch prostokątów
     * wyrównanych do osi układu współrzędnych.
     *
     * @param centerX współrzędna X środka obiektu w świecie gry.
     * @param centerY współrzędna Y środka obiektu w świecie gry.
     * @param objectWidth szerokość obiektu wyrażona w jednostkach świata gry.
     * @param objectHeight wysokość obiektu wyrażona w jednostkach świata gry.
     * @param cameraLeft lewa granica widocznego obszaru kamery.
     * @param cameraRight prawa granica widocznego obszaru kamery.
     * @param cameraBottom dolna granica widocznego obszaru kamery.
     * @param cameraTop górna granica widocznego obszaru kamery.
     * @return true, jeśli obiekt znajduje się przynajmniej częściowo
     *         w widocznym obszarze kamery lub styka się z jego granicą;
     *         false, jeśli znajduje się całkowicie poza nim.
     */
    private fun isVisible(
        centerX: Float,
        centerY: Float,
        objectWidth: Float,
        objectHeight: Float,
        cameraLeft: Float,
        cameraRight: Float,
        cameraBottom: Float,
        cameraTop: Float
    ): Boolean {

        // Wyznaczenie poziomych granic prostokąta obiektu.
        // Od środka obiektu odejmujemy lub dodajemy połowę jego szerokości.
        val objectLeft = centerX - objectWidth / 2f
        val objectRight = centerX + objectWidth / 2f

        // Wyznaczenie pionowych granic prostokąta obiektu.
        // Od środka obiektu odejmujemy lub dodajemy połowę jego wysokości.
        val objectBottom = centerY - objectHeight / 2f
        val objectTop = centerY + objectHeight / 2f

        /*
            Sprawdzamy, czy prostokąt obiektu przecina się
            z prostokątem widocznego obszaru kamery.
         */
        return objectRight >= cameraLeft && objectLeft <= cameraRight && objectTop >= cameraBottom && objectBottom <= cameraTop
    }

    /**
     * Konwertuje współrzędne heksagonu z układu axial na pozycję w świecie gry
     * dla orientacji Pointy-Top.
     *
     * @param coordinate współrzędne heksagonu w układzie axial (q, r).
     *                   Współrzędna s układu Cube jest wyliczana na podstawie q i r.
     * @param hexSize promień heksagonu (odległość od środka do wierzchołka)
     *                wyrażony w jednostkach świata gry.
     * @param out istniejący wektor Vector2, do którego zostanie zapisana
     *            obliczona pozycja. Pozwala uniknąć tworzenia nowego obiektu.
     * @return ten sam wektor out zawierający obliczoną pozycję w świecie gry.
     */
    fun axialToWorld(
        coordinate: Hexagon, hexSize: Float, out: Vector2
    ): Vector2 {
        return HexLayout.axialToWorld(coordinate, hexSize, out)
    }

    /**
     * Konwertuje pozycję w świecie gry na współrzędne heksagonu w układzie axial
     * dla orientacji Pointy-Top.
     *
     * Wybiera najbliższy heks na podstawie podanej pozycji w świecie gry.
     *
     * @param worldX współrzędna X pozycji w świecie gry,
     *               wyrażona w jednostkach świata.
     * @param worldY współrzędna Y pozycji w świecie gry,
     *               wyrażona w jednostkach świata.
     * @param hexSize promień heksagonu (odległość od środka do wierzchołka),
     *                wyrażony w jednostkach świata gry.
     * @return współrzędne najbliższego heksagonu w układzie axial (q, r).
     *         Współrzędna s układu Cube jest wyliczana na podstawie q i r.
     */
    fun worldToAxial(
        worldX: Float, worldY: Float, hexSize: Float
    ): Hexagon {
        return HexLayout.worldToAxial(worldX, worldY, hexSize)
    }

    /**
     * Rysuje obrysy pól dostępnych dla jednostki
     * oraz dodatkowe zaznaczenie pola wskazywanego kursorem.
     */
    fun renderMovementHighlights(
        destinations: Set<Hexagon>,
        hoveredHex: Hexagon?,
        path: List<Hexagon>,
        camera: GameCamera,
        hexSize: Float
    ) {
        if (destinations.isEmpty() && path.isEmpty()) return

        cityBadgeRenderer.projectionMatrix = camera.combined
        cityBadgeRenderer.begin(ShapeRenderer.ShapeType.Line)

        try {
            fun drawHexOutline(position: Hexagon, radius: Float) {
                val center = axialToWorld(position, hexSize, worldPosition)

                for (i in 0 until 6) {
                    val angle1 = Math.toRadians(90.0 - i * 60.0)
                    val angle2 = Math.toRadians(90.0 - (i + 1) * 60.0)

                    val x1 = center.x + radius * cos(angle1).toFloat()
                    val y1 = center.y + radius * sin(angle1).toFloat()
                    val x2 = center.x + radius * cos(angle2).toFloat()
                    val y2 = center.y + radius * sin(angle2).toFloat()

                    cityBadgeRenderer.line(x1, y1, x2, y2)
                }

            }

            // Delikatne obrysy wszystkich pól w zasięgu.
            cityBadgeRenderer.setColor(0.85f, 0.88f, 0.95f, 0.8f)

            destinations.forEach { position ->
                drawHexOutline(position, hexSize * 0.92f)
            }

            // Wyraźniejsze złote obrysy pól należących do podglądu trasy A*.
            cityBadgeRenderer.setColor(1f, 0.75f, 0.15f, 1f)

            path.drop(1).forEach { position ->
                drawHexOutline(position, hexSize * 0.88f)
            }

            // Dodatkowy biały obrys pola pod kursorem.
            hoveredHex
                ?.takeIf { it in destinations }
                ?.let { position ->
                    cityBadgeRenderer.setColor(1f, 1f, 1f, 1f)
                    drawHexOutline(position, hexSize * 0.82f)
                }
        } finally {
            cityBadgeRenderer.end()
        }
    }
    fun dispose() {
        batch.dispose()
        cityBadgeRenderer.dispose()
        terrainShader.dispose()
    }

    /**
     * Czyści cache animacji po odbudowie atlasów przez GameAssets.
     *
     * Stare animacje mogą zawierać referencje do TextureRegion
     * pochodzących ze zwolnionych tekstur.
     * Dzięki wyczyszczeniu cache kolejne renderowanie pobierze
     * animacje z aktualnych atlasów.
     */
    fun onAssetsRebuilt() {
        stateAnimations.clear()
        cityAnimations.clear()
        decorationFrames.clear()
    }
}
