package com.aio.cine

import com.aio.entrada.arrastrable
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

/** Una parte de una página que se desplaza (los episodios, el reparto…). */
internal class SeccionPagina(val clave: String, val arriba: Dp, val contenido: @Composable () -> Unit)

/**
 * Las secciones de una página, una debajo de otra. Al llegar el enfoque a una, la página se desplaza (0.3 s, sin rebote) hasta
 * dejarla a [margen] de la orilla de arriba, como la ficha de la app de Apple TV; [destino] null: al principio. El
 * desplazamiento se lee al colocar: bajar no vuelve a componer nada. [alBajar] dice si ya no está al principio.
 */
@Composable
internal fun PaginaSecciones(secciones: List<SeccionPagina>, destino: String?, margen: Dp, abajo: Dp = 96.tv, alBajar: (Boolean) -> Unit = {}, seguir: Boolean = true, /** Se empezó a mover con el dedo. */ alArrastrar: () -> Unit = {}) {
    val densidad = LocalDensity.current.density
    val topes = remember { mutableStateMapOf<String, Float>() }
    var largo by remember { mutableFloatStateOf(0f) }
    var vista by remember { mutableFloatStateOf(0f) }
    val corrida = remember { Animatable(0f) }
    val bajar by androidx.compose.runtime.rememberUpdatedState(alBajar)
    val tope = destino?.let { topes[it] }
    val meta = if (destino == null) 0f else tope?.let { (it - margen.value).coerceIn(0f, (largo + abajo.value - vista).coerceAtLeast(0f)) }
    LaunchedEffect(meta, seguir) {
        if (meta == null || !seguir) return@LaunchedEffect
        alBajar(meta > 30f)
        corrida.animateTo(meta, MovimientoCine.resorte(0.30f, 1f))
    }
    val libre = rememberDesplazamiento(corrida, { (largo + abajo.value - vista).coerceAtLeast(0f) }, alArrastrar) { bajar(it > 30f) }
    Layout(
        content = { secciones.forEach { s -> key(s.clave) { Box { s.contenido() } } } },
        modifier = Modifier.fillMaxSize().clipToBounds().arrastrable(libre),
    ) { medibles, r ->
        val colocadas = medibles.map { it.measure(Constraints(minWidth = r.maxWidth, maxWidth = r.maxWidth)) }
        var y = 0f
        val lugares = colocadas.mapIndexed { i, p ->
            y += secciones[i].arriba.value
            val a = y
            if (topes[secciones[i].clave] != a) topes[secciones[i].clave] = a
            y += p.height / densidad
            a
        }
        if (largo != y) largo = y
        val v = r.maxHeight / densidad
        if (vista != v) vista = v
        layout(r.maxWidth, r.maxHeight) {
            val s = corrida.value
            colocadas.forEachIndexed { i, p ->
                val yp = ((lugares[i] - s) * densidad).roundToInt()
                if (yp < r.maxHeight + 40 && yp + p.height > -40) p.place(0, yp)
            }
        }
    }
}
