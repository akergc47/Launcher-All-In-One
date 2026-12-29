package com.aio.juegos.motor

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Lo que pide un juego en su página de la tienda: memoria mínima y espacio en disco. null: la tienda no lo dice. */
internal data class RequisitosJuego(val ramMb: Int?, val discoMb: Int?, val revisadoMs: Long) {
    fun toJson(): JSONObject = JSONObject().put("ram", ramMb ?: JSONObject.NULL).put("disco", discoMb ?: JSONObject.NULL).put("ms", revisadoMs)

    companion object {
        fun fromJson(o: JSONObject) = RequisitosJuego(o.optInt("ram").takeIf { it > 0 }, o.optInt("disco").takeIf { it > 0 }, o.optLong("ms"))
    }
}

/** Un juego de la tienda de Steam, con lo que necesita Descubrir. */
internal data class JuegoTienda(
    val appId: String,
    val nombre: String,
    /** Cuándo salió: en su primera plataforma si la tienda lo dice; si no, en Steam (la versión 1.0 si estuvo en acceso anticipado). */
    val lanzamiento: LocalDate? = null,
    /** Ids de las etiquetas de la comunidad, de la que más pesa a la que menos. */
    val etiquetas: List<Int> = emptyList(),
    /** Reseñas positivas (%) y cuántas hay. */
    val porcentaje: Int? = null,
    val resenas: Int = 0,
    val precioCentavos: Int? = null,
    /** Sin descuento. */
    val precioNormal: Int? = null,
    val descuento: Int = 0,
    val gratis: Boolean = false,
    val editores: List<String> = emptyList(),
    val desarrollador: String? = null,
    val descripcion: String? = null,
    val portada: String? = null,
    /** La imagen a lo ancho, sin letras. */
    val fondo: String? = null,
    /** La de la tienda, con el nombre del juego. */
    val capsula: String? = null,
    val conMando: Boolean = false,
    val soloAdultos: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().put("app", appId).put("nombre", nombre).put("etiquetas", JSONArray(etiquetas)).put("resenas", resenas).put("descuento", descuento)
        .put("gratis", gratis).put("editores", JSONArray(editores)).put("mando", conMando).put("adultos", soloAdultos).apply {
            // lo que falta no se escribe
            lanzamiento?.let { put("fecha", it.toString()) }; porcentaje?.let { put("porcentaje", it) }; precioCentavos?.let { put("precio", it) }; precioNormal?.let { put("normal", it) }
            desarrollador?.let { put("desarrollador", it) }; descripcion?.let { put("descripcion", it) }; portada?.let { put("portada", it) }; fondo?.let { put("fondo", it) }; capsula?.let { put("capsula", it) }
        }

    companion object {
        private fun JSONObject.texto(k: String) = optString(k).takeIf { it.isNotBlank() }
        private fun JSONObject.numero(k: String) = if (has(k)) optInt(k) else null

        fun fromJson(o: JSONObject): JuegoTienda = JuegoTienda(
            appId = o.getString("app"), nombre = o.getString("nombre"), lanzamiento = o.texto("fecha")?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            etiquetas = o.optJSONArray("etiquetas")?.let { a -> List(a.length()) { a.optInt(it) } }.orEmpty(), porcentaje = o.numero("porcentaje"), resenas = o.optInt("resenas"),
            precioCentavos = o.numero("precio"), precioNormal = o.numero("normal"), descuento = o.optInt("descuento"), gratis = o.optBoolean("gratis"),
            editores = o.optJSONArray("editores")?.let { a -> List(a.length()) { a.optString(it) } }.orEmpty(), desarrollador = o.texto("desarrollador"), descripcion = o.texto("descripcion"),
            portada = o.texto("portada"), fondo = o.texto("fondo"), capsula = o.texto("capsula"), conMando = o.optBoolean("mando"), soloAdultos = o.optBoolean("adultos"),
        )
    }
}

/** Cómo se pregunta a la tienda y cómo se lee lo que contesta (aparte, para probarlo sin red). */
internal object LecturaTienda {
    /** Los más populares primero (el orden de fábrica de la búsqueda de la tienda). */
    private const val PorPopularidad = 10

    private fun contexto() = JSONObject().put("language", "spanish").put("country_code", "MX")
    private fun datos() = JSONObject().put("include_assets", true).put("include_release", true).put("include_reviews", true).put("include_basic_info", true).put("include_tag_count", 20)

    /** Juegos ya publicados que tienen al menos una de [etiquetas] (vacío: cualquiera), del [desde] en adelante. */
    fun consulta(etiquetas: List<Int>, desde: Int, cuantos: Int): JSONObject {
        val filtros = JSONObject().put("released_only", true).put("type_filters", JSONObject().put("include_games", true))
        if (etiquetas.isNotEmpty()) filtros.put("tagids_must_match", JSONArray().put(JSONObject().put("tagids", JSONArray(etiquetas.map { it.toString() }))))
        return JSONObject().put("query", JSONObject().put("start", desde).put("count", cuantos).put("sort", PorPopularidad).put("filters", filtros)).put("context", contexto()).put("data_request", datos())
    }

    fun busqueda(texto: String, cuantos: Int): JSONObject =
        JSONObject().put("search_term", texto).put("max_results", cuantos).put("use_store_query", true).put("context", contexto()).put("data_request", datos())

    /** «store_items» → juegos (sin demos, contenido adicional ni bandas sonoras). Lanza JSONException si no es una respuesta de la tienda. */
    fun juegos(json: JSONObject): List<JuegoTienda> {
        val a = json.getJSONObject("response").optJSONArray("store_items") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let(::juego) }
    }

    private fun juego(x: JSONObject): JuegoTienda? {
        if (x.optInt("type", 0) != 0 || x.optLong("appid") <= 0 || x.optInt("success", 1) != 1 || !x.optBoolean("visible", true)) return null
        val nombre = x.optString("name").trim().ifEmpty { return null }
        val salida = x.optJSONObject("release")
        val compra = x.optJSONObject("best_purchase_option")?.takeIf { "Mex" in it.optString("formatted_final_price") }
        val info = x.optJSONObject("basic_info")
        val opinion = x.optJSONObject("reviews")?.optJSONObject("summary_filtered")
        val arte = x.optJSONObject("assets")
        fun nombres(k: String) = info?.optJSONArray(k)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("name")?.trim()?.takeIf { n -> n.isNotEmpty() } } }.orEmpty()
        fun enteros(a: JSONArray?) = a?.let { l -> List(l.length()) { l.optInt(it) } }.orEmpty()
        val final = compra?.optString("final_price_in_cents")?.toIntOrNull()
        val gratis = x.optBoolean("is_free")
        return JuegoTienda(
            appId = x.optLong("appid").toString(), nombre = nombre,
            lanzamiento = (salida?.optLong("original_release_date")?.takeIf { it > 0 } ?: salida?.optLong("steam_release_date")?.takeIf { it > 0 })?.let { Instant.ofEpochSecond(it).atZone(ZoneOffset.UTC).toLocalDate() },
            etiquetas = enteros(x.optJSONArray("tagids")),
            // con muy pocas, el porcentaje no dice nada
            porcentaje = opinion?.takeIf { it.optInt("review_count") >= 10 }?.optInt("percent_positive"), resenas = opinion?.optInt("review_count") ?: 0,
            precioCentavos = final ?: if (gratis) 0 else null, precioNormal = compra?.optString("original_price_in_cents")?.toIntOrNull() ?: final,
            descuento = compra?.optInt("discount_pct") ?: 0, gratis = gratis,
            editores = nombres("publishers"), desarrollador = nombres("developers").firstOrNull(),
            descripcion = info?.optString("short_description")?.let(LecturaFicha::enTexto)?.ifBlank { null },
            portada = LecturaArte.portadaSteam(arte), fondo = LecturaArte.fondoSteam(arte), capsula = LecturaArte.capsulaSteam(arte),
            // 28: compatibilidad total con mando; 18: parcial
            conMando = enteros(x.optJSONObject("categories")?.optJSONArray("controller_categoryids")).any { it == 28 || it == 18 },
            // 3: contenido solo para adultos; 4: desnudos o contenido sexual frecuentes
            soloAdultos = enteros(x.optJSONArray("content_descriptorids")).any { it == 3 || it == 4 },
        )
    }

    private val Cantidad = Regex("""(\d+(?:[.,]\d+)?)\s*(TB|GB|MB)""", RegexOption.IGNORE_CASE)

    private fun megas(texto: String?): Int? = texto?.let { Cantidad.find(it) }?.let { m ->
        val n = m.groupValues[1].replace(',', '.').toDouble()
        when (m.groupValues[2].uppercase()) { "TB" -> n * 1024 * 1024; "GB" -> n * 1024; else -> n }.toInt().takeIf { it > 0 }
    }

    /** Los requisitos mínimos de Windows de «appdetails». null: la tienda no contestó por ese juego. */
    fun requisitos(json: JSONObject, appId: String, ahora: Long): RequisitosJuego? {
        val d = json.optJSONObject(appId)?.takeIf { it.optBoolean("success") }?.optJSONObject("data") ?: return null
        // sin requisitos, Steam manda una lista vacía en lugar de un objeto
        val renglones = d.optJSONObject("pc_requirements")?.optString("minimum").orEmpty().let(LecturaFicha::enTexto).lines()
        fun de(vararg inicio: String) = renglones.firstOrNull { r -> r.trimStart('•', ' ').let { t -> inicio.any { t.startsWith(it, ignoreCase = true) } } }?.substringAfter(':', "")
        return RequisitosJuego(megas(de("Memoria", "Memory")), megas(de("Almacenamiento", "Storage", "Disco", "Hard")), ahora)
    }
}
