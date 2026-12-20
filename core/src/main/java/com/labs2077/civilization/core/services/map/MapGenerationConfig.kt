package com.labs2077.civilization.core.services.map

import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.TerrainMap
import com.labs2077.civilization.core.models.TerrainRuleset

/**
 * Parametry tworzenia nowej mapy (docelowo przekazywane z menu nowej gry).
 *
 * @property width szerokość mapy w kolumnach (musi być dodatnia).
 * @property height wysokość mapy w wierszach (musi być dodatnia).
 * @property seed ziarno generatora losowego.
 * @property playerCount liczba graczy.
 */
data class MapGenerationConfig(
    val width: Int,
    val height: Int,
    val seed: Long,
    val playerCount: Int = 2
) {
    init {
        require(width > 0) { "Szerokość mapy musi być dodatnia: $width." }
        require(height > 0) { "Wysokość mapy musi być dodatnia: $height." }
        require(playerCount > 0) { "Liczba graczy musi być dodatnia: $playerCount." }
    }
}

/**
 * Wynik zaawansowanego generowania mapy łączący siatkę terenu z pozycjami startowymi graczy.
 *
 * @property map wygenerowana mapa terenu
 * @property startPositions współrzędne startowe rozstawione z zachowaniem balansu
 */
data class GeneratedMap(
    val map: TerrainMap,
    val startPositions: List<Hexagon>
)

/**
 * Interfejs generatora mapy. Umożliwia pozyskanie mapy w postaci heksagonalnej siatki kafelków
 * terenu na podstawie konfiguracji i zestawu reguł terenów.
 */
fun interface MapGenerator {
    fun generate(config: MapGenerationConfig, terrains: TerrainRuleset): GeneratedMap
}
