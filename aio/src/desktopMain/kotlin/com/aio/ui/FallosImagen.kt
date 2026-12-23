package com.aio.ui

import com.aio.juegos.motor.ArteTiendas
import com.aio.juegos.motor.HttpException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Las imágenes que no se pudieron bajar y cuándo vale la pena volver a pedirlas. Antes, una sola falla (la red que se corta un
 * momento) la dejaba sin imagen hasta cerrar AIO.
 */
internal class FallosImagen(private val reloj: () -> Long = System::currentTimeMillis) {
    private val hasta = ConcurrentHashMap<String, Long>()

    /** ¿Aún no se vuelve a pedir? */
    fun esperando(url: String): Boolean = (hasta[url] ?: return false) > reloj()

    /** [noExiste]: la dirección no lleva a una imagen (una hora); si no, fue la red (20 s). */
    fun anotar(url: String, noExiste: Boolean) { hasta[url] = reloj() + if (noExiste) 3_600_000L else 20_000L }
    fun olvidar(url: String) { hasta.remove(url) }
    fun vaciar() = hasta.clear()

    companion object {
        /** El servidor contestó que ahí no hay nada (no es la red ni que esté ocupado). */
        fun noExiste(e: Throwable): Boolean = e is HttpException && e.status in 400..499 && e.status != 408 && e.status != 429
    }
}

/**
 * Baja [url] con [bajar]: si la red falla, lo intenta otras dos veces (a los 0.7 y 2 s); si ahí no hay nada, prueba [otra]
 * dirección de la misma imagen. Lanza la última falla. Bloquea: en IO.
 */
internal suspend fun <T> bajarConPaciencia(url: String, otra: (String) -> String? = ArteTiendas::otraDireccion, esperas: List<Long> = listOf(700L, 2_000L), bajar: (String) -> T): T {
    var direccion = ArteTiendas.deHoy(url)
    val probadas = hashSetOf(direccion)
    var intento = 0
    while (true) {
        try {
            return bajar(direccion)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            // cancelada mientras bajaba: no es una falla
            kotlinx.coroutines.currentCoroutineContext().let { c -> c[kotlinx.coroutines.Job]?.let { if (!it.isActive) throw CancellationException("La imagen ya no se ve") } }
            if (FallosImagen.noExiste(e)) {
                direccion = runCatching { otra(direccion) }.getOrNull()?.takeIf(probadas::add) ?: throw e
                continue
            }
            delay(esperas.getOrNull(intento++) ?: throw e)
        }
    }
}
