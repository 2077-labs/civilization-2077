package com.labs2077.civilization.core.projection.layers

import com.labs2077.civilization.core.models.Hexagon
import com.labs2077.civilization.core.models.HexagonGrid
import com.labs2077.civilization.core.projection.WorldLayer
import com.labs2077.civilization.core.projection.projection.WorldTileProjection
import com.labs2077.civilization.core.projection.views.WorldTileView

/**
 * Tworzy obraz wszystkich wchodzących w nią warstw.
 */
class CompositeWorldLayer(
    /**
     * Lista warstw tworzących stos o malejącym stopniu ważności.
     *
     * W trakcie aktualizacji wynikowego widoku [view], kafelki wybierane
     * są zgodnie z kolejnością warstw. Oznacza to, że na danej pozycji pojawi
     * się kafelek z warstwy o najniższym niepustym indeksie.
     */
    private vararg val layers: WorldLayer<WorldTileView>,
) : WorldLayer<WorldTileView> {

    override var view: HexagonGrid<out WorldTileView?> = layers.flattened()
        private set

    override fun update(projection: HexagonGrid<WorldTileProjection>, visibility: Set<Hexagon>) {
        layers.forEach {
            it.update(projection, visibility)
        }
        view = layers.flattened()
    }

    /**
     * Tworzy spłaszczony obraz warstw świata.
     *
     * Kafelek dla danej współrzędnej wybierany jest na podstawie pierwszej niepustej
     * wartości, sprawdzanej zgodnie z kolejnością warstw.
     *
     * Brakujące kafelki uzupełniane są wartością `null`.
     */
    private fun Array<out WorldLayer<WorldTileView>>.flattened(): HexagonGrid<WorldTileView?> {
        require(layers.isNotEmpty()) {
            "Musi istnieć co najmniej jedna warstwa."
        }

        val base = last().view

        val tiles = List(base.width * base.height) { index ->
            firstNotNullOfOrNull { it.view[index] }
        }
        return HexagonGrid(base.width, base.height, tiles)
    }
}
