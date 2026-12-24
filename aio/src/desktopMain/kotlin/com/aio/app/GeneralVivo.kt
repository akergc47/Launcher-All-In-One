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

/** Lo elegido en Exportar e Importar configuración. Las contraseñas solo están aquí, mientras se ve Configuración. */
private class EstadoConfig {
    var exportar by mutableStateOf(com.aio.datos.ParteConfig.entries.filterNot { it.delicada }.toSet())
    var conContrasena by mutableStateOf(false)
    var contrasena by mutableStateOf("")
    var repetida by mutableStateOf("")
    var avisoExportar by mutableStateOf<String?>(null)
    var archivo by mutableStateOf<File?>(null)
    var paquete by mutableStateOf<com.aio.datos.PaqueteConfig?>(null)
    var importar by mutableStateOf<Set<com.aio.datos.ParteConfig>>(emptySet())
    var modo by mutableStateOf(com.aio.datos.ModoImportar.Combinar)
    var pideContrasena by mutableStateOf(false)
    var contrasenaImportar by mutableStateOf("")
    var avisoImportar by mutableStateOf<String?>(null)
    var ocupado by mutableStateOf(false)
}

/** Sistema › Respaldo y configuración. */
@Composable
internal fun respaldoVivo(estado: EstadoAio): ContenidoPagina {
    val g = estado.generales
    val alcance = rememberCoroutineScope()
    var aviso by remember { mutableStateOf<String?>(null) }
    var refrescar by remember { mutableIntStateOf(0) }
    val datos = estado.carpetaDatos
    val pendiente = remember(refrescar) { Respaldo.hayPendiente(datos) }
    // ── La configuración en un archivo
    val c = remember { EstadoConfig() }
    val motor = remember(datos) { com.aio.datos.ConfiguracionAio(datos, estado.carpetaNuvio) }
    val visto = estado.ajustes.visto(com.aio.configuracion.PaginaAjustes.Respaldo)
    val hay by produceState(emptyMap<com.aio.datos.ParteConfig, String>(), visto, estado.ajustes.paneles.size, refrescar) {
        if (visto) value = withContext(Dispatchers.IO) { runCatching { motor.actual() }.getOrNull()?.let { a -> a.partes.keys.associateWith { a.resumen(it) } }.orEmpty() }
    }
    val lista = remember(refrescar) { com.aio.datos.ConfiguracionPendiente.hay(datos) }
    val deshacer = remember(refrescar) { com.aio.datos.ConfiguracionPendiente.sePuedeDeshacer(datos) }
    val resultado = remember { com.aio.datos.ConfiguracionPendiente.ultimoResultado(datos) }
    val cerrarAio = LocalCerrarAio.current
    val programa = remember { if (estado.persistir) com.aio.sistema.Reinicio.programa() else null }
    fun abrir(f: File, clave: String?) {
        c.ocupado = true; c.archivo = f; c.paquete = null; c.avisoImportar = null
        alcance.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    if (f.length() > com.aio.datos.ConfiguracionAio.MaximoBytes) throw com.aio.datos.ErrorConfig(com.aio.datos.ErrorConfig.Motivo.Danado, "El archivo es demasiado grande para ser una configuración.")
                    com.aio.datos.ConfiguracionAio.leer(f.readText(), clave)
                }
            }
            c.ocupado = false
            r.onSuccess { p ->
                c.paquete = p; c.pideContrasena = false; c.contrasenaImportar = ""
                c.importar = p.partes.keys
                val fecha = p.creado.take(10).ifEmpty { null }
                c.avisoImportar = listOfNotNull(
                    fecha?.let { "Se hizo el $it." }, "Lo hizo un AIO más nuevo: lo que este no conoce no se pone.".takeIf { p.masNuevo },
                    "Si no lo hiciste tú, revisa las fuentes, complementos y plugins: solo pon los de alguien de confianza.".takeIf { p.partes.keys.any { it in setOf(com.aio.datos.ParteConfig.Fuentes, com.aio.datos.ParteConfig.Complementos, com.aio.datos.ParteConfig.Plugins) } },
                ).joinToString(" ").ifEmpty { null }
            }.onFailure { e ->
                val pide = (e as? com.aio.datos.ErrorConfig)?.motivo
                c.pideContrasena = pide == com.aio.datos.ErrorConfig.Motivo.PideContrasena || pide == com.aio.datos.ErrorConfig.Motivo.ContrasenaMala
                c.avisoImportar = if (e is com.aio.datos.ErrorConfig) e.message else "No se pudo leer ese archivo. No se cambió nada."
            }
        }
    }
    val inicio = (g.carpetaPrincipal?.let { File(it, "Respaldos") }?.takeIf { it.isDirectory } ?: com.aio.juegos.motor.WinEnv.documents.toFile()).takeIf { it.isDirectory }
    val config = com.aio.configuracion.DatosConfig(
        hay, c.exportar, c.conContrasena, c.contrasena, c.repetida, c.avisoExportar, c.archivo?.name, c.paquete?.let { p -> p.partes.keys.associateWith { p.resumen(it) } }, c.importar, c.modo,
        c.pideContrasena, c.contrasenaImportar, c.avisoImportar ?: if (lista) null else resultado, lista, deshacer, programa != null, c.ocupado,
    )
    fun reiniciar() { if (programa != null && com.aio.sistema.Reinicio.programar(programa)) cerrarAio() }
    return com.aio.configuracion.apartadoRespaldo(
        DatosRespaldo(aviso, pendiente, config),
        AccionesRespaldo(
            alExportar = {
                val destino = elegirDestinoRespaldo(g.carpetaPrincipal)
                if (destino != null) {
                    aviso = "Guardando el respaldo…"
                    alcance.launch {
                        aviso = withContext(Dispatchers.IO) {
                            runCatching { Respaldo.exportar(datos, destino) }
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
                        !Respaldo.programarImportacion(datos, f) -> "No se pudo preparar el respaldo."
                        else -> "Listo: cierra AIO y ábrela de nuevo para poner ese respaldo. Antes se guarda lo que tienes ahora."
                    }
                    refrescar++
                }
            },
            alCancelarImportacion = { Respaldo.cancelarPendiente(datos); aviso = "Importación cancelada."; refrescar++ },
            config = com.aio.configuracion.AccionesConfig(
                alMarcarExportar = { p -> c.exportar = if (p in c.exportar) c.exportar - p else c.exportar + p; c.avisoExportar = null },
                alPonerContrasena = { c.conContrasena = it; c.contrasena = ""; c.repetida = "" },
                alEscribirContrasena = { c.contrasena = it }, alRepetir = { c.repetida = it },
                alExportar = {
                    estado.explorador = com.aio.juegos.EstadoExplorador(com.aio.juegos.QueElegir.GuardarEn, inicio) { carpeta ->
                        estado.explorador = null
                        val partes = c.exportar; val clave = c.contrasena.takeIf { c.conContrasena }
                        c.ocupado = true
                        alcance.launch {
                            val r = withContext(Dispatchers.IO) { runCatching { File(carpeta, com.aio.datos.ConfiguracionAio.nombreSugerido()).also { com.aio.datos.ConfiguracionAio.escribir(it, motor.exportar(partes, clave).toByteArray()) } } }
                            c.ocupado = false
                            r.onSuccess { c.contrasena = ""; c.repetida = ""; c.conContrasena = false }
                            c.avisoExportar = r.fold({ "Listo: ${it.path}" }, { "No se pudo guardar ahí (${it.message ?: "error"}). Elige otra carpeta." })
                        }
                    }
                },
                alElegirArchivo = { estado.explorador = com.aio.juegos.EstadoExplorador(com.aio.juegos.QueElegir.Configuracion, inicio) { f -> estado.explorador = null; c.pideContrasena = false; abrir(f, null) } },
                alEscribirContrasenaImportar = { c.contrasenaImportar = it },
                alAbrirConContrasena = { c.archivo?.let { abrir(it, c.contrasenaImportar) } },
                alMarcarImportar = { p -> c.importar = if (p in c.importar) c.importar - p else c.importar + p },
                alCambiarModo = { c.modo = it },
                alImportar = {
                    c.paquete?.let { p ->
                        val r = runCatching { com.aio.datos.ConfiguracionPendiente.programar(datos, p, c.importar, c.modo) }
                        if (r.isSuccess) { c.paquete = null; c.archivo = null; c.avisoImportar = null } else c.avisoImportar = "No se pudo preparar la importación: ${r.exceptionOrNull()?.message}"
                        refrescar++
                    }
                },
                alCancelar = { com.aio.datos.ConfiguracionPendiente.cancelar(datos); c.avisoImportar = "Importación cancelada: nada cambió."; refrescar++ },
                alDeshacer = { com.aio.datos.ConfiguracionPendiente.programarDeshacer(datos); refrescar++; reiniciar() },
                alReiniciar = ::reiniciar,
            ),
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
