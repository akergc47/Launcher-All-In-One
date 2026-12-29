package com.aio.ui

import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Color4f
import org.jetbrains.skia.Gradient
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * Imágenes a pantalla completa (el fondo del Inicio Brasa y el salvapantallas) sin agrandar las que no dan: una que casi llena la
 * pantalla la cubre; las demás van a su tamaño, nítidas, sobre ellas mismas muy desenfocadas. Se arman una vez, fuera del hilo de la
 * interfaz: al dibujarlas ya no hay que desenfocar ni reducir nada.
 */

/** Dónde va una imagen que no alcanza a cubrir la pantalla. */
internal enum class Encuadre {
    /** Salvapantallas: al centro; una vertical (la portada), a la derecha, para que el texto no la tape. */
    Centrada,
    /** Inicio Brasa: a todo lo ancho pegada arriba y desvaneciéndose hacia abajo; una vertical o muy chica, solo desenfocada. */
    Arriba,
}

/** Lo más que se agranda una imagen para cubrir la pantalla: hasta aquí no se nota. */
internal const val AgrandarMaximo = 1.3f

/** Con cuánto hay que agrandar una imagen de [w] × [h] para cubrir [ancho] × [alto]. */
internal fun escalaParaCubrir(w: Int, h: Int, ancho: Int, alto: Int): Float = max(ancho.toFloat() / w, alto.toFloat() / h)

/** [original] lista para llenar [ancho] × [alto] píxeles (la suelta quien la dio). */
internal fun imagenDePantalla(original: Image, ancho: Int, alto: Int, encuadre: Encuadre): Image {
    val cubrir = escalaParaCubrir(original.width, original.height, ancho, alto)
    val s = Surface.makeRasterN32Premul(ancho, alto)
    val todo = Rect.makeWH(ancho.toFloat(), alto.toFloat())
    fun recorte(e: Float) = Rect.makeXYWH((original.width - ancho / e) / 2f, (original.height - alto / e) / 2f, ancho / e, alto / e)
    fun pegar(de: Rect, en: Rect, p: Paint? = null) {
        val justa = reescalar(original, de, en.width.roundToInt(), en.height.roundToInt())
        s.canvas.drawImageRect(justa, Rect.makeWH(justa.width.toFloat(), justa.height.toFloat()), en, SamplingMode.CATMULL_ROM, p, true)
        justa.close()
    }
    val entera = Rect.makeWH(original.width.toFloat(), original.height.toFloat())
    if (cubrir <= AgrandarMaximo) pegar(recorte(cubrir), todo)
    else {
        difuminada(original, recorte(cubrir), ancho, alto, if (encuadre == Encuadre.Arriba) 0.62f else 0.5f).let { s.canvas.drawImageRect(it, Rect.makeWH(it.width.toFloat(), it.height.toFloat()), todo, SamplingMode.CATMULL_ROM, null, true); it.close() }
        val apaisada = original.width >= original.height * 1.2f
        when {
            encuadre == Encuadre.Arriba -> {
                val e = ancho.toFloat() / original.width
                if (apaisada && e <= AgrandarMaximo) {
                    val h = original.height * e
                    s.canvas.saveLayer(todo, null)
                    pegar(entera, Rect.makeWH(ancho.toFloat(), h))
                    desvanecer(s, 0f, h * 0.62f, 0f, h, Rect.makeWH(ancho.toFloat(), h))
                    s.canvas.restore()
                }
            }
            apaisada -> {
                val e = min(min(ancho.toFloat() / original.width, alto.toFloat() / original.height), AgrandarMaximo)
                val w = original.width * e; val h = original.height * e
                val lugar = Rect.makeXYWH((ancho - w) / 2f, (alto - h) / 2f, w, h)
                // las orillas que no llegan a la de la pantalla se funden con sus colores
                s.canvas.saveLayer(todo, null)
                pegar(entera, lugar)
                val x = w * 0.12f; val y = h * 0.16f
                if (lugar.left > 1f) { desvanecer(s, lugar.left + x, 0f, lugar.left, 0f, lugar); desvanecer(s, lugar.right - x, 0f, lugar.right, 0f, lugar) }
                if (lugar.top > 1f) { desvanecer(s, 0f, lugar.top + y, 0f, lugar.top, lugar); desvanecer(s, 0f, lugar.bottom - y, 0f, lugar.bottom, lugar) }
                s.canvas.restore()
            }
            else -> {
                val e = min(alto * 0.62f / original.height, AgrandarMaximo)
                val w = original.width * e; val h = original.height * e
                val lugar = Rect.makeXYWH(ancho * 0.64f - w / 2f, (alto - h) / 2f, w, h)
                s.canvas.save()
                s.canvas.clipRRect(RRect.makeXYWH(lugar.left, lugar.top, w, h, alto * 0.018f), true)
                pegar(entera, lugar)
                s.canvas.restore()
            }
        }
    }
    val lista = s.makeImageSnapshot()
    s.close()
    return lista
}

/** Solo los colores de [original], muy desenfocados, para llenar [ancho] × [alto] (sale a un dieciseisavo: se estira al dibujarla). */
internal fun imagenDifuminada(original: Image, ancho: Int, alto: Int): Image {
    val e = escalaParaCubrir(original.width, original.height, ancho, alto)
    return difuminada(original, Rect.makeXYWH((original.width - ancho / e) / 2f, (original.height - alto / e) / 2f, ancho / e, alto / e), ancho, alto, 0.5f)
}

/** Una carátula cuadrada de a lo más [lado] píxeles, con las esquinas de [radio]. Si la imagen es chica sale más chica, no borrosa. */
internal fun caratula(original: Image, lado: Int, radio: Float): Image {
    val m = min(original.width, original.height)
    val l = min(lado, (m * AgrandarMaximo).roundToInt()).coerceAtLeast(1)
    val s = Surface.makeRasterN32Premul(l, l)
    s.canvas.clipRRect(RRect.makeXYWH(0f, 0f, l.toFloat(), l.toFloat(), radio), true)
    val justa = reescalar(original, Rect.makeXYWH((original.width - m) / 2f, (original.height - m) / 2f, m.toFloat(), m.toFloat()), l, l)
    s.canvas.drawImageRect(justa, Rect.makeWH(justa.width.toFloat(), justa.height.toFloat()), Rect.makeWH(l.toFloat(), l.toFloat()), SamplingMode.CATMULL_ROM, null, true)
    justa.close()
    return s.makeImageSnapshot().also { s.close() }
}

/** La parte [de] de [o], muy desenfocada y oscurecida ([luz]), a un dieciseisavo del tamaño en que se va a ver. */
private fun difuminada(o: Image, de: Rect, ancho: Int, alto: Int, luz: Float): Image {
    val w = (ancho / 16).coerceAtLeast(8); val h = (alto / 16).coerceAtLeast(8)
    val chica = reescalar(o, de, w, h)
    val s = Surface.makeRasterN32Premul(w, h)
    Paint().use { p ->
        ImageFilter.makeBlur(w / 24f, w / 24f, FilterTileMode.CLAMP).use { f -> p.imageFilter = f; s.canvas.drawImageRect(chica, Rect.makeWH(chica.width.toFloat(), chica.height.toFloat()), Rect.makeWH(w.toFloat(), h.toFloat()), SamplingMode.LINEAR, p, true) }
    }
    chica.close()
    Paint().use { p -> p.color4f = Color4f(0.03f, 0.03f, 0.045f, 1f - luz); s.canvas.drawRect(Rect.makeWH(w.toFloat(), h.toFloat()), p) }
    return s.makeImageSnapshot().also { s.close() }
}

/** Borra poco a poco lo dibujado en la capa, de ([x0], [y0]) a ([x1], [y1]). */
private fun desvanecer(s: Surface, x0: Float, y0: Float, x1: Float, y1: Float, donde: Rect) = Paint().use { p ->
    p.blendMode = BlendMode.DST_IN
    p.shader = Shader.makeLinearGradient(x0, y0, x1, y1, Gradient(Gradient.Colors(arrayOf(Color4f(0f, 0f, 0f, 1f), Color4f(0f, 0f, 0f, 0f)), null, FilterTileMode.CLAMP)))
    s.canvas.drawRect(donde, p)
}
