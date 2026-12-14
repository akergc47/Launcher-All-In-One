package com.aio.datos

import androidx.compose.ui.graphics.Color
import com.aio.ui.AioColores

/** Tienda de un juego y su insignia. */
enum class Tienda(val insignia: String, val color: Color, val nombre: String) {
    Steam("ST", AioColores.Steam, "Steam"),
    Ubisoft("UBI", AioColores.Ubisoft, "Ubisoft"),
    Epic("EP", AioColores.Epic, "Epic"),
    Xbox("XB", AioColores.Xbox, "Xbox"),
    Gog("GOG", AioColores.Gog, "GOG"),
    Ea("EA", AioColores.Ea, "EA"),
    BattleNet("BN", AioColores.BattleNet, "Battle.net"),
    Amazon("AMZ", AioColores.Amazon, "Amazon"),
    Aplicacion("APP", AioColores.Aplicacion, "Agregado a mano"),
}

data class JuegoReciente(
    val nombre: String,
    val horas: String,
    val color: Color,
    val tienda: Tienda,
    val estado: String = "Instalado",
    val horasJugadas: String = horas,
    val faltan: String? = null,
    val estrellas: Int = 4,
    /** «te faltan ~48 h» (versión corta de [faltan]). */
    val faltanCorto: String? = null,
    /** Archivo o dirección de la portada, si hay (si no, se ve [color]). */
    val portada: String? = null,
    /** Id del juego en la biblioteca (null en los datos de ejemplo). */
    val id: String? = null,
)

data class SeguirViendo(
    val titulo: String,
    val episodio: String,
    val falta: String,
    val progreso: Float,
    val color: Color,
    val capitulo: String? = null,
)

data class UltimaCancion(
    val titulo: String,
    val artista: String,
    val posicion: String,
    val color: Color,
    /** Avance de la canción (0–1). */
    val progreso: Float = 0f,
)

/** «Continuar jugando»: el último juego abierto. */
data class ContinuarJugando(val juego: JuegoReciente, val ultimaVez: String, val amigosJugando: Int = 0)

/** Un renglón de una columna del Inicio Columnas (juego, canción, película o canal). */
data class ElementoColumna(val titulo: String, val detalle: String, val color: Color, val redondo: Boolean = false)

/** Lo que muestra cada columna del Inicio Columnas. */
data class ColumnasInicio(
    val juegos: List<ElementoColumna>,
    val musica: List<ElementoColumna>,
    val cine: List<ElementoColumna>,
    val tv: List<ElementoColumna>,
)

/** Una tarjeta de «Para ti» (de la pestaña Descubrir). */
data class Sugerencia(
    val titulo: String,
    val detalle: String,
    val color: Color,
    /** Portada del juego (en las sugerencias de verdad) y su id en Descubrir, para abrir su página. */
    val imagen: String? = null,
    val id: String? = null,
)

/** Descarga en curso (juegos). */
data class DescargaActiva(val nombre: String, val porcentaje: Int, val velocidad: String, val falta: String? = null, val siguiente: String? = null)

/** Lo que muestra el Inicio. Mientras no hay datos reales (primer arranque) se usan los de las ilustraciones. */
data class DatosInicio(
    val recientes: List<JuegoReciente>,
    val totalBiblioteca: Int,
    val seguirViendo: SeguirViendo?,
    val ultimaCancion: UltimaCancion?,
    val continuar: ContinuarJugando? = null,
    val descarga: DescargaActiva? = null,
    /** Juegos instalados (de [totalBiblioteca]). */
    val instalados: Int = 0,
    val paraTi: List<Sugerencia> = emptyList(),
    val canalesTv: Int = 0,
    val pestanasNavegador: Int = 0,
    val columnas: ColumnasInicio? = null,
)

/** Qué hace un clic en una sugerencia de «Para ti»: abre su página de Descubrir. null = no hace nada (capturas). */
val LocalAbrirSugerencia = androidx.compose.runtime.staticCompositionLocalOf<((String) -> Unit)?> { null }

/** Qué hace un clic (o A) en una portada del Inicio: abre la página del juego. null = no hace nada (capturas). */
val LocalAbrirJuego = androidx.compose.runtime.staticCompositionLocalOf<((JuegoReciente) -> Unit)?> { null }

/** Datos de ejemplo de las ilustraciones (portadas, horas y nombres de muestra). */
object Muestra {
    val inicio = DatosInicio(
        recientes = listOf(
            JuegoReciente("Red Dead Redemption 2", "2.6 h", Color(0xFF7A2E2E), Tienda.Steam, horasJugadas = "2.6 h jugadas", faltan = "Te faltan ~48 h para la historia", estrellas = 4, faltanCorto = "te faltan ~48 h"),
            JuegoReciente("HELLDIVERS 2", "315 h", Color(0xFF2E4A7A), Tienda.Steam),
            JuegoReciente("Need for Speed Heat", "58 h", Color(0xFF3D2E7A), Tienda.Steam),
            JuegoReciente("Bodycam", "10 h", Color(0xFF2E6B5A), Tienda.Steam),
            JuegoReciente("ARC Raiders", "2.3 h", Color(0xFF7A5A2E), Tienda.Steam),
            JuegoReciente("Assassin's Creed Unity", "12 h", Color(0xFF4A4F5C), Tienda.Ubisoft),
            JuegoReciente("Fortnite", "6 h", Color(0xFF2E5F7A), Tienda.Epic),
            JuegoReciente("Roblox", "1 h", Color(0xFF6B2E5A), Tienda.Xbox),
        ),
        totalBiblioteca = 124,
        seguirViendo = SeguirViendo("The Last of Us", "T1 E3", "faltan 24 min", 0.6f, Color(0xFF2E4A3A), capitulo = "El camino"),
        ultimaCancion = UltimaCancion("Luces de neón", "Los Satélites", "1:42 de 3:58", Color(0xFF3D2E7A), progreso = 0.42f),
        continuar = ContinuarJugando(
            JuegoReciente("HELLDIVERS 2", "315 h", Color(0xFF2E4A7A), Tienda.Steam),
            ultimaVez = "ayer",
            amigosJugando = 2,
        ),
        descarga = DescargaActiva("Bodycam", 62, "18 MB/s"),
        instalados = 37,
        paraTi = listOf(
            Sugerencia("Recomendado", "Por tus horas en acción", Color(0xFF4A4F5C)),
            Sugerencia("Mejor valorado", "97 % positivas en Steam", Color(0xFF2E5F7A)),
            Sugerencia("Recién estrenado", "Salió esta semana", Color(0xFF6B2E5A)),
            Sugerencia("Oferta", "-60 % en una tienda", Color(0xFF5A6B2E)),
        ),
        canalesTv = 412,
        pestanasNavegador = 3,
        columnas = ColumnasInicio(
            juegos = listOf(
                ElementoColumna("HELLDIVERS 2", "315 h · ayer", Color(0xFF2E4A7A)),
                ElementoColumna("Bodycam", "10 h · nuevo", Color(0xFF2E6B5A)),
                ElementoColumna("Red Dead Redemption 2", "2.6 h", Color(0xFF7A2E2E)),
                ElementoColumna("Hades II", "19 h", Color(0xFF3D2E7A)),
            ),
            musica = listOf(
                ElementoColumna("Luces de neón", "Sonando · Los Satélites", Color(0xFF2E4A7A)),
                ElementoColumna("Para manejar", "Playlist", Color(0xFF7A5A2E)),
                ElementoColumna("Nova Ríos", "Artista", Color(0xFF6B2E5A), redondo = true),
                ElementoColumna("Descargas", "Sin conexión", Color(0xFF2F6E3B)),
            ),
            cine = listOf(
                ElementoColumna("The Last of Us", "Seguir viendo · T1 E3 · faltan 24 min", Color(0xFF5A2E7A)),
                ElementoColumna("Película de ejemplo", "En tu lista", Color(0xFF7A2E2E)),
                ElementoColumna("Serie de ejemplo", "Nuevo episodio", Color(0xFF2E5F7A)),
                ElementoColumna("Documental", "Recomendado", Color(0xFF4A4F5C)),
            ),
            tv = listOf(
                ElementoColumna("Red Deportiva 2", "Águilas vs Halcones · en vivo", Color(0xFF1E3A2A)),
                ElementoColumna("Noticias 24", "Noticiero de la noche", Color(0xFF2E4A7A)),
                ElementoColumna("Cine Clásico", "El último faro", Color(0xFF3D2E7A)),
                ElementoColumna("Deportes hoy", "3 en vivo", Color(0xFF7A2E2E)),
            ),
        ),
    )
}
