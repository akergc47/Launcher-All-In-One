package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.HttpException
import com.aio.juegos.motor.MediaType
import com.aio.juegos.motor.SteamGridDb
import com.aio.juegos.motor.ArteDeTienda
import com.aio.juegos.motor.ArteTiendas
import com.aio.juegos.motor.ImagenTienda
import com.aio.juegos.motor.tiendas.SteamLibrary
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.CompletableFuture

/** De dónde salen las imágenes para elegir (aparte para probar sin red). Todo bloquea: en un hilo de fondo. */
internal interface ProveedorArte {
    /**
     * La tanda [pagina] (0 la primera) de imágenes de [juego]; vacía: ya no hay más. Lanza IOException si no hay red, y
     * HttpException 401 si la clave de SteamGridDB no sirve (y no hubo nada de las tiendas).
     */
    fun tanda(juego: Game, tipo: TipoImagen, clave: String, pagina: Int): List<ImagenCandidata>

    /** ¿Existe la imagen? */
    fun sirve(c: ImagenCandidata): Boolean

    /** Un resumen de cómo se ve, para no ofrecer dos veces la misma imagen de lugares distintos. null: no se compara. */
    fun huella(c: ImagenCandidata): Long? = null
}

/**
 * Las tiendas que dan sus imágenes sin clave (Steam, GOG, Epic y Xbox, para juegos de cualquiera de ellas), las carátulas de
 * consola de RetroArch y Wikipedia (para los que no vende ninguna: recompilados, ports de fans) y, con tu clave, IGDB y
 * SteamGridDB (las de la comunidad, por páginas). Se pregunta a todas a la vez; la que falla o tarda no detiene a las demás: lo
 * suyo sale en la siguiente tanda.
 */
internal object ProveedorArteReal : ProveedorArte {
    private const val EsperaMs = 7_000L
    private const val EsperaExtraMs = 25_000L
    private val hilos = java.util.concurrent.Executors.newCachedThreadPool { r -> Thread(r, "arte-tiendas").apply { isDaemon = true } }

    /** Lo que se le pidió a cada tienda para un juego (sirve para la portada, el fondo y el logo). */
    private class Pedido( val app: CompletableFuture<String?>, val tiendas: List<CompletableFuture<List<ArteDeTienda>>>)

    private val pedidos = object : LinkedHashMap<String, Pedido>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pedido>?) = size > 12
    }
    private val sgdbs = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun <T> pedir(bloque: () -> T): CompletableFuture<T> = CompletableFuture.supplyAsync({ bloque() }, hilos)

    private fun ArteDeTienda?.lista() = listOfNotNull(this)

    /** Las mismas listas de nombres que usa la biblioteca. */
    private val consolas = com.aio.juegos.motor.ArteConsolas({ java.io.File(com.aio.datos.Rutas.datos, "Juegos/Manifiestos/consolas") })

    private fun pedidoDe(g: Game): Pedido = synchronized(pedidos) {
        val previo = pedidos["${g.id}|${g.title}"]
        // si alguna no contestó, se vuelve a preguntar
        if (previo != null && previo.tiendas.none { it.isCompletedExceptionally }) return previo
        // aquí se elige viendo las imágenes: el nombre puede ser el de la carpeta o venir a medias («Gwent»)
        val nombre = com.aio.juegos.motor.MismoJuego.paraBuscar(g.title)
        val igdb = runCatching { com.aio.configuracion.AlmacenClaves.cargar()[com.aio.configuracion.ServicioClave.Igdb]?.valor }.getOrNull().orEmpty()
        val app = pedir {
            g.steamAppId?.takeIf { it.isNotBlank() } ?: g.sourceId.takeIf { g.source == GameSource.STEAM && it.isNotEmpty() && it.all(Char::isDigit) }
                ?: com.aio.juegos.motor.FuentesDatos.buscarCoincidencia(nombre, flexible = true)?.id
        }
        Pedido(
            app,
            listOf(
                app.thenApplyAsync({ id -> id?.let { i -> ArteTiendas.steam(i)?.let { a -> a.copy(logos = a.logos + ImagenTienda(SteamLibrary.logoUrl(i), ancho = 640, alto = 360)) } }.lista() }, hilos),
                pedir { ArteTiendas.gog(nombre, g.sourceId.takeIf { g.source == GameSource.GOG }, flexible = true).lista() },
                pedir { ArteTiendas.epic(nombre, ArteTiendas.espacioEpic(g).takeIf { g.source == GameSource.EPIC }).lista() },
                pedir { ArteTiendas.xbox(nombre, flexible = true).lista() },
                pedir { consolas.para(nombre) },
                pedir { com.aio.juegos.motor.ArteWikipedia.buscar(nombre).map { it.first } },
                pedir { if (igdb.isBlank()) emptyList() else com.aio.juegos.motor.ArteIgdb.buscar(nombre, igdb).map { it.first } },
            ),
        ).also { pedidos["${g.id}|${g.title}"] = it }
    }

    /** Lo que contestó, o null si no contesta en [ms]. Lanza lo que falló. */
    private fun <T> CompletableFuture<T>.en(ms: Long): T? = try { get(ms.coerceAtLeast(1), java.util.concurrent.TimeUnit.MILLISECONDS) } catch (e: java.util.concurrent.TimeoutException) { null } catch (e: java.util.concurrent.ExecutionException) { throw e.cause ?: e }

    override fun tanda(juego: Game, tipo: TipoImagen, clave: String, pagina: Int): List<ImagenCandidata> {
        val fin = System.currentTimeMillis() + EsperaMs
        var error: java.io.IOException? = null
        fun <T> intentar(bloque: () -> T?): T? = try { bloque() } catch (e: java.io.IOException) { if (error !is HttpException || (error as HttpException).status !in 401..403) error = e; null } catch (e: Exception) { null }
        val p = pedidoDe(juego)
        val comunidad = if (clave.isBlank()) null else pedir { deSteamGridDb(juego, tipo, clave, pagina, runCatching { p.app.en(EsperaMs) }.getOrNull()) }
        fun leer(hasta: Long) = p.tiendas.flatMap { f -> intentar { f.en(hasta - System.currentTimeMillis()) }.orEmpty() }
        // la primera vez hay que bajar las listas de consolas: si aún no hay nada que mostrar, se espera por ellas
        val tiendas = soloElMejor(juego, leer(fin).ifEmpty { if (p.tiendas.all { it.isDone }) emptyList() else leer(fin + EsperaExtraMs) })
        val propias = when (juego.source) { GameSource.GOG -> "GOG"; GameSource.EPIC -> "Epic"; GameSource.XBOX -> "Xbox"; else -> "Steam" }
        val listas = tiendas.sortedWith(compareBy({ it.tienda != propias }, { -notaDe(juego, it) })).map { a -> deTienda(a, tipo) to deCapturas(a, tipo) }
        val sgdb = comunidad?.let { intentar { it.en(fin + 5_000 - System.currentTimeMillis()) } }.orEmpty()
        val salida = mezclar(listas.map { it.first } + listOf(sgdb)) + mezclar(listas.map { it.second })
        return salida.distinctBy { it.url.substringBefore('?') }.ifEmpty {
            // que una no conteste no es «sin conexión» si las demás dijeron que no tienen
            val contestaron = p.tiendas.any { it.isDone && !it.isCompletedExceptionally }
            if (pagina == 0) error?.let { e -> if (!contestaron || (e as? HttpException)?.status in 401..403) throw e }
            emptyList()
        }
    }

    /** Con una tienda que tiene el juego de verdad, las que solo hallaron uno que se le parece («Minecraft Dungeons») no cuentan. */
    internal fun soloElMejor(juego: Game, l: List<ArteDeTienda>): List<ArteDeTienda> {
        return if (l.any { notaDe(juego, it) >= 2 }) l.filter { notaDe(juego, it) >= 2 } else l
    }

    /** El de tu biblioteca se pidió por su identificador: es ese aunque se llame distinto. */
    private fun notaDe(juego: Game, a: ArteDeTienda) = if (a.nombre.isBlank() || (a.tienda == "Steam" && juego.steamAppId != null) || a.tienda.equals(juego.source.name, true)) 3
        else com.aio.juegos.motor.LecturaLibretro.nota(a.nombre, com.aio.juegos.motor.MismoJuego.paraBuscar(juego.title)).coerceAtLeast(1)

    /** Una de cada una, por turnos: las primeras son de lugares distintos. */
    internal fun mezclar(listas: List<List<ImagenCandidata>>): List<ImagenCandidata> =
        (0 until (listas.maxOfOrNull { it.size } ?: 0)).flatMap { i -> listas.mapNotNull { it.getOrNull(i) } }

    private fun candidata(a: ArteDeTienda, i: ImagenTienda, tipo: TipoImagen, que: String) =
        ImagenCandidata("${a.tienda.lowercase()}:$que:${i.url.substringBefore('?')}", i.url, i.mini, tipo, MediaType.IMAGE, i.ancho, i.alto, a.tienda)

    private fun deTienda(a: ArteDeTienda, tipo: TipoImagen) = when (tipo) { TipoImagen.Portada -> a.portadas; TipoImagen.Fondo -> a.fondos; TipoImagen.Logo -> a.logos }.map { candidata(a, it, tipo, tipo.name) }

    /** Las capturas sirven de fondo o, recortadas, de portada; nunca de logo. */
    private fun deCapturas(a: ArteDeTienda, tipo: TipoImagen) = if (tipo == TipoImagen.Logo) emptyList() else a.capturas.map { candidata(a, it, tipo, "captura") }

    private fun deSteamGridDb(juego: Game, tipo: TipoImagen, clave: String, pagina: Int, app: String?): List<ImagenCandidata> {
        val s = SteamGridDb(clave)
        val clavePedido = "${juego.id}|${juego.title}"
        val id = sgdbs[clavePedido] ?: (app?.let { s.gameIdForSteamApp(it) } ?: s.search(com.aio.juegos.motor.MismoJuego.paraBuscar(juego.title)).firstOrNull()?.id)?.also { sgdbs[clavePedido] = it } ?: return emptyList()
        return s.artwork(id, tipo.clase(), animated = null, page = pagina).filter { it.mediaType != MediaType.VIDEO }.map { a ->
            // la miniatura de una animada suele ser un video: ahí se usa la imagen
            val mini = a.thumbUrl.takeUnless { u -> listOf(".webm", ".mp4").any { u.substringBefore('?').endsWith(it, true) } } ?: a.url
            ImagenCandidata("sgdb:${a.url}", a.url, mini, tipo, a.mediaType, a.width, a.height, SteamGridDb.Provider)
        }
    }

    // el logo de Steam es el único que se adivina: no todos los juegos lo tienen
    override fun sirve(c: ImagenCandidata): Boolean = !c.id.startsWith("steam:Logo") || BuscadorImagenes.existe(c.url)

    // la misma portada está en varias tiendas con direcciones distintas; los logos (casi todo vacío) se parecen sin serlo
    override fun huella(c: ImagenCandidata): Long? = if (c.tipo == TipoImagen.Logo) null else com.aio.ui.huellaDeImagen(c.miniatura)
}

/**
 * Las imágenes para elegir de un juego: portada, fondo y logo, cada uno con [Cuantas] opciones a la vez, que salen conforme
 * se revisan. «Buscar otras 10» sigue con las que no se han visto y, cuando ya no hay, empieza otra vez. Elegir una la guarda en el juego.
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
        /** Cómo se ven las que ya salieron, por id. */
        val huellas = java.util.concurrent.ConcurrentHashMap<String, Long>()
        /** Las que ya se pidieron, sirvan o no: una que no sirve no vuelve en la siguiente tanda (si volviera, la búsqueda no acabaría). */
        val revisadas = HashSet<String>()
        var pagina = 0
        var agotado = false
        var actuales by mutableStateOf<List<ImagenCandidata>>(emptyList())
        var vista by mutableStateOf(VistaArte())
        var elegida by mutableStateOf<String?>(null)
        var primera by mutableStateOf<ImagenCandidata?>(null)
        /** La búsqueda en curso: con otro nombre u otra clave, lo que conteste ya no sirve. */
        var busqueda: kotlinx.coroutines.Job? = null
    }

    private val tipos = TipoImagen.entries.associateWith { Tipo() }

    /** Lo que se busca en lugar del nombre del juego (vacío: su nombre). */
    var texto by mutableStateOf("")
        private set

    /** Con otro texto es otro juego: se busca solo por él, sin su tienda ni su app de Steam. */
    private fun buscado(): Game? = juego()?.let { g -> if (texto.isBlank()) g else g.copy(title = texto, source = GameSource.MANUAL, sourceId = "", steamAppId = null) }

    /** Busca con [t] en lugar del nombre del juego. */
    fun buscar(t: String, tipo: TipoImagen) {
        val nuevo = t.trim().takeIf { it != juego()?.title }.orEmpty()
        if (nuevo == texto && tipos.getValue(tipo).let { it.actuales.isNotEmpty() || it.vista.buscando }) return
        olvidar(); texto = nuevo; otras(tipo)
    }

    /** Lo que se ve de [t] (es estado de Compose). */
    fun vista(t: TipoImagen): VistaArte = tipos.getValue(t).let { x ->
        val enUso = juego()?.artwork?.get(t.clase())?.location
        x.vista.copy(opciones = x.actuales.map { c ->
            OpcionArte(c.id, c.miniatura, c.proveedor, OpcionesImagen.detalle(c), enUso = if (x.elegida != null) c.id == x.elegida else mismaImagen(enUso, c), color = colorDe(c.id))
        })
    }

    /** Las de la tienda se usan en chico o en grande: es la misma imagen. */
    private fun mismaImagen(enUso: String?, c: ImagenCandidata): Boolean =
        enUso != null && (enUso == c.url || enUso == c.miniatura || (c.id.startsWith("steam:") && "captura" !in c.id && enUso.startsWith("http") && enUso.substringBefore('?').substringAfterLast("/apps/") == c.miniatura.substringBefore('?').substringAfterLast("/apps/")))

    /** La imagen [id] de las que ya salieron. */
    fun candidata(t: TipoImagen, id: String?): ImagenCandidata? = tipos.getValue(t).let { x -> x.actuales.firstOrNull { it.id == id } ?: x.vistas.firstOrNull { it.id == id } }

    /** La primera que se encontró: la que se usa si no se elige otra. null: todavía ninguna. */
    fun primera(t: TipoImagen): ImagenCandidata? = tipos.getValue(t).let { x -> x.actuales.takeIf { x.vistas.isEmpty() }?.firstOrNull() ?: x.primera }

    /** La primera vez que se ve [t]: sus primeras. */
    fun abrir(t: TipoImagen) { val x = tipos.getValue(t); if (x.actuales.isEmpty() && !x.vista.buscando) otras(t) }

    /** Otras [Cuantas] de [t]. */
    fun otras(t: TipoImagen) {
        val x = tipos.getValue(t)
        if (x.vista.buscando) return
        if (!enLinea) { x.vista = VistaArte(mensaje = SinRed); return }
        // las que se ven se van; su lugar lo guardan los marcadores y las nuevas llegan una por una
        x.vista = VistaArte(buscando = true)
        x.actuales = emptyList()
        x.busqueda = alcance.launch {
            val sinClave = runCatching { clave().isBlank() }.getOrDefault(true)
            var error: Exception? = null
            // lo que sea que falle se dice aquí: una excepción suelta detendría la interfaz entera
            val nuevas = try { siguientes(t, x) { x.actuales = it } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = e; emptyList() }
            // puso una mientras las demás seguían llegando: se sigue guardando
            val guardando = x.vista.guardando
            when {
                nuevas.isNotEmpty() -> {
                    val alguna = x.vistas.isNotEmpty() && nuevas.any { n -> x.vistas.any { it.id == n.id } }
                    x.vistas += nuevas.filter { n -> x.vistas.none { it.id == n.id } }
                    if (x.primera == null) x.primera = nuevas.first()
                    x.actuales = nuevas
                    x.vista = VistaArte(
                        mensaje = when {
                            nuevas.size < Cuantas && sinClave -> "Solo hay ${cuantas(t, nuevas.size)} sin clave. Con tu clave gratis de SteamGridDB salen muchos más.".let { if (t == TipoImagen.Portada) it.replace("muchos", "muchas") else it }
                            nuevas.size < Cuantas -> "Solo hay ${cuantas(t, nuevas.size)} de este juego."
                            alguna -> "Ya viste todas: empezamos otra vez."
                            else -> null
                        },
                        faltaClave = sinClave && (nuevas.size < Cuantas || alguna), guardando = guardando,
                    )
                }
                error is HttpException && (error as HttpException).status in listOf(401, 403) && !sinClave ->
                    x.vista = VistaArte(mensaje = "SteamGridDB no aceptó tu clave. Revísala en Configuración › Cuentas.", faltaClave = true)
                error != null -> x.vista = VistaArte(mensaje = SinRed)
                sinClave -> x.vista = VistaArte(mensaje = "No se encontraron ${plural(t)} de «${buscado()?.title.orEmpty()}» en las tiendas, en RetroArch ni en Wikipedia. Prueba con otro nombre (el completo, en inglés) o con una imagen tuya; con tu clave gratis de SteamGridDB se busca también ahí.", faltaClave = true)
                else -> x.vista = VistaArte(mensaje = "No se encontraron ${plural(t)} de «${buscado()?.title.orEmpty()}». Prueba con otro nombre (el completo, en inglés) o con una imagen tuya.")
            }
        }
    }

    /** Las que siguen (en un hilo de fondo): lo que quedó, otra página o, si ya no hay, desde el principio. */
    private suspend fun siguientes(t: TipoImagen, x: Tipo, alLlegar: (List<ImagenCandidata>) -> Unit): List<ImagenCandidata> {
        val g = buscado() ?: return emptyList()
        val salida = ArrayList<ImagenCandidata>()
        while (salida.size < Cuantas) {
            if (x.pendientes.isEmpty() && !x.agotado) {
                val mas = try { withContext(hilo) { proveedor.tanda(g, t, clave(), x.pagina) } } catch (e: java.io.IOException) { if (salida.isEmpty() && x.vistas.isEmpty()) throw e; emptyList() }
                x.pagina++
                val nuevas = mas.filter { x.revisadas.add(it.id) }
                x.pendientes += nuevas
                if (nuevas.isEmpty()) x.agotado = true
            }
            if (x.pendientes.isEmpty()) break
            val prueba = List(minOf(PorTanda, Cuantas - salida.size, x.pendientes.size)) { x.pendientes.removeFirst() }
            val buenas = coroutineScope {
                prueba.map { c -> async(hilo) { if (runCatching { proveedor.sirve(c) }.getOrDefault(false)) c to runCatching { proveedor.huella(c) }.getOrNull() else null } }.awaitAll()
            }.filterNotNull()
            for ((c, h) in buenas) {
                if (h != null && x.huellas.any { (id, otra) -> id != c.id && java.lang.Long.bitCount(otra xor h) <= MismaImagen }) continue
                if (h != null) x.huellas[c.id] = h
                salida += c
            }
            if (salida.size < Cuantas) alLlegar(salida.toList())
        }
        if (salida.size < Cuantas && x.vistas.isNotEmpty()) {
            // la vuelta: se completa con las primeras, y las demás quedan para la siguiente vez
            val otraVez = x.vistas.filter { v -> salida.none { it.id == v.id } }
            salida += otraVez.take(Cuantas - salida.size)
            x.pendientes += x.vistas.filter { v -> salida.none { it.id == v.id } }
        }
        // no sirvió ninguna (o se fue la red al revisarlas): al volver a intentar se empieza desde el principio
        if (salida.isEmpty()) { x.revisadas.clear(); x.pagina = 0; x.agotado = false }
        return salida
    }

    /** Pone la imagen [id] en el juego. */
    fun elegir(t: TipoImagen, id: String) {
        val x = tipos.getValue(t)
        val c = x.actuales.firstOrNull { it.id == id } ?: return
        if (x.vista.guardando != null) return
        x.vista = x.vista.copy(guardando = id, mensaje = null)
        alcance.launch {
            val error = try { guardar(c) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { "No se pudo guardar esa imagen. Intenta con otra." }
            // el juego cambió de nombre mientras se guardaba: ya es otra búsqueda
            if (x.vista.guardando != id) return@launch
            if (error == null) x.elegida = id
            x.vista = x.vista.copy(guardando = null, mensaje = error)
        }
    }

    /** Se puso o cambió la clave: se vuelve a buscar desde el principio. */
    fun olvidar() { tipos.values.forEach { x -> x.busqueda?.cancel(); x.vistas.clear(); x.pendientes.clear(); x.huellas.clear(); x.revisadas.clear(); x.pagina = 0; x.agotado = false; x.actuales = emptyList(); x.vista = VistaArte(); x.primera = null; x.elegida = null; } }

    private fun cuantas(t: TipoImagen, n: Int) = if (n != 1) "$n ${plural(t)}" else when (t) { TipoImagen.Portada -> "una portada"; TipoImagen.Fondo -> "un fondo"; TipoImagen.Logo -> "un logo" }
    private fun plural(t: TipoImagen) = when (t) { TipoImagen.Portada -> "portadas"; TipoImagen.Fondo -> "fondos"; TipoImagen.Logo -> "logos" }

    companion object {
        const val Cuantas = 10
        /** Cuántas se revisan a la vez: conforme pasan, salen. */
        private const val PorTanda = 5
        /** Hasta cuántos de los 64 puntos de la huella pueden cambiar entre dos copias de la misma imagen (otro tamaño, otra compresión). */
        const val MismaImagen = 4
        const val SinRed = "Sin conexión: no se pudieron buscar imágenes. Revisa tu internet y vuelve a intentar."
    }
}
