package com.aio.app

import com.aio.juegos.EstadoJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.shell.Seccion

/*
 * Las pestañas de Juegos: Inicio · Biblioteca · Descubrir · Descargas · Estadísticas (y Agregar juegos, con una edición abierta). El
 * Inicio es su propia sección (Seccion.Inicio) y las demás son de Seccion.Juegos, pero con LB y RB se recorren como una sola fila.
 */

/** La pestaña en la que se está: null es el Inicio. */
internal fun EstadoAio.pestanaActual(juegos: EstadoJuegos): PestanaJuegos? = if (seccion == Seccion.Juegos) juegos.pestana else null

/** Va a la pestaña [p] (null: el Inicio), como se dejó. */
internal fun EstadoAio.irAPestana(p: PestanaJuegos?, juegos: EstadoJuegos) {
    if (p == null) { seccion = Seccion.Inicio; return }
    juegos.abrirPestana(p)
    if (p == PestanaJuegos.Biblioteca) juegos.enfocarPrimero = true
    seccion = Seccion.Juegos
}

/**
 * La pestaña anterior ([d] = −1) o la siguiente (1). En las orillas no da la vuelta: con [saltar] (LB y RB), después de la última sigue la
 * sección de AIO que va después de Juegos (Música o, sin ella, Cine); antes del Inicio no hay ninguna. false: no había a dónde ir.
 */
internal fun EstadoAio.moverPestana(d: Int, juegos: EstadoJuegos, saltar: Boolean): Boolean {
    val todas = listOf<PestanaJuegos?>(null) + PestanaJuegos.visibles(juegos.agregar != null)
    val i = todas.indexOf(pestanaActual(juegos)).coerceAtLeast(0) + d
    if (i in todas.indices) { irAPestana(todas[i], juegos); return true }
    val vecina = when {
        !saltar || d < 0 -> null
        hayMusica -> Seccion.Musica
        hayCine -> Seccion.Cine
        else -> null
    } ?: return false
    irASeccion(vecina, juegos)
    return true
}
