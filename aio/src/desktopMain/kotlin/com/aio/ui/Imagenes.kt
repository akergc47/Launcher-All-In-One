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
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.findRootCoordinates
import com.aio.datos.Rutas
import com.aio.juegos.motor.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.LinkedHashMap

/** Imágenes completas ya leídas: a lo más 64 MB. */
private val cacheImagenes = UltimasImagenes(300, 64L * 1024 * 1024)

private val rapidas = Dispatchers.IO.limitedParallelism(4)

/** Leer y reducir imágenes ocupa el procesador: unas pocas a la vez, y el resto queda para dibujar AIO. */
private val decodificar = Dispatchers.IO.limitedParallelism((Runtime.getRuntime().availableProcessors() - 1).coerceIn(2, 4))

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
    val archivo = File(carpetaCache, "${ClaseImagen.de(ubicacion).prefijo}$hash.$ext")
    // las que se bajaron antes de separarlas por clase
    if (!archivo.isFile) File(carpetaCache, "$hash.$ext").let { viejo -> if (viejo.isFile) runCatching { viejo.renameTo(archivo) } }
    return archivo
}

/** De qué es cada imagen bajada: va al principio de su archivo, para saber cuánto ocupa cada cosa y borrarla por separado. */
internal enum class ClaseImagen(val prefijo: String) {
    Juego("juego_"), Cine("cine_"), Captura("captura_"), Musica("musica_"), Otra("otra_");

    companion object {
        private val cine = Regex("""(?i)(image\.tmdb\.org|metahub\.space|strem\.io|fanart\.tv|thetvdb|tvmaze|trakt|simkl|rpdb|ratingposterdb|walter-r2|mzstatic\.com/image/thumb/Video)""")
        private val captura = Regex("""(?i)(/ss_|screenshot|/captura|/ytimg|i\.ytimg\.com|Named_Snaps|Named_Titles|product_card)""")
        private val musica = Regex("""(?i)(googleusercontent\.com|ggpht\.com|dzcdn\.net|deezer|mzstatic\.com|lastfm|scdn\.co)""")
        private val juego = Regex("""(?i)(steamstatic|steamgriddb|gog(-statics)?\.com|epicgames|unrealengine|microsoft\.com|xboxlive|igdb\.com|libretro-thumbnails|upload\.wikimedia\.org|akamaihd)""")
        fun de(u: String): ClaseImagen = when { cine.containsMatchIn(u) -> Cine; captura.containsMatchIn(u) -> Captura; musica.containsMatchIn(u) -> Musica; juego.containsMatchIn(u) -> Juego; else -> Otra }
    }
}

/**
 * Las copias ya reducidas de las portadas, en disco: reducir una de 600 × 900 cuesta unos 30 ms y leer su copia, uno. Así solo se
 * reduce la primera vez. Solo para tamaños de portada y cuando la original es bastante más grande.
 */
private fun copiaReducida(ubicacion: String, original: File, ancho: Int, alto: Int): File? {
    if (ancho > 480 || alto > 720) return null
    val seña = if (esRemota(ubicacion)) ubicacion else "$ubicacion|${original.lastModified()}|${original.length()}"
    val hash = MessageDigest.getInstance("SHA-1").digest(seña.toByteArray()).joinToString("") { "%02x".format(it) }
    return File(carpetaCache, "${(if (esRemota(ubicacion)) ClaseImagen.de(ubicacion) else ClaseImagen.Juego).prefijo}r_${hash}_${ancho}x$alto.img")
}

private fun guardarReducida(f: File, imagen: org.jetbrains.skia.Image) = runCatching {
    val datos = (if (imagen.imageInfo.isOpaque) imagen.encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG, 92) else imagen.encodeToData(org.jetbrains.skia.EncodedImageFormat.WEBP, 92)) ?: return@runCatching
    val t = File(f.path + "." + Thread.currentThread().id + ".part")
    t.writeBytes(datos.bytes)
    if (!t.renameTo(f)) t.delete() else Miniaturas.bajoUna()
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

/**
 * Avisa cuando el control entra en la pantalla (o está a menos de media pantalla de entrar) y cuando se aleja: lo que no se ve no
 * se lee ni se baja.
 */
internal fun Modifier.alAcercarse(alCambiar: (Boolean) -> Unit): Modifier = this.then(
    Modifier.onGloballyPositioned { c ->
        val alto = c.findRootCoordinates().size.height
        val y = c.positionInRoot().y
        alCambiar(y < alto * 1.5f && y + c.size.height > -alto * 0.5f)
    },
)

/**
 * El tope de memoria de todas las imágenes preparadas (portadas, fondos, logos y miniaturas): antes cada una tenía el suyo y juntas
 * llegaban a 416 MB. Al pasarse se suelta la que lleva más tiempo sin verse, sea de quien sea. Con 16 GB o menos (la Legion Go los
 * comparte con su tarjeta de video), 128 MB.
 */
internal object PresupuestoImagenes {
    internal val tope: Long = (if (memoriaDeLaPc() > 20L * 1024 * 1024 * 1024) 200L else 128L) * 1024 * 1024
    private val caches = java.util.Collections.synchronizedList(ArrayList<UltimasImagenes>())
    private val usos = java.util.concurrent.atomic.AtomicLong()

    fun uso(): Long = usos.incrementAndGet()
    fun anotar(c: UltimasImagenes) { caches += c }
    fun bytes(): Long = synchronized(caches) { caches.sumOf { it.pesoTotal() } }

    /** Suelta las que hace más que no se ven hasta caber en el tope (de cada una queda al menos la última). */
    fun recortar(hasta: Long = tope) {
        if (bytes() <= hasta) return
        synchronized(caches) {
            while (caches.sumOf { it.pesoTotal() } > hasta) {
                val c = caches.filter { it.cuantas() > 1 }.minByOrNull { it.usoDeLaMasVieja() } ?: return
                c.soltarLaMasVieja()
            }
        }
    }

    /** Al abrir un juego: la memoria es suya. Lo que siga en pantalla no se borra; lo demás se vuelve a leer del disco. */
    fun soltarTodo() { synchronized(caches) { caches.forEach { it.vaciar() } } }

    private fun memoriaDeLaPc(): Long = runCatching {
        (java.lang.management.ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean).totalMemorySize
    }.getOrDefault(0L)
}

/** Las últimas imágenes preparadas: a lo más [maximo] y [maxBytes] de memoria (la última siempre se queda), dentro de [PresupuestoImagenes]. */
internal class UltimasImagenes(private val maximo: Int, private val maxBytes: Long) {
    private class Guardada(val imagen: ImageBitmap, @Volatile var uso: Long)
    private val mapa = LinkedHashMap<String, Guardada>(64, 0.75f, true)
    private var bytes = 0L
    private fun peso(i: ImageBitmap) = i.width.toLong() * i.height * 4

    init { PresupuestoImagenes.anotar(this) }

    @Synchronized fun vaciar() { mapa.clear(); bytes = 0L }
    @Synchronized fun pesoTotal(): Long = bytes
    @Synchronized fun cuantas(): Int = mapa.size
    @Synchronized fun usoDeLaMasVieja(): Long = mapa.values.firstOrNull()?.uso ?: Long.MAX_VALUE
    @Synchronized fun quitarSi(si: (String) -> Boolean) {
        val i = mapa.entries.iterator()
        while (i.hasNext()) { val e = i.next(); if (si(e.key)) { bytes -= peso(e.value.imagen); i.remove() } }
    }
    @Synchronized fun soltarLaMasVieja() { val i = mapa.entries.iterator(); if (i.hasNext()) { bytes -= peso(i.next().value.imagen); i.remove() } }

    @Synchronized operator fun get(clave: String): ImageBitmap? = mapa[clave]?.let { it.uso = PresupuestoImagenes.uso(); it.imagen }

    operator fun set(clave: String, imagen: ImageBitmap) {
        synchronized(this) {
            mapa.put(clave, Guardada(imagen, PresupuestoImagenes.uso()))?.let { bytes -= peso(it.imagen) }
            bytes += peso(imagen)
            while (mapa.size > 1 && (mapa.size > maximo || bytes > maxBytes)) soltarLaMasVieja()
        }
        // fuera del candado propio: recortar mira las demás
        PresupuestoImagenes.recortar()
    }
}

/** Imágenes ya decodificadas y reducidas al tamaño en que se dibujan (clave «ubicación@ancho×alto»). */
private val cacheEscaladas = UltimasImagenes(200, 96L * 1024 * 1024)

/** Suelta las imágenes de la memoria y olvida las que fallaron (al borrar las guardadas en Configuración). */
internal fun olvidarImagenes() { cacheImagenes.vaciar(); cacheEscaladas.vaciar(); fallidas.vaciar(); Miniaturas.vaciarMemoria() }

/**
 * Cambia cuando un archivo de imagen del disco se reemplazó por uno mejor (una portada de Música que se guardó chica): las que lo
 * muestran lo vuelven a leer. Las de internet no lo miran.
 */
internal var versionArchivos by mutableStateOf(0)
    private set

/** Olvida lo leído de [archivo] (que acaba de cambiar) y hace que se vuelva a leer donde se vea. */
internal fun olvidarArchivo(archivo: String) {
    cacheImagenes.quitarSi { it == archivo }
    cacheEscaladas.quitarSi { it.startsWith("$archivo@") }
    versionArchivos++
}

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

/**
 * La misma, ya, con el filtro rápido de Skia (unos 4 ms): se ve mientras se prepara la nítida (unos 25 ms). null: no hace falta
 * (ya está lista o guardada) o todavía no se ha bajado.
 */
internal suspend fun cargarImagenRapida(ubicacion: String, ancho: Int, alto: Int): ImageBitmap? {
    if (ancho <= 0 || alto <= 0 || cacheEscaladas["$ubicacion@${ancho}x$alto"] != null) return null
    return withContext(rapidas) {
        val archivo = archivoDe(direccionNitida(ubicacion, ancho, alto)).takeIf { it.isFile } ?: return@withContext null
        val copia = copiaReducida(ubicacion, archivo, ancho, alto) ?: return@withContext null
        if (copia.isFile) return@withContext null
        runCatching {
            val o = org.jetbrains.skia.Image.makeFromEncoded(archivo.readBytes())
            val e = maxOf(ancho.toFloat() / o.width, alto.toFloat() / o.height)
            if (e >= 0.5f) { o.close(); return@runCatching null }
            val s = org.jetbrains.skia.Surface.makeRasterN32Premul(ancho, alto)
            s.canvas.drawImageRect(
                o, org.jetbrains.skia.Rect.makeXYWH((o.width - ancho / e) / 2f, (o.height - alto / e) / 2f, ancho / e, alto / e), org.jetbrains.skia.Rect.makeWH(ancho.toFloat(), alto.toFloat()),
                org.jetbrains.skia.FilterMipmap(org.jetbrains.skia.FilterMode.LINEAR, org.jetbrains.skia.MipmapMode.LINEAR), null, true,
            )
            val i = s.makeImageSnapshot(); s.close(); o.close()
            i.toComposeImageBitmap().also { i.close() }
        }.getOrNull()
    }
}

/** [exacta]: esa misma dirección, sin buscar otro tamaño (las copias chicas). */
private suspend fun escalada(ubicacion: String, ancho: Int, alto: Int, exacta: Boolean): ImageBitmap? {
    if (ancho <= 0 || alto <= 0) return null
    val clave = "$ubicacion@${ancho}x$alto" + if (exacta) "=" else ""
    cacheEscaladas[clave]?.let { return it }
    if (fallidas.esperando(ubicacion)) return null
    return withContext(Dispatchers.IO) {
        val archivo = (if (exacta) archivoListo(ubicacion) else archivoNitido(ubicacion, ancho, alto)) ?: return@withContext null
        val copia = if (exacta) null else copiaReducida(ubicacion, archivo, ancho, alto)
        withContext(decodificar) { runCatching {
            if (copia?.isFile == true) runCatching { org.jetbrains.skia.Image.makeFromEncoded(copia.readBytes()).toComposeImageBitmap() }.getOrNull()?.let { listo ->
                if (System.currentTimeMillis() - copia.lastModified() > 86_400_000L) copia.setLastModified(System.currentTimeMillis())
                cacheEscaladas[clave] = listo
                return@runCatching listo
            }
            val original = org.jetbrains.skia.Image.makeFromEncoded(archivo.readBytes())
            val escala = maxOf(ancho.toFloat() / original.width, alto.toFloat() / original.height)
            val sw = ancho / escala
            val sh = alto / escala
            val origen = org.jetbrains.skia.Rect.makeXYWH((original.width - sw) / 2f, (original.height - sh) / 2f, sw, sh)
            val lista = reescalar(original, origen, ancho, alto)
            original.close()
            if (copia != null && escala < 0.75f) guardarReducida(copia, lista)
            lista.toComposeImageBitmap().also { lista.close(); cacheEscaladas[clave] = it }
        }.getOrNull() } ?: run { fallidas.anotar(ubicacion, noExiste = true); null }
    }
}

/**
 * La imagen a [ancho] × [alto] (recortada como object-fit: cover, con las esquinas de [radio] y oscurecida hacia abajo si [velo]) sin
 * pasar por las cachés de la memoria: es del salvapantallas y se suelta con él, sin sacar de ahí las portadas de la app. [conRed]:
 * se puede bajar; si no, solo lo que ya está en el disco, en el tamaño que haya. null: no hay.
 */
internal suspend fun cargarImagenSuelta(ubicacion: String, ancho: Int, alto: Int, radio: Float, velo: Boolean, conRed: Boolean): ImageBitmap? {
    val archivo = archivoSuelto(ubicacion, ancho, alto, conRed) ?: return null
    return withContext(decodificar) { runCatching {
        val original = org.jetbrains.skia.Image.makeFromEncoded(archivo.readBytes())
        val e = maxOf(ancho.toFloat() / original.width, alto.toFloat() / original.height)
        val justa = reescalar(original, org.jetbrains.skia.Rect.makeXYWH((original.width - ancho / e) / 2f, (original.height - alto / e) / 2f, ancho / e, alto / e), ancho, alto)
        original.close()
        val todo = org.jetbrains.skia.Rect.makeWH(ancho.toFloat(), alto.toFloat())
        val s = org.jetbrains.skia.Surface.makeRasterN32Premul(ancho, alto)
        if (radio > 0f) s.canvas.clipRRect(org.jetbrains.skia.RRect.makeXYWH(0f, 0f, todo.width, todo.height, radio), org.jetbrains.skia.ClipMode.INTERSECT, true)
        s.canvas.drawImageRect(justa, org.jetbrains.skia.Rect.makeWH(justa.width.toFloat(), justa.height.toFloat()), todo, org.jetbrains.skia.SamplingMode.CATMULL_ROM, null, true)
        justa.close()
        if (velo) org.jetbrains.skia.Paint().use { p ->
            p.shader = org.jetbrains.skia.Shader.makeLinearGradient(
                0f, todo.height * 0.45f, 0f, todo.height,
                org.jetbrains.skia.Gradient(org.jetbrains.skia.Gradient.Colors(arrayOf(org.jetbrains.skia.Color4f(0f, 0f, 0f, 0f), org.jetbrains.skia.Color4f(0f, 0f, 0f, 0.55f)), null, org.jetbrains.skia.FilterTileMode.CLAMP)),
            )
            s.canvas.drawRect(todo, p)
        }
        val lista = s.makeImageSnapshot()
        s.close()
        lista.toComposeImageBitmap().also { lista.close() }
    }.getOrNull() }
}

private suspend fun archivoSuelto(ubicacion: String, ancho: Int, alto: Int, conRed: Boolean): File? = if (ancho <= 0 || alto <= 0) null else withContext(Dispatchers.IO) {
    val nitido = archivoDe(direccionNitida(ubicacion, ancho, alto)).takeIf { it.isFile }
    nitido ?: (if (conRed) archivoNitido(ubicacion, ancho, alto) else null) ?: otrosTamanos(ubicacion).firstNotNullOfOrNull { u -> archivoDe(u).takeIf { it.isFile } }
}

/** Como [cargarImagenSuelta], pero la deja lista [preparar] (que no suelta la original): para llenar la pantalla sin agrandar una chica. */
internal suspend fun cargarImagenPreparada(ubicacion: String, ancho: Int, alto: Int, conRed: Boolean, preparar: (org.jetbrains.skia.Image) -> org.jetbrains.skia.Image): ImageBitmap? {
    val archivo = archivoSuelto(ubicacion, ancho, alto, conRed) ?: return null
    return withContext(decodificar) { runCatching {
        val original = org.jetbrains.skia.Image.makeFromEncoded(archivo.readBytes())
        val lista = preparar(original)
        original.close()
        lista.toComposeImageBitmap().also { lista.close() }
    }.getOrNull() }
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
fun ImagenPortadaEscalada(
    ubicacion: String, ancho: androidx.compose.ui.unit.Dp, alto: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier,
    /** false: todavía no se lee (está lejos de la vista); si ya estaba leyéndose, se cancela. */
    cargar: Boolean = true,
    /** Se va a dibujar más chica que [ancho] × [alto] (las portadas de los lados del carrusel): con el filtro que promedia. */
    seEncoge: Boolean = false,
) {
    val densidad = androidx.compose.ui.platform.LocalDensity.current
    val w = with(densidad) { ancho.roundToPx() }
    val h = with(densidad) { alto.roundToPx() }
    val version = if (esRemota(ubicacion)) 0 else versionArchivos
    var imagen by remember(ubicacion, w, h, version) { mutableStateOf(imagenEscaladaEnCache(ubicacion, w, h)) }
    LaunchedEffect(ubicacion, w, h, cargar, version) {
        if (imagen != null || !cargar) return@LaunchedEffect
        cargarImagenRapida(ubicacion, w, h)?.let { imagen = it }
        // la primera vez, la chica (pocos KB) mientras baja la nítida
        miniMientrasBaja(ubicacion, w, h)?.let { m -> escalada(m, w, h, exacta = true)?.let { imagen = it } }
        insistir(ubicacion) { cargarImagenEscalada(ubicacion, w, h)?.let { imagen = it } != null }
    }
    imagen?.let {
        // la que es más chica que su lugar se agranda con el filtro bueno
        // y la que ya viene a la medida se copia tal cual: el filtro que promedia hace además media docena de copias de cada imagen
        val calidad = if (it.width < w || it.height < h) FilterQuality.High else if (seEncoge) FilterQuality.Medium else FilterQuality.Low
        Image(it, contentDescription = null, modifier = modifier, contentScale = ContentScale.FillBounds, filterQuality = calidad)
    }
}

/**
 * Imagen (archivo o dirección) que llena su caja recortando lo que sobra (como object-fit: cover). Mientras se lee
 * (o si no se puede) no dibuja nada: se ve el color de la portada.
 */
@Composable
fun ImagenPortada(ubicacion: String, modifier: Modifier = Modifier, animada: Boolean = false) {
    val vivas = LocalAnimacionesVivas.current
    val tapada = LocalTapada.current
    var imagen by remember(ubicacion) { mutableStateOf(cacheImagenes[ubicacion]) }
    LaunchedEffect(ubicacion) {
        if (imagen == null) insistir(ubicacion) { cargarImagen(ubicacion)?.let { imagen = it } != null }
    }
    // GIF o WebP animado: con [animada], sus cuadros en bucle con sus tiempos (si no, el primero)
    var cuadro by remember(ubicacion) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(ubicacion, animada && vivas, imagen != null) {
        cuadro = null
        if (!animada || !vivas || imagen == null) return@LaunchedEffect
        val codec = withContext(Dispatchers.IO) {
            runCatching { org.jetbrains.skia.Codec.makeFromData(org.jetbrains.skia.Data.makeFromBytes(archivoDe(ubicacion).readBytes())) }.getOrNull()
        } ?: return@LaunchedEffect
        val n = codec.frameCount
        if (n <= 1) return@LaunchedEffect
        val tiempos = codec.framesInfo.map { it.duration.coerceAtLeast(20) }
        var i = 0
        while (true) {
            if (Reposo.si || tapada()) androidx.compose.runtime.snapshotFlow { Reposo.si || tapada() }.first { !it }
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
