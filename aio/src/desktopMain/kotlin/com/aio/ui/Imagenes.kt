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
        val archivo = archivoDe(ubicacion)
        if (!archivo.isFile && esRemota(ubicacion)) {
            descargas.withPermit {
                if (!archivo.isFile) runCatching { Http.download(ubicacion, archivo.toPath()) }.onFailure { fallidas += ubicacion }
            }
        }
        if (!archivo.isFile) return@withContext null
        leerImagen(archivo)?.also { cacheImagenes[ubicacion] = it } ?: run { fallidas += ubicacion; null }
    }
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
