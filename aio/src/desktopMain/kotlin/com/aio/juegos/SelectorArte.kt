package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.Http
import com.aio.juegos.motor.HttpException
import com.aio.juegos.motor.HowLongToBeat
import com.aio.juegos.motor.MediaType
import com.aio.juegos.motor.SteamGridDb
import com.aio.juegos.motor.SteamStoreArtwork
import com.aio.juegos.motor.tiendas.SteamLibrary
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** De dónde salen las imágenes para elegir (aparte para probar sin red). Todo bloquea: en un hilo de fondo. */
internal interface ProveedorArte {
    /**
     * La tanda [pagina] (0 la primera) de imágenes de [juego]; vacía: ya no hay más. Lanza IOException si no hay red, y
     * HttpException 401 si la clave de SteamGridDB no sirve (y no hubo nada de Steam).
     */
    fun tanda(juego: Game, tipo: TipoImagen, clave: String, pagina: Int): List<ImagenCandidata>

    /** ¿Existe la imagen? (Steam no tiene todas las de cada juego). */
    fun sirve(c: ImagenCandidata): Boolean
}

/**
 * Steam (sin clave: la portada, el fondo y el logo de la tienda, y las capturas como fondo o recortadas como portada) y
 * SteamGridDB (con tu clave: las de la comunidad, por páginas).
 */
internal object ProveedorArteReal : ProveedorArte {
    private val apps = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val sgdbs = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun app(g: Game): String? = g.steamAppId?.takeIf { it.isNotBlank() }
        ?: g.sourceId.takeIf { g.source == GameSource.STEAM && it.isNotEmpty() && it.all(Char::isDigit) }
        ?: apps[g.id]
        ?: SteamStoreArtwork.search(g.title).firstOrNull { HowLongToBeat.similarity(it.name, g.title) >= 0.8 }?.id?.also { apps[g.id] = it }

    override fun tanda(juego: Game, tipo: TipoImagen, clave: String, pagina: Int): List<ImagenCandidata> {
        var error: java.io.IOException? = null
        fun <T> intentar(bloque: () -> T): T? = try { bloque() } catch (e: java.io.IOException) { error = e; null } catch (e: Exception) { null }
        val app = intentar { app(juego) }
        val steam = if (pagina == 0 && app != null) deSteam(app, tipo) { intentar { capturas(app) }.orEmpty() } else emptyList()
        val sgdb = if (clave.isBlank()) emptyList() else {
            val s = SteamGridDb(clave)
            val id = sgdbs[juego.id] ?: (app?.let { s.gameIdForSteamApp(it) } ?: intentar { s.search(juego.title).firstOrNull()?.id })?.also { sgdbs[juego.id] = it }
            id?.let { i -> intentar { s.artwork(i, tipo.clase(), animated = null, page = pagina) } }.orEmpty()
                .filter { it.mediaType != MediaType.VIDEO }
                .map { a ->
                    // la miniatura de una animada suele ser un video: ahí se usa la imagen
                    val mini = a.thumbUrl.takeUnless { u -> listOf(".webm", ".mp4").any { u.substringBefore('?').endsWith(it, true) } } ?: a.url
                    ImagenCandidata("sgdb:${a.url}", a.url, mini, tipo, a.mediaType, a.width, a.height, SteamGridDb.Provider)
                }
        }
        // la de la tienda, luego las de la comunidad y al final las capturas
        val (tienda, capturas) = steam.partition { "captura" !in it.id }
        return (tienda + sgdb + capturas).ifEmpty { if (pagina == 0) error?.let { throw it }; emptyList() }
    }

    private fun deSteam(app: String, tipo: TipoImagen, capturas: () -> List<Pair<String, String>>): List<ImagenCandidata> {
        fun c(nombre: String, url: String, mini: String, w: Int, h: Int) = ImagenCandidata("steam:$app:$nombre", url, mini, tipo, MediaType.IMAGE, w, h, SteamStoreArtwork.Provider)
        fun deCapturas() = capturas().mapIndexed { i, (mini, url) -> c("captura$i", url, mini, 1920, 1080) }
        return when (tipo) {
            TipoImagen.Portada -> listOf(c("portada", SteamLibrary.coverUrl(app), SteamLibrary.coverUrlSmall(app), 600, 900)) + deCapturas()
            TipoImagen.Fondo -> listOf(c("fondo", SteamLibrary.heroUrl(app), SteamLibrary.heroUrl(app), 1920, 620)) + deCapturas()
            TipoImagen.Logo -> listOf(c("logo", SteamLibrary.logoUrl(app), SteamLibrary.logoUrl(app), 640, 360))
        }
    }

    /** Las capturas de la tienda: miniatura y completa. */
    private fun capturas(app: String): List<Pair<String, String>> {
        val a = Http.getJson("https://store.steampowered.com/api/appdetails?" + Http.query(mapOf("appids" to app, "filters" to "screenshots")))
            .optJSONObject(app)?.optJSONObject("data")?.optJSONArray("screenshots") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { it.optString("path_thumbnail") to it.optString("path_full") } }.filter { it.second.startsWith("http") }
    }

    override fun sirve(c: ImagenCandidata): Boolean = c.proveedor != SteamStoreArtwork.Provider || "captura" in c.id || BuscadorImagenes.existe(c.url)
}

/**
 * Las imágenes para elegir de un juego: portada, fondo y logo, cada uno con [Cuantas] opciones a la vez. «Buscar otras 4»
 * sigue con las que no se han visto y, cuando ya no hay, empieza otra vez. Elegir una la guarda en el juego.
 */
internal class SelectorArte(
    private val juego: () -> Game?,
    private val clave: () -> String,
    private val proveedor: ProveedorArte,
    private val alcance: CoroutineScope,
    /** Descarga la imagen y la pone en el juego; devuelve el error o null. */
    private val guardar: suspend (ImagenCandidata) -> String?,
    private val enLinea: Boolean = true,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
) {
    private class Tipo {
        val vistas = ArrayList<ImagenCandidata>()
        val pendientes = ArrayDeque<ImagenCandidata>()
        var pagina = 0
        var agotado = false
        var actuales by mutableStateOf<List<ImagenCandidata>>(emptyList())
        var vista by mutableStateOf(VistaArte())
        var elegida by mutableStateOf<String?>(null)
    }

    private val tipos = TipoImagen.entries.associateWith { Tipo() }

    /** Lo que se ve de [t] (es estado de Compose). */
    fun vista(t: TipoImagen): VistaArte = tipos.getValue(t).let { x ->
        val enUso = juego()?.artwork?.get(t.clase())?.location
        x.vista.copy(opciones = x.actuales.map { c ->
            OpcionArte(c.id, c.miniatura, c.proveedor, OpcionesImagen.detalle(c), enUso = if (x.elegida != null) c.id == x.elegida else mismaImagen(enUso, c), color = colorDe(c.id))
        })
    }

    /** Las de la tienda se usan en chico o en grande: es la misma imagen. */
    private fun mismaImagen(enUso: String?, c: ImagenCandidata): Boolean =
        enUso != null && (enUso == c.url || enUso == c.miniatura || (c.id.startsWith("steam:") && "captura" !in c.id && enUso.startsWith("http") && enUso.substringBefore('?').substringAfterLast("/apps/") == c.miniatura.substringAfterLast("/apps/")))

    /** La primera vez que se ve [t]: sus 4 primeras. */
    fun abrir(t: TipoImagen) { val x = tipos.getValue(t); if (x.actuales.isEmpty() && !x.vista.buscando) otras(t) }

    /** Otras [Cuantas] de [t]. */
    fun otras(t: TipoImagen) {
        val x = tipos.getValue(t)
        if (x.vista.buscando) return
        if (!enLinea) { x.vista = VistaArte(mensaje = SinRed); return }
        x.vista = VistaArte(buscando = true)
        alcance.launch {
            val sinClave = clave().isBlank()
            var error: Exception? = null
            val nuevas = try { withContext(hilo) { siguientes(t, x) } } catch (e: java.io.IOException) { error = e; emptyList() }
            when {
                nuevas.isNotEmpty() -> {
                    val alguna = x.vistas.isNotEmpty() && nuevas.any { n -> x.vistas.any { it.id == n.id } }
                    x.vistas += nuevas.filter { n -> x.vistas.none { it.id == n.id } }
                    x.actuales = nuevas
                    x.vista = VistaArte(
                        mensaje = when {
                            nuevas.size < Cuantas && sinClave -> "Steam solo tiene ${cuantas(nuevas.size)}. Con tu clave gratis de SteamGridDB salen muchas más."
                            nuevas.size < Cuantas -> "Solo hay ${cuantas(nuevas.size)} de este juego."
                            alguna -> "Ya viste todas: empezamos otra vez."
                            else -> null
                        },
                        faltaClave = sinClave && (nuevas.size < Cuantas || alguna),
                    )
                }
                error is HttpException && (error as HttpException).status in listOf(401, 403) && !sinClave ->
                    x.vista = VistaArte(mensaje = "SteamGridDB no aceptó tu clave. Revísala en Configuración › Cuentas.", faltaClave = true)
                error != null -> x.vista = VistaArte(mensaje = SinRed)
                sinClave -> x.vista = VistaArte(mensaje = "Este juego no tiene ${plural(t)} en Steam. Con tu clave gratis de SteamGridDB se buscan ahí.", faltaClave = true)
                else -> x.vista = VistaArte(mensaje = "No se encontraron ${plural(t)} de este juego.")
            }
        }
    }

    /** Las que siguen (en un hilo de fondo): lo que quedó, otra página o, si ya no hay, desde el principio. */
    private suspend fun siguientes(t: TipoImagen, x: Tipo): List<ImagenCandidata> {
        val g = juego() ?: return emptyList()
        val salida = ArrayList<ImagenCandidata>()
        while (salida.size < Cuantas) {
            if (x.pendientes.isEmpty() && !x.agotado) {
                val mas = try { proveedor.tanda(g, t, clave(), x.pagina) } catch (e: java.io.IOException) { if (salida.isEmpty() && x.vistas.isEmpty()) throw e; emptyList() }
                x.pagina++
                val nuevas = mas.filter { n -> x.vistas.none { it.id == n.id } && x.pendientes.none { it.id == n.id } }
                x.pendientes += nuevas
                if (nuevas.isEmpty()) x.agotado = true
            }
            if (x.pendientes.isEmpty()) break
            val prueba = List(minOf(Cuantas - salida.size, x.pendientes.size)) { x.pendientes.removeFirst() }
            salida += coroutineScope { prueba.map { c -> async(hilo) { c.takeIf { runCatching { proveedor.sirve(it) }.getOrDefault(false) } } }.awaitAll() }.filterNotNull()
        }
        if (salida.size < Cuantas && x.vistas.isNotEmpty()) {
            // la vuelta: se completa con las primeras, y las demás quedan para la siguiente vez
            val otraVez = x.vistas.filter { v -> salida.none { it.id == v.id } }
            salida += otraVez.take(Cuantas - salida.size)
            x.pendientes += x.vistas.filter { v -> salida.none { it.id == v.id } }
        }
        return salida
    }

    /** Pone la imagen [id] en el juego. */
    fun elegir(t: TipoImagen, id: String) {
        val x = tipos.getValue(t)
        val c = x.actuales.firstOrNull { it.id == id } ?: return
        if (x.vista.guardando != null || x.vista.buscando) return
        x.vista = x.vista.copy(guardando = id, mensaje = null)
        alcance.launch {
            val error = guardar(c)
            if (error == null) x.elegida = id
            x.vista = x.vista.copy(guardando = null, mensaje = error)
        }
    }

    /** Se puso o cambió la clave: se vuelve a buscar desde el principio. */
    fun olvidar() { tipos.values.forEach { x -> x.vistas.clear(); x.pendientes.clear(); x.pagina = 0; x.agotado = false; x.actuales = emptyList(); x.vista = VistaArte() } }

    private fun cuantas(n: Int) = if (n == 1) "una" else "$n"
    private fun plural(t: TipoImagen) = when (t) { TipoImagen.Portada -> "portadas"; TipoImagen.Fondo -> "fondos"; TipoImagen.Logo -> "logos" }

    companion object {
        const val Cuantas = 4
        const val SinRed = "Sin conexión: no se pudieron buscar imágenes. Revisa tu internet y vuelve a intentar."
    }
}
