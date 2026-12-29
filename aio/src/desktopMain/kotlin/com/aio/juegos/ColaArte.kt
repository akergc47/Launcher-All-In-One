package com.aio.juegos

import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameArtwork
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.nio.file.Files
import java.nio.file.Path

/**
 * Los juegos que esperan su portada. Se buscan [ALaVez] a la vez (antes, hasta 60 de golpe: las tiendas rechazaban y el resto
 * de AIO se quedaba sin red), primero los que se están viendo; lo encontrado se pone junto cada [JuntarMs], y lo que no se
 * encontró no se vuelve a buscar en cada arranque: espera [DiasSinInsistir] días o a que cambies el nombre.
 */
internal class ColaArte(
    private val alcance: CoroutineScope,
    private val juego: (String) -> Game?,
    /** Bloquea. null: no hay; IOException: no hubo red. */
    private val buscar: (Game) -> Pair<GameArtwork, String?>?,
    /** En el hilo de la interfaz. */
    private val poner: (Map<String, Pair<GameArtwork, String?>>) -> Unit,
    private val reloj: () -> Long = System::currentTimeMillis,
    private val archivo: () -> Path,
) {
    private val esperan = LinkedHashMap<String, Game>()
    private var primero: List<String> = emptyList()
    private val enCurso = HashSet<String>()
    private var activos = 0
    private val listos = LinkedHashMap<String, Pair<String, Pair<GameArtwork, String?>>>()
    private var juntando = false
    private var sinHallar: MutableMap<String, Long>? = null

    private fun clave(g: Game) = "${g.id}|${g.title}"

    /** Lo que no se encontró y cuándo. */
    private fun anteriores(): MutableMap<String, Long> = sinHallar ?: HashMap<String, Long>().also { m ->
        runCatching { val j = JSONObject(Files.readString(archivo())); j.keys().forEach { m[it] = j.optLong(it) } }
        sinHallar = m
    }

    /** [yaMismo]: antes que los demás y aunque ya se haya buscado (se acaba de agregar o le cambiaste el nombre). */
    fun agregar(l: List<Game>, yaMismo: Boolean = false) {
        val nuevos = synchronized(esperan) {
            val limite = reloj() - DiasSinInsistir * 86_400_000L
            val sirven = l.filter { yaMismo || (anteriores()[clave(it)] ?: 0L) < limite }
            if (yaMismo) {
                val resto = esperan.toMap(); esperan.clear()
                sirven.forEach { esperan[it.id] = it }; resto.forEach { (k, v) -> esperan.putIfAbsent(k, v) }
            } else sirven.forEach { esperan.putIfAbsent(it.id, it) }
            minOf(ALaVez - activos, esperan.size).coerceAtLeast(0).also { activos += it }
        }
        repeat(nuevos) { alcance.launch(Dispatchers.IO) { trabajar() } }
    }

    /** Lo que se ve ahora en pantalla, en orden: va primero. */
    fun priorizar(ids: List<String>) = synchronized(esperan) { primero = ids }

    val pendientes: Int get() = synchronized(esperan) { esperan.size + enCurso.size }

    private fun siguiente(): Game? = synchronized(esperan) {
        val id = primero.firstOrNull { it in esperan && it !in enCurso } ?: esperan.keys.firstOrNull { it !in enCurso }
        if (id == null) { activos--; null } else esperan.remove(id)!!.also { enCurso += id }
    }

    private suspend fun trabajar() {
        while (true) {
            com.aio.sistema.Jugando.esperar()
            val g = siguiente() ?: return
            try {
                val r = buscar(g)
                if (r != null) entregar(g, r) else anotar(g)
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                // sin red: se queda para la próxima vez
            } finally { synchronized(esperan) { enCurso -= g.id } }
        }
    }

    private fun entregar(g: Game, r: Pair<GameArtwork, String?>) {
        val empezar = synchronized(esperan) { listos[g.id] = g.title to r; val e = !juntando; juntando = true; e }
        if (!empezar) return
        alcance.launch {
            delay(JuntarMs)
            val l = synchronized(esperan) { juntando = false; LinkedHashMap(listos).also { listos.clear() } }
            // si mientras tanto le cambiaste el nombre, lo que llegó era de otro
            withContext(Dispatchers.Main) { poner(l.filter { (id, x) -> juego(id)?.title == x.first }.mapValues { it.value.second }) }
        }
    }

    private fun anotar(g: Game) = synchronized(esperan) {
        anteriores()[clave(g)] = reloj()
        runCatching { Files.writeString(archivo(), JSONObject(anteriores().toMap()).toString()) }
    }

    companion object {
        const val ALaVez = 5
        const val JuntarMs = 250L
        const val DiasSinInsistir = 7L
    }
}
