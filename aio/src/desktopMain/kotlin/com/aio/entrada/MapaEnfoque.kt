package com.aio.entrada

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aio.ui.contornoCss
import kotlin.math.abs

/**
 * Enfoque con la cruceta o las flechas en pantallas de muchos controles (Configuración): cada control se
 * anota con [enfocable] y la cruceta va al más cercano en esa dirección. Nada se marca hasta que se pulsa una
 * dirección (así la pantalla se ve igual que la ilustración mientras se usa el ratón); el enfocado lleva el anillo
 * blanco de 3 px a 2 px, como en el resto de AIO.
 */
class MapaEnfoque {
    private class Lugar(var rect: Rect, var elegir: () -> Unit, val traer: BringIntoViewRequester)

    private val lugares = LinkedHashMap<Any, Lugar>()
    var enfocado by mutableStateOf<Any?>(null)

    /** Un control que se quiere señalar un momento (el ajuste al que llevó el buscador de Configuración): lleva un fondo del color principal. */
    var resaltado by mutableStateOf<Any?>(null)

    /**
     * Qué pasos de la cruceta valen, además de la distancia (null: todos): desde un control, con un botón, hacia otro. Música
     * lo usa para que ←/→ en su reproductor de abajo no caigan en lo que quedó desplazado detrás de él.
     */
    var permite: ((desde: Any, boton: Boton, hacia: Any) -> Boolean)? = null

    /**
     * Lo que está fijo abajo, encima de lo que se desplaza (el reproductor de Música): con ↓ se llega a él solo cuando ya no
     * queda nada más abajo, aunque lo que sigue esté por desplazar. null: no hay.
     */
    var fijoAbajo: ((Any) -> Boolean)? = null

    /** ¿Hay algo que enfocar? */
    val vacio: Boolean get() = lugares.isEmpty()

    /** Enfoca el control de más arriba (y de más a la izquierda en esa altura) de los que cumplan [cuales]. false: no hay ninguno. */
    fun enfocarPrimero(cuales: (Any) -> Boolean = { true }): Boolean {
        val primero = lugares.entries.filter { cuales(it.key) }.minWithOrNull(compareBy<Map.Entry<Any, Lugar>>({ Math.round(it.value.rect.top / 4f) }, { it.value.rect.left }))
            ?: return false
        enfocado = primero.key
        return true
    }

    internal fun anotar(clave: Any, rect: Rect, elegir: () -> Unit, traer: BringIntoViewRequester) {
        val l = lugares[clave]
        if (l == null) lugares[clave] = Lugar(rect, elegir, traer) else { l.rect = rect; l.elegir = elegir }
    }

    internal fun quitar(clave: Any) {
        lugares.remove(clave)
        if (enfocado == clave) enfocado = null
    }

    internal fun traer(clave: Any) = lugares[clave]?.traer

    /** ¿[clave] está en la pantalla? (para las pruebas) */
    internal fun tiene(clave: Any): Boolean = clave in lugares

    /** Dónde está [clave] (para las pruebas). */
    internal fun lugar(clave: Any): Rect? = lugares[clave]?.rect

    /** Todo lo que se puede enfocar ahora (para las pruebas). */
    internal val claves: Set<Any> get() = lugares.keys.toSet()

    /** Va al control más cercano en esa dirección (o al primero si no había ninguno). */
    fun mover(b: Boton): Boolean {
        val actual = enfocado?.let { lugares[it] }
        if (actual == null) {
            enfocado = lugares.keys.firstOrNull() ?: return false
            return true
        }
        val r = actual.rect
        val c = r.center
        var mejor: Any? = null
        var mejorPuntos = Float.MAX_VALUE
        var fijo: Any? = null
        var fijoPuntos = Float.MAX_VALUE
        val alPiso = b == Boton.Abajo && fijoAbajo?.invoke(enfocado!!) == false
        for ((k, l) in lugares) {
            if (k == enfocado || permite?.invoke(enfocado!!, b, k) == false) continue
            val o = l.rect
            val oc = o.center
            // distancia en la dirección y desvío al costado (el desvío pesa el doble)
            val (avance, desvio) = when (b) {
                Boton.Derecha -> (o.left - r.right + 1f) to abs(oc.y - c.y)
                Boton.Izquierda -> (r.left - o.right + 1f) to abs(oc.y - c.y)
                Boton.Abajo -> (o.top - r.bottom + 1f) to abs(oc.x - c.x)
                Boton.Arriba -> (r.top - o.bottom + 1f) to abs(oc.x - c.x)
                else -> return false
            }
            if (alPiso && fijoAbajo?.invoke(k) == true) {
                val p = maxOf(avance, 1f) + 2f * desvio
                if (p < fijoPuntos) { fijoPuntos = p; fijo = k }
                continue
            }
            if (avance <= 0f) continue
            val puntos = avance + 2f * desvio
            if (puntos < mejorPuntos) { mejorPuntos = puntos; mejor = k }
        }
        enfocado = mejor ?: fijo ?: return false
        return true
    }

    /** A: elige lo enfocado. */
    fun elegir(): Boolean {
        val l = enfocado?.let { lugares[it] } ?: return false
        l.elegir()
        return true
    }
}

@Composable
fun rememberMapaEnfoque(): MapaEnfoque = remember { MapaEnfoque() }

/**
 * Este control se puede enfocar con la cruceta: [alElegir] es lo que hace A. [radio] y [separacion] dan la forma del
 * anillo de enfoque (outline).
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.enfocable(
    mapa: MapaEnfoque?,
    clave: Any,
    radio: Dp,
    separacion: Dp = 2.dp,
    /** false: el control dibuja su propio enfoque (p. ej. la portada que crece con su anillo, «.foc»). */
    anillo: Boolean = true,
    alElegir: () -> Unit,
): Modifier =
    if (mapa == null) this else composed {
        val traer = remember { BringIntoViewRequester() }
        val accion by rememberUpdatedState(alElegir)
        DisposableEffect(mapa, clave) { onDispose { mapa.quitar(clave) } }
        // derivado: al mover el enfoque solo se recomponen el que lo deja y el que lo toma, no todos los controles de la pantalla
        val enfocado by remember(mapa, clave) { derivedStateOf { mapa.enfocado == clave } }
        val resaltado by remember(mapa, clave) { derivedStateOf { mapa.resaltado == clave } }
        LaunchedEffect(enfocado) { if (enfocado) runCatching { traer.bringIntoView() } }
        this.bringIntoViewRequester(traer)
            // sin recortar: lo que está fuera de la vista (por desplazar) también se puede alcanzar
            .onGloballyPositioned { mapa.anotar(clave, Rect(it.positionInRoot(), it.size.toSize()), { accion() }, traer) }
            .let { if (enfocado && anillo) it.contornoCss(3.dp, Color.White, radio, separacion) else it }
            .let { m ->
                if (!resaltado) m
                else {
                    val color = com.aio.ui.LocalAioTema.current.acento.copy(alpha = 0.22f)
                    m.drawBehind { drawRoundRect(color, cornerRadius = androidx.compose.ui.geometry.CornerRadius(radio.toPx())) }
                }
            }
    }

/** La pantalla usa este mapa con la cruceta y A mientras esté [activa]; [extra] recibe lo demás. */
@Composable
fun ManejarMapa(mapa: MapaEnfoque, activa: Boolean = true, extra: (EventoEntrada) -> Boolean = { false }) {
    ManejarEntrada(activa) { e ->
        if (e.baja) when (e.boton) {
            Boton.Arriba, Boton.Abajo, Boton.Izquierda, Boton.Derecha -> {
                if (mapa.mover(e.boton)) { com.aio.ui.SonidosNavegacion.mover(); return@ManejarEntrada true }
                return@ManejarEntrada extra(e)
            }
            Boton.A -> if (e.tipo == TipoEvento.Pulsar && mapa.elegir()) { com.aio.ui.SonidosNavegacion.elegir(); return@ManejarEntrada true }
            else -> {}
        }
        val usado = extra(e)
        if (usado && e.tipo == TipoEvento.Pulsar && e.boton == Boton.B) com.aio.ui.SonidosNavegacion.atras()
        usado
    }
}

/** El mapa de enfoque de la pantalla (null en las capturas de revisión: ahí no hay enfoque). */
val LocalMapaEnfoque = androidx.compose.runtime.staticCompositionLocalOf<MapaEnfoque?> { null }

/**
 * Un control que se elige con clic o con la cruceta y A: clicable (sin efecto de onda, como en las ilustraciones) y
 * enfocable en el mapa de la pantalla, con el anillo de [radio] a [separacion].
 */
fun Modifier.accion(clave: Any, radio: Dp, separacion: Dp = 2.dp, anillo: Boolean = true, alElegir: () -> Unit): Modifier = composed {
    val mapa = LocalMapaEnfoque.current
    this.enfocable(mapa, clave, radio, separacion, anillo, alElegir)
        .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClick = alElegir)
}
