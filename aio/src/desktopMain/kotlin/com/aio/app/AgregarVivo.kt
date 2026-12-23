package com.aio.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.aio.configuracion.AlmacenClaves
import com.aio.configuracion.ServicioClave
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.rememberMapaEnfoque
import com.aio.juegos.AccionesAgregar
import com.aio.juegos.AgregarJuegos
import com.aio.juegos.CalidadImagen
import com.aio.juegos.DatosAgregar
import com.aio.juegos.EdicionAgregar
import com.aio.juegos.EstadoExplorador
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.ExploradorArchivos
import com.aio.juegos.GuardarImagen
import com.aio.juegos.LosslessJuego
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.QueElegir
import com.aio.juegos.conImagenes
import com.aio.juegos.motor.ArtworkStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Locale
import kotlin.io.path.nameWithoutExtension

/** Abre la edición de «Agregar juegos» (o la que ya estaba abierta) y va a su pestaña. */
internal fun abrirAgregar(m: MotoresJuegos, estado: EstadoJuegos) {
    if (estado.agregar == null) {
        estado.agregar = EdicionAgregar({ AlmacenClaves.cargar()[ServicioClave.SteamGridDB]?.valor.orEmpty() }, enLinea = m.fichaEnLinea, proveedor = m.proveedorArte)
    }
    estado.pestana = PestanaJuegos.Agregar
}

/** Cierra la edición sin guardar (Cancelar) y vuelve a la Biblioteca. */
internal fun cerrarAgregar(estado: EstadoJuegos) {
    estado.agregar?.cerrar()
    estado.agregar = null
    estado.lossless = false
    if (estado.pestana == PestanaJuegos.Agregar) estado.pestana = PestanaJuegos.Biblioteca
}

/** La pestaña «Agregar juegos» con su edición: ejecutables, nombre e imágenes, y Agregar o Cancelar. */
@Composable
internal fun PestanaAgregar(app: EstadoAio, m: MotoresJuegos, estado: EstadoJuegos, e: EdicionAgregar, mod: Modifier, pedirNombre: androidx.compose.ui.focus.FocusRequester) {
    // las imágenes del juego que se ve se buscan solas (y las de otro tipo, al verlo)
    androidx.compose.runtime.LaunchedEffect(e, e.actual?.ruta, e.ui.tipo) { e.verImagenes() }
    fun explorar(que: QueElegir, alElegir: (Path) -> Unit) {
        e.explorador = EstadoExplorador(que, e.ultimaCarpeta?.toFile()) { f ->
            e.explorador = null
            e.ultimaCarpeta = (if (f.isDirectory) f else f.parentFile)?.toPath()
            alElegir(f.toPath())
        }
    }
    AgregarJuegos(
        DatosAgregar(e.programas, e.carpeta, e.escaneando, e.arte(), conLossless = e.actual?.ruta in e.lossless), e.ui, mod,
        AccionesAgregar(
            alCancelar = { cerrarAgregar(estado) },
            alGuardar = { guardarAgregados(m, estado, e) },
            alEscanear = {
                explorar(QueElegir.Carpeta) { dir -> e.escanear(dir, m.biblioteca.juegos.mapNotNull { it.exePath?.lowercase(Locale.ROOT) }.toSet()) }
            },
            alElegirEjecutable = { explorar(QueElegir.Ejecutable) { e.agregarEjecutable(it) } },
            alElegirPrograma = e::elegirPrograma,
            alMarcar = e::marcar,
            alCambiarNombre = e::cambiarNombre,
            alCambiarArgumentos = e::cambiarArgumentos,
            alElegirImagen = e::elegirImagen,
            alOtrasImagenes = e::otrasImagenes,
            alSubirImagen = { explorar(QueElegir.Imagen) { e.subir(it) } },
            // al volver se busca otra vez, ya con la clave
            alPonerClave = { e.olvidarBusquedas(); app.abrirConfiguracion(com.aio.configuracion.PaginaAjustes.Claves, ajuste = "clave:SteamGridDB") },
            alLossless = { if (e.actual != null) estado.lossless = true },
        ),
        pedirNombre,
    )
}

/** El explorador de archivos de «Agregar juegos», encima de todo Juegos. */
@Composable
internal fun ExploradorDeAgregar(e: EdicionAgregar) {
    val x = e.explorador ?: return
    ExploradorArchivos(
        x, alCerrar = { e.explorador = null },
        alVentana = { (if (x.que == QueElegir.Carpeta) elegirCarpeta(x.que.titulo, x.carpeta?.path) else elegirArchivo(x.que.titulo, x.que.extensiones))?.let { x.alElegir(it.toFile()) } },
    )
}

/**
 * Agregar: a la biblioteca los juegos marcados, cada uno con sus imágenes (las elegidas o las primeras que se encontraron) y con
 * Lossless Scaling si lo activaste. Las que no se vieron, AIO las busca solo.
 */
internal fun guardarAgregados(m: MotoresJuegos, estado: EstadoJuegos, e: EdicionAgregar) {
    val marcados = e.marcados
    if (marcados.isEmpty()) {
        estado.aviso = if (e.programas.isEmpty()) "Primero elige el ejecutable de un juego." else "Marca al menos un juego para agregarlo."
        return
    }
    val elegidas = marcados.associate { it.ruta to e.imagenesDe(it.ruta) }
    val lossless = e.lossless
    val store = ArtworkStore(m.biblioteca.carpetas.artwork)
    cerrarAgregar(estado)
    fun cuantos(n: Int) = "$n ${if (n == 1) "juego" else "juegos"}"
    estado.aviso = "Agregando ${cuantos(marcados.size)} a tu biblioteca…"
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        var sinBajar = 0
        for (p in marcados) {
            val exe = Paths.get(p.ruta)
            val g = withContext(Dispatchers.Main) {
                m.biblioteca.agregar(p.nombre.trim().ifBlank { exe.nameWithoutExtension }, exe, p.argumentos.trim(), esJuego = !p.noEsJuego)
            }
            val imagenes = elegidas[p.ruta].orEmpty().mapNotNull { (t, c) ->
                runCatching { t to GuardarImagen.guardar(c, g.id, CalidadImagen.Buena, store) }.onFailure { sinBajar++ }.getOrNull()
            }.toMap()
            withContext(Dispatchers.Main) {
                m.biblioteca.juego(g.id)?.let { actual ->
                    var nuevo = actual.conImagenes(imagenes)
                    if (p.ruta in lossless) nuevo = nuevo.copy(losslessOnLaunch = true)
                    if (nuevo != actual) m.biblioteca.actualizar(nuevo)
                }
            }
        }
        withContext(Dispatchers.Main) {
            estado.aviso = "Listo: agregamos ${cuantos(marcados.size)} a tu biblioteca." +
                if (sinBajar > 0) " ${if (sinBajar == 1) "Una imagen no se pudo" else "$sinBajar imágenes no se pudieron"} descargar: ponla desde su página, en «Portadas»." else ""
        }
    }
}

/** «Lossless Scaling para este juego» encima de Juegos, para el programa en edición (B o Volver regresan). */
@Composable
internal fun PantallaLossless(m: MotoresJuegos, estado: EstadoJuegos, e: EdicionAgregar) {
    val ruta = e.actual?.ruta ?: return
    val mapa = rememberMapaEnfoque()
    val focoRaiz = LocalFocoRaiz.current
    fun cerrar() {
        runCatching { focoRaiz?.requestFocus() }
        estado.lossless = false
    }
    ManejarMapa(mapa) { ev ->
        if (ev.tipo == TipoEvento.Pulsar && ev.boton == Boton.B) { cerrar(); true } else false
    }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        LosslessJuego(
            activo = ruta in e.lossless,
            modifier = Modifier.fillMaxSize(),
            atajo = textoAtajo(m.preferencias.atajoLossless),
            alCambiar = { si -> e.lossless = if (si) e.lossless + ruta else e.lossless - ruta },
            alVolver = { cerrar() },
            alListo = { cerrar() },
        )
    }
}

/** «ctrl+alt+s» → «Ctrl+Alt+S». */
internal fun textoAtajo(combo: String): String =
    combo.split('+').joinToString("+") { p -> p.trim().replaceFirstChar { it.titlecase(Locale.ROOT) }.let { if (it.length == 1) it.uppercase(Locale.ROOT) else it } }

/** Elegir un archivo de los tipos [extensiones] (null si se cancela). */
internal fun elegirArchivo(titulo: String, extensiones: List<String>): Path? = runCatching {
    val d = java.awt.FileDialog(null as java.awt.Frame?, titulo, java.awt.FileDialog.LOAD)
    d.setFilenameFilter { _, nombre -> extensiones.any { nombre.endsWith(".$it", ignoreCase = true) } }
    d.file = extensiones.joinToString(";") { "*.$it" }
    d.isVisible = true
    val f = d.file ?: return null
    Paths.get(d.directory, f)
}.getOrNull()

/** Elegir una carpeta (null si se cancela). */
internal fun elegirCarpeta(titulo: String, actual: String?): Path? = runCatching {
    val c = javax.swing.JFileChooser(actual).apply {
        fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
        dialogTitle = titulo
    }
    if (c.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) c.selectedFile.toPath() else null
}.getOrNull()
