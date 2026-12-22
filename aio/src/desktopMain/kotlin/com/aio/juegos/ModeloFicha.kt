package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.aio.datos.Tienda
import com.aio.ui.AioColores
import kotlin.math.roundToLong

/** Un amigo que tiene el juego (tarjeta «Amigos que lo tienen»). */
data class AmigoFicha(
    val nombre: String,
    val color: Color,
    val tienda: Tienda,
    /** «Jugando ahora», «84 h jugadas», «En línea · lo jugó ayer»… */
    val estado: String,
    val colorEstado: Color = AioColores.TextoSecundario,
)

/** Uno de los cinco datos de la página (tiempo jugado, última vez, logros, tamaño, comunidad). */
data class DatoFicha(val titulo: String, val valor: String, val detalle: String)

/** Lo que dura el juego (HowLongToBeat) y lo que llevas, en horas. */
data class DuracionFicha(val tuyas: Double, val historia: Double, val extras: Double, val completo: Double)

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

/** Las opciones que se ven de una imagen: 4 a la vez. */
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
    /** «Instalado en D:\SteamLibrary» o «No instalado». */
    val ubicacion: String,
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
    /** De dónde es el fondo: «Fondo: imagen del juego · Steam» (null = no se sabe). Sale al cambiarlo. */
    val etiquetaFondo: String? = null,
    val calificacion: Int = 0,
    val favorito: Boolean = false,
    val datos: List<DatoFicha>,
    val amigos: List<AmigoFicha> = emptyList(),
    val notaAmigos: String = "Steam muestra sus horas · Epic y EA solo si están en línea",
    val duracion: DuracionFicha? = null,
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
    /** Carpeta y ejecutable (aviso de «Archivos locales»). */
    val carpeta: String = "",
    /** «Steam · la música se pausa sola». */
    val notaInicio: String = "",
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

/** Panel abierto encima de la página. */
enum class PanelFicha { Ninguno, Editar, Portadas, Partidas, Similares }

/** Lo que pasa en la página de un juego (calificación, favorito, paneles y animaciones). */
class EstadoFicha(calificacion: Int = 0, favorito: Boolean = false) {
    /** De Configuración › Pantalla y sonido › Sonidos y movimiento (y «Animadas también en la página del juego»). */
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
    var panel by mutableStateOf(PanelFicha.Ninguno)
    /** «Jugar»: la portada se aprieta (0.6 s) y sale la animación de inicio (3.4 s). */
    var presionada by mutableIntStateOf(0)
    var iniciando by mutableStateOf(false)
    /** Banda sonora: baja desde arriba; al volver al juego sube. */
    var musica by mutableStateOf(false)
    var musicaSaliendo by mutableStateOf(false)
    /** Aviso «Abriendo la carpeta del juego» (2.8 s). */
    var avisoCarpeta by mutableStateOf(false)
    /** Qué imagen se está cambiando en el panel «Portada, fondo y logo». */
    var tipoArte by mutableStateOf(TipoImagen.Portada)
    /** El juego parecido con el enfoque (su clave): se queda en su lugar aunque la lista se complete. */
    var similarActual by mutableStateOf<String?>(null)

    fun calificar(r: Int) {
        calificacion = r
        giro++
    }

    fun alternarFavorito() {
        favorito = !favorito
        if (favorito) golpesFavorito++
    }
}
