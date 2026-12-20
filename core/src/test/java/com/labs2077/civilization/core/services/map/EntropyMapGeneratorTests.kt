package com.labs2077.civilization.core.services.map

import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.Resources
import com.labs2077.civilization.core.models.TerrainDefinition
import com.labs2077.civilization.core.models.TerrainDefinitionId
import com.labs2077.civilization.core.models.TerrainMap
import com.labs2077.civilization.core.models.TerrainProduction
import com.labs2077.civilization.core.models.TerrainRuleset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertAll
import org.junit.jupiter.api.assertThrows

/**
 * Testy jednostkowe dla [EntropyMapGenerator], [MapGenerationConfig] oraz wewnętrznego [PerlinNoise].
 *
 * Weryfikują kluczowe niezmienniki generatora: determinizm, spójność kontynentu (brak odciętych wysp),
 * poprawność stref bezpieczeństwa wokół startów graczy (R <= 3) oraz odporność na nietypowe konfiguracje.
 */
class EntropyMapGeneratorTests {

    private companion object {
        val SAMPLE_SEEDS = listOf(1L, 42L, 77L, 2077L, 999_999L, -123456L)
    }

    private val generator = EntropyMapGenerator()

    /** Pełny ruleset odpowiadający 7 biomom docelowej gry. */
    private val fullRuleset = TerrainRuleset(
        listOf(
            terrain("water", passable = false),
            terrain("desert", passable = true),
            terrain("toxic_swamp", passable = true),
            terrain("scrapyard", passable = true),
            terrain("old_city_ruins", passable = true),
            terrain("crystal_mountains", passable = true),
            terrain("radiation_zone", passable = true),
        )
    )

    @Nested
    @DisplayName("Config validation")
    inner class ConfigValidation {

        @Test
        fun `given non-positive width then throw IllegalArgumentException`() {
            assertAll(
                { assertThrows<IllegalArgumentException> { MapGenerationConfig(0, 10, 1L) } },
                { assertThrows<IllegalArgumentException> { MapGenerationConfig(-5, 10, 1L) } },
            )
        }

        @Test
        fun `given non-positive height then throw IllegalArgumentException`() {
            assertAll(
                { assertThrows<IllegalArgumentException> { MapGenerationConfig(10, 0, 1L) } },
                { assertThrows<IllegalArgumentException> { MapGenerationConfig(10, -3, 1L) } },
            )
        }

        @Test
        fun `given non-positive player count then throw IllegalArgumentException`() {
            assertAll(
                {
                    assertThrows<IllegalArgumentException> {
                        MapGenerationConfig(
                            10,
                            10,
                            1L,
                            playerCount = 0
                        )
                    }
                },
                {
                    assertThrows<IllegalArgumentException> {
                        MapGenerationConfig(
                            10,
                            10,
                            1L,
                            playerCount = -1
                        )
                    }
                },
            )
        }
    }

    @Nested
    @DisplayName("Determinism and grid integrity")
    inner class DeterminismAndIntegrity {

        @Test
        fun `given identical config then produce identical tiles and start positions`() {
            val config = MapGenerationConfig(width = 20, height = 20, seed = 2077L, playerCount = 2)

            val first = generator.generate(config, fullRuleset)
            val second = generator.generate(config, fullRuleset)

            assertAll(
                { assertEquals(first.startPositions, second.startPositions) },
                {
                    assertEquals(
                        first.map.tiles.map { it.position to it.definition.id },
                        second.map.tiles.map { it.position to it.definition.id },
                    )
                },
            )
        }

        @Test
        fun `given different seeds then produce different maps`() {
            val first = generator.generate(MapGenerationConfig(16, 16, seed = 100L), fullRuleset)
            val second = generator.generate(MapGenerationConfig(16, 16, seed = 200L), fullRuleset)

            val firstBiomes = first.map.tiles.map { it.definition.id }
            val secondBiomes = second.map.tiles.map { it.definition.id }

            assertNotEquals(firstBiomes, secondBiomes)
        }

        @Test
        fun `given valid config then tile coordinates match grid coordinates`() {
            val config = MapGenerationConfig(width = 14, height = 10, seed = 77L)

            val map = generator.generate(config, fullRuleset)
            assertEquals(config.width, map.map.tiles.width)
            assertEquals(config.height, map.map.tiles.height)
            for ((gridCoord, terrain) in map.map.tiles.withCoordinate()) {
                assertEquals(gridCoord, terrain.position)
            }
        }
    }

    @Nested
    @DisplayName("Continent connectivity")
    inner class ContinentConnectivity {

        @Test
        fun `given multiple seeds and map sizes then all passable tiles form a single connected continent`() {
            val sizes = listOf(10 to 10, 14 to 10, 20 to 20, 30 to 30)

            for ((width, height) in sizes) {
                for (seed in SAMPLE_SEEDS) {
                    val generatedMap =
                        generator.generate(MapGenerationConfig(width, height, seed), fullRuleset)
                    val passable = passableHexes(generatedMap.map)

                    assertTrue(
                        passable.isNotEmpty(),
                        "Mapa ${width}x${height} (seed=$seed) nie ma lądu."
                    )

                    val reachable = bfsReachable(start = passable.first(), allowed = passable)
                    assertEquals(
                        passable.size,
                        reachable.size,
                        "Wykryto odcięte wyspy dla mapy ${width}x${height} (seed=$seed).",
                    )
                }
            }
        }

        @Test
        fun `given generated map then water is present and does not dominate the map`() {
            val config = MapGenerationConfig(width = 20, height = 20, seed = 2077L)
            val generatedMap = generator.generate(config, fullRuleset)
            val totalTiles = config.width * config.height
            val waterCount = generatedMap.map.tiles.count { !it.definition.passable }

            // Po filtracji odciętych wysepek udział wody jest >= 18%, ale musi zostawiać duży kontynent.
            assertTrue(waterCount > 0, "Oczekiwano wygenerowania zbiorników wodnych.")
            assertTrue(
                waterCount < totalTiles / 2,
                "Zbyt duży udział wody: $waterCount / $totalTiles.",
            )
        }
    }

    @Nested
    @DisplayName("Start positions and balance")
    inner class StartPositionsAndBalance {

        @Test
        fun `given two players then starts are unique, passable and placed on desert`() {
            for (seed in SAMPLE_SEEDS) {
                val config =
                    MapGenerationConfig(width = 20, height = 20, seed = seed, playerCount = 2)
                val generated = generator.generate(config, fullRuleset)

                assertAll(
                    { assertEquals(2, generated.startPositions.size) },
                    { assertEquals(2, generated.startPositions.toSet().size) },
                    {
                        for (start in generated.startPositions) {
                            val tile = generated.map.tiles[start]
                            assertTrue(
                                tile.definition.passable,
                                "Start $start trafił na nieprzechodni teren."
                            )
                            assertEquals(
                                TerrainDefinitionId("desert"),
                                tile.definition.id,
                                "Centrum startu $start powinno być pustynią.",
                            )
                        }
                    },
                )
            }
        }

        @Test
        fun `given generated map then no radiation zone spawns within safe radius around any start`() {
            for (seed in SAMPLE_SEEDS) {
                val config =
                    MapGenerationConfig(width = 20, height = 20, seed = seed, playerCount = 2)
                val generated = generator.generate(config, fullRuleset)

                for (start in generated.startPositions) {
                    val radiationInSafeZone = generated.map.tiles.filter { tile ->
                        tile.position.distanceTo(start) <= EntropyMapGenerator.SAFE_ZONE_RADIUS &&
                                tile.definition.id.value == "radiation_zone"
                    }

                    assertTrue(
                        radiationInSafeZone.isEmpty(),
                        "Wykryto radiację w strefie bezpiecznej wokół $start (seed=$seed).",
                    )
                }
            }
        }

        @Test
        fun `given medium or large map then every player has all required resource biomes within radius 3`() {
            val sizes = listOf(14 to 10, 20 to 20, 30 to 30)

            for ((width, height) in sizes) {
                for (seed in SAMPLE_SEEDS) {
                    val config = MapGenerationConfig(width, height, seed, playerCount = 2)
                    val generated = generator.generate(config, fullRuleset)

                    for (start in generated.startPositions) {
                        val ringBiomeIds = generated.map.tiles
                            .filter { it.position.distanceTo(start) in 1..EntropyMapGenerator.SAFE_ZONE_RADIUS }
                            .mapTo(HashSet()) { it.definition.id.value }

                        for (requiredId in EntropyMapGenerator.REQUIRED_START_BIOME_IDS) {
                            assertTrue(
                                requiredId in ringBiomeIds,
                                "Brak biomu '$requiredId' wokół startu $start (mapa ${width}x${height}, seed=$seed).",
                            )
                        }
                    }
                }
            }
        }

        @Test
        fun `given multiple players on large map then starts remain separated and safe`() {
            val config = MapGenerationConfig(width = 30, height = 30, seed = 2077L, playerCount = 4)
            val generated = generator.generate(config, fullRuleset)

            assertEquals(4, generated.startPositions.size)
            assertEquals(4, generated.startPositions.toSet().size)

            // Dla 4 graczy na mapie 30x30 Farthest-Point Sampling powinien utrzymać wyraźny odstęp między stolicami.
            for (i in generated.startPositions.indices) {
                for (j in i + 1 until generated.startPositions.size) {
                    val distance =
                        generated.startPositions[i].distanceTo(generated.startPositions[j])
                    assertTrue(
                        distance >= 6,
                        "Starty $i i $j leżą zbyt blisko siebie (dystans=$distance).",
                    )
                }
            }
        }

        @Test
        fun `given medium map then radiation zone spawns in reasonable ratio`() {
            for (seed in SAMPLE_SEEDS) {
                val config =
                    MapGenerationConfig(width = 20, height = 20, seed = seed, playerCount = 2)
                val generated = generator.generate(config, fullRuleset)
                val radiationCount = generated.map.tiles.count {
                    it.definition.id.value == EntropyMapGenerator.RADIATION_ZONE_ID
                }

                assertTrue(
                    radiationCount in 4..60,
                    "Nieoczekiwana liczba pól radiacji dla seed=$seed: $radiationCount.",
                )
            }
        }
    }

    @Nested
    @DisplayName("Edge cases and custom rulesets")
    inner class EdgeCases {

        @Test
        fun `given ruleset without passable terrain then throw IllegalArgumentException`() {
            val waterOnly = TerrainRuleset(listOf(terrain("water", passable = false)))

            assertThrows<IllegalArgumentException> {
                generator.generate(MapGenerationConfig(10, 10, 1L), waterOnly)
            }
        }

        @Test
        fun `given ruleset without water then all tiles are passable`() {
            val landOnly = TerrainRuleset(
                listOf(
                    terrain("desert", passable = true),
                    terrain("scrapyard", passable = true),
                )
            )
            val config = MapGenerationConfig(width = 10, height = 10, seed = 123L, playerCount = 2)

            val generated = generator.generate(config, landOnly)

            assertAll(
                { assertTrue(generated.map.tiles.all { it.definition.passable }) },
                { assertEquals(2, generated.startPositions.size) },
            )
        }

        @Test
        fun `given single land terrain in ruleset then fill entire map with it`() {
            val desertOnly = TerrainRuleset(listOf(terrain("desert", passable = true)))
            val config = MapGenerationConfig(width = 8, height = 8, seed = 5L, playerCount = 2)

            val generated = generator.generate(config, desertOnly)

            assertTrue(generated.map.tiles.all { it.definition.id.value == "desert" })
            assertEquals(2, generated.startPositions.size)
        }

        @Test
        fun `given tiny map then generation completes without exceptions`() {
            val config = MapGenerationConfig(width = 3, height = 3, seed = 42L, playerCount = 2)

            val generated = generator.generate(config, fullRuleset)

            assertEquals(9, generated.map.tiles.count())
            assertTrue(generated.startPositions.isNotEmpty())
            assertTrue(generated.startPositions.all { generated.map.tiles[it].definition.passable })
        }
    }

    @Nested
    @DisplayName("PerlinNoise")
    inner class PerlinNoiseTests {

        @Test
        fun `given same seed then noise2D and fractalBrownianMotion are deterministic`() {
            val first = PerlinNoise(seed = 2077L)
            val second = PerlinNoise(seed = 2077L)

            for (x in -5..5) {
                for (y in -5..5) {
                    val sx = x * 0.37
                    val sy = y * 0.41
                    assertEquals(first.noise2D(sx, sy), second.noise2D(sx, sy))
                    assertEquals(
                        first.fractalBrownianMotion(sx, sy),
                        second.fractalBrownianMotion(sx, sy),
                    )
                }
            }
        }

        @Test
        fun `given sampled coordinates then noise2D and fractalBrownianMotion stay within normalized bounds`() {
            val noise = PerlinNoise(seed = 77L)

            for (x in -20..20) {
                for (y in -20..20) {
                    val raw = noise.noise2D(x * 0.23, y * 0.29)
                    val fractal = noise.fractalBrownianMotion(x * 0.23, y * 0.29)

                    assertTrue(
                        raw.isFinite() && raw in -1.0..1.0,
                        "Wartość noise2D poza [-1, 1]: $raw"
                    )
                    assertTrue(
                        fractal.isFinite() && fractal in -1.0..1.0,
                        "Wartość fractalBrownianMotion poza [-1, 1]: $fractal",
                    )
                }
            }
        }
    }

    /** Tworzy minimalną definicję terenu na potrzeby testów generatora. */
    private fun terrain(id: String, passable: Boolean) = TerrainDefinition(
        id = TerrainDefinitionId(id),
        displayName = id,
        passable = passable,
        movementCost = 1,
        production = TerrainProduction.Fixed(Resources()),
    )

    /** Zwraca zbiór wszystkich przechodnich współrzędnych mapy. */
    private fun passableHexes(map: TerrainMap): Set<Hexagon> =
        map.tiles.filter { it.definition.passable }
            .mapTo(HashSet()) { it.position }

    /**
     * Przeszukuje wszerz (BFS) wszystkie przechodnie pola osiągalne z punktu [start].
     * Służy do weryfikacji, że mapa nie zawiera odciętych wysp.
     */
    private fun bfsReachable(start: Hexagon, allowed: Set<Hexagon>): Set<Hexagon> {
        val visited = HashSet<Hexagon>(allowed.size)
        val queue = ArrayDeque<Hexagon>()
        visited += start
        queue.addLast(start)

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            for (neighbor in current.neighbors()) {
                if (neighbor in allowed && visited.add(neighbor)) {
                    queue.addLast(neighbor)
                }
            }
        }
        return visited
    }
}
