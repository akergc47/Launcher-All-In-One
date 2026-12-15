package com.aio.musica.motor

import com.aio.juegos.motor.Http
import org.json.JSONArray

/**
 * «Traducción debajo» de las letras: el traductor público de Google (translate.googleapis.com, cliente «gtx») que no
 * pide clave. No es un servicio oficial con garantía: si falla, las letras se ven sin traducción.
 */
object Traductor {
    /** Traduce los renglones a [idioma] (código de dos letras); null si no se pudo. El resultado tiene los mismos renglones. */
    fun traducir(renglones: List<String>, idioma: String): List<String>? = runCatching {
        if (renglones.isEmpty()) return emptyList()
        // de a pedazos para no pasar del largo de la dirección
        val salida = mutableListOf<String>()
        var pedazo = mutableListOf<String>()
        fun mandar() {
            if (pedazo.isEmpty()) return
            val texto = pedazo.joinToString("\n")
            val url = "https://translate.googleapis.com/translate_a/single?" +
                Http.query(mapOf("client" to "gtx", "sl" to "auto", "tl" to idioma, "dt" to "t", "q" to texto))
            val a = JSONArray(Http.getText(url, timeoutMs = 15_000)).getJSONArray(0)
            val todo = buildString { for (i in 0 until a.length()) append(a.getJSONArray(i).optString(0)) }
            val lineas = todo.split("\n")
            // si no salieron los mismos renglones, mejor nada que una traducción desfasada
            if (lineas.size != pedazo.size) throw IllegalStateException("renglones distintos")
            salida += lineas.map { it.trim() }
            pedazo = mutableListOf()
        }
        for (r in renglones) {
            if (pedazo.sumOf { it.length + 1 } + r.length > 1500) mandar()
            pedazo += r.ifBlank { "·" }
        }
        mandar()
        salida.map { if (it == "·") "" else it }
    }.getOrNull()
}
