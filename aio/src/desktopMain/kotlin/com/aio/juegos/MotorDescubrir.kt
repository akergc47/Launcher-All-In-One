package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.aio.datos.Rutas
import com.aio.juegos.motor.TrailerJuego
import com.aio.juegos.motor.AlmacenArchivo
import com.aio.juegos.motor.DataFolders
import com.aio.juegos.motor.DownloadSource
import com.aio.juegos.motor.DownloadSourceParser
import com.aio.juegos.motor.DownloadSourceStore
import com.aio.juegos.motor.EntryTag
import com.aio.juegos.motor.FuentesDatos
import com.aio.juegos.motor.CoincidenciaSteam
import com.aio.juegos.motor.InfoSteam
import com.aio.juegos.motor.KeyValueStore
import com.aio.juegos.motor.bool
import com.aio.juegos.motor.LecturaCatalogo
import com.aio.juegos.motor.PrecioMasBajo
import com.aio.juegos.motor.PreciosJuego
import com.aio.juegos.motor.DuracionJuego
import com.aio.juegos.motor.FichaTienda
import com.aio.juegos.motor.HowLongToBeat
import com.aio.juegos.motor.PrecioGog
import com.aio.juegos.motor.SourceEntry
import com.aio.juegos.motor.SourceFetcher
import com.aio.juegos.motor.SourceIndex
import com.aio.juegos.motor.SourceTrust
import com.aio.juegos.motor.tiendas.SteamLibrary
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import java.util.Locale

/** De dónde salen los datos de Steam, SteamSpy, CheapShark y Frankfurter (aparte para probar sin red). */
internal interface ProveedorCatalogo {
    fun buscar(nombre: String): CoincidenciaSteam?
    fun detalles(appId: String): InfoSteam?
    fun etiquetas(appId: String): Triple<List<String>, Int?, Int?>
    fun tiendas(): Map<String, String>
    fun ofertas(appId: String, tiendas: Map<String, String>): PreciosJuego
    fun tipoCambio(): Double?
    /** El tráiler de un juego (null: no tiene). */
    fun trailer(appId: String): TrailerJuego? = null
    /** Los juegos más conocidos con una etiqueta de la comunidad («Western»): por su app de Steam. */
    fun conEtiqueta(etiqueta: String): Map<String, JuegoEtiqueta> = emptyMap()
    /** Lo de Steam para la página del juego ([previa]: lo que ya se sabía); null: no lo tiene. Las tres lanzan IOException sin red. */
    fun ficha(appId: String, previa: FichaTienda): FichaTienda? = null
    fun gog(nombre: String): PrecioGog? = null
    /** La portada chica y el fondo de un juego que no está en Steam (GOG, Xbox o Epic); null: ninguna lo tiene. */
    fun portada(nombre: String): Pair<String, String?>? = null
    /** Cuánto dura (HowLongToBeat); null: no se encontró. */
    fun duracion(nombre: String): DuracionJuego? = null
}

/** Un juego en una tienda oficial. [pesos] null: no se sabe (se ofrece «Ver en tienda»). [aprox]: pasado de dólares. */
data class PrecioEnTienda(val tienda: String, val pesos: Double?, val enlace: String, val aprox: Boolean = false, val oferta: Boolean = false, val menor: Boolean = false) {
    val texto: String get() = pesos?.let { LecturaCatalogo.pesos(it) } ?: "Ver en tienda"
}

/** Steam, GOG, Epic y Xbox para un juego. Xbox no da sus precios sin clave: solo su enlace. */
internal object TiendasOficiales {
    fun lista(nombre: String, info: InfoSteam?, precios: PreciosJuego?, gog: com.aio.juegos.motor.PrecioGog?, cambio: Double?): List<PrecioEnTienda> {
        val q = com.aio.juegos.motor.Http.encode(nombre)
        val deGog = gog?.takeIf { cambio != null }?.let { PrecioEnTienda("GOG", it.usd * cambio!!, it.enlace, aprox = true, oferta = it.usd < it.normalUsd) }
        val epic = precios?.ofertas?.firstOrNull { it.tienda == "Epic" }?.takeIf { cambio != null }?.let { PrecioEnTienda("Epic", it.precioUsd * cambio!!, it.enlace, aprox = true, oferta = it.ahorro > 0) }
        val l = listOfNotNull(
            info?.let { PrecioEnTienda("Steam", it.precioCentavos?.let { c -> c / 100.0 }, "https://store.steampowered.com/app/${it.appId}/", oferta = it.descuento > 0) }
                ?: PrecioEnTienda("Steam", null, "https://store.steampowered.com/search/?term=$q"),
            deGog ?: PrecioEnTienda("GOG", null, gog?.enlace ?: "https://www.gog.com/en/games?query=$q"),
            epic ?: PrecioEnTienda("Epic", null, "https://store.epicgames.com/es-MX/browse?q=$q"),
            PrecioEnTienda("Xbox", null, "https://www.xbox.com/es-MX/search/results/games?q=$q"),
        )
        val menor = l.filter { it.pesos != null }.minByOrNull { it.pesos!! } ?: return l
        return l.map { if (it === menor) it.copy(menor = true) else it }
    }
}

/** Los servicios de verdad, cada uno con su espera entre pedidos ([FuentesDatos]). */
internal object ProveedorReal : ProveedorCatalogo {
    override fun buscar(nombre: String) = FuentesDatos.buscarCoincidencia(nombre)
    override fun detalles(appId: String) = FuentesDatos.detallesSteam(appId)
    override fun etiquetas(appId: String) = FuentesDatos.steamSpy(appId)
    override fun tiendas() = FuentesDatos.tiendasCheapShark()
    override fun ofertas(appId: String, tiendas: Map<String, String>) = FuentesDatos.ofertas(appId, tiendas)
    override fun tipoCambio() = FuentesDatos.tipoCambio()
    override fun trailer(appId: String) = FuentesDatos.trailer(appId)
    override fun conEtiqueta(etiqueta: String) = FuentesDatos.conEtiqueta(etiqueta)
    override fun ficha(appId: String, previa: FichaTienda) = FuentesDatos.fichaSteam(appId, previa)
    override fun gog(nombre: String) = FuentesDatos.gog(nombre)
    override fun portada(nombre: String) = com.aio.juegos.motor.ArteTiendas.portadaSinSteam(nombre)
    override fun duracion(nombre: String) = HowLongToBeat.lookup(nombre)?.takeIf { it.similarity >= 0.85 }?.let { DuracionJuego(it.mainHours, it.completionistHours) }
}

/** Un juego del catálogo: todas las entradas de tus fuentes que son el mismo juego. */
internal data class JuegoCatalogo(
    val clave: String,
    val nombre: String,
    val entradas: List<SourceEntry>,
    /** Las fuentes donde aparece, la favorita y las más confiables primero. */
    val fuentes: List<DownloadSource>,
    val bytes: Long?,
    val agregadoMs: Long,
)

/**
 * Descubrir de verdad: lee tus fuentes (listas JSON como las de Hydra, que agregas en Configuración › Juegos),
 * junta las entradas que son el mismo juego y, poco a poco y sin pasarse del ritmo de cada servicio, busca en
 * Steam su género, cómo se juega, su fecha, sus reseñas y su precio en pesos, y en CheapShark el de GOG, Humble y
 * Fanatical (en dólares, pasado a pesos con el tipo de cambio del día). Lo que encuentra se guarda en la carpeta
 * de datos (Juegos\Manifiestos) y no se vuelve a pedir hasta que tenga unos días. El estado cambia en la interfaz.
 *
 * Las fuentes (listas JSON) se leen completas una vez, porque no tienen páginas, y se guardan; pero a Steam solo se le
 * pregunta por los juegos que se ven en pantalla (y la fila de margen), y en dos pasos: primero la búsqueda (da la
 * portada y el precio en Steam) y después los detalles (géneros, fecha, reseñas, otras tiendas).
 */
internal class MotorDescubrir(
    raiz: Path = Rutas.datos.toPath().resolve("Juegos"),
    /** De dónde salen los datos de Steam y los precios (las pruebas ponen uno sin red). */
    private val proveedor: ProveedorCatalogo = ProveedorReal,
) {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val carpetas = DataFolders(raiz)
    val almacen: KeyValueStore = AlmacenArchivo(raiz.resolve("Ajustes.json"))
    val guardadas = DownloadSourceStore(almacen) { carpetas.downloads.resolve("Fuentes") }
    private val archivoSteam: Path get() = carpetas.manifests.resolve("descubrir-steam.json")
    private val archivoPrecios: Path get() = carpetas.manifests.resolve("descubrir-precios.json")

    var fuentes by mutableStateOf<List<DownloadSource>>(emptyList())
        private set
    var juegos by mutableStateOf<List<JuegoCatalogo>>(emptyList())
        private set
    /** Ya se leyeron las fuentes guardadas (aunque no haya). */
    var cargado by mutableStateOf(false)
        private set
    /** «Actualizando Mi fuente 1…» mientras se descarga una fuente. */
    var actualizando by mutableStateOf<String?>(null)
        private set
    /** Todas las entradas de tus fuentes (con actualizaciones sueltas), para buscar en Descargas. */
    var indice by mutableStateOf(SourceIndex(emptyList()))
        private set
    /** Lo que pasó al leer cada fuente que falló (para «Ver detalle»). */
    var informes by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    /** Datos de Steam por clave de juego. */
    var datos by mutableStateOf<Map<String, InfoSteam>>(emptyMap())
        internal set
    /** Precios de otras tiendas por app de Steam. */
    var precios by mutableStateOf<Map<String, PreciosJuego>>(emptyMap())
        private set
    var tipoCambio by mutableStateOf<Double?>(null)
        private set
    /** Juegos del catálogo marcados con «Favorito» en su página de descarga. */
    var favoritos by mutableStateOf<Set<String>>(emptySet())
        private set

    private var iniciado = false
    private val pedidos = LinkedHashSet<String>()
    /** Cuándo falló la última consulta de un juego (no se vuelve a intentar hasta pasados 2 minutos). */
    private val fallos = HashMap<String, Long>()
    private val candado = Any()
    private var tiendas: Map<String, String> = emptyMap()

    /** [enLinea]: false en las pruebas (no pide nada a internet). */
    fun iniciar(enLinea: Boolean = true) {
        if (iniciado) return
        iniciado = true
        favoritos = almacen.getString("descubrir_favoritos")?.let { t ->
            runCatching { org.json.JSONArray(t).let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } }.getOrNull()
        }.orEmpty()
        alcance.launch {
            val steam = leerMapa(archivoSteam) { InfoSteam.fromJson(it) }
            val prec = leerMapa(archivoPrecios) { PreciosJuego.fromJson(it) }
            val cambio = almacen.getString("tipo_cambio")?.let { runCatching { JSONObject(it) }.getOrNull() }
            withContext(Dispatchers.Main) {
                datos = steam
                precios = prec
                tipoCambio = cambio?.optDouble("mxn")?.takeIf { !it.isNaN() }
            }
            reconstruir()
            withContext(Dispatchers.Main) { cargado = true }
            if (!enLinea) return@launch
            actualizarTipoCambio(cambio?.optLong("ms") ?: 0L)
            delay(5_000)
            sincronizar(soloViejas = true)
        }
        if (enLinea) alcance.launch { trabajar() }
    }

    fun alternarFavorito(clave: String) {
        favoritos = if (clave in favoritos) favoritos - clave else favoritos + clave
        almacen.putString("descubrir_favoritos", org.json.JSONArray(favoritos.toList()).toString())
    }

    fun detener() {
        guardarDatos()
        alcance.cancel()
    }

    /**
     * Vuelve a leer las fuentes (las de internet se descargan; las de un archivo de tu PC se leen de nuevo).
     * [soloViejas]: solo las que tienen más de 6 horas. [solo]: solo esa fuente.
     */
    fun sincronizar(soloViejas: Boolean = false, solo: String? = null) {
        alcance.launch {
            var cambio = false
            for (f in guardadas.sources().filter { it.enabled && it.url != null && (solo == null || it.id == solo) }) {
                if (soloViejas && (f.lastSyncMs ?: 0L) > System.currentTimeMillis() - 6 * 3_600_000L) continue
                withContext(Dispatchers.Main) { actualizando = "Actualizando ${f.name}…" }
                guardadas.upsert(leerFuente(f))
                cambio = true
            }
            withContext(Dispatchers.Main) { actualizando = null }
            if (cambio) reconstruir()
        }
    }

    /**
     * Agrega una fuente: un enlace (https://…) o un archivo JSON de tu PC. Se lee enseguida; si no se pudo leer, queda
     * en la lista con el problema (y «Ver detalle»). [alTerminar] recibe la fuente como quedó.
     */
    fun agregarFuente(direccion: String, alTerminar: (DownloadSource) -> Unit = {}) {
        val d = direccion.trim().removeSurrounding("\"").trim()
        if (d.isEmpty()) return
        alcance.launch {
            val ya = guardadas.sources().firstOrNull { it.url.equals(d, ignoreCase = true) }
            val nueva = ya ?: DownloadSource(id = guardadas.newId(), name = nombreDeDireccion(d), url = d)
            withContext(Dispatchers.Main) { actualizando = "Leyendo ${nueva.name}…" }
            val leida = leerFuente(nueva)
            guardadas.upsert(leida)
            withContext(Dispatchers.Main) { actualizando = null }
            reconstruir()
            withContext(Dispatchers.Main) { alTerminar(leida) }
        }
    }

    fun quitarFuente(id: String) {
        alcance.launch {
            guardadas.remove(id)
            reconstruir()
        }
    }

    fun cambiarConfianza(id: String, confianza: SourceTrust) = cambiarFuente(id) { it.copy(trust = confianza) }

    /** Una sola fuente favorita: la que va primero en cada juego. */
    fun alternarFavorita(id: String) {
        alcance.launch {
            val lista = guardadas.sources()
            val era = lista.firstOrNull { it.id == id }?.favorite == true
            lista.forEach { f -> guardadas.upsert(f.copy(favorite = !era && f.id == id)) }
            reconstruir()
        }
    }

    fun activarFuente(id: String, activa: Boolean) = cambiarFuente(id) { it.copy(enabled = activa) }

    private fun cambiarFuente(id: String, cambio: (DownloadSource) -> DownloadSource) {
        alcance.launch {
            guardadas.sources().firstOrNull { it.id == id }?.let { guardadas.upsert(cambio(it)) }
            reconstruir()
        }
    }

    /** Lee una fuente y devuelve cómo quedó (con su nombre del JSON, cuántos juegos o el problema). */
    private suspend fun leerFuente(f: DownloadSource): DownloadSource {
        val url = f.url ?: return f
        return runCatching {
            val texto = if (esArchivo(url)) Files.readString(if (url.startsWith("file:", true)) Path.of(java.net.URI(url)) else Path.of(url))
            else SourceFetcher.fetch(url).text
            val leida = DownloadSourceParser.parse(texto, f.id)
            require(leida.entries.isNotEmpty()) { "La lista no tiene juegos con enlaces que AIO pueda usar." }
            guardadas.writeCache(f.id, texto)
            withContext(Dispatchers.Main) { informes = informes - f.id }
            f.copy(
                name = if (f.name == nombreDeDireccion(url)) leida.name ?: f.name else f.name,
                lastSyncMs = System.currentTimeMillis(), count = leida.entries.size, error = null,
            )
        }.getOrElse { e ->
            val informe = (e as? com.aio.juegos.motor.SourceFetchException)?.report ?: (e.message ?: e.javaClass.simpleName)
            withContext(Dispatchers.Main) { informes = informes + (f.id to informe) }
            f.copy(error = (e as? com.aio.juegos.motor.SourceFetchException)?.message ?: e.message ?: "No se pudo leer")
        }
    }

    private fun esArchivo(d: String): Boolean =
        d.startsWith("file:", ignoreCase = true) || Regex("""^[A-Za-z]:[\\/]""").containsMatchIn(d) || d.startsWith("/") || d.startsWith("\\\\")

    /** «fuente-1» de «https://ejemplo.com/fuente-1.json» (hasta que la fuente diga su nombre). */
    private fun nombreDeDireccion(d: String): String =
        d.substringBefore('?').trimEnd('/', '\\').substringAfterLast('/').substringAfterLast('\\').removeSuffix(".json").ifBlank { "Fuente" }.take(60)

    /** Busca en todas tus fuentes (para Descargas). [soloConfianza]: solo las marcadas «Confiable». */
    fun buscar(texto: String, etiquetas: Set<EntryTag>, masReciente: Boolean, soloConfianza: Boolean, limite: Int = 60): List<SourceEntry> {
        val porId = fuentes.associateBy { it.id }
        val filtros = SourceIndex.Filters(hideUntrusted = almacen.bool("dl_hide_untrusted", true), requiredTags = etiquetas)
        val orden = if (masReciente) SourceIndex.Sort.NEWEST else SourceIndex.Sort.RELEVANCE
        return indice.search(texto, porId, filtros, orden, limit = if (soloConfianza) 600 else limite)
            .filter { !soloConfianza || porId[it.sourceId]?.trust == SourceTrust.TRUSTED }
            .take(limite)
    }

    /**
     * Pide a Steam los datos de los juegos que se ven ([ventana], en ese orden) y, si hace falta para filtrar u ordenar,
     * de [extra]. Reemplaza lo pedido antes: lo que ya no se ve no se sigue pidiendo (lo que ya empezó termina).
     */
    fun pedir(ventana: List<String>, extra: List<String> = emptyList()) {
        synchronized(candado) {
            pedidos.clear()
            val ahora = System.currentTimeMillis()
            (ventana + extra).forEach { if (necesita(it) && ahora - (fallos[it] ?: 0L) > 2 * 60_000L) pedidos += it }
        }
    }

    /** Lo que falló se puede volver a pedir ya (las pruebas). */
    internal fun olvidarFallos() = synchronized(candado) { fallos.clear() }

    /** Cuántos juegos esperan sus datos de Steam (lo lee la prueba). */
    fun pendientes(): Int = synchronized(candado) { pedidos.size }

    /** Cuántas veces se le preguntó algo a Steam (búsquedas y detalles; lo mide la prueba). */
    val consultasSteam = java.util.concurrent.atomic.AtomicInteger(0)

    fun juego(clave: String?): JuegoCatalogo? = clave?.let { c -> juegos.firstOrNull { it.clave == c } }

    /** El precio más bajo de un juego (o null si no se sabe todavía o no se vende). */
    fun precio(clave: String): PrecioMasBajo? {
        val info = datos[clave]?.takeIf { !it.sinSteam } ?: return null
        return LecturaCatalogo.masBajo(info, precios[info.appId], tipoCambio)
    }

    // ---- la página de un juego de tus fuentes ----

    /** Lo de la página de cada juego que se abrió (Steam, GOG y HowLongToBeat), por su clave. */
    var fichas by mutableStateOf<Map<String, FichaTienda>>(emptyMap())
        private set

    private fun archivoFicha(clave: String): Path = carpetas.manifests.resolve("fichas").resolve(clave.replace(Regex("[^a-z0-9]+"), "-").take(80) + "-" + Integer.toHexString(clave.hashCode()) + ".json")

    /**
     * Completa la página de [clave]: primero lo guardado y luego, a la vez, lo que falte o esté viejo (Steam 7 días, GOG 1 día,
     * duración 30 días; 1 si no se encontró). Cada parte se ve en cuanto llega; sin red queda lo que había. [enLinea] false:
     * solo lo guardado.
     */
    suspend fun completarFicha(clave: String, enLinea: Boolean = true) = withContext(Dispatchers.IO) {
        val nombre = datos[clave]?.nombre?.takeIf { it.isNotBlank() } ?: juego(clave)?.nombre ?: return@withContext
        var f = fichas[clave] ?: runCatching { FichaTienda.fromJson(JSONObject(Files.readString(archivoFicha(clave)))) }.getOrDefault(FichaTienda())
        val turno = kotlinx.coroutines.sync.Mutex()
        suspend fun poner(cambio: (FichaTienda) -> FichaTienda) = turno.withLock {
            f = cambio(f)
            val lista = f
            withContext(Dispatchers.Main) { fichas = fichas + (clave to lista) }
        }
        poner { it }
        if (!enLinea) return@withContext
        val ahora = System.currentTimeMillis()
        val dia = 86_400_000L
        val vieja = f
        kotlinx.coroutines.coroutineScope {
            if (ahora - vieja.steamMs > 7 * dia) launch {
                // la app de Steam puede no saberse todavía (se abrió antes de que Descubrir la buscara)
                var info = datos[clave]
                if (info == null || (!info.sinSteam && !info.completo)) {
                    val nueva = juego(clave)?.let { j -> runCatching { buscarInfo(j) }.getOrNull() }
                    if (nueva != null) { info = nueva; withContext(Dispatchers.Main) { datos = datos + (clave to nueva) } }
                }
                val app = info?.takeIf { !it.sinSteam && it.appId.isNotBlank() }?.appId ?: return@launch
                val nueva = runCatching { proveedor.ficha(app, FichaTienda()) }.getOrNull() ?: return@launch
                poner { it.copy(desarrollador = nueva.desarrollador, editor = nueva.editor, clasificacion = nueva.clasificacion, generos = nueva.generos, acerca = nueva.acerca, capturas = nueva.capturas, trailer = nueva.trailer, steamMs = nueva.steamMs) }
                if (precios[app] == null) runCatching {
                    if (tiendas.isEmpty()) tiendas = proveedor.tiendas()
                    proveedor.ofertas(app, tiendas)
                }.getOrNull()?.let { p -> withContext(Dispatchers.Main) { precios = precios + (app to p) } }
            }
            if (ahora - vieja.gogMs > dia) launch {
                val r = runCatching { proveedor.gog(nombre) }
                if (r.isSuccess) poner { it.copy(gog = r.getOrNull(), gogMs = ahora) }
            }
            if (ahora - vieja.horasMs > (if (vieja.horas != null) 30 else 1) * dia) launch {
                val r = runCatching { proveedor.duracion(nombre) }
                if (r.isSuccess) poner { it.copy(horas = r.getOrNull(), horasMs = ahora) }
            }
        }
        runCatching { escribir(archivoFicha(clave), f.toJson()) }
    }

    /** Dónde queda en [fichas] lo de la tienda de un juego de tu biblioteca (con otro nombre u otra app se busca de nuevo). */
    fun claveMia(nombre: String, appId: String?): String = "mio:" + (appId?.takeIf { it.isNotBlank() } ?: NombresCatalogo.clave(nombre))

    /**
     * Lo de Steam para un juego de tu biblioteca (de qué trata, estudio, clasificación, año y capturas): primero lo guardado y,
     * si falta o es viejo (7 días; 1 si Steam no lo tenía), se pide. false: no hubo internet y no había nada guardado.
     */
    suspend fun completarMio(nombre: String, appId: String?, enLinea: Boolean = true): Boolean = withContext(Dispatchers.IO) {
        val clave = claveMia(nombre, appId)
        suspend fun poner(f: FichaTienda) = withContext(Dispatchers.Main) { fichas = fichas + (clave to f) }
        val previa = fichas[clave] ?: runCatching { FichaTienda.fromJson(JSONObject(Files.readString(archivoFicha(clave)))) }.getOrNull()
        if (previa != null) poner(previa)
        val hay = previa != null && previa.steamMs > 0
        val dias = if (previa?.descripcion == null && previa?.capturas.isNullOrEmpty()) 1 else 7
        val ahora = System.currentTimeMillis()
        if (!enLinea || (hay && ahora - previa.steamMs < dias * 86_400_000L)) return@withContext hay
        val nueva = try {
            (appId?.takeIf { it.isNotBlank() } ?: proveedor.buscar(nombre)?.id)?.let { proveedor.ficha(it, FichaTienda()) } ?: FichaTienda(steamMs = ahora)
        } catch (e: java.io.IOException) { return@withContext hay } catch (e: org.json.JSONException) { return@withContext hay }
        // si ahora no contesta con nada, lo que ya se sabía sirve más
        if (hay && nueva.descripcion == null && nueva.capturas.isEmpty()) return@withContext true
        poner(nueva)
        runCatching { escribir(archivoFicha(clave), nueva.toJson()) }
        true
    }

    /** El tráiler de Steam de un juego, con lo guardado de su página si ya está. Bloquea: en IO. */
    fun trailerDe(clave: String): TrailerJuego? = fichas[clave]?.takeIf { it.steamMs > 0 }?.trailer ?: trailer(clave)

    /** Los precios de las tiendas oficiales: con precio si se sabe y, si no, solo el enlace a la tienda. La más barata, marcada. */
    fun preciosEnTiendas(clave: String): List<PrecioEnTienda> {
        val info = datos[clave]?.takeIf { !it.sinSteam && it.appId.isNotBlank() }
        val nombre = info?.nombre?.takeIf { it.isNotBlank() } ?: juego(clave)?.nombre ?: return emptyList()
        return TiendasOficiales.lista(nombre, info, info?.let { precios[it.appId] }, fichas[clave]?.gog, tipoCambio)
    }

    // ---- los parecidos a un juego (la página del juego) ----

    /** Los juegos de cada etiqueta ya pedida: clave del catálogo → su app de Steam y lo que se sabe. */
    private val porEtiqueta = java.util.concurrent.ConcurrentHashMap<String, Map<String, Pair<String, JuegoEtiqueta>>>()

    /** Las bases ya completas (de la página de un juego que se abrió hace poco): al volver al panel salen al momento. */
    private val basesHechas = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, BaseSimilares>>()

    private fun archivoEtiqueta(e: String): Path = carpetas.manifests.resolve("etiquetas").resolve(e.lowercase().replace(Regex("[^a-z0-9]+"), "-").take(60) + "-" + Integer.toHexString(e.hashCode()) + ".json")

    private fun porClave(l: Map<String, JuegoEtiqueta>) = l.entries.associate { (app, j) -> NombresCatalogo.clave(j.nombre) to (app to j) }

    /** Los juegos de la etiqueta [e] guardados en el disco, y si ya hay que pedirlos otra vez (cambian poco: 14 días). */
    private fun etiquetaGuardada(e: String): Pair<Map<String, Pair<String, JuegoEtiqueta>>, Boolean>? = runCatching {
        val o = JSONObject(Files.readString(archivoEtiqueta(e)))
        val l = o.getJSONObject("juegos").let { x -> x.keySet().associateWith { k -> x.getJSONArray(k).let { JuegoEtiqueta(it.getString(0), it.optInt(1)) } } }
        porClave(l).takeIf { it.isNotEmpty() }?.let { it to (System.currentTimeMillis() - o.getLong("ms") > 14 * 86_400_000L) }
    }.getOrNull()

    private fun guardarEtiqueta(e: String, l: Map<String, JuegoEtiqueta>) {
        runCatching {
            val f = archivoEtiqueta(e)
            Files.createDirectories(f.parent)
            val x = JSONObject(); l.forEach { (app, j) -> x.put(app, org.json.JSONArray(listOf(j.nombre, j.positivas))) }
            val temp = f.resolveSibling(f.fileName.toString() + ".tmp")
            Files.writeString(temp, JSONObject().put("ms", System.currentTimeMillis()).put("juegos", x).toString())
            Files.move(temp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /**
     * Lo que hace falta para hallar parecidos a [nombre] en el catálogo: sus propios datos de Steam (de lo guardado o
     * pedidos ahora) y qué juegos comparten sus etiquetas más propias. Cada parte se avisa con [alAvanzar] en cuanto llega, así
     * la lista sale enseguida y va mejorando; las etiquetas se piden a la vez (cada servicio con su ritmo) y quedan guardadas en
     * el disco. En IO. [enLinea] false: solo lo guardado.
     */
    suspend fun parecidosA(nombre: String, appId: String?, enLinea: Boolean = true, alAvanzar: suspend (BaseSimilares) -> Unit = {}): BaseSimilares {
        val clave = NombresCatalogo.clave(nombre)
        basesHechas[clave]?.takeIf { System.currentTimeMillis() - it.first < 6 * 3_600_000L }?.let { return it.second }
        var info = datos[clave]?.takeIf { !it.sinSteam && it.completo }
            ?: datos.values.firstOrNull { appId != null && it.appId == appId && it.completo && !it.sinSteam }
        val sinRed = java.util.concurrent.atomic.AtomicBoolean(false)
        fun <T> intentar(bloque: () -> T?): T? = try { bloque() } catch (e: java.io.IOException) { sinRed.set(true); null } catch (e: Exception) { null }
        val comunes = HashMap<String, CoincidenciaEtiquetas>()
        val raras = HashSet<String>()
        val yaSumadas = HashSet<String>()
        // lo que se tenga de sus etiquetas, siempre en el orden del juego: el resultado no depende de cuál contestó primero
        fun sumar(e: String, l: Map<String, Pair<String, JuegoEtiqueta>>) {
            if (!yaSumadas.add(e)) return
            if (l.size < 100) raras += e
            for ((k, x) in l) comunes[k] = comunes[k]?.let { it.copy(etiquetas = it.etiquetas + e, positivas = maxOf(it.positivas, x.second.positivas)) } ?: CoincidenciaEtiquetas(x.first, setOf(e), x.second.positivas)
        }
        fun base() = BaseSimilares(info, HashMap(comunes), sinRed.get(), HashSet(raras))
        // sin esperar a nadie: por saga y géneros (y por las etiquetas ya conocidas)
        if (info == null || !enLinea) alAvanzar(base())
        if (info == null && enLinea) {
            val app = appId?.takeIf { it.isNotBlank() } ?: intentar { proveedor.buscar(nombre)?.id }
            if (app != null) coroutineScope {
                // la ficha y las etiquetas son de dos servicios: a la vez
                val ficha = async(Dispatchers.IO) { intentar { proveedor.detalles(app) } }
                val spy = async(Dispatchers.IO) { intentar { proveedor.etiquetas(app) } }
                ficha.await()?.let { d ->
                    val (etiquetas, pos, neg) = spy.await() ?: Triple(emptyList(), null, null)
                    val nueva = d.copy(etiquetas = etiquetas, positivas = pos, negativas = neg, completo = true)
                    info = nueva
                    if (etiquetas.isNotEmpty()) withContext(Dispatchers.Main) { datos = datos + (clave to nueva) }
                }
            }
        }
        val propias = Similares.propias(info?.etiquetas.orEmpty())
        val faltan = ArrayList<String>()
        for (e in propias) {
            val memoria = porEtiqueta[e]
            if (memoria != null) { sumar(e, memoria); continue }
            val (l, vieja) = etiquetaGuardada(e) ?: run { faltan += e; null to false }
            if (l == null) continue
            sumar(e, l)
            // vieja sirve para mostrar ya; se renueva para la próxima
            if (vieja && enLinea) alcance.launch { runCatching { proveedor.conEtiqueta(e) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { n -> guardarEtiqueta(e, n); porEtiqueta[e] = porClave(n) } } else porEtiqueta[e] = l
        }
        if (enLinea && faltan.isNotEmpty()) {
            alAvanzar(base())
            val candadoSuma = kotlinx.coroutines.sync.Mutex()
            coroutineScope {
                faltan.map { e ->
                    async(Dispatchers.IO) {
                        val l = intentar { proveedor.conEtiqueta(e) }?.takeIf { it.isNotEmpty() } ?: return@async
                        guardarEtiqueta(e, l)
                        val m = porClave(l)
                        porEtiqueta[e] = m
                        val ahora = candadoSuma.withLock { sumar(e, m); base() }
                        alAvanzar(ahora)
                    }
                }.awaitAll()
            }
        }
        return base().also { if (enLinea && !it.sinRed && it.info != null) basesHechas[clave] = System.currentTimeMillis() to it }
    }

    /** [parecidosA] por partes: cada vez que se sabe algo más, y al final completo. */
    fun parecidosPorPartes(nombre: String, appId: String?, enLinea: Boolean = true): kotlinx.coroutines.flow.Flow<BaseSimilares> =
        channelFlow { send(parecidosA(nombre, appId, enLinea) { send(it) }) }.flowOn(Dispatchers.IO)

    /** El tráiler de un juego del catálogo (null: no tiene o no está en Steam). Bloquea: en IO; sin red, lanza IOException. */
    fun trailer(clave: String, appId: String? = null): TrailerJuego? {
        val app = appId ?: datos[clave]?.let { if (it.sinSteam) return null else it.appId } ?: juego(clave)?.let { proveedor.buscar(it.nombre)?.id } ?: return null
        return proveedor.trailer(app)
    }

    // ---- por dentro ----

    private fun necesita(clave: String): Boolean {
        val info = datos[clave] ?: return true
        if (!info.sinSteam && !info.completo) return true
        val viejo = System.currentTimeMillis() - info.revisadoMs > 3 * 86_400_000L
        if (info.sinSteam && info.portada == null) return true
        if (info.sinSteam) return System.currentTimeMillis() - info.revisadoMs > 14 * 86_400_000L
        val p = precios[info.appId]
        return viejo || p == null || System.currentTimeMillis() - p.revisadoMs > 86_400_000L
    }

    /** Lee las fuentes guardadas y arma el catálogo. */
    private suspend fun reconstruir() {
        val lista = guardadas.sources()
        val porId = lista.associateBy { it.id }
        val entradas = ArrayList<SourceEntry>()
        // las fuentes «No confiable» no entran si así está en los ajustes de descargas (de fábrica, no entran)
        val ocultar = almacen.bool("dl_hide_untrusted", true)
        for (f in lista.filter { it.enabled && !(ocultar && it.trust == SourceTrust.UNTRUSTED) }) {
            val texto = guardadas.readCache(f.id) ?: continue
            runCatching { DownloadSourceParser.parse(texto, f.id).entries }.getOrNull()?.let { entradas += it }
        }
        val catalogo = agrupar(entradas, porId)
        val todo = SourceIndex(entradas)
        withContext(Dispatchers.Main) {
            fuentes = lista
            juegos = catalogo
            indice = todo
        }
    }

    private suspend fun trabajar() {
        var sinGuardar = 0
        while (alcance.isActive) {
            if (procesarUno()) {
                if (++sinGuardar >= 10) { guardarDatos(); sinGuardar = 0 }
            } else {
                if (sinGuardar > 0) { guardarDatos(); sinGuardar = 0 }
                delay(1_000)
            }
        }
    }

    /**
     * Hace una consulta pendiente: primero la búsqueda (sin app de Steam todavía) de lo que se ve, que da la portada y
     * el precio en Steam; cuando ya no queda ninguna, los detalles del que sigue. false si no hay nada pendiente.
     */
    internal suspend fun procesarUno(): Boolean {
        val (clave, busqueda) = synchronized(candado) {
            // sin portada todavía: los que nunca se han buscado y los que se supo que no están en Steam antes de buscar en otras tiendas
            val sinApp = pedidos.firstOrNull { k -> datos[k].let { it == null || (it.sinSteam && it.portada == null) } }
            (sinApp ?: pedidos.firstOrNull()) to (sinApp != null)
        }
        if (clave == null) return false
        val j = juego(clave)
        if (j == null || !necesita(clave)) { synchronized(candado) { pedidos.remove(clave) }; return true }
        if (busqueda) {
            val info = runCatching { buscarApp(j) }.getOrNull()
            if (info != null) withContext(Dispatchers.Main) { datos = datos + (clave to info) }
            // si no está en Steam o falló, ya no hay segundo paso
            if (info == null || info.sinSteam) synchronized(candado) { pedidos.remove(clave); if (info?.portada == null) fallos[clave] = System.currentTimeMillis() }
            return true
        }
        val info = runCatching { buscarInfo(j) }.getOrNull()
        synchronized(candado) { pedidos.remove(clave); if (info == null) fallos[clave] = System.currentTimeMillis() }
        if (info != null) withContext(Dispatchers.Main) { datos = datos + (clave to info) }
        val app = info?.takeIf { !it.sinSteam }?.appId
        if (app != null) {
            val p = runCatching {
                if (tiendas.isEmpty()) tiendas = proveedor.tiendas()
                proveedor.ofertas(app, tiendas)
            }.getOrNull()
            if (p != null) withContext(Dispatchers.Main) { precios = precios + (app to p) }
        }
        return true
    }

    /** Primer paso: la búsqueda en Steam (su app, su nombre y su precio en pesos). */
    private fun buscarApp(j: JuegoCatalogo): InfoSteam {
        consultasSteam.incrementAndGet()
        val c = proveedor.buscar(j.nombre) ?: return sinSteam(j)
        return InfoSteam(appId = c.id, nombre = c.nombre, precioCentavos = c.precioCentavos, descuento = c.descuento, completo = false, portada = c.portada, fondo = c.fondo)
    }

    /** No está en Steam: su portada se busca en las otras tiendas (sin red queda sin buscar, para la próxima vez). */
    private fun sinSteam(j: JuegoCatalogo): InfoSteam {
        val arte = try { proveedor.portada(j.nombre) ?: ("" to null) } catch (e: java.io.IOException) { null }
        return InfoSteam(appId = "", nombre = j.nombre, sinSteam = true, portada = arte?.first, fondo = arte?.second)
    }

    /** Segundo paso: géneros, fecha, reseñas y precio de Steam. */
    private fun buscarInfo(j: JuegoCatalogo): InfoSteam? {
        val previa = datos[j.clave]
        val app = previa?.appId?.takeIf { it.isNotBlank() && !previa.sinSteam }
            ?: run { consultasSteam.incrementAndGet(); proveedor.buscar(j.nombre)?.id }
            ?: return sinSteam(j)
        consultasSteam.incrementAndGet()
        val d = proveedor.detalles(app) ?: return if (previa?.portada != null) InfoSteam(appId = "", nombre = j.nombre, sinSteam = true, portada = previa.portada, fondo = previa.fondo) else sinSteam(j)
        val (etiquetas, pos, neg) = runCatching { proveedor.etiquetas(app) }.getOrDefault(Triple(previa?.etiquetas.orEmpty(), previa?.positivas, previa?.negativas))
        return d.copy(etiquetas = etiquetas, positivas = pos, negativas = neg, completo = true, portada = previa?.portada, fondo = previa?.fondo)
    }

    private suspend fun actualizarTipoCambio(ultimoMs: Long) {
        if (tipoCambio != null && System.currentTimeMillis() - ultimoMs < 12 * 3_600_000L) return
        val t = proveedor.tipoCambio() ?: return
        almacen.putString("tipo_cambio", JSONObject().put("mxn", t).put("ms", System.currentTimeMillis()).toString())
        withContext(Dispatchers.Main) { tipoCambio = t }
    }

    /** Olvida lo consultado en internet (Almacenamiento): si no, al cerrar se volvería a guardar. Lo que se ve se vuelve a pedir. En el hilo de la interfaz. */
    fun olvidarConsultado() { datos = emptyMap(); precios = emptyMap(); synchronized(candado) { fallos.clear() } }

    private fun guardarDatos() {
        val d = datos
        val p = precios
        runCatching {
            escribir(archivoSteam, JSONObject().also { o -> d.forEach { (k, v) -> o.put(k, v.toJson()) } })
            escribir(archivoPrecios, JSONObject().also { o -> p.forEach { (k, v) -> o.put(k, v.toJson()) } })
        }
    }

    private fun escribir(archivo: Path, o: JSONObject) {
        Files.createDirectories(archivo.parent)
        val temp = archivo.resolveSibling(archivo.fileName.toString() + ".tmp")
        Files.writeString(temp, o.toString())
        Files.move(temp, archivo, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
    }

    private fun <T> leerMapa(archivo: Path, leer: (JSONObject) -> T): Map<String, T> = runCatching {
        val o = JSONObject(Files.readString(archivo))
        o.keySet().mapNotNull { k -> o.optJSONObject(k)?.let { v -> runCatching { k to leer(v) }.getOrNull() } }.toMap()
    }.getOrDefault(emptyMap())

    companion object {
        /** Junta las entradas por juego (sin actualizaciones sueltas), la fuente favorita y la más confiable primero. */
        fun agrupar(entradas: List<SourceEntry>, fuentes: Map<String, DownloadSource>): List<JuegoCatalogo> =
            entradas.asSequence()
                .filter { EntryTag.UPDATE !in it.tags }
                .groupBy { NombresCatalogo.clave(it.title) }
                .filterKeys { it.length >= 2 }
                .map { (clave, lista) ->
                    val orden = lista.sortedWith(
                        compareByDescending<SourceEntry> { fuentes[it.sourceId]?.favorite == true }
                            .thenBy { fuentes[it.sourceId]?.trust?.ordinal ?: 1 }
                            .thenByDescending { it.uploadMs ?: 0L },
                    )
                    JuegoCatalogo(
                        clave = clave,
                        nombre = orden.map { NombresCatalogo.nombre(it.title) }.minByOrNull { it.length } ?: clave,
                        entradas = orden,
                        fuentes = orden.mapNotNull { fuentes[it.sourceId] }.distinctBy { it.id },
                        bytes = orden.firstNotNullOfOrNull { it.sizeBytes },
                        agregadoMs = lista.maxOf { it.uploadMs ?: 0L },
                    )
                }
                .toList()
    }
}

/** Nombres de juego a partir de los títulos de las fuentes. */
internal object NombresCatalogo {
    // ediciones que son el mismo juego («Deluxe Edition»); las que suelen ser otro producto (Remastered,
    // Definitive, Legendary…) no se juntan
    private val edicion = Regex(
        """\b(digital deluxe|super deluxe|deluxe|goty|game of the year)( edition| ed| bundle)?\b|\b(ultimate|gold|complete|premium|collectors?|special|standard|launch)( edition| bundle)\b""",
    )
    // grupos y etiquetas de la versión, solo al final («… fitgirl», «… rune»), para no tocar nombres como «Rune II»
    private val grupos = Regex("""( (repack|fitgirl|dodi|elamigos|kaoskrew|gog|steamrip|rune|tenoke|flt|codex|skidrow|empress|razor1911|portable|multi ?\d*|build \d+))+$""")

    /** La clave con que se juntan las entradas del mismo juego. */
    fun clave(titulo: String): String =
        DownloadSourceParser.normalize(titulo).replace(edicion, " ").replace(grupos, " ").replace(Regex("""\s+"""), " ").trim()

    /** El nombre para mostrar: sin [grupo], (notas), versión, «+ DLC» ni «Repack». */
    fun nombre(titulo: String): String {
        var t = titulo.replace(Regex("""\[[^\]]*]|\([^)]*\)|\{[^}]*}"""), " ")
        t = t.replace(Regex("""(?i)\s[-–—]\s*(fitgirl|dodi|elamigos|kaoskrew|repack).*$"""), " ")
        t = t.replace(Regex("""(?i)\b(v|ver\.?|version|build)\s?\d[\w.\-]*"""), " ")
        t = t.replace(Regex("""(?i)\s*\+\s*\d*\s*(dlcs?|bonus|updates?|ost|soundtracks?)\b.*$"""), " ")
        t = t.replace(Regex("""(?i)\b(repack|multi\s?\d+)\b"""), " ")
        t = t.replace(Regex("""\s+"""), " ").trim().trimEnd('-', '–', '—', ',', ':', '.').trim()
        return t.ifEmpty { titulo.trim() }
    }

    /** «46 GB», «7 GB», «0.3 GB». */
    fun peso(bytes: Long?): String? {
        val gb = (bytes ?: return null) / (1024.0 * 1024 * 1024)
        return when {
            gb >= 10 -> "${Math.round(gb)} GB"
            else -> "%.1f".format(Locale.US, gb).removeSuffix(".0") + " GB"
        }
    }

    fun gb(bytes: Long?): Double? = bytes?.let { it / (1024.0 * 1024 * 1024) }
}

/** La portada chica y el fondo: los que dijo la tienda o, en lo guardado de antes, la dirección de siempre de Steam. */
internal val InfoSteam.miniatura: String? get() = portada?.ifEmpty { null } ?: appId.takeIf { !sinSteam && it.isNotBlank() }?.let { SteamLibrary.coverUrlSmall(it) }
internal val InfoSteam.aLoAncho: String? get() = fondo ?: appId.takeIf { !sinSteam && it.isNotBlank() }?.let { SteamLibrary.heroUrl(it) }

/** Cómo se ve cada juego del catálogo (lo que necesitan Descubrir, el destacado y la página de descarga). */
internal object VistaCatalogo {
    private val colores = listOf(
        0xFF7A2E2E, 0xFF2E4A7A, 0xFF3D2E7A, 0xFF2E6B5A, 0xFF7A5A2E, 0xFF4A4F5C,
        0xFF2E5F7A, 0xFF6B2E5A, 0xFF5A6B2E, 0xFF7A3D2E, 0xFF2F6E3B, 0xFF6B4F2E,
    ).map { Color(it) }

    fun color(clave: String): Color = colores[Math.floorMod(clave.hashCode(), colores.size)]

    /** Géneros de Steam (por id) a los del filtro. */
    private val generosSteam = mapOf(
        1 to GeneroJuego.Accion, 25 to GeneroJuego.Aventura, 3 to GeneroJuego.RPG, 2 to GeneroJuego.Estrategia,
        9 to GeneroJuego.Carreras, 18 to GeneroJuego.Deportes, 23 to GeneroJuego.Indie,
    )

    /** Etiquetas de la comunidad, en español, para el detalle («RPG · Mundo abierto · 98 GB»). */
    private val etiquetas = linkedMapOf(
        "Action" to "Acción", "Adventure" to "Aventura", "RPG" to "RPG", "JRPG" to "JRPG", "Action RPG" to "RPG de acción",
        "Metroidvania" to "Metroidvania", "Roguelike" to "Roguelike", "Roguelite" to "Roguelite", "Souls-like" to "Soulslike",
        "Open World" to "Mundo abierto", "Horror" to "Terror", "Survival Horror" to "Terror", "Psychological Horror" to "Terror",
        "Card Game" to "Cartas", "Deckbuilding" to "Cartas", "Simulation" to "Simulación", "Farming Sim" to "Granja",
        "Racing" to "Carreras", "Sports" to "Deportes", "Strategy" to "Estrategia", "Turn-Based Strategy" to "Estrategia por turnos",
        "Turn-Based Combat" to "Por turnos", "Turn-Based Tactics" to "Táctica por turnos", "FPS" to "Shooter", "Shooter" to "Shooter",
        "Third-Person Shooter" to "Shooter", "Platformer" to "Plataformas", "2D Platformer" to "Plataformas", "Puzzle" to "Puzles",
        "Survival" to "Supervivencia", "Sandbox" to "Sandbox", "Fighting" to "Peleas", "Stealth" to "Sigilo",
        "Hack and Slash" to "Hack and slash", "Visual Novel" to "Novela visual", "City Builder" to "Construcción",
        "Battle Royale" to "Battle royale", "MMORPG" to "MMO", "Party Game" to "Fiesta", "Indie" to "Indie",
    )
    private val etiquetasTirador = setOf("FPS", "Shooter", "Third-Person Shooter", "First-Person", "Looter Shooter")
    private val etiquetasTerror = setOf("Horror", "Survival Horror", "Psychological Horror")

    /** Una etiqueta de la comunidad en español (null: no es de las que se muestran). */
    fun etiqueta(e: String): String? = etiquetas[e]

    fun generos(info: InfoSteam?): Set<GeneroJuego> {
        info ?: return emptySet()
        val r = info.generos.mapNotNull { generosSteam[it] }.toMutableSet()
        if (info.etiquetas.any { it in etiquetasTirador }) r += GeneroJuego.Shooter
        if (info.etiquetas.any { it in etiquetasTerror }) r += GeneroJuego.Terror
        return r
    }

    fun tipos(info: InfoSteam?): Set<TipoJuego> {
        info ?: return emptySet()
        val r = HashSet<TipoJuego>()
        for ((id, nombre) in info.categorias) {
            val n = nombre.lowercase(Locale.ROOT)
            when {
                id == 2 || "un jugador" in n || "single" in n -> r += TipoJuego.UnJugador
                id == 39 || (("cooperativo" in n || "co-op" in n) && ("pantalla" in n || "split" in n || "shared" in n)) -> {
                    r += TipoJuego.CoopLocal; r += TipoJuego.Cooperativo
                }
                id == 9 || id == 38 || id == 48 || "cooperativo" in n || "co-op" in n -> r += TipoJuego.Cooperativo
                id == 1 || id == 20 || id == 24 || id == 36 || id == 49 || "multijugador" in n || "multi-player" in n || "jcj" in n || "pvp" in n -> r += TipoJuego.Multijugador
            }
            if (Regex("""\b(vr|rv)\b""").containsMatchIn(n)) r += TipoJuego.VR
        }
        return r
    }

    /** «RPG · Mundo abierto» (hasta dos descriptores) para el detalle de la tarjeta. */
    fun descriptores(info: InfoSteam?, cuantos: Int = 2): List<String> {
        info ?: return emptyList()
        val r = LinkedHashSet<String>()
        info.etiquetas.forEach { e -> etiquetas[e]?.let { if (r.size < cuantos) r += it } }
        if (r.isEmpty()) generos(info).forEach { if (r.size < cuantos) r += it.titulo }
        if (r.size < cuantos) when {
            TipoJuego.CoopLocal in tipos(info) -> r += "Coop. local"
            TipoJuego.Cooperativo in tipos(info) -> r += "Coop."
        }
        return r.toList()
    }

    fun tarjeta(j: JuegoCatalogo, info: InfoSteam?, precio: PrecioMasBajo?): TarjetaDescubrir {
        val i = info?.takeIf { !it.sinSteam }
        val peso = NombresCatalogo.peso(j.bytes)
        return TarjetaDescubrir(
            id = j.clave,
            nombre = i?.nombre?.takeIf { it.isNotBlank() } ?: j.nombre,
            detalle = (descriptores(i) + listOfNotNull(peso)).joinToString(" · ").ifEmpty { "${j.entradas.size} versiones" },
            color = color(j.clave),
            fuentes = j.fuentes.map { FuenteJuego(it.name) },
            precio = precio?.let { "${LecturaCatalogo.pesos(it.pesos)} · ${it.tienda}" },
            portada = info?.miniatura, fondo = info?.aLoAncho,
            generoCorto = descriptores(i).joinToString(" · "),
            pesoTexto = peso,
            generos = generos(i),
            tipos = tipos(i),
            pesoGb = NombresCatalogo.gb(j.bytes),
            steam = i?.porcentaje,
            lanzamiento = i?.lanzamiento ?: i?.anio?.let { LocalDate.of(it, 1, 1) },
            precioMxn = precio?.pesos,
            enOferta = precio?.enOferta == true,
            agregado = j.agregadoMs,
            resenas = i?.let { x -> if (x.positivas == null && x.negativas == null) null else (x.positivas ?: 0) + (x.negativas ?: 0) },
            datosListos = info?.let { it.sinSteam || it.completo } == true,
        )
    }

    /** Los más nuevos de tus fuentes que ya tienen sus datos de Steam (hasta 5), para el destacado. */
    fun destacados(juegos: List<JuegoCatalogo>, datos: Map<String, InfoSteam>, precio: (String) -> PrecioMasBajo?): List<DestacadoDescubrir> {
        val elegidos = juegos.asSequence().filter { datos[it.clave]?.let { d -> !d.sinSteam } == true }
            .sortedByDescending { it.agregadoMs }.take(5).toList()
            // mientras llegan los datos de Steam, el más nuevo con lo que dice tu fuente
            .ifEmpty { juegos.sortedByDescending { it.agregadoMs }.take(1) }
        return elegidos.mapIndexed { n, j ->
            val i = datos[j.clave] ?: InfoSteam(appId = "", nombre = j.nombre)
            val fuentes = j.fuentes.size
            DestacadoDescubrir(
                etiqueta = "DESTACADO DE TUS FUENTES",
                descripcion = i.descripcion,
                titulo = i.nombre.ifBlank { j.nombre },
                datos = listOfNotNull(
                    descriptores(i, 1).firstOrNull(),
                    NombresCatalogo.peso(j.bytes),
                    j.fuentes.firstOrNull()?.let { if (fuentes > 1) "${it.name} +${fuentes - 1}" else it.name },
                    i.porcentaje?.let { "Steam $it %" },
                ),
                precio = precio(j.clave)?.let { "Desde ${LecturaCatalogo.pesos(it.pesos)} MXN · ${it.tienda}" },
                degradado = listOf(0f to color(j.clave), 0.55f to Color(0xFF3D2E7A), 1f to Color(0xFF0B0D12)),
                fondo = i.aLoAncho,
                total = elegidos.size,
                actual = n,
                id = j.clave,
            )
        }
    }

    /** La página de descarga de un juego. */
    fun descarga(j: JuegoCatalogo, info: InfoSteam?, carpetaJuegos: String, ahora: Long = System.currentTimeMillis()): DatosDescarga {
        val i = info?.takeIf { !it.sinSteam }
        val nombre = i?.nombre?.takeIf { it.isNotBlank() } ?: j.nombre
        val fuentes = j.fuentes.associateBy { it.id }
        val opciones = j.entradas.mapIndexed { n, e ->
            val f = fuentes[e.sourceId]
            val idiomas = buildList {
                if (EntryTag.SPANISH in e.tags) add("Español")
                if (EntryTag.MULTILANG in e.tags) add("Varios idiomas")
            }
            val confiable = f?.trust == SourceTrust.TRUSTED
            OpcionDescarga(
                id = "${e.sourceId}:$n",
                fuente = f?.name ?: "Fuente",
                titulo = tituloVersion(e.title),
                detalle = listOfNotNull(
                    NombresCatalogo.peso(e.sizeBytes),
                    idiomas.joinToString(", ").ifEmpty { null },
                    if (confiable) "Confiable" else f?.trust?.label?.let { if (f.trust == SourceTrust.UNKNOWN) "Sin verificar" else it },
                    e.uploadMs?.let { "Actualizado ${haceCuanto(ahora - it)}" },
                ).joinToString(" · "),
                estado = when {
                    f?.favorite == true -> EstadoFuente.Favorita
                    confiable -> EstadoFuente.Disponible
                    else -> EstadoFuente.SinVerificar
                },
                pesoGb = NombresCatalogo.gb(e.sizeBytes),
                espanol = EntryTag.SPANISH in e.tags,
                preinstalada = EntryTag.PREINSTALLED in e.tags || EntryTag.PORTABLE in e.tags,
                rapida = e.uris.any { !it.startsWith("magnet:", ignoreCase = true) },
                confianza = (if (f?.favorite == true) 10 else 0) + (3 - (f?.trust?.ordinal ?: 1)),
                enlaces = e.uris,
            )
        }
        return DatosDescarga(
            id = j.clave,
            nombre = nombre,
            etiqueta = if (ahora - j.agregadoMs < 14 * 86_400_000L) "NUEVO EN TUS FUENTES" else "EN TUS FUENTES",
            datos = listOfNotNull(
                descriptores(i, 1).firstOrNull(),
                i?.porcentaje?.let { "Steam $it %" },
                (i?.lanzamiento?.year ?: i?.anio)?.let { "Lanzamiento $it" },
            ),
            descripcion = i?.descripcion,
            carpeta = "Carpeta: $carpetaJuegos\\${nombre.replace(Regex("""[\\/:*?"<>|]"""), "")}",
            degradadoPortada = listOf(0f to color(j.clave), 0.55f to Color(0xFF7A5A2E), 1f to color(j.clave)),
            portada = info?.miniatura,
            degradadoFondo = listOf(0f to color(j.clave), 0.55f to Color(0xFF3D2E7A), 1f to Color(0xFF0B0D12)),
            fondo = info?.aLoAncho,
            opciones = opciones,
        )
    }

    /** «Versión completa · v1.0.4» a partir del título de la fuente. */
    fun tituloVersion(titulo: String): String {
        val t = titulo.lowercase(Locale.ROOT)
        val tipo = when {
            Regex("""\bportable\b""").containsMatchIn(t) -> "Versión portable"
            Regex("""\bpre[\s\-_]?(installed|instalado|install)\b""").containsMatchIn(t) -> "Versión preinstalada"
            Regex("""\b(compact|compacta|lite)\b""").containsMatchIn(t) -> "Versión compacta"
            Regex("""\bgoty\b|game of the year""").containsMatchIn(t) -> "Edición GOTY"
            Regex("""\bdeluxe\b""").containsMatchIn(t) -> "Edición Deluxe"
            Regex("""\bultimate\b""").containsMatchIn(t) -> "Edición Ultimate"
            else -> "Versión completa"
        }
        val version = Regex("""(?i)\b(v\d[\w.\-]*|build\s?\d[\w.\-]*)""").find(titulo)?.value
        return listOfNotNull(tipo, version).joinToString(" · ")
    }

    /** «hace 2 días», «hace 3 h», «hace 5 min». */
    fun haceCuanto(ms: Long): String {
        val min = ms / 60_000
        return when {
            min < 1 -> "hace un momento"
            min < 60 -> "hace $min min"
            min < 24 * 60 -> "hace ${min / 60} h"
            min < 2 * 24 * 60 -> "hace 1 día"
            min < 30L * 24 * 60 -> "hace ${min / (24 * 60)} días"
            min < 60L * 24 * 60 -> "hace 1 mes"
            min < 365L * 24 * 60 -> "hace ${min / (30 * 24 * 60)} meses"
            min < 730L * 24 * 60 -> "hace 1 año"
            else -> "hace ${min / (365 * 24 * 60)} años"
        }
    }
}
