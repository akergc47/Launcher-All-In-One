package com.aio.cine

/*
 * Contrato de Cine (bloque 4): lo que las pantallas de Cine muestran y lo que pueden pedir.
 *
 * El módulo aio no conoce a Nuvio: estos modelos son lo que dibujan las pantallas. composeApp los llena con los
 * repositorios de Nuvio (MotorCineNuvio) y las capturas de prueba con MuestraCine. Nada de cuenta, perfiles con
 * inicio de sesión, membresía, Watch Party ni Simkl: no existen en el contrato.
 */

/** Pestañas de Cine (arriba, LT/RT), como en la app de Apple TV. Descubrir va dentro de Buscar. */
enum class PestanaCine(val titulo: String) { Inicio("Inicio"), Buscar("Buscar"), Biblioteca("Biblioteca"), Calendario("Calendario") }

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
    /** De qué complemento viene. */
    val complemento: String? = null,
    /** Color (ARGB) mientras no hay imagen; null: uno estable por id. */
    val color: Long? = null,
    /** «Returning Series», «Released»… como lo da el catálogo. */
    val estado: String? = null,
    /** («IMDb», «8.5»), («TMDB», «86 %»)… */
    val calificaciones: List<Pair<String, String>> = emptyList(),
) {
    val esSerie: Boolean get() = tipo == "series" || tipo == "tv" || tipo == "anime"
    /** Clave única (tipo:id), como la de Nuvio. */
    val clave: String get() = "$tipo:$id"
}

/** Una carpeta de una colección (una tarjeta del Inicio, como «Netflix»): se abre con sus catálogos. */
data class CarpetaCine(
    val coleccion: String,
    val id: String,
    val titulo: String,
    val portada: String? = null,
    /** El GIF que se mueve mientras está enfocada. */
    val gif: String? = null,
    val emoji: String? = null,
    val logo: String? = null,
    val fondo: String? = null,
    val forma: FormaCarpeta = FormaCarpeta.Poster,
    val sinTitulo: Boolean = false,
    /** Color (ARGB) mientras no hay imagen; null: uno estable por id. */
    val color: Long? = null,
)

enum class FormaCarpeta { Poster, Apaisada, Cuadrada }

/** Una fila de títulos: un catálogo de un complemento (Inicio, Buscar) o una sección de la Biblioteca; o de [carpetas]. */
data class FilaCine(
    val clave: String,
    val titulo: String,
    /** «Películas», «Series»… */
    val subtitulo: String = "",
    /** De qué complemento viene («Cinemeta»). */
    val complemento: String = "",
    val titulos: List<TituloCine> = emptyList(),
    /** Cuántos hay en total (puede ser más de los que trae la fila). */
    val total: Int = titulos.size,
    /** Si no está vacía, la fila es de una colección: sus carpetas. */
    val carpetas: List<CarpetaCine> = emptyList(),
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
    /** La miniatura se ve borrosa (ajuste de Nuvio para el siguiente episodio). */
    val desenfocar: Boolean = false,
    /** Al elegirlo se abre su ficha en lugar de seguir viendo. */
    val abrirFicha: Boolean = false,
    /** El episodio aún no se emite. */
    val sinEstrenar: Boolean = false,
)

/** Inicio de Cine: seguir viendo, tus colecciones y los catálogos de tus complementos. */
data class VistaInicioCine(
    val carga: EstadoCarga,
    val seguirViendo: List<SeguirViendoCine> = emptyList(),
    val filas: List<FilaCine> = emptyList(),
    /** Qué pasó cuando no hay nada (sin complementos, sin catálogos, error de red…). */
    val mensaje: String? = null,
    /** Sin complementos instalados: la primera vez se ofrece Cinemeta. */
    val ofrecerCinemeta: Boolean = false,
    /** El título grande de arriba con sus datos («Portada destacada» en Configuración › Cine › Catálogos e Inicio de Cine). Sin él, las filas suben. */
    val conEncabezado: Boolean = true,
    /** Títulos ya vistos (por [TituloCine.clave]): llevan la palomita. */
    val vistos: Set<String> = emptySet(),
)

/** Buscar: lo escrito y lo que encontraron los catálogos de búsqueda. */
data class VistaBuscarCine(
    val texto: String,
    val carga: EstadoCarga,
    /** Una fila por catálogo de búsqueda («Películas · Cinemeta», «Series · Cinemeta»…). */
    val filas: List<FilaCine> = emptyList(),
    val recientes: List<String> = emptyList(),
    val mensaje: String? = null,
    /** Personas que coinciden (reparto, dirección…); vacío si el motor no las busca. */
    val personas: List<PersonaCine> = emptyList(),
)

/** Lo encontrado con los datos que usan los filtros. [leyendo]: todavía faltan los de algunos. */
data class DatosResultados(val titulos: List<TituloCine>, val leyendo: Boolean = false)

/** Descubrir (debajo de Buscar cuando no se ha escrito nada): un catálogo de tus complementos con sus filtros. */
data class VistaDescubrirCine(
    val carga: EstadoCarga,
    /** Los «type» que hay («movie», «series»…) y el elegido. */
    val tipos: List<String> = emptyList(),
    val tipo: String? = null,
    /** Los catálogos de ese tipo (clave y nombre) y el elegido. */
    val catalogos: List<Pair<String, String>> = emptyList(),
    val catalogo: String? = null,
    val generos: List<String> = emptyList(),
    /** null: todos. */
    val genero: String? = null,
    /** El catálogo obliga a elegir un género. */
    val generoObligado: Boolean = false,
    val titulos: List<TituloCine> = emptyList(),
    val hayMas: Boolean = false,
    val mensaje: String? = null,
)

/** Una página de filas con encabezado: una persona, una productora o cadena, una carpeta o las sugerencias del Calendario. */
data class VistaPaginaCine(
    val carga: EstadoCarga,
    /** Lo de arriba del nombre, chico («Bill Bevilaqua», «Productora»). */
    val antetitulo: String? = null,
    val titulo: String = "",
    /** «Nació el 8 de junio de 1965 (61 años) • Nueva York». */
    val linea: String? = null,
    val texto: String? = null,
    /** La foto de la persona (retrato) o el logo de la productora. */
    val foto: String? = null,
    val logo: String? = null,
    val fondo: String? = null,
    val filas: List<FilaCine> = emptyList(),
    val mensaje: String? = null,
)

/** De dónde sale la Biblioteca: la de este equipo o una lista de Trakt (opcional). */
enum class OrigenBiblioteca { Local, Trakt }

/** En qué va cada título de tu biblioteca (se cambia con X). */
enum class EstadoBiblioteca(val titulo: String) {
    Viendo("Viendo"), Pendiente("Pendiente de ver"), EnPausa("En pausa"), Completado("Completado"), Abandonado("Abandonado")
}

data class VistaBibliotecaCine(
    val carga: EstadoCarga,
    val origen: OrigenBiblioteca = OrigenBiblioteca.Local,
    /** ¿Hay sesión de Trakt? (si no, la opción de Trakt invita a conectarlo en Configuración › Cine). */
    val traktConectado: Boolean = false,
    val mensaje: String? = null,
    /** En qué va cada título (por [TituloCine.clave]); el que no está, pendiente de ver. */
    val estados: Map<String, EstadoBiblioteca> = emptyMap(),
    /** Todos, los agregados más recientes primero. */
    val titulos: List<TituloCine> = emptyList(),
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
    /** Lo que va en lugar de «N carpetas» (p. ej. «Cadena 213» si es una sola fuente de TMDB). */
    val detalle: String? = null,
    /** Color (ARGB) mientras no hay imagen; null: uno estable por id. */
    val color: Long? = null,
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
    /** Color (ARGB) mientras no hay imagen; null: uno estable por id. */
    val color: Long? = null,
)

data class VistaDescargasCine(
    val descargas: List<DescargaCine> = emptyList(),
    /** La carpeta de las descargas de Cine. */
    val carpeta: String? = null,
    /** La carpeta se puede cambiar. Con Nuvio es fija. */
    val carpetaEditable: Boolean = false,
    /** Lo que ocupan las descargas (bytes) y el espacio que tienen: lo que ocupan más lo libre del disco. */
    val usadoBytes: Long? = null,
    val totalBytes: Long? = null,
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
    /** Complemento oficial de Stremio (Cinemeta). */
    val oficial: Boolean = false,
)

/** Un repositorio de plugins (proveedores de streams). */
data class RepositorioPluginsCine(
    val url: String,
    val nombre: String,
    val proveedores: Int,
    val actualizando: Boolean = false,
    val error: String? = null,
    /** «actualizado hoy», «actualizado hace 2 días». */
    val actualizado: String? = null,
)

/** Un proveedor (plugin) de un repositorio, para probarlo. */
data class ProveedorCine(val id: String, val nombre: String, val repositorio: String, val activo: Boolean = true)

/** Una fuente de etiquetas de streams (JSON estilo Fusion) importada por URL. */
data class EtiquetasStreamsCine(val url: String, val nombre: String, val activa: Boolean = false)

data class VistaComplementosCine(
    /** En orden de prioridad. */
    val complementos: List<ComplementoCine> = emptyList(),
    val repositorios: List<RepositorioPluginsCine> = emptyList(),
    val pluginsActivos: Boolean = true,
    val agruparPorRepositorio: Boolean = false,
    /** Los proveedores de todos los repositorios (para «Probar un proveedor»). */
    val listaProveedores: List<ProveedorCine> = emptyList(),
    /** Las etiquetas de streams importadas. */
    val etiquetas: List<EtiquetasStreamsCine> = emptyList(),
    /** Cuántas tipografías de subtítulos propias hay. */
    val tipografias: Int = 0,
    /** Cuántos catálogos dan tus complementos (si no se da, los de los activos). */
    val totalCatalogos: Int? = null,
) {
    val activos: Int get() = complementos.count { it.activo }
    val catalogos: Int get() = totalCatalogos ?: complementos.filter { it.activo }.sumOf { it.catalogos }
    val proveedores: Int get() = repositorios.sumOf { it.proveedores }
}

/** Una persona del reparto. */
data class PersonaCine(
    val nombre: String,
    val papel: String? = null,
    val foto: String? = null,
    /** Color (ARGB) del círculo mientras no hay foto; null: uno estable por nombre. */
    val color: Long? = null,
    /** Para abrir su página (el id de TMDB, si lo hay). */
    val id: String? = null,
)

/** Una productora o una cadena («Paramount+»). [id]: el de TMDB (sin él no se puede abrir). */
data class CompaniaCine(val nombre: String, val logo: String? = null, val id: Int? = null, val esCadena: Boolean = false)

/** Una advertencia de la guía para padres («Violencia», moderado). */
data class AvisoPadresCine(val tema: String, val nivel: NivelAviso)

enum class NivelAviso(val titulo: String) { Severo("Severo"), Moderado("Moderado"), Leve("Leve") }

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
    /** Color (ARGB) mientras no hay miniatura; null: uno estable por id. */
    val color: Long? = null,
    /** La miniatura se ve borrosa (no visto, ajuste de Nuvio). */
    val desenfocar: Boolean = false,
    /** IMDb («8.1»), si se sabe. */
    val calificacion: String? = null,
)

/** Todo lo de la ficha de un título. */
data class FichaCine(
    val titulo: TituloCine,
    /** «Creador: Taylor Sheridan», «Dirección: Denis Villeneuve». */
    val creditos: String? = null,
    /** «B-15». */
    val clasificacion: String? = null,
    /** «2022-» en una serie; la fecha completa en una película. */
    val fecha: String? = null,
    val pais: String? = null,
    val idioma: String? = null,
    val reparto: List<PersonaCine> = emptyList(),
    val temporadas: List<Int> = emptyList(),
    val episodios: List<EpisodioCine> = emptyList(),
    val masComoEsto: List<TituloCine> = emptyList(),
    val enBiblioteca: Boolean = false,
    val visto: Boolean = false,
    /** Dónde te quedaste (botón «Reanudar»). */
    val reanudar: SeguirViendoCine? = null,
    val trailers: List<TrailerCine> = emptyList(),
    val cadenas: List<CompaniaCine> = emptyList(),
    val productoras: List<CompaniaCine> = emptyList(),
    /** La saga de una película («Dune Collection») y sus títulos. */
    val saga: String? = null,
    val deLaSaga: List<TituloCine> = emptyList(),
    val conComentarios: Boolean = true,
)

/** Un tráiler (o avance) de un título. */
data class TrailerCine(val nombre: String, val url: String, val tipo: String = "Tráiler", val miniatura: String? = null)

/** Un comentario de Trakt. */
data class ComentarioCine(val autor: String, val texto: String, val spoiler: Boolean = false, val calificacion: Int? = null, val meGusta: Int = 0)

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
    /** Un botón «4K Latino»: abre sola la mejor en esa calidad y ese idioma, y nada más. */
    val objetivo: com.aio.cine.reproductor.ObjetivoFuente? = null,
)

/** Lo que se ofrece cuando no hay lo que pedía el botón: [titulo] («1080p Latino») y cuántas fuentes. */
data class AlternativaCine(val titulo: String, val detalle: String, val hacer: () -> Unit)

/** No se abrió lo que pedía el botón («No hay 4K en Latino») y qué se puede hacer. «Elegir la fuente» la pone la pantalla. */
data class SinCoincidenciaCine(val titulo: String, val detalle: String, val alternativas: List<AlternativaCine>)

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
    /** El grupo (complemento, plugins, servidor…) al que pertenece: da su color. */
    val grupo: String? = null,
    /** La línea principal (el archivo o el nombre del stream). */
    val archivo: String? = null,
    /** «18,4 GB». */
    val tamano: String? = null,
    /** «412 semillas». */
    val semillas: String? = null,
    /** Etiquetas en verde (en caché del Debrid, HTTP directo, tu servidor, Usenet). */
    val destacadas: List<String> = emptyList(),
    /** Cuál es, aunque cambie de lugar al llegar otras (única en la lista). */
    val clave: String = "$id",
)

/** La pantalla de fuentes de un título o episodio. */
data class VistaFuentesCine(
    val titulo: String,
    /** «T1 E3 · El camino». */
    val episodio: String? = null,
    /** «Reanudar desde 36 min». */
    val reanudar: String? = null,
    val fondo: String? = null,
    val logo: String? = null,
    val carga: EstadoCarga,
    val grupos: List<GrupoFuentesCine> = emptyList(),
    /** El grupo elegido (null: todas). */
    val filtro: String? = null,
    val fuentes: List<FuenteCine> = emptyList(),
    /** Preparando la reproducción (reproducción automática, Debrid, Usenet…): se tapa la lista. */
    val preparando: Boolean = false,
    val mensajePreparando: String? = null,
    val mensaje: String? = null,
    /** «1 h 0 min». */
    val duracion: String? = null,
    /** El año de la película («2026»). */
    val anio: String? = null,
    /** Cuántos complementos faltan de responder. */
    val pendientes: Int = grupos.count { it.cargando },
    /** La fuente automática no abrió ninguna: por qué. La mejor va primero en [fuentes]. */
    val motivoSugerida: String? = null,
    /** Hay un reproductor externo (Y). Nuvio no lo tiene en Windows. */
    val externoDisponible: Boolean = false,
    /** Se pidió una calidad y un idioma con un botón y no hay (se tapa la lista hasta elegir). */
    val sinCoincidencia: SinCoincidenciaCine? = null,
)
