package com.aio.juegos

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import java.text.Collator
import java.text.Normalizer
import java.time.LocalDate
import java.util.Locale

/** Una fuente donde aparece un juego (su nombre en la etiqueta azul de la portada). */
data class FuenteJuego(val nombre: String, val color: Color = Color(0xFF2F7BFF))

/** «Tipo de juego» (de las categorías de Steam). */
enum class TipoJuego(val titulo: String) {
    UnJugador("Un jugador"), Multijugador("Multijugador"), Cooperativo("Cooperativo"), CoopLocal("Coop. local"), VR("VR"),
}

/** «Categoría» (de los géneros de Steam). */
enum class GeneroJuego(val titulo: String) {
    Accion("Acción"), Aventura("Aventura"), RPG("RPG"), Shooter("Shooter"), Carreras("Carreras"), Terror("Terror"),
    Estrategia("Estrategia"), Deportes("Deportes"), Indie("Indie"),
}

/** «Peso» de la descarga, en GB: [desde] < peso ≤ [hasta]. */
enum class PesoJuego(val titulo: String, val desde: Double, val hasta: Double) {
    Menos10("< 10 GB", 0.0, 10.0), De10a30("10–30 GB", 10.0, 30.0), De30a60("30–60 GB", 30.0, 60.0),
    De60a100("60–100 GB", 60.0, 100.0), Mas100("> 100 GB", 100.0, Double.MAX_VALUE),
}

/** «Calificación»: reseñas positivas de Steam (%). */
enum class CalificacionDescubrir(val titulo: String) {
    Steam90("Steam ≥ 90 %"), Steam80("≥ 80 %"), Steam70("≥ 70 %"),
}

/** «Lanzamiento». Los años van con el año de hoy (en 2026: 2026, 2025 y 2020–2024). */
enum class LanzamientoJuego { Recientes, Proximos, EsteAnio, AnioPasado, AniosAntes, Clasicos;

    fun titulo(hoy: LocalDate): String {
        val a = hoy.year
        return when (this) {
            Recientes -> "Recién estrenados"
            Proximos -> "Próximos estrenos"
            EsteAnio -> "$a"
            AnioPasado -> "${a - 1}"
            AniosAntes -> "${a - 6}–${a - 2}"
            Clasicos -> "Clásicos"
        }
    }

    fun incluye(fecha: LocalDate, hoy: LocalDate): Boolean = when (this) {
        Recientes -> !fecha.isAfter(hoy) && fecha.isAfter(hoy.minusDays(90))
        Proximos -> fecha.isAfter(hoy)
        EsteAnio -> fecha.year == hoy.year
        AnioPasado -> fecha.year == hoy.year - 1
        AniosAntes -> fecha.year in (hoy.year - 6)..(hoy.year - 2)
        Clasicos -> fecha.year < hoy.year - 6
    }
}

/** «Precio (MXN)»: el más bajo entre Steam, GOG, Fanatical y Humble. */
enum class PrecioJuego(val titulo: String) {
    Gratis("Gratis"), Hasta200("Hasta $200"), De200a500("$200–$500"), De500a1000("$500–$1,000"),
    Mas1000("Más de $1,000"), Oferta("En oferta");

    fun incluye(t: TarjetaDescubrir): Boolean {
        val p = t.precioMxn ?: return false
        return when (this) {
            Gratis -> p == 0.0
            Hasta200 -> p > 0.0 && p <= 200.0
            De200a500 -> p > 200.0 && p <= 500.0
            De500a1000 -> p > 500.0 && p <= 1000.0
            Mas1000 -> p > 1000.0
            Oferta -> t.enOferta
        }
    }
}

/** Un juego del catálogo de tus fuentes (tarjeta de Descubrir). */
data class TarjetaDescubrir(
    val id: String,
    val nombre: String,
    /** «RPG · 46 GB». */
    val detalle: String,
    val color: Color,
    val fuentes: List<FuenteJuego>,
    val amigos: List<AmigoJuego> = emptyList(),
    /** «$ 699 · Fanatical» (precio más bajo en pesos); null mientras se busca o si no se vende. */
    val precio: String? = null,
    val portada: String? = null,
    /** Degradado que se mueve cuando está enfocada y no hay imagen (si no hay, sale del color). */
    val degradado: List<Pair<Float, Color>>? = null,
    // para filtrar y ordenar (null o vacío: no se sabe todavía)
    val generos: Set<GeneroJuego> = emptySet(),
    val tipos: Set<TipoJuego> = emptySet(),
    val pesoGb: Double? = null,
    /** Reseñas positivas en Steam (%). */
    val steam: Int? = null,
    val lanzamiento: LocalDate? = null,
    val precioMxn: Double? = null,
    val enOferta: Boolean = false,
    /** Cuándo apareció en tus fuentes (milisegundos; la fecha de subida que trae la fuente), para «Recién agregados». 0: la fuente no la trae. */
    val agregado: Long = 0,
    /** Reseñas de Steam en total (positivas y negativas), para «Más populares». */
    val resenas: Int? = null,
    /** Ya se consultaron sus datos completos en Steam (géneros, fecha, reseñas); si no, esos filtros no lo cuentan. */
    val datosListos: Boolean = false,
)

/** El juego destacado de arriba («Nuevo en tus fuentes»). */
data class DestacadoDescubrir(
    val etiqueta: String,
    val titulo: String,
    val datos: List<String>,
    /** «Desde $ 699 MXN · Fanatical»; null si no se vende. */
    val precio: String?,
    val degradado: List<Pair<Float, Color>>,
    val fondo: String? = null,
    /** Cuántos destacados hay (puntos de arriba a la derecha) y cuál se ve. */
    val total: Int = 5,
    val actual: Int = 0,
    val id: String? = null,
)

/**
 * Orden de Descubrir. Solo están los que se pueden calcular de verdad:
 * - Recién agregados: la fecha de subida que trae cada fuente (si ninguna fuente la trae, la opción no se ofrece).
 * - Recién estrenados, Más populares y Precio: salen de Steam (fecha de lanzamiento, reseñas y precio), que solo se
 *   consulta de los juegos que se van viendo; los que aún no tienen datos van al final.
 * - A–Z: el nombre.
 */
enum class OrdenDescubrir(val titulo: String, val usaSteam: Boolean) {
    RecienAgregados("Recién agregados a las fuentes", false),
    RecienEstrenados("Recién estrenados", true),
    MasPopulares("Más populares", true),
    Precio("Precio: de menor a mayor", true),
    NombreAZ("Nombre A–Z", false),
}

/** Cuántas columnas y filas trae cada página de Descubrir (70 juegos). */
const val ColumnasDescubrir = 7
const val FilasPorPagina = 10
const val JuegosPorPagina = ColumnasDescubrir * FilasPorPagina

/** Lo que se elige en Descubrir mientras AIO está abierto. */
class EstadoDescubrir {
    var busqueda by mutableStateOf("")
    var orden by mutableStateOf(OrdenDescubrir.RecienAgregados)
    var panelFiltros by mutableStateOf(false)
    /** El menú plano de orden está abierto. */
    var menuOrden by mutableStateOf(false)
    var destacado by mutableIntStateOf(0)
    /** Cuántas páginas de 70 juegos se ven (crece al acercarse al final; vuelve a 1 al cambiar búsqueda, filtros u orden). */
    var paginas by mutableIntStateOf(1)
    /** Un juego al que hay que llevar la vista y el enfoque (el de la ficha que se acaba de cerrar o de pasar con LB/RB). */
    var enfocarId by mutableStateOf<String?>(null)

    /** Fuentes elegidas por nombre (vacío: todas). */
    var fuentes by mutableStateOf(emptySet<String>())
    var tipos by mutableStateOf(emptySet<TipoJuego>())
    var generos by mutableStateOf(emptySet<GeneroJuego>())
    var pesos by mutableStateOf(emptySet<PesoJuego>())
    var calificaciones by mutableStateOf(emptySet<CalificacionDescubrir>())
    var lanzamientos by mutableStateOf(emptySet<LanzamientoJuego>())
    var precios by mutableStateOf(emptySet<PrecioJuego>())

    /** El desplazamiento del catálogo. */
    val desplazamiento = ScrollState(0)

    /** El orden que de verdad se usa: «Recién agregados» sin fechas en las fuentes pasa a A–Z. */
    fun ordenEfectivo(todas: List<TarjetaDescubrir>): OrdenDescubrir =
        if (orden == OrdenDescubrir.RecienAgregados && todas.none { it.agregado > 0 }) OrdenDescubrir.NombreAZ else orden

    /** Los órdenes que se ofrecen (sin «Recién agregados» si ninguna fuente trae fecha de subida). */
    fun ordenesOfrecidos(todas: List<TarjetaDescubrir>): List<OrdenDescubrir> =
        OrdenDescubrir.entries.filter { it != OrdenDescubrir.RecienAgregados || todas.any { t -> t.agregado > 0 } }

    /** Mueve el orden (LB / RB) entre los que se ofrecen. */
    fun moverOrden(d: Int, todas: List<TarjetaDescubrir>) {
        val o = ordenesOfrecidos(todas)
        val i = o.indexOf(ordenEfectivo(todas)).coerceAtLeast(0)
        orden = o[(i + d + o.size) % o.size]
    }

    /** Cuántos grupos de filtros tienen algo elegido (la pastilla del botón Filtros). */
    fun cuantosFiltros(): Int = listOf(
        fuentes.isNotEmpty(), tipos.isNotEmpty(), generos.isNotEmpty(), pesos.isNotEmpty(),
        calificaciones.isNotEmpty(), lanzamientos.isNotEmpty(), precios.isNotEmpty(),
    ).count { it }

    fun quitarFiltros() {
        fuentes = emptySet(); tipos = emptySet(); generos = emptySet(); pesos = emptySet()
        calificaciones = emptySet(); lanzamientos = emptySet(); precios = emptySet()
    }

    /** Hay un filtro u orden que necesita datos de Steam (los juegos sin consultar no entran o van al final). */
    fun usaSteam(): Boolean = orden.usaSteam || tipos.isNotEmpty() || generos.isNotEmpty() || calificaciones.isNotEmpty() ||
        lanzamientos.isNotEmpty() || precios.isNotEmpty()

    /** Cambia cuando cambia algo que reinicia las páginas y el desplazamiento (búsqueda, filtros, orden). */
    fun firma(): Int = listOf(busqueda, orden, fuentes, tipos, generos, pesos, calificaciones, lanzamientos, precios).hashCode()

    /** Los juegos que se ven: las primeras [paginas] páginas de [lista]. */
    fun paginados(lista: List<TarjetaDescubrir>): List<TarjetaDescubrir> = lista.take(paginas * JuegosPorPagina)

    /** Hay más juegos que los de las páginas que se ven. */
    fun hayMas(lista: List<TarjetaDescubrir>): Boolean = lista.size > paginas * JuegosPorPagina

    /**
     * Lo que primero hay que consultar en Steam para filtrar u ordenar: los juegos sin datos completos que pasan los
     * filtros que no necesitan Steam (búsqueda, fuente, peso), de los más nuevos a los más viejos, hasta [limite].
     */
    fun candidatasSinDatos(todas: List<TarjetaDescubrir>, limite: Int): List<String> =
        todas.asSequence().filter { !it.datosListos && pasaFiltrosDeFuente(it) }.sortedByDescending { it.agregado }.take(limite).map { it.id }.toList()

    private fun pasaFiltrosDeFuente(t: TarjetaDescubrir): Boolean {
        val q = sinAcentos(busqueda.trim())
        return (q.isEmpty() || sinAcentos(t.nombre).contains(q)) &&
            (fuentes.isEmpty() || t.fuentes.any { it.nombre in fuentes }) &&
            (pesos.isEmpty() || t.pesoGb?.let { g -> pesos.any { g > it.desde && g <= it.hasta } } == true)
    }

    /** Lo que se ve con la búsqueda, los filtros y el orden. Dentro de un grupo basta uno; entre grupos, todos. */
    fun aplicar(todas: List<TarjetaDescubrir>, hoy: LocalDate = LocalDate.now()): List<TarjetaDescubrir> {
        val filtradas = todas.filter { t ->
            pasaFiltrosDeFuente(t) &&
                (tipos.isEmpty() || t.tipos.any { it in tipos }) &&
                (generos.isEmpty() || t.generos.any { it in generos }) &&
                (calificaciones.isEmpty() || calificaciones.any { c ->
                    when (c) {
                        CalificacionDescubrir.Steam90 -> (t.steam ?: -1) >= 90
                        CalificacionDescubrir.Steam80 -> (t.steam ?: -1) >= 80
                        CalificacionDescubrir.Steam70 -> (t.steam ?: -1) >= 70
                    }
                }) &&
                (lanzamientos.isEmpty() || t.lanzamiento?.let { f -> lanzamientos.any { it.incluye(f, hoy) } } == true) &&
                (precios.isEmpty() || precios.any { it.incluye(t) })
        }
        val porNombre = Comparator<TarjetaDescubrir> { a, b -> Cotejo.compare(a.nombre, b.nombre) }
        return when (ordenEfectivo(todas)) {
            OrdenDescubrir.NombreAZ -> filtradas.sortedWith(porNombre)
            OrdenDescubrir.RecienAgregados -> filtradas.sortedWith(compareByDescending<TarjetaDescubrir> { it.agregado }.then(porNombre))
            OrdenDescubrir.RecienEstrenados -> filtradas.sortedWith(
                compareByDescending<TarjetaDescubrir> { it.lanzamiento?.takeIf { f -> !f.isAfter(hoy) }?.toEpochDay() ?: Long.MIN_VALUE }.then(porNombre),
            )
            OrdenDescubrir.MasPopulares -> filtradas.sortedWith(compareByDescending<TarjetaDescubrir> { it.resenas ?: -1 }.then(porNombre))
            OrdenDescubrir.Precio -> filtradas.sortedWith(compareBy<TarjetaDescubrir> { it.precioMxn ?: Double.MAX_VALUE }.then(porNombre))
        }
    }
}

private val Cotejo: Collator = Collator.getInstance(Locale.forLanguageTag("es-MX")).apply { strength = Collator.PRIMARY }

/** Minúsculas, sin acentos y con el apóstrofo recto (para buscar «assassin's» y «Assassin’s» igual). */
internal fun sinAcentos(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace('’', '\'')

/** «9 870»: miles separados con espacio, como en la ilustración. */
fun numeroConEspacios(n: Int): String = "%,d".format(Locale.US, n).replace(',', ' ')
