package com.aio.musica.motor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aio.datos.Rutas
import com.aio.musica.AjustesMusica
import com.aio.musica.ArtistaRef
import com.aio.musica.BusquedaRelacionada
import com.aio.musica.CancionMusica
import com.aio.musica.CargaMusica
import com.aio.musica.ColaMusica
import com.aio.musica.CoincidenciaLetra
import com.aio.musica.ElementoLiberable
import com.aio.musica.EspacioMusica
import com.aio.musica.EstadoDescarga
import com.aio.musica.EstadoSonido
import com.aio.musica.FiltroBiblioteca
import com.aio.musica.FiltroBuscarMusica
import com.aio.musica.FuenteLetra
import com.aio.musica.ImportacionMusica
import com.aio.musica.LetraEncontrada
import com.aio.musica.LetraMusica
import com.aio.musica.LineaLetra
import com.aio.musica.MotorMusica
import com.aio.musica.OrigenCancion
import com.aio.musica.PlaylistInternet
import com.aio.musica.PorRevisar
import com.aio.musica.RefColeccion
import com.aio.musica.Repetir
import com.aio.musica.ResultadoAlbum
import com.aio.musica.SalidaAudio
import com.aio.musica.ServiciosMusica
import com.aio.musica.TarjetaMusica
import com.aio.musica.TipoColeccion
import com.aio.musica.TipoLiberar
import com.aio.musica.VistaAjustesMusica
import com.aio.musica.VistaArtistaMusica
import com.aio.musica.VistaBibliotecaMusica
import com.aio.musica.VistaBuscarMusica
import com.aio.musica.VistaColeccionMusica
import com.aio.musica.VistaInicioMusica
import com.aio.musica.VistaLetrasMusica
import com.aio.musica.VistaReproduccion
import com.aio.musica.escribirLrc
import com.aio.musica.fragmentoCon
import com.aio.musica.leerLetra
import com.aio.musica.lineaEn
import com.aio.musica.normalizar
import com.aio.musica.tamanoLegible
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * El motor de Música de la app: YouTube Music (NewPipeExtractor), «En mi PC» (jaudiotagger), letras de LRCLIB,
 * descargas sin recomprimir y el audio con [reproductor] (libmpv). Guarda todo en «musica/» de los datos de AIO
 * ([Rutas.datos]): Me gusta, playlists, historial, ajustes, letras de lo que no está descargado y la caché.
 *
 * [enLinea] false (pruebas): no va a internet.
 */
class MotorMusicaReal(
    private val reproductor: Reproductor,
    private val carpetaDatos: File = File(Rutas.datos, "musica"),
    private val enLinea: Boolean = true,
    /** De dónde salen las recomendaciones del Inicio; null (pruebas sin internet): no hay. */
    fuenteRecomendaciones: FuenteRecomendaciones? = if (enLinea) FuentePublica else null,
    /** Busca una canción en YouTube Music (para las de las recomendaciones). */
    private val buscarCancion: (String) -> List<CancionMusica> = YouTubeMusica::buscarCanciones,
    /** De dónde sale el álbum de una canción que no lo dice; null (sin internet): no se busca. */
    private val fuenteAlbum: FuenteAlbum? = if (enLinea) FuenteAlbumPublica else null,
    /** Lo más que se espera al buscarlo. */
    private val esperaAlbumMs: Long = 20_000,
) : MotorMusica {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val almacen = AlmacenMusica(carpetaDatos)
    private val candado = Any()
    private var datos by mutableStateOf(almacen.cargar())
    private val pc = EnMiPc(carpetaDatos)
    private var archivosPc by mutableStateOf(pc.cargarIndice())
    private var buscandoPc by mutableStateOf(false)
    private val descargas = mutableStateMapOf<String, EstadoDescarga>()
    /** Cuánto lleva (0..100) cada canción que se está bajando; solo cambia al cambiar el porcentaje. */
    private val progresos = mutableStateMapOf<String, Int>()
    private val cola = ColaMusica()
    private var vista by mutableStateOf(VistaReproduccion(volumen = datos.ajustes.volumen))
    private var importacion by mutableStateOf<ImportacionMusica?>(null)
    private var servicios = ServiciosMusica()
    /** Cambia con cada descarga o borrado (para volver a medir el espacio). */
    private var versionDisco by mutableStateOf(0)

    // lo que viene de internet, por id
    private val listasYt = mutableStateMapOf<String, ListaYt>()
    private val artistasYt = mutableStateMapOf<String, ArtistaYt>()
    private val errores = mutableStateMapOf<String, String>()
    private val busquedas = mutableStateMapOf<String, VistaBuscarMusica>()
    private val relacionadasListas = mutableStateMapOf<String, VistaColeccionMusica>()
    private val letras = mutableStateMapOf<String, LetraMusica>()
    private val sinLetra = mutableStateMapOf<String, String>()
    /** Los álbumes que ya se buscaron para «Ir a álbum» (o se están buscando), por canción. */
    private val albumes = ConcurrentHashMap<String, Deferred<ResultadoAlbum>>()
    private val audios = ConcurrentHashMap<String, Pair<AudioResuelto, Long>>()

    private val generacion = AtomicLong(0)
    private var trabajoSonido: Job? = null
    private val canalDescargas = Channel<CancionMusica>(Channel.UNLIMITED)
    private val cancelarDescargas = AtomicBoolean(false)
    private var guardado: Job? = null
    /** Ya se avisó a las reglas que suena tu música (para no avisar dos veces). */
    private var avisadoSonando = false
    private var reintentado: String? = null

    // las recomendaciones del Inicio: se ven las guardadas y se cambian al volver a abrir Música
    private val recomendaciones = fuenteRecomendaciones?.let { Recomendaciones(carpetaDatos, it) }
    private var sugeridas by mutableStateOf(recomendaciones?.cargar() ?: RecomendacionesGuardadas())
    private var actualizandoSugeridas by mutableStateOf(false)
    private var falloSugeridas by mutableStateOf(false)
    /** Cuántas veces se han pedido desde que se abrió AIO. */
    private var vueltaSugeridas = 0

    override fun alAbrirMusica() {
        val r = recomendaciones ?: return
        if (actualizandoSugeridas) return
        val perfil = PerfilMusica.de(datos)
        val ahora = System.currentTimeMillis()
        if (vueltaSugeridas > 0 && !falloSugeridas && perfil.firma == sugeridas.firma && ahora - sugeridas.fecha in 0 until Recomendaciones.VigenciaMs) return
        // con el día adelante, para que al abrir AIO otra vez no salgan los mismos artistas
        val vuelta = (ahora / 86_400_000L).toInt() * 7 + vueltaSugeridas++
        actualizandoSugeridas = true
        alcance.launch {
            val antes = sugeridas.estantes
            val nuevas = runCatching {
                // sin nada guardado se muestran conforme llegan; si ya hay, cambian juntas al final para no mover lo que ves
                r.armar(perfil, vuelta, antes) { l -> if (antes.isEmpty()) sugeridas = sugeridas.copy(estantes = l) }
            }.getOrNull()
            withContext(Dispatchers.Main) {
                falloSugeridas = nuevas == null
                if (nuevas != null) { sugeridas = RecomendacionesGuardadas(System.currentTimeMillis(), perfil.firma, nuevas); alcance.launch { r.guardar(sugeridas) } }
                actualizandoSugeridas = false
            }
        }
    }

    /** El video de [c] en YouTube Music. Una canción de las recomendaciones se busca por su título y su artista la primera vez. */
    private fun videoDe(c: CancionMusica): String {
        (c.videoId ?: datos.canciones[c.id]?.cancion?.video)?.let { return it }
        val (hallada, _) = ImportarPlaylist.emparejar(PistaExterna(c.titulo, c.artista, c.duracionSeg), buscarCancion)
        val v = hallada?.takeIf { ImportarPlaylist.puntaje(PistaExterna(c.titulo, c.artista, c.duracionSeg), it) >= 3.0 }?.videoId
            ?: throw IllegalStateException("No se encontró esta canción en YouTube Music.")
        recordar(c.copy(video = v))
        return v
    }

    val carpetaMusica: File get() = File(datos.ajustes.carpeta.ifBlank { File(System.getProperty("user.home"), "Music${File.separator}AIO").path })
    private val carpetaLetras get() = File(carpetaDatos, "letras")

    init {
        reproductor.oyente = object : OyenteReproductor {
            override fun alAvanzar(posicionMs: Long, duracionMs: Long, enPausa: Boolean, cargando: Boolean) {
                val v = vista
                if (v.actual == null || v.estado == EstadoSonido.Detenido) return
                val estado = when {
                    enPausa -> EstadoSonido.EnPausa
                    cargando -> EstadoSonido.Cargando
                    else -> EstadoSonido.Sonando
                }
                vista = v.copy(
                    posicionMs = posicionMs, duracionMs = if (duracionMs > 0) duracionMs else v.duracionMs, estado = estado,
                    lineaLetra = renglonDe(v.actual.id, posicionMs),
                )
            }

            // la cola se toca solo desde el hilo de la interfaz
            override fun alTerminar() { alcance.launch(Dispatchers.Main) { terminoCancion() } }

            override fun alFallar(mensaje: String) { alcance.launch(Dispatchers.Main) { falloCancion(mensaje) } }
        }
        reproductor.volumen(datos.ajustes.volumen)
        reproductor.normalizar(datos.ajustes.normalizar)
        if (datos.ajustes.salidaAudio != "auto") reproductor.salida(datos.ajustes.salidaAudio)
        restaurarCola()
        alcance.launch { trabajarDescargas() }
        alcance.launch {
            limpiezaAutomatica()
            if (datos.ajustes.buscarPcAlIniciar && datos.ajustes.carpetasPc.isNotEmpty()) buscarEnPcAhora()
            if (enLinea && datos.ajustes.mantenerMeGusta) descargar(datos.meGusta.mapNotNull { cancion(it) })
        }
    }

    // ───────────── Datos ─────────────

    private fun cambiar(f: (DatosMusica) -> DatosMusica) {
        synchronized(candado) { datos = f(datos) }
        guardado?.cancel()
        guardado = alcance.launch { delay(800); runCatching { almacen.guardar(datos) } }
    }

    /** Lo que se sabe de [id] (con su estado de descarga y su portada guardada). */
    private fun cancion(id: String): CancionMusica? {
        val g = datos.canciones[id]
        val base = g?.cancion ?: archivosPc.firstOrNull { it.cancion.id == id }?.cancion ?: return null
        return conEstado(base)
    }

    private fun conEstado(c: CancionMusica): CancionMusica {
        val g = datos.canciones[c.id]
        val descargada = g?.archivo != null
        val estado = descargas[c.id] ?: if (descargada) EstadoDescarga.Descargada else EstadoDescarga.No
        return c.copy(
            descarga = if (c.origen == OrigenCancion.MiPc) EstadoDescarga.No else estado,
            progreso = if (estado == EstadoDescarga.Bajando) progresos[c.id] ?: 0 else 0,
            letraGuardada = c.letraGuardada || g?.letraArchivo != null,
            portada = g?.portadaArchivo?.takeIf { File(it).isFile } ?: c.portada ?: g?.cancion?.portada,
            album = c.album ?: g?.cancion?.album, albumId = c.albumId ?: g?.cancion?.albumId,
            genero = c.genero ?: g?.cancion?.genero, video = c.video ?: g?.cancion?.video,
        )
    }

    /** Guarda los datos de [c] (si no estaban) sin perder lo que ya se sabía. */
    private fun recordar(c: CancionMusica, f: (CancionGuardada) -> CancionGuardada = { it }) = cambiar { d ->
        val previo = d.canciones[c.id]
        val nueva = previo?.copy(cancion = mezclar(previo.cancion, c)) ?: CancionGuardada(c.copy(descarga = EstadoDescarga.No))
        d.copy(canciones = d.canciones + (c.id to f(nueva)))
    }

    private fun mezclar(viejo: CancionMusica, nuevo: CancionMusica) = viejo.copy(
        titulo = nuevo.titulo.ifBlank { viejo.titulo },
        artistas = nuevo.artistas.ifEmpty { viejo.artistas }.let { a -> if (a.any { it.id != null }) a else viejo.artistas.ifEmpty { a } },
        album = nuevo.album ?: viejo.album, albumId = nuevo.albumId ?: viejo.albumId,
        duracionSeg = if (nuevo.duracionSeg > 0) nuevo.duracionSeg else viejo.duracionSeg,
        portada = viejo.portada ?: nuevo.portada, anio = nuevo.anio ?: viejo.anio, genero = nuevo.genero ?: viejo.genero, video = nuevo.video ?: viejo.video,
        descarga = EstadoDescarga.No,
    )

    private fun restaurarCola() {
        val canciones = datos.ultimaCola.mapNotNull { cancion(it) }
        if (canciones.isEmpty()) return
        cola.poner(canciones, datos.ultimoIndice.coerceIn(canciones.indices), enAleatorio = false)
        val a = cola.actual ?: return
        val pos = datos.canciones[a.id]?.posicionMs ?: 0
        vista = vista.copy(actual = a, estado = EstadoSonido.Detenido, posicionMs = pos, duracionMs = a.duracionSeg * 1000L, cola = cola.cola, indice = cola.indice)
    }

    private fun publicarCola() {
        vista = vista.copy(cola = cola.cola, indice = cola.indice, aleatorio = cola.aleatorio, repetir = cola.repetir, desde = cola.desde)
        cambiar { it.copy(ultimaCola = cola.cola.map { c -> c.id }.take(500), ultimoIndice = cola.indice) }
    }

    // ───────────── Sonido ─────────────

    private fun avisarSonando() {
        if (avisadoSonando) return
        avisadoSonando = true
        servicios.alEmpezarMusica()
    }

    private fun avisarPausa() {
        if (!avisadoSonando) return
        avisadoSonando = false
        servicios.alPausarMusica()
    }

    /** Hace sonar [c] desde [inicioMs]: archivo descargado o de tu PC, o el audio de YouTube Music. */
    private fun sonar(c: CancionMusica, inicioMs: Long = 0) {
        val gen = generacion.incrementAndGet()
        trabajoSonido?.cancel()
        reintentado = null
        vista = vista.copy(
            actual = c, estado = EstadoSonido.Cargando, posicionMs = inicioMs, duracionMs = c.duracionSeg * 1000L,
            cola = cola.cola, indice = cola.indice, aleatorio = cola.aleatorio, repetir = cola.repetir, desde = cola.desde,
            lineaLetra = null, error = null,
        )
        publicarCola()
        avisarSonando()
        trabajoSonido = alcance.launch {
            // la primera vez se carga libmpv: nunca en el hilo de la interfaz
            if (!reproductor.disponible) {
                if (generacion.get() == gen) withContext(Dispatchers.Main) {
                    vista = vista.copy(estado = EstadoSonido.EnPausa, error = "No se encontró libmpv: Música no puede sonar en esta compilación.")
                    servicios.aviso("No se encontró libmpv para el audio.")
                    avisarPausa()
                }
                return@launch
            }
            val fuente = runCatching { fuenteDe(c) }.getOrElse { e ->
                if (generacion.get() == gen) withContext(Dispatchers.Main) { falloCancion(e.message ?: "No se pudo abrir la canción.") }
                return@launch
            }
            if (generacion.get() != gen) return@launch
            reproductor.abrir(fuente.first, fuente.second, inicioMs)
            alcance.launch { repararPortada(c) }
            recordar(c) { g -> g.copy(reproducciones = g.reproducciones + 1, ultimaEscucha = System.currentTimeMillis()) }
            cambiar { d -> d.copy(historial = (listOf(Escucha(c.id, System.currentTimeMillis())) + d.historial).take(1000)) }
            cargarLetra(c)
        }
    }

    /** Las portadas guardadas que ya se revisaron (una vez por sesión cada una). */
    private val portadasRevisadas = ConcurrentHashMap.newKeySet<String>()

    /**
     * Las canciones bajadas antes guardaron la portada de 120 px de la búsqueda, que en grande se ve borrosa: al sonar se cambia
     * una sola vez por la de 600 px. Solo lee el encabezado de la guardada; sin internet no hace nada.
     */
    private fun repararPortada(c: CancionMusica) {
        if (!enLinea) return
        val g = datos.canciones[c.id] ?: return
        val ruta = g.portadaArchivo ?: return
        val remota = g.cancion.portada?.takeIf { it.startsWith("http", true) } ?: return
        if (!portadasRevisadas.add(ruta)) return
        val f = File(ruta)
        if (!f.isFile || ArchivosMusica.ladoDe(f) >= 400) return
        if (ArchivosMusica.guardarPortadaWebp(remota, f) && ArchivosMusica.ladoDe(f) >= 400) {
            alcance.launch(Dispatchers.Main) { com.aio.ui.olvidarArchivo(ruta) }
        }
    }

    /** La dirección o ruta del audio de [c] y sus cabeceras. */
    private fun fuenteDe(c: CancionMusica): Pair<String, Map<String, String>> {
        datos.canciones[c.id]?.archivo?.let { if (File(it).isFile) return it to emptyMap() }
        if (c.origen == OrigenCancion.MiPc) {
            val f = File(c.id.removePrefix("pc:"))
            if (!f.isFile) throw IllegalStateException("No se encontró el archivo ${f.name} en tu PC.")
            return f.absolutePath to emptyMap()
        }
        if (!enLinea) throw IllegalStateException("Sin conexión: esta canción no está descargada.")
        val a = audioDe(c)
        return a.url to a.cabeceras
    }

    /** El audio resuelto (se guarda 4 h: las direcciones de YouTube vencen en unas 6). */
    private fun audioDe(c: CancionMusica, otraVez: Boolean = false): AudioResuelto {
        val clave = c.id + ":" + datos.ajustes.calidad
        if (!otraVez) audios[clave]?.let { (a, t) -> if (System.currentTimeMillis() - t < 4 * 3600_000L) return a }
        val a = YouTubeMusica.resolverAudio(videoDe(c), datos.ajustes.calidad)
        audios[clave] = a to System.currentTimeMillis()
        // lo que trae la página (duración, género) completa lo que se sabía
        // (una de las recomendaciones conserva su título y sus artistas: los del video suelen traer de más)
        val delVideo = if (c.id.startsWith("yt:")) a.cancion else a.cancion.copy(titulo = c.titulo, artistas = c.artistas)
        recordar(mezclar(c, delVideo.copy(portada = c.portada ?: a.cancion.portada)))
        return a
    }

    private suspend fun terminoCancion() {
        val actual = vista.actual
        if (actual != null) recordar(actual) { it.copy(posicionMs = 0) }
        val siguiente = cola.siguiente(automatico = true)
        if (siguiente != null) { sonar(siguiente); return }
        // se acabó la cola: con «Reproducción automática» siguen canciones parecidas
        if (datos.ajustes.reproduccionAutomatica && enLinea && actual != null) {
            val mas = withContext(Dispatchers.IO) { runCatching { similaresA(actual) }.getOrDefault(emptyList()) }
                .filter { c -> cola.cola.none { it.id == c.id } }.take(25)
            if (mas.isNotEmpty()) {
                cola.agregar(mas, despues = false)
                cola.siguiente()?.let { sonar(it); return }
            }
        }
        vista = vista.copy(estado = EstadoSonido.Detenido, posicionMs = 0)
        avisarPausa()
    }

    private suspend fun falloCancion(mensaje: String) {
        val c = vista.actual ?: return
        // una dirección vencida: se pide otra una vez
        if (c.origen == OrigenCancion.YouTube && datos.canciones[c.id]?.archivo == null && reintentado != c.id && enLinea) {
            reintentado = c.id
            val pos = vista.posicionMs
            val a = withContext(Dispatchers.IO) { runCatching { audioDe(c, otraVez = true) }.getOrNull() }
            if (a != null) { reproductor.abrir(a.url, a.cabeceras, pos); return }
        }
        servicios.aviso("«${c.titulo}»: $mensaje")
        vista = vista.copy(error = mensaje)
        // sigue con la siguiente (si no, se detiene)
        delay(400)
        val siguiente = cola.siguiente()
        if (siguiente != null && siguiente.id != c.id) sonar(siguiente)
        else { vista = vista.copy(estado = EstadoSonido.Detenido); avisarPausa() }
    }

    override fun reproducir(canciones: List<CancionMusica>, desde: Int, aleatorio: Boolean, origen: RefColeccion?) {
        if (canciones.isEmpty()) return
        cola.poner(canciones.map(::conEstado), desde, aleatorio, origen)
        origen?.let { recordarLista(it) }
        cola.actual?.let { sonar(it) }
    }

    override fun reproducirColeccion(ref: RefColeccion, aleatorio: Boolean) {
        alcance.launch {
            val canciones = cancionesDe(ref)
            if (canciones.isEmpty()) { servicios.aviso("«${ref.titulo}» no tiene canciones."); return@launch }
            withContext(Dispatchers.Main) { reproducir(canciones, if (aleatorio) canciones.indices.random() else 0, aleatorio, ref) }
        }
    }

    /** Las canciones de una lista (la carga de internet si hace falta). */
    private fun cancionesDe(ref: RefColeccion): List<CancionMusica> = when (ref.tipo) {
        TipoColeccion.MeGusta -> datos.meGusta.mapNotNull { cancion(it) }
        TipoColeccion.Descargas -> descargadas()
        TipoColeccion.EnMiPc -> pcOrdenado()
        TipoColeccion.Playlist -> datos.playlists.firstOrNull { it.id == ref.id }?.canciones?.mapNotNull { cancion(it) }.orEmpty()
        TipoColeccion.Album, TipoColeccion.PlaylistInternet -> if (esAlbumPc(ref)) cancionesDeAlbumPc(ref) else (listasYt[ref.id] ?: runCatching { YouTubeMusica.lista(ref.id).also { listasYt[ref.id] = it } }.getOrNull())
            ?.canciones?.map(::conEstado).orEmpty()
        TipoColeccion.Artista -> (artistasYt[ref.id] ?: runCatching { YouTubeMusica.artista(ref.id).also { artistasYt[ref.id] = it } }.getOrNull())?.populares.orEmpty()
        TipoColeccion.Relacionadas -> if (ref.id == "top") masEscuchadas() else relacionadasListas[ref.id]?.canciones.orEmpty()
    }

    override fun agregarACola(canciones: List<CancionMusica>, siguiente: Boolean) {
        val vacia = cola.cola.isEmpty()
        cola.agregar(canciones.map(::conEstado), siguiente)
        publicarCola()
        if (vacia) cola.actual?.let { sonar(it) }
    }

    override fun agregarColeccionACola(ref: RefColeccion, siguiente: Boolean) {
        alcance.launch {
            val canciones = cancionesDe(ref)
            withContext(Dispatchers.Main) { agregarACola(canciones, siguiente) }
        }
    }

    override fun agregarColeccionAPlaylist(ref: RefColeccion, playlistId: String?) {
        alcance.launch {
            val canciones = cancionesDe(ref)
            if (playlistId == null) crearPlaylist(ref.titulo.ifBlank { "Mi playlist" }, canciones) else agregarAPlaylist(playlistId, canciones)
        }
    }

    override fun alternarPausa() = if (vista.sonando) pausar() else reanudar()

    override fun pausar() {
        if (vista.actual == null || vista.estado == EstadoSonido.EnPausa || vista.estado == EstadoSonido.Detenido) return
        reproductor.pausar(true)
        vista = vista.copy(estado = EstadoSonido.EnPausa)
        // guarda el lugar (para seguir aunque se cierre AIO)
        vista.actual?.let { a -> recordar(a) { it.copy(posicionMs = vista.posicionMs) } }
        avisarPausa()
    }

    override fun reanudar() {
        val a = vista.actual ?: return
        if (vista.estado == EstadoSonido.Detenido) { sonar(a, vista.posicionMs); return }
        reproductor.pausar(false)
        vista = vista.copy(estado = EstadoSonido.Sonando)
        avisarSonando()
    }

    override fun siguiente() {
        val s = cola.siguiente()
        if (s != null) sonar(s) else { reproductor.detener(); vista = vista.copy(estado = EstadoSonido.Detenido, posicionMs = 0); avisarPausa() }
    }

    override fun anterior() {
        if (vista.posicionMs > 3000) { irA(0); return }
        cola.anterior()?.let { sonar(it) }
    }

    override fun irA(ms: Long) {
        val d = vista.duracionMs
        val m = if (d > 0) ms.coerceIn(0, d) else ms.coerceAtLeast(0)
        vista = vista.copy(posicionMs = m)
        if (vista.estado == EstadoSonido.Detenido) return
        reproductor.irA(m)
    }

    override fun adelantar(segundos: Int) = irA(vista.posicionMs + segundos * 1000L)

    override fun cambiarVolumen(volumen: Int) {
        val v = volumen.coerceIn(0, 100)
        reproductor.volumen(v)
        vista = vista.copy(volumen = v)
        cambiar { it.copy(ajustes = it.ajustes.copy(volumen = v)) }
    }

    override fun alternarSilencio() {
        val s = !vista.silencio
        reproductor.silencio(s)
        vista = vista.copy(silencio = s)
    }

    override fun alternarAleatorio() { cola.alternarAleatorio(); publicarCola() }

    override fun cambiarRepetir() {
        cola.repetir = Repetir.entries[(cola.repetir.ordinal + 1) % Repetir.entries.size]
        publicarCola()
    }

    override fun detener() {
        vista.actual?.let { a -> recordar(a) { it.copy(posicionMs = vista.posicionMs) } }
        generacion.incrementAndGet()
        reproductor.detener()
        cola.vaciar()
        vista = VistaReproduccion(volumen = vista.volumen, silencio = vista.silencio)
        publicarCola()
        avisarPausa()
    }

    override fun reproducirDeCola(indice: Int) { cola.irA(indice)?.let { sonar(it) } }

    override fun quitarDeCola(indice: Int) {
        val eraActual = indice == cola.indice
        cola.quitar(indice)
        publicarCola()
        if (eraActual) cola.actual?.let { sonar(it) } ?: detener()
    }

    override fun moverEnCola(desde: Int, hasta: Int) { cola.mover(desde, hasta); publicarCola() }
    override fun limpiarCola() { cola.limpiarSiguientes(); publicarCola() }

    // ───────────── Letras ─────────────

    private fun archivoLetraPara(c: CancionMusica): File {
        datos.canciones[c.id]?.archivo?.let { return ArchivosMusica.letraJunto(File(it)) }
        val nombre = if (c.origen == OrigenCancion.MiPc) "pc-" + Integer.toHexString(c.id.hashCode()) else c.id.removePrefix("yt:").replace(':', '-')
        return File(carpetaLetras, ArchivosMusica.nombreSeguro("$nombre.lrc"))
    }

    /** La letra de [c]: la guardada, la del archivo de tu PC o la de LRCLIB (y la guarda). null si no hay. */
    private fun obtenerLetra(c: CancionMusica, buscarEnRed: Boolean = true): LetraMusica? {
        val g = datos.canciones[c.id]
        val desfase = g?.desfaseMs ?: 0
        g?.letraArchivo?.let { File(it) }?.takeIf { it.isFile }?.let { f ->
            val l = leerLetra(f.readText())
            val fuente = if (g.letraManual != null) FuenteLetra.Elegida else FuenteLetra.Guardada
            if (l.lineas.isNotEmpty()) return LetraMusica(c.id, l.lineas, l.sincronizada, l.porPalabra, fuente, desfase)
        }
        // la que elegiste a mano (sin descargar): se pide por su número cada vez que suena, sin guardarla
        val manual = g?.letraManual
        if (manual != null && buscarEnRed && enLinea) {
            ClienteLrclib.porId(manual)?.let { l -> return LetraMusica(c.id, l.lineas, l.sincronizada, l.porPalabra, FuenteLetra.Elegida, desfase) }
        }
        if (c.origen == OrigenCancion.MiPc) {
            archivosPc.firstOrNull { it.cancion.id == c.id }?.letra?.let { t ->
                val l = leerLetra(t)
                if (l.lineas.isNotEmpty()) return LetraMusica(c.id, l.lineas, l.sincronizada, l.porPalabra, FuenteLetra.Archivo, desfase)
            }
        }
        if (!buscarEnRed || !enLinea) return null
        val l = ClienteLrclib.buscar(c.titulo, c.artistas.firstOrNull()?.nombre ?: c.artista, c.album, c.duracionSeg.takeIf { it > 0 }) ?: return null
        if (datos.ajustes.guardarLetras) {
            val f = archivoLetraPara(c)
            runCatching {
                f.parentFile?.mkdirs()
                f.writeText(escribirLrc(l.lineas, c.titulo, c.artista))
                recordar(c) { it.copy(letraArchivo = f.absolutePath) }
            }
        }
        return LetraMusica(c.id, l.lineas, l.sincronizada, l.porPalabra, if (datos.ajustes.guardarLetras) FuenteLetra.Guardada else FuenteLetra.Internet, desfase)
    }

    private fun cargarLetra(c: CancionMusica, otraVez: Boolean = false) {
        if (!otraVez && (letras.containsKey(c.id) || sinLetra.containsKey(c.id))) return
        alcance.launch {
            val l = runCatching { obtenerLetra(c) }.getOrNull()
            if (l == null) { sinLetra[c.id] = "No se encontró la letra de esta canción."; return@launch }
            sinLetra.remove(c.id)
            letras[c.id] = traducida(l)
        }
    }

    private fun traducida(l: LetraMusica): LetraMusica {
        val a = datos.ajustes
        if (!a.traduccion || !enLinea) return l
        val t = Traductor.traducir(l.lineas.map { it.texto }, a.idiomaTraduccion) ?: return l
        return l.copy(lineas = l.lineas.mapIndexed { i, ln -> ln.copy(traduccion = t.getOrNull(i)?.takeIf { it.isNotBlank() && !it.equals(ln.texto, true) }) })
    }

    private fun renglonDe(id: String, posMs: Long): String? {
        val l = letras[id] ?: return null
        if (!l.sincronizada) return null
        return l.lineas.getOrNull(lineaEn(l.lineas, posMs, l.desfaseMs))?.texto?.takeIf { it.isNotBlank() }
    }

    override fun ajustarSincronia(deltaMs: Long) {
        val c = vista.actual ?: return
        val nuevo = (datos.canciones[c.id]?.desfaseMs ?: 0) + deltaMs
        recordar(c) { it.copy(desfaseMs = nuevo) }
        letras[c.id]?.let { letras[c.id] = it.copy(desfaseMs = nuevo) }
    }

    override fun buscarLetraOtraVez() {
        val c = vista.actual ?: return
        alcance.launch {
            datos.canciones[c.id]?.letraArchivo?.let { File(it).delete() }
            // vuelve a la búsqueda automática: se olvida la que se eligió a mano
            recordar(c) { it.copy(letraArchivo = null, letraManual = null) }
            letras.remove(c.id)
            sinLetra.remove(c.id)
            cargarLetra(c, otraVez = true)
        }
    }

    /** Las letras de la última búsqueda a mano (solo esas: se cambian con cada búsqueda). */
    @Volatile private var letrasBuscadas: Map<Long, String> = emptyMap()

    override suspend fun buscarLetras(texto: String): List<LetraEncontrada> = withContext(Dispatchers.IO) {
        val q = texto.trim()
        if (q.length < 2 || !enLinea) return@withContext emptyList()
        val artista = vista.actual?.let { normalizar(it.artistas.firstOrNull()?.nombre ?: it.artista) }.orEmpty()
        val duracion = vista.actual?.duracionSeg ?: 0
        val textos = HashMap<Long, String>()
        val halladas = ClienteLrclib.buscarTexto(q).mapNotNull { o ->
            if (o.optBoolean("instrumental")) return@mapNotNull null
            val id = o.optLong("id", 0L).takeIf { it > 0 } ?: return@mapNotNull null
            val sinc = o.optString("syncedLyrics").takeIf { it.isNotBlank() && o.opt("syncedLyrics") != org.json.JSONObject.NULL }
            val simple = o.optString("plainLyrics").takeIf { it.isNotBlank() && o.opt("plainLyrics") != org.json.JSONObject.NULL }
            val letra = sinc ?: simple ?: return@mapNotNull null
            textos[id] = letra
            val muestra = (simple ?: sinc!!).lineSequence().map { it.replace(Regex("""\[[^\]]*\]|<[^>]*>"""), "").trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
            LetraEncontrada(
                id, o.optString("trackName"), o.optString("artistName"), o.optString("albumName").takeIf { it.isNotBlank() && it != "null" },
                o.optDouble("duration", 0.0).toInt(), sinc != null, muestra,
            )
        }
            // primero las del artista que suena, luego las de duración parecida y las sincronizadas
            .sortedByDescending { l ->
                var p = 0
                if (artista.isNotEmpty()) { val a = normalizar(l.artista); if (a == artista) p += 4 else if (a.contains(artista) || artista.contains(a)) p += 2 }
                if (duracion > 0 && kotlin.math.abs(l.duracionSeg - duracion) <= 3) p += 2
                if (l.sincronizada) p += 1
                p
            }
            .distinctBy { Triple(normalizar(it.titulo), normalizar(it.artista), it.sincronizada) }
            .take(30)
        letrasBuscadas = textos.filterKeys { k -> halladas.any { it.id == k } }
        halladas
    }

    override fun elegirLetra(letra: LetraEncontrada) {
        val c = vista.actual ?: return
        alcance.launch {
            val leida = letrasBuscadas[letra.id]?.let { leerLetra(it) }?.takeIf { it.lineas.isNotEmpty() } ?: ClienteLrclib.porId(letra.id)
            if (leida == null) { servicios.aviso("No se pudo traer esa letra. Prueba otra vez."); return@launch }
            letrasBuscadas = emptyMap()
            val g = datos.canciones[c.id]
            // la letra guardada antes (de la búsqueda automática) ya no es la buena
            g?.letraArchivo?.let { File(it).delete() }
            val audio = g?.archivo?.let(::File)?.takeIf { it.isFile }
            val archivo = audio?.let { a ->
                // descargada: la letra elegida se guarda junto a la canción
                val f = ArchivosMusica.letraJunto(a)
                runCatching { f.writeText(escribirLrc(leida.lineas, c.titulo, c.artista)); f.absolutePath }.getOrNull()
            }
            recordar(c) { it.copy(letraArchivo = archivo, letraManual = letra.id) }
            sinLetra.remove(c.id)
            val desfase = datos.canciones[c.id]?.desfaseMs ?: 0
            letras[c.id] = traducida(LetraMusica(c.id, leida.lineas, leida.sincronizada, leida.porPalabra, FuenteLetra.Elegida, desfase))
            servicios.aviso(if (archivo != null) "Letra guardada con la canción." else "Esta canción usará la letra que elegiste.")
        }
    }

    // ───────────── Vistas ─────────────

    @Composable override fun vistaReproduccion(): VistaReproduccion = vista
    override val ahora: VistaReproduccion get() = vista
    override val ajustes: AjustesMusica get() = datos.ajustes

    @Composable override fun vistaInicio(): VistaInicioMusica {
        val d = datos
        val pcs = archivosPc
        val base = remember(d, pcs) { construirInicio(d, pcs) }
        val s = sugeridas
        val fallo = falloSugeridas
        return base.copy(
            estantes = remember(s, d) { s.estantes.map { e -> e.copy(canciones = e.canciones.map(::conEstado)) } }, actualizando = actualizandoSugeridas,
            avisoEstantes = if (!fallo) null else if (s.estantes.isEmpty()) "Sin internet: las recomendaciones salen al volver a abrir Música" else "Sin internet · son las de ${haceCuanto(System.currentTimeMillis() - s.fecha)}",
        )
    }

    private fun construirInicio(d: DatosMusica, pcs: List<ArchivoPc>): VistaInicioMusica {
        val hora = java.time.LocalTime.now().hour
        val saludo = when (hora) { in 6..11 -> "Buenos días"; in 12..18 -> "Buenas tardes"; else -> "Buenas noches" }
        // tus artistas: de lo que más escuchas (con su canción más oída para el mix)
        val porArtista = d.canciones.values.filter { it.reproducciones > 0 && it.cancion.origen == OrigenCancion.YouTube }
            .groupBy { it.cancion.artistas.firstOrNull()?.nombre ?: "" }.filterKeys { it.isNotBlank() }
            .map { (n, l) -> Triple(n, l.sumOf { it.reproducciones }, l.maxBy { it.reproducciones }) }
            .sortedByDescending { it.second }
        val mixes = porArtista.take(6).mapNotNull { (n, _, top) ->
            top.cancion.videoId?.let { TarjetaMusica(RefColeccion(TipoColeccion.PlaylistInternet, "RDAMVM$it", "Mix de $n"), "Mix de $n", "$n y más", top.portadaArchivo ?: top.cancion.portada) }
        }
        val recientes = d.listasRecientes.take(8).map { tarjetaDe(it) }
        val meGusta = TarjetaMusica(RefColeccion.MeGusta, "Canciones que te gustan", "${d.meGusta.size} canciones", descargada = d.meGusta.any { d.canciones[it]?.archivo != null })
        val nDesc = d.canciones.values.count { it.archivo != null }
        val desc = if (nDesc > 0) TarjetaMusica(RefColeccion.Descargas, "Descargas", "Sin conexión", descargada = true) else null
        val playlists = d.playlists.sortedByDescending { it.creada }.map { tarjetaPlaylist(it) }
        val masEsc = if (d.historial.size >= 10) TarjetaMusica(RefColeccion(TipoColeccion.Relacionadas, "top", "Lo más escuchado"), "Lo más escuchado", "") else null
        val enPc = if (d.ajustes.carpetasPc.isNotEmpty() || pcs.isNotEmpty()) TarjetaMusica(RefColeccion.EnMiPc, "En mi PC", "Carpeta · ${pcs.size} archivos") else null
        val accesos = (listOfNotNull(meGusta.takeIf { d.meGusta.isNotEmpty() }, desc) + playlists + recientes + mixes.take(2) + listOfNotNull(masEsc, enPc))
            .distinctBy { it.ref }.take(8)
        val artistasGuardados = d.guardadas.filter { it.ref.tipo == TipoColeccion.Artista }.map { tarjetaDe(it) }
        val artistasOidos = porArtista.mapNotNull { (n, _, top) ->
            top.cancion.artistas.firstOrNull()?.id?.let { TarjetaMusica(RefColeccion(TipoColeccion.Artista, it, n), n, "Artista", redonda = true) }
        }
        return VistaInicioMusica(
            saludo = saludo,
            accesos = accesos,
            hechoParaTi = mixes,
            recientes = recientes,
            sigueEscuchando = (listOfNotNull(meGusta.takeIf { d.meGusta.isNotEmpty() }) + recientes + mixes + listOfNotNull(desc)).distinctBy { it.ref }.take(8),
            tusArtistas = (artistasGuardados + artistasOidos).distinctBy { it.ref.id }.take(10),
            vacio = d.historial.isEmpty() && d.meGusta.isEmpty() && d.playlists.isEmpty() && d.guardadas.isEmpty() && pcs.isEmpty(),
        )
    }

    private fun tarjetaDe(l: ListaGuardada) = TarjetaMusica(
        l.ref, l.titulo, l.detalle, l.portada, redonda = l.ref.tipo == TipoColeccion.Artista,
        descargada = l.ref.tipo == TipoColeccion.Album && datos.canciones.values.any { it.archivo != null && it.cancion.albumId == l.ref.id },
    )

    private fun tarjetaPlaylist(p: PlaylistGuardada) = TarjetaMusica(
        RefColeccion(TipoColeccion.Playlist, p.id, p.nombre), p.nombre,
        if (p.enlace != null && p.canciones.isEmpty()) "Playlist · traída de un enlace" else "Playlist · ${p.canciones.size} canciones",
        p.canciones.firstNotNullOfOrNull { id -> datos.canciones[id]?.let { it.portadaArchivo ?: it.cancion.portada } },
        descargada = p.canciones.isNotEmpty() && p.canciones.all { datos.canciones[it]?.archivo != null },
    )

    @Composable override fun vistaBiblioteca(filtro: FiltroBiblioteca?): VistaBibliotecaMusica {
        val d = datos
        val pcs = archivosPc
        val bajando = descargas.size
        return remember(d, pcs, filtro, bajando) {
            val bytes = d.canciones.values.filter { it.archivo != null }.sumOf { it.bytes }
            val todas = buildList {
                add(TarjetaMusica(RefColeccion.MeGusta, "Canciones que te gustan", "Playlist · ${d.meGusta.size} canciones", descargada = d.meGusta.isNotEmpty() && d.meGusta.all { d.canciones[it]?.archivo != null }))
                if (bytes > 0) add(TarjetaMusica(RefColeccion.Descargas, "Descargas", "Sin conexión · ${tamanoLegible(bytes)}", descargada = true))
                d.playlists.sortedByDescending { it.creada }.forEach { add(tarjetaPlaylist(it)) }
                d.guardadas.forEach { add(tarjetaDe(it)) }
                if (d.ajustes.carpetasPc.isNotEmpty() || pcs.isNotEmpty()) add(TarjetaMusica(RefColeccion.EnMiPc, "En mi PC", "Carpeta · ${pcs.size} archivos"))
            }
            VistaBibliotecaMusica(todas.filter { t ->
                when (filtro) {
                    null -> true
                    FiltroBiblioteca.Playlists -> t.ref.tipo in setOf(TipoColeccion.MeGusta, TipoColeccion.Playlist, TipoColeccion.PlaylistInternet)
                    FiltroBiblioteca.Albumes -> t.ref.tipo == TipoColeccion.Album
                    FiltroBiblioteca.Artistas -> t.ref.tipo == TipoColeccion.Artista
                    FiltroBiblioteca.Descargado -> t.descargada
                    FiltroBiblioteca.EnMiPc -> t.ref.tipo == TipoColeccion.EnMiPc
                }
            })
        }
    }

    private fun descargadas() = datos.canciones.values.filter { it.archivo != null }.sortedByDescending { it.descargadaEl }.map { conEstado(it.cancion) }
    private fun pcOrdenado() = archivosPc.sortedWith(compareBy({ it.cancion.artista.lowercase() }, { it.cancion.album?.lowercase() }, { it.pista }, { it.cancion.titulo.lowercase() })).map { it.cancion }
    private fun masEscuchadas() = datos.canciones.values.filter { it.reproducciones > 0 }.sortedByDescending { it.reproducciones }.take(50).map { conEstado(it.cancion) }

    private fun resumen(canciones: List<CancionMusica>): String {
        val min = canciones.sumOf { it.duracionSeg } / 60
        return "${canciones.size} canciones" + if (min > 0) ", ${if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min"}" else ""
    }

    @Composable override fun vistaColeccion(ref: RefColeccion): VistaColeccionMusica {
        val d = datos
        val bajando = descargas.toMap()
        val avances = progresos.toMap()
        val pcs = archivosPc
        when (ref.tipo) {
            TipoColeccion.Album, TipoColeccion.PlaylistInternet -> LaunchedEffect(ref.id) { if (listasYt[ref.id] == null && !esAlbumPc(ref)) cargarLista(ref) }
            TipoColeccion.Artista -> LaunchedEffect(ref.id) { if (artistasYt[ref.id] == null) cargarArtista(ref.id) }
            else -> Unit
        }
        val yt = listasYt[ref.id]
        val relacionada = relacionadasListas[ref.id]
        val error = errores[ref.id]
        return remember(ref, d, bajando, avances, pcs, yt, relacionada, error) {
            fun vista(titulo: String, tipo: String, canciones: List<CancionMusica>, extra: String? = null, editable: Boolean = false, enlace: String? = null, portada: String? = null, autor: List<ArtistaRef> = emptyList()): VistaColeccionMusica {
                val cs = canciones.map(::conEstado)
                val bytes = cs.sumOf { d.canciones[it.id]?.bytes ?: 0 }
                val todas = cs.isNotEmpty() && cs.all { it.descargada }
                val anio = if (ref.tipo == TipoColeccion.Album) cs.firstNotNullOfOrNull { it.anio } else null
                val det = listOfNotNull(extra, anio, resumen(cs), if (bytes > 0) (if (todas) "descargado" else "en parte descargado") + " (${tamanoLegible(bytes)})" else null).joinToString(" · ")
                return VistaColeccionMusica(
                    ref, titulo, tipo, det, portada ?: cs.firstNotNullOfOrNull { it.portada }, canciones = cs, artistas = autor,
                    guardada = editable || d.guardadas.any { it.ref.id == ref.id && it.ref.tipo == ref.tipo } || ref.tipo == TipoColeccion.MeGusta,
                    descargada = todas, bajando = cs.count { bajando[it.id] == EstadoDescarga.Bajando || bajando[it.id] == EstadoDescarga.EnCola },
                    progreso = promedioAvance(cs, bajando, avances),
                    bytesDescargados = bytes, editable = editable, enlace = enlace,
                )
            }
            when (ref.tipo) {
                TipoColeccion.MeGusta -> vista("Canciones que te gustan", "Playlist", d.meGusta.mapNotNull { cancion(it) })
                TipoColeccion.Descargas -> vista("Descargas", "Sin conexión", descargadas())
                TipoColeccion.EnMiPc -> vista("En mi PC", "Carpeta", pcOrdenado(), extra = if (d.ajustes.carpetasPc.isEmpty()) "Agrega carpetas en Configuración › Música" else null)
                TipoColeccion.Playlist -> d.playlists.firstOrNull { it.id == ref.id }?.let { p ->
                    vista(p.nombre, "Playlist", p.canciones.mapNotNull { cancion(it) }, extra = p.servicio?.let { "traída de $it" }, editable = true, enlace = p.enlace)
                } ?: VistaColeccionMusica(ref, ref.titulo, "Playlist", "", carga = CargaMusica.Error, mensaje = "Esta playlist ya no existe.")
                TipoColeccion.Album, TipoColeccion.PlaylistInternet -> when {
                    esAlbumPc(ref) -> cancionesDeAlbumPc(ref).let { l ->
                        val autor = l.firstOrNull()?.artistas?.firstOrNull()
                        vista(ref.titulo, "Álbum", l, extra = listOfNotNull(autor?.nombre, "en tu PC").joinToString(" · "), autor = listOfNotNull(autor))
                    }
                    yt != null -> vista(
                        yt.titulo, if (ref.tipo == TipoColeccion.Album) "Álbum" else "Playlist", yt.canciones,
                        extra = yt.autor.ifBlank { null }, enlace = yt.url, portada = yt.portada,
                        autor = if (yt.autor.isNotBlank()) listOf(ArtistaRef(yt.autor, yt.autorId)) else emptyList(),
                    )
                    error != null -> VistaColeccionMusica(ref, ref.titulo, ref.tipo.titulo, "", carga = CargaMusica.Error, mensaje = error)
                    else -> VistaColeccionMusica(ref, ref.titulo, ref.tipo.titulo, "", carga = CargaMusica.Cargando)
                }
                TipoColeccion.Relacionadas -> if (ref.id == "top") vista("Lo más escuchado", "Canciones", masEscuchadas())
                    else relacionada?.let { r -> r.copy(canciones = r.canciones.map(::conEstado)) }
                    ?: VistaColeccionMusica(ref, ref.titulo, "Canciones", "", carga = CargaMusica.Cargando)
                TipoColeccion.Artista -> artistasYt[ref.id]?.let { a -> vista(a.nombre, "Artista", a.populares, portada = a.portada, enlace = YouTubeMusica.enlaceArtista(a.id)) }
                    ?: VistaColeccionMusica(ref, ref.titulo, "Artista", "", carga = if (error != null) CargaMusica.Error else CargaMusica.Cargando, mensaje = error)
            }
        }
    }

    /** Lo que lleva de bajar lo que va o espera en [cs] (0..100): lo que ya terminó cuenta 100. */
    private fun promedioAvance(cs: List<CancionMusica>, estados: Map<String, EstadoDescarga>, avances: Map<String, Int>): Int {
        val activas = cs.filter { estados[it.id] == EstadoDescarga.Bajando || estados[it.id] == EstadoDescarga.EnCola }
        if (activas.isEmpty()) return 0
        val hechas = cs.count { estados[it.id] == null && it.descargada }
        val suma = activas.sumOf { avances[it.id] ?: 0 } + hechas * 100
        return suma / (activas.size + hechas)
    }

    private suspend fun cargarLista(ref: RefColeccion) = withContext(Dispatchers.IO) {
        if (!enLinea) { errores[ref.id] = "Sin conexión."; return@withContext }
        errores.remove(ref.id)
        runCatching { YouTubeMusica.lista(ref.id) }
            .onSuccess { l -> listasYt[ref.id] = l; recordarLista(ref.copy(titulo = l.titulo), l.autor, l.portada) }
            .onFailure { errores[ref.id] = "No se pudo cargar «${ref.titulo}» (${it.message ?: "sin conexión"})." }
    }

    // un álbum de «En mi PC» (sus archivos, por el nombre del álbum y el artista): para cuando no está en internet
    private fun idAlbumPc(c: CancionMusica) = "pc:${normalizar(c.album.orEmpty())}|${normalizar(c.artistas.firstOrNull()?.nombre.orEmpty())}"
    private fun esAlbumPc(ref: RefColeccion) = ref.tipo == TipoColeccion.Album && ref.id.startsWith("pc:")
    private fun cancionesDeAlbumPc(ref: RefColeccion) = pcOrdenado().filter { !it.album.isNullOrBlank() && idAlbumPc(it) == ref.id }

    override suspend fun albumDe(cancion: CancionMusica): ResultadoAlbum {
        val c = conEstado(cancion)
        c.albumId?.let { return ResultadoAlbum.Hallado(RefColeccion(TipoColeccion.Album, it, c.album ?: "Álbum")) }
        val enPc = if (c.origen == OrigenCancion.MiPc && !c.album.isNullOrBlank()) ResultadoAlbum.Hallado(RefColeccion(TipoColeccion.Album, idAlbumPc(c), c.album)) else null
        val fuente = fuenteAlbum ?: return enPc ?: ResultadoAlbum.SinRespuesta
        val clave = claveCancion(c) + "|" + normalizar(c.album.orEmpty())
        val busqueda = albumes.computeIfAbsent(clave) {
            alcance.async {
                try {
                    BuscadorAlbum.buscar(c, fuente)?.let { l ->
                        listasYt[l.id] = l
                        ResultadoAlbum.Hallado(RefColeccion(TipoColeccion.Album, l.id, l.titulo))
                    } ?: ResultadoAlbum.NoHallado
                } catch (e: CancellationException) { throw e } catch (e: Exception) { ResultadoAlbum.SinRespuesta }
            }
        }
        // si tarda demasiado sigue buscando por su cuenta: la próxima vez ya está
        val r = withTimeoutOrNull(esperaAlbumMs) { busqueda.await() } ?: ResultadoAlbum.SinRespuesta
        if (r == ResultadoAlbum.SinRespuesta && busqueda.isCompleted) albumes.remove(clave, busqueda)
        return if (r is ResultadoAlbum.Hallado) r else enPc ?: r
    }

    private suspend fun cargarArtista(id: String) = withContext(Dispatchers.IO) {
        if (!enLinea) { errores[id] = "Sin conexión."; return@withContext }
        errores.remove(id)
        val a = runCatching { YouTubeMusica.artista(id) }
            .onSuccess { artistasYt[id] = it }
            .onFailure { errores[id] = "No se pudo cargar el artista (${it.message ?: "sin conexión"})." }
            .getOrNull() ?: return@withContext
        // las canciones de otros donde participa: van después, para no hacer esperar la página
        runCatching { YouTubeMusica.colaboraciones(a) }.onSuccess { c -> if (artistasYt[id] === a) artistasYt[id] = c }
            .onFailure { if (artistasYt[id] === a) artistasYt[id] = a.copy(completo = true) }
    }

    /** Pone [ref] en «Escuchado recientemente». */
    private fun recordarLista(ref: RefColeccion, autor: String? = null, portada: String? = null) {
        if (ref.tipo !in setOf(TipoColeccion.Album, TipoColeccion.PlaylistInternet, TipoColeccion.Playlist, TipoColeccion.Artista, TipoColeccion.MeGusta)) return
        val detalle = when (ref.tipo) {
            TipoColeccion.Album -> "Álbum" + (autor?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
            TipoColeccion.Artista -> "Artista"
            else -> "Playlist"
        }
        cambiar { d ->
            val previa = d.listasRecientes.firstOrNull { it.ref.id == ref.id && it.ref.tipo == ref.tipo }
            val nueva = ListaGuardada(ref, ref.titulo, previa?.detalle?.takeIf { autor == null } ?: detalle, portada ?: previa?.portada, System.currentTimeMillis())
            d.copy(listasRecientes = (listOf(nueva) + d.listasRecientes.filterNot { it.ref.id == ref.id && it.ref.tipo == ref.tipo }).take(30))
        }
    }

    @Composable override fun vistaArtista(id: String, nombre: String): VistaArtistaMusica {
        LaunchedEffect(id) { if (artistasYt[id] == null) cargarArtista(id) }
        val a = artistasYt[id]
        val error = errores[id]
        val d = datos
        return remember(a, error, d) {
            if (a == null) VistaArtistaMusica(id, nombre, carga = if (error != null) CargaMusica.Error else CargaMusica.Cargando, mensaje = error)
            else VistaArtistaMusica(
                id, a.nombre, a.portada, a.populares.map(::conEstado),
                a.albumes.map { disco(it, "Álbum") },
                a.sencillos.map { disco(it, "Sencillo") },
                guardado = d.guardadas.any { it.ref.tipo == TipoColeccion.Artista && it.ref.id == id },
                enlace = YouTubeMusica.enlaceArtista(id),
                apareceEn = a.apareceEn.map { TarjetaMusica(RefColeccion(TipoColeccion.Album, it.id, it.titulo), it.titulo, it.detalle.ifBlank { it.tipo ?: "Álbum" }, it.portada) },
                colaboraciones = a.colaboraciones.map(::conEstado),
                playlists = a.playlists.map { TarjetaMusica(RefColeccion(TipoColeccion.PlaylistInternet, it.id, it.titulo), it.titulo, "Playlist", it.portada) },
                relacionados = a.relacionados.map { TarjetaMusica(RefColeccion(TipoColeccion.Artista, it.id, it.titulo), it.titulo, "Artista", it.portada, redonda = true) },
                buscandoMas = !a.completo,
            )
        }
    }

    /** Un disco de la discografía: «2019 · Álbum». */
    private fun disco(i: ItemListaYt, tipo: String) =
        TarjetaMusica(RefColeccion(TipoColeccion.Album, i.id, i.titulo), i.titulo, listOfNotNull(i.anio, i.tipo ?: tipo).joinToString(" · "), i.portada)

    // ───────────── Buscar ─────────────

    /**
     * Busca [texto]. Solo [FiltroBuscarMusica.Letras] cambia lo que se busca (mira la letra de más canciones); los
     * demás chips (Canciones, Artistas, Álbumes…) los aplica la pantalla sobre el mismo resultado.
     */
    @Composable override fun vistaBuscar(texto: String, filtro: FiltroBuscarMusica): VistaBuscarMusica {
        val q = texto.trim()
        val buscado = if (filtro == FiltroBuscarMusica.Letras) FiltroBuscarMusica.Letras else FiltroBuscarMusica.Todo
        val clave = "$q|$buscado"
        // te quedaste viendo los resultados: cuenta como búsqueda (para las recientes y las recomendaciones), aunque no pongas nada
        LaunchedEffect(q) { if (q.length >= 3) { delay(4_000); guardarBusqueda(q) } }
        LaunchedEffect(clave) {
            if (q.isNotEmpty() && busquedas[clave]?.carga != CargaMusica.Lista) buscarAhora(q, buscado, clave)
        }
        val d = datos
        if (q.isEmpty()) return VistaBuscarMusica("", recientes = d.busquedas)
        return busquedas[clave] ?: VistaBuscarMusica(q, carga = CargaMusica.Cargando, recientes = d.busquedas)
    }

    private suspend fun buscarAhora(q: String, filtro: FiltroBuscarMusica, clave: String) = withContext(Dispatchers.IO) {
        // primero lo de tu PC y lo que ya conoces (sale al instante)
        val nq = normalizar(q)
        val conocidas = (archivosPc.map { it.cancion } + datos.canciones.values.map { it.cancion }).distinctBy { it.id }
        val locales = conocidas.filter { c -> nq.split(' ').all { p -> normalizar(c.titulo + " " + c.artista + " " + (c.album ?: "")).contains(p) } }.map(::conEstado)
        val porLetraLocal = letrasLocales().mapNotNull { (c, lineas) -> fragmentoCon(lineas, q)?.let { CoincidenciaLetra(conEstado(c), "“$it”") } }
        var v = VistaBuscarMusica(
            q, principal = porLetraLocal.firstOrNull()?.cancion ?: locales.firstOrNull(), principalPorLetra = porLetraLocal.isNotEmpty(),
            canciones = if (filtro == FiltroBuscarMusica.Letras) emptyList() else locales.take(20),
            conLetra = porLetraLocal.map { it.cancion.id }.toSet(), porLetra = porLetraLocal,
            carga = if (enLinea) CargaMusica.Cargando else CargaMusica.Lista, recientes = datos.busquedas,
        )
        busquedas[clave] = v
        if (!enLinea) return@withContext
        val canciones = runCatching { YouTubeMusica.buscarCanciones(q) }.getOrElse { e ->
            busquedas[clave] = v.copy(carga = CargaMusica.Error, mensaje = "No se pudo buscar en YouTube Music (${e.message ?: "sin conexión"}).")
            return@withContext
        }.map(::conEstado)
        // ¿salió por la letra? Se revisa la letra de las primeras en LRCLIB
        val revisar = canciones.take(if (filtro == FiltroBuscarMusica.Letras) 10 else 5)
        val porLetraRed = revisar.mapNotNull { c ->
            val l = runCatching { letras[c.id] ?: obtenerLetra(c) }.getOrNull() ?: return@mapNotNull null
            fragmentoCon(l.lineas, q)?.let { CoincidenciaLetra(c, "“$it”") }
        }
        val porLetra = (porLetraLocal + porLetraRed).distinctBy { it.cancion.id }
        val conLetra = porLetra.map { it.cancion.id }.toSet() + canciones.filter { it.letraGuardada }.map { it.id }
        val todas = (locales + canciones).distinctBy { it.id }
        v = v.copy(
            principal = porLetra.firstOrNull()?.cancion ?: canciones.firstOrNull() ?: locales.firstOrNull(),
            principalPorLetra = porLetra.isNotEmpty(),
            canciones = if (filtro == FiltroBuscarMusica.Letras) porLetra.map { it.cancion } else todas.take(30),
            conLetra = conLetra, porLetra = porLetra, carga = if (filtro == FiltroBuscarMusica.Todo) CargaMusica.Cargando else CargaMusica.Lista,
        )
        busquedas[clave] = v
        if (filtro != FiltroBuscarMusica.Todo) return@withContext
        val albumes = runCatching { YouTubeMusica.buscarAlbumes(q) }.getOrDefault(emptyList()).take(8)
            .map { TarjetaMusica(RefColeccion(TipoColeccion.Album, it.id, it.titulo), it.titulo, "Álbum · ${it.detalle}", it.portada) }
        val artistas = runCatching { YouTubeMusica.buscarArtistas(q) }.getOrDefault(emptyList()).take(8)
            .map { TarjetaMusica(RefColeccion(TipoColeccion.Artista, it.id, it.titulo), it.titulo, "Artista", it.portada, redonda = true) }
        val playlistsYt = runCatching { YouTubeMusica.buscarPlaylists(q) }.getOrDefault(emptyList()).take(6).map {
            PlaylistInternet(it.titulo, "YouTube Music", it.canciones.takeIf { n -> n > 0 }?.toInt(), it.url, it.portada,
                normalizar(it.titulo) == nq, RefColeccion(TipoColeccion.PlaylistInternet, it.id, it.titulo))
        }
        val playlists = (playlistsYt + ImportarPlaylist.buscarDeezer(q)).sortedByDescending { it.coincideNombre }
        busquedas[clave] = v.copy(albumes = albumes, artistas = artistas, playlists = playlists, carga = CargaMusica.Lista)
    }

    /** Las letras guardadas (descargadas, oídas y de tu PC) para buscar dentro de ellas. */
    private fun letrasLocales(): List<Pair<CancionMusica, List<LineaLetra>>> {
        val guardadas = datos.canciones.values.mapNotNull { g ->
            val f = g.letraArchivo?.let(::File)?.takeIf { it.isFile } ?: return@mapNotNull null
            g.cancion to (letras[g.cancion.id]?.lineas ?: runCatching { leerLetra(f.readText()).lineas }.getOrDefault(emptyList()))
        }
        val dePc = archivosPc.mapNotNull { p -> p.letra?.let { p.cancion to leerLetra(it).lineas } }
        return guardadas + dePc
    }

    override fun guardarBusqueda(texto: String) {
        val t = texto.trim()
        if (t.isEmpty()) return
        // «que» y luego «queen» es la misma búsqueda, a medio escribir
        cambiar { d -> d.copy(busquedas = (listOf(t) + d.busquedas.filterNot { it.equals(t, true) }.let { l -> if (l.firstOrNull()?.let { a -> t.startsWith(a, true) } == true) l.drop(1) else l }).take(10)) }
    }

    @Composable override fun vistaLetras(): VistaLetrasMusica {
        val v = vista
        val c = v.actual ?: return VistaLetrasMusica(null, null, mensaje = "No suena nada.")
        val trad = datos.ajustes.traduccion to datos.ajustes.idiomaTraduccion
        LaunchedEffect(c.id, trad) {
            val previa = letras[c.id]
            if (previa != null && trad.first && previa.lineas.none { it.traduccion != null }) letras[c.id] = withContext(Dispatchers.IO) { traducida(previa) }
            else cargarLetra(c)
        }
        val l = letras[c.id]
        return when {
            l != null -> VistaLetrasMusica(c, l, if (l.sincronizada) lineaEn(l.lineas, v.posicionMs, l.desfaseMs) else -1, posicionMs = v.posicionMs - l.desfaseMs)
            sinLetra[c.id] != null -> VistaLetrasMusica(c, null, carga = CargaMusica.Lista, mensaje = sinLetra[c.id])
            else -> VistaLetrasMusica(c, null, carga = CargaMusica.Cargando)
        }
    }

    // ───────────── Biblioteca ─────────────

    override fun alternarMeGusta(cancion: CancionMusica) {
        val ya = cancion.id in datos.meGusta
        recordar(cancion)
        cambiar { d -> d.copy(meGusta = if (ya) d.meGusta - cancion.id else listOf(cancion.id) + d.meGusta) }
        if (!ya && datos.ajustes.mantenerMeGusta && cancion.origen == OrigenCancion.YouTube) descargar(listOf(cancion))
    }

    override fun esMeGusta(cancionId: String) = cancionId in datos.meGusta

    override fun alternarGuardado(ref: RefColeccion) {
        val ya = datos.guardadas.any { it.ref.id == ref.id && it.ref.tipo == ref.tipo }
        if (ya) { cambiar { d -> d.copy(guardadas = d.guardadas.filterNot { it.ref.id == ref.id && it.ref.tipo == ref.tipo }) }; return }
        val yt = listasYt[ref.id]
        val a = artistasYt[ref.id]
        val detalle = when (ref.tipo) {
            TipoColeccion.Album -> "Álbum" + (yt?.autor?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
            TipoColeccion.Artista -> "Artista"
            else -> "Playlist" + (yt?.canciones?.size?.let { " · $it canciones" } ?: "")
        }
        val l = ListaGuardada(ref.copy(titulo = yt?.titulo ?: a?.nombre ?: ref.titulo), yt?.titulo ?: a?.nombre ?: ref.titulo, detalle, yt?.portada ?: a?.portada, System.currentTimeMillis())
        cambiar { d -> d.copy(guardadas = listOf(l) + d.guardadas) }
    }

    private fun nuevoId() = "p" + java.lang.Long.toString(System.currentTimeMillis(), 36) + (0..99).random()

    override fun crearPlaylist(nombre: String, canciones: List<CancionMusica>): String = crearPlaylist(nombre, canciones, null, null)

    private fun crearPlaylist(nombre: String, canciones: List<CancionMusica>, enlace: String?, servicio: String?): String {
        val id = nuevoId()
        canciones.forEach { recordar(it) }
        cambiar { d -> d.copy(playlists = d.playlists + PlaylistGuardada(id, nombre.ifBlank { "Mi playlist" }, canciones.map { it.id }.distinct(), System.currentTimeMillis(), enlace, servicio)) }
        return id
    }

    override fun agregarAPlaylist(playlistId: String, canciones: List<CancionMusica>) {
        canciones.forEach { recordar(it) }
        cambiar { d -> d.copy(playlists = d.playlists.map { p -> if (p.id == playlistId) p.copy(canciones = (p.canciones + canciones.map { it.id }).distinct()) else p }) }
    }

    override fun quitarDePlaylist(playlistId: String, cancionId: String) =
        cambiar { d -> d.copy(playlists = d.playlists.map { p -> if (p.id == playlistId) p.copy(canciones = p.canciones - cancionId) else p }) }

    override fun renombrarPlaylist(playlistId: String, nombre: String) =
        cambiar { d -> d.copy(playlists = d.playlists.map { p -> if (p.id == playlistId) p.copy(nombre = nombre.ifBlank { p.nombre }) else p }) }

    override fun borrarPlaylist(playlistId: String) = cambiar { d -> d.copy(playlists = d.playlists.filterNot { it.id == playlistId }) }

    override fun misPlaylists(): List<TarjetaMusica> = datos.playlists.sortedByDescending { it.creada }.map { tarjetaPlaylist(it) }

    override fun enlace(cancion: CancionMusica): String? =
        (cancion.videoId ?: datos.canciones[cancion.id]?.cancion?.video)?.let(YouTubeMusica::enlaceCancion)

    private fun similaresA(c: CancionMusica): List<CancionMusica> {
        val id = if (c.origen == OrigenCancion.YouTube) videoDe(c)
        else YouTubeMusica.buscarCanciones("${c.titulo} ${c.artista}").firstOrNull()?.id?.removePrefix("yt:") ?: return emptyList()
        return YouTubeMusica.mix(id).filter { it.id != c.id }
    }

    override fun escuchadas(cuantas: Int): List<CancionMusica> = datos.historial.asSequence().map { it.id }.distinct().mapNotNull { cancion(it) }.take(cuantas).toList()

    override fun gustadas(cuantas: Int): List<CancionMusica> = datos.meGusta.asSequence().mapNotNull { cancion(it) }.take(cuantas).toList()

    /** Las parecidas que ya se buscaron para el salvapantallas y cuándo: valen [ParecidasMs]. */
    private var parecidas = 0L to emptyList<CancionMusica>()

    override suspend fun parecidasAGustadas(cuantas: Int): List<CancionMusica> {
        if (System.currentTimeMillis() - parecidas.first in 0 until ParecidasMs) return parecidas.second.take(cuantas)
        if (!enLinea) return emptyList()
        val semillas = gustadas(60).shuffled().take(2)
        val mias = datos.meGusta.toSet()
        val l = withContext(Dispatchers.IO) { semillas.flatMap { c -> runCatching { similaresA(c) }.getOrDefault(emptyList()).take(cuantas) } }.filter { it.id !in mias }.distinctBy { it.id }.shuffled()
        // si no contestó, se vuelve a intentar la próxima vez
        if (l.isNotEmpty()) parecidas = System.currentTimeMillis() to l
        return l.take(cuantas)
    }

    override fun relacionadas(cancion: CancionMusica, tipo: BusquedaRelacionada): RefColeccion {
        val ref = RefColeccion(TipoColeccion.Relacionadas, "${tipo.name}:${cancion.id}", "${tipo.titulo} · ${cancion.titulo}")
        if (relacionadasListas[ref.id]?.carga == CargaMusica.Lista) return ref
        relacionadasListas[ref.id] = VistaColeccionMusica(ref, tipo.titulo, "Canciones", cancion.titulo, carga = CargaMusica.Cargando)
        alcance.launch {
            val r = runCatching {
                if (!enLinea) throw IllegalStateException("Sin conexión.")
                var nota: String? = null
                val canciones = when (tipo) {
                    BusquedaRelacionada.Similares -> similaresA(cancion)
                    BusquedaRelacionada.DelArtista -> {
                        val a = cancion.artistas.firstOrNull()
                        a?.id?.let { id -> runCatching { (artistasYt[id] ?: YouTubeMusica.artista(id).also { artistasYt[id] = it }).populares }.getOrNull() }
                            ?.takeIf { it.isNotEmpty() } ?: YouTubeMusica.buscarCanciones(a?.nombre ?: cancion.artista)
                    }
                    BusquedaRelacionada.DelGenero -> {
                        val g = cancion.genero ?: datos.canciones[cancion.id]?.cancion?.genero
                            ?: if (cancion.origen == OrigenCancion.YouTube) runCatching { audioDe(cancion).cancion.genero }.getOrNull() else null
                        if (g != null) YouTubeMusica.buscarCanciones(g)
                        else { nota = "No se sabe el género: son canciones parecidas."; similaresA(cancion) }
                    }
                    BusquedaRelacionada.Colaboradores -> {
                        val nombres = cancion.artistas.map { it.nombre }.flatMap { YouTubeMusica.separarArtistas(it) }.distinct()
                        if (nombres.size < 2) { nota = "Esta canción no tiene colaboradores: es más de ${nombres.firstOrNull() ?: "su artista"}."; YouTubeMusica.buscarCanciones(nombres.firstOrNull() ?: cancion.artista) }
                        else nombres.flatMap { n -> runCatching { YouTubeMusica.buscarCanciones(n).take(6) }.getOrDefault(emptyList()) }
                    }
                }.filter { it.id != cancion.id }.distinctBy { it.id }
                VistaColeccionMusica(ref, tipo.titulo, "Canciones", listOfNotNull("Desde «${cancion.titulo}»", nota, resumen(canciones)).joinToString(" · "), canciones = canciones)
            }.getOrElse { e -> VistaColeccionMusica(ref, tipo.titulo, "Canciones", "", carga = CargaMusica.Error, mensaje = "No se pudo buscar (${e.message ?: "sin conexión"}).") }
            relacionadasListas[ref.id] = r
        }
        return ref
    }

    // ───────────── Descargas ─────────────

    override fun descargar(canciones: List<CancionMusica>) {
        cancelarDescargas.set(false)
        for (c in canciones) {
            if (c.origen != OrigenCancion.YouTube) continue
            if (datos.canciones[c.id]?.archivo?.let { File(it).isFile } == true) continue
            if (descargas[c.id] == EstadoDescarga.EnCola || descargas[c.id] == EstadoDescarga.Bajando) continue
            recordar(c)
            descargas[c.id] = EstadoDescarga.EnCola
            canalDescargas.trySend(c)
        }
    }

    override fun descargarColeccion(ref: RefColeccion) {
        alcance.launch { descargar(cancionesDe(ref)) }
    }

    private suspend fun trabajarDescargas() {
        for (c in canalDescargas) {
            com.aio.sistema.Jugando.esperar()
            if (cancelarDescargas.get()) { descargas.remove(c.id); continue }
            if (!enLinea) { descargas[c.id] = EstadoDescarga.Error; continue }
            descargas[c.id] = EstadoDescarga.Bajando
            runCatching { bajarUna(c) }
                .onSuccess { descargas.remove(c.id); progresos.remove(c.id); versionDisco++ }
                .onFailure { e ->
                    progresos.remove(c.id)
                    if (e is InterruptedException || cancelarDescargas.get()) descargas.remove(c.id)
                    else { descargas[c.id] = EstadoDescarga.Error; servicios.aviso("No se pudo bajar «${c.titulo}»: ${e.message ?: "error"}") }
                }
        }
    }

    private fun bajarUna(c0: CancionMusica) {
        val a = audioDe(c0)
        val c = mezclar(datos.canciones[c0.id]?.cancion ?: c0, a.cancion).copy(portada = c0.portada ?: a.cancion.portada)
        val destino = ArchivosMusica.destino(carpetaMusica, c, a.extension)
        var ultimo = -1
        ArchivosMusica.bajar(a.url, a.cabeceras, a.tamano, destino, cancelado = { cancelarDescargas.get() }, avance = { hecho, total ->
            val porcentaje = if (total > 0) (hecho * 100 / total).toInt().coerceIn(0, 100) else 0
            if (porcentaje != ultimo) { ultimo = porcentaje; progresos[c.id] = porcentaje }
        })
        val portada = ArchivosMusica.portadaJunto(destino, c).let { p ->
            if (p.isFile) p.absolutePath else c.portada?.let { if (ArchivosMusica.guardarPortadaWebp(it, p)) p.absolutePath else null }
        }
        // la letra se guarda junto a la canción (si ya estaba en los datos de AIO, se mueve)
        var letra: String? = null
        val previa = datos.canciones[c.id]?.letraArchivo?.let(::File)?.takeIf { it.isFile }
        val junto = ArchivosMusica.letraJunto(destino)
        if (previa != null) { runCatching { previa.copyTo(junto, overwrite = true); previa.delete() }; letra = junto.absolutePath }
        recordar(c) { it.copy(archivo = destino.absolutePath, bytes = destino.length(), portadaArchivo = portada, letraArchivo = letra ?: it.letraArchivo, descargadaEl = System.currentTimeMillis()) }
        if (letra == null) runCatching {
            obtenerLetra(c)?.let { l -> junto.writeText(escribirLrc(l.lineas, c.titulo, c.artista)); recordar(c) { it.copy(letraArchivo = junto.absolutePath) } }
        }
        val nueva = conEstado(c)
        alcance.launch(Dispatchers.Main) { cola.actualizar(nueva); if (cola.cola.any { it.id == nueva.id }) vista = vista.copy(cola = cola.cola, actual = cola.actual) }
    }

    override fun quitarDescarga(cancion: CancionMusica) {
        if (cancion.origen != OrigenCancion.YouTube) return
        borrarDescarga(cancion.id)
        versionDisco++
    }

    /** Borra el audio bajado de [id] (y su letra y portada si ya no las usa nadie). Nunca toca «En mi PC». */
    private fun borrarDescarga(id: String, tambienLetra: Boolean = true) {
        val g = datos.canciones[id] ?: return
        val f = g.archivo?.let(::File) ?: return
        if (vista.actual?.id == id && vista.sonando) return
        val raiz = carpetaMusica
        if (tambienLetra) g.letraArchivo?.let { File(it).delete() }
        ArchivosMusica.borrarYLimpiar(f, raiz)
        // la portada del álbum se borra con la última canción de la carpeta
        g.portadaArchivo?.let { p ->
            val pf = File(p)
            val quedan = pf.parentFile?.listFiles()?.any { it.isFile && it.extension.lowercase() in setOf("webm", "m4a", "opus", "ogg", "mp3") } == true
            if (!quedan) ArchivosMusica.borrarYLimpiar(pf, raiz)
        }
        recordar(g.cancion) { it.copy(archivo = null, bytes = 0, portadaArchivo = null, letraArchivo = if (tambienLetra) null else it.letraArchivo?.takeIf { l -> File(l).isFile }, descargadaEl = 0) }
    }

    override fun cancelarDescargas() {
        cancelarDescargas.set(true)
        descargas.keys.toList().forEach { if (descargas[it] != EstadoDescarga.Bajando) descargas.remove(it) }
    }

    private fun limpiezaAutomatica() {
        if (!datos.ajustes.borrarSinEscuchar60) return
        val limite = System.currentTimeMillis() - 60L * 24 * 3600_000
        datos.canciones.values.filter { it.archivo != null && it.cancion.id !in datos.meGusta && maxOf(it.ultimaEscucha, it.descargadaEl) < limite }
            .forEach { borrarDescarga(it.cancion.id) }
        versionDisco++
    }

    // ───────────── Importar ─────────────

    override fun importar(enlaceOArchivo: String) {
        if (importacion?.terminada == false) return
        importacion = ImportacionMusica("…", "", 0, 0, 0, emptyList(), terminada = false)
        alcance.launch {
            val lista = runCatching { ImportarPlaylist.leer(enlaceOArchivo) }.getOrElse { e ->
                importacion = ImportacionMusica("", "", 0, 0, 0, emptyList(), terminada = true, error = e.message ?: "No se pudo leer la playlist.")
                return@launch
            }
            if (lista.canciones.isNotEmpty()) {
                val id = crearPlaylist(lista.nombre, lista.canciones, enlaceOArchivo, lista.servicio)
                importacion = ImportacionMusica(lista.nombre, lista.servicio, lista.canciones.size, lista.canciones.size, lista.canciones.size, emptyList(), true, id)
                return@launch
            }
            val id = crearPlaylist(lista.nombre, emptyList(), enlaceOArchivo.takeIf { it.startsWith("http") }, lista.servicio)
            var encontradas = 0
            val revisar = mutableListOf<PorRevisar>()
            lista.pistas.forEachIndexed { i, p ->
                importacion = ImportacionMusica(lista.nombre, lista.servicio, lista.pistas.size, encontradas, i, revisar.toList(), false, id)
                val local = p.archivoLocal?.let { f -> runCatching { pc.leer(f).cancion }.getOrNull() }
                if (local != null) {
                    agregarAPlaylist(id, listOf(local)); encontradas++
                    return@forEachIndexed
                }
                if (!enLinea) { revisar += PorRevisar(p.texto, null); return@forEachIndexed }
                val (mejor, segura) = ImportarPlaylist.emparejar(p)
                if (mejor != null && segura) { agregarAPlaylist(id, listOf(mejor)); encontradas++ } else revisar += PorRevisar(p.texto, mejor)
            }
            importacion = ImportacionMusica(lista.nombre, lista.servicio, lista.pistas.size, encontradas, lista.pistas.size, revisar.toList(), true, id)
        }
    }

    override fun resolverRevision(indice: Int, otra: CancionMusica?, descartar: Boolean) {
        val i = importacion ?: return
        val r = i.porRevisar.getOrNull(indice) ?: return
        val elegida = otra ?: r.propuesta
        if (!descartar && elegida != null) i.playlistId?.let { agregarAPlaylist(it, listOf(elegida)) }
        importacion = i.copy(
            porRevisar = i.porRevisar.filterIndexed { n, _ -> n != indice },
            encontradas = if (!descartar && elegida != null) i.encontradas + 1 else i.encontradas,
        )
    }

    override fun cerrarImportacion() { if (importacion?.terminada != false) importacion = null }

    @Composable override fun vistaImportacion(): ImportacionMusica? = importacion

    // ───────────── Ajustes y espacio ─────────────

    override fun cambiarAjustes(cambio: (AjustesMusica) -> AjustesMusica) {
        val antes = datos.ajustes
        cambiar { d -> d.copy(ajustes = cambio(d.ajustes)) }
        val a = datos.ajustes
        if (a.normalizar != antes.normalizar) reproductor.normalizar(a.normalizar)
        if (a.salidaAudio != antes.salidaAudio) reproductor.salida(a.salidaAudio)
        if (a.volumen != antes.volumen) cambiarVolumen(a.volumen)
        if (a.traduccion != antes.traduccion || a.idiomaTraduccion != antes.idiomaTraduccion) letras.clear()
        if (a.calidad != antes.calidad) audios.clear()
        if (a.mantenerMeGusta && !antes.mantenerMeGusta && enLinea) descargar(datos.meGusta.mapNotNull { cancion(it) })
        if (a.borrarSinEscuchar60 && !antes.borrarSinEscuchar60) alcance.launch { limpiezaAutomatica() }
    }

    override suspend fun moverCarpeta(nueva: String): String? = withContext(Dispatchers.IO) {
        val destino = File(nueva)
        val origen = carpetaMusica
        if (destino.canonicalPath == origen.canonicalPath) return@withContext null
        runCatching {
            destino.mkdirs()
            if (!destino.isDirectory || !destino.canWrite()) return@withContext "No se puede escribir en ${destino.path}."
            val bajadas = datos.canciones.values.filter { it.archivo != null }
            for (g in bajadas) {
                fun mover(p: String?): String? {
                    val f = p?.let(::File)?.takeIf { it.isFile } ?: return p
                    val rel = runCatching { origen.toPath().relativize(f.toPath()) }.getOrNull()?.takeIf { !it.startsWith("..") } ?: return p
                    val n = destino.toPath().resolve(rel).toFile()
                    n.parentFile?.mkdirs()
                    if (!n.exists()) java.nio.file.Files.move(f.toPath(), n.toPath())
                    return n.absolutePath
                }
                val archivo = mover(g.archivo)
                val portada = mover(g.portadaArchivo)
                val letra = mover(g.letraArchivo)
                recordar(g.cancion) { it.copy(archivo = archivo, portadaArchivo = portada, letraArchivo = letra) }
            }
            // carpetas vacías que quedan
            origen.walkBottomUp().filter { it.isDirectory && it.list()?.isEmpty() == true && it != origen }.forEach { it.delete() }
            cambiar { it.copy(ajustes = it.ajustes.copy(carpeta = destino.absolutePath)) }
            versionDisco++
            null
        }.getOrElse { "No se pudo mover la música: ${it.message}" }
    }

    @Composable override fun vistaAjustes(): VistaAjustesMusica {
        val d = datos
        val ver = versionDisco
        val espacio by produceState<EspacioMusica?>(null, ver, d.canciones.size) { value = withContext(Dispatchers.IO) { medirEspacio() } }
        val salidas by produceState(emptyList<SalidaAudio>()) {
            value = withContext(Dispatchers.IO) { runCatching { reproductor.salidas() }.getOrDefault(emptyList()).map { SalidaAudio(it.first, it.second) } }
        }
        return VistaAjustesMusica(d.ajustes, espacio, salidas, archivosPc.size, buscandoPc)
    }

    private fun medirEspacio(): EspacioMusica {
        val d = datos
        val bajadas = d.canciones.values.filter { it.archivo != null }
        val canciones = bajadas.sumOf { g -> g.archivo?.let { File(it).length() } ?: 0 }
        val portadas = bajadas.mapNotNull { it.portadaArchivo }.distinct().sumOf { File(it).length() } +
            ArchivosMusica.tamano(File(carpetaDatos, "cache/portadas-pc"))
        val letrasArchivos = d.canciones.values.mapNotNull { it.letraArchivo }.distinct().map(::File).filter { it.isFile }
        val cache = ArchivosMusica.tamano(File(carpetaDatos, "cache")) - ArchivosMusica.tamano(File(carpetaDatos, "cache/portadas-pc"))
        val raiz = carpetaMusica.let { f -> generateSequence(f) { it.parentFile }.firstOrNull { it.exists() } ?: f }
        val unidad = raiz.toPath().root?.toString()?.trimEnd('\\', '/')?.ifEmpty { "/" } ?: "/"
        return EspacioMusica(
            canciones = canciones, portadas = portadas, letras = letrasArchivos.sumOf { it.length() }, cache = cache.coerceAtLeast(0),
            libreEnDisco = runCatching { raiz.usableSpace }.getOrDefault(0), unidad = unidad,
            numCanciones = bajadas.size, numLetras = letrasArchivos.size,
            numAlbumes = bajadas.mapNotNull { it.cancion.albumId ?: it.cancion.album }.distinct().size,
            numArtistas = bajadas.mapNotNull { it.cancion.artistas.firstOrNull()?.nombre }.distinct().size,
            numPlaylists = d.playlists.count { p -> p.canciones.any { d.canciones[it]?.archivo != null } },
        )
    }

    /** La última lista de [vistaLiberar] y con qué se armó: leer cuánto ocupa cada archivo cuesta. */
    private var liberables: Pair<List<Any>, List<ElementoLiberable>>? = null

    override fun vistaLiberar(tipo: TipoLiberar): List<ElementoLiberable> {
        val d = datos
        val con = listOf(d, versionDisco, tipo)
        liberables?.let { if (it.first == con) return it.second }
        return run {
            val bajadas = d.canciones.values.filter { it.archivo != null }
            fun bytes(g: CancionGuardada) = g.archivo?.let { File(it).length() } ?: g.bytes
            when (tipo) {
                TipoLiberar.Cancion -> bajadas.map { ElementoLiberable(it.cancion.id, it.cancion.titulo, it.cancion.artista, bytes(it), 1) }
                TipoLiberar.Album -> bajadas.groupBy { it.cancion.albumId ?: it.cancion.album ?: "" }.filterKeys { it.isNotEmpty() }.map { (k, l) ->
                    ElementoLiberable(k, l.first().cancion.album ?: k, l.first().cancion.artista, l.sumOf(::bytes), l.size)
                }
                TipoLiberar.Artista -> bajadas.groupBy { it.cancion.artistas.firstOrNull()?.nombre ?: "Desconocido" }.map { (k, l) ->
                    ElementoLiberable(k, k, "${l.size} canciones", l.sumOf(::bytes), l.size)
                }
                TipoLiberar.Playlist -> d.playlists.mapNotNull { p ->
                    val l = p.canciones.mapNotNull { d.canciones[it] }.filter { it.archivo != null }
                    if (l.isEmpty()) null else ElementoLiberable(p.id, p.nombre, "${l.size} canciones descargadas", l.sumOf(::bytes), l.size)
                }
                TipoLiberar.Letras -> d.canciones.values.filter { it.letraArchivo?.let { f -> File(f).isFile } == true }.map {
                    ElementoLiberable(it.cancion.id, it.cancion.titulo, it.cancion.artista, File(it.letraArchivo!!).length(), 1)
                }
                TipoLiberar.Todo -> listOf(ElementoLiberable("todo", "Todo", "Canciones, portadas, letras y caché", bajadas.sumOf(::bytes), bajadas.size))
            }.sortedByDescending { it.bytes }
        }.also { liberables = con to it }
    }

    override fun liberar(tipo: TipoLiberar, ids: Collection<String>) {
        alcance.launch {
            val d = datos
            val bajadas = d.canciones.values.filter { it.archivo != null }
            when (tipo) {
                TipoLiberar.Cancion -> ids.forEach { borrarDescarga(it) }
                TipoLiberar.Album -> bajadas.filter { (it.cancion.albumId ?: it.cancion.album) in ids }.forEach { borrarDescarga(it.cancion.id) }
                TipoLiberar.Artista -> bajadas.filter { (it.cancion.artistas.firstOrNull()?.nombre ?: "Desconocido") in ids }.forEach { borrarDescarga(it.cancion.id) }
                TipoLiberar.Playlist -> d.playlists.filter { it.id in ids }.flatMap { it.canciones }.distinct().forEach { borrarDescarga(it) }
                TipoLiberar.Letras -> {
                    // solo las letras: las canciones se quedan (las de «En mi PC» nunca se tocan)
                    d.canciones.values.filter { it.letraArchivo != null && (ids.isEmpty() || it.cancion.id in ids) }.forEach { g ->
                        g.letraArchivo?.let { File(it).delete() }
                        recordar(g.cancion) { it.copy(letraArchivo = null) }
                    }
                    if (ids.isEmpty()) carpetaLetras.deleteRecursively()
                    letras.clear()
                    sinLetra.clear()
                }
                TipoLiberar.Todo -> {
                    bajadas.forEach { borrarDescarga(it.cancion.id) }
                    d.canciones.values.forEach { g -> g.letraArchivo?.let { File(it).delete() } }
                    cambiar { dd -> dd.copy(canciones = dd.canciones.mapValues { (_, g) -> g.copy(letraArchivo = null) }) }
                    carpetaLetras.deleteRecursively()
                    File(carpetaDatos, "cache").deleteRecursively()
                    letras.clear()
                    sinLetra.clear()
                    audios.clear()
                }
            }
            versionDisco++
        }
    }

    override fun agregarCarpetaPc(ruta: String) {
        if (ruta.isBlank() || ruta in datos.ajustes.carpetasPc) return
        cambiar { it.copy(ajustes = it.ajustes.copy(carpetasPc = it.ajustes.carpetasPc + ruta)) }
        buscarEnPc()
    }

    override fun quitarCarpetaPc(ruta: String) {
        cambiar { it.copy(ajustes = it.ajustes.copy(carpetasPc = it.ajustes.carpetasPc - ruta)) }
        buscarEnPc()
    }

    override fun buscarEnPc() { alcance.launch { buscarEnPcAhora() } }

    private fun buscarEnPcAhora() {
        if (buscandoPc) return
        buscandoPc = true
        try {
            archivosPc = pc.buscar(datos.ajustes.carpetasPc)
        } finally {
            buscandoPc = false
        }
    }

    // ───────────── Con AIO ─────────────

    override fun conectar(servicios: ServiciosMusica) { this.servicios = servicios }

    override fun cerrar() {
        vista.actual?.let { a -> recordar(a) { it.copy(posicionMs = vista.posicionMs) } }
        guardado?.cancel()
        runCatching { almacen.guardar(datos) }
        runCatching { reproductor.cerrar() }
        canalDescargas.close()
        alcance.cancel()
    }

    /** Para las pruebas: escribe ya lo pendiente. */
    internal fun guardarYa() { guardado?.cancel(); almacen.guardar(datos) }
}

/** «hace 3 h», «hace 2 días». */
internal fun haceCuanto(ms: Long): String = when {
    ms < 3_600_000L -> "hace un momento"
    ms < 86_400_000L -> "hace ${ms / 3_600_000L} h"
    ms < 2 * 86_400_000L -> "ayer"
    else -> "hace ${ms / 86_400_000L} días"
}

/** Cuánto valen las canciones parecidas del salvapantallas antes de volver a pedirlas. */
private const val ParecidasMs = 6 * 3_600_000L
