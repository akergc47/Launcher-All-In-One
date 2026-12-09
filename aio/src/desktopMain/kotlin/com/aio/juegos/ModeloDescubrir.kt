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

/** «Calificación»: reseñas positivas de Steam (%) u OpenCritic. */
enum class CalificacionDescubrir(val titulo: String) {
    Steam90("Steam ≥ 90 %"), Steam80("≥ 80 %"), Steam70("≥ 70 %"), OpenCritic85("OpenCritic ≥ 85"),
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

/** Sagas que se ofrecen para elegir con un toque (se puede escribir otra). */
val SagasSugeridas = listOf("Resident Evil", "Assassin’s Creed", "Final Fantasy", "Forza", "Need for Speed", "Souls")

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
    val openCritic: Int? = null,
    val lanzamiento: LocalDate? = null,
    val precioMxn: Double? = null,
    val enOferta: Boolean = false,
    /** Cuándo apareció en tus fuentes (milisegundos), para «Más recientes». */
    val agregado: Long = 0,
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

/** Orden de Descubrir (LT/RT lo cambian; también el panel). */
enum class OrdenDescubrir(val titulo: String) {
    NombreAZ("Nombre A–Z"), NombreZA("Nombre Z–A"), Recientes("Más recientes"), PesoMenor("Peso: menor"),
    PesoMayor("Peso: mayor"), MejorValorados("Mejor valorados"), PrecioBajo("Precio más bajo"), MasFuentes("Más fuentes"),
}

/** Lo que se elige en Descubrir mientras AIO está abierto. */
class EstadoDescubrir {
    var busqueda by mutableStateOf("")
    var orden by mutableStateOf(OrdenDescubrir.NombreAZ)
    var tamano by mutableStateOf(TamanoPortadas.Mediana)
    var panelFiltros by mutableStateOf(false)
    var destacado by mutableIntStateOf(0)

    /** Fuentes elegidas por nombre (vacío: todas). */
    var fuentes by mutableStateOf(emptySet<String>())
    /** Juegos que solo se venden en tiendas (no están en ninguna de tus fuentes). */
    var soloTiendas by mutableStateOf(false)
    var tipos by mutableStateOf(emptySet<TipoJuego>())
    var generos by mutableStateOf(emptySet<GeneroJuego>())
    var pesos by mutableStateOf(emptySet<PesoJuego>())
    var calificaciones by mutableStateOf(emptySet<CalificacionDescubrir>())
    var lanzamientos by mutableStateOf(emptySet<LanzamientoJuego>())
    var precios by mutableStateOf(emptySet<PrecioJuego>())
    var sagas by mutableStateOf(emptySet<String>())
    var sagaEscrita by mutableStateOf("")

    /** El desplazamiento del catálogo (lo comparte la copia que se ve desenfocada detrás del panel). */
    val desplazamiento = ScrollState(0)

    fun moverOrden(d: Int) {
        val o = OrdenDescubrir.entries
        orden = o[(orden.ordinal + d + o.size) % o.size]
    }

    /** Cuántos grupos del panel tienen algo elegido (la pastilla del botón Filtros). */
    fun cuantosFiltros(): Int = listOf(
        fuentes.isNotEmpty() || soloTiendas, tipos.isNotEmpty(), generos.isNotEmpty(), pesos.isNotEmpty(),
        calificaciones.isNotEmpty(), lanzamientos.isNotEmpty(), precios.isNotEmpty(), sagas.isNotEmpty() || sagaEscrita.isNotBlank(),
    ).count { it }

    fun quitarFiltros() {
        fuentes = emptySet(); soloTiendas = false; tipos = emptySet(); generos = emptySet(); pesos = emptySet()
        calificaciones = emptySet(); lanzamientos = emptySet(); precios = emptySet(); sagas = emptySet(); sagaEscrita = ""
    }

    /** Lo que se ve con la búsqueda, los filtros y el orden. Dentro de un grupo basta uno; entre grupos, todos. */
    fun aplicar(todas: List<TarjetaDescubrir>, hoy: LocalDate = LocalDate.now()): List<TarjetaDescubrir> {
        val q = sinAcentos(busqueda.trim())
        val buscadas = (sagas + listOfNotNull(sagaEscrita.trim().takeIf { it.isNotEmpty() })).map { sinAcentos(it) }
        val filtradas = todas.filter { t ->
            val nombre = sinAcentos(t.nombre)
            (q.isEmpty() || nombre.contains(q)) &&
                (fuentes.isEmpty() && !soloTiendas || t.fuentes.any { it.nombre in fuentes } || soloTiendas && t.fuentes.isEmpty() && t.precioMxn != null) &&
                (tipos.isEmpty() || t.tipos.any { it in tipos }) &&
                (generos.isEmpty() || t.generos.any { it in generos }) &&
                (pesos.isEmpty() || t.pesoGb?.let { g -> pesos.any { g > it.desde && g <= it.hasta } } == true) &&
                (calificaciones.isEmpty() || calificaciones.any { c ->
                    when (c) {
                        CalificacionDescubrir.Steam90 -> (t.steam ?: -1) >= 90
                        CalificacionDescubrir.Steam80 -> (t.steam ?: -1) >= 80
                        CalificacionDescubrir.Steam70 -> (t.steam ?: -1) >= 70
                        CalificacionDescubrir.OpenCritic85 -> (t.openCritic ?: -1) >= 85
                    }
                }) &&
                (lanzamientos.isEmpty() || t.lanzamiento?.let { f -> lanzamientos.any { it.incluye(f, hoy) } } == true) &&
                (precios.isEmpty() || precios.any { it.incluye(t) }) &&
                (buscadas.isEmpty() || buscadas.any { nombre.contains(it) })
        }
        val porNombre = Comparator<TarjetaDescubrir> { a, b -> Cotejo.compare(a.nombre, b.nombre) }
        val ultimos = Double.MAX_VALUE
        return when (orden) {
            OrdenDescubrir.NombreAZ -> filtradas.sortedWith(porNombre)
            OrdenDescubrir.NombreZA -> filtradas.sortedWith(porNombre.reversed())
            OrdenDescubrir.Recientes -> filtradas.sortedWith(compareByDescending<TarjetaDescubrir> { it.agregado }.then(porNombre))
            OrdenDescubrir.PesoMenor -> filtradas.sortedWith(compareBy<TarjetaDescubrir> { it.pesoGb ?: ultimos }.then(porNombre))
            OrdenDescubrir.PesoMayor -> filtradas.sortedWith(compareByDescending<TarjetaDescubrir> { it.pesoGb ?: -1.0 }.then(porNombre))
            OrdenDescubrir.MejorValorados -> filtradas.sortedWith(
                compareByDescending<TarjetaDescubrir> { it.steam ?: -1 }.thenByDescending { it.openCritic ?: -1 }.then(porNombre),
            )
            OrdenDescubrir.PrecioBajo -> filtradas.sortedWith(compareBy<TarjetaDescubrir> { it.precioMxn ?: ultimos }.then(porNombre))
            OrdenDescubrir.MasFuentes -> filtradas.sortedWith(compareByDescending<TarjetaDescubrir> { it.fuentes.size }.then(porNombre))
        }
    }
}

private val Cotejo: Collator = Collator.getInstance(Locale.forLanguageTag("es-MX")).apply { strength = Collator.PRIMARY }

/** Minúsculas, sin acentos y con el apóstrofo recto (para buscar «assassin's» y «Assassin’s» igual). */
internal fun sinAcentos(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace('’', '\'')

/** «9 870»: miles separados con espacio, como en la ilustración. */
fun numeroConEspacios(n: Int): String = "%,d".format(Locale.US, n).replace(',', ' ')
