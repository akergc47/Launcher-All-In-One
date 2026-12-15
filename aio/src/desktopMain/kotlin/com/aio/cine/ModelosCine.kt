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
    /** De qué complemento viene (el «Destacado · Cinemeta» del Inicio). */
    val complemento: String? = null,
    /** Color (ARGB) mientras no hay imagen; null: uno estable por id. */
    val color: Long? = null,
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
    /** La miniatura se ve borrosa (ajuste de Nuvio para el siguiente episodio). */
    val desenfocar: Boolean = false,
    /** Al elegirlo se abre su ficha en lugar de seguir viendo. */
    val abrirFicha: Boolean = false,
    /** El episodio aún no se emite. */
    val sinEstrenar: Boolean = false,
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
    /** Los títulos (id) que ya están en tu biblioteca (botón «Biblioteca» del destacado y «Más acciones»). */
    val bibliotecaIds: Set<String> = emptySet(),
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
    /** Personas que coinciden (reparto, dirección…); vacío si el motor no las busca. */
    val personas: List<PersonaCine> = emptyList(),
    /** Los títulos de la persona elegida (A en una persona), si ya se pidieron. */
    val dePersona: FilaCine? = null,
)

/** De dónde sale la Biblioteca: la de este equipo o una lista de Trakt (opcional). */
enum class OrigenBiblioteca(val titulo: String) { Local("Biblioteca Nuvio"), Trakt("Lista de Trakt") }

/** En qué va cada título de tu biblioteca (chips de la Biblioteca; X lo cambia). */
enum class EstadoBiblioteca(val titulo: String) {
    Viendo("Viendo"), Pendiente("Pendiente de ver"), EnPausa("En pausa"), Completado("Completado"), Abandonado("Abandonado");

    /** El que sigue al cambiarlo con X. */
    val siguiente: EstadoBiblioteca get() = entries[(ordinal + 1) % entries.size]
}

data class VistaBibliotecaCine(
    val carga: EstadoCarga,
    val origen: OrigenBiblioteca = OrigenBiblioteca.Local,
    /** ¿Hay sesión de Trakt? (si no, la opción de Trakt invita a conectarlo en Configuración › Cine). */
    val traktConectado: Boolean = false,
    /** Secciones (Películas, Series… o las listas de Trakt: Viendo, Pendiente de ver…), los más recientes primero. */
    val secciones: List<FilaCine> = emptyList(),
    val total: Int = secciones.sumOf { it.titulos.size },
    val mensaje: String? = null,
    /** En qué va cada título (por [TituloCine.clave]); el que no está, pendiente de ver. */
    val estados: Map<String, EstadoBiblioteca> = emptyMap(),
    /** Cuántos hay de cada estado (si no se da, se cuentan los de [estados]). */
    val cuentas: Map<EstadoBiblioteca, Int>? = null,
    /** Todos, los añadidos más recientes primero (la cuadrícula). */
    val titulos: List<TituloCine> = secciones.flatMap { it.titulos }.distinctBy { it.clave },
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
    /** Para pedir sus títulos (el id de TMDB, si lo hay). */
    val id: String? = null,
)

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
    val trailers: List<TrailerCine> = emptyList(),
    /** Hay tráiler para ver. */
    val conTrailer: Boolean = trailers.isNotEmpty(),
    /** De dónde salen las calificaciones de más («MDBList»), si no son solo las del catálogo. */
    val fuenteCalificaciones: String? = null,
    /** Cuántos episodios tiene cada temporada, si el catálogo aún no los trae todos (si no, los de [episodios]). */
    val episodiosEnTemporada: Map<Int, Int> = emptyMap(),
    /** Cuántas personas hay en el reparto (si la lista trae solo las primeras). */
    val totalReparto: Int = reparto.size,
    /** Datos para «Detalles» («Géneros» a «Drama, Acción»…), en orden. */
    val detalles: List<Pair<String, String>> = emptyList(),
    val conDetalles: Boolean = true,
    val conComentarios: Boolean = true,
)

/** Un tráiler (o avance) de un título. */
data class TrailerCine(val nombre: String, val url: String, val tipo: String = "Tráiler")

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
    /** «1 h 0 min». */
    val duracion: String? = null,
    /** Reproducir la mejor fuente (automática) y reutilizar el último enlace (se cambian en Configuración › Cine). */
    val reproduccionAutomatica: Boolean? = null,
    val reutilizarEnlace: Boolean? = null,
    /** En qué se busca: «4 complementos · 1 repositorio de plugins · 1 servidor». */
    val buscandoEn: String? = null,
    /** Cuántos complementos faltan de responder. */
    val pendientes: Int = grupos.count { it.cargando },
    /** Hay un reproductor externo (Y). Nuvio no lo tiene en Windows. */
    val externoDisponible: Boolean = false,
)
