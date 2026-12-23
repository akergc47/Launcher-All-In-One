package com.aio.asistente

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.cine.FilaCineAjuste
import com.aio.cine.FilaInterruptor
import com.aio.cine.FilaOpciones
import com.aio.cine.reproductor.CalidadFuente
import com.aio.cine.reproductor.EleccionCine
import com.aio.cine.reproductor.nombreIdioma
import com.aio.configuracion.FilaAjusteN
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.enfocable
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.ColumnaCss
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import com.aio.ui.tarjeta
import com.aio.ui.texto

/** Las filas del paso «Cine»: las mismas de Configuración › Cine › Al reproducir. */
internal fun filasDeCine(e: EleccionCine, cambiar: (EleccionCine) -> Unit): List<FilaCineAjuste> {
    fun idioma(clave: String, titulo: String, explicacion: String, actual: String, activa: Boolean = true, poner: (String) -> EleccionCine): FilaOpciones {
        val lista = if (actual in e.idiomas) e.idiomas else e.idiomas + actual
        return FilaOpciones(clave, titulo, explicacion, lista.map(::nombreIdioma), lista.indexOf(actual), activa) { cambiar(poner(lista[it])) }
    }
    return listOf(
        FilaOpciones(
            "cine:fuente", "Calidad de la fuente automática", "Al pulsar Reproducir se abre sola la mejor fuente que cumpla; también puedes elegirla tú siempre",
            CalidadFuente.entries.map { it.nombre } + "La elijo yo", if (e.automatica) e.calidad.ordinal else CalidadFuente.entries.size,
        ) { i -> cambiar(CalidadFuente.entries.getOrNull(i)?.let { e.copy(automatica = true, calidad = it) } ?: e.copy(automatica = false)) },
        idioma("cine:audio", "Idioma de audio preferido", "La pista que se pone sola, si la película la trae", e.audio) { e.copy(audio = it) },
        FilaInterruptor("cine:subs", "Subtítulos", "Se ponen solos al empezar", e.conSubtitulos) { cambiar(e.copy(conSubtitulos = it)) },
        idioma("cine:idiomaSubs", "Idioma de los subtítulos", "Se buscan en la película y en tus complementos", e.subtitulos, e.conSubtitulos) { e.copy(subtitulos = it) },
        FilaInterruptor(
            "cine:todos", "Mostrar todos los idiomas", "Apagado, aquí y en el reproductor solo salen tus idiomas: ${e.mios.joinToString(", ") { nombreIdioma(it) }}", e.todosLosIdiomas,
        ) { cambiar(e.copy(todosLosIdiomas = it)) },
    )
}

private fun FilaCineAjuste.mover(d: Int) {
    when (this) {
        is FilaOpciones -> elegir((elegida + d + opciones.size) % opciones.size)
        is FilaInterruptor -> cambiar(!valor)
        else -> {}
    }
}

/** Paso 6: «Cine»: la fuente automática, el audio y los subtítulos, con las filas de Configuración. ← → cambian el valor. */
@Composable
fun PrimerInicioCine(
    eleccion: EleccionCine,
    modifier: Modifier = Modifier,
    alCambiar: (EleccionCine) -> Unit = {},
    nav: NavegacionPaso = NavegacionPaso(),
) {
    val mapa = LocalMapaEnfoque.current
    val filas = filasDeCine(eleccion, alCambiar)
    val ahora by rememberUpdatedState(filas)
    // antes que el mapa: en una fila, ← → son para su valor y no para moverse
    ManejarEntrada { e ->
        val f = if (e.baja && (e.boton == Boton.Izquierda || e.boton == Boton.Derecha)) ahora.firstOrNull { it.clave == mapa?.enfocado } else null
        if (f != null && f.activa) { f.mover(if (e.boton == Boton.Izquierda) -1 else 1); SonidosNavegacion.mover() }
        f != null
    }
    MarcoPaso(
        5, "Cine", "Di qué quieres ver y Cine se encarga: busca la fuente y pone el audio y los subtítulos.", nav, modifier,
        pistas = listOf(Pista("↑ ↓", "Moverse"), Pista("← →", "Cambiar"), Pista("A", "Elegir"), Pista("B", "Atrás")),
    ) {
        ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(8.dp), separacion = 4.dp) {
            for (f in filas) FilaAjusteN(
                f, mapa?.enfocado == f.clave, Modifier.enfocable(mapa, f.clave, 12.dp, anillo = false) { if (f.activa) f.mover(1) },
                alTocar = { mapa?.enfocado = f.clave; if (f.activa) f.mover(1) }, alCambiar = { d -> mapa?.enfocado = f.clave; if (f.activa) f.mover(d) },
            )
        }
        Texto("Todo esto está también en Configuración › Cine. Para usar otra fuente, presiona X en la película y luego «Elegir la fuente».", texto(13.sp, color = AioColores.Apagado), lineas = 2)
    }
}
