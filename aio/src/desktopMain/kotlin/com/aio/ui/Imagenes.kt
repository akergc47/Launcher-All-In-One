package com.aio.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.aio.datos.Rutas
import com.aio.juegos.motor.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.Collections
import java.util.LinkedHashMap

/** Imágenes ya leídas (las últimas 300), para no volver a leer el disco al desplazarse por la biblioteca. */
private val cacheImagenes: MutableMap<String, ImageBitmap> = Collections.synchronizedMap(
    object : LinkedHashMap<String, ImageBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 300
    },
)

/** Direcciones que no se pudieron bajar en esta sesión (no se vuelven a pedir hasta reabrir AIO). */
private val fallidas: MutableSet<String> = Collections.synchronizedSet(HashSet())

/** A lo más 6 descargas de imágenes a la vez. */
private val descargas = Semaphore(6)

/** Carpeta donde se guardan las imágenes bajadas de internet (portadas de Steam, SteamGridDB…). */
private val carpetaCache: File by lazy { File(Rutas.datos, "Juegos/Manifiestos/imagenes").apply { mkdirs() } }

private fun esRemota(u: String) = u.startsWith("http://", true) || u.startsWith("https://", true)

/** Archivo local de una imagen: el mismo si ya es un archivo; si es una dirección, su copia en la caché. */
private fun archivoDe(ubicacion: String): File {
    if (!esRemota(ubicacion)) return File(ubicacion)
    val hash = MessageDigest.getInstance("SHA-1").digest(ubicacion.toByteArray()).joinToString("") { "%02x".format(it) }
    val ext = ubicacion.substringBefore('?').substringAfterLast('.', "img").lowercase().take(5)
    return File(carpetaCache, "$hash.$ext")
}

/** Lee una imagen (PNG, JPG, WebP; del WebP animado, su primer cuadro). null si no se puede. */
fun leerImagen(archivo: File): ImageBitmap? = runCatching {
    org.jetbrains.skia.Image.makeFromEncoded(archivo.readBytes()).toComposeImageBitmap()
}.getOrNull()

/** La imagen de un archivo o una dirección (la baja una vez y la guarda). null si no hay. */
suspend fun cargarImagen(ubicacion: String): ImageBitmap? {
    cacheImagenes[ubicacion]?.let { return it }
    if (ubicacion in fallidas) return null
    return withContext(Dispatchers.IO) {
        val archivo = archivoListo(ubicacion) ?: return@withContext null
        leerImagen(archivo)?.also { cacheImagenes[ubicacion] = it } ?: run { fallidas += ubicacion; null }
    }
}

/** El archivo de la imagen ya en disco (si es una dirección, la baja una vez). null si no hay. Bloquea: en IO. */
private suspend fun archivoListo(ubicacion: String): File? {
    val archivo = archivoDe(ubicacion)
    if (!archivo.isFile && esRemota(ubicacion)) {
        descargas.withPermit {
            if (!archivo.isFile) runCatching { Http.download(ubicacion, archivo.toPath()) }.onFailure { fallidas += ubicacion }
        }
    }
    return archivo.takeIf { it.isFile }
}

/** Imágenes ya decodificadas y reducidas al tamaño en que se dibujan (clave «ubicación@ancho×alto»; las últimas 160). */
private val cacheEscaladas: MutableMap<String, ImageBitmap> = Collections.synchronizedMap(
    object : LinkedHashMap<String, ImageBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 160
    },
)

/** La que ya está lista en la caché (sin leer nada). */
fun imagenEscaladaEnCache(ubicacion: String, ancho: Int, alto: Int): ImageBitmap? = cacheEscaladas["$ubicacion@${ancho}x$alto"]

/**
 * La imagen recortada como object-fit: cover y reducida a [ancho] × [alto] píxeles, decodificada fuera del hilo de la
 * interfaz: al dibujarla no hay que decodificar ni reducir nada (las portadas del carrusel se mueven sin tirones).
 */
suspend fun cargarImagenEscalada(ubicacion: String, ancho: Int, alto: Int): ImageBitmap? {
    if (ancho <= 0 || alto <= 0) return null
    val clave = "$ubicacion@${ancho}x$alto"
    cacheEscaladas[clave]?.let { return it }
    if (ubicacion in fallidas) return null
    return withContext(Dispatchers.IO) {
        val archivo = archivoListo(ubicacion) ?: return@withContext null
        runCatching {
            val original = org.jetbrains.skia.Image.makeFromEncoded(archivo.readBytes())
            val escala = maxOf(ancho.toFloat() / original.width, alto.toFloat() / original.height)
            val sw = ancho / escala
            val sh = alto / escala
            val origen = org.jetbrains.skia.Rect.makeXYWH((original.width - sw) / 2f, (original.height - sh) / 2f, sw, sh)
            val lienzo = org.jetbrains.skia.Surface.makeRasterN32Premul(ancho, alto)
            lienzo.canvas.drawImageRect(
                original, origen, org.jetbrains.skia.Rect.makeWH(ancho.toFloat(), alto.toFloat()),
                org.jetbrains.skia.FilterMipmap(org.jetbrains.skia.FilterMode.LINEAR, org.jetbrains.skia.MipmapMode.LINEAR), null, true,
            )
            lienzo.makeImageSnapshot().toComposeImageBitmap().also { cacheEscaladas[clave] = it }
        }.getOrNull() ?: run { fallidas += ubicacion; null }
    }
}

/**
 * Unas pocas imágenes grandes ya preparadas (los fondos y los logos de Cine), las últimas [maximo]: se leen, se recortan
 * o se desenfocan una sola vez, fuera del hilo de la interfaz.
 */
class CacheImagenes(private val maximo: Int) {
    private val listas: MutableMap<String, ImageBitmap> = Collections.synchronizedMap(
        object : LinkedHashMap<String, ImageBitmap>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > maximo
        },
    )

    fun lista(ubicacion: String, variante: String): ImageBitmap? = listas["$ubicacion@$variante"]

    /** La imagen de [ubicacion] como la deja [preparar]; [variante] la distingue de otras de la misma dirección. */
    suspend fun cargar(ubicacion: String, variante: String, preparar: (org.jetbrains.skia.Image) -> org.jetbrains.skia.Image?): ImageBitmap? {
        lista(ubicacion, variante)?.let { return it }
        if (ubicacion in fallidas) return null
        return withContext(Dispatchers.IO) {
            val archivo = archivoListo(ubicacion) ?: return@withContext null
            runCatching {
                preparar(org.jetbrains.skia.Image.makeFromEncoded(archivo.readBytes()))?.toComposeImageBitmap()
            }.getOrNull()?.also { listas["$ubicacion@$variante"] = it }
        }
    }
}

/**
 * Una portada que se dibuja a [ancho] × [alto] (o más chica): se decodifica una sola vez a ese tamaño en píxeles, fuera
 * del hilo de la interfaz, y se guarda. Mientras se lee no dibuja nada (se ve el color de la portada).
 */
@Composable
fun ImagenPortadaEscalada(ubicacion: String, ancho: androidx.compose.ui.unit.Dp, alto: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val densidad = androidx.compose.ui.platform.LocalDensity.current
    val w = with(densidad) { ancho.roundToPx() }
    val h = with(densidad) { alto.roundToPx() }
    var imagen by remember(ubicacion, w, h) { mutableStateOf(imagenEscaladaEnCache(ubicacion, w, h)) }
    LaunchedEffect(ubicacion, w, h) { if (imagen == null) imagen = cargarImagenEscalada(ubicacion, w, h) }
    imagen?.let { Image(it, contentDescription = null, modifier = modifier, contentScale = ContentScale.FillBounds) }
}

/**
 * Imagen (archivo o dirección) que llena su caja recortando lo que sobra (como object-fit: cover). Mientras se lee
 * (o si no se puede) no dibuja nada: se ve el color de la portada.
 */
@Composable
fun ImagenPortada(ubicacion: String, modifier: Modifier = Modifier, animada: Boolean = false) {
    var imagen by remember(ubicacion) { mutableStateOf(cacheImagenes[ubicacion]) }
    LaunchedEffect(ubicacion) {
        if (imagen == null) imagen = cargarImagen(ubicacion)
    }
    // GIF o WebP animado: con [animada], sus cuadros en bucle con sus tiempos (si no, el primero)
    var cuadro by remember(ubicacion) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(ubicacion, animada, imagen != null) {
        cuadro = null
        if (!animada || imagen == null) return@LaunchedEffect
        val codec = withContext(Dispatchers.IO) {
            runCatching { org.jetbrains.skia.Codec.makeFromData(org.jetbrains.skia.Data.makeFromBytes(archivoDe(ubicacion).readBytes())) }.getOrNull()
        } ?: return@LaunchedEffect
        val n = codec.frameCount
        if (n <= 1) return@LaunchedEffect
        val tiempos = codec.framesInfo.map { it.duration.coerceAtLeast(20) }
        var i = 0
        while (true) {
            val bmp = withContext(Dispatchers.Default) {
                runCatching {
                    org.jetbrains.skia.Bitmap().also { b ->
                        b.allocPixels(codec.imageInfo)
                        codec.readPixels(b, i)
                        b.setImmutable()
                    }
                }.getOrNull()
            } ?: return@LaunchedEffect
            cuadro = org.jetbrains.skia.Image.makeFromBitmap(bmp).toComposeImageBitmap()
            kotlinx.coroutines.delay(tiempos[i].toLong())
            i = (i + 1) % n
        }
    }
    (cuadro ?: imagen)?.let { Image(it, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop) }
}

/** Imagen (archivo o dirección) completa dentro de su caja, a la izquierda (logos con fondo transparente). */
@Composable
fun ImagenAjustada(ubicacion: String, modifier: Modifier = Modifier, alineacion: androidx.compose.ui.Alignment = androidx.compose.ui.Alignment.CenterStart) {
    var imagen by remember(ubicacion) { mutableStateOf(cacheImagenes[ubicacion]) }
    LaunchedEffect(ubicacion) {
        if (imagen == null) imagen = cargarImagen(ubicacion)
    }
    imagen?.let {
        Image(it, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit, alignment = alineacion)
    }
}
