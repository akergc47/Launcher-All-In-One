package com.aio.cine

/*
 * Contrato de Cine (bloque 4): lo que las pantallas de Cine muestran y lo que pueden pedir.
 *
 * El módulo aio no conoce a Nuvio: estos modelos son lo que dibujan las pantallas. composeApp los llena con los
 * repositorios de Nuvio (MotorCineNuvio) y las capturas de prueba con MuestraCine. Nada de cuenta, perfiles con
 * inicio de sesión, membresía, Watch Party ni Simkl: no existen en el contrato.
 */

/** Pestañas de Cine (arriba, LT/RT), en el orden de las ilustraciones. */
enum class PestanaCine(val titulo: String) {
    Inicio("Inicio"),
    Buscar("Buscar"),
    Biblioteca("Biblioteca"),
    Colecciones("Colecciones"),
    Descargas("Descargas"),
    Complementos("Complementos"),
}

/** Cómo va lo que se pidió a los complementos. */
enum class EstadoCarga { Cargando, Listo, Vacio, Error }

/** Una película, serie u otro tipo de Stremio («movie», «series», «tv»…), como la dan los catálogos. */
data class TituloCine(
    val id: String,
    /** El «type» de Stremio: «movie», «series»… */
    val tipo: String,
    val nombre: String,
    val poster: String? = null,
    val fondo: String? = null,
    val logo: String? = null,
    /** «2024», «2019–2023». */
    val anio: String? = null,
    val descripcion: String? = null,
    /** IMDb («8.5»), si el catálogo la trae. */
    val calificacion: String? = null,
    val generos: List<String> = emptyList(),
    /** «2 h 46 min» o lo que diga el catálogo. */
    val duracion: String? = null,
    /** Portada apaisada (16:9) en lugar de póster. */
    val apaisado: Boolean = false,
) {
    val esSerie: Boolean get() = tipo == "series" || tipo == "tv" || tipo == "anime"
    /** Clave única (tipo:id), como la de Nuvio. */
    val clave: String get() = "$tipo:$id"
}

/** Una fila de títulos: un catálogo de un complemento (Inicio, Buscar) o una sección de la Biblioteca. */
data class FilaCine(
    val clave: String,
    val titulo: String,
    /** «Películas», «Series»… */
    val subtitulo: String = "",
    /** De qué complemento viene («Cinemeta»). */
    val complemento: String = "",
    val titulos: List<TituloCine>,
    /** Cuántos hay en total (puede ser más de los que trae la fila). */
    val total: Int = titulos.size,
)

/** Lo que va en «Seguir viendo»: dónde te quedaste de una película o un episodio. */
data class SeguirViendoCine(
    /** La película o la serie (el «meta» padre). */
    val titulo: TituloCine,
    /** El video que se reanuda (el episodio en una serie). */
    val videoId: String,
    val temporada: Int? = null,
    val episodio: Int? = null,
    val tituloEpisodio: String? = null,
    /** «T2 E3 · faltan 24 min», «Faltan 1 h 12 min». */
    val detalle: String,
    /** 0 a 1. */
    val progreso: Float,
    val posicionMs: Long,
    val duracionMs: Long,
    val imagen: String? = null,
)

/** Inicio de Cine: destacados, seguir viendo y los catálogos de tus complementos. */
data class VistaInicioCine(
    val carga: EstadoCarga,
    val destacados: List<TituloCine> = emptyList(),
    val seguirViendo: List<SeguirViendoCine> = emptyList(),
    val filas: List<FilaCine> = emptyList(),
    /** Qué pasó cuando no hay nada (sin complementos, sin catálogos, error de red…). */
    val mensaje: String? = null,
    /** Sin complementos instalados: la primera vez se ofrece Cinemeta. */
    val ofrecerCinemeta: Boolean = false,
)

/** Filtro de Buscar (chips de la ilustración). */
enum class FiltroBuscarCine(val titulo: String) { Todo("Todo"), Peliculas("Películas"), Series("Series") }

/** Buscar: lo escrito y lo que encontraron los catálogos de búsqueda. */
data class VistaBuscarCine(
    val texto: String,
    val carga: EstadoCarga,
    /** Una fila por catálogo de búsqueda («Películas · Cinemeta», «Series · Cinemeta»…). */
    val filas: List<FilaCine> = emptyList(),
    val recientes: List<String> = emptyList(),
    val mensaje: String? = null,
)

/** De dónde sale la Biblioteca: la de este equipo o una lista de Trakt (opcional). */
enum class OrigenBiblioteca(val titulo: String) { Local("Biblioteca Nuvio"), Trakt("Lista de Trakt") }

data class VistaBibliotecaCine(
    val carga: EstadoCarga,
    val origen: OrigenBiblioteca = OrigenBiblioteca.Local,
    /** ¿Hay sesión de Trakt? (si no, la opción de Trakt invita a conectarlo en Configuración › Cine). */
    val traktConectado: Boolean = false,
    /** Secciones (Películas, Series… o las listas de Trakt: Viendo, Pendiente de ver…). */
    val secciones: List<FilaCine> = emptyList(),
    val total: Int = secciones.sumOf { it.titulos.size },
    val mensaje: String? = null,
)

/** Una colección (JSON de Nuvio): carpetas con fuentes de complementos o de TMDB. */
data class ColeccionCine(
    val id: String,
    val titulo: String,
    val carpetas: Int,
    /** El emoji de la primera carpeta (o null). */
    val emoji: String? = null,
    val imagen: String? = null,
    /** «Póster», «Panorámico», «Pestañas»… */
    val forma: String = "",
    val fijadaArriba: Boolean = false,
)

data class VistaColeccionesCine(
    val colecciones: List<ColeccionCine> = emptyList(),
    val carpetas: Int = colecciones.sumOf { it.carpetas },
)

/** Lo que dice el JSON de colecciones antes de importarlo. */
data class RevisionColecciones(val valido: Boolean, val colecciones: Int = 0, val carpetas: Int = 0, val error: String? = null)

enum class EstadoDescargaCine { Bajando, Pausada, Completa, Fallida }

data class DescargaCine(
    val id: String,
    /** «The Last of Us · T1 E4». */
    val titulo: String,
    /** «4K · 9,8 GB · 64 % · 12,4 MB/s». */
    val detalle: String,
    val estado: EstadoDescargaCine,
    val progreso: Float,
    val poster: String? = null,
    /** Para abrir la ficha (Y). */
    val tipo: String,
    val idPadre: String,
    val error: String? = null,
)

data class VistaDescargasCine(
    val descargas: List<DescargaCine> = emptyList(),
    /** La carpeta de las descargas de Cine (se cambia en Configuración › Carpetas y almacenamiento). */
    val carpeta: String? = null,
) {
    val activas: Int get() = descargas.count { it.estado == EstadoDescargaCine.Bajando }
}

/** Un complemento de Stremio instalado. */
data class ComplementoCine(
    /** La dirección del manifiesto: su identidad. */
    val url: String,
    val nombre: String,
    val version: String? = null,
    val descripcion: String? = null,
    val logo: String? = null,
    val activo: Boolean,
    val catalogos: Int = 0,
    /** «Catálogos», «Streams», «Subtítulos», «Metadatos». */
    val recursos: List<String> = emptyList(),
    val configurable: Boolean = false,
    val actualizando: Boolean = false,
    val error: String? = null,
)

/** Un repositorio de plugins (proveedores de streams). */
data class RepositorioPluginsCine(
    val url: String,
    val nombre: String,
    val proveedores: Int,
    val actualizando: Boolean = false,
    val error: String? = null,
)

data class VistaComplementosCine(
    /** En orden de prioridad. */
    val complementos: List<ComplementoCine> = emptyList(),
    val repositorios: List<RepositorioPluginsCine> = emptyList(),
    val pluginsActivos: Boolean = true,
    val agruparPorRepositorio: Boolean = false,
) {
    val activos: Int get() = complementos.count { it.activo }
    val catalogos: Int get() = complementos.filter { it.activo }.sumOf { it.catalogos }
    val proveedores: Int get() = repositorios.sumOf { it.proveedores }
}

/** Una persona del reparto. */
data class PersonaCine(val nombre: String, val papel: String? = null, val foto: String? = null)

/** Un episodio de una serie. */
data class EpisodioCine(
    val videoId: String,
    val temporada: Int,
    val episodio: Int,
    val titulo: String,
    val descripcion: String? = null,
    val miniatura: String? = null,
    /** Minutos. */
    val duracion: Int? = null,
    val estreno: String? = null,
    val visto: Boolean = false,
    /** Lo visto si quedó a medias (0 a 1). */
    val progreso: Float? = null,
)

/** Todo lo de la ficha de un título. */
data class FichaCine(
    val titulo: TituloCine,
    /** «Serie · 2023 · HBO · 2 temporadas». */
    val linea: String = "",
    /** («IMDb», «8.6»), («TMDB», «86 %»)… */
    val calificaciones: List<Pair<String, String>> = emptyList(),
    val reparto: List<PersonaCine> = emptyList(),
    val temporadas: List<Int> = emptyList(),
    val episodios: List<EpisodioCine> = emptyList(),
    val masComoEsto: List<TituloCine> = emptyList(),
    val enBiblioteca: Boolean = false,
    val visto: Boolean = false,
    /** Dónde te quedaste (botón «Reanudar»). */
    val reanudar: SeguirViendoCine? = null,
    /** Hay tráiler para ver. */
    val conTrailer: Boolean = false,
)

data class VistaFichaCine(
    val carga: EstadoCarga,
    val ficha: FichaCine? = null,
    val mensaje: String? = null,
)

/** Qué se va a reproducir: una película o un episodio (abre Fuentes). */
data class PedidoReproduccion(
    val titulo: TituloCine,
    val episodio: EpisodioCine? = null,
    /** Desde dónde seguir (null: desde lo guardado o el principio). */
    val reanudarMs: Long? = null,
    /** Ignorar lo guardado y empezar de cero. */
    val desdeElPrincipio: Boolean = false,
    /** Mostrar siempre la lista de fuentes (sin reproducción automática ni último enlace). */
    val elegirFuente: Boolean = false,
)

/** Un grupo de fuentes: un complemento, los plugins, un servidor, Usenet… */
data class GrupoFuentesCine(val id: String, val nombre: String, val cantidad: Int, val cargando: Boolean = false, val error: String? = null)

/** Un stream que se puede reproducir. */
data class FuenteCine(
    /** Para pedir que se reproduzca (índice estable mientras no cambie la lista). */
    val id: Int,
    /** De qué complemento («Torrentio», «Plugin · Repositorio A», «Jellyfin · Casa»). */
    val origen: String,
    /** El nombre que da el complemento («Torrentio 4K»). */
    val nombre: String,
    /** La descripción (el archivo, el tamaño, las semillas… como la escribe el complemento). */
    val descripcion: String? = null,
    /** «4K», «DV», «HDR10», «Atmos», «RD+ en caché»… */
    val etiquetas: List<String> = emptyList(),
    /** Hay enlace directo para copiar. */
    val conEnlace: Boolean = false,
)

/** La pantalla de fuentes de un título o episodio. */
data class VistaFuentesCine(
    val titulo: String,
    /** «T1 E3 · El camino». */
    val episodio: String? = null,
    /** «Reanudar desde 36 min». */
    val reanudar: String? = null,
    val fondo: String? = null,
    val carga: EstadoCarga,
    val grupos: List<GrupoFuentesCine> = emptyList(),
    /** El grupo elegido (null: todas). */
    val filtro: String? = null,
    val fuentes: List<FuenteCine> = emptyList(),
    /** Preparando la reproducción (reproducción automática, Debrid, Usenet…): se tapa la lista. */
    val preparando: Boolean = false,
    val mensajePreparando: String? = null,
    val mensaje: String? = null,
)
