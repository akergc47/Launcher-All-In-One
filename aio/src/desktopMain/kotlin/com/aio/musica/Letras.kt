package com.aio.musica

import java.text.Normalizer

/*
 * Letras: leer LRC (con tiempos por línea y, en LRC «mejorado», por palabra), hallar el renglón de un momento y
 * buscar un pedazo de texto. Sin red ni disco: lo usan el motor real, la muestra y las pruebas.
 */

private val Tiempo = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
private val TiempoPalabra = Regex("""<(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?>""")
private val Etiqueta = Regex("""^\[([a-zA-Z#]+):(.*)]\s*$""")

private fun ms(min: String, seg: String, frac: String?): Long {
    val f = when (frac?.length) {
        null, 0 -> 0L
        1 -> frac.toLong() * 100
        2 -> frac.toLong() * 10
        else -> frac.take(3).toLong()
    }
    return min.toLong() * 60_000 + seg.toLong() * 1000 + f
}

/** Lo que sale de leer una letra. */
data class LetraLeida(val lineas: List<LineaLetra>, val sincronizada: Boolean, val porPalabra: Boolean)

/**
 * Lee una letra LRC o de texto simple. Acepta varias marcas por renglón («[00:12.00][01:30.00]…»), «[offset:+250]»,
 * y las marcas por palabra «<00:12.34>» del LRC mejorado. Las letras sin marcas salen sin tiempos.
 */
fun leerLetra(texto: String): LetraLeida {
    var desfase = 0L
    val conTiempo = mutableListOf<LineaLetra>()
    val sinTiempo = mutableListOf<LineaLetra>()
    var porPalabra = false
    for (crudo in texto.replace("\r\n", "\n").replace('\r', '\n').split('\n')) {
        val l = crudo.trim()
        if (l.isEmpty()) { sinTiempo += LineaLetra(null, ""); continue }
        val tiempos = mutableListOf<Long>()
        var resto = l
        while (true) {
            val m = Tiempo.matchAt(resto, 0) ?: break
            tiempos += ms(m.groupValues[1], m.groupValues[2], m.groupValues[3].ifEmpty { null })
            resto = resto.substring(m.range.last + 1)
        }
        if (tiempos.isEmpty()) {
            val e = Etiqueta.matchEntire(l)
            if (e != null) {
                if (e.groupValues[1].equals("offset", true)) desfase = e.groupValues[2].trim().removePrefix("+").toLongOrNull() ?: 0L
                continue
            }
            sinTiempo += LineaLetra(null, l)
            continue
        }
        // palabras: «<00:12.34> Si <00:12.80> mañana …»
        val palabras = mutableListOf<PalabraLetra>()
        val marcas = TiempoPalabra.findAll(resto).toList()
        if (marcas.isNotEmpty()) {
            porPalabra = true
            marcas.forEachIndexed { i, m ->
                val fin = if (i + 1 < marcas.size) marcas[i + 1].range.first else resto.length
                val p = resto.substring(m.range.last + 1, fin).trim()
                if (p.isNotEmpty()) palabras += PalabraLetra(ms(m.groupValues[1], m.groupValues[2], m.groupValues[3].ifEmpty { null }), p)
            }
        }
        val limpio = TiempoPalabra.replace(resto, "").replace(Regex("\\s+"), " ").trim()
        tiempos.forEach { t -> conTiempo += LineaLetra(t, limpio, palabras) }
    }
    if (conTiempo.isNotEmpty()) {
        // «[offset:+N]» adelanta la letra N ms (como en los reproductores comunes)
        val ordenadas = conTiempo.sortedBy { it.inicioMs }.map { l ->
            if (desfase == 0L) l else l.copy(
                inicioMs = (l.inicioMs!! - desfase).coerceAtLeast(0),
                palabras = l.palabras.map { it.copy(inicioMs = (it.inicioMs - desfase).coerceAtLeast(0)) },
            )
        }
        return LetraLeida(ordenadas, sincronizada = true, porPalabra = porPalabra)
    }
    // sin tiempos: se quitan los renglones vacíos del principio y del final
    val lineas = sinTiempo.dropWhile { it.texto.isEmpty() }.dropLastWhile { it.texto.isEmpty() }
    return LetraLeida(lineas, sincronizada = false, porPalabra = false)
}

/** Escribe una letra como LRC (para guardarla junto a la canción). */
fun escribirLrc(lineas: List<LineaLetra>, titulo: String? = null, artista: String? = null): String = buildString {
    titulo?.let { appendLine("[ti:$it]") }
    artista?.let { appendLine("[ar:$it]") }
    for (l in lineas) {
        val t = l.inicioMs
        if (t == null) { appendLine(l.texto); continue }
        append(marca(t, '[', ']'))
        if (l.palabras.isNotEmpty()) l.palabras.forEach { p -> append(marca(p.inicioMs, '<', '>')).append(' ').append(p.texto).append(' ') }
        else append(l.texto)
        appendLine()
    }
}.trimEnd() + "\n"

private fun marca(ms: Long, a: Char, b: Char): String = "%c%02d:%02d.%02d%c".format(a, ms / 60_000, (ms / 1000) % 60, (ms % 1000) / 10, b)

/** El renglón que se canta en [posicionMs] (con [desfaseMs]: positivo = la letra va después); -1 antes del primero. */
fun lineaEn(lineas: List<LineaLetra>, posicionMs: Long, desfaseMs: Long = 0): Int {
    val t = posicionMs - desfaseMs
    var bajo = 0
    var alto = lineas.lastIndex
    var r = -1
    while (bajo <= alto) {
        val m = (bajo + alto) / 2
        val inicio = lineas[m].inicioMs ?: return -1
        if (inicio <= t) { r = m; bajo = m + 1 } else alto = m - 1
    }
    return r
}

/** Cuánto de la palabra [i] de [linea] ya se cantó (0..1), para el Karaoke. */
fun avancePalabra(linea: LineaLetra, i: Int, posicionMs: Long, siguienteLineaMs: Long?): Float {
    val p = linea.palabras.getOrNull(i) ?: return 0f
    val fin = linea.palabras.getOrNull(i + 1)?.inicioMs ?: siguienteLineaMs ?: (p.inicioMs + 600)
    if (posicionMs <= p.inicioMs) return 0f
    if (posicionMs >= fin) return 1f
    return ((posicionMs - p.inicioMs).toFloat() / (fin - p.inicioMs).coerceAtLeast(1)).coerceIn(0f, 1f)
}

/** Texto en minúsculas, sin acentos ni signos, para comparar («¡Luces Apagadas!» → «luces apagadas»). */
fun normalizar(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()

/**
 * Si [consulta] está en la letra, el pedazo donde aparece con unas palabras alrededor («…cruzamos la ciudad con las
 * luces apagadas…»); null si no está.
 */
fun fragmentoCon(lineas: List<LineaLetra>, consulta: String, palabrasAlrededor: Int = 4): String? {
    val q = normalizar(consulta)
    if (q.length < 3) return null
    val todas = lineas.joinToString(" ") { it.texto }.split(Regex("\\s+")).filter { it.isNotBlank() }
    val norm = todas.map { normalizar(it) }
    val qp = q.split(' ')
    for (i in 0..norm.size - qp.size) {
        var ok = true
        for (j in qp.indices) {
            val w = norm[i + j]
            // la última palabra puede ir a medias («luces apag»)
            if (if (j == qp.lastIndex) !w.startsWith(qp[j]) else w != qp[j]) { ok = false; break }
        }
        if (!ok) continue
        val desde = (i - palabrasAlrededor).coerceAtLeast(0)
        val hasta = (i + qp.size + palabrasAlrededor).coerceAtMost(todas.size)
        val pedazo = todas.subList(desde, hasta).joinToString(" ").trim { !it.isLetterOrDigit() }
        return "…${pedazo.lowercase()}…"
    }
    return null
}
