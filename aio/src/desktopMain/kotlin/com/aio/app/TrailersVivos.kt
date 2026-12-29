package com.aio.app

import androidx.compose.runtime.staticCompositionLocalOf
import com.aio.cine.TrailerCorto
import com.aio.juegos.TrailerHallado
import com.aio.juegos.TrailersDeJuegos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull

/** Los tráileres de los juegos (uno para toda la app) y lo que está en pausa por ellos. Los pone AppAio. */
internal val LocalTrailersJuegos = staticCompositionLocalOf<TrailersDeJuegos?> { null }
internal val LocalPausadoPorTrailer = staticCompositionLocalOf<() -> Set<String>> { { emptySet() } }

/**
 * El tráiler de un juego: el que está hablado en tu idioma o, si no hay, en inglés con subtítulos (YouTube, como en Cine) si aparece
 * pronto; si no, el de Steam. Los dos se buscan a la vez, y desde antes de que se abra la portada, para que empiece enseguida.
 */
internal class BuscadorTrailerJuego(private val m: MotoresJuegos, private val alcance: CoroutineScope, private val enMiIdioma: suspend (String, Int?) -> TrailerHallado?, private val esperaMs: Long = 2_500L) {
    private val deSteam = java.util.concurrent.ConcurrentHashMap<String, TrailerHallado>()

    private val enCurso = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.Deferred<TrailerHallado?>>()

    suspend fun buscar(clave: String): TrailerHallado? {
        if (!m.fichaEnLinea) return null
        val md = m.descubrir
        val nombre = md.datos[clave]?.nombre?.takeIf { it.isNotBlank() } ?: md.juego(clave)?.nombre ?: md.nombresSueltos[clave]?.first ?: return null
        val anio = md.datos[clave]?.let { it.lanzamiento?.year ?: it.anio } ?: md.nombresSueltos[clave]?.second
        // en el alcance de la app: lo que se pidió termina (y queda guardado) aunque ya se haya pasado a otra portada
        val steam = alcance.async(Dispatchers.IO) { deSteam[clave] ?: runCatching { md.trailerDe(clave) }.getOrNull()?.let { TrailerHallado(TrailerCorto(it.url)) }?.also { deSteam[clave] = it } }
        // si ya se está buscando (la portada aún no se abría), se espera esa misma búsqueda
        val mio = enCurso.compute(clave) { _, antes -> antes?.takeIf { it.isActive } ?: alcance.async(Dispatchers.IO) { runCatching { enMiIdioma(nombre, anio) }.getOrNull() } }!!
        return withTimeoutOrNull(esperaMs) { mio.await() } ?: steam.await() ?: mio.await()
    }
}
