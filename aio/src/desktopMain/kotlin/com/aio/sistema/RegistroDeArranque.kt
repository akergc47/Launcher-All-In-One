package com.aio.sistema

import com.aio.actualizar.Instalacion
import com.aio.actualizar.VersionAio
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Una vez que se abrió AIO: cuánto tardó cada parte, en milisegundos desde que empezó el proceso. */
internal class Arranque(val cuando: Long, val version: Int, val tipo: String, val archivo: String, val marcas: List<Pair<String, Long>>) {
    fun de(marca: String): Long? = marcas.firstOrNull { it.first == marca }?.second

    fun aJson(): JSONObject = JSONObject().put("cuando", cuando).put("version", version).put("tipo", tipo).put("archivo", archivo)
        .put("marcas", JSONArray(marcas.map { (n, ms) -> JSONArray(listOf(n, ms)) }))

    companion object {
        fun de(o: JSONObject) = Arranque(
            o.optLong("cuando"), o.optInt("version"), o.optString("tipo"), o.optString("archivo"),
            o.optJSONArray("marcas")?.let { a -> List(a.length()) { i -> a.getJSONArray(i).let { it.getString(0) to it.getLong(1) } } }.orEmpty(),
        )
    }
}

/**
 * Cuánto tarda en abrir AIO, para comprobarlo en la PC de verdad: los últimos 20 arranques, en arranques.json. Nada sale de tu PC.
 * Se ve en Configuración › Ayuda › Diagnóstico.
 */
object RegistroDeArranque {
    internal const val Cuantos = 20
    const val Lista = "Se puede usar"

    private val marcas = ArrayList<Pair<String, Long>>()
    /** Cuándo empezó el proceso. En Linux lo cuenta desde que prendió la PC y puede salir corrido: ahí, cuándo empezó Java. */
    private val inicio: Long by lazy {
        val java = java.lang.management.ManagementFactory.getRuntimeMXBean().startTime
        if (com.aio.juegos.motor.WinEnv.isWindows) ProcessHandle.current().info().startInstant().map(Instant::toEpochMilli).orElse(java) else java
    }

    /** Se llegó a [nombre] (cada una cuenta la primera vez). No escribe nada en el disco. */
    fun marca(nombre: String) {
        val ahora = System.currentTimeMillis()
        synchronized(marcas) { if (marcas.none { it.first == nombre }) marcas += nombre to ahora }
    }

    /** Guarda este arranque y deja listo el archivo del próximo. Unos segundos después de abrir y fuera de la interfaz. */
    internal fun guardar(archivo: File, uso: ArchivoDeArranque.Uso = ArchivoDeArranque.uso()) {
        runCatching {
            val este = synchronized(marcas) { Arranque(inicio, VersionAio.esta.numero, tipo(), uso.texto, marcas.map { (n, t) -> n to (t - inicio).coerceAtLeast(0) }) }
            val todos = (listOf(este) + leer(archivo)).take(Cuantos)
            archivo.writeText(JSONArray(todos.map { it.aJson() }).toString())
        }
        ArchivoDeArranque.preparar(uso)
    }

    internal fun leer(archivo: File): List<Arranque> = runCatching {
        if (!archivo.isFile) return emptyList()
        JSONArray(archivo.readText()).let { a -> List(a.length()) { Arranque.de(a.getJSONObject(it)) } }
    }.getOrDefault(emptyList())

    private fun tipo(): String = when (Instalacion.deEstaPc()) { is Instalacion.Portable -> "portable"; is Instalacion.Instalada -> "instalada"; Instalacion.NoSePuede -> "de desarrollo" }

    private val fecha = DateTimeFormatter.ofPattern("d MMM, H:mm", java.util.Locale.forLanguageTag("es-MX"))
    internal fun fecha(a: Arranque): String = fecha.format(Instant.ofEpochMilli(a.cuando).atZone(ZoneId.systemDefault()))
    internal fun segundos(ms: Long?): String = if (ms == null) "—" else "%.1f s".format(java.util.Locale.US, ms / 1000.0)

    /** Todo, como texto, para pegarlo en un mensaje. */
    internal fun comoTexto(l: List<Arranque>): String = buildString {
        appendLine("Arranques de AIO (${System.getProperty("os.name")} ${System.getProperty("os.version")}, ${Runtime.getRuntime().availableProcessors()} núcleos, Java ${System.getProperty("java.version")})")
        for (a in l) appendLine("${fecha(a)} · versión ${a.version} ${a.tipo} · arranque rápido: ${a.archivo} · " + a.marcas.joinToString(", ") { (n, ms) -> "$n ${segundos(ms)}" })
    }.trim()
}
