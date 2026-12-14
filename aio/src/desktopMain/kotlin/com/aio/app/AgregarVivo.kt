package com.aio.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import com.aio.configuracion.AlmacenClaves
import com.aio.configuracion.SeccionAjustes
import com.aio.configuracion.ServicioClave
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.rememberMapaEnfoque
import com.aio.juegos.AccionesAgregar
import com.aio.juegos.AgregarJuegos
import com.aio.juegos.EdicionAgregar
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.GuardarImagen
import com.aio.juegos.LosslessJuego
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.conImagenes
import com.aio.juegos.motor.ArtworkStore
import com.aio.juegos.motor.tiendas.ExeHeuristics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Locale
import kotlin.io.path.nameWithoutExtension

/** Abre la edición de «Agregar» (o la que ya estaba abierta) y va a su pestaña. */
internal fun abrirAgregar(m: MotoresJuegos, estado: EstadoJuegos) {
    if (estado.agregar == null) {
        estado.agregar = EdicionAgregar({ AlmacenClaves.cargar()[ServicioClave.SteamGridDB]?.valor.orEmpty() }, enLinea = m.enLinea)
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

/** «Juegos\Hades II»… «48 MB». */
private fun megas(bytes: Long): String = "${Math.round(bytes / 1_048_576.0)} MB"

/** La pestaña Agregar con su edición: elegir carpeta, ejecutables e imágenes, y Guardar o Cancelar. */
@Composable
internal fun PestanaAgregar(app: EstadoAio, m: MotoresJuegos, estado: EstadoJuegos, e: EdicionAgregar, mod: Modifier) {
    val cache by produceState("…", e.cola, e.posicion, m.biblioteca.juegos) {
        value = withContext(Dispatchers.IO) { "${megas(m.tamanoImagenes())} de ${m.ajustes.coverCacheMb} MB" }
    }
    AgregarJuegos(
        e.datos(cache), e.ui, mod,
        AccionesAgregar(
            alCancelar = { cerrarAgregar(estado) },
            alGuardar = { guardarAgregados(m, estado, e) },
            alEscanear = {
                elegirCarpeta("Elige la carpeta donde están tus programas", e.carpeta)?.let { dir ->
                    val ya = m.biblioteca.juegos.mapNotNull { it.exePath?.lowercase(Locale.ROOT) }.toSet()
                    e.escanear(dir, ya)
                }
            },
            alElegirEjecutable = { elegirArchivo("Elige el programa", listOf("exe", "bat", "cmd"))?.let { e.agregarEjecutable(it) } },
            alMarcar = { e.marcar(it) },
            alCambiarNombre = { e.cambiarNombre(it) },
            alCambiarArgumentos = { e.cambiarArgumentos(it) },
            alBuscarPortadas = { e.buscarPortadas(); e.aviso?.let { estado.aviso = it; e.aviso = null } },
            alSubirImagen = {
                if (e.enCurso == null) estado.aviso = "Primero elige «Buscar portadas automáticamente»."
                else elegirArchivo("Elige una imagen o un GIF", listOf("gif", "png", "jpg", "jpeg", "webp"))?.let { e.subir(it) }
            },
            alLiberarEspacio = {
                app.seccionAjustes = SeccionAjustes.General
                app.entradaAjustes = 4
                app.encima = Encima.Configuracion
            },
            alLossless = {
                if (e.enCurso == null && e.actual == null) estado.aviso = "Primero escanea una carpeta o elige un programa."
                else estado.lossless = true
            },
            alOmitir = { e.omitir() },
            alGuardarYSiguiente = { e.guardarYSiguiente() },
        ),
    )
}

/**
 * Guardar: agrega a la biblioteca los programas marcados, cada uno con las imágenes que elegiste (guardadas en la
 * calidad elegida) y con Lossless Scaling si lo activaste; a los omitidos AIO les busca sus imágenes solo.
 */
internal fun guardarAgregados(m: MotoresJuegos, estado: EstadoJuegos, e: EdicionAgregar) {
    val marcados = e.programas.filter { it.marcado }
    if (marcados.isEmpty()) {
        estado.aviso = "Marca al menos un programa para agregarlo."
        return
    }
    val elegidas = e.elegidas
    val lossless = e.lossless
    val calidad = e.ui.calidad
    val store = ArtworkStore(m.biblioteca.carpetas.artwork)
    cerrarAgregar(estado)
    estado.aviso = "Agregando ${marcados.size} ${if (marcados.size == 1) "programa" else "programas"} a tu biblioteca…"
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        var n = 0
        for (p in marcados) {
            val exe = Paths.get(p.ruta)
            val esJuego = runCatching { exe.parent?.let { ExeHeuristics.looksLikeGame(it) } ?: false }.getOrDefault(false)
            val g = withContext(Dispatchers.Main) {
                m.biblioteca.agregar(p.nombre.trim().ifBlank { exe.nameWithoutExtension }, exe, p.argumentos.trim(), esJuego)
            }
            val imagenes = elegidas[p.ruta].orEmpty().mapNotNull { (t, c) ->
                runCatching { t to GuardarImagen.guardar(c, g.id, calidad, store) }.getOrNull()
            }.toMap()
            withContext(Dispatchers.Main) {
                m.biblioteca.juego(g.id)?.let { actual ->
                    var nuevo = actual.conImagenes(imagenes)
                    if (p.ruta in lossless) nuevo = nuevo.copy(losslessOnLaunch = true)
                    if (nuevo != actual) m.biblioteca.actualizar(nuevo)
                }
            }
            n++
        }
        withContext(Dispatchers.Main) { estado.aviso = "Listo: agregamos $n ${if (n == 1) "programa" else "programas"} a tu biblioteca." }
    }
}

/** «Lossless Scaling para este juego» encima de Juegos, para el programa en edición (B o Volver regresan). */
@Composable
internal fun PantallaLossless(m: MotoresJuegos, estado: EstadoJuegos, e: EdicionAgregar) {
    val ruta = e.enCurso ?: e.actual?.ruta ?: return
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
