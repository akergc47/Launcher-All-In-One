package com.aio.cine.reproductor

import java.awt.image.BufferedImage
import kotlin.math.max
import kotlin.math.min

/** Los filtros de sonido de mpv (`af`) del reproductor de Cine: reducir los sonidos fuertes, realzar el diálogo y amplificar. */
object FiltrosSonido {
    /** El valor de `af`; vacío si no hay nada encendido. */
    fun cadena(suave: Boolean, dialogo: Int, ganancia: Int): String = buildList {
        // las voces están entre 1 y 4 kHz: se suben un poco y se bajan los graves, que son los que las tapan
        when (dialogo) {
            1 -> add("equalizer=f=160:t=h:w=200:g=-3"); 2 -> add("equalizer=f=160:t=h:w=200:g=-6")
        }
        when (dialogo) {
            1 -> add("equalizer=f=2400:t=h:w=2600:g=4"); 2 -> add("equalizer=f=2400:t=h:w=2600:g=7")
        }
        // lo fuerte se baja a la cuarta parte y lo bajo sube con la ganancia de salida
        if (suave) add("acompressor=threshold=0.09:ratio=4:attack=5:release=250:makeup=2")
        if (ganancia > 0) add("volume=${ganancia.coerceAtMost(DatosReproductor.GananciaMaxima)}dB")
        // con cualquiera de ellos, lo que se pase del máximo no truena
        if (isNotEmpty()) add("alimiter=limit=0.97")
    }.takeIf { it.isNotEmpty() }?.joinToString(",", "lavfi=[", "]").orEmpty()
}

/** La parte del cuadro que tiene imagen, sin las franjas negras que vienen dibujadas en el video. */
data class Recorte(val ancho: Int, val alto: Int, val x: Int, val y: Int) {
    /** Como lo quiere `video-crop` de mpv. */
    val mpv: String get() = "${ancho}x$alto+$x+$y"
}

/**
 * «Recorte automático»: busca las franjas negras dibujadas en el propio video comparando varios cuadros de momentos
 * distintos. Se queda con lo que ocupa la imagen en cualquiera de ellos: una escena oscura no hace que se corte de más.
 */
object RecorteAutomatico {
    /** Más claro que esto (0 a 255) ya es imagen: el negro de un video con ruido no llega. */
    private const val Negro = 24

    /** Los bordes con imagen de un cuadro (0 a 1): izquierda, arriba, derecha, abajo; null si está todo negro. */
    fun bordes(img: BufferedImage): DoubleArray? {
        val w = img.width
        val h = img.height
        if (w < 16 || h < 16) return null
        fun claro(x: Int, y: Int): Boolean { val c = img.getRGB(x, y); return max(max((c shr 16) and 255, (c shr 8) and 255), c and 255) > Negro }
        // una línea tiene imagen si al menos 1 de cada 100 puntos lo es (un punto suelto es ruido)
        fun fila(y: Int): Boolean { var n = 0; for (x in 0 until w) if (claro(x, y)) n++; return n * 100 >= w }
        fun columna(x: Int): Boolean { var n = 0; for (y in 0 until h) if (claro(x, y)) n++; return n * 100 >= h }
        val arriba = (0 until h).firstOrNull(::fila) ?: return null
        val abajo = (h - 1 downTo 0).first(::fila)
        val izquierda = (0 until w).firstOrNull(::columna) ?: return null
        val derecha = (w - 1 downTo 0).first(::columna)
        return doubleArrayOf(izquierda / w.toDouble(), arriba / h.toDouble(), (derecha + 1) / w.toDouble(), (abajo + 1) / h.toDouble())
    }

    /**
     * El recorte para un video de [ancho] × [alto]; null si no tiene franjas (menos de 1.5 % por lado) o si lo que queda
     * sería muy poco (algo salió mal: mejor no recortar).
     */
    fun calcular(cuadros: List<BufferedImage>, ancho: Int, alto: Int): Recorte? {
        val b = cuadros.mapNotNull(::bordes)
        // con menos de dos cuadros con imagen no se sabe
        if (b.size < 2 || ancho <= 0 || alto <= 0) return null
        var izq = b.minOf { it[0] }; var arr = b.minOf { it[1] }; var der = b.maxOf { it[2] }; var aba = b.maxOf { it[3] }
        // las franjas van iguales de los dos lados
        val dx = min(izq, 1 - der); val dy = min(arr, 1 - aba)
        izq = if (dx < 0.015) 0.0 else dx; der = 1 - izq
        arr = if (dy < 0.015) 0.0 else dy; aba = 1 - arr
        if (izq == 0.0 && arr == 0.0) return null
        if (der - izq < 0.5 || aba - arr < 0.5) return null
        fun par(v: Double) = (v.toInt() / 2) * 2
        // un punto de la miniatura más hacia adentro: su borde es borroso
        val punto = max(2.0, ancho / cuadros.first().width.toDouble())
        val x = par(izq * ancho + if (izq > 0) punto else 0.0)
        val y = par(arr * alto + if (arr > 0) punto else 0.0)
        return Recorte(ancho - 2 * x, alto - 2 * y, x, y)
    }
}

/** Qué frecuencia del monitor le queda a un video (la menor que sea múltiplo de sus cuadros por segundo). */
object FrecuenciaParaVideo {
    /**
     * [disponibles]: las que admite el monitor con su resolución de ahora. null: la de [ahora] ya le queda o ninguna es
     * mejor. 23.976 se ve igual de bien en 24 que en 23 (Windows llama 23 a 23.976), y 59.94 en 59 o 60.
     */
    fun elegir(fps: Double, disponibles: List<Int>, ahora: Int): Int? {
        if (fps < 10 || fps > 120) return null
        fun error(hz: Int): Double {
            // Windows redondea hacia abajo las que terminan en .976 y .94
            val reales = if (hz % 24 == 23 || hz % 30 == 29) listOf(hz.toDouble(), (hz + 1) * 1000 / 1001.0) else listOf(hz.toDouble(), hz * 1000 / 1001.0)
            return reales.minOf { r -> val veces = Math.round(r / fps).coerceAtLeast(1); kotlin.math.abs(r / veces - fps) / fps }
        }
        val sirve = 0.0015
        if (error(ahora) <= sirve) return null
        // la más alta que sirva: el menú y el mouse se ven más fluidos
        return disponibles.filter { it >= 23 && it != ahora && error(it) <= sirve }.maxOrNull()
    }
}
