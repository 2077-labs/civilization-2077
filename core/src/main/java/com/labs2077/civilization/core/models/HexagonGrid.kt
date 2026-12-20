package com.labs2077.civilization.core.models

import com.labs2077.civilization.core.models.HexagonGrid.Companion.coordinate

/**
 * Reprezentuje jednolitą mapę heksagonów na planie prostokąta o zadanym rozmiarze.
 */
open class HexagonGrid<Cell>(val width: Int, val height: Int, tiles: List<Cell>) : Iterable<Cell> {

    init {
        require(width > 0) { "Szerokość mapy musi być dodatnia." }
        require(height > 0) { "Wysokość mapy musi być dodatnia." }
        require(tiles.size == width * height) { "Ilość kafelków musi być równa iloczynowi szerokości i wysokości." }
    }

    protected val tiles: MutableList<Cell> = tiles.toMutableList()

    /**
     * Pobiera wartość komórki na wskazanych współrzędnych.
     */
    operator fun get(at: Hexagon): Cell {
        return tiles[at.toIndex()]
    }

    /**
     * Pobiera wartość komórki na podstawie jej indeksu.
     */
    operator fun get(at: Int): Cell {
        if (at !in tiles.indices) {
            throw IndexOutOfBoundsException("Indeks $at znajduje się poza obszarem mapy.")
        }
        return tiles[at]
    }

    /**
     * Sprawdza, czy mapa zawiera komórkę na wskazanych współrzędnych.
     */
    operator fun contains(coordinate: Hexagon): Boolean = when {
        coordinate.r !in 0..<height -> false
        coordinate.column !in 0..<width -> false
        else -> true
    }

    /**
     * Konwertuje współrzędne komórki na indeks kolumny.
     */
    protected val Hexagon.column: Int
        get() = q + r / 2

    /**
     * Konwertuje współrzędne komórki na indeks w jednowymiarowej tablicy komórek.
     */
    protected fun Hexagon.toIndex(): Int {
        if (!this@HexagonGrid.contains(this)) {
            throw IndexOutOfBoundsException("Współrzędna $this znajduje się poza obszarem mapy.")
        }
        return r * width + column
    }

    /**
     * Zwraca iterator przechodzący przez wszystkie komórki.
     */
    override fun iterator(): Iterator<Cell> {
        return tiles.iterator()
    }

    /**
     * Zwraca iterator, który do wartości komórki dołącza jej współrzędne.
     */
    fun withCoordinate(): CoordinateIterator {
        return CoordinateIterator()
    }

    /**
     * Iterator, który do wartości komórki dołącza jej współrzędne.
     */
    inner class CoordinateIterator : Iterator<Pair<Hexagon, Cell>> {
        private var index = -1

        override fun next(): Pair<Hexagon, Cell> {
            if (!hasNext()) {
                throw NoSuchElementException("Nie ma już więcej elementów mapy.")
            }

            index += 1

            val coordinate = index.toHexagon(width, height)
            val tile: Cell = tiles[index]

            return coordinate to tile
        }

        override fun hasNext(): Boolean {
            return (index + 1) in tiles.indices
        }
    }

    /**
     * Zwraca współrzędne heksagonu dla podanej kolumny i wiersza w obrębie siatki.
     */
    fun coordinateAt(column: Int, row: Int): Hexagon {
        require(column in 0..<width && row in 0..<height) {
            "Współrzędne ($column, $row) znajdują się poza obszarem mapy ${width}x${height}."
        }
        return coordinate(column, row)
    }

    companion object {
        /**
         * Konwertuje współrzędne prostokątne (kolumna, wiersz) na współrzędne osiowe heksagonu.
         */
        fun coordinate(column: Int, row: Int): Hexagon {
            val q = column - row / 2
            return Hexagon(q, row)
        }

        fun <Cell> create(width: Int, height: Int, init: (Hexagon) -> Cell): HexagonGrid<Cell> {
            val tiles = List(width * height) {
                init(it.toHexagon(width, height))
            }
            return HexagonGrid(width, height, tiles)
        }
    }

    fun toHexagonGrid(): HexagonGrid<Cell> {
        return HexagonGrid(width, height, tiles)
    }

    fun toMutableHexagonGrid(): MutableHexagonGrid<Cell> {
        return MutableHexagonGrid(width, height, tiles)
    }
}

fun <Cell> emptyHexagonGrid(width: Int, height: Int): HexagonGrid<Cell?> {
    return HexagonGrid.create(width, height) { null }
}

class MutableHexagonGrid<Cell>(width: Int, height: Int, tiles: List<Cell>) :
    HexagonGrid<Cell>(width, height, tiles) {

    /**
     * Ustawia wartość komórki na wskazanych współrzędnych.
     */
    operator fun set(at: Hexagon, value: Cell) {
        tiles[at.toIndex()] = value
    }

    companion object {
        fun <Cell> create(
            width: Int, height: Int, init: (Hexagon) -> Cell,
        ): MutableHexagonGrid<Cell> {
            val tiles = List(width * height) {
                init(it.toHexagon(width, height))
            }
            return MutableHexagonGrid(width, height, tiles)
        }
    }
}

fun <Cell> emptyMutableHexagonGrid(width: Int, height: Int): MutableHexagonGrid<Cell?> {
    return MutableHexagonGrid.create(width, height) { null }
}

/**
 * Konwertuje indeks w tablicy jednowymiarowej na współrzędne komórki.
 */
private fun Int.toHexagon(width: Int, height: Int): Hexagon {
    if (this !in 0 until width * height) {
        throw IndexOutOfBoundsException("Indeks $this znajduje się poza obszarem mapy.")
    }
    return coordinate(this % width, this / width)
}
