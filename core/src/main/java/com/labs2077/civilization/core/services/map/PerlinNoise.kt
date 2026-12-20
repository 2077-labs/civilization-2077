package com.labs2077.civilization.core.services.map

import kotlin.math.floor
import kotlin.random.Random

/**
 * Deterministyczny generator dwuwymiarowego szumu Perlin Noise.
 *
 * Wykorzystywany w [EntropyMapGenerator] do wyznaczania spójnych, organicznych zbiorników wodnych.
 *
 * Implementacja oparta na opracowaniu:
 * https://rtouti.github.io/graphics/perlin-noise-algorithm
 *
 * @param seed ziarno inicjalizujące deterministyczną tablicę permutacji.
 */
internal class PerlinNoise(seed: Long) {

    /**
     * Prosty wektor 2D. Służy do reprezentowania wektorów odległości od rogów komórki oraz stałych wektorów gradientu.
     */
    private class Vector2(val x: Double, val y: Double) {
        /** Iloczyn skalarny dwóch wektorów: im bardziej zgodne kierunki, tym większa wartość. */
        fun dot(other: Vector2): Double = x * other.x + y * other.y
    }

    /**
     * Podwojona tablica permutacji liczb 0..255 (łącznie 512 elementów).
     *
     * Powtórzenie pierwszej połowy pozwala bezpiecznie odwoływać się do indeksów
     * postaci `permutation[permutation[gridX + 1] + gridY + 1]` (zakres 0..511) bez zawijania modulo.
     */
    private val permutation: IntArray = makePermutation(Random(seed))

    /**
     * Zwraca wartość szumu Perlin Noise 2D dla współrzędnych ([x], [y]) w zakresie `[-1.0, 1.0]`.
     */
    fun noise2D(x: Double, y: Double): Double {
        // Współrzędne komórki siatki zawinięte do 0..255.
        // Operacja bitowa `and 255` działa poprawnie również dla współrzędnych ujemnych.
        val gridX = floor(x).toInt() and 255
        val gridY = floor(y).toInt() and 255

        // Części ułamkowe określające położenie punktu wewnątrz kwadratu jednostkowego [0.0, 1.0).
        val xf = x - floor(x)
        val yf = y - floor(y)

        // Wektory skierowane od czterech narożników kwadratu do badanego punktu (xf, yf).
        val topRight = Vector2(xf - 1.0, yf - 1.0)
        val topLeft = Vector2(xf, yf - 1.0)
        val bottomRight = Vector2(xf - 1.0, yf)
        val bottomLeft = Vector2(xf, yf)

        // Pseudolosowe wartości z tablicy permutacji przypisane każdemu z czterech rogów. Te formuły
        // zapewniają, że dla wspólnych rogów sąsiednich komórek zawsze otrzymamy tę samą wartość.
        val valueTopRight = permutation[permutation[gridX + 1] + gridY + 1]
        val valueTopLeft = permutation[permutation[gridX] + gridY + 1]
        val valueBottomRight = permutation[permutation[gridX + 1] + gridY]
        val valueBottomLeft = permutation[permutation[gridX] + gridY]

        // Iloczyny skalarne wektorów odległości z przypisanymi do rogów wektorami gradientu.
        // Wynik ten jest dodatni, jeśli gradient jest skierowany w stronę badanego punktu, a ujemny w przeciwną stronę.
        val dotTopRight = topRight.dot(getConstantVector(valueTopRight))
        val dotTopLeft = topLeft.dot(getConstantVector(valueTopLeft))
        val dotBottomRight = bottomRight.dot(getConstantVector(valueBottomRight))
        val dotBottomLeft = bottomLeft.dot(getConstantVector(valueBottomLeft))

        // Wygładzenie współrzędnych (u, v), aby zniwelować gwałtowne przejścia blisko krawędzi komórki (0 i 1).
        val u = fade(xf)
        val v = fade(yf)

        // Interpolacja dwuliniowa: najpierw w pionie (lewa i prawa krawędź po v), potem w poziomie (po u).
        return lerp(
            u,
            lerp(v, dotBottomLeft, dotTopLeft),
            lerp(v, dotBottomRight, dotTopRight),
        )
    }

    /**
     * Nakłada [numOctaves] warstw szumu o rosnącej częstotliwości i malejącej amplitudzie
     * (fBm - Fractal Brownian Motion), aby nadać liniom brzegowym naturalne detale.
     *
     * Wynik jest dzielony przez sumę amplitud (`maxAmplitude`), dzięki czemu zawsze pozostaje
     * znormalizowany w przedziale `[-1.0, 1.0]`.
     *
     * @param x współrzędna pozioma próbkowania.
     * @param y współrzędna pionowa próbkowania.
     * @param numOctaves liczba nakładanych oktaw szumu.
     * @param initialFrequency początkowa częstotliwość pierwszej oktawy (domyślnie 1.0).
     */
    fun fractalBrownianMotion(
        x: Double,
        y: Double,
        numOctaves: Int = 3,
        initialFrequency: Double = 1.0,
    ): Double {
        var result = 0.0
        var amplitude = 1.0
        var frequency = initialFrequency
        var maxAmplitude = 0.0

        for (octave in 0 until numOctaves) {
            val n = amplitude * noise2D(x * frequency, y * frequency)
            result += n
            maxAmplitude += amplitude

            // Każda kolejna oktawa ma o połowe mniejszy wpływ na wysokość, więc detale nie niszczą kształtu kontynentu.
            amplitude *= 0.5
            // Każda kolejna oktawa zagęszcza siatkę dwukrotnie, dodając drobniejsze poszparania linii brzegowej.
            frequency *= 2.0
        }

        return result / maxAmplitude
    }

    /**
     * Buduje i deterministycznie tasuje tablicę permutacji 0..255, a następnie ją podwaja.
     */
    private fun makePermutation(rng: Random): IntArray {
        val base = IntArray(256) { it }.apply { shuffle(rng) }
        return IntArray(512) { i -> base[i and 255] }
    }

    /**
     * Mapuje wartość [v] z tablicy permutacji na jeden z 4 stałych wektorów przekątnych.
     * Wykorzystuje dwa najmłodsze bity (`v and 3`, odpowiednik `v % 4`).
     */
    private fun getConstantVector(v: Int): Vector2 {
        val h = v and 3
        return when (h) {
            0 -> Vector2(1.0, 1.0)
            1 -> Vector2(-1.0, 1.0)
            2 -> Vector2(-1.0, -1.0)
            else -> Vector2(1.0, -1.0)
        }
    }

    /**
     * Funkcja wygładzająca (wielomian Kena Perlina): `6t^5 - 15t^4 + 10t^3`.
     */
    private fun fade(t: Double): Double = ((6.0 * t - 15.0) * t + 10.0) * t * t * t

    /**
     * Interpolacja liniowa między [a1] (dla `t = 0`) a [a2] (dla `t = 1`).
     */
    private fun lerp(t: Double, a1: Double, a2: Double): Double = a1 + t * (a2 - a1)
}
