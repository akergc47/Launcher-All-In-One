package com.aio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.aio.actualizar.EstadoActualizacion
import com.aio.configuracion.AccionesEspacio
import com.aio.configuracion.CarpetaAio
import com.aio.configuracion.ContenidoPagina
import com.aio.configuracion.DatosEspacio
import com.aio.configuracion.PaginaAjustes
import com.aio.configuracion.ParteDeEspacio
import com.aio.configuracion.textoDeEspacio
import com.aio.datos.DescargaHecha
import com.aio.datos.InstaladorBajado
import com.aio.datos.InstaladoresBajados
import com.aio.datos.LugaresAio
import com.aio.datos.QueOcupa
import com.aio.datos.Rutas
import com.aio.juegos.motor.DownloadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.Paths

/** Lo borrado desde que se abrió AIO (se dice en Almacenamiento). */
private var liberadoEnTotal = 0L

/** Donde AIO guarda lo suyo (partidas, portadas, ajustes…): ahí no hay descargas que buscar ni que borrar. */
internal fun MotoresJuegos.carpetasPropias(): List<java.nio.file.Path> =
    biblioteca.carpetas.let { c -> c.all.map { it.second } - c.downloads + c.root.resolve("Videos de inicio") + c.root.resolve("Sonidos") + c.root.resolve("Descargas/Fuentes") }

/** Los instaladores que quedaron de las descargas de juegos. Lee el disco: en IO. */
internal fun MotoresJuegos.instaladoresBajados(): List<InstaladorBajado> {
    val j = biblioteca.juegos
    val propias = carpetasPropias()
    return InstaladoresBajados.buscar(
        File(descargas.carpetaJuegos),
        descargas.trabajos.map { d -> DescargaHecha(d.folder, d.files, descargas.nombreJuego(d.title), d.installer, enCurso = d.state.active || d.state == DownloadState.QUEUED || d.state == DownloadState.PAUSED) },
        enUso = j.mapNotNull { it.exePath }.toSet(), instalados = j.mapNotNull { it.installDir }, propias = propias.map { it.toFile() },
    )
}

/** Por qué [q] no se puede borrar ahora (null: sí se puede). */
private fun noAhora(q: QueOcupa, actualizacion: EstadoActualizacion?, vista: Boolean): String? = when {
    q == QueOcupa.Peliculas && vista -> "Ya viste algo desde que abriste AIO y puede estar en uso: cierra AIO, ábrela y bórralo antes de ver otra cosa."
    q == QueOcupa.Actualizaciones && (actualizacion is EstadoActualizacion.Descargando || actualizacion is EstadoActualizacion.Preparando || actualizacion is EstadoActualizacion.Reiniciando) -> "Se está descargando una versión nueva."
    else -> null
}

/**
 * Almacenamiento con lo de verdad: cuánto ocupa cada cosa y borrarla, los instaladores de juegos, el límite de las imágenes, y cambiar
 * la carpeta principal (como en el asistente: crea Juegos, Música y Respaldos y muda la música) o abrir cada una.
 */
@Composable
internal fun carpetasVivas(estado: EstadoAio, motores: MotoresJuegos, musica: com.aio.musica.MotorMusica?, estadoCine: com.aio.cine.EstadoCine): ContenidoPagina {
    val visto = estado.ajustes.visto(PaginaAjustes.Carpetas)
    var version by remember { mutableStateOf(0) }
    var avisoPrincipal by remember { mutableStateOf<String?>(null) }
    var borrando by remember { mutableStateOf(false) }
    val alcance = rememberCoroutineScope()
    val actualizador = com.aio.actualizar.LocalActualizador.current
    val raiz = motores.biblioteca.carpetas.root
    val rutas = listOf(
        Triple("Datos de AIO", "Ajustes y lo que AIO guarda", Rutas.datos.toPath()),
        Triple("Juegos", "Tu biblioteca, portadas elegidas, sonidos y fuentes", raiz),
        Triple("Descargas de juegos", "Donde se guardan los juegos que bajas", Paths.get(motores.descargas.carpetaJuegos)),
    )
    val lugares = remember(motores) { LugaresAio(if (estado.persistir) Rutas.datos else raiz.toFile(), raiz.toFile(), if (estado.persistir) Rutas.nuvioCache else null) }
    // medir carpetas de juegos cuesta: no antes de llegar a este apartado
    val tamanos by produceState(List(rutas.size) { "…" }, version, visto) {
        if (!visto) return@produceState
        value = withContext(Dispatchers.IO) {
            rutas.map { (_, _, r) -> (if (Files.isDirectory(r)) tamanoCarpeta(r) else 0L)?.let { textoDeEspacio(it) } ?: "—" }
        }
    }
    val medidas by produceState<Map<QueOcupa, Long>>(emptyMap(), version, visto) {
        if (!visto) return@produceState
        value = withContext(Dispatchers.IO) { QueOcupa.entries.associateWith { lugares.ocupa(it) } }
    }
    val instaladores by produceState<List<InstaladorBajado>?>(null, version, visto, motores.biblioteca.juegos.size) {
        if (!visto) return@produceState
        value = withContext(Dispatchers.IO) { motores.instaladoresBajados() }
    }
    fun borrar(alTerminar: () -> Unit = {}, que: () -> Long) {
        if (borrando) return
        borrando = true
        alcance.launch {
            val n = withContext(Dispatchers.IO) { que() }
            alTerminar()
            liberadoEnTotal += n
            borrando = false
            version++
        }
    }
    return com.aio.configuracion.apartadoCarpetas(
        rutas.mapIndexed { i, (t, e, r) -> CarpetaAio(t, e, r.toString(), tamanos[i]) },
        DatosEspacio(
            QueOcupa.entries.map { ParteDeEspacio(it, medidas[it], noAhora(it, actualizador?.estado, estadoCine.seReprodujo)) },
            instaladores, if (liberadoEnTotal > 0) "Se liberaron ${textoDeEspacio(liberadoEnTotal)}" else null, borrando,
        ),
        motores.ajustes.coverCacheMb,
        alAbrir = { i -> runCatching { Files.createDirectories(rutas[i].third); java.awt.Desktop.getDesktop().open(rutas[i].third.toFile()) } },
        alCambiarLimite = { mb ->
            motores.ajustes.coverCacheMb = mb
            version++
            alcance.launch(Dispatchers.IO) {
                motores.recortarImagenes(motores.ajustes.coverCacheMb * 1_048_576L)
                withContext(Dispatchers.Main) { version++ }
            }
        },
        acciones = AccionesEspacio(
            alBorrar = { l ->
                val si = l.filter { noAhora(it, actualizador?.estado, estadoCine.seReprodujo) == null }
                if (QueOcupa.Datos in si) { motores.descubrir.olvidarConsultado(); motores.tienda.olvidar() }
                borrar({ if (QueOcupa.Actualizaciones in si) actualizador?.seBorro() }) {
                    val n = si.sumOf { lugares.borrar(it) }
                    if (QueOcupa.Datos in si) motores.biblioteca.arteConsolas.olvidar()
                    com.aio.ui.olvidarImagenes()
                    n
                }
            },
            // se vuelve a revisar lo que sigue siendo un instalador: pudo instalarse o agregarse a la biblioteca mientras tanto
            alBorrarInstaladores = { l -> borrar { val ahora = motores.instaladoresBajados().map { it.archivo }.toSet(); l.filter { it.archivo in ahora }.sumOf { x -> if (LugaresAio.borrarArchivo(x.archivo)) x.bytes else 0L } } },
        ),
        principal = estado.generales.carpetaPrincipal,
        avisoPrincipal = avisoPrincipal,
        alCambiarPrincipal = {
            com.aio.sistema.VentanasNativas.carpeta("Elegir la carpeta principal", estado.generales.carpetaPrincipal) { f ->
                val nueva = f.toPath()
                val musicaNueva = aplicarCarpetaPrincipal(nueva, motores, estado)
                avisoPrincipal = "Listo: $nueva. La música se está mudando a su carpeta Música."
                version++
                if (musica != null) alcance.launch {
                    musica.moverCarpeta(musicaNueva.toString())?.let { avisoPrincipal = "Listo: $nueva. La música no se pudo mudar: $it" }
                        ?: run { avisoPrincipal = "Listo: $nueva" }
                }
            }
        },
    )
}
