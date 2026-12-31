package com.aio.juegos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aio.datos.Tienda
import java.util.Locale
import kotlin.math.roundToLong

/** Pestañas de Juegos, después del Inicio (LB y RB las recorren; ver app/PestanasDeAio.kt). */
enum class PestanaJuegos(val titulo: String) {
    /** Todos tus juegos, los últimos que jugaste primero. */
    Biblioteca("Biblioteca"),
    /** Juegos de la tienda, por categorías. */
    Descubrir("Descubrir"),
    /** Lo que se descargó y cuánto ocupa. */
    Descargas("Descargas"),
    Estadisticas("Estadísticas"),
    /** Solo mientras hay una edición abierta . */
    Agregar("Agregar juegos"),
    ;

    companion object {
        fun visibles(conAgregar: Boolean): List<PestanaJuegos> = entries.filter { it != Agregar || conAgregar }
    }
}

/** Un amigo que tiene el juego (su inicial va en la portada). */
data class AmigoJuego(val nombre: String, val color: Color)

/** Categorías del filtro de la Biblioteca. */
enum class Categoria(val titulo: String) {
    Accion("Acción"), Shooter("Shooter"), Carreras("Carreras"), Rpg("RPG"),
    MundoAbierto("Mundo abierto"), Cooperativo("Cooperativo"), Indie("Indie"),
}

/** Un juego (o app) de la biblioteca, como lo dibuja la portada. */
data class JuegoBiblioteca(
    val id: String,
    val nombre: String,
    val tienda: Tienda,
    /** Color de la portada mientras no hay imagen (o si no se encuentra). */
    val color: Color,
    /** Minutos jugados (de la tienda y de AIO); 0 = sin jugar. */
    val minutos: Long = 0,
    /** App o programa agregado (la portada dice «App» en vez de horas). */
    val esApp: Boolean = false,
    val instalado: Boolean = true,
    val favorito: Boolean = false,
    val categorias: Set<Categoria> = emptySet(),
    val amigos: List<AmigoJuego> = emptyList(),
    /** % de reseñas positivas en Steam. */
    val calificacionSteam: Int? = null,
    /** Estrellas de GOG (0–5). */
    val calificacionGog: Float? = null,
    val calificacionOpenCritic: Int? = null,
    /** Tus estrellas (1–5). */
    val miCalificacion: Int? = null,
    /** Cuándo se agregó y cuándo se jugó por última vez (ms). */
    val agregado: Long = 0,
    val ultimaVez: Long? = null,
    /** Archivo de la portada (vertical) ya descargada, si hay. */
    val portada: String? = null,
    /** Horas que faltan para terminar la historia (HowLongToBeat o tu estimado), si se sabe. */
    val faltanHoras: Double? = null,
    /** Lo quitaste del Inicio (en la Biblioteca sigue igual). */
    val oculto: Boolean = false,
    /** La saga que le pusiste en «Editar datos». */
    val saga: String? = null,
    /** Su imagen a lo ancho, sin letras, si hay. */
    val fondo: String? = null,
    /** Lo que ocupa instalado, si se sabe. */
    val tamanoBytes: Long? = null,
    /** Su logo, si hay. */
    val logo: String? = null,
) {
    /** «2.6 h», «315 h», «Sin jugar» o «App». */
    val detalle: String get() = when {
        esApp -> "App"
        minutos <= 0 -> "Sin jugar"
        else -> textoHoras(minutos)
    }
}

/** Horas como en las portadas: con un decimal debajo de 10 h («2.6 h», «1 h») y enteras desde 10 («315 h»). */
fun textoHoras(minutos: Long): String {
    val h = minutos / 60.0
    if (h >= 10) return "${(h).roundToLong()} h"
    val t = String.format(Locale.US, "%.1f", h)
    return (if (t.endsWith(".0")) t.dropLast(2) else t) + " h"
}

/** «Mostrar». */
enum class Mostrar(val titulo: String) { Todos("Todos"), Instalados("Instalados"), NoInstalados("No instalados"), Favoritos("Favoritos") }

/** «Tienda o lanzador», en el orden del panel. */
enum class FiltroTienda(val titulo: String, val tienda: Tienda) {
    Steam("Steam", Tienda.Steam), Epic("Epic", Tienda.Epic), Gog("GOG", Tienda.Gog), Xbox("Xbox", Tienda.Xbox),
    Ea("EA", Tienda.Ea), Ubisoft("Ubisoft", Tienda.Ubisoft), Amazon("Amazon", Tienda.Amazon),
    BattleNet("Battle.net", Tienda.BattleNet), Apps("Apps", Tienda.Aplicacion),
}

/** «Tiempo jugado». */
enum class TiempoJugado(val titulo: String, val desde: Long, val hasta: Long) {
    SinJugar("Sin jugar", 0, 0),
    Menos2("< 2 h", 1, 2 * 60 - 1),
    De2a20("2–20 h", 2 * 60, 20 * 60 - 1),
    De20a100("20–100 h", 20 * 60, 100 * 60 - 1),
    Mas100("+100 h", 100 * 60, Long.MAX_VALUE),
}

/** «Calificación de la comunidad». */
enum class FiltroCalificacion(val titulo: String) { Steam80("Steam ≥ 80 %"), Gog4("GOG ≥ 4 ★"), OpenCritic80("OpenCritic ≥ 80") }

/** «Ordenar por». [enPanel]: se muestra en el panel (el orden «Jugado recientemente» solo se elige en Configuración). */
enum class OrdenBiblioteca(val titulo: String, val enPanel: Boolean = true) {
    MasJugados("Más jugados"),
    MenosJugados("Menos jugados"),
    MejorComunidad("Mejor valorados (comunidad)"),
    MejorTuyo("Mejor valorados (por ti)"),
    Agregados("Agregados recientemente"),
    Nombre("Nombre A–Z"),
    Recientes("Jugado recientemente", enPanel = false),
}

/**
 * Tamaño de las portadas. Mediana es la de las ilustraciones (116×164); las demás guardan la proporción de las
 * muestras de Configuración › Juegos (30, 40, 52 y 62 de ancho).
 */
enum class TamanoPortadas(val titulo: String, val letra: String?, val ancho: Dp, val alto: Dp) {
    Chica("Chica", "S", 87.dp, 123.dp),
    Mediana("Mediana", "M", 116.dp, 164.dp),
    Grande("Grande", "L", 151.dp, 213.dp),
    Enorme("Enorme", null, 180.dp, 254.dp),
}

/** Filtros, orden, tamaño y búsqueda de la Biblioteca (se recuerdan mientras AIO está abierto). */
class EstadoBiblioteca(
    mostrar: Mostrar = Mostrar.Instalados,
    orden: OrdenBiblioteca = OrdenBiblioteca.Recientes,
    tamano: TamanoPortadas = TamanoPortadas.Mediana,
    panelAbierto: Boolean = false,
) {
    /** Se ve un juego sin portada (el motor la busca antes que las demás). */
    var alVerSinPortada: (JuegoBiblioteca) -> Unit = {}

    var mostrar by mutableStateOf(mostrar)
    var tiendas by mutableStateOf(emptySet<FiltroTienda>())
    var categorias by mutableStateOf(emptySet<Categoria>())
    var tiempos by mutableStateOf(emptySet<TiempoJugado>())
    var calificaciones by mutableStateOf(emptySet<FiltroCalificacion>())
    var orden by mutableStateOf(orden)
    var tamano by mutableStateOf(tamano)
    var panelAbierto by mutableStateOf(panelAbierto)
    /** El menú plano de orden está abierto. */
    var menuOrden by mutableStateOf(false)
    var busqueda by mutableStateOf("")
    /** De Configuración › Juegos: ícono de la tienda y amigos en cada portada; la enfocada se mueve si es animada. */
    var conTienda by mutableStateOf(true)
    var conAmigos by mutableStateOf(true)
    var animadas by mutableStateOf(true)

    /** Cuántos filtros hay puestos (el número del botón «Filtros»). */
    val cuantosFiltros: Int get() =
        (if (mostrar != Mostrar.Todos) 1 else 0) + tiendas.size + categorias.size + tiempos.size + calificaciones.size

    fun quitarFiltros() {
        mostrar = Mostrar.Todos
        tiendas = emptySet(); categorias = emptySet(); tiempos = emptySet(); calificaciones = emptySet()
    }

    /** Los órdenes que se ofrecen: los del panel (y «Jugado recientemente» solo mientras es el que está puesto). */
    fun ordenesOfrecidos(): List<OrdenBiblioteca> = OrdenBiblioteca.entries.filter { it.enPanel || it == orden }

    /** Pasa al orden siguiente ([d] = 1) o anterior (-1) de los que se ofrecen (LB / RB). */
    fun moverOrden(d: Int) {
        val lista = ordenesOfrecidos()
        orden = lista[(lista.indexOf(orden) + d).mod(lista.size)]
    }

    /** «Instalados · Steam, Epic» (lo que está puesto, para la línea de arriba de las portadas). */
    fun resumen(): String = buildList {
        if (mostrar != Mostrar.Todos) add(mostrar.titulo)
        if (tiendas.isNotEmpty()) add(FiltroTienda.entries.filter { it in tiendas }.joinToString(", ") { it.titulo })
        if (categorias.isNotEmpty()) add(Categoria.entries.filter { it in categorias }.joinToString(", ") { it.titulo })
        if (tiempos.isNotEmpty()) add(TiempoJugado.entries.filter { it in tiempos }.joinToString(", ") { it.titulo })
        if (calificaciones.isNotEmpty()) add(FiltroCalificacion.entries.filter { it in calificaciones }.joinToString(", ") { it.titulo })
    }.joinToString(" · ")

    fun aplicar(juegos: List<JuegoBiblioteca>): List<JuegoBiblioteca> {
        val q = busqueda.trim().lowercase()
        val lista = juegos.filter { j ->
            (q.isEmpty() || q in j.nombre.lowercase()) &&
                when (mostrar) {
                    Mostrar.Todos -> true
                    Mostrar.Instalados -> j.instalado
                    Mostrar.NoInstalados -> !j.instalado
                    Mostrar.Favoritos -> j.favorito
                } &&
                (tiendas.isEmpty() || tiendas.any { it.tienda == j.tienda }) &&
                (categorias.isEmpty() || categorias.any { it in j.categorias }) &&
                (tiempos.isEmpty() || tiempos.any { t -> !j.esApp && j.minutos.coerceAtLeast(0) in t.desde..t.hasta }) &&
                calificaciones.all { c ->
                    when (c) {
                        FiltroCalificacion.Steam80 -> (j.calificacionSteam ?: 0) >= 80
                        FiltroCalificacion.Gog4 -> (j.calificacionGog ?: 0f) >= 4f
                        FiltroCalificacion.OpenCritic80 -> (j.calificacionOpenCritic ?: 0) >= 80
                    }
                }
        }
        val porNombre = compareBy<JuegoBiblioteca, String>(String.CASE_INSENSITIVE_ORDER) { it.nombre }
        return when (orden) {
            OrdenBiblioteca.MasJugados -> lista.sortedWith(compareByDescending<JuegoBiblioteca> { it.minutos }.then(porNombre))
            OrdenBiblioteca.MenosJugados -> lista.sortedWith(compareBy<JuegoBiblioteca> { it.minutos }.then(porNombre))
            OrdenBiblioteca.MejorComunidad -> lista.sortedWith(compareByDescending<JuegoBiblioteca> { calificacionComunidad(it) }.then(porNombre))
            OrdenBiblioteca.MejorTuyo -> lista.sortedWith(compareByDescending<JuegoBiblioteca> { it.miCalificacion ?: 0 }.then(porNombre))
            OrdenBiblioteca.Agregados -> lista.sortedWith(compareByDescending<JuegoBiblioteca> { it.agregado }.then(porNombre))
            OrdenBiblioteca.Nombre -> lista.sortedWith(porNombre)
            OrdenBiblioteca.Recientes -> lista.sortedWith(compareByDescending<JuegoBiblioteca> { it.ultimaVez ?: 0L }.then(porNombre))
        }
    }
}

/** Calificación de la comunidad en 0–100 (Steam, si no OpenCritic, si no GOG en estrellas × 20). */
fun calificacionComunidad(j: JuegoBiblioteca): Int =
    j.calificacionSteam ?: j.calificacionOpenCritic ?: j.calificacionGog?.let { (it * 20).toInt() } ?: 0
