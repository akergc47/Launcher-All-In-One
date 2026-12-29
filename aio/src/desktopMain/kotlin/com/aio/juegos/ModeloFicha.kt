package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.aio.datos.Tienda
import com.aio.ui.AioColores
import kotlin.math.roundToLong

/** Lo que se pide al editar los datos de un juego. */
data class DatosEditables(
    val nombre: String,
    val saga: String,
    val genero: String,
    val lanzamiento: String,
    val ejecutable: String,
    val argumentos: String,
)

/** Una partida guardada o un respaldo. */
data class PartidaGuardada(val titulo: String, val detalle: String)

/** Una pista de la banda sonora. */
data class PistaBanda(val titulo: String, val duracion: String, val id: String = titulo)

/** Lo que se puede hacer con una canción de la banda sonora («Opciones»). */
enum class OpcionPista(val clave: String, val titulo: String) {
    Siguiente("siguiente", "Reproducir siguiente"), Cola("cola", "Agregar a la cola"),
    Biblioteca("biblioteca", "Agregar a tu biblioteca"), QuitarBiblioteca("quitarBiblioteca", "Quitar de tu biblioteca"),
    Descargar("descargar", "Descargar"), QuitarDescarga("quitarDescarga", "Quitar la descarga"),
    VerEnMusica("verEnMusica", "Ver en la pestaña Música"), Artista("artista", "Buscar más del artista"), Album("album", "Ir a álbum"),
    Enlace("enlace", "Copiar enlace"),
}

/** En qué va la búsqueda de la banda sonora. */
enum class EstadoBanda { Buscando, Lista, NoEncontrada, SinRed, SinMusica }

/** La banda sonora del juego (YouTube Music, con el motor de Música). */
data class BandaSonora(
    val estado: EstadoBanda,
    /** El álbum o la playlist encontrada. */
    val titulo: String = "",
    val detalle: String = "",
    val pistas: List<PistaBanda> = emptyList(),
    val portada: String? = null,
    /** Es un álbum (y no una lista de canciones). */
    val esAlbum: Boolean = true,
    /** La pista que está puesta en Música (null: ninguna de estas). */
    val suena: Int? = null,
    val sonando: Boolean = false,
)

/** Un juego parecido, del catálogo de Descubrir. */
data class SimilarFicha(
    /** Su clave en Descubrir. */
    val id: String,
    val nombre: String,
    /** «RPG · Mundo abierto · 46 GB». */
    val detalle: String,
    /** Por qué está aquí: «En común: Western · Mundo abierto», «De la misma saga» o «Reciente en tus fuentes». */
    val motivo: String,
    val color: Color,
    val portada: String? = null,
    val precio: String? = null,
    /** false: no se sabe que se parezca (completa la lista de 10). */
    val parecido: Boolean = true,
)

/** En qué va un mini tráiler. */
enum class FaseTrailer { Buscando, Sonando, NoHay, Fallo }

/** El mini tráiler pedido: de qué juego parecido y cómo va. */
data class TrailerFicha(val id: String, val fase: FaseTrailer, val mensaje: String = "", val miniatura: String? = null)

/** Una imagen para elegir (portada, fondo o logo). */
data class OpcionArte(
    val id: String,
    /** La que se dibuja para elegir (chica). */
    val miniatura: String?,
    /** «Steam», «SteamGridDB»… */
    val fuente: String,
    /** «600×900 · Se adapta bien». */
    val detalle: String,
    val enUso: Boolean = false,
    val color: Color = AioColores.Circulo,
)

/** Las opciones que se ven de una imagen: 10 a la vez. Con [buscando] y opciones, faltan de llegar. */
data class VistaArte(
    val opciones: List<OpcionArte> = emptyList(),
    val buscando: Boolean = false,
    /** La que se está guardando. */
    val guardando: String? = null,
    /** Lo que hay que saber («Ya viste todas…», «Sin conexión…»). */
    val mensaje: String? = null,
    /** El mensaje se arregla con tu clave de SteamGridDB: se ofrece ponerla. */
    val faltaClave: Boolean = false,
)

/** Todo lo que muestra la página de un juego. */
data class FichaDatos(
    val id: String?,
    val nombre: String,
    val tienda: Tienda,
    val instalado: Boolean,
    /** Portada sin imagen: degradado que se mueve (o color liso). */
    val degradadoPortada: List<Pair<Float, Color>>,
    /** La portada de la animación de inicio cuando no hay imagen. */
    val degradadoInicio: List<Pair<Float, Color>> = degradadoPortada,
    val portada: String? = null,
    /** El fondo del juego cuando no hay imagen. */
    val degradadoFondo: List<Pair<Float, Color>>,
    val fondo: String? = null,
    val logo: String? = null,
    val calificacion: Int = 0,
    val favorito: Boolean = false,
    /** En recuadros debajo del nombre: estudio, tienda y clasificación. */
    val recuadros: List<String> = emptyList(),
    /** «Acción · Roguelike». */
    val categorias: String = "",
    val descripcion: String? = null,
    /** La cuadrícula: editor, desarrollador, lanzamiento, última vez, logros y tamaño. */
    val datos: List<DatoPagina>,
    /** Lo demás que se sabe del juego (tiempo jugado, cuánto dura, comunidad y amigos): va en Opciones. */
    val extras: List<DatoPagina> = emptyList(),
    /** Las que se ven (hasta [CapturasALaVista]). */
    val capturas: List<com.aio.juegos.motor.CapturaJuego> = emptyList(),
    /** Mientras no hay capturas: «Buscando capturas…» o por qué no hay. */
    val avisoCapturas: String? = null,
    val editables: DatosEditables,
    val partidas: List<PartidaGuardada> = emptyList(),
    val arte: Map<TipoImagen, VistaArte> = emptyMap(),
    val bandaSonora: BandaSonora? = null,
    val similares: List<SimilarFicha> = emptyList(),
    /** Mientras se buscan o si no hay de dónde sacarlos. */
    val avisoSimilares: String? = null,
    /** No hay juegos en Descubrir: se ofrece agregar una fuente. */
    val sinFuentes: Boolean = false,
    val trailer: TrailerFicha? = null,
    /** «Mundo abierto · Western · Historia larga» (de qué se parecen). */
    val temaSimilares: String = "",
    /** A dónde regresa B: «Biblioteca» o «Inicio». */
    val regresaA: String = "Biblioteca",
    /** «Steam · la música se pausa sola». */
    val notaInicio: String = "",
    /** Los botones de la página, en su orden. Los de un juego de la tienda son otros: no hay nada que jugar ni que editar. */
    val botones: List<BotonFicha> = BotonFicha.DeBiblioteca,
)

/** Horas aproximadas: «~48 h». */
fun horasAprox(h: Double): String = "~${h.roundToLong()} h"

/** Nombre de cada calificación (0–5 estrellas). */
fun nombreCalificacion(r: Int): String = listOf("Sin calificar", "Pésimo", "Malo", "Bueno", "Muy bueno", "¡Obra maestra!")[r.coerceIn(0, 5)]

/** Color de las estrellas y su nombre: dorado claro con 5, rojo con 1–2, amarillo con 3–4. */
fun colorCalificacion(r: Int): Color = when {
    r == 5 -> Color(0xFFFFD34D)
    r <= 2 -> Color(0xFFFF6B6B)
    else -> Color(0xFFF5C518)
}

/** El aviso de «Archivos locales»: la carpeta que se abrió ([carpeta]) o que no hay ninguna (null). */
data class AvisoDeCarpeta(val carpeta: String?)

/** Panel abierto encima de la página (Editar, Partidas y Similares se abren desde Opciones y regresan ahí). */
enum class PanelFicha { Ninguno, Editar, Portadas, Partidas, Similares }

/** Lo que pasa en la página de un juego (calificación, favorito, paneles y animaciones). */
class EstadoFicha(calificacion: Int = 0, favorito: Boolean = false, oculto: Boolean = false) {
    /** De Configuración › Pantalla y sonido › Sonidos y animaciones (y «Animadas también en la página del juego»). */
    var animarEntrada by mutableStateOf(true)
    var chispas by mutableStateOf(true)
    var portadaAnimada by mutableStateOf(false)
    var transiciones by mutableStateOf(Transiciones.Completas)
    var calificacion by mutableIntStateOf(calificacion)
    /** Cambia con cada calificación (vuelve a lanzar la animación del nombre). */
    var giro by mutableIntStateOf(0)
    var favorito by mutableStateOf(favorito)
    /** Cambia cada vez que se marca favorito (vuelve a lanzar el corazón y sus chispas). */
    var golpesFavorito by mutableIntStateOf(0)
    /** «Ocultar del inicio». */
    var oculto by mutableStateOf(oculto)
    var panel by mutableStateOf(PanelFicha.Ninguno)
    /** El panel «Opciones» (X). */
    var opciones by mutableStateOf(false)
    /** La captura a pantalla completa; −1: ninguna. */
    var captura by mutableIntStateOf(-1)
    /** La animación de inicio (3.4 s). */
    var iniciando by mutableStateOf(false)
    /** Banda sonora: baja desde arriba; al volver al juego sube. */
    var musica by mutableStateOf(false)
    /** Las transiciones de la banda sonora: las elegidas en Configuración, también sin cargador (baja una vez y ya; no gasta). */
    var transicionesBanda by mutableStateOf(Transiciones.Completas)
    /** La canción de la que se están viendo las opciones (X); −1: ninguna. */
    var opcionesPista by mutableIntStateOf(-1)
    var musicaSaliendo by mutableStateOf(false)
    /** Aviso «Abriendo la carpeta del juego» (2.8 s). */
    var avisoCarpeta by mutableStateOf<AvisoDeCarpeta?>(null)
    /** Qué se está cambiando en «Cambiar imagen». */
    var tipoArte by mutableStateOf(TipoImagen.Portada)
    /** Sube cada vez que se pide escribir con qué nombre buscar las imágenes (Y). */
    var pedirTextoArte by mutableIntStateOf(0)
    /** Cómo salió poner una imagen tuya. */
    var avisoArte by mutableStateOf<String?>(null)
    /** El juego parecido con el enfoque (su clave): se queda en su lugar aunque la lista se complete. */
    var similarActual by mutableStateOf<String?>(null)
    /** Ya se empezaron a buscar los parecidos. */
    var similaresPedidos = false

    fun calificar(r: Int) {
        calificacion = r
        giro++
    }

    fun alternarFavorito() {
        favorito = !favorito
        if (favorito) golpesFavorito++
    }
}
