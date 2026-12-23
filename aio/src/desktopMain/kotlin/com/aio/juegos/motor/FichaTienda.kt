package com.aio.juegos.motor

import org.json.JSONArray
import org.json.JSONObject

/** Una captura del juego: la chica para la fila y la grande para verla a pantalla completa. */
data class CapturaJuego(val mini: String, val grande: String)

/** El precio en GOG, en dólares (GOG no vende en pesos). */
internal data class PrecioGog(val usd: Double, val normalUsd: Double, val enlace: String)

/** Horas de HowLongToBeat; null: no se sabe (nunca se inventan). */
internal data class DuracionJuego(val historia: Double?, val todo: Double?)

/**
 * Lo que muestra la página de un juego de tus fuentes además de lo que ya sabe Descubrir. Cada parte llega cuando su servicio
 * contesta; [steamMs], [gogMs] y [horasMs] dicen cuándo se preguntó (0: todavía no).
 */
internal data class FichaTienda(
    val desarrollador: String? = null,
    val editor: String? = null,
    /** «PEGI 16», «ESRB T»; null: Steam no la da. */
    val clasificacion: String? = null,
    val generos: List<String> = emptyList(),
    /** De qué trata, en largo («Acerca de este juego»). */
    val acerca: String? = null,
    val capturas: List<CapturaJuego> = emptyList(),
    val trailer: TrailerJuego? = null,
    val steamMs: Long = 0,
    val gog: PrecioGog? = null,
    val gogMs: Long = 0,
    val horas: DuracionJuego? = null,
    val horasMs: Long = 0,
    /** De qué trata, en una o dos frases, y el año en que salió (los usa la página de un juego de tu biblioteca). */
    val descripcion: String? = null,
    val anio: Int? = null,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("desarrollador", desarrollador ?: JSONObject.NULL).put("editor", editor ?: JSONObject.NULL).put("clasificacion", clasificacion ?: JSONObject.NULL)
        .put("generos", JSONArray(generos)).put("acerca", acerca ?: JSONObject.NULL)
        .put("capturas", JSONArray(capturas.map { JSONObject().put("mini", it.mini).put("grande", it.grande) }))
        .put("trailer", trailer?.let { JSONObject().put("nombre", it.nombre).put("url", it.url).put("miniatura", it.miniatura ?: JSONObject.NULL) } ?: JSONObject.NULL)
        .put("steamMs", steamMs)
        .put("gog", gog?.let { JSONObject().put("usd", it.usd).put("normal", it.normalUsd).put("enlace", it.enlace) } ?: JSONObject.NULL).put("gogMs", gogMs)
        .put("horas", horas?.let { h -> JSONObject().put("historia", h.historia ?: JSONObject.NULL).put("todo", h.todo ?: JSONObject.NULL) } ?: JSONObject.NULL).put("horasMs", horasMs)
        .put("descripcion", descripcion ?: JSONObject.NULL).put("anio", anio ?: JSONObject.NULL)

    companion object {
        private fun JSONObject.texto(k: String) = if (isNull(k)) null else optString(k).takeIf { it.isNotBlank() }
        private fun JSONObject.numero(k: String) = if (isNull(k)) null else optDouble(k).takeIf { !it.isNaN() && it > 0 }

        fun fromJson(o: JSONObject): FichaTienda = FichaTienda(
            desarrollador = o.texto("desarrollador"), editor = o.texto("editor"), clasificacion = o.texto("clasificacion"),
            generos = o.optJSONArray("generos")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty(),
            acerca = o.texto("acerca"),
            capturas = o.optJSONArray("capturas")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { CapturaJuego(it.optString("mini"), it.optString("grande")) } }.orEmpty(),
            trailer = o.optJSONObject("trailer")?.let { TrailerJuego(it.optString("nombre"), it.optString("url"), it.texto("miniatura")) },
            steamMs = o.optLong("steamMs"),
            gog = o.optJSONObject("gog")?.let { PrecioGog(it.optDouble("usd"), it.optDouble("normal"), it.optString("enlace")) }, gogMs = o.optLong("gogMs"),
            horas = o.optJSONObject("horas")?.let { DuracionJuego(it.numero("historia"), it.numero("todo")) }, horasMs = o.optLong("horasMs"),
            descripcion = o.texto("descripcion"), anio = o.optInt("anio").takeIf { it > 0 },
        )
    }
}

/** Lectura de Steam (appdetails) y GOG (catalog) para la página del juego. */
internal object LecturaFicha {
    /** appdetails completo. [previa]: lo que ya se sabía de los otros servicios se queda. null: Steam no lo tiene. */
    fun steam(json: JSONObject, appId: String, previa: FichaTienda, ahora: Long): FichaTienda? {
        val d = json.optJSONObject(appId)?.takeIf { it.optBoolean("success") }?.optJSONObject("data") ?: return null
        fun lista(k: String) = d.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } }.orEmpty()
        fun https(u: String) = u.replace("http://", "https://")
        return previa.copy(
            desarrollador = lista("developers").firstOrNull(), editor = lista("publishers").firstOrNull(), clasificacion = clasificacion(d.optJSONObject("ratings")),
            generos = d.optJSONArray("genres")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("description")?.takeIf { t -> t.isNotBlank() } } }.orEmpty(),
            acerca = d.optString("about_the_game").let(::enTexto).ifBlank { null },
            capturas = d.optJSONArray("screenshots")?.let { a ->
                (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { s ->
                    val mini = s.optString("path_thumbnail"); val grande = s.optString("path_full")
                    if (mini.startsWith("http") && grande.startsWith("http")) CapturaJuego(https(mini), https(grande)) else null
                }
            }.orEmpty(),
            trailer = LecturaCatalogo.trailer(json, appId), steamMs = ahora,
            descripcion = d.optString("short_description").let(::enTexto).ifBlank { null },
            anio = Regex("""\b(19|20)\d{2}\b""").find(d.optJSONObject("release_date")?.optString("date").orEmpty())?.value?.toInt(),
        )
    }

    private fun clasificacion(r: JSONObject?): String? {
        fun de(k: String) = r?.optJSONObject(k)?.optString("rating")?.takeIf { it.isNotBlank() }
        return de("pegi")?.let { "PEGI $it" } ?: de("esrb")?.let { "ESRB ${it.uppercase()}" }
    }

    /** El HTML de «Acerca de este juego» en párrafos. */
    fun enTexto(html: String): String = html
        .replace(Regex("(?is)<(script|style|video)[^>]*>.*?</\\1>"), " ")
        .replace(Regex("(?i)<li[^>]*>"), "\n• ").replace(Regex("(?i)<br\\s*/?>|</(p|h[1-6]|ul|div|li)>"), "\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ").replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
        .lines().joinToString("\n") { it.replace(Regex("[ \\t\\u00A0]+"), " ").trim() }.replace(Regex("\n{3,}"), "\n\n").trim()

    /** catalog.gog.com: el que se llama igual (null: GOG no lo vende). */
    fun gog(json: JSONObject, nombre: String): PrecioGog? {
        val a = json.optJSONArray("products") ?: return null
        val buscado = DownloadSourceParser.normalize(nombre)
        for (i in 0 until a.length()) {
            val p = a.optJSONObject(i) ?: continue
            val clave = DownloadSourceParser.normalize(p.optString("title"))
            if (clave != buscado && HowLongToBeat.similarity(clave, buscado) < 0.95) continue
            val precio = p.optJSONObject("price") ?: continue
            val final = precio.optJSONObject("finalMoney")?.takeIf { it.optString("currency") == "USD" }?.optString("amount")?.toDoubleOrNull() ?: continue
            val normal = precio.optJSONObject("baseMoney")?.optString("amount")?.toDoubleOrNull() ?: final
            return PrecioGog(final, normal, p.optString("storeLink").takeIf { it.startsWith("https://") } ?: "https://www.gog.com/en/game/${p.optString("slug")}")
        }
        return null
    }
}
