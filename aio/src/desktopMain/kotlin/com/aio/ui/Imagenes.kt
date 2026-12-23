package com.aio.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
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

/** Las que no se pudieron bajar o leer, y hasta cuándo no se vuelven a pedir. */
private val fallidas = FallosImagen()

/** A lo más 6 descargas de imágenes a la vez. */
private val descargas = Semaphore(6)

/** Carpeta donde se guardan las imágenes bajadas de internet (portadas de Steam, SteamGridDB…). */
private val carpetaCache: File by lazy { File(Rutas.datos, "Juegos/Manifiestos/imagenes").apply { mkdirs() } }

internal fun esRemota(u: String) = u.startsWith("http://", true) || u.startsWith("https://", true)

/** Archivo local de una imagen: el mismo si ya es un archivo; si es una dirección, su copia en la caché. */
private fun archivoDe(ubicacion: String): File {
    if (!esRemota(ubicacion)) return File(ubicacion)
    val hash = MessageDigest.getInstance("SHA-1").digest(ubicacion.toByteArray()).joinToString("") { "%02x".format(it) }
    val ext = ubicacion.substringBefore('?').substringAfterLast('.', "img").lowercase().take(5).takeIf { '/' !in it } ?: "img"
    return File(carpetaCache, "$hash.$ext")
}

/** Lee una imagen (PNG, JPG, WebP; del WebP animado, su primer cuadro). null si no se puede. */
fun leerImagen(archivo: File): ImageBitmap? = runCatching {
    org.jetbrains.skia.Image.makeFromEncoded(archivo.readBytes()).toComposeImageBitmap()
}.getOrNull()

/** La imagen de un archivo o una dirección (la baja una vez y la guarda). null si no hay. */
suspend fun cargarImagen(ubicacion: String): ImageBitmap? {
    cacheImagenes[ubicacion]?.let { return it }
    if (fallidas.esperando(ubicacion)) return null
    return withContext(Dispatchers.IO) {
        val archivo = archivoListo(ubicacion) ?: return@withContext null
        leerImagen(archivo)?.also { cacheImagenes[ubicacion] = it } ?: run { fallidas.anotar(ubicacion, noExiste = true); null }
    }
}

/** El archivo de la imagen ya en disco (si es una dirección, la baja una vez). null si no hay. Bloquea: en IO. */
private suspend fun archivoListo(ubicacion: String): File? = archivoDeImagen(ubicacion)

internal suspend fun archivoDeImagen(ubicacion: String): File? {
    val archivo = archivoDe(ubicacion)
    if (!archivo.isFile && esRemota(ubicacion)) {
        descargas.withPermit {
            if (!archivo.isFile) try {
                bajarConPaciencia(ubicacion) { u -> Http.download(u, archivo.toPath(), connectMs = 10_000, readMs = 20_000) }
                Miniaturas.bajoUna()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { fallidas.anotar(ubicacion, FallosImagen.noExiste(e)) }
        }
    }
    // la fecha dice cuándo se usó por última vez (al recortar la caché se van las que ya no se ven)
    return archivo.takeIf { it.isFile }?.also { if (esDeVariosTamanos(ubicacion)) it.setLastModified(System.currentTimeMillis()) }
}

/** Las últimas imágenes preparadas: a lo más [maximo] y [maxBytes] de memoria (la última siempre se queda). */
private class UltimasImagenes(private val maximo: Int, private val maxBytes: Long) {
    private val mapa = LinkedHashMap<String, ImageBitmap>(64, 0.75f, true)
    private var bytes = 0L
    private fun peso(i: ImageBitmap) = i.width.toLong() * i.height * 4

    @Synchronized fun vaciar() { mapa.clear(); bytes = 0L }

    @Synchronized operator fun get(clave: String): ImageBitmap? = mapa[clave]

    @Synchronized operator fun set(clave: String, imagen: ImageBitmap) {
        mapa.put(clave, imagen)?.let { bytes -= peso(it) }
        bytes += peso(imagen)
        val viejas = mapa.entries.iterator()
        while (mapa.size > 1 && (mapa.size > maximo || bytes > maxBytes)) { val v = viejas.next(); bytes -= peso(v.value); viejas.remove() }
    }
}

/** Imágenes ya decodificadas y reducidas al tamaño en que se dibujan (clave «ubicación@ancho×alto»). */
private val cacheEscaladas = UltimasImagenes(200, 96L * 1024 * 1024)

/** Suelta las imágenes de la memoria y olvida las que fallaron (al borrar las guardadas en Configuración). */
internal fun olvidarImagenes() { cacheImagenes.clear(); cacheEscaladas.vaciar(); fallidas.vaciar(); Miniaturas.vaciarMemoria() }

/** Vuelve a intentar con [cargar] una imagen de internet mientras se siga viendo: a los 21 s, 42 s, 84 s y 168 s. */
internal suspend fun insistir(ubicacion: String, cargar: suspend () -> Boolean) {
    var espera = 21_000L
    while (!cargar() && esRemota(ubicacion) && espera < 200_000L) { kotlinx.coroutines.delay(espera); espera *= 2 }
}

/** La que ya está lista en la caché (sin leer nada). */
fun imagenEscaladaEnCache(ubicacion: String, ancho: Int, alto: Int): ImageBitmap? = cacheEscaladas["$ubicacion@${ancho}x$alto"]

/** El archivo de [ubicacion] en el tamaño justo para [ancho] × [alto] (o, si ese no se puede bajar, el que daba el catálogo). */
private suspend fun archivoNitido(ubicacion: String, ancho: Int, alto: Int): File? {
    val nitida = direccionNitida(ubicacion, ancho, alto)
    if (nitida != ubicacion && !fallidas.esperando(nitida)) archivoListo(nitida)?.let { return it }
    return if (fallidas.esperando(ubicacion)) null else archivoListo(ubicacion)
}

/** ¿Hay que bajarla? (con su copia chica a la mano, se muestra esa mientras tanto). */
private suspend fun miniMientrasBaja(ubicacion: String, ancho: Int, alto: Int): String? {
    val mini = direccionMini(ubicacion, ancho, alto) ?: return null
    return withContext(Dispatchers.IO) { mini.takeIf { !archivoDe(direccionNitida(ubicacion, ancho, alto)).isFile } }
}

/**
 * La imagen recortada como object-fit: cover y reducida a [ancho] × [alto] píxeles, decodificada fuera del hilo de la
 * interfaz: al dibujarla no hay que decodificar ni reducir nada (las portadas del carrusel se mueven sin tirones). Si la
 * imagen es más chica que eso, sale a su tamaño.
 */
suspend fun cargarImagenEscalada(ubicacion: String, ancho: Int, alto: Int): ImageBitmap? = escalada(ubicacion, ancho, alto, exacta = false)

/** [exacta]: esa misma dirección, sin buscar otro tamaño (las copias chicas). */
private suspend fun escalada(ubicacion: String, ancho: Int, alto: Int, exacta: Boolean): ImageBitmap? {
    if (ancho <= 0 || alto <= 0) return null
    val clave = "$ubicacion@${ancho}x$alto" + if (exacta) "=" else ""
    cacheEscaladas[clave]?.let { return it }
    if (fallidas.esperando(ubicacion)) return null
    return withContext(Dispatchers.IO) {
        val archivo = (if (exacta) archivoListo(ubicacion) else archivoNitido(ubicacion, ancho, alto)) ?: return@withContext null
        runCatching {
            val original = org.jetbrains.skia.Image.makeFromEncoded(archivo.readBytes())
            val escala = maxOf(ancho.toFloat() / original.width, alto.toFloat() / original.height)
            val sw = ancho / escala
            val sh = alto / escala
            val origen = org.jetbrains.skia.Rect.makeXYWH((original.width - sw) / 2f, (original.height - sh) / 2f, sw, sh)
            val lista = reescalar(original, origen, ancho, alto)
            original.close()
            lista.toComposeImageBitmap().also { lista.close(); cacheEscaladas[clave] = it }
        }.getOrNull() ?: run { fallidas.anotar(ubicacion, noExiste = true); null }
    }
}

/**
 * Unas pocas imágenes grandes ya preparadas (los fondos y los logos de Cine), las últimas [maximo]: se leen, se recortan
 * o se desenfocan una sola vez, fuera del hilo de la interfaz.
 */
class CacheImagenes(maximo: Int, maxBytes: Long = Long.MAX_VALUE) {
    private val listas = UltimasImagenes(maximo, maxBytes)

    fun lista(ubicacion: String, variante: String): ImageBitmap? = listas["$ubicacion@$variante"]

    /**
     * La imagen de [ubicacion] como la deja [preparar]; [variante] la distingue de otras de la misma dirección. [ancho] y
     * [alto]: los píxeles que va a llenar (se baja el tamaño justo); 0: la dirección tal cual.
     */
    suspend fun cargar(ubicacion: String, variante: String, ancho: Int = 0, alto: Int = 0, preparar: (org.jetbrains.skia.Image) -> org.jetbrains.skia.Image?): ImageBitmap? {
        lista(ubicacion, variante)?.let { return it }
        if (fallidas.esperando(ubicacion)) return null
        return withContext(Dispatchers.IO) {
            val archivo = (if (ancho > 0) archivoNitido(ubicacion, ancho, alto) else archivoListo(ubicacion)) ?: return@withContext null
            runCatching {
                val original = org.jetbrains.skia.Image.makeFromEncoded(archivo.readBytes())
                val lista = preparar(original)
                if (lista !== original) original.close()
                lista?.let { l -> l.toComposeImageBitmap().also { l.close() } }
            }.getOrNull()?.also { listas["$ubicacion@$variante"] = it }
        }
    }

    /** Su copia chica, si la nítida aún no está en el disco (para mostrar algo mientras baja). */
    suspend fun mini(ubicacion: String, ancho: Int, alto: Int): String? = miniMientrasBaja(ubicacion, ancho, alto)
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
    LaunchedEffect(ubicacion, w, h) {
        if (imagen != null) return@LaunchedEffect
        // la primera vez, la chica (pocos KB) mientras baja la nítida
        miniMientrasBaja(ubicacion, w, h)?.let { m -> escalada(m, w, h, exacta = true)?.let { imagen = it } }
        insistir(ubicacion) { cargarImagenEscalada(ubicacion, w, h)?.let { imagen = it } != null }
    }
    imagen?.let {
        // la que es más chica que su lugar se agranda con el filtro bueno
        val calidad = if (it.width < w || it.height < h) FilterQuality.High else FilterQuality.Medium
        Image(it, contentDescription = null, modifier = modifier, contentScale = ContentScale.FillBounds, filterQuality = calidad)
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
        if (imagen == null) insistir(ubicacion) { cargarImagen(ubicacion)?.let { imagen = it } != null }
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
    (cuadro ?: imagen)?.let { Image(it, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium) }
}

/** Imagen (archivo o dirección) completa dentro de su caja, a la izquierda (logos con fondo transparente). */
@Composable
fun ImagenAjustada(ubicacion: String, modifier: Modifier = Modifier, alineacion: androidx.compose.ui.Alignment = androidx.compose.ui.Alignment.CenterStart) {
    var imagen by remember(ubicacion) { mutableStateOf(cacheImagenes[ubicacion]) }
    LaunchedEffect(ubicacion) {
        if (imagen == null) insistir(ubicacion) { cargarImagen(ubicacion)?.let { imagen = it } != null }
    }
    imagen?.let {
        Image(it, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit, alignment = alineacion)
    }
}
