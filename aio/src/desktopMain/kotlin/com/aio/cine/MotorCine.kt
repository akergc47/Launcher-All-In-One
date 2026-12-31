package com.aio.cine

import androidx.compose.runtime.Composable

/**
 * Lo que Cine pide a su motor. composeApp lo implementa con Nuvio (MotorCineNuvio); las pruebas y las capturas
 * con [com.aio.datos.MotorCineMuestra].
 *
 * Las vistas se leen dentro de una composición (son estado de Compose: cambian solas cuando cambia Nuvio). Las
 * acciones se llaman desde cualquier lugar del hilo de la interfaz.
 */
/** Para qué se va a usar Cine: decide cuánto se prepara. */
enum class UsoCine {
    /** Nadie lo abrió: solo tu perfil y tu biblioteca (el Calendario y las claves los necesitan). */
    Reposo,
    /** Configuración, el asistente o el salvapantallas: también los catálogos. */
    Datos,
    /** Se entró a Cine: también el reproductor. */
    Cine,
}

interface MotorCine {
    /** Pone a andar lo de Cine si aún no lo estaba (al abrir AIO no trabaja). En el hilo de la interfaz; repetirlo no cuesta. */
    fun preparar(uso: UsoCine) {}

    /** Con un juego abierto ([si]) detiene sus descargas y su sincronización; al terminar, siguen. */
    fun apartarse(si: Boolean) {}

    /** Al abrir un juego: suelta las imágenes que guarda en la memoria (se vuelven a leer del disco). */
    fun soltarMemoria() {}

    // ───────────── Vistas ─────────────

    @Composable fun vistaInicio(): VistaInicioCine

    /** Busca [texto] en los catálogos de búsqueda de tus complementos (vacío: nada) y las personas que coinciden. */
    @Composable fun vistaBuscar(texto: String): VistaBuscarCine

    /**
     * [titulos] con su año, sus géneros y su calificación, para los filtros de Buscar: al buscar, los complementos suelen dar solo el
     * nombre y el póster. Lo que falta se lee solo si se pide ([leer]), sin estorbar a la interfaz.
     */
    @Composable fun conDatos(titulos: List<TituloCine>, leer: Boolean): DatosResultados = DatosResultados(titulos)

    /** Descubrir: los catálogos de tus complementos con sus filtros. */
    @Composable fun vistaDescubrir(): VistaDescubrirCine

    /**
     * Lo que le falte a [titulo] para el encabezado del Inicio (logo, duración, estado, calificaciones); el mismo mientras
     * se busca o si no hay más.
     */
    @Composable fun detalle(titulo: TituloCine): TituloCine = titulo

    @Composable fun vistaBiblioteca(): VistaBibliotecaCine

    @Composable fun vistaColecciones(): VistaColeccionesCine

    @Composable fun vistaDescargas(): VistaDescargasCine

    @Composable fun vistaComplementos(): VistaComplementosCine

    @Composable fun vistaFicha(tipo: String, id: String): VistaFichaCine

    /** La página de una persona: quién es y sus películas y series. */
    @Composable fun vistaPersona(persona: PersonaCine): VistaPaginaCine

    /** La página de una productora o de una cadena. */
    @Composable fun vistaCompania(compania: CompaniaCine): VistaPaginaCine

    /** Una carpeta de una colección: una fila por cada uno de sus catálogos. */
    @Composable fun vistaCarpeta(coleccion: String, carpeta: String): VistaPaginaCine

    /** La guía para padres del título; vacía si no la tiene. */
    @Composable fun guiaParaPadres(tipo: String, id: String): List<AvisoPadresCine>

    /** Comentarios de Trakt del título; null si Trakt no está conectado. */
    @Composable fun comentarios(tipo: String, id: String): List<ComentarioCine>?

    // ───────────── Sagas (Inicio › Mapas de sagas) ─────────────

    /** Lo visto y lo empezado, con cuándo: las sagas cuentan solo lo que se vio después de empezar a seguirlas. */
    @Composable fun historialVisto(): HistorialCine = HistorialCine(listo = true)

    /** Para una saga: los episodios por temporada de una serie y su reparto con fotos (de tus complementos). null si no se pudo. */
    suspend fun datosParaSaga(tipo: String, id: String): DatosTituloSaga? = null

    /** Hay clave de TMDB (la de Nuvio o la tuya): se pueden buscar sagas de películas en sus colecciones. */
    fun tieneTmdb(): Boolean = false

    /** La colección de TMDB que mejor coincide con [nombre] («Toy Story»); null si no hay o no se pudo. */
    suspend fun buscarSaga(nombre: String): SagaTmdb? = null

    /** Las películas de la colección [id] de TMDB; null si no se pudo leer. */
    suspend fun partesDeSaga(id: Int): List<TituloCine>? = null

    /** El id de TMDB de un título («tt0083944» → 1368); null si no hay clave o no se encontró. */
    suspend fun idTmdb(tipo: String, id: String): Int? = id.removePrefix("tmdb:").toIntOrNull()

    // ───────────── Configuración › Cine ─────────────

    /** Los grupos de filas de [pagina], leídos de los ajustes de Nuvio. */
    @Composable fun ajustes(pagina: PaginaCine): List<GrupoCineAjustes> = emptyList()

    /** La compilación ya trae una clave de TMDB. */
    val traeClaveTmdb: Boolean get() = false

    /** Pasa a Nuvio las claves de Configuración › Cuentas. */
    fun ponerClaves(claves: ClavesCine) = Unit

    /** La fila «Cuenta de Nuvio» para Configuración › Cuentas (la misma de Cine › Servicios conectados); null: no hay. */
    @Composable fun cuentaNuvio(): GrupoCineAjustes? = null

    /** Clave de reproducción de un video de muestra de Internet (para probar los 60 FPS); null si no se puede. */
    fun videoDePrueba(): Long? = null

    // ───────────── Acciones ─────────────

    fun instalarCinemeta()

    /** Guarda [texto] en las búsquedas recientes. */
    fun guardarBusqueda(texto: String)

    fun borrarBusquedas()

    fun elegirTipoDescubrir(tipo: String)
    fun elegirCatalogoDescubrir(clave: String)
    fun elegirGeneroDescubrir(genero: String?)
    fun masDeDescubrir()

    /** Se llegó al final de la fila [clave] del Inicio o de una carpeta: trae otra página si la hay. */
    fun masDeFila(clave: String)

    /** Quita un título de «Continuar viendo» (no borra lo visto). */
    fun quitarDeSeguirViendo(s: SeguirViendoCine)

    /** De dónde saca sus fechas el Calendario (TMDB, TVmaze, Trakt). Lo usa [com.aio.cine.calendario.CalendarioCine]. */
    val fuentesCalendario: com.aio.cine.calendario.FuentesCalendario

    fun alternarBiblioteca(titulo: TituloCine)
    fun enBiblioteca(titulo: TituloCine): Boolean

    /**
     * El tráiler de [titulo] para la tarjeta que se abre en el Inicio (hasta 720p, en tu idioma si lo hay); null si no
     * hay. Puede tardar: se llama fuera de la interfaz.
     */
    suspend fun trailerCorto(titulo: TituloCine): TrailerCorto? = null

    /** Un reproductor nuevo para ese tráiler; null si este motor no tiene video. */
    fun videoDeTarjeta(): VideoTarjeta? = null

    /** El tráiler de un videojuego hablado en tu idioma o en inglés con subtítulos; null: no se halló (queda el de Steam). Fuera de la interfaz. */
    suspend fun trailerDeJuego(nombre: String, anio: Int?): com.aio.juegos.TrailerHallado? = null

    /** Un reproductor para los tráileres de los juegos: al llegar al final se queda en su último cuadro. */
    fun videoDeJuego(): VideoTarjeta? = null

    /** La fuente automática y los idiomas (primer inicio y Configuración › Cine). Se lee dentro de una composición. */
    val eleccion: com.aio.cine.reproductor.EleccionCine get() = com.aio.cine.reproductor.EleccionCine()
    fun elegir(e: com.aio.cine.reproductor.EleccionCine) = Unit

    /** Reproduce un tráiler (en Windows, en el navegador del sistema). */
    fun reproducirTrailer(trailer: TrailerCine)

    fun cambiarOrigenBiblioteca(origen: OrigenBiblioteca)

    /** Cambia en qué va un título de tu biblioteca (Viendo, Pendiente de ver, En pausa, Completado, Abandonado). */
    fun cambiarEstadoBiblioteca(titulo: TituloCine, estado: EstadoBiblioteca)

    /** Marca (o desmarca) como visto la película o el episodio. */
    fun alternarVisto(titulo: TituloCine, episodio: EpisodioCine? = null)

    /** Marca como vistos [episodios] (o los desmarca, con [vistos] en false): una temporada, o todo hasta un episodio. */
    fun marcarVistos(titulo: TituloCine, episodios: List<EpisodioCine>, vistos: Boolean)

    /** Lo que diría Importar del JSON (sin importar nada). */
    fun revisarColecciones(json: String): RevisionColecciones

    /** Importa el JSON (las colecciones con el mismo id se reemplazan); null si salió bien, si no el error. */
    fun importarColecciones(json: String): String?

    fun exportarColecciones(): String

    fun quitarColeccion(id: String)

    fun pausarDescarga(id: String)
    fun reanudarDescarga(id: String)
    fun eliminarDescarga(id: String)

    /** Instala un complemento por la dirección de su manifiesto; null si salió bien, si no el error. */
    suspend fun instalarComplemento(url: String): String?
    fun quitarComplemento(url: String)
    fun activarComplemento(url: String, activo: Boolean)
    /** Cambia la prioridad (el orden) de un complemento. */
    fun moverComplemento(desde: Int, hasta: Int)
    fun actualizarComplemento(url: String)
    /** La página de configuración de un complemento configurable (null si no tiene). */
    fun paginaConfiguracion(url: String): String?

    suspend fun instalarRepositorioPlugins(url: String): String?
    fun quitarRepositorioPlugins(url: String)
    fun actualizarRepositorioPlugins(url: String)
    fun activarPlugins(activos: Boolean)
    /** En Fuentes, un grupo por repositorio de plugins. */
    fun agruparPorRepositorio(activo: Boolean)
    /** Prueba un proveedor con un título conocido; dice qué encontró (o el error). */
    suspend fun probarProveedor(id: String): String

    /** Importa etiquetas de streams (JSON estilo Fusion) de una URL; null si salió bien, si no el error. */
    suspend fun importarEtiquetas(url: String): String?
    fun quitarEtiquetas(url: String)
    /** Usa estas etiquetas (solo una a la vez). */
    fun activarEtiquetas(url: String)

    /** Agrega una tipografía de subtítulos (.ttf u .otf de hasta 10 MB); null si salió bien, si no el error. */
    fun importarTipografia(nombre: String, bytes: ByteArray): String?

    // ───────────── Fuentes y reproductor ─────────────

    /**
     * Prepara las fuentes de [pedido] y devuelve la clave con que se dibujan ([Fuentes]). Con «Reutilizar el último
     * enlace» o la reproducción automática puede pasar directo al reproductor (por [NavegacionCine]).
     */
    fun pedirFuentes(pedido: PedidoReproduccion): Long

    /** Reproduce una descarga ya completa; devuelve la clave del reproductor (null si no se pudo). */
    fun reproducirDescarga(id: String): Long?

    /**
     * La pantalla de fuentes de [clave]: el motor carga los streams y resuelve lo elegido (Debrid, Usenet,
     * servidores, P2P…); [contenido] la dibuja con el diseño de AIO.
     */
    @Composable
    fun Fuentes(clave: Long, navegacion: NavegacionCine, contenido: @Composable (VistaFuentesCine, AccionesFuentesCine) -> Unit)

    /** El reproductor de [clave] (en Windows, mpv con la interfaz HTML de AIO encima). */
    @Composable
    fun Reproductor(clave: Long, navegacion: NavegacionCine)

    /** Algo que se le pide al reproductor que no es un botón suelto; true si lo hizo. */
    fun ordenReproductor(orden: OrdenReproductor): Boolean

    /**
     * Un botón del control (o su tecla en el teclado) mientras se ve el reproductor, también al repetirse y al soltarse. La
     * interfaz del reproductor decide qué hace según lo que tenga abierto (controles, panel, Ajustes…).
     */
    fun botonReproductor(e: com.aio.entrada.EventoEntrada)

    /** Las opciones de la ventanita (un toque de R3 con la imagen en imagen puesta) están abiertas: los botones son de ella. */
    val opcionesVentanita: Boolean get() = false

    /** ¿El reproductor está en imagen en imagen? (reglas de reproducción: tu música pausa Cine). */
    val enImagenEnImagen: Boolean get() = false

    /** ¿Hay una película en la ventanita y está corriendo? Mientras tanto los tráileres de Cine no se reproducen. Puede tardar: fuera de la interfaz. */
    val corriendoEnVentanita: Boolean get() = false

    /**
     * ¿Este motor sabe pasar el reproductor a imagen en imagen? Si no, R3 y P no hacen nada en Cine y AIO no pone ninguna
     * pista que lo prometa.
     */
    val admiteImagenEnImagen: Boolean get() = false

    /**
     * EL punto de entrada de la imagen en imagen (R3 o P mantenidos): pasa el reproductor abierto a una ventana pequeña
     * siempre encima, o lo devuelve a la ventana si ya estaba así. El motor avisa el cambio por
     * [NavegacionCine.imagenEnImagen]. false si no se pudo pedir.
     */
    fun alternarImagenEnImagen(): Boolean = false

    /**
     * Lo que se está manteniendo (B para salir, R3 para la imagen en imagen) mientras se ve la película: la interfaz del
     * reproductor dibuja el círculo encima del video (lo que dibuja Compose queda debajo de la ventana nativa del video).
     * null: nada.
     */
    fun indicarMantener(m: com.aio.entrada.Mantenido?) = Unit

    /**
     * La notificación de descarga mientras se ve la película: la dibuja la interfaz del reproductor, encima del video. null: no hay. Tocar
     * su botón (o mantener su tecla, que ahí llega a la página) llama a [ServiciosCine.alOcultarDescarga].
     */
    fun mostrarDescarga(d: DescargaEnPelicula?) = Unit

    /** Dónde está en el monitor la ventana pequeña de la imagen en imagen (null: no hay). */
    val ventanita: java.awt.Rectangle? get() = null

    /**
     * Sube (1) o baja (−1) un paso el volumen de la película abierta y devuelve en cuánto queda (1 = 100 %); null si no hay.
     * A pantalla completa el nivel lo dibuja la interfaz del reproductor, arriba a la derecha.
     */
    fun cambiarVolumen(paso: Int): Float? = null

    /** Pausa la película o serie; true si estaba sonando y se pausó. */
    fun pausarReproduccion(): Boolean = false

    /** Sigue la película o serie (después de [pausarReproduccion]). */
    fun reanudarReproduccion() = Unit

    /** Lo que AIO le da a Cine (atajo de Lossless Scaling, avisos…). Lo llama AppAio. */
    fun conectar(servicios: ServiciosCine)

    /** Se llama al quitar una pantalla de Fuentes o del reproductor de la pila (libera lo de Nuvio). */
    fun soltar(pantalla: PantallaCine)
}

/** Lo que el motor puede pedir a la navegación de Cine (desde Fuentes o desde el reproductor). */
interface NavegacionCine {
    /** Abre el reproductor encima de lo de ahora. */
    fun abrirReproductor(clave: Long)

    /** Cambia la pantalla de ahora por el reproductor (reproducción automática). */
    fun reemplazarPorReproductor(clave: Long)

    /** Cambia la pantalla de Fuentes de ahora por otra (la misma película, buscando otra calidad u otro idioma). */
    fun reemplazarPorFuentes(clave: Long) = Unit

    /** Atrás (cierra Fuentes o el reproductor). */
    fun volver()

    /**
     * El reproductor de esta navegación pasó a imagen en imagen ([activa]) o volvió a la ventana. Lo avisa el propio
     * reproductor cuando cambia (por R3, por P o desde la ventana pequeña).
     */
    fun imagenEnImagen(activa: Boolean) = Unit
}

/** Lo que se puede hacer en la pantalla de fuentes. */
class AccionesFuentesCine(
    val alElegir: (FuenteCine) -> Unit = {},
    /** Abrir en el reproductor externo (Y). */
    val alAbrirExterno: (FuenteCine) -> Unit = {},
    /** Copiar el enlace del stream (X). */
    val alCopiarEnlace: (FuenteCine) -> Unit = {},
    /** Filtrar por complemento (LT/RT); null: todas. */
    val alFiltrar: (String?) -> Unit = {},
    /** Actualizar streams (View). */
    val alRecargar: () -> Unit = {},
    val alVolver: () -> Unit = {},
)

/** La notificación de descarga como la dibuja el reproductor. [tono]: Avanza, Pausa, Fallo o Lista; [boton]: el que se mantiene (null: sin atajo). */
data class DescargaEnPelicula(
    val titulo: String, val detalle: String, val avance: Float, val tono: String, val cuantas: Int, val oculta: Boolean, val terminada: Boolean,
    val boton: String?, val etiqueta: String,
)

/** Lo que se le pide al reproductor además de sus botones ([MotorCine.botonReproductor]). */
enum class OrdenReproductor {
    /**
     * Un toque de B: regresa un paso dentro del reproductor (cierra el panel o Ajustes, o esconde los controles).
     * Nunca saca de la película: eso es [Salir], que solo se pide manteniendo B.
     */
    CerrarPanel,
    Salir,
    /** Un toque de R3 con la imagen en imagen puesta: abre o cierra las opciones de la ventanita. */
    OpcionesVentanita,
}

/** Lo que AIO pone a disposición de Cine. */
class ServiciosCine(
    /** El atajo que AIO envía a Lossless Scaling («ctrl+alt+s»), el de Configuración › Juegos. */
    val atajoLossless: () -> String = { "ctrl+alt+s" },
    /** «Activar al empezar una película o serie». */
    val losslessAlEmpezar: () -> Boolean = { false },
    /** «Vista previa al enfocar»: el póster enfocado se abre en su fondo a los 3 s (se guarda en AIO). */
    val vistaPrevia: () -> Boolean = { true },
    val ponerVistaPrevia: (Boolean) -> Unit = {},
    /** «Aviso de estreno en el Inicio»: la serie que se estrena, abajo a la izquierda del Inicio de AIO (se guarda en AIO). */
    val avisoEstreno: () -> Boolean = { true },
    val ponerAvisoEstreno: (Boolean) -> Unit = {},
    /** Lo que recuerda el reproductor y Nuvio no tiene (Configuración › Cine y los Ajustes del reproductor). */
    val preferenciasReproductor: com.aio.cine.reproductor.PreferenciasReproductor = com.aio.cine.reproductor.PreferenciasReproductor(),
    /** Un aviso abajo al centro (lo que falló, p. ej. «Lossless Scaling no está instalado»). */
    val aviso: (String) -> Unit = {},
    /** Abre una página (configurar un complemento) en el navegador del sistema. */
    val abrirEnlace: (String) -> Unit = {},
    /** Empezó a verse una película o serie (reglas de reproducción: la música se pausa). */
    val alEmpezarReproduccion: () -> Unit = {},
    /** Se cerró el reproductor. */
    val alTerminarReproduccion: () -> Unit = {},
    /** Ocultar o regresar la notificación de descarga, pedido desde la película. */
    val alOcultarDescarga: () -> Unit = {},
)

/** Lo que está encima de las pestañas de Cine (la pila: B regresa a la anterior). */
sealed interface PantallaCine {
    /**
     * [titulo]: lo que ya se sabe de él al abrirla (su fondo se ve desde el primer cuadro). [temporada] y [episodio]: abierta
     * desde el Calendario, el enfoque empieza en ese episodio.
     */
    data class Ficha(val tipo: String, val id: String, val titulo: TituloCine? = null, val temporada: Int? = null, val episodio: Int? = null) : PantallaCine
    data class Persona(val persona: PersonaCine) : PantallaCine
    data class Compania(val compania: CompaniaCine) : PantallaCine
    data class Carpeta(val coleccion: String, val carpeta: String) : PantallaCine
    /** Lo que está por estrenarse, para agregarlo al Calendario. */
    data object Sugerencias : PantallaCine
    /** Tus colecciones y tus descargas (se llega desde los chips de la Biblioteca). */
    data object Colecciones : PantallaCine
    data object Descargas : PantallaCine
    /** Complementos y plugins (se llega desde Configuración › Cine › Complementos y, sin ninguno instalado, desde el Inicio). */
    data object Complementos : PantallaCine
    /** El mapa de una saga (Inicio › Mapas de sagas): sus títulos por capítulos, en el orden elegido. */
    /** [aqui]: los ids del título desde cuya ficha se abrió (se marca en el camino como «Esta película»). */
    data class Franquicia(val id: String, val aqui: Set<String> = emptySet()) : PantallaCine
    data class Fuentes(val clave: Long) : PantallaCine
    data class Reproductor(val clave: Long) : PantallaCine
}

/** Una marca de lo visto: un título ([id] en minúsculas, el del padre en una serie) o un episodio, y cuándo. */
data class MarcaVistaCine(
    val id: String,
    val temporada: Int? = null,
    val episodio: Int? = null,
    val enMs: Long,
    val terminado: Boolean,
    /** 0 a 1, si quedó a medias. */
    val fraccion: Float = if (terminado) 1f else 0f,
)

/** Todo lo visto y empezado; [listo] cuando ya se leyó (antes no se sabe si está vacío). */
data class HistorialCine(val marcas: List<MarcaVistaCine> = emptyList(), val listo: Boolean = false)

/** Lo que una saga necesita de un título: episodios por temporada y su reparto (actor y su foto). */
data class DatosTituloSaga(val episodios: Map<Int, Int> = emptyMap(), val reparto: List<Pair<String, String?>> = emptyList())

/** Una colección de TMDB (una saga de películas). */
data class SagaTmdb(val id: Int, val nombre: String, val poster: String? = null, val fondo: String? = null)

