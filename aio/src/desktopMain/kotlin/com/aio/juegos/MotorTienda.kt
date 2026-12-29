package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.juegos.motor.FuentesDatos
import com.aio.juegos.motor.HttpException
import com.aio.juegos.motor.JuegoTienda
import com.aio.juegos.motor.RequisitosJuego
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** La tienda de donde salen los juegos de Descubrir (aparte, para probar sin red). Todo bloquea y lanza IOException sin internet. */
internal interface ProveedorTienda {
    fun populares(etiquetas: List<Int>, desde: Int, cuantos: Int): List<JuegoTienda>
    fun buscar(texto: String): List<JuegoTienda>
    fun requisitos(appId: String): RequisitosJuego?
}

internal object ProveedorTiendaSteam : ProveedorTienda {
    override fun populares(etiquetas: List<Int>, desde: Int, cuantos: Int) = FuentesDatos.populares(etiquetas, desde, cuantos)
    override fun buscar(texto: String) = FuentesDatos.buscarJuegos(texto, 30)
    override fun requisitos(appId: String) = FuentesDatos.requisitos(appId)
}

/**
 * Los juegos de Descubrir: salen de la tienda pública de Steam, nunca de tus fuentes. No tiene hilos propios: trabaja solo mientras la pantalla se lo
 * pide, y lo que se cancela no sigue. Lo hallado se guarda en [carpeta] y vale [VigenciaMs]; sin internet se ve lo último guardado.
 */
internal class MotorTienda(private val carpeta: Path, private val proveedor: ProveedorTienda = ProveedorTiendaSteam, private val ahora: () -> Long = System::currentTimeMillis) {
    /** Lo que se ve de cada categoría ya abierta. */
    var listas by mutableStateOf<Map<CategoriaTienda, List<JuegoTienda>>>(emptyMap())
        private set
    var cargando by mutableStateOf<CategoriaTienda?>(null)
        private set
    /** Por qué no se pudo actualizar (null: todo bien). */
    var problema by mutableStateOf<String?>(null)
        private set
    var requisitos by mutableStateOf<Map<String, RequisitosJuego>>(emptyMap())
        private set

    /** Lo guardado, sin filtrar: la ventana de 12 meses y los requisitos cambian aunque la lista no. */
    private class Guardada(val ms: Long, val juegos: List<JuegoTienda>)
    private val guardadas = HashMap<CategoriaTienda, Guardada>()
    private val turno = Mutex()
    private var requisitosLeidos = false
    private var falloMs = 0L

    fun hoy(): LocalDate = Instant.ofEpochMilli(ahora()).atZone(ZoneId.systemDefault()).toLocalDate()

    /** Cuándo se actualizó lo que se ve de [c] (null: nunca). */
    fun actualizado(c: CategoriaTienda): Long? = synchronized(guardadas) { guardadas[c]?.ms }

    private fun archivo(n: String): Path = carpeta.resolve("$n.json")

    /** Pone en [listas] los juegos de [c]: lo guardado enseguida y, si ya es viejo (o con [forzar]), lo de la tienda. */
    suspend fun ver(c: CategoriaTienda, enLinea: Boolean = true, forzar: Boolean = false) {
        // fuera del turno: lo guardado se ve aunque todavía se esté pidiendo otra categoría
        withContext(Dispatchers.IO) { leerRequisitos(); if (actualizado(c) == null) leer(c)?.let { synchronized(guardadas) { guardadas.putIfAbsent(c, it) } } }
        mostrar(c)
        turno.withLock { actualizar(c, enLinea, forzar) }
    }

    private suspend fun actualizar(c: CategoriaTienda, enLinea: Boolean, forzar: Boolean) {
        val ms = actualizado(c)
        if (ms != null && ahora() - ms in 0 until VigenciaMs && !forzar) { problema = null; if (c !in listas) mostrar(c); return }
        if (!enLinea) { problema = SinConexion; return }
        // acaba de fallar: no se insiste en cada cambio de categoría
        if (!forzar && ahora() - falloMs in 0 until EsperaTrasFallarMs) return
        cargando = c
        try {
            withContext(Dispatchers.IO) { pedir(c) }
            falloMs = 0; problema = null
            mostrar(c)
        } catch (e: IOException) { fallar(e) } catch (e: JSONException) { fallar(e) } finally { cargando = null }
    }

    private fun fallar(e: Exception) {
        falloMs = ahora()
        problema = if (e is HttpException || e is JSONException) "La tienda de Steam no contestó bien. Intenta más tarde." else SinConexion
    }

    private fun mostrar(c: CategoriaTienda) {
        val g = synchronized(guardadas) { guardadas[c] } ?: return
        val hoy = hoy()
        listas = listas + (c to g.juegos.filter { ClasificarTienda.es(c, it, hoy, requisitos[it.appId]) }.take(PorCategoria))
    }

    private fun pedir(c: CategoriaTienda) {
        val hoy = hoy()
        val dePopulares = c.etiquetas.isEmpty()
        val tanda = if (dePopulares) TandaPopulares else Tanda
        val juegos = LinkedHashMap<String, JuegoTienda>()
        for (i in 0 until 2) {
            // con la primera página basta si la segunda falla
            val l = try { proveedor.populares(c.etiquetas, i * tanda, tanda) } catch (e: IOException) { if (i == 0) throw e else break }
            l.forEach { juegos.putIfAbsent(it.appId, it) }
            if (l.size < tanda || (!dePopulares && juegos.values.count { ClasificarTienda.es(c, it, hoy, requisitos[it.appId]) } >= PorCategoria)) break
        }
        // de los más populares salen las dos: se guardan juntas y no se vuelve a preguntar
        for (x in if (dePopulares) CategoriaTienda.entries.filter { it.etiquetas.isEmpty() } else listOf(c)) {
            val g = Guardada(ahora(), juegos.values.filter { ClasificarTienda.es(x, it, hoy, requisitos[it.appId]) }.take(PorCategoria + Reserva))
            synchronized(guardadas) { guardadas[x] = g }
            escribir(archivo(x.name), JSONObject().put("ms", g.ms).put("juegos", JSONArray(g.juegos.map { it.toJson() })))
        }
    }

    private fun leer(c: CategoriaTienda): Guardada? = runCatching {
        val o = JSONObject(Files.readString(archivo(c.name)))
        val a = o.getJSONArray("juegos")
        Guardada(o.getLong("ms"), (0 until a.length()).map { JuegoTienda.fromJson(a.getJSONObject(it)) })
    }.getOrNull()

    /** Lo que Descubrir ya tenía guardado en el disco, de cualquier categoría y sin preguntarle nada a la tienda. No cambia lo que se ve en Descubrir. */
    suspend fun guardados(): List<JuegoTienda> = withContext(Dispatchers.IO) {
        CategoriaTienda.entries.flatMap { c -> (synchronized(guardadas) { guardadas[c] } ?: leer(c))?.juegos.orEmpty() }.distinctBy { it.appId }.filter { ClasificarTienda.visible(it, hoy()) }
    }

    /** Los juegos que se llaman parecido a [texto]; null: no hubo cómo preguntar. */
    suspend fun buscar(texto: String): List<JuegoTienda>? = withContext(Dispatchers.IO) {
        val hoy = hoy()
        try { proveedor.buscar(texto.trim()).filter { ClasificarTienda.visible(it, hoy) }.distinctBy { it.appId } } catch (e: IOException) { null } catch (e: JSONException) { null }
    }

    /** Lo que ya se tiene a la mano, en cualquier categoría abierta. */
    fun juego(appId: String?): JuegoTienda? = appId?.let { id -> listas.values.firstNotNullOfOrNull { l -> l.firstOrNull { it.appId == id } } }

    // ───────────── Requisitos (RAM y espacio)

    /** Los requisitos de un juego, si no se saben. */
    suspend fun completar(appId: String) {
        withContext(Dispatchers.IO) { leerRequisitos() }
        if (vigentes(appId)) return
        val r = withContext(Dispatchers.IO) { try { proveedor.requisitos(appId) } catch (e: IOException) { null } catch (e: JSONException) { null } } ?: return
        poner(mapOf(appId to r))
    }

    /**
     * Confirma con la tienda cuánta memoria piden los de «Ligeros» que se ven (a lo más [RevisarALaVez] por visita). La lista no cambia mientras se mira:
     * los que piden más dejan de salir la siguiente vez que se abre la categoría.
     */
    suspend fun revisarLigeros() {
        for (j in listas[CategoriaTienda.Ligeros].orEmpty().filterNot { vigentes(it.appId) }.take(RevisarALaVez)) {
            val r = withContext(Dispatchers.IO) { try { proveedor.requisitos(j.appId) ?: RequisitosJuego(null, null, ahora()) } catch (e: IOException) { null } catch (e: JSONException) { null } }
            // sin red o con la página ocupada, no se insiste
            poner(mapOf(j.appId to (r ?: return)))
        }
    }

    private fun vigentes(appId: String): Boolean = requisitos[appId]?.let { ahora() - it.revisadoMs in 0 until RequisitosMs } == true

    private suspend fun poner(nuevos: Map<String, RequisitosJuego>) {
        requisitos = (requisitos + nuevos).entries.sortedByDescending { it.value.revisadoMs }.take(MaximoRequisitos).associate { it.toPair() }
        val l = requisitos
        withContext(Dispatchers.IO) { escribir(archivo("requisitos"), JSONObject().also { o -> l.forEach { (k, v) -> o.put(k, v.toJson()) } }) }
    }

    private suspend fun leerRequisitos() {
        if (requisitosLeidos) return
        requisitosLeidos = true
        val l = runCatching { JSONObject(Files.readString(archivo("requisitos"))).let { o -> o.keySet().associateWith { RequisitosJuego.fromJson(o.getJSONObject(it)) } } }.getOrNull() ?: return
        withContext(Dispatchers.Main) { requisitos = l + requisitos }
    }

    /** Se borró lo guardado (Almacenamiento): se vuelve a pedir al entrar. En el hilo de la interfaz. */
    fun olvidar() {
        synchronized(guardadas) { guardadas.clear() }
        listas = emptyMap(); requisitos = emptyMap(); falloMs = 0; problema = null
    }

    /** Lo guardado es una comodidad: si el disco falla, se sigue sin ello. */
    private fun escribir(f: Path, o: JSONObject) {
        runCatching {
            Files.createDirectories(f.parent)
            val temp = f.resolveSibling(f.fileName.toString() + ".tmp")
            Files.writeString(temp, o.toString())
            Files.move(temp, f, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    companion object {
        const val VigenciaMs = 12 * 3_600_000L
        const val PorCategoria = 60
        const val SinConexion = "Sin conexión"
        /** De más, por los que después resulten no ser. */
        private const val Reserva = 40
        private const val Tanda = 100
        private const val TandaPopulares = 200
        private const val EsperaTrasFallarMs = 2 * 60_000L
        private const val RequisitosMs = 30 * 86_400_000L
        private const val MaximoRequisitos = 600
        private const val RevisarALaVez = 40
    }
}
