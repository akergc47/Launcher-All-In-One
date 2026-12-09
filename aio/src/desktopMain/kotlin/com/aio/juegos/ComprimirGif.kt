package com.aio.juegos

import java.awt.AlphaComposite
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageTypeSpecifier
import javax.imageio.metadata.IIOMetadataNode
import kotlin.math.roundToInt

/**
 * Achica un GIF animado al tamaño en que se usa (la portada recortada a 2:3 al centro), con sus mismos tiempos y en
 * bucle: así una portada animada de SteamGridDB ocupa mucho menos. Cada cuadro se arma completo (respetando cómo
 * se borra el anterior) antes de achicarlo.
 */
internal object ComprimirGif {
    private const val FormatoImagen = "javax_imageio_gif_image_1.0"
    private const val FormatoFlujo = "javax_imageio_gif_stream_1.0"

    /** Un cuadro ya armado y cuánto dura (centésimas de segundo). */
    class Cuadro(val imagen: BufferedImage, val centesimas: Int)

    /** Los cuadros completos de un GIF (null si no se puede leer). */
    fun leer(archivo: Path): List<Cuadro>? = runCatching {
        val lector = ImageIO.getImageReadersByFormatName("gif").next()
        try {
            ImageIO.createImageInputStream(archivo.toFile()).use { entrada ->
                lector.input = entrada
                val n = lector.getNumImages(true)
                if (n <= 0) return@runCatching null
                val pantalla = (lector.streamMetadata?.getAsTree(FormatoFlujo) as? IIOMetadataNode)
                    ?.getElementsByTagName("LogicalScreenDescriptor")?.item(0) as? IIOMetadataNode
                var ancho = pantalla?.getAttribute("logicalScreenWidth")?.toIntOrNull() ?: 0
                var alto = pantalla?.getAttribute("logicalScreenHeight")?.toIntOrNull() ?: 0
                if (ancho <= 0 || alto <= 0) {
                    ancho = lector.getWidth(0); alto = lector.getHeight(0)
                }
                val lienzo = BufferedImage(ancho, alto, BufferedImage.TYPE_INT_ARGB)
                val salida = ArrayList<Cuadro>(n)
                for (i in 0 until n) {
                    val cuadro = lector.read(i)
                    val meta = lector.getImageMetadata(i).getAsTree(FormatoImagen) as IIOMetadataNode
                    val desc = meta.getElementsByTagName("ImageDescriptor").item(0) as? IIOMetadataNode
                    val x = desc?.getAttribute("imageLeftPosition")?.toIntOrNull() ?: 0
                    val y = desc?.getAttribute("imageTopPosition")?.toIntOrNull() ?: 0
                    val gce = meta.getElementsByTagName("GraphicControlExtension").item(0) as? IIOMetadataNode
                    val borrar = gce?.getAttribute("disposalMethod") ?: "none"
                    val centesimas = gce?.getAttribute("delayTime")?.toIntOrNull()?.takeIf { it > 0 } ?: 10
                    val antes = if (borrar == "restoreToPrevious") copia(lienzo) else null
                    lienzo.createGraphics().apply { drawImage(cuadro, x, y, null); dispose() }
                    salida += Cuadro(copia(lienzo), centesimas)
                    when (borrar) {
                        "restoreToBackgroundColor" -> lienzo.createGraphics().apply {
                            composite = AlphaComposite.Clear
                            fillRect(x, y, cuadro.width, cuadro.height)
                            dispose()
                        }
                        "restoreToPrevious" -> antes?.let { lienzo.createGraphics().apply { composite = AlphaComposite.Src; drawImage(it, 0, 0, null); dispose() } }
                    }
                }
                salida
            }
        } finally {
            lector.dispose()
        }
    }.getOrNull()

    private fun copia(i: BufferedImage): BufferedImage {
        val c = BufferedImage(i.width, i.height, BufferedImage.TYPE_INT_ARGB)
        c.createGraphics().apply { composite = AlphaComposite.Src; drawImage(i, 0, 0, null); dispose() }
        return c
    }

    /** El cuadro recortado (2:3 al centro si [recortar] es la proporción de [ancho]×[alto]) y achicado (nunca agrandado). */
    fun ajustar(i: BufferedImage, ancho: Int, alto: Int, recortar: Boolean): BufferedImage {
        var sx = 0; var sy = 0; var sw = i.width; var sh = i.height
        if (recortar) {
            val p = ancho.toDouble() / alto
            if (sw.toDouble() / sh > p) { val nw = (sh * p).roundToInt(); sx = (sw - nw) / 2; sw = nw } else { val nh = (sw / p).roundToInt(); sy = (sh - nh) / 2; sh = nh }
        }
        val escala = minOf(1.0, minOf(ancho.toDouble() / sw, alto.toDouble() / sh))
        val w = (sw * escala).roundToInt().coerceAtLeast(1)
        val h = (sh * escala).roundToInt().coerceAtLeast(1)
        val salida = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        salida.createGraphics().apply {
            setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            drawImage(i, 0, 0, w, h, sx, sy, sx + sw, sy + sh, null)
            dispose()
        }
        return salida
    }

    /** Escribe los cuadros como GIF en bucle (cada uno completo; se borra antes del siguiente). */
    fun escribir(cuadros: List<Cuadro>, salida: Path) {
        val escritor = ImageIO.getImageWritersByFormatName("gif").next()
        try {
            Files.deleteIfExists(salida)
            ImageIO.createImageOutputStream(salida.toFile()).use { flujo ->
                escritor.output = flujo
                escritor.prepareWriteSequence(null)
                cuadros.forEachIndexed { k, c ->
                    val param = escritor.defaultWriteParam
                    val meta = escritor.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(c.imagen), param)
                    val raiz = meta.getAsTree(FormatoImagen) as IIOMetadataNode
                    val gce = nodo(raiz, "GraphicControlExtension")
                    gce.setAttribute("disposalMethod", "restoreToBackgroundColor")
                    gce.setAttribute("userInputFlag", "FALSE")
                    gce.setAttribute("transparentColorFlag", gce.getAttribute("transparentColorFlag").ifEmpty { "FALSE" })
                    gce.setAttribute("delayTime", c.centesimas.toString())
                    gce.setAttribute("transparentColorIndex", gce.getAttribute("transparentColorIndex").ifEmpty { "0" })
                    if (k == 0) {
                        val apps = nodo(raiz, "ApplicationExtensions")
                        val app = IIOMetadataNode("ApplicationExtension")
                        app.setAttribute("applicationID", "NETSCAPE")
                        app.setAttribute("authenticationCode", "2.0")
                        app.userObject = byteArrayOf(1, 0, 0) // repetir sin fin
                        apps.appendChild(app)
                    }
                    meta.setFromTree(FormatoImagen, raiz)
                    escritor.writeToSequence(IIOImage(c.imagen, null, meta), param)
                }
                escritor.endWriteSequence()
            }
        } finally {
            escritor.dispose()
        }
    }

    private fun nodo(raiz: IIOMetadataNode, nombre: String): IIOMetadataNode {
        for (i in 0 until raiz.length) {
            val n = raiz.item(i)
            if (n.nodeName.equals(nombre, ignoreCase = true)) return n as IIOMetadataNode
        }
        return IIOMetadataNode(nombre).also { raiz.appendChild(it) }
    }

    /** true si se escribió [salida]. */
    fun comprimir(entrada: Path, salida: Path, ancho: Int, alto: Int, recortar: Boolean): Boolean = runCatching {
        val cuadros = leer(entrada) ?: return@runCatching false
        if (cuadros.isEmpty()) return@runCatching false
        escribir(cuadros.map { Cuadro(ajustar(it.imagen, ancho, alto, recortar), it.centesimas) }, salida)
        Files.isRegularFile(salida) && Files.size(salida) > 0
    }.getOrElse { runCatching { Files.deleteIfExists(salida) }; false }
}
