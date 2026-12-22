package com.aio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aio.configuracion.AccionesFuentes
import com.aio.configuracion.AjustesAlDescargar
import com.aio.configuracion.AlmacenClaves
import com.aio.configuracion.EstadoPaginaFuentes
import com.aio.configuracion.FuenteAjuste
import com.aio.configuracion.ContenidoPagina
import com.aio.configuracion.apartadoFuentes
import com.aio.configuracion.claveDe
import com.aio.configuracion.ServicioClave
import com.aio.configuracion.ServicioDescarga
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
 * Configuración › Juegos › Descargas de otras fuentes con tus fuentes, tus claves de TorBox, Real-Debrid y AllDebrid
 * (Conectar te lleva a su clave, en Cuentas) y los ajustes de descarga de verdad.
 */
@Composable
internal fun fuentesVivas(app: EstadoAio, m: MotoresJuegos): ContenidoPagina {
    val md = m.descubrir
    val dl = m.descargas
    val estado = remember { EstadoPaginaFuentes() }
    val claves = remember(AlmacenClaves.version) { AlmacenClaves.cargar() }
    // los ajustes de descarga se leen del archivo: esto vuelve a dibujar la página al cambiarlos
    var version by remember { mutableIntStateOf(0) }
    val ajustes = remember(version, dl.carpetaJuegos) { AjustesAlDescargar(dl.carpetaJuegos, dl.ajustes.maxConcurrent, dl.ajustes.autoExtract) }
    val fuentes = md.fuentes.map { f ->
        FuenteAjuste(
            id = f.id, nombre = f.name, direccion = f.url.orEmpty(), detalle = detalleFuente(f), error = f.error != null,
            activa = f.enabled, informe = md.informes[f.id] ?: f.error, confianza = f.trust.ordinal, favorita = f.favorite,
        )
    }
    val servicios = listOf(
        Triple(ServicioClave.TorBox, "TO", "descargas en la nube"),
        Triple(ServicioClave.RealDebrid, "RE", "enlaces y torrents en caché"),
        Triple(ServicioClave.AllDebrid, "AL", "enlaces y torrents en caché"),
    ).map { (s, siglas, que) -> ServicioDescarga(s, siglas, s.nombre, claves[s]?.valor?.isNotBlank() == true, que) }
    return apartadoFuentes(
        fuentes, servicios,
        ajustes,
        estado,
        AccionesFuentes(
            alAgregar = { md.agregarFuente(it) },
            alElegirArchivo = { elegirArchivoJson() },
            alActualizarTodas = { md.sincronizar() },
            alActivar = { f, b -> md.activarFuente(f.id, b) },
            alActualizar = { md.sincronizar(solo = it.id) },
            alQuitar = { md.quitarFuente(it.id) },
            alConfianza = { f, n -> md.cambiarConfianza(f.id, SourceTrust.entries[n]) },
            alFavorita = { md.alternarFavorita(it.id) },
            alConectar = { s ->
                app.abrirConfiguracion(com.aio.configuracion.PaginaAjustes.Claves, ajuste = claveDe(s.servicio))
                app.ajustes.abrirPanel()
            },
            alDesconectar = { s -> AlmacenClaves.guardar(claves - s.servicio) },
            alCambiarCarpeta = {
                elegirCarpeta(dl.carpetaJuegos)?.let { dl.ajustes.folder = it; version++ }
            },
            alCambiarALaVez = { dl.ajustes.maxConcurrent = it; version++ },
            alExtraer = { b -> dl.ajustes.autoExtract = b; dl.ajustes.deleteArchives = b; version++ },
            alCerrarPanel = { app.ajustes.cerrarPanel() },
        ),
        ocupado = md.actualizando,
    )
}

/** Elegir un archivo .json de la PC (ventana de Windows). */
private fun elegirArchivoJson(): String? = runCatching {
    val d = java.awt.FileDialog(null as java.awt.Frame?, "Elige la lista JSON de la fuente", java.awt.FileDialog.LOAD)
    d.setFilenameFilter { _, nombre -> nombre.endsWith(".json", ignoreCase = true) }
    d.file = "*.json"
    d.isVisible = true
    val f = d.file ?: return null
    java.io.File(d.directory, f).absolutePath
}.getOrNull()

/** Elegir una carpeta (para los juegos que bajas). */
private fun elegirCarpeta(actual: String): String? = runCatching {
    val c = javax.swing.JFileChooser(actual).apply {
        fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
        dialogTitle = "Carpeta de juegos"
    }
    if (c.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) c.selectedFile.absolutePath else null
}.getOrNull()
