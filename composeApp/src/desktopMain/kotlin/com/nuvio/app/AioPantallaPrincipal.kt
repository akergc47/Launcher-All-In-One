package com.nuvio.app

import java.awt.GraphicsEnvironment
import java.awt.Rectangle

/**
 * El monitor principal de Windows tal como lo ve AWT (su dispositivo de pantalla predeterminado): su rectángulo en las
 * unidades de AWT (las de la ventana, ya divididas entre el escalado de Windows) y ese escalado.
 */
internal data class PantallaPrincipal(val x: Int, val y: Int, val ancho: Int, val alto: Int, val escala: Double) {
    /**
     * Un rectángulo dentro de la pantalla, con [margen] por lado. Una ventana puesta ahí cae en este monitor sin duda
     * (Windows elige el monitor donde la ventana tiene más superficie) y desde ahí se manda a pantalla completa.
     */
    fun rectanguloInterior(margen: Int = 40): Rectangle {
        val m = margen.coerceAtLeast(0).coerceAtMost(minOf(ancho, alto) / 4)
        return Rectangle(x + m, y + m, ancho - 2 * m, alto - 2 * m)
    }
}

/** La pantalla principal de Windows ahora mismo; null si no se puede leer (sin pantalla, pruebas). */
internal fun pantallaPrincipal(): PantallaPrincipal? = runCatching {
    val configuracion = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration
    val b = configuracion.bounds
    PantallaPrincipal(b.x, b.y, b.width, b.height, configuracion.defaultTransform.scaleX)
}.getOrNull()?.takeIf { it.ancho > 0 && it.alto > 0 }
