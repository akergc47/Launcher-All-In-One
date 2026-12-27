package com.aio.juegos

import com.aio.entrada.arrastrarConDedo
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.TipoEvento
import com.aio.shell.BarraBotones
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import com.aio.ui.tapaElRaton
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/*
 * El explorador de archivos de AIO: la ventana de Windows para elegir un archivo no se puede manejar con un control. Este se
 * recorre con la cruceta, el teclado, el ratón o el dedo.
 */

/** Qué se busca. [extensiones] vacía: una carpeta. */
internal enum class QueElegir(val titulo: String, val extensiones: List<String>) {
    Ejecutable("Elige el ejecutable del juego", listOf("exe", "bat", "cmd")),
    Carpeta("Elige la carpeta donde están tus juegos", emptyList()),
    Imagen("Elige una imagen o un GIF", listOf("png", "jpg", "jpeg", "webp", "gif")),
    Configuracion("Elige la configuración de AIO", listOf("json")),
    GuardarEn("Elige dónde guardar el archivo", emptyList()),
    ;

    /** Lo que no hay cuando una carpeta está vacía. */
    val cosas: String get() = when (this) { Imagen -> "imágenes"; Ejecutable -> "ejecutables"; else -> "archivos .json" }
}

/** Un renglón: una carpeta, un disco o un archivo. */
internal data class EntradaArchivo(val archivo: File, val nombre: String, val esCarpeta: Boolean, val detalle: String = "")

internal class EstadoExplorador(val que: QueElegir, inicio: File?, val alElegir: (File) -> Unit) {
    /** null: tus discos y carpetas de siempre. */
    var carpeta by mutableStateOf(inicio?.takeIf { it.isDirectory })
        private set
    var indice by mutableIntStateOf(0)
    /** null: leyendo. */
    var entradas by mutableStateOf<List<EntradaArchivo>?>(null)
    /** De dónde se subió: al volver a la carpeta de arriba, el enfoque queda en la que dejaste. */
    internal var desde: File? = null

    fun entrar(f: File) { desde = null; carpeta = f }
    /** false: ya se estaba en el principio. */
    fun subir(): Boolean {
        val c = carpeta ?: return false
        desde = c
        carpeta = c.parentFile
        return true
    }

    fun elegir(i: Int) { val e = entradas?.getOrNull(i) ?: return; if (e.esCarpeta) entrar(e.archivo) else alElegir(e.archivo) }

    companion object {
        fun leer(c: File?, que: QueElegir): List<EntradaArchivo> {
            if (c == null) return principio()
            return c.listFiles().orEmpty().filter { !it.isHidden && !it.name.startsWith("$") && (it.isDirectory || it.extension.lowercase() in que.extensiones) }
                .sortedWith(compareBy<File> { !it.isDirectory }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                .map { EntradaArchivo(it, it.name, it.isDirectory, if (it.isDirectory) "" else peso(it.length())) }
        }

        private fun principio(): List<EntradaArchivo> {
            val casa = File(System.getProperty("user.home").orEmpty())
            val mias = listOf("Desktop" to "Escritorio", "Downloads" to "Descargas", "Documents" to "Documentos", "Pictures" to "Imágenes").map { (d, n) -> File(casa, d) to n } +
                listOf("ProgramFiles", "ProgramFiles(x86)").mapNotNull { v -> System.getenv(v)?.let { File(it) to it.substringAfterLast('\\') } }
            return File.listRoots().orEmpty().map { EntradaArchivo(it, it.path, true, it.freeSpace.takeIf { l -> l > 0 }?.let { l -> "${peso(l)} libres" }.orEmpty()) } +
                mias.filter { (f, _) -> f.isDirectory }.map { (f, n) -> EntradaArchivo(f, n, true) }
        }

        private fun peso(b: Long): String = when {
            b >= 1L shl 30 -> "%.1f GB".format(java.util.Locale.US, b / (1 shl 30).toDouble())
            b >= 1L shl 20 -> "${b shr 20} MB"
            else -> "${(b shr 10).coerceAtLeast(1)} KB"
        }
    }
}

/** Encima de «Agregar juegos». A abre o elige, B sube una carpeta (y al principio, cierra), Y elige la carpeta que se ve. */
@Composable
internal fun ExploradorArchivos(e: EstadoExplorador, alCerrar: () -> Unit, /** La ventana de Windows, para quien usa el ratón. */ alVentana: () -> Unit) {
    val lista = rememberLazyListState()
    val deCarpetas = e.que.extensiones.isEmpty()
    LaunchedEffect(e, e.carpeta) {
        e.entradas = null
        val l = withContext(Dispatchers.IO) { runCatching { EstadoExplorador.leer(e.carpeta, e.que) }.getOrDefault(emptyList()) }
        e.indice = l.indexOfFirst { it.archivo == e.desde }.coerceAtLeast(0)
        e.entradas = l
    }
    LaunchedEffect(e.indice, e.entradas) {
        val vistos = lista.layoutInfo.visibleItemsInfo
        if (e.entradas.isNullOrEmpty()) return@LaunchedEffect
        // solo se corre lo necesario para que lo enfocado (y uno más) quede a la vista
        if (vistos.isEmpty() || e.indice <= vistos.first().index) lista.scrollToItem((e.indice - 1).coerceAtLeast(0))
        else if (e.indice >= vistos.last().index - 1) lista.scrollToItem((e.indice - vistos.size + 3).coerceAtLeast(0))
    }
    val n = e.entradas?.size ?: 0
    fun mover(d: Int) { val j = (e.indice + d).coerceIn(0, (n - 1).coerceAtLeast(0)); if (j != e.indice) { e.indice = j; SonidosNavegacion.mover() } }
    fun elegirEsta() { e.carpeta?.let { SonidosNavegacion.elegir(); e.alElegir(it) } }
    fun atras() { SonidosNavegacion.atras(); if (!e.subir()) alCerrar() }
    ManejarEntrada { ev ->
        if (ev.boton == Boton.Guia || ev.boton == Boton.Menu) return@ManejarEntrada false
        if (ev.baja) when (ev.boton) {
            Boton.Arriba -> mover(-1); Boton.Abajo -> mover(1); Boton.LB -> mover(-8); Boton.RB -> mover(8)
            else -> if (ev.tipo == TipoEvento.Pulsar) when (ev.boton) {
                Boton.A, Boton.Derecha -> { val x = e.entradas?.getOrNull(e.indice); if (x != null && (ev.boton == Boton.A || x.esCarpeta)) { SonidosNavegacion.elegir(); e.elegir(e.indice) } }
                Boton.B -> atras()
                Boton.Izquierda -> if (e.carpeta != null) atras()
                Boton.Y -> if (deCarpetas) elegirEsta()
                Boton.X -> { alCerrar() }
                else -> Unit
            }
        }
        true
    }
    com.aio.entrada.VentanaAbierta()
    Box(Modifier.fillMaxSize().background(Color(0xFF08090E).copy(alpha = 0.8f)).tapaElRaton(), contentAlignment = Alignment.Center) {
        Column(Modifier.width(860.dp).height(600.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF131723)).padding(start = 26.dp, end = 26.dp, top = 22.dp, bottom = 18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Texto(e.que.titulo, titulo(24.sp), sinCorte = true)
                Spacer(Modifier.weight(1f))
                Boton2("Ventana de Windows", alVentana)
                Boton2("Cerrar", alCerrar)
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp).height(36.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (e.carpeta != null) Boton2("← Subir") { atras() }
                Texto(e.carpeta?.path ?: "Este equipo", texto(14.sp, color = AioColores.TextoSecundario), Modifier.weight(1f), lineas = 1)
                if (deCarpetas && e.carpeta != null) Boton2("Elegir esta carpeta", ::elegirEsta)
            }
            val l = e.entradas
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (l.isNullOrEmpty()) Texto(if (l == null) "Leyendo…" else if (deCarpetas) "No hay carpetas adentro. Puedes elegir esta." else "Aquí no hay ${e.que.cosas} ni carpetas.", texto(15.sp, color = AioColores.Apagado), Modifier.padding(12.dp))
                else LazyColumn(Modifier.fillMaxSize().arrastrarConDedo(lista, Orientation.Vertical), lista, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    itemsIndexed(l, key = { _, x -> x.archivo.path }) { i, x ->
                        val si = i == e.indice
                        Row(
                            Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp)).background(if (si) Color.White else Color.Transparent)
                                .clicFicha { e.indice = i; SonidosNavegacion.elegir(); e.elegir(i) }.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val tinta = if (si) AioColores.FondoOscuro else AioColores.Texto
                            AioIcono(if (x.esCarpeta) AioIconos.Carpeta else if (e.que == QueElegir.Imagen) AioIconos.Imagen else AioIconos.Archivo, tinta, 20.dp)
                            Texto(x.nombre, texto(15.sp, if (si) FontWeight.SemiBold else FontWeight.Normal, tinta), Modifier.weight(1f), lineas = 1)
                            if (x.detalle.isNotEmpty()) Texto(x.detalle, texto(12.sp, color = tinta.copy(alpha = 0.7f)), sinCorte = true)
                        }
                    }
                }
            }
        }
        // las indicaciones, donde van siempre; tapan las de la página
        BarraBotones(
            listOfNotNull(
                Pista("↑ ↓", "Moverse"), Pista("A", if (e.entradas?.getOrNull(e.indice)?.esCarpeta == false) "Elegir este" else "Abrir"),
                Pista("Y", "Elegir esta carpeta").takeIf { deCarpetas && e.carpeta != null }, Pista("B", if (e.carpeta == null) "Cerrar" else "Subir"), Pista("X", "Cerrar").takeIf { e.carpeta != null },
            ),
            Modifier.align(Alignment.BottomCenter).background(AioColores.Fondo),
        )
    }
}

@Composable
private fun Boton2(t: String, alElegir: () -> Unit) {
    Box(Modifier.height(34.dp).clip(RoundedCornerShape(10.dp)).background(AioColores.Boton).clicFicha(alElegir).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { Texto(t, texto(13.sp), sinCorte = true) }
}
