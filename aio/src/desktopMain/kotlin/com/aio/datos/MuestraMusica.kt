package com.aio.datos

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.musica.AjustesMusica
import com.aio.musica.ResultadoAlbum
import com.aio.musica.lugarDeCancion
import com.aio.musica.ArtistaRef
import com.aio.musica.BusquedaRelacionada
import com.aio.musica.CancionMusica
import com.aio.musica.ColaMusica
import com.aio.musica.CoincidenciaLetra
import com.aio.musica.ElementoLiberable
import com.aio.musica.EspacioMusica
import com.aio.musica.EstadoDescarga
import com.aio.musica.EstanteMusica
import com.aio.musica.EstadoSonido
import com.aio.musica.FiltroBiblioteca
import com.aio.musica.FiltroBuscarMusica
import com.aio.musica.FuenteLetra
import com.aio.musica.ImportacionMusica
import com.aio.musica.LetraMusica
import com.aio.musica.MotorMusica
import com.aio.musica.OrigenCancion
import com.aio.musica.PlaylistInternet
import com.aio.musica.PorRevisar
import com.aio.musica.RefColeccion
import com.aio.musica.Repetir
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
import com.aio.musica.leerLetra
import com.aio.musica.lineaEn

/**
 * Los textos de las ilustraciones de Música (MusicaInicio, MusicaAlbum, MusicaBuscar, MusicaLetras, MusicaBigPicture,
 * MusicaAjustes, MiniReproductor). Solo para pruebas y capturas: la app real nunca usa la muestra.
 */
object MuestraMusica {
    // los colores de las portadas de las ilustraciones
    const val Morado = 0xFF3D2E7AL
    const val Vino = 0xFF7A2E5AL
    const val Verde = 0xFF2E6A4EL
    const val Cafe = 0xFF7A5A2EL
    const val Azul = 0xFF2E4A7AL
    const val Rojo = 0xFF7A2E2EL
    const val VerdePc = 0xFF2E6A3AL

    private val satelites = listOf(ArtistaRef("Los Satélites", "UCsatelites"))
    private fun ruta57(n: Int, titulo: String, dur: Int) = CancionMusica(
        "yt:ruta57-$n", titulo, satelites, "Ruta 57", "OLAKruta57", dur, null, OrigenCancion.YouTube,
        EstadoDescarga.Descargada, letraGuardada = n == 1, anio = "2024", genero = "Rock alternativo", color = Azul,
    )

    /** Las 8 canciones visibles de «Ruta 57» (el álbum dice 12 canciones, 43 min). */
    val album = listOf(
        ruta57(1, "Luces de neón", 3 * 60 + 8),
        ruta57(2, "Ruta 57", 4 * 60 + 25),
        ruta57(3, "Kilómetro cero", 3 * 60 + 42),
        ruta57(4, "Marea alta", 4 * 60 + 59),
        ruta57(5, "Sin señal", 3 * 60 + 16),
        ruta57(6, "Antes del amanecer", 4 * 60 + 33),
        ruta57(7, "Último tren", 3 * 60 + 50),
        ruta57(8, "Volver a casa", 4 * 60 + 7),
    )
    val lucesDeNeon = album[0]

    val letraLucesDeNeon = """
        [00:12.00]Cruzamos la ciudad con las luces apagadas
        [00:18.50]y el radio repetía lo que nunca nos dijimos
        [00:25.00]<00:25.00> Si <00:25.40> mañana <00:26.10> no <00:26.40> llega, <00:27.20> que <00:27.60> nos <00:28.00> encuentre <00:28.90> cantando
        [00:32.00]con el volumen alto y la ventana abierta
        [00:38.50]Todo lo que fuimos cabe en esta canción
        [00:45.00]y nadie la sabe tan bien como tú y yo
        [00:51.50]Y si el camino se acaba antes que la noche
        [00:58.00]que se quede sonando lo que no supimos decir
    """.trimIndent()

    val biblioteca = listOf(
        TarjetaMusica(RefColeccion.MeGusta, "Canciones que te gustan", "Playlist · 342 canciones", descargada = true, color = Morado),
        TarjetaMusica(RefColeccion.Descargas, "Descargas", "Sin conexión · 12.1 GB", descargada = true, color = Vino),
        TarjetaMusica(RefColeccion(TipoColeccion.Playlist, "importada", "Mi playlist importada"), "Mi playlist importada", "Playlist · traída de un enlace", color = Verde),
        TarjetaMusica(RefColeccion(TipoColeccion.Artista, "UCnova", "Nova Ríos"), "Nova Ríos", "Artista", redonda = true, color = Cafe),
        TarjetaMusica(RefColeccion(TipoColeccion.Album, "OLAKruta57", "Ruta 57"), "Ruta 57", "Álbum · Los Satélites", descargada = true, color = Azul),
        TarjetaMusica(RefColeccion(TipoColeccion.Artista, "UCmar", "Mar Azul"), "Mar Azul", "Artista", redonda = true, color = Rojo),
        TarjetaMusica(RefColeccion.EnMiPc, "En mi PC", "Carpeta · 812 archivos", color = VerdePc),
    )

    private fun recomendada(n: Int, titulo: String, artista: String, color: Long) = CancionMusica("dz:$n", titulo, listOf(ArtistaRef(artista)), color = color, duracionSeg = 180 + n)
    private val recomendadas = listOf(
        recomendada(1, "Faro", "Mar Azul", Azul), recomendada(2, "Kilómetro cero", "Los Satélites", Verde), recomendada(3, "Apagadas", "Nova Ríos", Vino), recomendada(4, "Última función", "Delta Norte", Cafe),
        recomendada(5, "Cartas de sal", "Mar Azul", Morado), recomendada(6, "Neón", "Aurora Gris", Rojo), recomendada(7, "Las tres y media", "Los Satélites", Azul), recomendada(8, "Volver", "Nova Ríos", Verde),
    )

    val inicio = VistaInicioMusica(
        saludo = "Buenas noches",
        estantes = listOf(
            EstanteMusica("para-ti", "Recomendado para ti", "Porque escuchas a Nova Ríos, Mar Azul y Los Satélites", recomendadas),
            EstanteMusica("mes", "Música popular este mes", "Lo más escuchado en México · Apple Music", recomendadas.reversed().map { it.copy(id = it.id + "m") }),
            EstanteMusica("anio", "Top éxitos del año", "2026 · de la playlist «Éxitos 2026» de Deezer", recomendadas.shuffled(kotlin.random.Random(3)).map { it.copy(id = it.id + "a") }),
            EstanteMusica("estrenos", "Nuevos lanzamientos", "De Nova Ríos y lo más reciente en México", recomendadas.shuffled(kotlin.random.Random(5)).map { it.copy(id = it.id + "e") }),
        ),
        accesos = listOf(
            TarjetaMusica(RefColeccion.MeGusta, "Canciones que te gustan", "", color = Morado),
            TarjetaMusica(RefColeccion.Descargas, "Descargas", "", color = Vino),
            TarjetaMusica(RefColeccion(TipoColeccion.Playlist, "importada", "Mi playlist importada"), "Mi playlist importada", "", color = Verde),
            TarjetaMusica(RefColeccion(TipoColeccion.Album, "OLAKruta57", "Ruta 57"), "Ruta 57", "", color = Azul),
            TarjetaMusica(RefColeccion(TipoColeccion.PlaylistInternet, "RDnova", "Mix de Nova Ríos"), "Mix de Nova Ríos", "", color = Cafe),
            TarjetaMusica(RefColeccion(TipoColeccion.Playlist, "manejar", "Para manejar"), "Para manejar", "", color = Rojo),
            TarjetaMusica(RefColeccion(TipoColeccion.Relacionadas, "top", "Lo más escuchado"), "Lo más escuchado", "", color = 0xFF2F6E3BL),
            TarjetaMusica(RefColeccion.EnMiPc, "En mi PC", "", color = 0xFF5A2E7AL),
        ),
        hechoParaTi = listOf(
            TarjetaMusica(RefColeccion(TipoColeccion.PlaylistInternet, "RDmix1", "Mix diario 1"), "Mix diario 1", "Nova Ríos, Mar Azul y más", color = Vino),
            TarjetaMusica(RefColeccion(TipoColeccion.PlaylistInternet, "RDmix2", "Mix diario 2"), "Mix diario 2", "Los Satélites y más", color = Verde),
            TarjetaMusica(RefColeccion(TipoColeccion.PlaylistInternet, "RDsemana", "Descubrimiento semanal"), "Descubrimiento semanal", "Música nueva para ti", color = Morado),
            TarjetaMusica(RefColeccion(TipoColeccion.PlaylistInternet, "RDradar", "Radar de novedades"), "Radar de novedades", "Lo último de tus artistas", color = Cafe),
            TarjetaMusica(RefColeccion(TipoColeccion.PlaylistInternet, "RDfoco", "Para concentrarte"), "Para concentrarte", "Instrumental", color = Azul),
        ),
        recientes = listOf(
            TarjetaMusica(RefColeccion(TipoColeccion.Artista, "UCnova", "Nova Ríos"), "Nova Ríos", "Artista", redonda = true, color = 0xFF6B2E2EL),
            TarjetaMusica(RefColeccion(TipoColeccion.Album, "OLAKruta57", "Ruta 57"), "Ruta 57", "Álbum", color = 0xFF2F6E3BL),
            TarjetaMusica(RefColeccion(TipoColeccion.Artista, "UCmar", "Mar Azul"), "Mar Azul", "Artista", redonda = true, color = 0xFF5A2E7AL),
            TarjetaMusica(RefColeccion(TipoColeccion.Playlist, "noches", "Noches largas"), "Noches largas", "Playlist", color = Morado),
            TarjetaMusica(RefColeccion(TipoColeccion.Playlist, "lofi", "Lo-fi para jugar"), "Lo-fi para jugar", "Playlist", color = Vino),
        ),
        sigueEscuchando = listOf(
            TarjetaMusica(RefColeccion.MeGusta, "Canciones que te gustan", "342 canciones", color = Morado),
            TarjetaMusica(RefColeccion(TipoColeccion.PlaylistInternet, "RDmix1", "Mix diario 1"), "Mix diario 1", "Nova Ríos y más", color = Vino),
            TarjetaMusica(RefColeccion(TipoColeccion.Album, "OLAKruta57", "Ruta 57"), "Ruta 57", "Los Satélites", color = Verde),
            TarjetaMusica(RefColeccion(TipoColeccion.Playlist, "manejar", "Para manejar"), "Para manejar", "Playlist importada", color = Cafe),
            TarjetaMusica(RefColeccion.Descargas, "Descargas", "Sin conexión", color = Azul),
            TarjetaMusica(RefColeccion(TipoColeccion.Playlist, "lofi", "Lo-fi para jugar"), "Lo-fi para jugar", "Playlist", color = Rojo),
        ),
        tusArtistas = listOf(
            "Nova Ríos" to Cafe, "Mar Azul" to Azul, "Los Satélites" to Rojo, "Faro Norte" to VerdePc,
            "Luna Roja" to 0xFF5A2E6AL, "Delta" to Morado, "Sur 9" to Vino, "Niebla" to Verde,
        ).map { (n, c) -> TarjetaMusica(RefColeccion(TipoColeccion.Artista, "UC$n", n), n, "Artista", redonda = true, color = c) },
    )

    /** La búsqueda de MusicaBuscar: «luces apagadas». */
    val busqueda = VistaBuscarMusica(
        texto = "luces apagadas",
        principal = lucesDeNeon,
        principalPorLetra = true,
        canciones = listOf(
            lucesDeNeon,
            CancionMusica("yt:apagadas", "Apagadas", listOf(ArtistaRef("Mar Azul", "UCmar")), duracionSeg = 2 * 60 + 51, color = Rojo),
            CancionMusica("yt:lucesciudad", "Luces de la ciudad", listOf(ArtistaRef("Nova Ríos", "UCnova")), duracionSeg = 3 * 60 + 37, color = Cafe),
            CancionMusica("pc:C:/Música/ciudad apagada.mp3", "Ciudad apagada (en vivo)", satelites, duracionSeg = 4 * 60 + 12, origen = OrigenCancion.MiPc, color = VerdePc),
        ),
        conLetra = setOf(lucesDeNeon.id),
        porLetra = listOf(
            CoincidenciaLetra(lucesDeNeon, "“…cruzamos la ciudad con las luces apagadas …”"),
            CoincidenciaLetra(CancionMusica("yt:faro", "Faro", listOf(ArtistaRef("Mar Azul", "UCmar")), color = Azul), "“…dejamos las luces apagadas para ver el mar…”"),
            CoincidenciaLetra(CancionMusica("yt:madrugada", "Madrugada", listOf(ArtistaRef("Nova Ríos", "UCnova")), color = Morado), "“…con las luces apagadas te escuché llegar…”"),
        ),
        playlists = listOf(
            PlaylistInternet("Para manejar", "YouTube Music", 52, "https://music.youtube.com/playlist?list=PLmanejar", coincideNombre = true,
                ref = RefColeccion(TipoColeccion.PlaylistInternet, "PLmanejar", "Para manejar")),
            PlaylistInternet("Para manejar (remix)", "Spotify", 38, "https://open.spotify.com/playlist/remix"),
            PlaylistInternet("Manejar de noche", "Deezer", 61, "https://www.deezer.com/playlist/noche"),
        ),
    )

    val importacion = ImportacionMusica(
        nombre = "Para manejar", servicio = "YouTube Music", total = 52, encontradas = 48, revisadas = 48,
        porRevisar = List(4) { PorRevisar("Canción $it — Artista", null) }, terminada = true, playlistId = "manejar",
    )

    val espacio = EspacioMusica(
        canciones = 12_100L * 1_048_576 / 1000 * 1024, portadas = 410L * 1_048_576, letras = 20L * 1_048_576, cache = 1_229L * 1_048_576,
        libreEnDisco = 312L * 1_073_741_824, unidad = "D:", numCanciones = 3560, numLetras = 3560, numAlbumes = 274, numArtistas = 151, numPlaylists = 12,
    )

    val ajustes = AjustesMusica(carpeta = "D:\\AIO\\Música")
}

/**
 * Un motor de Música en memoria con los datos de las ilustraciones. Reproduce «de mentira» (sin audio): la cola,
 * pausar, siguiente, aleatorio y repetir funcionan para las pruebas.
 */
class MotorMusicaMuestra(
    /** La portada (un archivo) de una canción o lista por su id: las capturas la ponen para ver las portadas y el fondo desenfocado. */
    private val portadaDe: (String) -> String? = { null },
) : MotorMusica {
    private fun con(c: CancionMusica) = c.copy(portada = c.portada ?: portadaDe(c.albumId ?: c.id))
    private fun con(t: TarjetaMusica) = t.copy(portada = t.portada ?: portadaDe(t.ref.id.ifEmpty { t.ref.tipo.name }))
    private val canciones = MuestraMusica.album.map(::con)

    private val laCola = ColaMusica(kotlin.random.Random(7))
    private var vista by mutableStateOf(
        VistaReproduccion(
            actual = canciones[0], estado = EstadoSonido.Sonando, posicionMs = 102_000, duracionMs = 238_000,
            cola = canciones, indice = 0, lineaLetra = "y el radio repetía lo que nunca nos dijimos",
        ),
    )
    private var ajustesActuales by mutableStateOf(MuestraMusica.ajustes)
    private val meGusta = mutableStateListOf(MuestraMusica.lucesDeNeon.id)
    private val playlists = mutableStateListOf(TarjetaMusica(RefColeccion(TipoColeccion.Playlist, "importada", "Mi playlist importada"), "Mi playlist importada", "Playlist"))
    private var importacion by mutableStateOf<ImportacionMusica?>(null)
    private var desfase by mutableStateOf(0L)
    /** Dónde va la letra en las capturas (27.42 s: «que» a la mitad, como en MusicaLetras). */
    var posicionLetraMs by mutableStateOf(27_420L)
    var servicios = ServiciosMusica()
        private set
    /** Lo que se pidió (para las pruebas). */
    val registro = mutableListOf<String>()

    init {
        laCola.poner(canciones, 0, enAleatorio = false)
    }

    private fun publicar(estado: EstadoSonido = vista.estado, pos: Long = vista.posicionMs) {
        val a = laCola.actual
        vista = vista.copy(
            actual = a, estado = if (a == null) EstadoSonido.Detenido else estado, posicionMs = pos,
            duracionMs = (a?.duracionSeg ?: 0) * 1000L, cola = laCola.cola, indice = laCola.indice,
            aleatorio = laCola.aleatorio, repetir = laCola.repetir, desde = laCola.desde,
        )
    }

    @Composable override fun vistaInicio() = MuestraMusica.inicio.let { v ->
        v.copy(
            accesos = v.accesos.map(::con), hechoParaTi = v.hechoParaTi.map(::con), recientes = v.recientes.map(::con),
            sigueEscuchando = v.sigueEscuchando.map(::con), tusArtistas = v.tusArtistas.map(::con),
        )
    }
    @Composable override fun vistaBiblioteca(filtro: FiltroBiblioteca?) = VistaBibliotecaMusica(
        MuestraMusica.biblioteca.map(::con).filter { t ->
            when (filtro) {
                null -> true
                FiltroBiblioteca.Playlists -> t.ref.tipo in setOf(TipoColeccion.Playlist, TipoColeccion.MeGusta, TipoColeccion.PlaylistInternet)
                FiltroBiblioteca.Albumes -> t.ref.tipo == TipoColeccion.Album
                FiltroBiblioteca.Artistas -> t.ref.tipo == TipoColeccion.Artista
                FiltroBiblioteca.Descargado -> t.descargada
                FiltroBiblioteca.EnMiPc -> t.ref.tipo == TipoColeccion.EnMiPc
            }
        },
    )

    @Composable override fun vistaColeccion(ref: RefColeccion): VistaColeccionMusica = when (ref.tipo) {
        TipoColeccion.Album -> VistaColeccionMusica(
            ref, "Ruta 57", "Álbum", "Los Satélites · 2024 · 12 canciones, 43 min · descargado (41 MB)", color = MuestraMusica.Azul, portada = portadaDe(ref.id),
            canciones = canciones, artistas = listOf(ArtistaRef("Los Satélites", "UCsatelites")), guardada = true, descargada = true,
            bytesDescargados = 41L * 1_048_576, enlace = "https://music.youtube.com/playlist?list=OLAKruta57",
        )
        TipoColeccion.MeGusta -> VistaColeccionMusica(ref, "Canciones que te gustan", "Playlist", "342 canciones",
            canciones = canciones.filter { it.id in meGusta }, guardada = true, color = MuestraMusica.Morado)
        else -> VistaColeccionMusica(ref, ref.titulo, ref.tipo.titulo, "${MuestraMusica.album.size} canciones", canciones = canciones,
            editable = ref.tipo == TipoColeccion.Playlist)
    }

    @Composable override fun vistaArtista(id: String, nombre: String) = VistaArtistaMusica(
        id, nombre.ifEmpty { "Los Satélites" }, populares = canciones,
        portada = portadaDe(id), albumes = listOf(con(MuestraMusica.biblioteca[4])),
    )

    @Composable override fun vistaBuscar(texto: String, filtro: FiltroBuscarMusica): VistaBuscarMusica =
        if (texto.isBlank()) VistaBuscarMusica("", recientes = listOf("luces apagadas", "Nova Ríos")) else MuestraMusica.busqueda.let { b ->
            b.copy(texto = texto, principal = b.principal?.let(::con), canciones = b.canciones.map(::con), porLetra = b.porLetra.map { it.copy(cancion = con(it.cancion)) })
        }

    @Composable override fun vistaLetras(): VistaLetrasMusica {
        val l = leerLetra(MuestraMusica.letraLucesDeNeon)
        val letra = LetraMusica(MuestraMusica.lucesDeNeon.id, l.lineas, l.sincronizada, l.porPalabra, FuenteLetra.Guardada, desfase)
        return VistaLetrasMusica(vista.actual ?: MuestraMusica.lucesDeNeon, letra, lineaEn(letra.lineas, posicionLetraMs, desfase), posicionMs = posicionLetraMs - desfase)
    }

    @Composable override fun vistaReproduccion() = vista
    @Composable override fun vistaAjustes() = VistaAjustesMusica(
        ajustesActuales, MuestraMusica.espacio, listOf(SalidaAudio("auto", "Predeterminada de Windows")), archivosPc = 812,
    )

    override fun vistaLiberar(tipo: TipoLiberar) = MuestraMusica.album.map {
        ElementoLiberable(it.id, it.titulo, it.artista, 3_400_000, 1)
    }

    @Composable override fun vistaImportacion() = importacion
    override val ahora: VistaReproduccion get() = vista
    override val ajustes: AjustesMusica get() = ajustesActuales

    override fun reproducir(canciones: List<CancionMusica>, desde: Int, aleatorio: Boolean, origen: RefColeccion?) {
        laCola.poner(canciones, desde, aleatorio, origen)
        publicar(EstadoSonido.Sonando, 0)
        servicios.alEmpezarMusica()
    }

    override fun reproducirColeccion(ref: RefColeccion, aleatorio: Boolean) = reproducir(canciones, 0, aleatorio, ref)
    override fun agregarACola(canciones: List<CancionMusica>, siguiente: Boolean) { laCola.agregar(canciones, siguiente); publicar() }
    override fun agregarColeccionACola(ref: RefColeccion, siguiente: Boolean) = agregarACola(canciones, siguiente)
    override fun agregarColeccionAPlaylist(ref: RefColeccion, playlistId: String?) {
        if (playlistId == null) crearPlaylist(ref.titulo, MuestraMusica.album) else agregarAPlaylist(playlistId, MuestraMusica.album)
    }
    override fun alternarPausa() = if (vista.sonando) pausar() else reanudar()
    override fun pausar() {
        if (vista.estado == EstadoSonido.EnPausa) return
        publicar(EstadoSonido.EnPausa)
        servicios.alPausarMusica()
    }
    override fun reanudar() {
        if (laCola.actual == null) return
        publicar(EstadoSonido.Sonando)
        servicios.alEmpezarMusica()
    }
    override fun siguiente() { if (laCola.siguiente() == null) publicar(EstadoSonido.Detenido, 0) else publicar(pos = 0) }
    override fun anterior() { if (vista.posicionMs > 3000) publicar(pos = 0) else { laCola.anterior(); publicar(pos = 0) } }
    override fun irA(ms: Long) = publicar(pos = ms.coerceIn(0, vista.duracionMs))
    override fun adelantar(segundos: Int) = irA(vista.posicionMs + segundos * 1000L)
    override fun cambiarVolumen(volumen: Int) { vista = vista.copy(volumen = volumen.coerceIn(0, 100)) }
    override fun alternarSilencio() { vista = vista.copy(silencio = !vista.silencio) }
    override fun alternarAleatorio() { laCola.alternarAleatorio(); publicar() }
    override fun cambiarRepetir() { laCola.repetir = Repetir.entries[(laCola.repetir.ordinal + 1) % Repetir.entries.size]; publicar() }
    override fun detener() { laCola.vaciar(); publicar(EstadoSonido.Detenido, 0); servicios.alPausarMusica() }
    override fun reproducirDeCola(indice: Int) { laCola.irA(indice); publicar(EstadoSonido.Sonando, 0) }
    override fun quitarDeCola(indice: Int) { laCola.quitar(indice); publicar() }
    override fun moverEnCola(desde: Int, hasta: Int) { laCola.mover(desde, hasta); publicar() }
    override fun limpiarCola() { laCola.limpiarSiguientes(); publicar() }

    override fun alternarMeGusta(cancion: CancionMusica) { if (!meGusta.remove(cancion.id)) meGusta.add(cancion.id) }
    override fun esMeGusta(cancionId: String) = cancionId in meGusta
    override fun escuchadas(cuantas: Int) = canciones.take(cuantas)
    override fun gustadas(cuantas: Int) = canciones.filter { it.id in meGusta }.take(cuantas)
    override fun alternarGuardado(ref: RefColeccion) { registro += "guardar ${ref.id}" }
    override fun crearPlaylist(nombre: String, canciones: List<CancionMusica>): String {
        val id = "p${playlists.size}"
        playlists += TarjetaMusica(RefColeccion(TipoColeccion.Playlist, id, nombre), nombre, "Playlist · ${canciones.size} canciones")
        return id
    }
    override fun agregarAPlaylist(playlistId: String, canciones: List<CancionMusica>) { registro += "agregar $playlistId ${canciones.size}" }
    override fun quitarDePlaylist(playlistId: String, cancionId: String) { registro += "quitar $playlistId $cancionId" }
    override fun renombrarPlaylist(playlistId: String, nombre: String) { registro += "renombrar $playlistId" }
    override fun borrarPlaylist(playlistId: String) { playlists.removeAll { it.ref.id == playlistId } }
    override fun misPlaylists(): List<TarjetaMusica> = playlists.toList()
    override fun enlace(cancion: CancionMusica) =
        if (cancion.origen == OrigenCancion.YouTube) "https://music.youtube.com/watch?v=${cancion.id.removePrefix("yt:")}" else null
    override fun relacionadas(cancion: CancionMusica, tipo: BusquedaRelacionada) =
        RefColeccion(TipoColeccion.Relacionadas, "${tipo.name}:${cancion.id}", "${tipo.titulo}: ${cancion.titulo}")
    /** Lo que se halla al buscar el álbum de una canción que no lo dice (las pruebas lo cambian; también tarda lo que quieran). */
    var buscarAlbum: suspend (CancionMusica) -> ResultadoAlbum = { c ->
        if (lugarDeCancion(MuestraMusica.album, c) >= 0) ResultadoAlbum.Hallado(RefColeccion(TipoColeccion.Album, "OLAKruta57", "Ruta 57")) else ResultadoAlbum.NoHallado
    }
    override suspend fun albumDe(cancion: CancionMusica): ResultadoAlbum { registro += "album ${cancion.id}"; return buscarAlbum(cancion) }
    override fun guardarBusqueda(texto: String) { registro += "buscar $texto" }
    override fun descargar(canciones: List<CancionMusica>) { registro += "descargar ${canciones.size}" }
    override fun descargarColeccion(ref: RefColeccion) { registro += "descargar ${ref.id}" }
    override fun quitarDescarga(cancion: CancionMusica) { registro += "quitar descarga ${cancion.id}" }
    override fun cancelarDescargas() = Unit
    override fun importar(enlaceOArchivo: String) { importacion = MuestraMusica.importacion }
    override fun resolverRevision(indice: Int, otra: CancionMusica?, descartar: Boolean) {
        val i = importacion ?: return
        importacion = i.copy(porRevisar = i.porRevisar.filterIndexed { n, _ -> n != indice }, revisadas = i.revisadas + 1)
    }
    override fun cerrarImportacion() { importacion = null }
    override fun ajustarSincronia(deltaMs: Long) { desfase += deltaMs }
    override fun buscarLetraOtraVez() = Unit
    override fun cambiarAjustes(cambio: (AjustesMusica) -> AjustesMusica) { ajustesActuales = cambio(ajustesActuales) }
    override suspend fun moverCarpeta(nueva: String): String? { ajustesActuales = ajustesActuales.copy(carpeta = nueva); return null }
    override fun liberar(tipo: TipoLiberar, ids: Collection<String>) { registro += "liberar ${tipo.name} ${ids.size}" }
    override fun agregarCarpetaPc(ruta: String) { ajustesActuales = ajustesActuales.copy(carpetasPc = ajustesActuales.carpetasPc + ruta) }
    override fun quitarCarpetaPc(ruta: String) { ajustesActuales = ajustesActuales.copy(carpetasPc = ajustesActuales.carpetasPc - ruta) }
    override fun buscarEnPc() = Unit
    override fun conectar(servicios: ServiciosMusica) { this.servicios = servicios }
    override fun cerrar() = Unit
}
