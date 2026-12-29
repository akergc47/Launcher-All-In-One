package com.aio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.aio.entrada.MapaEnfoque
import com.aio.juegos.CategoriaTienda
import com.aio.juegos.DatosDescubrir
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.FilasTienda
import com.aio.juegos.NombresCatalogo
import com.aio.juegos.OrigenFicha
import com.aio.juegos.PantallaDescubrir
import com.aio.juegos.VistaTienda
import com.aio.juegos.appSteam
import com.aio.juegos.haceCuanto
import com.aio.juegos.motor.JuegoTienda
import com.aio.shell.BarraBotones
import com.aio.shell.PistasDescubrir
import com.aio.ui.pesoCss
import kotlinx.coroutines.delay

/** Cuánto hay que quedarse en un destacado para preguntar cuánto espacio pide, y cuánto se espera a que termines de escribir. */
private const val EsperaDestacadoMs = 700L
private const val EsperaBuscarMs = 450L

/** Abre un juego de Descubrir: si ya está en tu biblioteca, su página de siempre; si no, la de la tienda. */
internal fun abrirDeTienda(m: MotoresJuegos, estado: EstadoJuegos, j: JuegoTienda) {
    val clave = NombresCatalogo.clave(j.nombre)
    val mio = m.biblioteca.juegos.firstOrNull { it.appSteam == j.appId } ?: m.biblioteca.juegos.firstOrNull { NombresCatalogo.clave(it.title) == clave }
    if (mio != null) estado.abrirFicha(mio.id, listOf(mio.id), OrigenFicha.Descubrir) else estado.tienda = j
}

/** Descubrir con la tienda de verdad. Solo pide cosas mientras está a la vista: con la página de un juego o el menú encima ([libre] false), nada. */
@Composable
internal fun PestanaDescubrir(m: MotoresJuegos, estado: EstadoJuegos, mapa: MapaEnfoque, libre: Boolean, mod: Modifier) {
    val e = estado.descubrir
    val t = m.tienda
    val c = e.categoria
    LaunchedEffect(c, e.intento, libre) {
        if (!libre) return@LaunchedEffect
        t.ver(c, m.fichaEnLinea, forzar = e.intento > 0 && t.problema != null)
        if (c == CategoriaTienda.Ligeros && m.fichaEnLinea) t.revisarLigeros()
    }
    val juegos = t.listas[c]
    val hoy = remember(juegos) { t.hoy() }
    val vista = remember(juegos, hoy) { if (juegos == null) VistaTienda(emptyList(), emptyList()) else FilasTienda.de(c, juegos, hoy) }
    // el destacado que tiene el enfoque es el que se ve grande
    LaunchedEffect(mapa.enfocado) { (mapa.enfocado as? String)?.takeIf { it.startsWith("destacado:") }?.removePrefix("destacado:")?.toIntOrNull()?.let { e.destacado = it } }
    val visto = vista.destacados.getOrNull(e.destacado)
    LaunchedEffect(visto?.appId, libre) {
        if (visto == null || !libre || !m.fichaEnLinea) return@LaunchedEffect
        delay(EsperaDestacadoMs)
        t.completar(visto.appId)
    }
    LaunchedEffect(e.busqueda, libre) {
        val q = e.busqueda.trim()
        if (q.isEmpty()) { e.hallados = null; e.sinRedAlBuscar = false; return@LaunchedEffect }
        if (!libre) return@LaunchedEffect
        // al volver de la página de un juego, los resultados siguen ahí
        if (e.buscado == q && e.hallados != null) return@LaunchedEffect
        e.hallados = null; e.sinRedAlBuscar = false
        delay(EsperaBuscarMs)
        val l = if (m.fichaEnLinea) t.buscar(q) else null
        e.sinRedAlBuscar = l == null
        if (l != null) { e.hallados = l; e.buscado = q }
    }
    // al llegar, el enfoque queda en el destacado
    val hay = vista.destacados.isNotEmpty()
    LaunchedEffect(hay, libre) {
        if (!hay || !libre) return@LaunchedEffect
        repeat(3) { androidx.compose.runtime.withFrameNanos { } }
        if (mapa.enfocado == null && e.enfocarAlVolver == null && mapa.tiene("destacado:${e.destacado}")) mapa.enfocado = "destacado:${e.destacado}"
    }
    LaunchedEffect(e.enfocarAlVolver) {
        val k = e.enfocarAlVolver ?: return@LaunchedEffect
        repeat(2) { androidx.compose.runtime.withFrameNanos { } }
        if (mapa.tiene(k)) mapa.enfocado = k
        e.enfocarAlVolver = null
    }
    val datos = remember(juegos, vista, t.problema, t.listas, t.requisitos) {
        DatosDescubrir(juegos, vista, hoy, t.problema, t.listas.mapValues { it.value.size }, t.requisitos, t.actualizado(c)?.let { haceCuanto(it).replaceFirstChar { x -> x.lowercase() } })
    }
    com.aio.ui.ColumnaCss(mod) {
        PantallaDescubrir(e, datos, Modifier.pesoCss(1f)) { abrirDeTienda(m, estado, it) }
        BarraBotones(PistasDescubrir)
    }
}

/** X: a las categorías. */
internal fun irACategorias(estado: EstadoJuegos, mapa: MapaEnfoque) { mapa.enfocado = "categoria:${estado.descubrir.categoria.name}" }

/** B: sale de la búsqueda o de «Ver todo»; false: ya se estaba en lo de siempre. */
internal fun atrasEnDescubrir(estado: EstadoJuegos, mapa: MapaEnfoque): Boolean {
    val e = estado.descubrir
    val fila = e.verTodo
    return when {
        e.busqueda.isNotEmpty() -> { e.busqueda = ""; mapa.enfocado = "buscar"; true }
        fila != null -> { e.verTodo = null; mapa.enfocado = null; e.enfocarAlVolver = "verTodo:$fila"; true }
        else -> false
    }
}
