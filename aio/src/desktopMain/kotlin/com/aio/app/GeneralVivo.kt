package com.aio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.aio.configuracion.AccionesRendimiento
import com.aio.configuracion.AccionesRespaldo
import com.aio.configuracion.AccionesVideoInicio
import com.aio.configuracion.DatosRendimiento
import com.aio.configuracion.DatosRespaldo
import com.aio.configuracion.DatosVideoInicio
import com.aio.configuracion.PaginaActualizacionesRespaldo
import com.aio.configuracion.PaginaIdiomaRegion
import com.aio.configuracion.PaginaInicioConWindows
import com.aio.configuracion.PaginaRendimientoAhorro
import com.aio.configuracion.PaginaVideoInicio
import com.aio.configuracion.SeccionAjustes
import com.aio.datos.Respaldo
import com.aio.datos.Rutas
import com.aio.juegos.Transiciones
import com.aio.juegos.siguienteVolumen
import com.aio.musica.MotorMusica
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

/** La página del proyecto en GitHub (público; todavía sin versiones publicadas). */
internal const val EnlaceProyecto = "https://github.com/akergc47/Launcher-All-In-One"

/** Configuración › General › Idioma y región. */
@Composable
internal fun PaginaIdiomaRegionViva(estado: EstadoAio, musica: MotorMusica?) {
    val g = estado.generales
    val ahora = Hora.texto(g.formatoHora, LocalTime.now())
    val letras = musica?.ajustes?.let { a ->
        if (!a.traduccion) "Apagada" else com.aio.musica.Idiomas.firstOrNull { it.first == a.idiomaTraduccion }?.second ?: a.idiomaTraduccion
    }
    PaginaIdiomaRegion(
        g.formatoHora, ahora, letras,
        alCambiarFormato = {
            g.formatoHora = FormatoHora.entries[(g.formatoHora.ordinal + 1) % FormatoHora.entries.size]
            estado.guardar()
        },
        alAbrirLetras = {
            estado.seccionAjustes = SeccionAjustes.Musica
            estado.entradaAjustes = 2
        },
    )
}

/** Configuración › General › Inicio con Windows (clave Run del usuario). */
@Composable
internal fun PaginaInicioConWindowsViva() {
    var version by remember { mutableIntStateOf(0) }
    val estado = remember(version) { InicioConWindows.estado() }
    PaginaInicioConWindows(estado, InicioConWindows.programa()) { encender ->
        InicioConWindows.poner(encender)
        version++
    }
}

/** Configuración › General › Rendimiento y ahorro (los mismos ajustes que en Apariencia y en Juegos). */
@Composable
internal fun PaginaRendimientoAhorroViva(estado: EstadoAio, motores: MotoresJuegos) {
    val p = motores.preferencias
    val g = estado.generales
    val a = estado.apariencia
    PaginaRendimientoAhorro(
        DatosRendimiento(a.solidoSinCargador, a.pausarEnJuego, p.reducirSinCargador, p.transiciones.titulo, p.minimizarAlJugar, p.volverAlSalir, g.prioridadBajaEnJuego),
        AccionesRendimiento(
            alCambiarSolido = { estado.apariencia = a.copy(solidoSinCargador = it); estado.guardar() },
            alCambiarPausarEfecto = { estado.apariencia = a.copy(pausarEnJuego = it); estado.guardar() },
            alCambiarReducir = { p.reducirSinCargador = it },
            alCambiarTransiciones = { p.transiciones = com.aio.configuracion.siguiente(p.transiciones, Transiciones.entries) },
            alCambiarMinimizar = { p.minimizarAlJugar = it },
            alCambiarVolver = { p.volverAlSalir = it },
            alCambiarPrioridad = { g.prioridadBajaEnJuego = it; estado.guardar() },
        ),
    )
}

/** Configuración › General › Video de inicio. [probar] reproduce un video ahora. */
@Composable
internal fun PaginaVideoInicioViva(estado: EstadoAio, rutaLibmpv: () -> String?, probar: (File) -> Unit) {
    val g = estado.generales
    val carpeta = VideosInicio.carpeta(g.carpetaPrincipal)
    var version by remember { mutableIntStateOf(0) }
    val archivos = remember(version, carpeta.path) { VideosInicio.listar(carpeta) }
    val miniaturas = remember { MiniaturasVideo(rutaLibmpv) }
    // primero la lista sin miniaturas; luego, una por una, las que ya estaban guardadas o se sacan ahora
    val vistas by produceState(archivos.map { VistaVideo(it, 0, null) }, archivos) {
        value = archivos.map { miniaturas.guardada(it) ?: VistaVideo(it, 0, null) }
        for (a in archivos) {
            if (value.firstOrNull { it.archivo == a }?.duracionMs?.let { it > 0 } == true) continue
            val v = withContext(Dispatchers.IO) { miniaturas.sacar(a) }
            value = value.map { if (it.archivo == a) v else it }
        }
    }
    val elegido = g.videoElegido?.takeIf { n -> archivos.any { it.name == n } } ?: archivos.firstOrNull()?.name
    PaginaVideoInicio(
        DatosVideoInicio(g.videoActivo, g.videoAleatorio, g.videoVolumen, g.videoMensaje, carpeta.path, vistas, elegido),
        AccionesVideoInicio(
            alCambiarActivo = { g.videoActivo = it; estado.guardar() },
            alCambiarAleatorio = { g.videoAleatorio = it; estado.guardar() },
            alCambiarVolumen = { g.videoVolumen = siguienteVolumen(g.videoVolumen); estado.guardar() },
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

/** Configuración › General › Actualizaciones y respaldo. */
@Composable
internal fun PaginaRespaldoViva(estado: EstadoAio, version: String, abrirEnlace: (String) -> Unit) {
    val g = estado.generales
    val alcance = rememberCoroutineScope()
    var aviso by remember { mutableStateOf<String?>(null) }
    var refrescar by remember { mutableIntStateOf(0) }
    val pendiente = remember(refrescar) { Respaldo.hayPendiente(Rutas.datos) }
    PaginaActualizacionesRespaldo(
        DatosRespaldo(version.ifBlank { "sin número" }, aviso, pendiente, EnlaceProyecto),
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
            alAbrirProyecto = { abrirEnlace(EnlaceProyecto) },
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
