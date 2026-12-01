package com.Labs2077.civgame.client.rendering

import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.utils.Disposable

/**
 * Shader mapujący tekstury terenu w przestrzeni świata (World-Space UVs).
 *
 * W standardowym podejściu współrzędne UV są oparte na lokalnych
 * współrzędnych kafelka. Oznacza to, że wzór tekstury zaczyna się
 * od nowa na każdym kafelku.
 *
 * Tutaj współrzędne UV zależą od pozycji kafelka w świecie gry.
 * Dzięki temu wzór tekstury może płynnie przechodzić między
 * sąsiednimi kafelkami.
 */
class TerrainShader : Disposable {

    /** Program shadera odpowiedzialny za przetwarzanie tekstur na GPU. */
    val program: ShaderProgram

    init {
        ShaderProgram.pedantic = false
        program = ShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER)

        check(program.isCompiled) {
            "Błąd kompilacji TerrainShader:\n${program.log}"
        }
    }

    /**
     * Ustawia granice regionu atlasu tekstur oraz rozmiar pojedynczego
     * powtórzenia wzoru w jednostkach świata.
     */
    fun setRegion(
        region: TextureRegion,
        patternWorldWidth: Float,
        patternWorldHeight: Float
    ) {
        program.setUniformf(
            "u_uvBounds",
            region.u,
            region.v,
            region.u2,
            region.v2
        )
        program.setUniformf(
            "u_patternScale",
            patternWorldWidth,
            patternWorldHeight
        )
    }

    override fun dispose() {
        program.dispose()
    }

    private companion object {

        /**
         * Vertex shader otrzymuje dane wierzchołków geometrii i wykonuje
         * obliczenia. Może przekształcać ich pozycje oraz wyznaczać
         * współrzędne tekstury.
         */
        const val VERTEX_SHADER = """
            attribute vec4 a_position;
            attribute vec4 a_color;
            attribute vec2 a_texCoord0;

            // Uniformy to parametry przekazywane z poziomu Kotlina.
            // Ich wartosc jest stala dla wszystkich wierzcholkow
            // w ramach pojedynczego wywolania rysowania.
            uniform mat4 u_projTrans;
            uniform vec2 u_patternScale;

            // Zmienne varying przekazuja dane z vertex shadera
            // do fragment shadera. Ich wartosci sa interpolowane
            // pomiedzy wierzcholkami.
            varying vec4 v_color;
            varying vec2 v_worldUv;

            void main() {
                v_color = a_color;

                // Minus przy Y zachowuje orientacje tekstury.
                // Wspolrzedne w przestrzeni swiata sprawiaja,
                // ze wzor tekstury przechodzi miedzy sasiednimi kafelkami.
                v_worldUv = vec2(
                    a_position.x / u_patternScale.x,
                    -a_position.y / u_patternScale.y
                );

                // Przeksztalcenie pozycji wierzcholka do przestrzeni clip.
                gl_Position = u_projTrans * a_position;
            }
        """

        /**
         * Fragment shader oblicza końcowy kolor każdego fragmentu
         * na podstawie tekstury i wartości otrzymanych z vertex shadera.
         */
        const val FRAGMENT_SHADER = """
            #ifdef GL_ES
            precision mediump float;
            #endif

            uniform sampler2D u_texture;

            // Granice regionu atlasu:
            // x = uMin, y = vMin, z = uMax, w = vMax
            uniform vec4 u_uvBounds;

            // Wartosc otrzymana z vertex shadera.
            varying vec4 v_color;
            varying vec2 v_worldUv;

            void main() {
                // fract() zwraca czesc ulamkowa, dzieki czemu
                // wzor tekstury moze sie powtarzac.
                // min() zapobiega probkowaniu dokladnie na gornej granicy.
                vec2 tiledUv = min(fract(v_worldUv), vec2(0.99999));

                // Interpolacja liniowa pomiedzy granicami regionu atlasu.
                vec2 atlasUv = mix(
                    u_uvBounds.xy,
                    u_uvBounds.zw,
                    tiledUv
                );

                // Pobranie koloru tekstury i przemnozenie go przez kolor wierzcholka.
                gl_FragColor = v_color * texture2D(u_texture, atlasUv);
            }
        """
    }
}
