package com.aio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aio.datos.BorradoSeguro
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarMapa
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.rememberMapaEnfoque
import com.aio.juegos.DescargaEnDisco
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.HistorialDescargas
import com.aio.juegos.NombresCatalogo
import com.aio.juegos.PantallaDescargas
import com.aio.juegos.PreguntaBorrar
import com.aio.juegos.ResumenDescargas
import com.aio.juegos.TipoDescarga
import com.aio.juegos.miniatura
import com.aio.juegos.motor.DownloadState
import com.aio.juegos.pesoCorto
import com.aio.shell.BarraBotones
import com.aio.shell.PistasDescargas
import com.aio.ui.pesoCss
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Mide lo que hay. Lee el disco: en IO. */
internal fun MotoresJuegos.medirDescargas(): ResumenDescargas {
    val dl = descargas
    val carpeta = File(dl.carpetaJuegos)
    val seguro = borradoDeDescargas()
    return HistorialDescargas.leer(
        // solo lo que de verdad se puede borrar desde aquí
        dl.trabajos, dl::nombreJuego, carpeta, instaladoresBajados().filter { seguro.permitido(it.archivo) },
        biblioteca.juegos.filter { it.installed }.map { NombresCatalogo.clave(it.title) }.toSet(),
        propia = { HistorialDescargas.esPropia(it, carpeta, dl::carpetaDe) },
    )
}

/** Con qué se borra: solo dentro de las carpetas de descargas registradas y nunca donde AIO guarda lo suyo. */
internal fun MotoresJuegos.borradoDeDescargas(): BorradoSeguro = BorradoSeguro(
    HistorialDescargas.raices(File(descargas.carpetaJuegos), descargas.trabajos, descargas::carpetaDe),
    carpetasPropias().map { it.toFile() } + biblioteca.carpetas.root.resolve("Descargas/descargas.json").toFile(),
)

/** Por qué no se puede borrar [d] ahora (null: sí se puede). */
internal fun MotoresJuegos.noSePuedeBorrar(d: DescargaEnDisco): String? {
    val dentro = d.carpeta.absoluteFile.normalize().toPath()
    val abierto = biblioteca.juegos.firstOrNull { g -> g.id in biblioteca.abiertos && g.exePath?.let { File(it).absoluteFile.normalize().toPath().startsWith(dentro) } == true }
    val bajando = descargas.trabajos.any { !it.state.finished && it.id != d.trabajo && File(it.folder).absoluteFile.normalize().toPath() == dentro }
    return when {
        abierto != null -> "${abierto.title} está abierto: ciérralo y vuelve a intentar."
        bajando -> "Todavía se está bajando algo en esa carpeta."
        else -> null
    }
}

/** Borra [d], pone al día el historial y la biblioteca, y dice cómo salió. */
internal suspend fun MotoresJuegos.borrarDescarga(d: DescargaEnDisco): String {
    if (!d.enDisco) { d.trabajo?.let(descargas::quitar); return "«${d.juego}» ya no está en el historial." }
    noSePuedeBorrar(d)?.let { return it }
    val seguro = borradoDeDescargas()
    val r = withContext(Dispatchers.IO) { HistorialDescargas.borrar(d, seguro) }
    if (d.tipo == TipoDescarga.Carpeta) {
        // el juego ya no está: su página deja de ofrecerlo como instalado
        val sin = withContext(Dispatchers.IO) { biblioteca.juegos.filter { g -> g.installed && g.exePath?.let { x -> d.archivos.any { it.path.equals(File(x).path, ignoreCase = true) } && !File(x).exists() } == true } }
        sin.forEach { biblioteca.actualizar(it.copy(installed = false, sizeBytes = null)) }
    }
    return when {
        r.quedaron == 0 -> "Listo: se liberaron ${pesoCorto(r.bytes)}."
        r.bytes > 0 -> "Se liberaron ${pesoCorto(r.bytes)}, pero ${r.quedaron} archivos no se pudieron borrar: están en uso o fuera de tus carpetas de descargas."
        else -> "No se borró nada: los archivos están en uso o fuera de tus carpetas de descargas."
    }
}

@Composable
internal fun PestanaDescargas(m: MotoresJuegos, estado: EstadoJuegos, mapa: MapaEnfoque, libre: Boolean, mod: Modifier) {
    val e = estado.descargas
    val dl = m.descargas
    var version by remember { mutableIntStateOf(0) }
    // las terminadas, no el avance de la que se baja: medir recorre las carpetas
    val terminadas = dl.trabajos.filter { it.state.finished }.map { Triple(it.id, it.state, it.files.size) }
    LaunchedEffect(terminadas, version, m.biblioteca.juegos.size, dl.carpetaJuegos, libre) {
        if (libre) e.resumen = withContext(Dispatchers.IO) { m.medirDescargas() }
    }
    val hay = e.visibles().firstOrNull()?.id
    LaunchedEffect(hay != null, libre, e.porBorrar) {
        if (hay == null || !libre || e.porBorrar != null) return@LaunchedEffect
        repeat(3) { androidx.compose.runtime.withFrameNanos { } }
        if (mapa.enfocado == null) mapa.enfocarPrimero { it is String && it.startsWith("descarga:") }
    }
    val actual = dl.actual
    val portadas = remember(m.biblioteca.juegos) { m.biblioteca.juegos.mapNotNull { g -> g.artwork.cover?.location?.let { NombresCatalogo.clave(g.title) to it } }.toMap() }
    com.aio.ui.ColumnaCss(mod) {
        PantallaDescargas(
            e, portada = { d -> portadas[NombresCatalogo.clave(d.juego)] ?: dl.trabajos.firstOrNull { it.id == d.trabajo }?.gameId?.let { m.descubrir.datos[it]?.miniatura } }, Modifier.pesoCss(1f),
            enCurso = actual?.let { "${dl.nombreJuego(it.title)} · ${if (it.state == DownloadState.DOWNLOADING) "${(it.progress * 100).toInt()} %" else it.state.label.lowercase()}" },
            alAbrirCarpeta = { d -> runCatching { java.awt.Desktop.getDesktop().open(d.carpeta) }.onFailure { estado.aviso = "No se pudo abrir ${d.carpeta.path}" } },
        )
        BarraBotones(PistasDescargas)
    }
}

/** La pregunta de borrar, encima de Juegos. A Elige, B cancela; el enfoque empieza en Cancelar. */
@Composable
internal fun PreguntaBorrarViva(m: MotoresJuegos, estado: EstadoJuegos) {
    val e = estado.descargas
    val d = e.porBorrar ?: return
    val mapa = rememberMapaEnfoque()
    val alcance = rememberCoroutineScope()
    LaunchedEffect(d) { repeat(2) { androidx.compose.runtime.withFrameNanos { } }; mapa.enfocado = "cancelarBorrar" }
    ManejarMapa(mapa) { ev ->
        if (ev.tipo == TipoEvento.Pulsar && ev.boton == Boton.B) e.cerrarPregunta()
        // los menús siguen sirviendo; lo demás no pasa a la lista de atrás
        ev.boton !in setOf(Boton.Menu, Boton.Guia, Boton.Vista, Boton.L3, Boton.R3)
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        PreguntaBorrar(e) {
            if (!e.sePuede) return@PreguntaBorrar
            e.borrando = true
            alcance.launch {
                try {
                    // aunque se cambie de pantalla, lo que se empezó a borrar termina y se dice cómo salió
                    withContext(kotlinx.coroutines.NonCancellable) {
                        estado.aviso = m.borrarDescarga(d)
                        e.resumen = withContext(Dispatchers.IO) { m.medirDescargas() }
                    }
                } finally { e.borrando = false; e.cerrarPregunta() }
            }
        }
    }
}
