package com.aio.salvapantallas

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.app.AjustesGenerales
import com.aio.cine.EstadoBiblioteca
import com.aio.cine.SeguirViendoCine
import com.aio.cine.TituloCine
import com.aio.cine.VistaBibliotecaCine
import com.aio.cine.VistaInicioCine
import com.aio.cine.calendario.Estreno
import com.aio.cine.calendario.TextosEstreno
import com.aio.cine.calendario.TipoEstreno
import com.aio.cine.calendario.avisosDeEstreno
import com.aio.cine.calendario.diaEnMexico
import com.aio.musica.CancionMusica
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.random.Random

/*
 * Qué muestra el salvapantallas y en qué orden. Nada de esto dibuja ni usa internet: todo sale de lo que AIO ya tiene cargado, y lo que
 * falta no se inventa (una categoría sin nada se salta; sin ninguna, se ve un fondo de AIO con la hora).
 */

/** Lo que se puede mostrar u ocultar en Configuración › Pantalla y sonido › Salvapantallas. */
enum class CategoriaSalva(val titulo: String) { Peliculas("Películas"), Series("Series"), Videojuegos("Juegos"), Musica("Música") }

/** Algo con su arte a pantalla completa: una película, una serie o un juego. [antetitulo]: por qué está aquí («SEGUIR VIENDO», «DE TU LISTA», «PODRÍA INTERESARTE»). */
data class PeliculaSalva(val clave: String, val titulo: String, val antetitulo: String, val detalle: String, val fondo: String?, val poster: String?) {
    /** La más grande que hay. */
    val imagen: String? get() = fondo ?: poster
}

/** El episodio que sigue: por estrenarse ([estreno]) o por ver ([seguir]). */
data class SerieSalva(val titulo: String, val episodio: String?, val imagen: String?, val estreno: Estreno? = null, val seguir: SeguirViendoCine? = null)

/** Un juego con sus [capturas] (16:9) y su [arte] a lo ancho o, si no hay, su portada. */
data class JuegoSalva(val id: String, val nombre: String, val capturas: List<String>, val arte: String? = null, val antetitulo: String = "DE TU BIBLIOTECA", val detalle: String = "")

/** Una canción con su carátula. */
data class CancionSalva(val clave: String, val titulo: String, val artista: String, val detalle: String, val antetitulo: String, val portada: String?)

/** Lo que se dibuja. Los nombres son los de los diseños que eligió el usuario. */
sealed interface EscenaSalva {
    /** «Película 1»: pantalla completa con zoom lento. También para una serie de tu lista o un juego sin capturas. */
    data class Pelicula1(val pelicula: PeliculaSalva) : EscenaSalva
    /** «Película 2»: muro de carteles en diagonal. */
    data class Pelicula2(val carteles: List<String>) : EscenaSalva
    /** «Serie 1»: próximo episodio. */
    data class ProximoEpisodio(val serie: SerieSalva) : EscenaSalva
    /** «Videojuegos 3»: capturas con profundidad. */
    data class Videojuegos(val juego: JuegoSalva) : EscenaSalva
    /** La carátula grande sobre sus colores. */
    data class Cancion(val cancion: CancionSalva) : EscenaSalva
    /** Sin datos: el fondo de AIO con su logo y la hora. */
    data object Neutra : EscenaSalva
}

/** Lo que hay para mostrar. [seriesDeLista]: las que sigues sin un episodio pendiente que anunciar. */
data class DatosSalva(
    val peliculas: List<PeliculaSalva> = emptyList(), val series: List<SerieSalva> = emptyList(), val seriesDeLista: List<PeliculaSalva> = emptyList(),
    val juegos: List<JuegoSalva> = emptyList(), val canciones: List<CancionSalva> = emptyList(),
)

/** Una de las cosas que se turnan. [clave]: para no repetirla. */
data class ElementoSalva(val clave: String, val categoria: CategoriaSalva, val escena: EscenaSalva)

object ReglasSalva {
    /** Cuántos carteles distintos lleva el muro y con cuántos vale la pena. */
    const val CartelesDelMuro = 24
    const val CartelesMinimos = 4
    /** Con menos capturas, un juego va con su arte a pantalla completa. */
    const val CapturasMinimas = 3
    /** Cuántas cosas de cada categoría entran, a lo más, en una vuelta: así una biblioteca de cientos de juegos no tapa lo demás. */
    const val PorVuelta = 12

    /** Todo lo que se puede mostrar de las categorías [encendidas]; lo que no tiene ninguna imagen no entra. */
    fun elementos(d: DatosSalva, encendidas: Set<CategoriaSalva>): List<ElementoSalva> = buildList {
        fun poner(c: CategoriaSalva, clave: String, e: EscenaSalva) { add(ElementoSalva("${c.name}:$clave", c, e)) }
        d.peliculas.filter { it.imagen != null }.forEach { poner(CategoriaSalva.Peliculas, it.clave, EscenaSalva.Pelicula1(it)) }
        d.peliculas.mapNotNull { it.poster }.distinct().take(CartelesDelMuro).takeIf { it.size >= CartelesMinimos }?.let { poner(CategoriaSalva.Peliculas, "muro", EscenaSalva.Pelicula2(it)) }
        d.series.filter { it.imagen != null }.forEach { poner(CategoriaSalva.Series, "episodio:${it.titulo}", EscenaSalva.ProximoEpisodio(it)) }
        d.seriesDeLista.filter { it.imagen != null }.forEach { poner(CategoriaSalva.Series, it.clave, EscenaSalva.Pelicula1(it)) }
        d.juegos.forEach { j ->
            if (j.capturas.size >= CapturasMinimas) poner(CategoriaSalva.Videojuegos, j.id, EscenaSalva.Videojuegos(j))
            else (j.arte ?: j.capturas.firstOrNull())?.let { poner(CategoriaSalva.Videojuegos, j.id, EscenaSalva.Pelicula1(PeliculaSalva(j.id, j.nombre, j.antetitulo, j.detalle, it, null))) }
        }
        d.canciones.filter { it.portada != null }.forEach { poner(CategoriaSalva.Musica, it.clave, EscenaSalva.Cancion(it)) }
    }.filter { it.categoria in encendidas }.distinctBy { it.clave }

    /**
     * Una vuelta barajada: nada se repite y, mientras quede de otra, no van dos seguidas de la misma categoría. [antes]: lo último que se
     * vio, para no empezar con eso.
     */
    fun vuelta(elementos: List<ElementoSalva>, azar: Random, antes: ElementoSalva? = null): List<ElementoSalva> {
        val montones = elementos.groupBy { it.categoria }.mapValues { (_, l) -> l.shuffled(azar).take(PorVuelta).toMutableList() }
        val salida = mutableListOf<ElementoSalva>()
        var ultimo = antes
        while (true) {
            val quedan = montones.values.filter { it.isNotEmpty() }
            if (quedan.isEmpty()) return salida
            val otras = quedan.filter { it.first().categoria != ultimo?.categoria }.ifEmpty { quedan }
            // al azar, con más suerte la que más tiene; y si a una le quedan más que a todas las demás juntas, esa: así no terminan todas seguidas
            val urge = otras.firstOrNull { it.size > quedan.sumOf { q -> q.size } - it.size }
            val m = urge ?: azar.nextInt(otras.sumOf { it.size }).let { n -> var k = n; otras.first { q -> (k < q.size).also { k -= q.size } } }
            val i = if (salida.isEmpty() && m.size > 1 && m.first().clave == antes?.clave) 1 else 0
            ultimo = m.removeAt(i).also { salida += it }
        }
    }
}

/** Los [elementos] barajados, uno tras otro y sin fin: al terminar una vuelta se baraja otra. */
class BarajaSalva(private val elementos: List<ElementoSalva>, private val azar: Random = Random.Default) {
    private val quedan = ArrayDeque<ElementoSalva>()
    private var ultimo: ElementoSalva? = null
    val cuantos: Int get() = elementos.size

    fun siguiente(): ElementoSalva? {
        if (quedan.isEmpty()) quedan += ReglasSalva.vuelta(elementos, azar, ultimo)
        return quedan.removeFirstOrNull()?.also { ultimo = it }
    }
}

/**
 * Va pasando los de [baraja]: mientras se ve uno solo se prepara el que sigue, y el de antes se suelta en cuanto termina el cambio. Lo que
 * no se puede cargar se salta.
 */
class TurnosSalva(private val baraja: BarajaSalva) {
    /** Lo que se ve; null: todavía nada listo (se ve el fondo neutro). */
    var actual by mutableStateOf<ElementoSalva?>(null)
        private set

    private suspend fun listo(cargar: suspend (ElementoSalva) -> Boolean): ElementoSalva? {
        repeat(baraja.cuantos) { val e = baraja.siguiente() ?: return null; if (cargar(e)) return e }
        return null
    }

    /**
     * Corre hasta que se cancela. [cadaMs]: lo que se ve cada uno; [esperar]: a que el salvapantallas esté a la vista; [cargar]: prepara sus
     * imágenes (false: no se pudo); [conservar]: suelta las imágenes de todos los demás.
     */
    suspend fun correr(cadaMs: Long, esperar: suspend () -> Unit, cargar: suspend (ElementoSalva) -> Boolean, conservar: (ElementoSalva) -> Unit) {
        actual = listo(cargar) ?: return
        esperar()
        // con uno solo no hay a qué cambiar
        if (baraja.cuantos < 2) return
        while (true) {
            coroutineScope {
                val proximo = async {
                    delay(CambioMs + 200)
                    actual?.let(conservar)
                    listo(cargar)
                }
                delay(cadaMs)
                proximo.await()?.let { actual = it }
            }
        }
    }

    companion object {
        /** Lo que tarda uno en dar paso al otro. */
        const val CambioMs = 1_400L
    }
}

/** Lo que impide que se active. Cada cosa tiene su nombre para que se lea (y se pruebe) por qué. */
data class ImpedimentosSalva(
    /** Suena tu música, o estás en Música (ahí la pantalla ya es de lo que escuchas). */
    val musicaSonando: Boolean = false,
    val enMusica: Boolean = false,
    /** Hay una película o serie abierta (a pantalla completa o en la ventanita) o un tráiler. */
    val video: Boolean = false,
    val juegoAbierto: Boolean = false,
    val mini: Boolean = false,
    /** Un diálogo, un panel, el teclado en pantalla, una guía, Conexiones rápidas, el asistente… */
    val ventanaEncima: Boolean = false,
    val losslessActivo: Boolean = false,
    /** AIO está detrás de otra ventana. */
    val detras: Boolean = false,
) {
    val alguno: Boolean get() = musicaSonando || enMusica || video || juegoAbierto || mini || ventanaEncima || losslessActivo || detras
}

/** Las categorías encendidas en Configuración. */
val AjustesGenerales.categoriasSalva: Set<CategoriaSalva>
    get() = buildSet {
        if (salvaPeliculas) add(CategoriaSalva.Peliculas)
        if (salvaSeries) add(CategoriaSalva.Series)
        if (salvaJuegos) add(CategoriaSalva.Videojuegos)
        if (salvaMusica) add(CategoriaSalva.Musica)
    }

/** Enciende o apaga [c]. Si con eso no queda ninguna, se encienden todas y devuelve true (para avisarlo). */
fun AjustesGenerales.ponerCategoriaSalva(c: CategoriaSalva, si: Boolean): Boolean {
    fun poner(x: CategoriaSalva, v: Boolean) = when (x) {
        CategoriaSalva.Peliculas -> salvaPeliculas = v
        CategoriaSalva.Series -> salvaSeries = v
        CategoriaSalva.Videojuegos -> salvaJuegos = v
        CategoriaSalva.Musica -> salvaMusica = v
    }
    poner(c, si)
    if (categoriasSalva.isNotEmpty()) return false
    CategoriaSalva.entries.forEach { poner(it, true) }
    return true
}

// ───────────── De lo que ya sabe Cine ─────────────

/** Cuánto de lo que podría interesarte se agrega, a lo más, a lo tuyo. */
private const val DeInteres = 10

/** Las películas que tienes a medias y las de tu lista (sin las que ya terminaste o dejaste). Con [interes], también algunas populares de tus catálogos. */
fun peliculasDe(inicio: VistaInicioCine?, biblioteca: VistaBibliotecaCine?, interes: Boolean = false, azar: Random = Random.Default): List<PeliculaSalva> =
    deCine(inicio, biblioteca, interes, azar) { it.tipo == "movie" }

/** Las series de tu lista, igual que [peliculasDe]; las que tienen un episodio que anunciar salen aparte ([seriesDe]). */
fun seriesDeLista(inicio: VistaInicioCine?, biblioteca: VistaBibliotecaCine?, interes: Boolean = false, azar: Random = Random.Default): List<PeliculaSalva> =
    deCine(inicio?.copy(seguirViendo = emptyList()), biblioteca, interes, azar) { it.esSerie }

private fun deCine(inicio: VistaInicioCine?, biblioteca: VistaBibliotecaCine?, interes: Boolean, azar: Random, es: (TituloCine) -> Boolean): List<PeliculaSalva> {
    val lista = biblioteca?.titulos.orEmpty().filter { es(it) && biblioteca?.estados?.get(it.clave).let { e -> e != EstadoBiblioteca.Abandonado && e != EstadoBiblioteca.Completado } }
    val catalogos = inicio?.filas.orEmpty().flatMap { it.titulos }.filter(es)
    // «Seguir viendo» solo trae el nombre y las imágenes: lo demás, de donde ya se sepa
    val conocidos = (lista + catalogos).groupBy { it.clave }
    fun de(t: TituloCine, antetitulo: String, resto: String? = null): PeliculaSalva {
        val otros = listOf(t) + conocidos[t.clave].orEmpty()
        fun <T : Any> dato(f: (TituloCine) -> T?): T? = otros.firstNotNullOfOrNull(f)
        val detalle = dato { it.generos.takeIf { g -> g.isNotEmpty() } }.orEmpty().take(2) + listOfNotNull(dato { it.anio }, dato { it.duracion }, resto)
        return PeliculaSalva(t.clave, t.nombre, antetitulo, detalle.joinToString(" · "), dato { it.fondo }, dato { x -> x.poster.takeIf { !x.apaisado } })
    }
    val aMedias = inicio?.seguirViendo.orEmpty().filter { es(it.titulo) }.map { s -> de(s.titulo, "SEGUIR VIENDO", minutosQueFaltan(s)?.let { "Te quedan ${duracion(it)}" }) }
    val mios = (aMedias + lista.map { de(it, "DE TU LISTA") }).distinctBy { it.clave }
    if (!interes) return mios
    val tengo = mios.map { it.clave }.toSet() + biblioteca?.titulos.orEmpty().map { it.clave } + inicio?.vistos.orEmpty()
    return mios + catalogos.filter { it.clave !in tengo }.distinctBy { it.clave }.shuffled(azar).take(DeInteres).map { de(it, "PODRÍA INTERESARTE") }
}

/** Las series que sigues con algo que anunciar: las que estrenan pronto (primero las que avisa el Inicio) y el episodio que te toca de las que estás viendo. */
fun seriesDe(estrenos: List<Estreno>, inicio: VistaInicioCine?, ahora: Instant): List<SerieSalva> {
    fun de(e: Estreno) = SerieSalva(e.nombre, episodio(e.temporada, e.episodio, e.nombreEpisodio) ?: e.clase.titulo, e.fondo ?: e.imagen ?: e.poster, estreno = e)
    val hoy = diaEnMexico(ahora)
    val proximos = avisosDeEstreno(estrenos, ahora).map { it.estreno } + estrenos.filter { it.tipo == TipoEstreno.Serie && it.dia >= hoy }.sortedBy { it.dia }.take(6)
    val tocan = inicio?.seguirViendo.orEmpty().filter { it.titulo.esSerie }.map { s ->
        SerieSalva(s.titulo.nombre, episodio(s.temporada, s.episodio, s.tituloEpisodio), s.titulo.fondo ?: s.imagen ?: s.titulo.poster, seguir = s)
    }
    return (proximos.map(::de) + tocan).distinctBy { it.titulo }
}

// ───────────── De lo que ya sabe Música ─────────────

/** Las que te gustan y las que escuchaste, sin repetir; [parecidas]: las que podrían interesarte. */
fun cancionesDe(gustadas: List<CancionMusica>, escuchadas: List<CancionMusica>, parecidas: List<CancionMusica>): List<CancionSalva> {
    fun de(c: CancionMusica, antetitulo: String) = CancionSalva(c.id, c.titulo, c.artista, listOfNotNull(c.album, c.anio).joinToString(" · "), antetitulo, c.portada)
    return (gustadas.map { de(it, "TE GUSTA") } + escuchadas.map { de(it, "LO QUE HAS ESCUCHADO") } + parecidas.take(DeInteres).map { de(it, "PARECIDA A LO QUE TE GUSTA") }).distinctBy { it.clave }
}

private val TamanoGoogle = Regex("""=w\d+-h\d+""")
private val TamanoApple = Regex("""/\d+x\d+(bb)?(?=[^/]*$)""")
private val TamanoDeezer = Regex("""/\d+x\d+-""")

/** La misma carátula en grande: YouTube Music, Apple Music y Deezer la dan en el tamaño que se pida. null: no se sabe pedirla más grande. */
internal fun caratulaGrande(url: String, lado: Int = 1000): String? = when {
    "googleusercontent.com" in url || "ggpht.com" in url -> url.replace(TamanoGoogle, "=w$lado-h$lado")
    "mzstatic.com" in url -> url.replace(TamanoApple) { "/${lado}x$lado${it.groupValues[1]}" }
    "dzcdn.net" in url -> url.replace(TamanoDeezer, "/${lado}x$lado-")
    else -> url
}.takeIf { it != url }

private fun episodio(t: Int?, e: Int?, nombre: String?): String? =
    if (t == null || e == null) nombre?.let { "«$it»" } else "T$t · E$e" + (nombre?.takeIf { it.isNotBlank() }?.let { " — «$it»" } ?: "")

private fun minutosQueFaltan(s: SeguirViendoCine): Long? = ((s.duracionMs - s.posicionMs) / 60_000L).takeIf { s.duracionMs > 0 && s.posicionMs > 0 && it > 0 }

/** «2 h 14 min», «48 min». */
internal fun duracion(min: Long): String = if (min >= 60) "${min / 60} h" + (if (min % 60 > 0) " ${min % 60} min" else "") else "$min min"

/** Lo del recuadro de «Próximo episodio»: lo grande en verde y sus dos líneas. */
data class CuentaSerie(val antetitulo: String, val grande: String, val linea1: String, val linea2: String)

private val DiaCorto = DateTimeFormatter.ofPattern("EEEE d", Locale("es", "MX"))

/** Cuánto falta, con lo que de verdad se sabe: si nadie da la hora del estreno, no se cuenta en horas. */
fun cuentaDe(s: SerieSalva, ahora: Instant, en24: Boolean): CuentaSerie {
    s.estreno?.let { e ->
        val cuando = "${e.dia.format(DiaCorto)}, ${TextosEstreno.hora(e.hora, en24)}"
        val hoy: LocalDate = diaEnMexico(ahora)
        val dias = ChronoUnit.DAYS.between(hoy, e.dia)
        val min = e.hora?.let { Duration.between(ahora, it).toMinutes() }
        return when {
            min != null && min < 0 || dias < 0 -> CuentaSerie("SIGUIENTE EPISODIO", "Ya salió", "se estrenó", cuando)
            min != null -> CuentaSerie("SIGUIENTE EPISODIO", if (min >= 1440) "${min / 1440} d ${min % 1440 / 60} h" else if (min >= 60) "${min / 60} h ${min % 60} m" else "${maxOf(1, min)} m", "para que salga", cuando)
            dias == 0L -> CuentaSerie("SIGUIENTE EPISODIO", "Hoy", "se estrena", cuando)
            dias == 1L -> CuentaSerie("SIGUIENTE EPISODIO", "Mañana", "se estrena", cuando)
            else -> CuentaSerie("SIGUIENTE EPISODIO", "$dias días", "para que salga", cuando)
        }
    }
    val v = s.seguir ?: return CuentaSerie("SIGUIENTE EPISODIO", "Pronto", "", "")
    if (v.sinEstrenar) return CuentaSerie("SIGUIENTE EPISODIO", "Pronto", "todavía no", "se estrena")
    val falta = minutosQueFaltan(v) ?: return CuentaSerie("SIGUIENTE EPISODIO", "Te toca", "es el que sigue", "en Cine")
    return CuentaSerie("SEGUIR VIENDO", duracion(falta).replace(" min", " m"), "para terminar", "este episodio")
}

/** «miércoles 23 de diciembre». */
internal fun fechaLarga(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale("es", "MX")))
