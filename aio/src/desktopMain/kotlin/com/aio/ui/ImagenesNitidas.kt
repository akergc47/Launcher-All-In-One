package com.aio.ui

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * Imágenes nítidas sin bajar de más. TMDB y metahub (Cinemeta) tienen cada imagen en varios anchos, y los catálogos dan
 * siempre el mismo: chico para una pantalla grande (borroso) o enorme para una tarjeta. Aquí se pide el que corresponde a
 * los píxeles en que se va a dibujar y, mientras llega, uno chico.
 */

private val Tmdb = Regex("""^https?://image\.tmdb\.org/t/p/([a-z]\d+|original)/(.+)$""", RegexOption.IGNORE_CASE)
private val Metahub = Regex("""^https?://(images|live)\.metahub\.space/(poster|background|logo)/(small|medium|large)/([^/]+)/img$""", RegexOption.IGNORE_CASE)

/** Los anchos de TMDB (los hace de cualquier imagen); el que sigue es «original». */
private val AnchosTmdb = listOf(92, 154, 185, 300, 342, 500, 780, 1280)

/**
 * Las carátulas de YouTube Music (googleusercontent y ggpht): Google las da del tamaño que se pida, cambiando «=w120-h120» o
 * «=s120». La búsqueda las trae de 60 o 120 px, y a 340 px (la portada junto a la letra) se veían borrosas.
 */
private val Google = Regex("""^(https?://[a-z0-9.-]*(?:googleusercontent|ggpht)\.com/[^=?#]+)=(?:w(\d+)-h(\d+)|s(\d+))([^?#]*)$""", RegexOption.IGNORE_CASE)

/** Los lados que se piden a Google: pocos, para que una misma carátula no se baje en muchos tamaños. */
private val LadosGoogle = listOf(120, 226, 544, 720, 1080)

/**
 * Las miniaturas de los videos de YouTube (canciones que vienen de una playlist o un mix). «hqdefault» y «sddefault» son 4:3 con
 * barras negras: recortadas en cuadro dejan bordes negros y la parte útil queda chica. Sin barras: «mqdefault» (320 × 180) y
 * «hq720» (1280 × 720).
 */
private val YtImg = Regex("""^https?://i\d?\.ytimg\.com/vi(?:_webp)?/([A-Za-z0-9_-]{11})/(default|mqdefault|hqdefault|sddefault|maxresdefault|hq720)\.(?:jpg|webp)(?:\?.*)?$""", RegexOption.IGNORE_CASE)

/** ¿Es de las que tienen varios tamaños?. */
internal fun esDeVariosTamanos(url: String): Boolean = Tmdb.matches(url) || Metahub.matches(url) || Google.matches(url) || YtImg.matches(url)

/** El lado de Google que llena [lado] píxeles (un 3 % de menos no se nota). */
private fun ladoGoogle(lado: Int): Int = LadosGoogle.firstOrNull { it >= lado * 0.97f } ?: LadosGoogle.last()

/** La carátula de Google con su lado mayor en [lado] (con su forma si no es cuadrada). */
private fun google(m: MatchResult, lado: Int): String {
    val base = m.groupValues[1]
    val resto = m.groupValues[5]
    val w = m.groupValues[2].toIntOrNull()
    val h = m.groupValues[3].toIntOrNull()
    if (w == null || h == null || w == h) return if (w == null) "$base=s$lado$resto" else "$base=w$lado-h$lado$resto"
    val f = lado.toFloat() / max(w, h)
    return "$base=w${(w * f).roundToInt()}-h${(h * f).roundToInt()}$resto"
}

/** ¿Caja casi cuadrada? (las portadas de Música). */
private fun cuadrada(ancho: Int, alto: Int) = max(ancho, alto) <= minOf(ancho, alto) * 1.2f

private fun ytimg(id: String, nombre: String) = "https://i.ytimg.com/vi/$id/$nombre.jpg"

/**
 * El ancho que debe tener la imagen para llenar [ancho] × [alto] píxeles sin agrandarla. En una caja vertical se espera un
 * póster (2:3) y en una apaisada un fondo (16:9); [pedido] es el ancho que traía la dirección: 780 o más en una caja vertical
 * suele ser un fondo que hace de póster, y ese se recorta mucho más.
 */
private fun anchoNecesario(ancho: Int, alto: Int, pedido: Int?): Int {
    if (ancho >= alto * 1.2f) return max(ancho, (alto * 16f / 9f).roundToInt())
    val poster = max(ancho, (alto * 2f / 3f).roundToInt())
    return if (pedido != null && pedido >= 780) max(poster, minOf(pedido, (alto * 16f / 9f).roundToInt())) else poster
}

/** La dirección con el tamaño justo para [ancho] × [alto] píxeles (la misma si no tiene otros tamaños). */
internal fun direccionNitida(url: String, ancho: Int, alto: Int): String {
    Tmdb.matchEntire(url)?.let { m ->
        val (tamano, ruta) = m.destructured
        val n = anchoNecesario(ancho, alto, tamano.drop(1).toIntOrNull().takeIf { tamano.startsWith("w", true) })
        // un 3 % de menos no se nota; los logos en SVG también los da en PNG
        val elegido = AnchosTmdb.firstOrNull { it >= n * 0.97f }?.let { "w$it" } ?: "original"
        return "https://image.tmdb.org/t/p/$elegido/${if (ruta.endsWith(".svg", true)) ruta.dropLast(4) + ".png" else ruta}"
    }
    Metahub.matchEntire(url)?.let { m ->
        val (servidor, clase, _, id) = m.destructured
        val n = anchoNecesario(ancho, alto, null) * 0.97f
        val elegido = when (clase.lowercase()) {
            "poster" -> if (n <= 300) "small" else if (n <= 500) "medium" else "large"
            // «medium» es la imagen completa; «small», de 480
            "background" -> if (n <= 480) "small" else "medium"
            else -> "medium"
        }
        return "https://$servidor.metahub.space/$clase/$elegido/$id/img"
    }
    Google.matchEntire(url)?.let { m -> return google(m, ladoGoogle(max(ancho, alto))) }
    // solo en cajas cuadradas: en las apaisadas (tráileres de Cine) la de siempre ya sirve
    if (cuadrada(ancho, alto)) YtImg.matchEntire(url)?.let { m ->
        return ytimg(m.groupValues[1], if (max(ancho, alto) * 0.97f <= 180) "mqdefault" else "hq720")
    }
    return url
}

/** La misma imagen en sus otros tamaños, los grandes primero (para usar el que ya esté en el disco). */
internal fun otrosTamanos(url: String): List<String> {
    Tmdb.matchEntire(url)?.let { m -> val ruta = m.groupValues[2]; return (listOf("original") + AnchosTmdb.reversed().map { "w$it" }).map { "https://image.tmdb.org/t/p/$it/$ruta" } }
    Metahub.matchEntire(url)?.let { m -> val (servidor, clase, _, id) = m.destructured; return listOf("large", "medium", "small").map { "https://$servidor.metahub.space/$clase/$it/$id/img" } }
    Google.matchEntire(url)?.let { m -> return LadosGoogle.reversed().map { google(m, it) } + url }
    YtImg.matchEntire(url)?.let { m -> return listOf(ytimg(m.groupValues[1], "hq720"), ytimg(m.groupValues[1], "mqdefault"), url) }
    return listOf(url)
}

/** Una copia chica de la misma imagen para mostrar mientras baja [direccionNitida]; null si no vale la pena. */
internal fun direccionMini(url: String, ancho: Int, alto: Int): String? {
    val nitida = direccionNitida(url, ancho, alto)
    Tmdb.matchEntire(nitida)?.let { m ->
        val (tamano, ruta) = m.destructured
        val n = tamano.drop(1).toIntOrNull() ?: Int.MAX_VALUE
        val mini = when { tamano == "original" -> 780; n >= 1280 -> 500; n >= 500 -> 154; n >= 300 -> 92; else -> return null }
        return "https://image.tmdb.org/t/p/w$mini/$ruta"
    }
    Metahub.matchEntire(nitida)?.let { m ->
        val (servidor, clase, tamano, id) = m.destructured
        return if (tamano == "small" || clase == "logo") null else "https://$servidor.metahub.space/$clase/small/$id/img"
    }
    // la de 120 px (la de las listas, casi siempre ya en el disco) mientras baja la grande
    Google.matchEntire(nitida)?.let { m -> return if (ladoGoogle(max(ancho, alto)) >= 544) google(m, 120) else null }
    YtImg.matchEntire(nitida)?.let { m -> return if (m.groupValues[2] == "hq720") ytimg(m.groupValues[1], "mqdefault") else null }
    return null
}

/**
 * La parte [origen] de [imagen] en [ancho] × [alto] píxeles, con el filtro que deja más detalle en cada caso (medido en
 * ImagenesNitidasTest): hasta a la mitad, uno cúbico; a menos de la mitad, Lanczos, que promedia todos los puntos que tocan.
 * Los mipmaps de antes perdían detalle sobre todo hasta la mitad (fondos y pósteres grandes). Nunca agranda: si la imagen es
 * más chica sale a su tamaño (lo que falte lo hace el dibujado).
 */
internal fun reescalar(imagen: Image, origen: Rect, ancho: Int, alto: Int): Image {
    val w = minOf(ancho, origen.width.roundToInt()).coerceAtLeast(1)
    val h = minOf(alto, origen.height.roundToInt()).coerceAtLeast(1)
    val veces = minOf(origen.width / w, origen.height / h)
    val lineal = FilterMipmap(FilterMode.LINEAR, MipmapMode.NONE)
    if (veces < 1.01f) return dibujar(imagen, origen, w, h, lineal)
    if (veces < 2f) return dibujar(imagen, origen, w, h, SamplingMode.CATMULL_ROM)
    // solo la parte que se usa, a su tamaño y en enteros
    var parte = dibujar(imagen, origen, ceil(origen.width).toInt(), ceil(origen.height).toInt(), lineal)
    // de una muy grande, primero a la mitad: Lanczos recorre todos los puntos
    while (parte.width >= w * 4 && parte.height >= h * 4) {
        val mitad = dibujar(parte, Rect.makeWH(parte.width.toFloat(), parte.height.toFloat()), parte.width / 2, parte.height / 2, lineal)
        parte.close()
        parte = mitad
    }
    // las intermedias se sueltan al momento: son memoria nativa y el recolector no las ve crecer
    return lanczos(parte, w, h).also { parte.close() }
}

private fun dibujar(imagen: Image, de: Rect, w: Int, h: Int, filtro: SamplingMode): Image {
    val s = Surface.makeRasterN32Premul(w, h)
    s.canvas.drawImageRect(imagen, de, Rect.makeWH(w.toFloat(), h.toFloat()), filtro, null, true)
    return s.makeImageSnapshot().also { s.close() }
}

/** Para cada punto de salida, desde qué punto de entrada y con qué pesos (que suman 1). */
private class Pesos(entrada: Int, salida: Int) {
    val desde = IntArray(salida)
    val pesos: Array<FloatArray>

    init {
        val escala = entrada.toFloat() / salida
        val radio = 3f * escala
        pesos = Array(salida) { i ->
            val centro = (i + 0.5f) * escala - 0.5f
            val a = ceil(centro - radio).toInt().coerceAtLeast(0)
            val b = kotlin.math.floor(centro + radio).toInt().coerceAtMost(entrada - 1)
            desde[i] = a
            val p = FloatArray(b - a + 1) { k -> nucleo((a + k - centro) / escala) }
            val suma = p.sum()
            for (k in p.indices) p[k] /= suma
            p
        }
    }

    private fun nucleo(x: Float): Float {
        if (x == 0f) return 1f
        if (kotlin.math.abs(x) >= 3f) return 0f
        val px = Math.PI * x
        return (3 * kotlin.math.sin(px) * kotlin.math.sin(px / 3) / (px * px)).toFloat()
    }
}

/** Reduce [imagen] a [w] × [h] con Lanczos de tres lóbulos, primero a lo ancho y luego a lo alto. */
private fun lanczos(imagen: Image, w: Int, h: Int): Image {
    val info = ImageInfo.makeN32Premul(imagen.width, imagen.height)
    val mapa = Bitmap().apply { allocPixels(info) }
    if (!imagen.readPixels(mapa)) return dibujar(imagen, Rect.makeWH(imagen.width.toFloat(), imagen.height.toFloat()), w, h, SamplingMode.CATMULL_ROM)
    val fila = info.minRowBytes
    val entrada = mapa.readPixels(info, fila)!!
    mapa.close()
    val px = Pesos(imagen.width, w)
    val medio = FloatArray(w * imagen.height * 4)
    for (y in 0 until imagen.height) for (x in 0 until w) {
        val p = px.pesos[x]
        var i = y * fila + px.desde[x] * 4
        var a = 0f; var b = 0f; var c = 0f; var d = 0f
        for (k in p.indices) {
            val f = p[k]
            a += (entrada[i].toInt() and 0xFF) * f; b += (entrada[i + 1].toInt() and 0xFF) * f; c += (entrada[i + 2].toInt() and 0xFF) * f; d += (entrada[i + 3].toInt() and 0xFF) * f
            i += 4
        }
        val o = (y * w + x) * 4
        medio[o] = a; medio[o + 1] = b; medio[o + 2] = c; medio[o + 3] = d
    }
    val py = Pesos(imagen.height, h)
    val salida = ByteArray(w * h * 4)
    val suma = FloatArray(w * 4)
    for (y in 0 until h) {
        suma.fill(0f)
        val p = py.pesos[y]
        for (k in p.indices) {
            val f = p[k]
            val i = (py.desde[y] + k) * w * 4
            for (x in suma.indices) suma[x] += medio[i + x] * f
        }
        val o = y * w * 4
        var x = 0
        while (x < suma.size) {
            // premultiplicada: ningún color puede pasar de su opacidad
            val alfa = (suma[x + 3] + 0.5f).coerceIn(0f, 255f)
            salida[o + x] = (suma[x] + 0.5f).coerceIn(0f, alfa).toInt().toByte()
            salida[o + x + 1] = (suma[x + 1] + 0.5f).coerceIn(0f, alfa).toInt().toByte()
            salida[o + x + 2] = (suma[x + 2] + 0.5f).coerceIn(0f, alfa).toInt().toByte()
            salida[o + x + 3] = alfa.toInt().toByte()
            x += 4
        }
    }
    return Image.makeRaster(ImageInfo.makeN32Premul(w, h), salida, w * 4)
}
