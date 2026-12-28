package com.aio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aio.configuracion.AccionesFuentes
import com.aio.configuracion.AjustesAlDescargar
import com.aio.configuracion.EstadoPaginaFuentes
import com.aio.configuracion.FuenteAjuste
import com.aio.configuracion.ContenidoPagina
import com.aio.configuracion.apartadoFuentes
import com.aio.juegos.VistaCatalogo
import com.aio.juegos.motor.DownloadSource
import com.aio.juegos.motor.SourceTrust
import com.aio.juegos.numeroConEspacios

/** «2 431 juegos · hace 3 h», «No se pudo leer» o «Sin leer todavía». */
internal fun detalleFuente(f: DownloadSource, ahora: Long = System.currentTimeMillis()): String = when {
    f.error != null -> "No se pudo leer"
    f.lastSyncMs == null -> "Sin leer todavía"
    else -> "${numeroConEspacios(f.count)} juegos · ${VistaCatalogo.haceCuanto(ahora - f.lastSyncMs)}"
}

/**
 * Configuración › Juegos › Descargas de otras fuentes con tus fuentes y los ajustes de descarga de verdad.
 */
@Composable
internal fun fuentesVivas(app: EstadoAio, m: MotoresJuegos): ContenidoPagina {
    val md = m.descubrir
    androidx.compose.runtime.LaunchedEffect(m) { m.abrirFuentes() }
    val dl = m.descargas
    val estado = remember { EstadoPaginaFuentes() }
    // los ajustes de descarga se leen del archivo: esto vuelve a dibujar la página al cambiarlos
    var version by remember { mutableIntStateOf(0) }
    val ajustes = remember(version, dl.carpetaJuegos) { AjustesAlDescargar(dl.carpetaJuegos, dl.ajustes.maxConcurrent, dl.ajustes.autoExtract) }
    val fuentes = md.fuentes.map { f ->
        FuenteAjuste(
            id = f.id, nombre = f.name, direccion = f.url.orEmpty(), detalle = detalleFuente(f), error = f.error != null,
            activa = f.enabled, informe = md.informes[f.id] ?: f.error, confianza = f.trust.ordinal, favorita = f.favorite,
        )
    }
    return apartadoFuentes(
        fuentes, ajustes,
        estado,
        AccionesFuentes(
            alAgregar = { md.agregarFuente(it) },
            alElegirArchivo = { poner -> com.aio.sistema.VentanasNativas.archivo("Elige la lista JSON de la fuente", listOf("json")) { poner(it.absolutePath) } },
            alActualizarTodas = { md.sincronizar() },
            alActivar = { f, b -> md.activarFuente(f.id, b) },
            alActualizar = { md.sincronizar(solo = it.id) },
            alQuitar = { md.quitarFuente(it.id) },
            alConfianza = { f, n -> md.cambiarConfianza(f.id, SourceTrust.entries[n]) },
            alFavorita = { md.alternarFavorita(it.id) },
            alCambiarCarpeta = {
                com.aio.sistema.VentanasNativas.carpeta("Carpeta de juegos", dl.carpetaJuegos) { dl.ajustes.folder = it.absolutePath; version++ }
            },
            alCambiarALaVez = { dl.ajustes.maxConcurrent = it; version++ },
            alExtraer = { b -> dl.ajustes.autoExtract = b; dl.ajustes.deleteArchives = b; version++ },
            alCerrarPanel = { app.ajustes.cerrarPanel() },
        ),
        ocupado = md.actualizando,
        p = m.preferencias,
    )
}
