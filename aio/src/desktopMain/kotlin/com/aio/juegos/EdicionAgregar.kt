package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.juegos.motor.ArtworkKind
import com.aio.juegos.motor.ArtworkRef
import com.aio.juegos.motor.ArtworkStore
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.Http
import com.aio.juegos.motor.MediaType
import com.aio.juegos.motor.tiendas.ExeHeuristics
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Locale
import kotlin.io.path.nameWithoutExtension
import kotlin.math.abs

/** Una imagen que se puede elegir: de Steam, de SteamGridDB o un archivo tuyo ([local]: [url] es su ruta). */
internal data class ImagenCandidata(
    val id: String,
    val url: String,
    val miniatura: String,
    val tipo: TipoImagen,
    val medio: MediaType,
    val ancho: Int = 0,
    val alto: Int = 0,
    val proveedor: String,
    val local: Boolean = false,
)

internal fun TipoImagen.clase(): ArtworkKind = when (this) {
    TipoImagen.Portada -> ArtworkKind.COVER
    TipoImagen.Fondo -> ArtworkKind.HERO
    TipoImagen.Logo -> ArtworkKind.LOGO
}

/** Encuentra los programas de una carpeta: los de arriba y el principal de cada subcarpeta. */
internal object EscanerProgramas {
    /** «emu» → «Emu»; «my_game-x64» → «My game x64». */
    fun nombreBonito(base: String): String {
        val t = base.replace('_', ' ').replace('-', ' ').replace(Regex("\\s+"), " ").trim()
        return t.replaceFirstChar { it.titlecase(Locale.ROOT) }
    }

    /**
     * Los .exe sueltos de [dir] (las herramientas, como setup.exe, salen sin marcar) y, de cada subcarpeta, el que
     * más parece el programa (con el nombre de la carpeta). Los que ya están en tu biblioteca ([ya]) no salen.
     */
    fun escanear(dir: Path, ya: Set<String> = emptySet(), maximo: Int = 60): List<ProgramaAgregar> {
        if (!Files.isDirectory(dir)) return emptyList()
        fun yaEsta(p: Path) = p.toString().lowercase(Locale.ROOT) in ya
        val hijos = runCatching { Files.list(dir).use { s -> s.toList() } }.getOrDefault(emptyList()).sortedBy { it.fileName.toString().lowercase(Locale.ROOT) }
        val sueltos = hijos.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".exe", ignoreCase = true) && !yaEsta(it) }.map { exe ->
            val herramienta = ExeHeuristics.isTool(exe.fileName.toString())
            ProgramaAgregar(exe.toString(), nombreBonito(exe.nameWithoutExtension), exe.fileName.toString(), marcado = !herramienta, noEsJuego = herramienta)
        }
        val deCarpetas = hijos.filter { Files.isDirectory(it) }.take(300).mapNotNull { sub ->
            val exe = ExeHeuristics.pickMainExe(sub, sub.fileName.toString()) ?: return@mapNotNull null
            if (yaEsta(exe)) return@mapNotNull null
            ProgramaAgregar(exe.toString(), sub.fileName.toString(), exe.fileName.toString())
        }
        return (sueltos + deCarpetas).sortedWith(compareBy<ProgramaAgregar> { it.noEsJuego }.thenBy { it.nombre.lowercase(Locale.ROOT) }).take(maximo)
    }

    /**
     * Un ejecutable elegido a mano: con el nombre de su carpeta si es la suya (se parecen: «Hades II» y Hades2.exe),
     * si no con el suyo («mi_juego.exe» en «Cosas» → «Mi juego»).
     */
    fun elegido(exe: Path): ProgramaAgregar {
        val carpeta = exe.parent?.fileName?.toString()
        val base = exe.nameWithoutExtension
        fun n(t: String) = t.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
        val a = n(carpeta.orEmpty())
        val b = n(base)
        val prefijo = a.zip(b).takeWhile { (x, y) -> x == y }.count()
        val suya = a.isNotEmpty() && b.isNotEmpty() && (a.contains(b) || b.contains(a) || prefijo >= 4)
        return ProgramaAgregar(exe.toString(), if (suya) carpeta!! else nombreBonito(base), exe.fileName.toString())
    }
}

/** Lo que se dice de cada imagen: su tamaño y si se recorta. */
internal object OpcionesImagen {
    /** Ancho ÷ alto al que se adapta cada tipo (el logo no se recorta). */
    fun proporcion(t: TipoImagen): Float? = when (t) {
        TipoImagen.Portada -> 2f / 3f
        TipoImagen.Fondo -> 1920f / 620f
        TipoImagen.Logo -> null
    }

    private fun nombreProporcion(t: TipoImagen) = if (t == TipoImagen.Portada) "2:3" else "3:1"

    fun formatoAnimado(c: ImagenCandidata): String = when (c.url.substringBefore('?').substringAfterLast('.').lowercase(Locale.ROOT)) {
        "webp" -> "WebP"
        "png", "apng" -> "APNG"
        else -> "GIF"
    }

    fun seAdapta(c: ImagenCandidata): Boolean {
        val p = proporcion(c.tipo) ?: return true
        if (c.ancho <= 0 || c.alto <= 0) return true
        return abs(c.ancho.toFloat() / c.alto - p) / p <= 0.04f
    }

    /** «600×900 · Se adapta bien», «GIF · Recortado a 2:3 automáticamente». */
    fun detalle(c: ImagenCandidata): String {
        val ajuste = if (seAdapta(c)) "Se adapta bien" else "Recortado a ${nombreProporcion(c.tipo)} automáticamente"
        val antes = when {
            c.medio != MediaType.IMAGE -> formatoAnimado(c)
            c.ancho > 0 && c.alto > 0 -> "${c.ancho}×${c.alto}"
            c.local -> "Tu archivo"
            else -> null
        }
        return if (antes == null) ajuste else "$antes · $ajuste"
    }
}

/** ¿Existe una imagen? */
internal object BuscadorImagenes {
    fun existe(url: String): Boolean = runCatching { Http.request(url, method = "HEAD", timeoutMs = 8_000).status in 200..299 }.getOrDefault(false)
}

/**
 * Una edición de «Agregar juegos»: los ejecutables encontrados o elegidos y las imágenes de cada uno, que se buscan solas con su
 * nombre (el mismo [SelectorArte] de «Cambiar imagen»). Sigue abierta al cambiar de pestaña, hasta Agregar o Cancelar.
 * [claveSgdb]: la clave de SteamGridDB (o vacía).
 */
internal class EdicionAgregar(
    private val claveSgdb: () -> String,
    private val enLinea: Boolean = true,
    private val proveedor: ProveedorArte = ProveedorArteReal,
    private val alcance: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
) {
    val ui = EstadoAgregar()

    var programas by mutableStateOf<List<ProgramaAgregar>>(emptyList())
    var carpeta by mutableStateOf<String?>(null)
    var escaneando by mutableStateOf(false)
    /** Lo que elegiste para cada juego (por ruta). De lo que no elegiste se usa la primera que se encontró. */
    var elegidas by mutableStateOf<Map<String, Map<TipoImagen, ImagenCandidata>>>(emptyMap())
    /** Las imágenes tuyas de cada juego (por ruta). */
    private var propias by mutableStateOf<Map<String, List<ImagenCandidata>>>(emptyMap())
    /** Juegos que abren Lossless Scaling al jugar. */
    var lossless by mutableStateOf<Set<String>>(emptySet())
    /** El explorador de archivos abierto encima (null: ninguno). */
    var explorador by mutableStateOf<EstadoExplorador?>(null)

    /** Dónde se eligió lo último: ahí empieza el explorador. */
    var ultimaCarpeta: Path? = null

    val actual: ProgramaAgregar? get() = programas.getOrNull(ui.actual)
    val marcados: List<ProgramaAgregar> get() = programas.filter { it.marcado }

    /** El buscador de imágenes de cada juego y con qué nombre buscó. */
    private val selectores = HashMap<String, SelectorArte>()
    private var buscados by mutableStateOf<Map<String, String>>(emptyMap())
    private var cambiando: Job? = null

    fun cerrar() = alcance.cancel()

    private fun selector(ruta: String): SelectorArte = selectores.getOrPut(ruta) {
        SelectorArte({ juegoPara(ruta) }, claveSgdb, proveedor, alcance, guardar = { null }, enLinea = enLinea, hilo = hilo)
    }

    /** El juego como se busca en las tiendas: todavía no está en la biblioteca. */
    private fun juegoPara(ruta: String): Game? = (buscados[ruta] ?: programas.firstOrNull { it.ruta == ruta }?.nombre)?.takeIf { it.isNotBlank() }
        ?.let { Game(id = "agregar:$it", source = com.aio.juegos.motor.GameSource.MANUAL, sourceId = it, title = it) }

    fun escanear(dir: Path, ya: Set<String>) {
        escaneando = true
        carpeta = dir.toString()
        alcance.launch {
            val encontrados = withContext(hilo) { EscanerProgramas.escanear(dir, ya) }
            // los elegidos a mano se quedan; los de la carpeta se reemplazan
            val aMano = programas.filter { p -> !p.ruta.startsWith(dir.toString(), ignoreCase = true) && p.ruta !in encontrados.map { it.ruta } }
            programas = aMano + encontrados
            ui.actual = programas.indexOfFirst { it.marcado }.coerceAtLeast(0)
            escaneando = false
        }
    }

    fun agregarEjecutable(exe: Path) {
        val ruta = exe.toString()
        val i = programas.indexOfFirst { it.ruta.equals(ruta, ignoreCase = true) }
        if (i >= 0) {
            ui.actual = i
            if (!programas[i].marcado) marcar(i)
            return
        }
        if (programas.isEmpty()) carpeta = null
        programas = programas + EscanerProgramas.elegido(exe)
        ui.actual = programas.lastIndex
    }

    /** A en un juego de la lista: se ven sus imágenes; en el que ya se ve, se marca o se desmarca. */
    fun elegirPrograma(i: Int) { if (i == ui.actual) marcar(i) else { ui.actual = i; ui.tipo = TipoImagen.Portada } }

    fun marcar(i: Int) {
        val p = programas.getOrNull(i) ?: return
        programas = programas.toMutableList().also { it[i] = p.copy(marcado = !p.marcado) }
    }

    /** Con otro nombre, otras imágenes: se buscan al dejar de escribir. */
    fun cambiarNombre(t: String) {
        val ruta = actual?.ruta ?: return
        cambiarActual { it.copy(nombre = t) }
        cambiando?.cancel()
        cambiando = alcance.launch {
            delay(EsperaNombreMs)
            if (buscados[ruta]?.trim() == t.trim()) return@launch
            // las de la búsqueda de antes eran de otro juego; las tuyas se quedan
            elegidas = elegidas + (ruta to elegidas[ruta].orEmpty().filterValues { it.local })
            buscados = buscados + (ruta to t.trim())
            selector(ruta).olvidar()
            verImagenes()
        }
    }

    fun cambiarArgumentos(t: String) = cambiarActual { it.copy(argumentos = t) }

    private fun cambiarActual(f: (ProgramaAgregar) -> ProgramaAgregar) {
        val i = ui.actual
        val p = programas.getOrNull(i) ?: return
        programas = programas.toMutableList().also { it[i] = f(p) }
    }

    /** Busca (si no lo hizo) lo que se ve ahora: las imágenes de ese tipo del juego elegido. */
    fun verImagenes() {
        val p = actual ?: return
        if (p.ruta !in buscados) buscados = buscados + (p.ruta to p.nombre.trim())
        if (juegoPara(p.ruta) != null) selector(p.ruta).abrir(ui.tipo)
    }

    /** X: otras 10. */
    fun otrasImagenes() { actual?.let { if (juegoPara(it.ruta) != null) selector(it.ruta).otras(ui.tipo) } }

    /** Las imágenes para elegir del juego que se ve: primero las tuyas y luego las encontradas. */
    fun arte(): VistaArte {
        val ruta = actual?.ruta ?: return VistaArte()
        if (juegoPara(ruta) == null) return VistaArte(mensaje = "Escribe el nombre del juego para buscar sus imágenes.")
        val t = ui.tipo
        val s = selector(ruta)
        val v = s.vista(t)
        val tuyas = propias[ruta].orEmpty().filter { it.tipo == t }.map { OpcionArte(it.id, it.miniatura, "Tu archivo", OpcionesImagen.detalle(it), color = colorDe(it.id)) }
        val puesta = imagenDe(ruta, t)?.id
        return v.copy(opciones = (tuyas + v.opciones).take(SelectorArte.Cuantas).map { it.copy(enUso = it.id == puesta) })
    }

    private fun imagenDe(ruta: String, t: TipoImagen): ImagenCandidata? = elegidas[ruta]?.get(t) ?: selector(ruta).primera(t)

    /** Lo que se guarda para el juego [ruta]. Los tipos que no viste no están: a esos AIO les busca imagen al agregarlo. */
    fun imagenesDe(ruta: String): Map<TipoImagen, ImagenCandidata> = TipoImagen.entries.mapNotNull { t -> imagenDe(ruta, t)?.let { t to it } }.toMap()

    fun elegirImagen(id: String) {
        val ruta = actual?.ruta ?: return
        val c = propias[ruta].orEmpty().firstOrNull { it.id == id } ?: selector(ruta).candidata(ui.tipo, id) ?: return
        elegidas = elegidas + (ruta to (elegidas[ruta].orEmpty() + (ui.tipo to c)))
    }

    /** Una imagen tuya (GIF, PNG, JPG o WebP) para el tipo que se ve; queda elegida. */
    fun subir(archivo: Path) {
        val ruta = actual?.ruta ?: return
        val c = imagenMia(archivo, ui.tipo)
        propias = propias + (ruta to (listOf(c) + propias[ruta].orEmpty().filter { it.id != c.id }))
        elegirImagen(c.id)
    }

    /** Se puso la clave de SteamGridDB: se busca otra vez, ahora también ahí. */
    fun olvidarBusquedas() { selectores.values.forEach { it.olvidar() } }

    companion object {
        const val EsperaNombreMs = 900L

        /** Ancho y alto de una imagen (0 si no se puede leer). */
        fun tamanoDe(archivo: Path): Pair<Int, Int> = runCatching {
            javax.imageio.ImageIO.createImageInputStream(archivo.toFile()).use { entrada ->
                val lector = javax.imageio.ImageIO.getImageReaders(entrada).next()
                try {
                    lector.input = entrada
                    lector.getWidth(0) to lector.getHeight(0)
                } finally { lector.dispose() }
            }
        }.getOrElse {
            runCatching { org.jetbrains.skia.Image.makeFromEncoded(Files.readAllBytes(archivo)).let { it.width to it.height } }.getOrDefault(0 to 0)
        }
    }
}

/** Un archivo de tu PC como imagen para elegir. */
internal fun imagenMia(archivo: Path, t: TipoImagen): ImagenCandidata {
    val medio = MediaType.guess(archivo.toString())
    val (w, h) = EdicionAgregar.tamanoDe(archivo)
    return ImagenCandidata("local:$t:$archivo", archivo.toString(), archivo.toString(), t, if (medio == MediaType.VIDEO) MediaType.IMAGE else medio, w, h, "Tuya", local = true)
}

/** Guarda la imagen elegida junto a las demás del juego: «Buena» la deja del tamaño en que se usa; «Alta», original. */
internal object GuardarImagen {
    /** El tamaño en que se usa cada tipo (el logo cabe en él sin recortarse). */
    fun destino(t: TipoImagen): Pair<Int, Int> = when (t) {
        TipoImagen.Portada -> 600 to 900
        TipoImagen.Fondo -> 1920 to 620
        TipoImagen.Logo -> 800 to 400
    }

    fun guardar(c: ImagenCandidata, gameId: String, calidad: CalidadImagen, store: ArtworkStore): ArtworkRef {
        val kind = c.tipo.clase()
        val original = if (c.local) store.importFile(gameId, kind, Paths.get(c.url))
        else store.download(gameId, com.aio.juegos.motor.ArtworkCandidate(c.url, c.miniatura, kind, c.medio, c.ancho, c.alto, c.proveedor))
        val archivo = Paths.get(original.location)
        if (calidad == CalidadImagen.Alta) return original
        if (original.mediaType == MediaType.ANIMATED) {
            // GIF en bucle: se achica al tamaño en que se usa (y se recorta a 2:3 la portada) para ahorrar espacio
            if (archivo.toString().endsWith(".gif", ignoreCase = true)) {
                val (w, h) = destino(c.tipo)
                val salida = archivo.resolveSibling(archivo.nameWithoutExtension + "-ligero.gif")
                if (ComprimirGif.comprimir(archivo, salida, w, h, recortar = c.tipo != TipoImagen.Logo)) {
                    if (Files.size(salida) < Files.size(archivo)) {
                        Files.deleteIfExists(archivo)
                        return ArtworkRef(salida.toString(), MediaType.ANIMATED)
                    }
                    Files.deleteIfExists(salida)
                }
            }
            return original
        }
        val ajustada = ajustar(archivo, c.tipo) ?: return original
        Files.deleteIfExists(archivo)
        return ArtworkRef(ajustada.toString(), MediaType.IMAGE)
    }

    /**
     * Recorte inteligente: la portada a 2:3 y el fondo a 1920:620 (al centro) y lo que sobre de tamaño se reduce;
     * nunca se agranda. El logo solo se reduce. null si no se pudo leer (se queda la original).
     */
    fun ajustar(archivo: Path, t: TipoImagen): Path? = runCatching {
        val img = org.jetbrains.skia.Image.makeFromEncoded(Files.readAllBytes(archivo))
        val (dw, dh) = destino(t)
        val p = OpcionesImagen.proporcion(t)
        // el rectángulo de la original que se usa
        var sx = 0f; var sy = 0f; var sw = img.width.toFloat(); var sh = img.height.toFloat()
        if (p != null) {
            if (sw / sh > p) { val nw = sh * p; sx = (sw - nw) / 2f; sw = nw } else { val nh = sw / p; sy = (sh - nh) / 2f; sh = nh }
        }
        val escala = minOf(1f, minOf(dw / sw, dh / sh))
        val w = (sw * escala).toInt().coerceAtLeast(1)
        val h = (sh * escala).toInt().coerceAtLeast(1)
        val sup = org.jetbrains.skia.Surface.makeRasterN32Premul(w, h)
        sup.canvas.drawImageRect(
            img, org.jetbrains.skia.Rect.makeXYWH(sx, sy, sw, sh), org.jetbrains.skia.Rect.makeWH(w.toFloat(), h.toFloat()),
            org.jetbrains.skia.SamplingMode.MITCHELL, null, true,
        )
        val png = t == TipoImagen.Logo
        val datos = sup.makeImageSnapshot().encodeToData(if (png) org.jetbrains.skia.EncodedImageFormat.PNG else org.jetbrains.skia.EncodedImageFormat.JPEG, 90)
            ?: return@runCatching null
        val salida = archivo.resolveSibling(archivo.nameWithoutExtension + "-${w}x$h." + if (png) "png" else "jpg")
        Files.write(salida, datos.bytes)
        salida
    }.getOrNull()
}

/** Para guardar en el juego: los campos de imagen que eligió el usuario (no se cambian al volver a buscar). */
internal fun Game.conImagenes(imagenes: Map<TipoImagen, ArtworkRef>): Game {
    var arte = artwork
    var editados = userEdited
    imagenes.forEach { (t, ref) ->
        arte = arte.with(t.clase(), ref)
        editados = editados + Game.artworkField(t.clase())
    }
    return copy(artwork = arte, userEdited = editados)
}
