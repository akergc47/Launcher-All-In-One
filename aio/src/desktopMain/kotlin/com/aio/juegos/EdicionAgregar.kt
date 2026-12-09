package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.aio.juegos.motor.ArtworkKind
import com.aio.juegos.motor.ArtworkRef
import com.aio.juegos.motor.ArtworkStore
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.HowLongToBeat
import com.aio.juegos.motor.Http
import com.aio.juegos.motor.MediaType
import com.aio.juegos.motor.SteamGridDb
import com.aio.juegos.motor.SteamStoreArtwork
import com.aio.juegos.motor.tiendas.ExeHeuristics
import com.aio.juegos.motor.tiendas.SteamLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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

/** Cómo se presenta cada imagen: su insignia, lo que dice de su tamaño y si se recorta. */
internal object OpcionesImagen {
    private val Auto = Color(0xFF475569)
    private val Tienda = Color(0xFF1B2838)
    private val Animada = Color(0xFF2A2A2A)
    private val Hd = Color(0xFF2E6B5A)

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

    private fun esHd(c: ImagenCandidata) = when (c.tipo) {
        TipoImagen.Portada -> c.ancho >= 1200
        TipoImagen.Fondo -> c.ancho >= 3000
        TipoImagen.Logo -> c.ancho >= 1600
    }

    /** «Auto» la primera, «Tuya» las tuyas, el formato las animadas, «HD» las grandes y si no, de dónde viene. */
    fun insignia(c: ImagenCandidata, primera: Boolean): Pair<String, Color> = when {
        c.local -> "Tuya" to Auto
        primera -> "Auto" to Auto
        c.medio != MediaType.IMAGE -> formatoAnimado(c) to Animada
        esHd(c) -> "HD" to Hd
        c.proveedor == SteamGridDb.Provider -> "SGDB" to Tienda
        else -> c.proveedor to Tienda
    }

    /** Las que se ofrecen: sin animadas si están apagadas; la primera fija es «Auto» (las tuyas van antes). */
    fun opciones(candidatas: List<ImagenCandidata>, animadas: Boolean): List<OpcionImagen> {
        val visibles = candidatas.filter { animadas || it.medio == MediaType.IMAGE || it.local }
        val auto = visibles.firstOrNull { !it.local && it.medio == MediaType.IMAGE }?.id
        return visibles.map { c ->
            val (texto, color) = insignia(c, c.id == auto)
            OpcionImagen(c.id, texto, color, detalle(c), colorDe(c.id), c.miniatura)
        }
    }

    /** Las animadas se ofrecen en la portada si «Portada animada» está encendida y en el fondo con «Fondo animado». */
    fun animadasEn(t: TipoImagen, e: EstadoAgregar): Boolean = when (t) {
        TipoImagen.Portada -> e.portadaAnimada
        TipoImagen.Fondo -> e.fondoAnimado
        TipoImagen.Logo -> false
    }
}

/** Busca en Steam (sin clave) y en SteamGridDB (con tu clave) las imágenes de un programa por su nombre. */
internal object BuscadorImagenes {
    private fun existe(url: String): Boolean = runCatching { Http.request(url, method = "HEAD", timeoutMs = 8_000).status in 200..299 }.getOrDefault(false)

    fun buscar(nombre: String, claveSgdb: String): Map<TipoImagen, List<ImagenCandidata>> {
        val salida = TipoImagen.entries.associateWith { mutableListOf<ImagenCandidata>() }
        val steam = runCatching { SteamStoreArtwork.search(nombre).firstOrNull { HowLongToBeat.similarity(it.name, nombre) > 0.7 } }.getOrNull()
        if (steam != null) {
            val id = steam.id
            listOf(
                Triple(TipoImagen.Portada, SteamLibrary.coverUrl(id), 600 to 900),
                Triple(TipoImagen.Fondo, SteamLibrary.heroUrl(id), 1920 to 620),
                Triple(TipoImagen.Logo, SteamLibrary.logoUrl(id), 640 to 360),
            ).forEach { (t, url, tam) ->
                if (existe(url)) {
                    val mini = if (t == TipoImagen.Portada) SteamLibrary.coverUrlSmall(id) else url
                    salida.getValue(t) += ImagenCandidata("steam:$id:${t.name}", url, mini, t, MediaType.IMAGE, tam.first, tam.second, SteamStoreArtwork.Provider)
                }
            }
        }
        if (claveSgdb.isNotBlank()) {
            val sgdb = SteamGridDb(claveSgdb)
            val juego = steam?.let { runCatching { sgdb.gameIdForSteamApp(it.id) }.getOrNull() }
                ?: runCatching { sgdb.search(nombre).firstOrNull()?.id }.getOrNull()
            if (juego != null) {
                TipoImagen.entries.forEach { t ->
                    runCatching { sgdb.artwork(juego, t.clase(), animated = null) }.getOrDefault(emptyList())
                        .filter { it.mediaType != MediaType.VIDEO }
                        .take(24)
                        .forEach { a ->
                            salida.getValue(t) += ImagenCandidata("sgdb:${a.url}", a.url, a.thumbUrl, t, a.mediaType, a.width, a.height, SteamGridDb.Provider)
                        }
                }
            }
        }
        // las fijas primero (la primera es «Auto»), después las animadas
        return salida.mapValues { (_, l) -> l.sortedBy { if (it.medio == MediaType.IMAGE) 0 else 1 } }
    }
}

/**
 * Una edición de «Agregar»: los programas encontrados o elegidos, la cola para elegir sus imágenes y lo elegido.
 * Sigue abierta al cambiar de pestaña, hasta Guardar o Cancelar. [claveSgdb]: la clave de SteamGridDB (o vacía).
 */
internal class EdicionAgregar(private val claveSgdb: () -> String, private val enLinea: Boolean = true) {
    val ui = EstadoAgregar()
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var programas by mutableStateOf<List<ProgramaAgregar>>(emptyList())
    var carpeta by mutableStateOf<String?>(null)
    var escaneando by mutableStateOf(false)
    /** Las rutas en cola para elegir imágenes (null: todavía no se buscan). */
    var cola by mutableStateOf<List<String>?>(null)
    var posicion by mutableIntStateOf(0)
    /** Las imágenes de cada programa (por ruta), ya buscadas. */
    var candidatas by mutableStateOf<Map<String, Map<TipoImagen, List<ImagenCandidata>>>>(emptyMap())
    var buscando by mutableStateOf<Set<String>>(emptySet())
    /** Lo elegido de cada programa (por ruta); un programa omitido no está (se le buscan solas al agregarlo). */
    var elegidas by mutableStateOf<Map<String, Map<TipoImagen, ImagenCandidata>>>(emptyMap())
    /** Programas que abren Lossless Scaling al jugar. */
    var lossless by mutableStateOf<Set<String>>(emptySet())
    /** Aviso para quien mira (p. ej. «Marca al menos un programa»). */
    var aviso by mutableStateOf<String?>(null)

    val actual: ProgramaAgregar? get() = programas.getOrNull(ui.actual)
    val enCurso: String? get() = cola?.getOrNull(posicion)
    val terminado: Boolean get() = cola != null && posicion >= (cola?.size ?: 0)

    fun cerrar() = alcance.cancel()

    fun escanear(dir: Path, ya: Set<String>) {
        escaneando = true
        carpeta = dir.toString()
        alcance.launch {
            val encontrados = EscanerProgramas.escanear(dir, ya)
            withContext(Dispatchers.Main) {
                // los elegidos a mano se quedan; los de la carpeta se reemplazan
                val aMano = programas.filter { p -> !p.ruta.startsWith(dir.toString(), ignoreCase = true) && cola?.contains(p.ruta) != true && p.ruta !in encontrados.map { it.ruta } }
                programas = aMano + encontrados
                ui.actual = programas.indexOfFirst { it.marcado }.coerceAtLeast(0)
                escaneando = false
                actualizarEstados()
            }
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
        actualizarEstados()
    }

    fun marcar(i: Int) {
        val p = programas.getOrNull(i) ?: return
        programas = programas.toMutableList().also { it[i] = p.copy(marcado = !p.marcado) }
        actualizarEstados()
    }

    fun cambiarNombre(t: String) = cambiarActual { it.copy(nombre = t) }
    fun cambiarArgumentos(t: String) = cambiarActual { it.copy(argumentos = t) }

    private fun cambiarActual(f: (ProgramaAgregar) -> ProgramaAgregar) {
        val i = ui.actual
        val p = programas.getOrNull(i) ?: return
        programas = programas.toMutableList().also { it[i] = f(p) }
    }

    /** «Buscar portadas automáticamente»: la cola son los marcados que no tienen sus imágenes elegidas todavía. */
    fun buscarPortadas() {
        val marcados = programas.filter { it.marcado }.map { it.ruta }
        if (marcados.isEmpty()) {
            aviso = "Marca al menos un programa para buscar sus imágenes."
            return
        }
        val listos = cola.orEmpty().take(posicion).filter { it in marcados }
        val pendientes = marcados.filter { it !in listos }
        cola = listos + pendientes
        posicion = listos.size
        ui.reiniciarImagenes()
        enCurso?.let { cargar(it) }
        actualizarEstados()
    }

    private fun cargar(ruta: String) {
        if (ruta in candidatas || ruta in buscando || !enLinea) return
        val nombre = programas.firstOrNull { it.ruta == ruta }?.nombre ?: return
        buscando = buscando + ruta
        alcance.launch {
            val r = runCatching { BuscadorImagenes.buscar(nombre, claveSgdb()) }.getOrDefault(emptyMap())
            withContext(Dispatchers.Main) {
                // las que subiste mientras se buscaba se quedan adelante
                val propias = candidatas[ruta].orEmpty().mapValues { (_, l) -> l.filter { it.local } }
                candidatas = candidatas + (ruta to TipoImagen.entries.associateWith { t -> propias[t].orEmpty() + r[t].orEmpty() })
                buscando = buscando - ruta
                actualizarEstados()
            }
        }
    }

    /** Las opciones del tipo que se ve ahora, para el programa en curso. */
    fun opcionesActuales(): List<OpcionImagen> {
        val ruta = enCurso ?: return emptyList()
        val l = candidatas[ruta]?.get(ui.tipo).orEmpty()
        return OpcionesImagen.opciones(l, OpcionesImagen.animadasEn(ui.tipo, ui))
    }

    /** «+ Subir GIF»: una imagen tuya (GIF, PNG, JPG o WebP) para el tipo que se ve; queda elegida. */
    fun subir(archivo: Path) {
        val ruta = enCurso ?: return
        val t = ui.tipo
        val medio = MediaType.guess(archivo.toString())
        val (w, h) = tamanoDe(archivo)
        val c = ImagenCandidata("local:$archivo", archivo.toString(), archivo.toString(), t, if (medio == MediaType.VIDEO) MediaType.IMAGE else medio, w, h, "Tuya", local = true)
        val actuales = candidatas[ruta].orEmpty()
        candidatas = candidatas + (ruta to (actuales + (t to (listOf(c) + actuales[t].orEmpty().filter { it.id != c.id }))))
        ui.elegidas = ui.elegidas + (t to c.id)
        ui.lote = 0
    }

    /** «Guardar y siguiente»: lo elegido de cada tipo (o «Auto») queda para este programa y sigue el siguiente. */
    fun guardarYSiguiente() {
        val ruta = enCurso ?: return
        val todas = candidatas[ruta].orEmpty()
        val elegido = TipoImagen.entries.mapNotNull { t ->
            val opciones = OpcionesImagen.opciones(todas[t].orEmpty(), OpcionesImagen.animadasEn(t, ui))
            val id = ui.elegidas[t]?.takeIf { i -> opciones.any { it.id == i } } ?: opciones.firstOrNull()?.id
            todas[t].orEmpty().firstOrNull { it.id == id }?.let { t to it }
        }.toMap()
        elegidas = elegidas + (ruta to elegido)
        avanzar()
    }

    /** «Omitir» (X): sin elegir; al agregarlo, AIO le busca sus imágenes solo. */
    fun omitir() {
        val ruta = enCurso ?: return
        elegidas = elegidas - ruta
        avanzar()
    }

    private fun avanzar() {
        posicion += 1
        ui.reiniciarImagenes()
        enCurso?.let { r ->
            cargar(r)
            programas.indexOfFirst { it.ruta == r }.takeIf { it >= 0 }?.let { ui.actual = it }
        }
        actualizarEstados()
    }

    /** Lista (ya tiene sus imágenes o se están eligiendo con opciones ya encontradas) o Pendiente; sin marcar, nada. */
    private fun actualizarEstados() {
        val c = cola.orEmpty()
        programas = programas.map { p ->
            val i = c.indexOf(p.ruta)
            val estado = when {
                !p.marcado -> null
                i in 0 until posicion -> EstadoPrograma.Lista
                i == posicion && p.ruta in candidatas -> EstadoPrograma.Lista
                else -> EstadoPrograma.Pendiente
            }
            if (p.estado == estado) p else p.copy(estado = estado)
        }
    }

    /** Lo que dibuja la pestaña. */
    fun datos(cache: String): DatosAgregar {
        val c = cola
        val ruta = enCurso
        val enCola = when {
            c == null -> null
            ruta == null -> "Listo: ${c.size} ${if (c.size == 1) "programa" else "programas"} con sus imágenes"
            else -> "${programas.firstOrNull { it.ruta == ruta }?.nombre ?: ""} · ${posicion + 1} de ${c.size} en cola"
        }
        val opciones = opcionesActuales()
        val avisoOpciones = when {
            terminado -> "Ya elegiste las imágenes de todos. Elige Guardar (arriba) para agregarlos a tu biblioteca."
            ruta != null && ruta in buscando -> "Buscando imágenes de ${programas.firstOrNull { it.ruta == ruta }?.nombre.orEmpty()}…"
            !enLinea -> "Sin internet: elige «+ Subir GIF» para usar una imagen tuya."
            opciones.isEmpty() -> "No encontramos imágenes con este nombre. Corrige el nombre a la izquierda, sube una tuya o elige Omitir."
            else -> null
        }
        return DatosAgregar(programas, carpeta, enCola, if (terminado) emptyList() else opciones, cache, aviso = avisoOpciones, siguiente = !terminado)
    }

    companion object {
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
