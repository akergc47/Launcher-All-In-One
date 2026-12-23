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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger

/**
 * Portadas ligeras de Descubrir: de cada portada se guarda una miniatura de [ANCHO] px de ancho (JPEG de calidad media,
 * unos 20-40 KB) en la carpeta de imágenes bajadas, y en memoria solo se guardan las miniaturas ya decodificadas
 * (hasta [MAXIMO_MEMORIA] bytes). Una portada se baja solo cuando el que la pide (una portada que entra en pantalla) la
 * pide, y si sale de pantalla antes de terminar, la descarga se cancela.
 */
object Miniaturas {
    const val ANCHO = 300
    private const val CALIDAD_JPEG = 72
    private const val MAXIMO_MEMORIA = 80L * 1024 * 1024

    /** Cuántas portadas se pidieron a internet, cuántas se leyeron de la miniatura guardada y cuántas se cancelaron (lo mide la prueba). */
    val descargadas = AtomicInteger(0)
    val deDisco = AtomicInteger(0)
    val canceladas = AtomicInteger(0)

    /** Bajar una portada: devuelve sus bytes. Las pruebas lo cambian por uno sin red. [cancelado] avisa si ya no hace falta. */
    @Volatile var descargador: (url: String, cancelado: () -> Boolean) -> ByteArray = { url, cancelado -> bajarBytes(url, cancelado) }

    /** La carpeta de las miniaturas (la de las imágenes bajadas; las pruebas usan una temporal). */
    @Volatile var carpeta: File = File(Rutas.datos, "Juegos/Manifiestos/imagenes")

    /** Avisa de vez en cuando (cada [CadaTantas] bajadas) para que la carpeta no pase de su límite. */
    @Volatile var alLlenarse: () -> Unit = {}
    private const val CadaTantas = 60
    private val desdeElUltimoRecorte = AtomicInteger(0)

    /** Se guardó una imagen más en la carpeta (también las que baja Imagenes.kt). */
    internal fun bajoUna() { if (desdeElUltimoRecorte.incrementAndGet() >= CadaTantas) { desdeElUltimoRecorte.set(0); alLlenarse() } }

    /** A lo más seis a la vez: más, y los servidores empiezan a rechazar. */
    private val bajadas = Semaphore(6)
    private val fallidas = FallosImagen()

    private val memoria = object : LinkedHashMap<String, ImageBitmap>(64, 0.75f, true) {}
    private var bytesEnMemoria = 0L

    fun reiniciarContadores() { descargadas.set(0); deDisco.set(0); canceladas.set(0) }

    /** Vacía la memoria y las fallidas (las pruebas). */
    fun vaciarMemoria() = synchronized(memoria) { memoria.clear(); bytesEnMemoria = 0L; fallidas.vaciar() }

    fun enMemoria(url: String): ImageBitmap? = synchronized(memoria) { memoria[url] }

    private fun guardarEnMemoria(url: String, imagen: ImageBitmap) = synchronized(memoria) {
        val previa = memoria.put(url, imagen)
        if (previa != null) bytesEnMemoria -= bytes(previa)
        bytesEnMemoria += bytes(imagen)
        val it = memoria.entries.iterator()
        while (bytesEnMemoria > MAXIMO_MEMORIA && it.hasNext()) {
            val e = it.next()
            if (e.key == url) continue
            bytesEnMemoria -= bytes(e.value)
            it.remove()
        }
    }

    private fun bytes(i: ImageBitmap) = i.width.toLong() * i.height * 4

    private fun archivoMiniatura(url: String): File {
        val hash = MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(carpeta, "mini_${hash}_$ANCHO.jpg")
    }

    /**
     * La miniatura de [url] (una dirección o un archivo): de la memoria, de su archivo en disco o, si no está, se baja,
     * se reduce y se guarda. null si no se pudo. Se cancela con la corrutina que la pide.
     */
    suspend fun cargar(url: String): ImageBitmap? {
        enMemoria(url)?.let { return it }
        if (fallidas.esperando(url)) return null
        return try {
            withContext(Dispatchers.IO) {
                val mini = archivoMiniatura(url)
                if (mini.isFile) {
                    val leida = runCatching { decodificar(mini.readBytes()) }.getOrNull()
                    if (leida != null) {
                        deDisco.incrementAndGet()
                        if (System.currentTimeMillis() - mini.lastModified() > 86_400_000L) mini.setLastModified(System.currentTimeMillis())
                        guardarEnMemoria(url, leida)
                        return@withContext leida
                    }
                    mini.delete()
                }
                val original: ByteArray = if (esRemota(url)) {
                    bajadas.withPermit {
                        // otra portada igual pudo terminar mientras esperaba el turno
                        enMemoria(url)?.let { return@withContext it }
                        ensureActive()
                        val job = currentCoroutineContext()
                        descargadas.incrementAndGet()
                        bajarConPaciencia(url) { u -> descargador(u) { !job.isActive } }
                    }
                } else {
                    val f = File(url)
                    if (!f.isFile) { fallidas.anotar(url, noExiste = true); return@withContext null }
                    f.readBytes()
                }
                ensureActive()
                val reducida = reducir(original) ?: run { fallidas.anotar(url, noExiste = true); return@withContext null }
                runCatching {
                    carpeta.mkdirs()
                    val temp = File(mini.parentFile, mini.name + ".part")
                    temp.writeBytes(reducida.first)
                    Files.move(temp.toPath(), mini.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                    bajoUna()
                }
                guardarEnMemoria(url, reducida.second)
                reducida.second
            }
        } catch (e: CancellationException) {
            canceladas.incrementAndGet()
            throw e
        } catch (e: Exception) {
            fallidas.anotar(url, FallosImagen.noExiste(e))
            null
        }
    }

    private fun decodificar(bytes: ByteArray): ImageBitmap =
        org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()

    /** La imagen reducida a [ANCHO] px de ancho (si es más ancha) y recodificada: sus bytes y su bitmap. */
    internal fun reducir(original: ByteArray): Pair<ByteArray, ImageBitmap>? = runCatching {
        val imagen = org.jetbrains.skia.Image.makeFromEncoded(original)
        val w = minOf(ANCHO, imagen.width)
        val h = maxOf(1, Math.round(imagen.height * w.toFloat() / imagen.width))
        val lienzo = org.jetbrains.skia.Surface.makeRasterN32Premul(w, h)
        lienzo.canvas.drawImageRect(
            imagen, org.jetbrains.skia.Rect.makeWH(imagen.width.toFloat(), imagen.height.toFloat()),
            org.jetbrains.skia.Rect.makeWH(w.toFloat(), h.toFloat()),
            org.jetbrains.skia.FilterMipmap(org.jetbrains.skia.FilterMode.LINEAR, org.jetbrains.skia.MipmapMode.LINEAR), null, true,
        )
        val reducida = lienzo.makeImageSnapshot()
        val bytes = reducida.encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG, CALIDAD_JPEG)?.bytes ?: return@runCatching null
        bytes to reducida.toComposeImageBitmap()
    }.getOrNull()

    private fun bajarBytes(url: String, cancelado: () -> Boolean): ByteArray {
        val temp = Files.createTempFile("aio-portada", ".img")
        try {
            Http.download(url, temp, isCancelled = cancelado, connectMs = 8_000, readMs = 12_000)
            return Files.readAllBytes(temp)
        } finally {
            runCatching { Files.deleteIfExists(temp) }
        }
    }
}

/**
 * Un resumen de 64 puntos de cómo se ve la imagen de [ubicacion] (si cada punto de una rejilla de 9 × 8 es más claro que el que
 * sigue): dos copias en otro tamaño o con otra compresión dan casi el mismo. null si no se pudo leer. Bloquea: en IO.
 */
internal fun huellaDeImagen(ubicacion: String): Long? = kotlinx.coroutines.runBlocking { archivoDeImagen(ubicacion) }?.let { f -> runCatching { huella(f.readBytes()) }.getOrNull() }

internal fun huella(bytes: ByteArray): Long {
    val imagen = org.jetbrains.skia.Image.makeFromEncoded(bytes)
    val chica = reescalar(imagen, org.jetbrains.skia.Rect.makeWH(imagen.width.toFloat(), imagen.height.toFloat()), 9, 8)
    val mapa = org.jetbrains.skia.Bitmap.makeFromImage(chica)
    var h = 0L
    for (y in 0 until 8) for (x in 0 until 8) {
        fun luz(px: Int): Int = mapa.getColor(px, y).let { c -> (c shr 16 and 255) * 3 + (c shr 8 and 255) * 6 + (c and 255) }
        h = (h shl 1) or (if (luz(x) > luz(x + 1)) 1L else 0L)
    }
    listOf(imagen, chica, mapa).forEach { it.close() }
    return h
}

/**
 * Una portada ligera: pide su miniatura solo mientras [cargar] es true (la portada está en pantalla o a una fila de
 * estarlo). Si [cargar] pasa a false o la portada sale de la composición antes de terminar, la descarga se cancela.
 */
@Composable
fun ImagenMiniatura(ubicacion: String, cargar: Boolean, modifier: Modifier = Modifier) {
    var imagen by remember(ubicacion) { mutableStateOf(Miniaturas.enMemoria(ubicacion)) }
    LaunchedEffect(ubicacion, cargar) {
        if (imagen == null && cargar) insistir(ubicacion) { Miniaturas.cargar(ubicacion)?.let { imagen = it } != null }
    }
    imagen?.let { Image(it, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop) }
}
