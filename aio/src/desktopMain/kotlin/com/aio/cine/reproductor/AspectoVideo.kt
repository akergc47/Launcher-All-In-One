package com.aio.cine.reproductor

import kotlin.math.abs

/**
 * Cómo llena la pantalla el video. [indice]: con el que se lo dice la página del reproductor (ajustes.js › Aspectos, en
 * este mismo orden). [forma]: la proporción que se le impone al cuadro, si la hay.
 */
enum class AspectoVideo(val id: String, val nombre: String, val forma: Double? = null) {
    Automatica("ajustar", "Automática (original)"),
    Rellenar("recortar", "Rellenar"),
    Zoom("zoom", "Zoom"),
    Estirar("estirar", "Estirar"),
    A16x9("16:9", "16:9", 16.0 / 9),
    A4x3("4:3", "4:3", 4.0 / 3),
    A21x9("21:9", "21:9", 21.0 / 9),
    QuitarFranjas("auto", "Quitar franjas negras"),
    ;

    val indice: Int get() = ordinal

    /** ¿Conviene buscar las franjas negras que vienen dibujadas en el video? (sin quitarlas, Rellenar las deja a la vista). */
    val buscaFranjas: Boolean get() = this == Rellenar || this == QuitarFranjas

    /**
     * Las propiedades de mpv que lo hacen, todas y siempre: así ninguna de la opción anterior se queda puesta. En la
     * ventanita ([enVentanita]) el video va entero, porque la ventana ya tiene su forma.
     */
    fun propiedades(enVentanita: Boolean = false): Map<String, String> {
        val a = if (enVentanita) Automatica else this
        return linkedMapOf(
            "video-unscaled" to "no",
            "keepaspect" to if (a == Estirar) "no" else "yes",
            // -1: la del archivo
            "video-aspect-override" to (a.forma?.let { String.format(java.util.Locale.ROOT, "%.6f", it) } ?: "-1"),
            "panscan" to if (a == Rellenar) "1.0" else "0.0",
            // en potencias de dos: 0.2 acerca un 15 %
            "video-zoom" to if (a == Zoom) "0.2" else "0",
        )
    }

    /**
     * Lo que se le dice al usuario al elegirlo. [video] y [pantalla] son las proporciones (ancho entre alto) del cuadro
     * original y del área donde se ve; null si no se saben. Con un video de la misma forma que la pantalla, varias
     * opciones no pueden cambiar nada, y es mejor decirlo que parecer que no funcionan.
     */
    fun aviso(video: Double?, pantalla: Double?): String {
        val base = "Relación de aspecto: $nombre"
        if (video == null || pantalla == null || video <= 0 || pantalla <= 0) return base
        fun iguales(a: Double, b: Double) = abs(a / b - 1) < 0.01
        return when {
            (this == Rellenar || this == Estirar) && iguales(video, pantalla) -> "$base · este video ya llena la pantalla"
            forma != null && iguales(video, forma) -> "$base · es la forma original de este video"
            else -> base
        }
    }

    companion object {
        fun de(i: Int): AspectoVideo = entries.getOrElse(i) { Automatica }
        fun de(id: String?): AspectoVideo? = entries.firstOrNull { it.id == id }
    }
}
