package com.aio.novedades

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.actualizar.VersionAio
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Qué cambió en cada actualización. Los textos van en resources/aio/novedades.json (sin internet), la versión más nueva primero y lo
 * principal al principio: de ahí salen el aviso del menú lateral, la ventana al actualizar, la pantalla Novedades y las notas del
 * Release de GitHub. AIO se publica en cada cambio, así que muchas compilaciones no traen una versión nueva en ese archivo: para esas
 * se usan las notas del Release (los mensajes de los cambios), que GitHub Actions deja dentro de la app al compilar.
 */

enum class TipoNovedad { NUEVO, MEJORADO, CORREGIDO }

data class Novedad(val tipo: TipoNovedad, val texto: String)

/** Las novedades de una versión. [compilacion]: salieron de las notas de ese Release y no del archivo de novedades. */
data class VersionNovedades(val version: String, val fecha: LocalDate?, val entradas: List<Novedad>, val compilacion: Int? = null) {
    val id: String get() = compilacion?.let { "c$it" } ?: version
    /** «Versión 1.4», «Compilación 231». */
    val nombre: String get() = compilacion?.let { "Compilación $it" } ?: "Versión $version"
    fun fechaCorta(): String = fecha?.format(Corta)?.replace(".", "").orEmpty()
    fun fechaLarga(): String = fecha?.format(Larga).orEmpty()
}

private val Mexico = Locale("es", "MX")
private val Corta = DateTimeFormatter.ofPattern("d MMM yyyy", Mexico)
private val Larga = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Mexico)

/** «1.10» va después de «1.9». */
internal fun compararVersiones(a: String, b: String): Int {
    val x = a.split('.').map { it.toIntOrNull() ?: 0 }; val y = b.split('.').map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(x.size, y.size)) { val c = (x.getOrNull(i) ?: 0).compareTo(y.getOrNull(i) ?: 0); if (c != 0) return c }
    return 0
}

object ArchivoNovedades {
    /** Lee novedades.json; lo que venga mal escrito no se muestra (nunca detiene a AIO). */
    fun leer(texto: String): List<VersionNovedades> = runCatching {
        val a = JSONObject(texto).getJSONArray("versiones")
        (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { v ->
            val e = v.optJSONArray("entradas") ?: return@mapNotNull null
            val entradas = (0 until e.length()).mapNotNull { e.optJSONObject(it) }.mapNotNull { x ->
                val tipo = TipoNovedad.entries.firstOrNull { it.name == x.optString("tipo").uppercase() }
                x.optString("texto").trim().takeIf { it.isNotEmpty() && tipo != null }?.let { Novedad(tipo!!, it) }
            }
            val version = v.optString("version").trim()
            if (version.isEmpty() || entradas.isEmpty()) null else VersionNovedades(version, runCatching { LocalDate.parse(v.optString("fecha")) }.getOrNull(), entradas)
        }.sortedWith { x, y -> compararVersiones(y.version, x.version) }
    }.getOrDefault(emptyList())

    /** Las notas de un Release: una por renglón. El tipo se saca de cómo empieza; si no se sabe, es una mejora. */
    fun deNotas(notas: List<String>): List<Novedad> = notas.map { it.trim().removePrefix("-").trim() }.filter { it.isNotEmpty() }.distinct().take(12).map { n ->
        val t = n.lowercase()
        val tipo = when {
            listOf("corrige", "arregla", "corrección", "correcciones", "fix").any { t.startsWith(it) } -> TipoNovedad.CORREGIDO
            listOf("agrega", "nuevo", "nueva", "añade").any { t.startsWith(it) } -> TipoNovedad.NUEVO
            else -> TipoNovedad.MEJORADO
        }
        Novedad(tipo, n)
    }

    private fun recurso(n: String): String? = runCatching { ArchivoNovedades::class.java.classLoader.getResourceAsStream(n)?.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()

    /** Las de este AIO. */
    fun deEsteAio(): Pair<List<VersionNovedades>, VersionNovedades?> {
        val v = VersionAio.esta
        val notas = deNotas(recurso("aio-notas.txt")?.lines().orEmpty())
        val respaldo = if (v.numero > 0 && notas.isNotEmpty()) VersionNovedades("${v.numero}", runCatching { LocalDate.parse(v.fecha) }.getOrNull(), notas, v.numero) else null
        return leer(recurso("aio/novedades.json").orEmpty()) to respaldo
    }
}

/** Lo que ya vio el usuario (se guarda en aio.properties). */
data class NovedadesVistas(
    /** La última versión cuyas novedades leyó. */
    val leida: String? = null,
    /** La última compilación que abrió con las novedades leídas. */
    val compilacion: Int = 0,
    /** La compilación en la que leyó [leida]: las notas de las que siguen son otras. */
    val desde: Int = 0,
    /** La última que se le mostró en la ventana «Esto es lo nuevo». */
    val ventana: String? = null,
)

/**
 * Las novedades y lo que falta por leer. [versiones]: las del archivo; [respaldo]: las notas del Release de esta compilación, que solo
 * cuentan cuando el archivo no trae nada nuevo.
 */
class EstadoNovedades(private val leerVistas: () -> NovedadesVistas, private val guardar: (NovedadesVistas) -> Unit) {
    private var cargadas by mutableStateOf<Pair<List<VersionNovedades>, VersionNovedades?>?>(null)
    /** «Esto es lo nuevo» está a la vista. */
    var ventana by mutableStateOf(false)
        private set

    fun poner(versiones: List<VersionNovedades>, respaldo: VersionNovedades? = null) { cargadas = versiones to respaldo }

    /** La primera vez que se piden se leen del archivo (unos KB dentro de la app). */
    private fun datos() = cargadas ?: ArchivoNovedades.deEsteAio().also { cargadas = it }

    /** Todas, la más nueva primero. */
    val todas: List<VersionNovedades> get() {
        val (v, r) = datos()
        val primera = v.firstOrNull()
        // las notas del Release van encima solo si esta compilación no trae su propia versión escrita
        return if (r != null && (primera == null || (primera.version == leerVistas().leida && (r.compilacion ?: 0) > leerVistas().desde))) listOf(r) + v else v
    }

    /** Las que no se han leído, la más nueva primero. */
    fun pendientes(): List<VersionNovedades> {
        val (v, r) = datos()
        val x = leerVistas()
        val nuevas = if (x.leida == null) v.take(1) else v.filter { compararVersiones(it.version, x.leida) > 0 }
        return nuevas.ifEmpty { listOfNotNull(r?.takeIf { (it.compilacion ?: 0) > x.compilacion }) }
    }

    /** Cuántas cosas hay sin leer (la insignia del menú lateral). */
    val sinLeer: Int get() = pendientes().sumOf { it.entradas.size }

    /** Al abrir AIO: la ventana sale una sola vez por versión. [usuarioNuevo]: acaba de instalarla, y para él todo es nuevo. */
    fun alAbrir(usuarioNuevo: Boolean) {
        if (usuarioNuevo) { marcarLeidas(); return }
        val p = pendientes().firstOrNull() ?: return
        if (leerVistas().ventana == p.id) return
        guardar(leerVistas().copy(ventana = p.id))
        ventana = true
    }

    fun cerrarVentana() { ventana = false }

    /** Ya las vio (en la pantalla Novedades o en el desplegable del menú). */
    fun marcarLeidas() {
        val (v, r) = datos()
        val x = leerVistas()
        val primera = v.firstOrNull()?.version
        val nueva = primera != null && (x.leida == null || compararVersiones(primera, x.leida) > 0)
        val compilacion = maxOf(x.compilacion, r?.compilacion ?: VersionAio.esta.numero)
        val y = NovedadesVistas(if (nueva) primera else x.leida, compilacion, if (nueva) compilacion else x.desde, pendientes().firstOrNull()?.id ?: x.ventana)
        if (y != x) guardar(y)
    }
}
