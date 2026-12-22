package com.aio.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.aio.configuracion.AccionesRespaldo
import com.aio.configuracion.AccionesVideoInicio
import com.aio.configuracion.DatosRespaldo
import com.aio.configuracion.DatosVideoInicio
import com.aio.configuracion.ContenidoPagina
import com.aio.datos.Respaldo
import com.aio.datos.Rutas
import com.aio.sistema.Hora
import com.aio.sistema.InicioConWindows
import com.aio.video.MiniaturasVideo
import com.aio.video.VideosInicio
import com.aio.video.VistaVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalTime

/** Pantalla y sonido › Color, fondo y hora. «Otro color» abre el selector de colores de Windows (como en el asistente). */
@Composable
internal fun aspectoVivo(estado: EstadoAio): ContenidoPagina {
    val g = estado.generales
    return com.aio.configuracion.apartadoAspecto(
        estado.acento, g.negroPuro, g.textoGrande, g.formatoHora, Hora.texto(g.formatoHora, LocalTime.now()),
        com.aio.configuracion.AccionesAspecto(
            alElegirColor = { estado.acento = it; estado.guardar() },
            alElegirColorPropio = {
                val a = estado.acento
                val elegido = runCatching {
                    if (java.awt.GraphicsEnvironment.isHeadless()) null
                    else javax.swing.JColorChooser.showDialog(null, "Color principal", java.awt.Color(a.toArgb()))
                }.getOrNull()
                if (elegido != null) { estado.acento = Color(elegido.red, elegido.green, elegido.blue); estado.guardar() }
            },
            alElegirFondo = { g.negroPuro = it; estado.guardar() },
            alCambiarTextoGrande = { g.textoGrande = it; estado.guardar() },
            alCambiarFormatoHora = { g.formatoHora = it; estado.guardar() },
        ),
    )
}

/** Sistema › Inicio con Windows (clave Run del usuario). El registro se lee aparte: aquí ya se está dibujando la lista. */
@Composable
internal fun inicioConWindowsVivo(): ContenidoPagina {
    var version by remember { mutableIntStateOf(0) }
    val estado by produceState<InicioConWindows.Estado?>(null, version) { value = withContext(Dispatchers.IO) { InicioConWindows.estado() } }
    return com.aio.configuracion.apartadoInicioConWindows(estado, remember { InicioConWindows.programa() }) { encender ->
        InicioConWindows.poner(encender)
        version++
    }
}

/** Pantalla y sonido › Video de inicio. [probar] reproduce un video ahora; [visto]: ya se llegó a este apartado (hasta entonces no se sacan miniaturas). */
@Composable
internal fun videoInicioVivo(estado: EstadoAio, visto: Boolean, rutaLibmpv: () -> String?, probar: (File) -> Unit): ContenidoPagina {
    val g = estado.generales
    val carpeta = VideosInicio.carpeta(g.carpetaPrincipal)
    var version by remember { mutableIntStateOf(0) }
    val archivos = remember(version, carpeta.path) { VideosInicio.listar(carpeta) }
    val miniaturas = remember { MiniaturasVideo(rutaLibmpv) }
    // primero la lista sin miniaturas; luego, una por una, las que ya estaban guardadas o se sacan ahora
    val vistas by produceState(archivos.map { VistaVideo(it, 0, null) }, archivos, visto) {
        if (!visto) { value = archivos.map { VistaVideo(it, 0, null) }; return@produceState }
        value = archivos.map { miniaturas.guardada(it) ?: VistaVideo(it, 0, null) }
        for (a in archivos) {
            if (value.firstOrNull { it.archivo == a }?.duracionMs?.let { it > 0 } == true) continue
            val v = withContext(Dispatchers.IO) { miniaturas.sacar(a) }
            value = value.map { if (it.archivo == a) v else it }
        }
    }
    val elegido = g.videoElegido?.takeIf { n -> archivos.any { it.name == n } } ?: archivos.firstOrNull()?.name
    return com.aio.configuracion.apartadoVideoInicio(
        DatosVideoInicio(g.videoActivo, g.videoAleatorio, g.videoVolumen, g.videoMensaje, carpeta.path, vistas, elegido),
        AccionesVideoInicio(
            alCambiarActivo = { g.videoActivo = it; estado.guardar() },
            alCambiarAleatorio = { g.videoAleatorio = it; estado.guardar() },
            alCambiarVolumen = { g.videoVolumen = it; estado.guardar() },
            alCambiarMensaje = { g.videoMensaje = it; estado.guardar() },
            alSubir = {
                elegirArchivo("Elegir un video de inicio", VideosInicio.extensiones)?.let { VideosInicio.agregar(carpeta, it) }?.let {
                    g.videoElegido = it.name; estado.guardar(); version++
                }
            },
            alProbar = { archivos.firstOrNull { it.name == elegido }?.let(probar) },
            alElegir = { g.videoElegido = it.archivo.name; estado.guardar() },
        ),
    )
}

/** Sistema › Respaldo. */
@Composable
internal fun respaldoVivo(estado: EstadoAio): ContenidoPagina {
    val g = estado.generales
    val alcance = rememberCoroutineScope()
    var aviso by remember { mutableStateOf<String?>(null) }
    var refrescar by remember { mutableIntStateOf(0) }
    val pendiente = remember(refrescar) { Respaldo.hayPendiente(Rutas.datos) }
    return com.aio.configuracion.apartadoRespaldo(
        DatosRespaldo(aviso, pendiente),
        AccionesRespaldo(
            alExportar = {
                val destino = elegirDestinoRespaldo(g.carpetaPrincipal)
                if (destino != null) {
                    aviso = "Guardando el respaldo…"
                    alcance.launch {
                        aviso = withContext(Dispatchers.IO) {
                            runCatching { Respaldo.exportar(Rutas.datos, destino) }
                                .map { "Listo: ${destino.name} · ${it.archivos} archivos · ${tamanoCorto(it.bytes)}" }
                                .getOrElse { "No se pudo guardar el respaldo: ${it.message ?: "error"}" }
                        }
                    }
                }
            },
            alImportar = {
                val f = elegirArchivo("Respaldo de AIO", listOf("zip"))?.toFile()
                if (f != null) {
                    aviso = when {
                        !Respaldo.esRespaldo(f) -> "Ese archivo no es un respaldo de AIO."
                        !Respaldo.programarImportacion(Rutas.datos, f) -> "No se pudo preparar el respaldo."
                        else -> "Listo: cierra AIO y ábrela de nuevo para poner ese respaldo. Antes se guarda lo que tienes ahora."
                    }
                    refrescar++
                }
            },
            alCancelarImportacion = { Respaldo.cancelarPendiente(Rutas.datos); aviso = "Importación cancelada."; refrescar++ },
        ),
    )
}

/** Dónde guardar el respaldo (null si se cancela): por defecto en Respaldos de la carpeta principal o en Documentos. */
private fun elegirDestinoRespaldo(principal: String?): File? = runCatching {
    val d = java.awt.FileDialog(null as java.awt.Frame?, "Guardar respaldo de AIO", java.awt.FileDialog.SAVE)
    d.directory = (principal?.let { File(it, "Respaldos") }?.takeIf { it.isDirectory } ?: com.aio.juegos.motor.WinEnv.documents.toFile()).path
    d.file = Respaldo.nombreSugerido()
    d.isVisible = true
    val nombre = d.file ?: return null
    File(d.directory, if (nombre.endsWith(".zip", ignoreCase = true)) nombre else "$nombre.zip")
}.getOrNull()

private fun tamanoCorto(bytes: Long): String {
    val mb = bytes / 1_048_576.0
    return if (mb >= 1024) "%.1f GB".format(java.util.Locale.US, mb / 1024) else "%.1f MB".format(java.util.Locale.US, mb)
}
