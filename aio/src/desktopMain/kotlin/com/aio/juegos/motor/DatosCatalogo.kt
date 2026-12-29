package com.aio.juegos.motor

import com.aio.juegos.JuegoEtiqueta
import java.text.Normalizer
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lo que se sabe de un juego del catálogo por la tienda de Steam y SteamSpy (sin cuenta): sus géneros, cómo se
 * juega, cuándo salió, su precio en pesos (exacto, de la tienda de México) y qué tan bien lo califican.
 */
internal data class InfoSteam(
    val appId: String,
    val nombre: String,
    /** Ids de género de Steam (1 Acción, 3 RPG…). */
    val generos: Set<Int> = emptySet(),
    /** Ids y nombres de las categorías (Un jugador, Cooperativo…). */
    val categorias: Map<Int, String> = emptyMap(),
    /** Etiquetas de la comunidad (SteamSpy), de la más votada a la menos. */
    val etiquetas: List<String> = emptyList(),
    val lanzamiento: LocalDate? = null,
    val anio: Int? = null,
    val proximamente: Boolean = false,
    /** Precio en centavos de peso (null: no se vende en Steam). */
    val precioCentavos: Int? = null,
    val descuento: Int = 0,
    val gratis: Boolean = false,
    val descripcion: String? = null,
    val positivas: Int? = null,
    val negativas: Int? = null,
    /** Se buscó y no está en Steam (para no volver a buscar en cada arranque). */
    val sinSteam: Boolean = false,
    val revisadoMs: Long = System.currentTimeMillis(),
    /**
     * false: solo se sabe su app de Steam, su nombre y su precio (lo que da la búsqueda: con eso ya se ve su portada);
     * faltan sus géneros, su fecha y sus reseñas, que se piden aparte cuando el juego está en pantalla.
     */
    val completo: Boolean = true,
    /** Su portada chica: la dirección que dio Steam o, si no está ahí, la de otra tienda («»: ninguna la tiene; null: no se ha buscado). */
    val portada: String? = null,
    /** Su imagen a lo ancho, de donde salió la portada. */
    val fondo: String? = null,
) {
    /** % de reseñas positivas (con al menos 10 reseñas). */
    val porcentaje: Int? get() {
        val p = positivas ?: return null
        val n = p + (negativas ?: 0)
        return if (n >= 10) Math.round(p * 100.0 / n).toInt() else null
    }

    fun toJson(): JSONObject = JSONObject()
        .put("appId", appId).put("nombre", nombre)
        .put("generos", JSONArray(generos.toList()))
        .put("categorias", JSONObject().also { o -> categorias.forEach { (k, v) -> o.put(k.toString(), v) } })
        .put("etiquetas", JSONArray(etiquetas))
        .put("lanzamiento", lanzamiento?.toString() ?: JSONObject.NULL)
        .put("anio", anio ?: JSONObject.NULL)
        .put("proximamente", proximamente)
        .put("precioCentavos", precioCentavos ?: JSONObject.NULL)
        .put("descuento", descuento).put("gratis", gratis)
        .put("descripcion", descripcion ?: JSONObject.NULL)
        .put("positivas", positivas ?: JSONObject.NULL).put("negativas", negativas ?: JSONObject.NULL)
        .put("sinSteam", sinSteam).put("revisadoMs", revisadoMs).put("completo", completo)
        .put("portada", portada ?: JSONObject.NULL).put("fondo", fondo ?: JSONObject.NULL)

    companion object {
        fun fromJson(o: JSONObject): InfoSteam = InfoSteam(
            appId = o.optString("appId"),
            nombre = o.optString("nombre"),
            generos = o.optJSONArray("generos")?.let { a -> (0 until a.length()).map { a.optInt(it) }.toSet() }.orEmpty(),
            categorias = o.optJSONObject("categorias")?.let { c -> c.keySet().associate { it.toInt() to c.optString(it) } }.orEmpty(),
            etiquetas = o.optJSONArray("etiquetas")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty(),
            lanzamiento = o.optString("lanzamiento").takeIf { !o.isNull("lanzamiento") && it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            anio = if (o.isNull("anio")) null else o.optInt("anio").takeIf { it > 0 },
            proximamente = o.optBoolean("proximamente"),
            precioCentavos = if (o.isNull("precioCentavos") || !o.has("precioCentavos")) null else o.optInt("precioCentavos"),
            descuento = o.optInt("descuento"),
            gratis = o.optBoolean("gratis"),
            descripcion = o.optString("descripcion").takeIf { !o.isNull("descripcion") && it.isNotBlank() },
            positivas = if (o.isNull("positivas") || !o.has("positivas")) null else o.optInt("positivas"),
            negativas = if (o.isNull("negativas") || !o.has("negativas")) null else o.optInt("negativas"),
            sinSteam = o.optBoolean("sinSteam"),
            revisadoMs = o.optLong("revisadoMs"),
            completo = o.optBoolean("completo", true),
            portada = if (o.isNull("portada")) null else o.optString("portada"),
            fondo = if (o.isNull("fondo")) null else o.optString("fondo"),
        )
    }
}

/** Una oferta de otra tienda (CheapShark, en dólares). */
internal data class OfertaTienda(val tienda: String, val precioUsd: Double, val normalUsd: Double, val ahorro: Int, val dealId: String) {
    val enlace: String get() = "https://www.cheapshark.com/redirect?dealID=$dealId"
}

/** Precios del juego: Steam exacto en pesos y las otras tiendas en dólares (se pasan a pesos con el tipo de cambio). */
internal data class PreciosJuego(val ofertas: List<OfertaTienda>, val revisadoMs: Long = System.currentTimeMillis()) {
    fun toJson(): JSONObject = JSONObject().put("revisadoMs", revisadoMs).put(
        "ofertas",
        JSONArray(ofertas.map { JSONObject().put("tienda", it.tienda).put("precio", it.precioUsd).put("normal", it.normalUsd).put("ahorro", it.ahorro).put("deal", it.dealId) }),
    )

    companion object {
        fun fromJson(o: JSONObject): PreciosJuego = PreciosJuego(
            ofertas = o.optJSONArray("ofertas")?.let { a ->
                (0 until a.length()).mapNotNull { i ->
                    a.optJSONObject(i)?.let { x -> OfertaTienda(x.optString("tienda"), x.optDouble("precio"), x.optDouble("normal"), x.optInt("ahorro"), x.optString("deal")) }
                }
            }.orEmpty(),
            revisadoMs = o.optLong("revisadoMs"),
        )
    }
}

/** El tráiler de un juego en Steam: [url] es lo que abre mpv. */
internal data class TrailerJuego(val nombre: String, val url: String, val miniatura: String?)

/** Lo que da la búsqueda de Steam de un juego: su app, su nombre y (si se vende) su precio en centavos de peso. */
internal data class CoincidenciaSteam(val id: String, val nombre: String, val precioCentavos: Int? = null, val descuento: Int = 0, val portada: String? = null, val fondo: String? = null)

/** El precio más bajo entre Steam, GOG, Epic, Fanatical y Humble, en pesos. */
internal data class PrecioMasBajo(val pesos: Double, val tienda: String, val enOferta: Boolean, val enlace: String)

/** Lectura de las respuestas de Steam, SteamSpy, CheapShark y Frankfurter (aparte, para probarlas sin red). */
internal object LecturaCatalogo {
    /** storesearch: el juego que mejor coincide con el nombre (o null). */
    fun mejorCoincidencia(json: JSONObject, nombre: String): Pair<String, String>? = coincidencia(json, nombre)?.let { it.id to it.nombre }

    /** storesearch con lo que ya trae: su app, su nombre y su precio en pesos (cc=MX). */
    fun coincidencia(json: JSONObject, nombre: String): CoincidenciaSteam? {
        val items = json.optJSONArray("items") ?: return null
        val buscado = DownloadSourceParser.normalize(nombre)
        var mejor: Pair<CoincidenciaSteam, Double>? = null
        for (i in 0 until items.length()) {
            val it = items.optJSONObject(i) ?: continue
            if (it.optString("type", "app") != "app") continue
            val id = it.optLong("id", -1).takeIf { n -> n > 0 }?.toString() ?: continue
            val n = it.optString("name")
            val clave = DownloadSourceParser.normalize(n)
            val s = if (clave == buscado) 1.0 else HowLongToBeat.similarity(clave, buscado)
            if (s >= 0.85 && (mejor == null || s > mejor.second)) {
                val precio = it.optJSONObject("price")?.takeIf { p -> p.optString("currency") == "MXN" }
                val final = precio?.optInt("final", -1)?.takeIf { c -> c >= 0 }
                val inicial = precio?.optInt("initial", -1)?.takeIf { c -> c > 0 }
                val descuento = if (final != null && inicial != null && inicial > final) Math.round((inicial - final) * 100f / inicial) else 0
                mejor = CoincidenciaSteam(id, n, final, descuento) to s
            }
        }
        return mejor?.first
    }

    /** SearchSuggestions: el juego que mejor coincide, con su precio en pesos y dónde están de verdad su portada y su fondo. */
    fun sugerencia(json: JSONObject, nombre: String, flexible: Boolean = false): CoincidenciaSteam? {
        val items = json.optJSONObject("response")?.optJSONArray("store_items") ?: return null
        val buscado = DownloadSourceParser.normalize(nombre)
        // solo juegos (no demos, contenido ni bandas sonoras)
        val juegos = (0 until items.length()).mapNotNull { items.optJSONObject(it) }.filter { it.optInt("type", 0) == 0 && it.optLong("appid") > 0 }
        val x = juegos.filter { MismoJuego.es(it.optString("name"), nombre) }.maxByOrNull { HowLongToBeat.similarity(DownloadSourceParser.normalize(it.optString("name")), buscado) }
            ?: (if (flexible) MismoJuego.elegir(juegos, nombre, true) { it.optString("name") } else null) ?: return null
        val precio = x.optJSONObject("best_purchase_option")?.takeIf { "Mex" in it.optString("formatted_final_price") }
        val arte = x.optJSONObject("assets")
        return CoincidenciaSteam(
            x.optLong("appid").toString(), x.optString("name"), precio?.optString("final_price_in_cents")?.toIntOrNull() ?: if (x.optBoolean("is_free")) 0 else null,
            precio?.optInt("discount_pct") ?: 0, LecturaArte.portadaSteam(arte), LecturaArte.fondoSteam(arte),
        )
    }

    /** appdetails (cc=mx, l=spanish). */
    fun detalles(json: JSONObject, appId: String): InfoSteam? {
        val raiz = json.optJSONObject(appId) ?: return null
        if (!raiz.optBoolean("success")) return null
        val d = raiz.optJSONObject("data") ?: return null
        val generos = d.optJSONArray("genres")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("id")?.toIntOrNull() }.toSet() }.orEmpty()
        val categorias = d.optJSONArray("categories")?.let { a ->
            (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { c -> c.optInt("id", -1).takeIf { it >= 0 }?.let { it to c.optString("description") } } }.toMap()
        }.orEmpty()
        val precio = d.optJSONObject("price_overview")
        val fecha = d.optJSONObject("release_date")
        val texto = fecha?.optString("date").orEmpty()
        return InfoSteam(
            appId = appId,
            nombre = d.optString("name"),
            generos = generos,
            categorias = categorias,
            lanzamiento = fechaSteam(texto),
            anio = Regex("""\b(19|20)\d{2}\b""").find(texto)?.value?.toInt(),
            proximamente = fecha?.optBoolean("coming_soon") == true,
            precioCentavos = precio?.optInt("final", -1)?.takeIf { it >= 0 && precio.optString("currency") == "MXN" } ?: if (d.optBoolean("is_free")) 0 else null,
            descuento = precio?.optInt("discount_percent", 0) ?: 0,
            gratis = d.optBoolean("is_free"),
            descripcion = d.optString("short_description").takeIf { it.isNotBlank() }?.let { limpiarHtml(it) },
        )
    }

    /**
     * appdetails (movies): el tráiler destacado. Steam los da en HLS y DASH; los viejos, en webm o mp4. Primero HLS (mpv
     * puede tomar una calidad chica).
     */
    fun trailer(json: JSONObject, appId: String): TrailerJuego? {
        val a = json.optJSONObject(appId)?.optJSONObject("data")?.optJSONArray("movies") ?: return null
        val videos = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { m ->
            fun texto(o: JSONObject?, k: String) = o?.optString(k)?.takeIf { it.startsWith("http") }
            val url = texto(m, "hls_h264") ?: texto(m, "dash_h264") ?: texto(m.optJSONObject("webm"), "480") ?: texto(m.optJSONObject("mp4"), "480")
                ?: texto(m.optJSONObject("mp4"), "max") ?: return@mapNotNull null
            m.optBoolean("highlight") to TrailerJuego(m.optString("name"), url.replace("http://", "https://"), texto(m, "thumbnail"))
        }
        return (videos.firstOrNull { it.first } ?: videos.firstOrNull())?.second
    }

    /** SteamSpy tag: los juegos por su app de Steam. */
    fun conEtiqueta(json: JSONObject): Map<String, JuegoEtiqueta> = json.keySet().mapNotNull { k ->
        json.optJSONObject(k)?.let { o -> o.optString("name").takeIf { it.isNotBlank() }?.let { k to JuegoEtiqueta(it, o.optInt("positive")) } }
    }.toMap()

    /** SteamSpy appdetails: etiquetas (de la más votada) y reseñas. */
    fun spy(json: JSONObject): Triple<List<String>, Int?, Int?> {
        val etiquetas = when (val t = json.opt("tags")) {
            is JSONObject -> t.keySet().sortedByDescending { t.optInt(it) }
            else -> emptyList()
        }
        val pos = json.optInt("positive", -1).takeIf { it >= 0 }
        val neg = json.optInt("negative", -1).takeIf { it >= 0 }
        return Triple(etiquetas, pos, neg)
    }

    /** CheapShark /games?steamAppID=: su gameID. */
    fun idCheapShark(json: JSONArray): String? = (0 until json.length()).firstNotNullOfOrNull { json.optJSONObject(it)?.optString("gameID")?.takeIf { s -> s.isNotBlank() } }

    /** CheapShark /games?id=: las ofertas de las tiendas pedidas ([tiendas]: id de CheapShark → nombre). */
    fun ofertas(json: JSONObject, tiendas: Map<String, String>): List<OfertaTienda> {
        val a = json.optJSONArray("deals") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val tienda = tiendas[o.optString("storeID")] ?: return@mapNotNull null
            val precio = o.optString("price").toDoubleOrNull() ?: return@mapNotNull null
            OfertaTienda(tienda, precio, o.optString("retailPrice").toDoubleOrNull() ?: precio, (o.optString("savings").toDoubleOrNull() ?: 0.0).toInt(), o.optString("dealID"))
        }
    }

    /** CheapShark /stores: id de cada tienda que interesa (por nombre, porque los números no se publican fijos). */
    fun tiendas(json: JSONArray): Map<String, String> {
        val buscadas = mapOf("gog" to "GOG", "humble store" to "Humble", "fanatical" to "Fanatical", "epic games store" to "Epic")
        val r = HashMap<String, String>()
        for (i in 0 until json.length()) {
            val o = json.optJSONObject(i) ?: continue
            val nombre = buscadas[o.optString("storeName").trim().lowercase(Locale.ROOT)] ?: continue
            r[o.optString("storeID")] = nombre
        }
        return r
    }

    /** Frankfurter: pesos por dólar (v2 «rate» o v1 «rates.MXN»). */
    fun tipoCambio(json: JSONObject): Double? =
        json.optDouble("rate").takeIf { !it.isNaN() && it > 0 } ?: json.optJSONObject("rates")?.optDouble("MXN")?.takeIf { !it.isNaN() && it > 0 }

    private val meses = listOf(
        listOf("ene", "jan"), listOf("feb"), listOf("mar"), listOf("abr", "apr"), listOf("may"), listOf("jun"),
        listOf("jul"), listOf("ago", "aug"), listOf("sep", "set"), listOf("oct"), listOf("nov"), listOf("dic", "dec"),
    )

    /** «24 ABR 2025», «24 abr. 2025», «Apr 24, 2025», «2025»… (null si no trae día y mes). */
    fun fechaSteam(texto: String): LocalDate? {
        val t = Normalizer.normalize(texto.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        val anio = Regex("""\b(19|20)\d{2}\b""").find(t)?.value?.toInt() ?: return null
        val mes = Regex("""[a-z]{3,}""").findAll(t).firstNotNullOfOrNull { m ->
            meses.indexOfFirst { opciones -> opciones.any { m.value.startsWith(it) } }.takeIf { it >= 0 }
        } ?: return null
        val dia = Regex("""\b(\d{1,2})\b""").findAll(t).map { it.value.toInt() }.firstOrNull { it in 1..31 } ?: return null
        return runCatching { LocalDate.of(anio, mes + 1, dia) }.getOrNull()
    }

    private fun limpiarHtml(s: String): String =
        s.replace(Regex("<[^>]+>"), " ").replace("&quot;", "\"").replace("&amp;", "&").replace("&#39;", "'").replace(Regex("\\s+"), " ").trim()

    /** El más bajo de Steam (pesos exactos) y las otras tiendas (dólares × [tipo]). */
    fun masBajo(info: InfoSteam?, precios: PreciosJuego?, tipo: Double?): PrecioMasBajo? {
        val opciones = ArrayList<PrecioMasBajo>()
        info?.precioCentavos?.let { c ->
            opciones += PrecioMasBajo(c / 100.0, "Steam", info.descuento > 0, "https://store.steampowered.com/app/${info.appId}/")
        }
        if (tipo != null) precios?.ofertas?.forEach { o ->
            opciones += PrecioMasBajo(o.precioUsd * tipo, o.tienda, o.ahorro > 0, o.enlace)
        }
        val mejor = opciones.minByOrNull { it.pesos } ?: return null
        return mejor.copy(enOferta = opciones.any { it.enOferta })
    }

    /** «$ 699», «$ 1,299», «Gratis». */
    fun pesos(p: Double): String = if (p <= 0.0) "Gratis" else "$ " + "%,d".format(Locale.US, Math.round(p))
}

/**
 * Pide los datos a Steam, SteamSpy, CheapShark y Frankfurter sin pasarse de su ritmo (cada servicio tiene su espera
 * entre pedidos). Bloquea: llamar desde un hilo de fondo.
 */
internal object FuentesDatos {
    private val ultimo = ConcurrentHashMap<String, Long>()
    private val candados = ConcurrentHashMap<String, Any>()
    private val esperas = mapOf("steam" to 1_600L, "steam-buscar" to 250L, "spy" to 1_100L, "shark" to 1_000L, "cambio" to 0L)

    private fun turno(servicio: String) {
        val espera = esperas[servicio] ?: 1_000L
        synchronized(candados.getOrPut(servicio) { Any() }) {
            val ahora = System.currentTimeMillis()
            val listo = (ultimo[servicio] ?: 0L) + espera
            if (ahora < listo) Thread.sleep(listo - ahora)
            ultimo[servicio] = System.currentTimeMillis()
        }
    }

    /** Los juegos de la tienda con alguna de [etiquetas] (vacío: todos), los más populares primero. Sin cuenta ni clave. */
    fun populares(etiquetas: List<Int>, desde: Int, cuantos: Int): List<JuegoTienda> {
        turno("steam-buscar")
        return LecturaTienda.juegos(Http.getJson("https://api.steampowered.com/IStoreQueryService/Query/v1/?" + Http.query(mapOf("input_json" to LecturaTienda.consulta(etiquetas, desde, cuantos).toString()))))
    }

    /** Los juegos de la tienda que se llaman parecido a [texto]. */
    fun buscarJuegos(texto: String, cuantos: Int): List<JuegoTienda> {
        turno("steam-buscar")
        return LecturaTienda.juegos(Http.getJson("https://api.steampowered.com/IStoreQueryService/SearchSuggestions/v1/?" + Http.query(mapOf("input_json" to LecturaTienda.busqueda(texto, cuantos).toString()))))
    }

    /** Los requisitos mínimos de un juego (uno cada 1.6 s: es el ritmo que aguanta esa página). */
    fun requisitos(appId: String): RequisitosJuego? {
        turno("steam")
        return LecturaTienda.requisitos(Http.getJson("https://store.steampowered.com/api/appdetails?" + Http.query(mapOf("appids" to appId, "cc" to "mx", "l" to "spanish", "filters" to "basic"))), appId, System.currentTimeMillis())
    }

    fun buscarEnSteam(nombre: String): Pair<String, String>? = buscarCoincidencia(nombre)?.let { it.id to it.nombre }

    /**
     * El juego en Steam. Primero las sugerencias de su tienda, que contestan rápido y dicen dónde está la portada; la búsqueda de
     * siempre (una cada 1.6 s) solo si aquellas no contestan.
     */
    fun buscarCoincidencia(nombre: String, /** También «GWENT: The Witcher Card Game» para «Gwent» (ver [MismoJuego.nota]). */ flexible: Boolean = false): CoincidenciaSteam? {
        turno("steam-buscar")
        val pide = JSONObject().put("search_term", nombre).put("max_results", 8).put("use_store_query", true)
            .put("context", JSONObject().put("language", "spanish").put("country_code", "MX")).put("data_request", JSONObject().put("include_assets", true))
        try {
            return LecturaCatalogo.sugerencia(Http.getJson("https://api.steampowered.com/IStoreQueryService/SearchSuggestions/v1/?" + Http.query(mapOf("input_json" to pide.toString()))), nombre, flexible)
        } catch (e: HttpException) { /* cambió o está ocupada: la de siempre */ } catch (e: org.json.JSONException) { }
        turno("steam")
        val url = "https://store.steampowered.com/api/storesearch/?" + Http.query(mapOf("term" to nombre, "l" to "spanish", "cc" to "MX"))
        return LecturaCatalogo.coincidencia(Http.getJson(url), nombre)
    }

    fun detallesSteam(appId: String): InfoSteam? {
        turno("steam")
        val url = "https://store.steampowered.com/api/appdetails?" + Http.query(mapOf("appids" to appId, "cc" to "mx", "l" to "spanish"))
        return LecturaCatalogo.detalles(Http.getJson(url), appId)
    }

    fun steamSpy(appId: String): Triple<List<String>, Int?, Int?> {
        turno("spy")
        return LecturaCatalogo.spy(Http.getJson("https://steamspy.com/api.php?" + Http.query(mapOf("request" to "appdetails", "appid" to appId))))
    }

    fun trailer(appId: String): TrailerJuego? {
        turno("steam")
        return LecturaCatalogo.trailer(Http.getJson("https://store.steampowered.com/api/appdetails?" + Http.query(mapOf("appids" to appId, "filters" to "movies"))), appId)
    }

    /** Todo lo que Steam dice de un juego, para su página. null: no lo tiene. */
    fun fichaSteam(appId: String, previa: FichaTienda): FichaTienda? {
        turno("steam")
        return LecturaFicha.steam(Http.getJson("https://store.steampowered.com/api/appdetails?" + Http.query(mapOf("appids" to appId, "cc" to "mx", "l" to "spanish"))), appId, previa, System.currentTimeMillis())
    }

    /** El catálogo público de GOG (sin clave), en dólares. */
    fun gog(nombre: String): PrecioGog? {
        turno("gog")
        val url = "https://catalog.gog.com/v1/catalog?" + Http.query(mapOf("limit" to "8", "query" to "like:$nombre", "order" to "desc:score", "countryCode" to "MX", "locale" to "en-US", "currencyCode" to "USD"))
        return LecturaFicha.gog(Http.getJson(url), nombre)
    }

    fun conEtiqueta(etiqueta: String): Map<String, JuegoEtiqueta> {
        turno("spy")
        return LecturaCatalogo.conEtiqueta(JSONObject(Http.getText("https://steamspy.com/api.php?" + Http.query(mapOf("request" to "tag", "tag" to etiqueta)), mapOf("Accept" to "application/json"), timeoutMs = 9_000)))
    }

    fun tiendasCheapShark(): Map<String, String> {
        turno("shark")
        return LecturaCatalogo.tiendas(Http.getJsonArray("https://www.cheapshark.com/api/1.0/stores"))
    }

    fun ofertas(appId: String, tiendas: Map<String, String>): PreciosJuego {
        turno("shark")
        val juegos = Http.getJsonArray("https://www.cheapshark.com/api/1.0/games?" + Http.query(mapOf("steamAppID" to appId)))
        val id = LecturaCatalogo.idCheapShark(juegos) ?: return PreciosJuego(emptyList())
        turno("shark")
        return PreciosJuego(LecturaCatalogo.ofertas(Http.getJson("https://www.cheapshark.com/api/1.0/games?" + Http.query(mapOf("id" to id))), tiendas))
    }

    /**
     * Pesos por dólar del último día hábil (Frankfurter: v1 «latest», que su autor mantiene sin fecha de retiro; si
     * falla, v2 «rate»).
     */
    fun tipoCambio(): Double? {
        turno("cambio")
        return runCatching { LecturaCatalogo.tipoCambio(Http.getJson("https://api.frankfurter.dev/v1/latest?base=USD&symbols=MXN")) }.getOrNull()
            ?: runCatching { LecturaCatalogo.tipoCambio(Http.getJson("https://api.frankfurter.dev/v2/rate/USD/MXN")) }.getOrNull()
    }
}
