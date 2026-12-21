package com.aio.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.aio.entrada.CombinacionMenuRapido
import com.aio.entrada.FamiliaControl

/**
 * Los nombres de los botones según el control: las pistas y las pantallas escriben los botones de Xbox (A, B, X, Y, LB,
 * RB, LT, RT, Vista, Menú, Guía) y aquí se cambian por los de PlayStation (✕ ○ □ △, L1, R1, L2, R2, Crear, Opciones, PS) o
 * de Nintendo (B A Y X por la posición, L, R, ZL, ZR, −, +, Inicio). Xbox queda igual: así las capturas de revisión no cambian.
 */
object GlifosBotones {
    /** El control que se está usando (AppAio lo pone según Configuración › Controles y atajos › Control y botones). */
    val Local = staticCompositionLocalOf { FamiliaControl.Xbox }

    /** Cómo se abre el menú rápido con el control (Configuración › Juegos › Menú rápido): lo que nombran las pistas «Vista + Menú». */
    val Combinacion = staticCompositionLocalOf { CombinacionMenuRapido.VistaMenu }

    private val playStation = mapOf(
        "A" to "✕", "B" to "○", "X" to "□", "Y" to "△", "LB" to "L1", "RB" to "R1", "LT" to "L2", "RT" to "R2",
        "Vista" to "Crear", "View" to "Crear", "Menú" to "Opciones", "Guía" to "PS",
        // los clics de las palanchas se llaman igual en Xbox y en PlayStation
        "L3" to "L3", "R3" to "R3",
    )

    // la posición manda: la B de Nintendo está donde la A de Xbox
    private val nintendo = mapOf(
        "A" to "B", "B" to "A", "X" to "Y", "Y" to "X", "LB" to "L", "RB" to "R", "LT" to "ZL", "RT" to "ZR",
        "Vista" to "−", "View" to "−", "Menú" to "+", "Guía" to "Inicio",
        // Nintendo no los llama L3 y R3: son el clic de la palanca izquierda y de la derecha
        "L3" to "Palanca I", "R3" to "Palanca D",
    )

    private val combos = mapOf(
        FamiliaControl.PlayStation to ("Crear + Opciones"),
        FamiliaControl.Nintendo to ("− y +"),
    )

    private val palabra = Regex("(?<![\\p{L}\\p{N}])(A|B|X|Y|LB|RB|LT|RT|L3|R3|Vista|View|Menú|Guía)(?![\\p{L}\\p{N}])")
    private val soloDobles = Regex("(?<![\\p{L}\\p{N}])(LB|RB|LT|RT|L3|R3)(?![\\p{L}\\p{N}])")

    private fun mapa(f: FamiliaControl) = when (f) {
        FamiliaControl.Xbox -> null
        FamiliaControl.PlayStation -> playStation
        FamiliaControl.Nintendo -> nintendo
    }

    /** El nombre de la combinación [c] que abre el menú rápido con los botones de la marca [f] («Crear + Opciones», «Mantener −»). */
    fun combinacion(c: CombinacionMenuRapido, f: FamiliaControl): String {
        if (c == CombinacionMenuRapido.VistaMenu) return combos[f] ?: c.texto
        val m = mapa(f) ?: return c.texto
        return palabra.replace(c.texto) { m[it.value] ?: it.value }
    }

    /**
     * Lo que lleva escrito un botón de una pista («A», «Vista + Menú», «LB · RB», «Mantener A»). «Vista + Menú» es la
     * pista del menú rápido: dice la combinación [c] que esté elegida.
     */
    fun etiqueta(t: String, f: FamiliaControl, c: CombinacionMenuRapido = CombinacionMenuRapido.VistaMenu): String {
        if (t == "Vista + Menú" || t == "View + Menú") return combinacion(c, f)
        val m = mapa(f) ?: return t
        return palabra.replace(t) { m[it.value] ?: it.value }
    }

    /**
     * Un texto con botones dentro («/ RT Pestañas de Cine»): solo se cambian los que tienen dos letras, no la A, B, X o Y de
     * una frase; «Vista + Menú» dentro de la frase dice la combinación elegida.
     */
    fun texto(t: String, f: FamiliaControl, c: CombinacionMenuRapido = CombinacionMenuRapido.VistaMenu): String {
        val con = if ("Vista + Menú" in t) t.replace("Vista + Menú", combinacion(c, f)) else t
        val m = mapa(f) ?: return con
        return soloDobles.replace(con) { m[it.value] ?: it.value }
    }
}
