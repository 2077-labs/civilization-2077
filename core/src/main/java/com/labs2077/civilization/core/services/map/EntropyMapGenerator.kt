package com.labs2077.civilization.core.services.map

import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.models.Terrain
import com.labs2077.civilization.core.models.TerrainDefinition
import com.labs2077.civilization.core.models.TerrainMap
import com.labs2077.civilization.core.models.TerrainRuleset
import com.labs2077.civilization.core.values.id.TerrainDefinitionId
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Hybrydowy generator mapy oparty o podejście Weighted Wave Function Collapse (entropia z miękkimi wagami).
 *
 * Algorytm przebiega w pięciu etapach:
 * 1. Wyznaczenie bazy Ląd/Woda przy użyciu [PerlinNoise] z progowaniem percentylowym
 *    (stały udział wody niezależnie od ziarna).
 * 2. Weryfikacja spójności kontynentu (BFS/Flood Fill) — odcięte wysepki zostają zalane wodą,
 *    ponieważ w grze nie występują jednostki morskie.
 * 3. Rozstawienie pozycji startowych graczy algorytmem Farthest-Point Sampling z marginesem od krawędzi.
 * 4. Inicjalizacja entropii (wykluczenie strefy radiacji w promieniu [SAFE_ZONE_RADIUS] od startów)
 *    oraz iteracyjny kolaps pól o najniższej entropii z uwzględnieniem miękkich wag sąsiedztwa.
 * 5. Normalizacja stref startowych gwarantująca każdemu graczowi dostęp do kluczowych biomów surowcowych.
 */
class EntropyMapGenerator : MapGenerator {

    internal companion object {
        const val WATER_ID = "water"
        const val DESERT_ID = "desert"
        const val TOXIC_SWAMP_ID = "toxic_swamp"
        const val SCRAPYARD_ID = "scrapyard"
        const val OLD_CITY_RUINS_ID = "old_city_ruins"
        const val CRYSTAL_MOUNTAINS_ID = "crystal_mountains"
        const val RADIATION_ZONE_ID = "radiation_zone"

        /** Docelowy udział kafelków wody przed filtracją odciętych wysepek. */
        const val TARGET_WATER_RATIO = 0.18

        /** Częstotliwość próbkowania szumu Simplex określająca wielkość zbiorników wodnych. */
        const val WATER_NOISE_FREQUENCY = 0.11

        /** Promień strefy bezpieczeństwa (w heksach) wokół punktu startowego każdego gracza. */
        const val SAFE_ZONE_RADIUS = 3

        /** Preferowany minimalny margines punktów startowych od krawędzi mapy. */
        const val START_EDGE_MARGIN = 2

        /** Domyślna waga bazowa dla nierozpoznanych biomów lądowych z niestandardowego rulesetu. */
        const val DEFAULT_BIOME_WEIGHT = 6.0

        /** Bazowe wagi losowania kontrolujące docelowe proporcje biomów na lądzie. */
        val BASE_WEIGHTS = mapOf(
            DESERT_ID to 55.0,
            TOXIC_SWAMP_ID to 6.0,
            SCRAPYARD_ID to 7.0,
            OLD_CITY_RUINS_ID to 6.0,
            CRYSTAL_MOUNTAINS_ID to 6.0,
            // Wyższa waga bazowa kompensuje fakt, że radiacja jest całkowicie wykluczona w strefach R <= 3 oraz
            // jest znacznie ograniczona w regułach sąsiedztwa.
            RADIATION_ZONE_ID to 12.0,
        )

        /** Zestaw czystych biomów, od których odpycha się strefa radiacji. */
        val CLEAN_RESOURCE_BIOME_IDS = setOf(
            TOXIC_SWAMP_ID,
            SCRAPYARD_ID,
            CRYSTAL_MOUNTAINS_ID,
        )

        /** Biomy surowcowe gwarantowane w zasięgu strefy startowej każdego gracza. */
        val REQUIRED_START_BIOME_IDS = listOf(
            SCRAPYARD_ID,
            TOXIC_SWAMP_ID,
            CRYSTAL_MOUNTAINS_ID,
        )
    }

    /**
     * Spakowane referencje do definicji terenów z [TerrainRuleset] używanych w kolejnych etapach.
     */
    private class TerrainPalette(
        val water: TerrainDefinition?,
        val baseLand: TerrainDefinition,
        val radiation: TerrainDefinition?,
        val landBiomes: List<TerrainDefinition>,
        val requiredStartBiomes: List<TerrainDefinition>,
    )

    /**
     * Generuje mapę oraz zwraca wyliczone pozycje startowe graczy.
     *
     * @param config wymiary mapy, ziarno oraz liczba graczy.
     * @param terrains zestaw definicji terenów dostępnych w rozgrywce.
     * @return [GeneratedMap] zawierające spójną mapę terenu oraz listę pozycji startowych.
     */
    override fun generate(
        config: MapGenerationConfig,
        terrains: TerrainRuleset,
    ): GeneratedMap {
        val rng = Random(config.seed)
        val palette = resolvePalette(terrains)

        // Budujemy pełny zbiór współrzędnych mapy w deterministycznej kolejności wierszowej.
        val allHexes = buildAllCoordinates(config.width, config.height)

        // Etap 1 i 2: Maska wody z Perlin Noise oraz pozostawienie jednego spójnego kontynentu.
        val waterHexes = generateWaterMask(allHexes, config.seed, palette.water)
        val continent = extractMainContinent(allHexes, waterHexes, palette.water)

        // Etap 3: Rozstawienie pozycji startowych jak najdalej od siebie.
        val starts = selectStartPositions(continent, config, rng)

        // Etap 4: Inicjalizacja mapy entropii oraz pętla kolapsu z miękkimi wagami sąsiedztwa.
        val resolved = LinkedHashMap<Hexagon, TerrainDefinition>(allHexes.size)
        val possible = initializeEntropy(continent, waterHexes, starts, palette, resolved)
        collapseBiomes(possible, resolved, starts, rng)

        // Etap 5: Normalizacja pierścienia startowego R = 1..3 dla sprawiedliwego dostępu do surowców.
        normalizeStartZones(starts, continent, resolved, palette, rng)

        val grid = HexagonGrid.create(config.width, config.height) { position ->
            val definition = resolved[position] ?: palette.baseLand
            Terrain(definition = definition, position = position)
        }

        return GeneratedMap(
            map = TerrainMap(grid),
            startPositions = starts,
        )
    }

    /**
     * Rozpoznaje kluczowe tereny z [terrains], zachowując bezpieczne zachowanie również dla
     * okrojonych rulesetów (np. w testach jednostkowych).
     */
    private fun resolvePalette(terrains: TerrainRuleset): TerrainPalette {
        val byId = terrains.definitions
        val water = byId[TerrainDefinitionId(WATER_ID)]
            ?: byId.values.firstOrNull { !it.passable }

        val landBiomes = byId.values.filter { it.passable }
        require(landBiomes.isNotEmpty()) {
            "TerrainRuleset musi zawierać przynajmniej jeden przechodni rodzaj terenu."
        }

        val baseLand = byId[TerrainDefinitionId(DESERT_ID)]
            ?.takeIf { it.passable }
            ?: landBiomes.first()

        val radiation = byId[TerrainDefinitionId(RADIATION_ZONE_ID)]
            ?.takeIf { it.passable }

        val requiredStartBiomes = REQUIRED_START_BIOME_IDS
            .mapNotNull { id -> byId[TerrainDefinitionId(id)]?.takeIf { it.passable } }

        return TerrainPalette(
            water = water,
            baseLand = baseLand,
            radiation = radiation,
            landBiomes = landBiomes,
            requiredStartBiomes = requiredStartBiomes,
        )
    }

    /**
     * Generuje uporządkowany zbiór wszystkich współrzędnych osiowych siatki o zadanych wymiarach.
     */
    private fun buildAllCoordinates(width: Int, height: Int): LinkedHashSet<Hexagon> {
        val coordinates = LinkedHashSet<Hexagon>(width * height)
        for (row in 0 until height) {
            for (col in 0 until width) {
                coordinates += HexagonGrid.coordinate(col, row)
            }
        }
        return coordinates
    }

    /**
     * Wyznacza początkową maskę wody przy użyciu Perlin Noise oraz progowania percentylowego.
     *
     * Zamiast sztywnego progu wartości szumu (który daje różną ilość wody zależnie od ziarna),
     * sortujemy wszystkie pola według wysokości i oznaczamy wodą dokładnie najniższe [TARGET_WATER_RATIO].
     */
    private fun generateWaterMask(
        allHexes: Set<Hexagon>,
        seed: Long,
        waterDefinition: TerrainDefinition?,
    ): MutableSet<Hexagon> {
        if (waterDefinition == null || allHexes.size <= 1) {
            return mutableSetOf()
        }

        val noise = PerlinNoise(seed)
        val sqrt3 = sqrt(3.0)

        // Przeliczamy współrzędne osiowe na płaszczyznę Pointy-Top, aby szum nie był ukośnie rozciągnięty.
        val elevations = allHexes.map { hex ->
            val worldX = sqrt3 * (hex.q + hex.r / 2.0) * WATER_NOISE_FREQUENCY
            val worldY = 1.5 * hex.r * WATER_NOISE_FREQUENCY
            hex to noise.fractalBrownianMotion(worldX, worldY)
        }
            .sortedBy { it.second }

        val targetWaterCount = (allHexes.size * TARGET_WATER_RATIO)
            .toInt()
            .coerceIn(0, allHexes.size - 1)

        return elevations.take(targetWaterCount)
            .mapTo(LinkedHashSet()) { it.first }
    }

    /**
     * Wyodrębnia największą spójną masę lądową za pomocą przeszukiwania wszerz (BFS).
     *
     * Wszystkie mniejsze, odcięte od kontynentu wyspy zostają zamienione na wodę, dzięki czemu
     * każda jednostka lądowa może dotrzeć z dowolnego punktu kontynentu do każdego innego.
     */
    private fun extractMainContinent(
        allHexes: Set<Hexagon>,
        waterHexes: MutableSet<Hexagon>,
        waterDefinition: TerrainDefinition?,
    ): Set<Hexagon> {
        if (waterDefinition == null || waterHexes.isEmpty()) {
            return allHexes
        }

        val land = allHexes.filterTo(LinkedHashSet()) { it !in waterHexes }
        val visited = HashSet<Hexagon>(land.size)
        var largestIsland: Set<Hexagon> = emptySet()

        for (start in land) {
            if (start in visited) continue

            val island = LinkedHashSet<Hexagon>()
            val queue = ArrayDeque<Hexagon>()
            visited += start
            queue.addLast(start)

            while (queue.isNotEmpty()) {
                val current = queue.removeFirst()
                island += current

                for (neighbor in current.neighbors()) {
                    if (neighbor in land && visited.add(neighbor)) {
                        queue.addLast(neighbor)
                    }
                }
            }

            if (island.size > largestIsland.size) {
                largestIsland = island
            }
        }

        // Odcięte wyspy zalewamy wodą, aby żaden gracz nie utknął bez dostępu do reszty świata.
        for (hex in land) {
            if (hex !in largestIsland) {
                waterHexes += hex
            }
        }

        return largestIsland
    }

    /**
     * Dobiera pozycje startowe graczy algorytmem Farthest-Point Sampling.
     *
     * Pierwszy punkt wybierany jest losowo z wnętrza mapy (z zachowaniem marginesu od krawędzi),
     * a każdy kolejny maksymalizuje odległość od najbliższego już wybranego startu.
     */
    private fun selectStartPositions(
        continent: Set<Hexagon>,
        config: MapGenerationConfig,
        rng: Random,
    ): List<Hexagon> {
        val targetCount = minOf(config.playerCount, continent.size)
        if (targetCount == 0) return emptyList()

        // Preferujemy pola oddalone od krawędzi, aby pełny pierścień R <= 3 mieścił się na mapie.
        val interiorCandidates = continent.filter { hex ->
            val col = hex.q + hex.r / 2
            val row = hex.r
            col in START_EDGE_MARGIN until (config.width - START_EDGE_MARGIN) &&
                    row in START_EDGE_MARGIN until (config.height - START_EDGE_MARGIN)
        }
        val pool = if (interiorCandidates.size >= targetCount) {
            interiorCandidates
        } else {
            continent.toList()
        }

        val starts = ArrayList<Hexagon>(targetCount)
        starts += pool[rng.nextInt(pool.size)]

        while (starts.size < targetCount) {
            // Wybieramy kandydata o największym minimalnym dystansie do istniejących startów.
            // Przy remisie preferujemy pola mające więcej przechodnich sąsiadów (mniej wody wokół stolicy).
            val nextStart = pool
                .filter { it !in starts }
                .maxWith(
                    compareBy<Hexagon> { candidate ->
                        starts.minOf { existing -> candidate.distanceTo(existing) }
                    }.thenBy { candidate ->
                        candidate.neighbors()
                            .count { it in continent }
                    }
                )
            starts += nextStart
        }

        return starts
    }

    /**
     * Inicjalizuje mapę entropii dla wszystkich pól lądowych kontynentu.
     *
     * Pola wody i centra startowe zostają od razu wpisane do [resolved]. Pozostały ląd otrzymuje
     * pełną pulę biomów (entropia = N), natomiast strefy bezpieczeństwa wokół startów (R <= 3)
     * mają wykluczoną radiację (entropia = N - 1), dzięki czemu kolapsują jako pierwsze.
     */
    private fun initializeEntropy(
        continent: Set<Hexagon>,
        waterHexes: Set<Hexagon>,
        starts: List<Hexagon>,
        palette: TerrainPalette,
        resolved: MutableMap<Hexagon, TerrainDefinition>,
    ): MutableMap<Hexagon, MutableSet<TerrainDefinition>> {
        palette.water?.let { waterDef ->
            for (hex in waterHexes) {
                resolved[hex] = waterDef
            }
        }

        // Same pola startowe stolic są zawsze bezpiecznym terenem bazowym (pustynią).
        for (start in starts) {
            resolved[start] = palette.baseLand
        }

        val possible = LinkedHashMap<Hexagon, MutableSet<TerrainDefinition>>(continent.size)
        for (hex in continent) {
            if (hex in resolved) continue

            val allowed = palette.landBiomes.toMutableSet()
            val inSafeZone = starts.any { start -> hex.distanceTo(start) <= SAFE_ZONE_RADIUS }
            if (inSafeZone && palette.radiation != null && allowed.size > 1) {
                // Wykluczenie radiacji obniża entropię pola i blokuje jej pojawienie się obok startu.
                allowed.remove(palette.radiation)
            }
            possible[hex] = allowed
        }

        return possible
    }

    /**
     * Główna pętla kolapsu Weighted WFC.
     *
     * W każdej iteracji wybiera pole o najniższej entropii (remisy rozstrzygane losowo),
     * wyznacza wagi dozwolonych biomów na podstawie już odkrytych sąsiadów i losuje wynikowy biom.
     * Dzięki zastosowaniu miękkich wag algorytm nigdy nie wpada w sprzeczność i nie wymaga backtrackingu.
     */
    private fun collapseBiomes(
        possible: MutableMap<Hexagon, MutableSet<TerrainDefinition>>,
        resolved: MutableMap<Hexagon, TerrainDefinition>,
        starts: List<Hexagon>,
        rng: Random,
    ) {
        val candidatesBuffer = ArrayList<Hexagon>()

        while (possible.isNotEmpty()) {
            // Znajdujemy najniższą bieżącą entropię i zbieramy wszystkie pola z takim samym wynikiem.
            var minEntropy = Int.MAX_VALUE
            candidatesBuffer.clear()

            for ((hex, allowed) in possible) {
                val entropy = allowed.size
                if (entropy < minEntropy) {
                    minEntropy = entropy
                    candidatesBuffer.clear()
                    candidatesBuffer += hex
                } else if (entropy == minEntropy) {
                    candidatesBuffer += hex
                }
            }

            val chosenHex = candidatesBuffer[rng.nextInt(candidatesBuffer.size)]
            val allowedBiomes = possible.remove(chosenHex)!!

            // Zbieramy wyłącznie już odkrytych sąsiadów (w tym kafelki wody z etapu 1).
            val discoveredNeighbors = chosenHex.neighbors()
                .mapNotNull { resolved[it] }
            val distanceToNearestStart =
                starts.minOfOrNull { it.distanceTo(chosenHex) } ?: Int.MAX_VALUE

            // Liczymy wagi biomów na podstawie ich bazowej wagi, sąsiedztwa i dystansu od startu.
            val weights = allowedBiomes.associateWith { candidate ->
                calculateBiomeWeight(candidate, discoveredNeighbors, distanceToNearestStart)
            }

            // Mając już wagi dla każdego biomu korzystamy z prostego losowania ważonego, aby wybrać wynikowy biom.
            resolved[chosenHex] = pickWeighted(weights, rng)
        }
    }

    /**
     * Oblicza wynikową wagę losowania biomu [candidate] z uwzględnieniem jego wagi bazowej,
     * reguł sąsiedztwa dla [discoveredNeighbors] oraz dystansu od najbliższego startu.
     */
    private fun calculateBiomeWeight(
        candidate: TerrainDefinition,
        discoveredNeighbors: List<TerrainDefinition>,
        distanceToNearestStart: Int,
    ): Double {
        val candidateId = candidate.id.value
        var weight = BASE_WEIGHTS[candidateId] ?: DEFAULT_BIOME_WEIGHT

        // Szczególne reguły dla strefy radiacji, które ograniczają jej rozrost i odpychają od czystych biomów.
        if (candidateId == RADIATION_ZONE_ID) {
            val radiationNeighbors = discoveredNeighbors.count { it.id.value == RADIATION_ZONE_ID }
            val touchesCleanResource =
                discoveredNeighbors.any { it.id.value in CLEAN_RESOURCE_BIOME_IDS }

            // Pojedyncza kara za sąsiedztwo czystych surowców.
            if (touchesCleanResource) {
                weight *= 0.55
            }

            // Kontrolowany rozrost: chętnie tworzy 2-3-polowe kieszenie, ale hamuje przed budowaniem dużych plam.
            weight *= when (radiationNeighbors) {
                0 -> 1.0
                1 -> 2.3
                else -> 0.25
            }

            // Lekka premia na ziemi niczyjej (R >= 5) zachęca do pojawiania się radiacji między cywilizacjami.
            if (distanceToNearestStart >= SAFE_ZONE_RADIUS + 2) {
                weight *= 1.35
            }

            return weight
        }

        for (neighbor in discoveredNeighbors) {
            weight *= adjacencyMultiplier(neighbor.id.value, candidateId)
        }

        return weight
    }

    /**
     * Zwraca mnożnik prawdopodobieństwa wystąpienia [candidateId] obok odkrytego sąsiada [neighborId].
     * Zawiera parę przykładowych reguł sąsiedztwa, które nadają mapie charakterystyczny układ biomów.
     */
    private fun adjacencyMultiplier(neighborId: String, candidateId: String): Double = when {
        // Bagna chętnie formują się wzdłuż linii brzegowej zbiorników wodnych.
        neighborId == WATER_ID && candidateId == TOXIC_SWAMP_ID -> 4.0
        // Złomowiska naturalnie przylegają do ruin starego miasta (i w mniejszym stopniu odwrotnie).
        neighborId == OLD_CITY_RUINS_ID && candidateId == SCRAPYARD_ID -> 3.8
        neighborId == SCRAPYARD_ID && candidateId == OLD_CITY_RUINS_ID -> 2.6
        // Lekkie skupianie pól specjalnych w naturalne kieszenie.
        neighborId == candidateId && candidateId != DESERT_ID -> 1.6
        else -> 1.0
    }

    /**
     * Realizuje losowanie ważone (metoda ruletki) na mapie biom -> waga.
     */
    private fun pickWeighted(
        weights: Map<TerrainDefinition, Double>,
        rng: Random,
    ): TerrainDefinition {
        val totalWeight = weights.values.sum()
        if (totalWeight <= 0.0) {
            return weights.keys.first()
        }

        var roll = rng.nextDouble() * totalWeight
        for ((definition, weight) in weights) {
            roll -= weight
            if (roll <= 0.0) return definition
        }
        return weights.keys.last()
    }

    /**
     * Weryfikuje pierścień R = 1..[SAFE_ZONE_RADIUS] wokół każdej pozycji startowej i uzupełnia
     * brakujące tereny surowcowe, podmieniając losowy kafelek terenu bazowego (pustyni).
     */
    private fun normalizeStartZones(
        starts: List<Hexagon>,
        continent: Set<Hexagon>,
        resolved: MutableMap<Hexagon, TerrainDefinition>,
        palette: TerrainPalette,
        rng: Random,
    ) {
        if (palette.requiredStartBiomes.isEmpty()) return

        val startSet = starts.toSet()
        val requiredIds = palette.requiredStartBiomes.mapTo(HashSet()) { it.id }

        for (start in starts) {
            val ring = continent.filter { hex ->
                hex !in startSet && hex.distanceTo(start) in 1..SAFE_ZONE_RADIUS
            }
            if (ring.isEmpty()) continue

            for (required in palette.requiredStartBiomes) {
                val alreadyPresent = ring.any { resolved[it]?.id == required.id }
                if (alreadyPresent) continue

                // Preferujemy podmianę pustyni, a w ostateczności podmieniamy pole innego niekrytycznego biomu.
                val desertSlots = ring.filter { resolved[it]?.id == palette.baseLand.id }
                val fallbackSlots = ring.filter { hex ->
                    val currentId = resolved[hex]?.id
                    currentId !in requiredIds
                }

                val targetPool = desertSlots.ifEmpty { fallbackSlots }
                if (targetPool.isNotEmpty()) {
                    val slot = targetPool[rng.nextInt(targetPool.size)]
                    resolved[slot] = required
                }
            }
        }
    }
}
