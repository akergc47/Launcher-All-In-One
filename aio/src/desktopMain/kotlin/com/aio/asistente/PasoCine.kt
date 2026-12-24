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
import com.aio.cine.GrupoCineAjustes
import com.aio.cine.reproductor.CalidadFuente
import com.aio.cine.reproductor.EleccionCine
import com.aio.cine.reproductor.IdiomaOriginal
import com.aio.cine.reproductor.nombreDeSubtitulos
import com.aio.cine.reproductor.nombreFavorito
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

/**
 * Las calidades, el idioma favorito y los subtítulos: las mismas filas en el paso «Cine» del primer inicio y en Configuración ›
 * Cine › Al reproducir. El idioma de los subtítulos solo sale con ellos encendidos.
 */
fun gruposDeEleccion(e: EleccionCine, cambiar: (EleccionCine) -> Unit): List<GrupoCineAjustes> {
    fun lista(clave: String, titulo: String, explicacion: String, codigos: List<String>, actual: String, nombre: (String) -> String, poner: (String) -> EleccionCine): FilaOpciones {
        val l = if (actual in codigos) codigos else codigos + actual
        return FilaOpciones(clave, titulo, explicacion, l.map(nombre), l.indexOf(actual), desplegable = true) { cambiar(poner(l[it])) }
    }
    fun calidad(i: Int, titulo: String, explicacion: String) = FilaOpciones(
        "cine:calidad${i + 1}", titulo, explicacion, CalidadFuente.entries.map { it.nombre }, CalidadFuente.entries.indexOf(e.calidades[i]), desplegable = true,
    ) { cambiar(e.conCalidad(i, CalidadFuente.entries[it])) }
    // «Original» va después de latino, español e inglés
    val audios = e.idiomas.toMutableList().apply { add(size.coerceAtMost(3), IdiomaOriginal) }
    return listOf(
        GrupoCineAjustes(
            "Calidades preferidas",
            listOf(
                calidad(0, "Primera calidad", "El primer botón de cada película y episodio, y lo primero que busca Reproducir"),
                calidad(1, "Segunda calidad", "El segundo botón; Reproducir la usa si no hay en la primera"),
                lista("cine:audio", "Idioma favorito", "El de los dos botones (${e.objetivos.joinToString(" y ") { "«${it.nombre}»" }}) y la pista de audio que se pone sola", audios, e.audio, ::nombreFavorito) { e.copy(audio = it) },
            ),
        ),
        GrupoCineAjustes(
            "Subtítulos",
            listOfNotNull(
                FilaInterruptor("cine:subs", "Reproducir siempre con subtítulos", "Se ponen solos al empezar, los traiga la película o tus complementos. Si no hay en tu idioma, sigue sin ellos y te avisa", e.conSubtitulos) { cambiar(e.copy(conSubtitulos = it)) },
                if (e.conSubtitulos) lista("cine:idiomaSubs", "Idioma de los subtítulos", "Se buscan en la película y en tus complementos", e.idiomas, e.subtitulos, ::nombreDeSubtitulos) { e.copy(subtitulos = it) } else null,
            ),
        ),
    )
}

private fun FilaCineAjuste.mover(d: Int) {
    when (this) {
        is FilaOpciones -> elegir((elegida + d + opciones.size) % opciones.size)
        is FilaInterruptor -> cambiar(!valor)
        else -> {}
    }
}

/** Paso 6: «Cine»: las calidades, el idioma y los subtítulos, con las filas de Configuración. ← → cambian el valor. */
@Composable
fun PrimerInicioCine(
    eleccion: EleccionCine,
    modifier: Modifier = Modifier,
    alCambiar: (EleccionCine) -> Unit = {},
    nav: NavegacionPaso = NavegacionPaso(),
) {
    val mapa = LocalMapaEnfoque.current
    val filas = gruposDeEleccion(eleccion, alCambiar).flatMap { it.filas }.map { (it as? FilaOpciones)?.copy(desplegable = false) ?: it }
    val ahora by rememberUpdatedState(filas)
    // antes que el mapa: en una fila, ← → son para su valor y no para moverse
    ManejarEntrada { e ->
        val f = if (e.baja && (e.boton == Boton.Izquierda || e.boton == Boton.Derecha)) ahora.firstOrNull { it.clave == mapa?.enfocado } else null
        if (f != null && f.activa) { f.mover(if (e.boton == Boton.Izquierda) -1 else 1); SonidosNavegacion.mover() }
        f != null
    }
    MarcoPaso(
        5, "Cine", "Cada película tendrá dos botones, ${eleccion.objetivos.joinToString(" y ") { "«${it.nombre}»" }}: buscan la mejor fuente y la ponen solos.", nav, modifier,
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
