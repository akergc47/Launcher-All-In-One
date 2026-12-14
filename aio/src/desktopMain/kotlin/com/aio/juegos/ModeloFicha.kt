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
data class PistaBanda(val titulo: String, val duracion: String)

/** La banda sonora del juego (YouTube Music). [pistas] vacía mientras se busca o si no se encontró. */
data class BandaSonora(
    val detalle: String,
    val pistas: List<PistaBanda>,
    val degradado: List<Pair<Float, Color>>,
    val portada: String? = null,
    /** Mientras no hay pistas: por qué («Buscando…», «No se encontró»…). */
    val aviso: String? = null,
)

/** Una portada para elegir (panel «Portadas»). */
data class OpcionPortada(
    val etiqueta: String,
    val color: Color,
    /** Degradado que se mueve (portada animada de ejemplo); null = color liso o imagen. */
    val degradado: List<Pair<Float, Color>>? = null,
    val ubicacion: String? = null,
    val elegida: Boolean = false,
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
    /** Banda de arriba (detrás de la barra) y fondo grande del juego cuando no hay imagen. */
    val degradadoBanda: List<Pair<Float, Color>>,
    val degradadoFondo: List<Pair<Float, Color>>,
    val fondo: String? = null,
    val logo: String? = null,
    /** Sin logo: en la ilustración se ve el recuadro punteado; con datos reales, el nombre en grande. */
    val recuadroLogo: Boolean = false,
    /** «Fondo: portada animada · Steam · 1.4 MB» (null = no se muestra). */
    val etiquetaFondo: String? = null,
    val musicaSonando: Boolean = false,
    val calificacion: Int = 0,
    val favorito: Boolean = false,
    val datos: List<DatoFicha>,
    val amigos: List<AmigoFicha> = emptyList(),
    val notaAmigos: String = "Steam muestra sus horas · Epic y EA solo si están en línea",
    val duracion: DuracionFicha? = null,
    val editables: DatosEditables,
    val partidas: List<PartidaGuardada> = emptyList(),
    val opcionesPortada: List<OpcionPortada> = emptyList(),
    /** «Vertical ✓», «Horizontal ✓»… (formatos ya descargados). */
    val formatosPortada: List<String> = emptyList(),
    val bandaSonora: BandaSonora? = null,
    val similares: List<JuegoBiblioteca> = emptyList(),
    /** «Mundo abierto · Western · Historia larga» (de qué se parecen). */
    val temaSimilares: String = "",
    /** Carpeta y ejecutable (aviso de «Archivos locales»). */
    val carpeta: String = "",
    /** «Steam · la música se pausa sola · Vista + Menú abre el menú rápido». */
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
    /** De Configuración › Juegos › Sonidos, música y animaciones (y «Animadas también en la página del juego»). */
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
    /** Enfoque de los botones con el control (índice en la fila de botones). */
    var boton by mutableIntStateOf(0)

    fun calificar(r: Int) {
        calificacion = r
        giro++
    }

    fun alternarFavorito() {
        favorito = !favorito
        if (favorito) golpesFavorito++
    }
}
