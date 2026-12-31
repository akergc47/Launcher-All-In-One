package com.aio.musica

import androidx.compose.runtime.Composable

/**
 * Lo que Música pide a su motor. La app real usa [com.aio.musica.motor.MotorMusicaReal] (YouTube Music con
 * NewPipeExtractor, letras de LRCLIB, «En mi PC» y libmpv sin video); las pruebas y las capturas usan
 * [com.aio.datos.MotorMusicaMuestra]. La app nunca usa la muestra.
 *
 * Las vistas se leen dentro de una composición (son estado de Compose: cambian solas). Las acciones se llaman desde
 * el hilo de la interfaz; lo lento (red, disco, mpv) lo hace el motor en segundo plano.
 */
interface MotorMusica {
    // ───────────── Vistas ─────────────

    @Composable fun vistaInicio(): VistaInicioMusica

    /**
     * Se abrió la pantalla de Música: las recomendaciones del Inicio se ponen al día en segundo plano (la primera vez desde que
     * se abrió AIO siempre; después, si pasó un rato o si escuchaste o buscaste otra cosa). Mientras la ves no cambian solas.
     */
    fun alAbrirMusica() = Unit

    /** «Tu biblioteca» (la columna de la izquierda); [filtro] null: todo. */
    @Composable fun vistaBiblioteca(filtro: FiltroBiblioteca? = null): VistaBibliotecaMusica

    /** Un álbum, una playlist, Me gusta, Descargas, En mi PC o lo de «Buscar ›». */
    @Composable fun vistaColeccion(ref: RefColeccion): VistaColeccionMusica

    @Composable fun vistaArtista(id: String, nombre: String = ""): VistaArtistaMusica

    /** Busca [texto] (vacío: nada, solo las búsquedas recientes). Con [FiltroBuscarMusica.Letras] busca solo por letra. */
    @Composable fun vistaBuscar(texto: String, filtro: FiltroBuscarMusica = FiltroBuscarMusica.Todo): VistaBuscarMusica

    /** La letra de la canción que suena (la busca y la guarda si hace falta), con el renglón de ahora. */
    @Composable fun vistaLetras(): VistaLetrasMusica

    /** Lo que suena (se actualiza unas 4 veces por segundo mientras suena). */
    @Composable fun vistaReproduccion(): VistaReproduccion

    /** Configuración › Música (con el espacio usado y las salidas de audio). */
    @Composable fun vistaAjustes(): VistaAjustesMusica

    /** «Elegir…» de Liberar espacio: lo que hay de [tipo], de lo que más ocupa a lo que menos. Lee estado de Compose. */
    fun vistaLiberar(tipo: TipoLiberar): List<ElementoLiberable>

    /** La importación en curso o la última (null si no hay). */
    @Composable fun vistaImportacion(): ImportacionMusica?

    /** Lo que suena, fuera de una composición (para las reglas de reproducción). Es estado de Compose. */
    val ahora: VistaReproduccion

    /** Los ajustes de ahora (sin medir el espacio; para el mini reproductor). Es estado de Compose. */
    val ajustes: AjustesMusica

    // ───────────── Reproducción ─────────────

    /** Pone [canciones] en la cola y empieza por [desde] (con [aleatorio], revueltas a partir de esa). */
    fun reproducir(canciones: List<CancionMusica>, desde: Int = 0, aleatorio: Boolean = false, origen: RefColeccion? = null)

    /** Reproduce una lista entera (la carga si hace falta). */
    fun reproducirColeccion(ref: RefColeccion, aleatorio: Boolean = false)

    /** «Reproducir después» ([siguiente]) o «Agregar a la cola» (al final). */
    fun agregarACola(canciones: List<CancionMusica>, siguiente: Boolean = false)

    /** «Reproducir después» de una lista entera (la carga si hace falta). */
    fun agregarColeccionACola(ref: RefColeccion, siguiente: Boolean = true)

    fun alternarPausa()
    fun pausar()
    fun reanudar()
    fun siguiente()
    /** Si van más de 3 s, regresa al principio; si no, a la anterior. */
    fun anterior()
    fun irA(ms: Long)
    /** Adelanta (o atrasa con negativo) [segundos]. */
    fun adelantar(segundos: Int)
    /** 0..100. */
    fun cambiarVolumen(volumen: Int)
    fun alternarSilencio()
    fun alternarAleatorio()
    /** No → Todo → Una → No. */
    fun cambiarRepetir()
    /** Detiene y vacía la cola (cerrar el mini reproductor). */
    fun detener()

    fun reproducirDeCola(indice: Int)
    fun quitarDeCola(indice: Int)
    fun moverEnCola(desde: Int, hasta: Int)
    /** Quita lo que viene después de la actual. */
    fun limpiarCola()

    // ───────────── Biblioteca ─────────────

    fun alternarMeGusta(cancion: CancionMusica)
    fun esMeGusta(cancionId: String): Boolean

    /** Guarda (o quita) un álbum, una playlist de internet o un artista en tu biblioteca. */
    fun alternarGuardado(ref: RefColeccion)

    /** Crea una playlist tuya; devuelve su id. */
    fun crearPlaylist(nombre: String, canciones: List<CancionMusica> = emptyList()): String
    fun agregarAPlaylist(playlistId: String, canciones: List<CancionMusica>)
    /** «Agregar a otra playlist» de una lista entera; [playlistId] null: a una playlist nueva con su nombre. */
    fun agregarColeccionAPlaylist(ref: RefColeccion, playlistId: String?)
    fun quitarDePlaylist(playlistId: String, cancionId: String)
    fun renombrarPlaylist(playlistId: String, nombre: String)
    fun borrarPlaylist(playlistId: String)
    /** Tus playlists (para «Agregar a una playlist»). */
    fun misPlaylists(): List<TarjetaMusica>

    /** El enlace público (music.youtube.com) para «Compartir enlace»; null si no hay (canciones de tu PC). */
    fun enlace(cancion: CancionMusica): String?

    /** «Buscar ›» del menú: abre una lista con lo que se halle. */
    fun relacionadas(cancion: CancionMusica, tipo: BusquedaRelacionada): RefColeccion

    /** El álbum de [cancion] («Ir a álbum»): el que ya trae o el que se halle en internet (se recuerda). Tarda a lo más unos segundos. */
    suspend fun albumDe(cancion: CancionMusica): ResultadoAlbum

    /** Guarda [texto] en las búsquedas recientes. */
    fun guardarBusqueda(texto: String)

    // ───────────── Descargas ─────────────

    /** Baja las canciones (sin recomprimir, en la calidad de Ajustes) con su portada y su letra. */
    fun descargar(canciones: List<CancionMusica>)
    fun descargarColeccion(ref: RefColeccion)
    /** Borra la descarga (nunca un archivo de «En mi PC»). */
    fun quitarDescarga(cancion: CancionMusica)
    fun cancelarDescargas()

    // ───────────── Importar ─────────────

    /**
     * Importa una playlist pública (YouTube Music, Spotify, Apple Music, Deezer) o un archivo .m3u/.m3u8/.csv: busca
     * cada canción en YouTube Music y arma una playlist tuya. El avance sale en [vistaImportacion].
     */
    fun importar(enlaceOArchivo: String)
    /** Acepta la propuesta (o [otra]) para una canción por revisar; null en [otra] y [descartar] la quita. */
    fun resolverRevision(indice: Int, otra: CancionMusica? = null, descartar: Boolean = false)
    fun cerrarImportacion()

    // ───────────── Letras ─────────────

    /** Ajusta la sincronía de la letra de la canción que suena (±500 ms por paso); se guarda por canción. */
    fun ajustarSincronia(deltaMs: Long)
    /** Busca otra vez la letra en internet (cambia la guardada si halla una). */
    fun buscarLetraOtraVez()

    /** Busca letras por el nombre de la canción (escrito a mano, por si la búsqueda automática no la halla). */
    suspend fun buscarLetras(texto: String): List<LetraEncontrada> = emptyList()

    /**
     * Liga a la canción que suena la [letra] elegida de [buscarLetras]: si está descargada la guarda junto a ella; si no, solo
     * la muestra y recuerda cuál es para usarla cada vez que suene.
     */
    fun elegirLetra(letra: LetraEncontrada) = Unit

    // ───────────── Ajustes y espacio ─────────────

    fun cambiarAjustes(cambio: (AjustesMusica) -> AjustesMusica)
    /** Cambia la carpeta de música moviendo lo descargado; null si salió bien, si no el error. */
    suspend fun moverCarpeta(nueva: String): String?
    /** Borra lo elegido de [tipo] ([ids] de [vistaLiberar]); con [TipoLiberar.Letras] solo las letras, con Todo todo. */
    fun liberar(tipo: TipoLiberar, ids: Collection<String> = emptyList())
    fun agregarCarpetaPc(ruta: String)
    fun quitarCarpetaPc(ruta: String)
    /** Vuelve a leer las carpetas de «En mi PC». */
    fun buscarEnPc()

    // ───────────── Salvapantallas ─────────────

    /** Las últimas canciones que escuchaste, sin repetir. Sale de lo guardado: no busca nada. */
    fun escuchadas(cuantas: Int): List<CancionMusica> = emptyList()

    /** Las que marcaste con me gusta, las más nuevas primero. */
    fun gustadas(cuantas: Int): List<CancionMusica> = emptyList()

    /** Canciones parecidas a las que te gustan (con el mismo mix de «Similares»). Usa internet; vacía si no hay cómo. */
    suspend fun parecidasAGustadas(cuantas: Int): List<CancionMusica> = emptyList()

    // ───────────── Con el resto de AIO ─────────────

    /** Lo que AIO le da a Música (avisos, abrir enlaces, reglas de reproducción). Lo llama AppAio. */
    fun conectar(servicios: ServiciosMusica)

    /** Al cerrar AIO: detiene el audio y guarda. */
    fun cerrar()
}

/** Lo que salió de buscar el álbum de una canción. */
sealed interface ResultadoAlbum {
    data class Hallado(val ref: RefColeccion) : ResultadoAlbum
    data object NoHallado : ResultadoAlbum
    /** No se pudo preguntar (sin internet, o tardó demasiado). */
    data object SinRespuesta : ResultadoAlbum
}

/** Lo que AIO pone a disposición de Música. */
class ServiciosMusica(
    /** Un aviso abajo al centro («No se pudo bajar …»). */
    val aviso: (String) -> Unit = {},
    /** Copia un texto (Compartir enlace). */
    val copiar: (String) -> Unit = {},
    /** Empezó a sonar tu música (reglas: se pausa Cine en imagen en imagen). */
    val alEmpezarMusica: () -> Unit = {},
    /** Se pausó o se detuvo tu música (reglas: Cine sigue solo si se había pausado por ella). */
    val alPausarMusica: () -> Unit = {},
)
