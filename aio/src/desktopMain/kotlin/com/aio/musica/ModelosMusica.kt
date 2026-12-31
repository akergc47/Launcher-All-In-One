package com.aio.musica

/*
 * Contrato de Música (bloque 5): los modelos y las vistas que leen las pantallas. Todo lo que dibujan
 * MusicaInicio, MusicaAlbum, MusicaBuscar, MusicaLetras, MusicaBigPicture, MusicaAjustes y MiniReproductor
 * (diseno/ilustraciones) sale de aquí. Las pantallas nunca tocan YouTube, mpv ni los archivos: solo [MotorMusica].
 */

/** De dónde sale una canción. Lo de «En mi PC» nunca se convierte ni se borra. */
enum class OrigenCancion { YouTube, MiPc }

/** Un artista tal como se nombra en una canción (id: el canal de YouTube Music; null si no se sabe). */
data class ArtistaRef(val nombre: String, val id: String? = null)

/** Cómo va la descarga de una canción. */
enum class EstadoDescarga { No, EnCola, Bajando, Descargada, Error }

/**
 * Una canción. [id] es único en AIO: «yt:<videoId>» (YouTube Music), «pc:<ruta>» (un archivo de tu PC) o, si salió de las
 * recomendaciones, «am:<id>» (Apple Music) y «dz:<id>» (Deezer): esas se buscan en YouTube Music al ponerlas ([video]).
 * [portada]: dirección (https://…) o ruta de archivo; null si no hay. [color]: ARGB para el fondo cuando no hay portada
 * (lo pone la muestra; el motor real lo deja en null y la pantalla saca uno estable del id).
 */
data class CancionMusica(
    val id: String,
    val titulo: String,
    val artistas: List<ArtistaRef>,
    val album: String? = null,
    /** El álbum en YouTube Music («OLAK5uy_…» o «MPREb_…»); null si no se sabe. */
    val albumId: String? = null,
    val duracionSeg: Int = 0,
    val portada: String? = null,
    val origen: OrigenCancion = OrigenCancion.YouTube,
    val descarga: EstadoDescarga = EstadoDescarga.No,
    /** La letra está guardada junto a la canción. */
    val letraGuardada: Boolean = false,
    val anio: String? = null,
    val genero: String? = null,
    val color: Long? = null,
    /** El video de YouTube Music de una canción de las recomendaciones; null: todavía no se busca. */
    val video: String? = null,
    /** Cuánto lleva la descarga (0..100); solo cuenta con [EstadoDescarga.Bajando]. */
    val progreso: Int = 0,
) {
    /** Su id en YouTube Music; null: es de tu PC o todavía no se busca. */
    val videoId: String? get() = if (id.startsWith("yt:")) id.removePrefix("yt:") else video
    /** «Los Satélites, Mar Azul». */
    val artista: String get() = artistas.joinToString(", ") { it.nombre }
    val descargada: Boolean get() = descarga == EstadoDescarga.Descargada || origen == OrigenCancion.MiPc
    /** «3:08». */
    val duracion: String get() = formatoTiempo(duracionSeg * 1000L)
}

/** «3:08», «1:02:45». */
fun formatoTiempo(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val ss = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, ss) else "%d:%02d".format(m, ss)
}

/** Qué es lo que se abre en la página de lista (álbum, playlist…). */
enum class TipoColeccion(val titulo: String) {
    Album("Álbum"),
    /** Una playlist tuya (guardada en AIO). */
    Playlist("Playlist"),
    /** Una playlist de YouTube Music (o un mix) que no es tuya. */
    PlaylistInternet("Playlist"),
    MeGusta("Playlist"),
    Descargas("Sin conexión"),
    EnMiPc("Carpeta"),
    /** Lo que trae «Buscar ›» del menú (similares, más del artista, del género, colaboradores). */
    Relacionadas("Canciones"),
    Artista("Artista"),
}

/**
 * Lo que identifica una lista para abrirla: [id] depende del tipo (id de álbum o playlist de YouTube Music, id de tu
 * playlist, id del canal del artista; vacío para Me gusta, Descargas y En mi PC). [titulo] se muestra mientras carga.
 */
data class RefColeccion(val tipo: TipoColeccion, val id: String = "", val titulo: String = "") {
    companion object {
        val MeGusta = RefColeccion(TipoColeccion.MeGusta, "", "Canciones que te gustan")
        val Descargas = RefColeccion(TipoColeccion.Descargas, "", "Descargas")
        val EnMiPc = RefColeccion(TipoColeccion.EnMiPc, "", "En mi PC")
    }
}

/** Una tarjeta (biblioteca de la izquierda, filas del Inicio, Big Picture, resultados de playlists…). */
data class TarjetaMusica(
    val ref: RefColeccion,
    val titulo: String,
    /** «Playlist · 342 canciones», «Álbum · Los Satélites», «Artista», «Sin conexión · 12.1 GB». */
    val detalle: String,
    val portada: String? = null,
    /** Hay algo descargado (la flechita verde de la ilustración). */
    val descargada: Boolean = false,
    /** Artista: portada redonda. */
    val redonda: Boolean = false,
    val color: Long? = null,
)

/** El estado de lo que viene de internet. */
enum class CargaMusica { Cargando, Lista, Error }

/** Los filtros de «Tu biblioteca» (los chips de la izquierda). */
enum class FiltroBiblioteca(val titulo: String) {
    Playlists("Playlists"), Albumes("Álbumes"), Artistas("Artistas"), Descargado("Descargado"), EnMiPc("En mi PC")
}

/** «Tu biblioteca»: Me gusta, Descargas, tus playlists, álbumes y artistas guardados, En mi PC. */
data class VistaBibliotecaMusica(val tarjetas: List<TarjetaMusica>)

/** Una fila de recomendaciones del principio de Música. [detalle]: de dónde sale («Lo más escuchado en México · Apple Music»). */
data class EstanteMusica(val clave: String, val titulo: String, val detalle: String, val canciones: List<CancionMusica>)

/**
 * El Inicio de Música: «Buenas noches» con los accesos rápidos, «Hecho para ti» (mixes de tus artistas),
 * «Escuchado recientemente», y en Big Picture «Sigue escuchando» y «Tus artistas».
 */
data class VistaInicioMusica(
    /** «Buenas noches» / «Buenos días» / «Buenas tardes». */
    val saludo: String,
    val accesos: List<TarjetaMusica>,
    val hechoParaTi: List<TarjetaMusica>,
    val recientes: List<TarjetaMusica>,
    val sigueEscuchando: List<TarjetaMusica>,
    val tusArtistas: List<TarjetaMusica>,
    /** Las recomendaciones, siempre hasta arriba: cambian con lo que escuchas y buscas al volver a abrir Música. */
    val estantes: List<EstanteMusica> = emptyList(),
    /** Se están poniendo al día. */
    val actualizando: Boolean = false,
    /** Por qué no son de ahora («Sin internet · son las de hace 3 h»); null: están al día. */
    val avisoEstantes: String? = null,
    /** Sin nada escuchado ni guardado aún (la pantalla invita a buscar). */
    val vacio: Boolean = false,
)

/** La página de un álbum, una playlist, Me gusta, Descargas, En mi PC o «Buscar ›». */
data class VistaColeccionMusica(
    val ref: RefColeccion,
    val titulo: String,
    /** «Álbum», «Playlist»… (la línea de arriba del título). */
    val tipo: String,
    /** «Los Satélites · 2024 · 12 canciones, 43 min · descargado (41 MB)». */
    val detalle: String,
    val portada: String? = null,
    val color: Long? = null,
    val canciones: List<CancionMusica> = emptyList(),
    val artistas: List<ArtistaRef> = emptyList(),
    /** Guardado en tu biblioteca (álbum o playlist de internet). Tus playlists siempre lo están. */
    val guardada: Boolean = false,
    /** Todas las canciones descargadas. */
    val descargada: Boolean = false,
    /** Cuántas se están bajando ahora. */
    val bajando: Int = 0,
    /** Lo que lleva de bajar lo pendiente de esta lista (0..100, el promedio de las que van o esperan). */
    val progreso: Int = 0,
    /** Bytes de lo descargado de esta lista. */
    val bytesDescargados: Long = 0,
    /** Es tuya (se puede renombrar, quitar canciones y borrar). */
    val editable: Boolean = false,
    /** Dirección para «Compartir enlace» (null si no hay: Me gusta, En mi PC). */
    val enlace: String? = null,
    val carga: CargaMusica = CargaMusica.Lista,
    val mensaje: String? = null,
)

/** La página de un artista. */
data class VistaArtistaMusica(
    val id: String,
    val nombre: String,
    val portada: String? = null,
    val populares: List<CancionMusica> = emptyList(),
    val albumes: List<TarjetaMusica> = emptyList(),
    val sencillos: List<TarjetaMusica> = emptyList(),
    val guardado: Boolean = false,
    val enlace: String? = null,
    val carga: CargaMusica = CargaMusica.Lista,
    val mensaje: String? = null,
    /** Discos de otros donde sale. */
    val apareceEn: List<TarjetaMusica> = emptyList(),
    /** Canciones de otros donde participa. */
    val colaboraciones: List<CancionMusica> = emptyList(),
    /** Playlists donde sale. */
    val playlists: List<TarjetaMusica> = emptyList(),
    /** Artistas que escuchan sus fans. */
    val relacionados: List<TarjetaMusica> = emptyList(),
    /** Todavía se buscan sus colaboraciones. */
    val buscandoMas: Boolean = false,
)

/** Los chips de Buscar. */
enum class FiltroBuscarMusica(val titulo: String) {
    Todo("Todo"), Canciones("Canciones"), Artistas("Artistas"), Albumes("Álbumes"), Playlists("Playlists"),
    Letras("Letras"), EnMiPc("En mi PC"), Descargado("Descargado"),
}

/** Una canción hallada por un pedazo de la letra: el pedazo con lo buscado («…cruzamos la ciudad con las luces apagadas…»). */
data class CoincidenciaLetra(val cancion: CancionMusica, val fragmento: String)

/** Una playlist de internet hallada por su nombre («Para manejar · YouTube Music · 52 canciones»). */
data class PlaylistInternet(
    val titulo: String,
    /** «YouTube Music», «Deezer». */
    val servicio: String,
    val canciones: Int?,
    val enlace: String,
    val portada: String? = null,
    /** Se llama igual que lo buscado («Coincide con tu nombre»). */
    val coincideNombre: Boolean = false,
    /** Se abre directo como lista (YouTube Music); si no, se importa. */
    val ref: RefColeccion? = null,
)

/** Buscar: canciones (de YouTube Music y de tu PC), por letra, álbumes, artistas y playlists de internet. */
data class VistaBuscarMusica(
    val texto: String,
    /** El mejor resultado («Resultado principal»); [principalPorLetra] si salió por la letra. */
    val principal: CancionMusica? = null,
    val principalPorLetra: Boolean = false,
    val canciones: List<CancionMusica> = emptyList(),
    /** Ids de [canciones] que tienen la letra guardada o hallada (la etiqueta «Letra»). */
    val conLetra: Set<String> = emptySet(),
    val porLetra: List<CoincidenciaLetra> = emptyList(),
    val albumes: List<TarjetaMusica> = emptyList(),
    val artistas: List<TarjetaMusica> = emptyList(),
    val playlists: List<PlaylistInternet> = emptyList(),
    val recientes: List<String> = emptyList(),
    val carga: CargaMusica = CargaMusica.Lista,
    val mensaje: String? = null,
)

/** Una palabra con su tiempo (letras con resaltado palabra por palabra). */
data class PalabraLetra(val inicioMs: Long, val texto: String)

/** Un renglón de la letra; [inicioMs] null en letras sin sincronía. */
data class LineaLetra(val inicioMs: Long?, val texto: String, val palabras: List<PalabraLetra> = emptyList(), val traduccion: String? = null)

/** De dónde salió la letra. */
enum class FuenteLetra(val titulo: String) { Guardada("Guardada sin conexión"), Internet("De LRCLIB"), Archivo("Del archivo"), Elegida("Elegida por ti") }

/** Una letra encontrada al buscarla a mano por el nombre de la canción (de LRCLIB). */
data class LetraEncontrada(
    val id: Long,
    val titulo: String,
    val artista: String,
    val album: String?,
    val duracionSeg: Int,
    val sincronizada: Boolean,
    /** El primer renglón con texto (para reconocerla). */
    val muestra: String,
)

/** La letra de una canción. */
data class LetraMusica(
    val cancionId: String,
    val lineas: List<LineaLetra>,
    val sincronizada: Boolean,
    /** Alguna línea trae tiempos por palabra (Karaoke). */
    val porPalabra: Boolean,
    val fuente: FuenteLetra,
    /** El ajuste de sincronía guardado para esta canción (ms; positivo = la letra va después). */
    val desfaseMs: Long = 0,
)

/** La pantalla de letras de la canción que suena. */
data class VistaLetrasMusica(
    val cancion: CancionMusica?,
    val letra: LetraMusica?,
    /** El renglón que se canta ahora (con el desfase aplicado); -1 antes del primero. */
    val lineaActual: Int = -1,
    val carga: CargaMusica = CargaMusica.Lista,
    /** Dónde va la canción (para pintar palabra por palabra en Karaoke). */
    val posicionMs: Long = 0,
    /** «No se encontró la letra de esta canción.» */
    val mensaje: String? = null,
)

/** Repetir: nada, toda la cola, o la canción. */
enum class Repetir { No, Todo, Una }

/** Cómo está el reproductor. */
enum class EstadoSonido { Detenido, Cargando, Sonando, EnPausa }

/**
 * Lo que suena ahora (el mini reproductor, la barra de abajo, la cola). [cola] es el orden en que se oye (ya revuelto
 * si [aleatorio]); [indice] es la que suena.
 */
data class VistaReproduccion(
    val actual: CancionMusica? = null,
    val estado: EstadoSonido = EstadoSonido.Detenido,
    val posicionMs: Long = 0,
    val duracionMs: Long = 0,
    /** 0..100. */
    val volumen: Int = 70,
    val silencio: Boolean = false,
    val aleatorio: Boolean = false,
    val repetir: Repetir = Repetir.No,
    val cola: List<CancionMusica> = emptyList(),
    val indice: Int = -1,
    /** De dónde se empezó a oír (para «Reproduciendo desde …»). */
    val desde: RefColeccion? = null,
    /** El renglón de la letra que se canta ahora (mini reproductor e Inicio); null sin letra. */
    val lineaLetra: String? = null,
    val error: String? = null,
) {
    val sonando: Boolean get() = estado == EstadoSonido.Sonando || estado == EstadoSonido.Cargando
    val progreso: Float get() = if (duracionMs > 0) (posicionMs.toFloat() / duracionMs).coerceIn(0f, 1f) else 0f
    /** Lo que viene después de la actual. */
    val siguientes: List<CancionMusica> get() = if (indice in cola.indices) cola.drop(indice + 1) else cola
}

/** «Buscar ›» del menú de clic derecho. */
enum class BusquedaRelacionada(val titulo: String) {
    Similares("Canciones similares"),
    DelArtista("Más de este artista"),
    DelGenero("Más de este género"),
    Colaboradores("Artistas que colaboran"),
}

/** Lo que se puede hacer desde el menú de clic derecho (o Menú en Big Picture), en el orden de las ilustraciones. */
enum class OpcionMenuMusica(val titulo: String) {
    Reproducir("Reproducir"),
    ReproducirDespues("Reproducir después"),
    AgregarACola("Agregar a la cola"),
    AgregarAPlaylist("Agregar a una playlist"),
    /** Big Picture, sobre una lista: «Agregar a otra playlist». */
    AgregarAOtraPlaylist("Agregar a otra playlist"),
    MeGusta("Guardar en Me gusta"),
    QuitarMeGusta("Quitar de Me gusta"),
    Descargar("Descargar canción"),
    DescargarLista("Descargar playlist"),
    QuitarDescarga("Quitar la descarga"),
    IrAlArtista("Ir al artista"),
    IrAlAlbum("Ir a álbum"),
    Buscar("Buscar"),
    VerLetras("Ver letras"),
    CompartirEnlace("Compartir enlace"),
    QuitarDePlaylist("Quitar de esta playlist"),
    /** Sobre una playlist tuya. */
    Renombrar("Renombrar playlist"),
    BorrarPlaylist("Borrar playlist"),
}

// ───────────── Importar ─────────────

/** Una canción de una playlist importada que no se halló con seguridad («4 por revisar»). */
data class PorRevisar(
    /** Lo que decía la lista original («Título — Artista»). */
    val original: String,
    /** Lo mejor que se halló (null: nada). */
    val propuesta: CancionMusica?,
)

/** «Importando «Para manejar» · 48 de 52 encontradas · 4 por revisar». */
data class ImportacionMusica(
    val nombre: String,
    val servicio: String,
    val total: Int,
    val encontradas: Int,
    val revisadas: Int,
    val porRevisar: List<PorRevisar>,
    val terminada: Boolean,
    /** La playlist que se va armando (null hasta crearla). */
    val playlistId: String? = null,
    val error: String? = null,
)

/** Los servicios de los que se importa («YouTube Music Spotify Apple Music Deezer Archivo .m3u / .csv»). */
val ServiciosImportar = listOf("YouTube Music", "Spotify", "Apple Music", "Deezer", "Archivo .m3u / .csv")

// ───────────── Ajustes (Configuración › Música) ─────────────

/** Calidad de descarga (y de reproducción por internet). Las medidas son para una canción de 3:30. */
enum class CalidadMusica(val titulo: String, val detalle: String) {
    Ahorro("Ahorro", "Opus ~70 kbps · ~1.8 MB por canción"),
    Alta("Alta (recomendada)", "Opus ~130 kbps · ~3.4 MB · sin recomprimir"),
    Maxima("Máxima", "La mejor disponible · hasta ~4.5 MB"),
}

/**
 * Los dos estilos de Música. Cada uno tiene su propia distribución, orden y comportamiento (no es un cambio de colores):
 * [Barra] tiene la biblioteca en una barra lateral, estantes en el Inicio, el reproductor fijo abajo y la cola a la
 * derecha; [Tarjetas] tiene una barra lateral por secciones, tarjetas grandes, el reproductor flotante abajo y las letras
 * a pantalla completa junto a la portada.
 */
enum class EstiloMusica(val titulo: String, val descripcion: String) {
    Tarjetas(
        "Estilo Tarjetas",
        "Barra lateral por secciones (Escuchar ahora, Explorar, tu biblioteca y tus playlists), tarjetas grandes, reproductor flotante abajo y letras a pantalla completa junto a la portada. Acento rojo.",
    ),
    Barra(
        "Estilo Barra",
        "Tu biblioteca siempre a la izquierda, Inicio con accesos y estantes, reproductor fijo abajo, cola en un panel a la derecha y letras sobre el color de la portada. Acento verde.",
    ),
}

/** Lo que se ajusta en Configuración › Música (las páginas del menú de MusicaAjustes). */
data class AjustesMusica(
    // Reproducción
    val calidad: CalidadMusica = CalidadMusica.Alta,
    /** Iguala el volumen entre canciones (filtro dynaudnorm de mpv). */
    val normalizar: Boolean = false,
    /** Al terminar la cola sigue con canciones parecidas. */
    val reproduccionAutomatica: Boolean = true,
    // Descargas y espacio
    /** Carpeta de música: dentro se guarda «<artista>\<álbum>\<canción>». */
    val carpeta: String = "",
    val mantenerMeGusta: Boolean = true,
    val borrarSinEscuchar60: Boolean = false,
    // Aspecto
    /** Cómo se ve Música (Configuración › Música › Aspecto). De fábrica, el de tarjetas grandes. */
    val estilo: EstiloMusica = EstiloMusica.Tarjetas,
    // Letras
    /** Tamaño del texto de las letras: −2..+4 pasos (A− / A+). */
    val tamanoLetras: Int = 0,
    val traduccion: Boolean = false,
    /** Idioma de la traducción (código de dos letras). */
    val idiomaTraduccion: String = "es",
    /** Buscar y guardar la letra al descargar o al oír una canción. */
    val guardarLetras: Boolean = true,
    // Música de mi PC
    val carpetasPc: List<String> = emptyList(),
    val buscarPcAlIniciar: Boolean = true,
    // Mini reproductor y audio
    /** Salida de audio (nombre de mpv; «auto» = la de Windows). */
    val salidaAudio: String = "auto",
    val volumen: Int = 70,
)

/** Una salida de audio de la PC (de mpv: «audio-device-list»). */
data class SalidaAudio(val id: String, val nombre: String)

/** «Espacio usado por Música»: lo de cada parte (bytes) y lo que queda en el disco. */
data class EspacioMusica(
    val canciones: Long,
    val portadas: Long,
    val letras: Long,
    val cache: Long,
    val libreEnDisco: Long,
    /** «D:». */
    val unidad: String,
    val numCanciones: Int,
    val numLetras: Int,
    val numAlbumes: Int,
    val numArtistas: Int,
    val numPlaylists: Int,
) {
    val total: Long get() = canciones + portadas + letras + cache
}

/** Liberar espacio: «Por canción», «Por álbum», «Por artista», «Por playlist», «Solo letras», «Todo». */
enum class TipoLiberar(val titulo: String) {
    Cancion("Por canción"), Album("Por álbum"), Artista("Por artista"), Playlist("Por playlist"), Letras("Solo letras"), Todo("Todo")
}

/** Algo que se puede borrar en «Elegir…» (una canción, un álbum, un artista o una playlist con lo que ocupa). */
data class ElementoLiberable(val id: String, val titulo: String, val detalle: String, val bytes: Long, val canciones: Int)

/** Configuración › Música. */
data class VistaAjustesMusica(
    val ajustes: AjustesMusica,
    val espacio: EspacioMusica?,
    val salidas: List<SalidaAudio> = emptyList(),
    /** «En mi PC»: cuántos archivos hay y si se está buscando. */
    val archivosPc: Int = 0,
    val buscandoPc: Boolean = false,
    /** YouTube Music se usa sin cuenta (no hay inicio de sesión en AIO). */
    val cuenta: String = "Sin cuenta: AIO usa YouTube Music sin iniciar sesión.",
)

/** «1.2 GB», «20 MB». */
fun tamanoLegible(bytes: Long): String {
    val mb = bytes / 1_048_576.0
    return when {
        mb >= 100 * 1024 -> "${Math.round(mb / 1024)} GB"
        mb >= 100 -> "%.1f GB".format(java.util.Locale.US, mb / 1024)
        mb >= 10 -> "${Math.round(mb)} MB"
        mb >= 0.1 -> "%.1f MB".format(java.util.Locale.US, mb)
        bytes > 0 -> "${(bytes / 1024).coerceAtLeast(1)} KB"
        else -> "0 MB"
    }
}
