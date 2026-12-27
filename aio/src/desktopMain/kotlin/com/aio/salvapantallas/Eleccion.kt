package com.aio.salvapantallas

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
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/*
 * Qué salvapantallas toca y con qué. Nada de esto dibuja ni usa internet: todo sale de lo que AIO ya tiene cargado, y lo que falta
 * no se inventa (sin datos se ve un fondo de AIO con la hora).
 */

/** Las categorías que se pueden apagar en Configuración › Pantalla y sonido › Salvapantallas. */
enum class CategoriaSalva { Peliculas, Series, Videojuegos }

/** En qué parte de AIO se dejó de usar. */
enum class LugarSalva { Cine, Juegos, Otro }

/** Una película. [antetitulo]: por qué está aquí («SEGUIR VIENDO», «DE TU LISTA», «POPULAR»). */
data class PeliculaSalva(val clave: String, val titulo: String, val antetitulo: String, val detalle: String, val fondo: String?, val poster: String?)

/** El episodio que sigue: por estrenarse ([estreno]) o por ver ([seguir]). */
data class SerieSalva(val titulo: String, val episodio: String?, val imagen: String?, val estreno: Estreno? = null, val seguir: SeguirViendoCine? = null)

/** Un juego de la biblioteca con sus imágenes a lo ancho (capturas y su fondo). */
data class JuegoSalva(val id: String, val nombre: String, val imagenes: List<String>)

/** Lo que se muestra. Los nombres son los de los diseños que eligió el usuario. */
sealed interface EscenaSalva {
    /** «Película 1»: pantalla completa con zoom lento. */
    data class Pelicula1(val peliculas: List<PeliculaSalva>) : EscenaSalva
    /** «Película 2»: muro de carteles en diagonal. */
    data class Pelicula2(val carteles: List<String>) : EscenaSalva
    /** «Serie 1»: próximo episodio. */
    data class ProximoEpisodio(val serie: SerieSalva) : EscenaSalva
    /** «Videojuegos 3»: capturas con profundidad. */
    data class Videojuegos(val juegos: List<JuegoSalva>) : EscenaSalva
    /** Sin datos: el fondo de AIO con su logo y la hora. */
    data object Neutra : EscenaSalva
}

/** Lo que hay para mostrar. */
data class DatosSalva(val peliculas: List<PeliculaSalva> = emptyList(), val serie: SerieSalva? = null, val juegos: List<JuegoSalva> = emptyList())

object ReglasSalva {
    /** Cuántas películas se turnan en «Película 1», cuántos carteles distintos lleva el muro y con cuántos vale la pena. */
    const val PeliculasEnTurno = 5
    const val CartelesDelMuro = 24
    const val CartelesMinimos = 4
    const val JuegosEnTurno = 8

    /**
     * Las categorías en el orden en que se intentan:
     * - en Cine, películas; si lo último que abriste ahí fue una serie, la serie y, si no sigues ninguna, películas;
     * - en Juegos, videojuegos;
     * - en Inicio, Configuración y lo demás, videojuegos y, sin biblioteca, películas.
     * Las apagadas se saltan. Si con eso no queda ninguna, entran las que sí están encendidas.
     */
    fun orden(lugar: LugarSalva, fueSerie: Boolean, encendidas: Set<CategoriaSalva>): List<CategoriaSalva> {
        val deAqui = when (lugar) {
            LugarSalva.Cine -> if (fueSerie) listOf(CategoriaSalva.Series, CategoriaSalva.Peliculas) else listOf(CategoriaSalva.Peliculas)
            LugarSalva.Juegos -> listOf(CategoriaSalva.Videojuegos)
            LugarSalva.Otro -> listOf(CategoriaSalva.Videojuegos, CategoriaSalva.Peliculas)
        }.filter { it in encendidas }
        return deAqui.ifEmpty { listOf(CategoriaSalva.Series, CategoriaSalva.Peliculas, CategoriaSalva.Videojuegos).filter { it in encendidas } }
    }

    /** La escena de [c]; null: no hay con qué. [ultimaPelicula]: el diseño (1 o 2) que salió la vez pasada; ahora toca el otro. */
    fun escena(c: CategoriaSalva, d: DatosSalva, ultimaPelicula: Int): EscenaSalva? = when (c) {
        CategoriaSalva.Videojuegos -> d.juegos.filter { it.imagenes.isNotEmpty() }.takeIf { it.isNotEmpty() }?.let { EscenaSalva.Videojuegos(it.take(JuegosEnTurno)) }
        CategoriaSalva.Series -> d.serie?.let { EscenaSalva.ProximoEpisodio(it) }
        CategoriaSalva.Peliculas -> {
            val uno = d.peliculas.filter { it.fondo != null }.take(PeliculasEnTurno).takeIf { it.isNotEmpty() }?.let { EscenaSalva.Pelicula1(it) }
            val dos = d.peliculas.mapNotNull { it.poster }.distinct().take(CartelesDelMuro).takeIf { it.size >= CartelesMinimos }?.let { EscenaSalva.Pelicula2(it) }
            if (ultimaPelicula == 1) dos ?: uno else uno ?: dos
        }
    }

    /** La primera de [orden] que tenga con qué; si ninguna, la neutra. */
    fun elegir(orden: List<CategoriaSalva>, d: DatosSalva, ultimaPelicula: Int): EscenaSalva =
        orden.firstNotNullOfOrNull { escena(it, d, ultimaPelicula) } ?: EscenaSalva.Neutra

    /** «Probar ahora»: cada vez, la que sigue de las que tienen con qué (las dos de películas cuentan por separado). */
    fun paraProbar(vez: Int, encendidas: Set<CategoriaSalva>, d: DatosSalva): EscenaSalva {
        val todas = listOfNotNull(
            escena(CategoriaSalva.Peliculas, d, 2).takeIf { CategoriaSalva.Peliculas in encendidas },
            escena(CategoriaSalva.Peliculas, d, 1).takeIf { CategoriaSalva.Peliculas in encendidas },
            escena(CategoriaSalva.Series, d, 0).takeIf { CategoriaSalva.Series in encendidas },
            escena(CategoriaSalva.Videojuegos, d, 0).takeIf { CategoriaSalva.Videojuegos in encendidas },
        ).distinct()
        return if (todas.isEmpty()) EscenaSalva.Neutra else todas[(vez - 1).mod(todas.size)]
    }
}

/** Lo que impide que se active. Cada cosa tiene su nombre para que se lea (y se pruebe) por qué. */
data class ImpedimentosSalva(
    /** Suena tu música, o estás en Música: no hay salvapantallas de música. */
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
    }

// ───────────── De lo que ya sabe Cine ─────────────

/** Tus películas (a medias, de tu lista) y después las populares de tus catálogos, sin repetir. */
fun peliculasDe(inicio: VistaInicioCine?, biblioteca: VistaBibliotecaCine?): List<PeliculaSalva> {
    fun TituloCine.es() = tipo == "movie"
    val lista = biblioteca?.titulos.orEmpty().filter { it.es() && biblioteca?.estados?.get(it.clave) != EstadoBiblioteca.Abandonado }
    val catalogos = inicio?.filas.orEmpty().flatMap { it.titulos }.filter { it.es() }
    // «Seguir viendo» solo trae el nombre y las imágenes: lo demás, de donde ya se sepa
    val conocidos = (lista + catalogos).groupBy { it.clave }
    fun de(t: TituloCine, antetitulo: String, resto: String? = null): PeliculaSalva {
        val otros = listOf(t) + conocidos[t.clave].orEmpty()
        fun <T : Any> dato(f: (TituloCine) -> T?): T? = otros.firstNotNullOfOrNull(f)
        val detalle = dato { it.generos.takeIf { g -> g.isNotEmpty() } }.orEmpty().take(2) + listOfNotNull(dato { it.anio }, dato { it.duracion }, resto)
        return PeliculaSalva(t.clave, t.nombre, antetitulo, detalle.joinToString(" · "), dato { it.fondo }, dato { x -> x.poster.takeIf { !x.apaisado } })
    }
    val aMedias = inicio?.seguirViendo.orEmpty().filter { it.titulo.es() }.map { s -> de(s.titulo, "SEGUIR VIENDO", minutosQueFaltan(s)?.let { "Te quedan ${duracion(it)}" }) }
    return (aMedias + lista.map { de(it, "DE TU LISTA") } + catalogos.map { de(it, "POPULAR") }).distinctBy { it.clave }
}

/**
 * La serie que sigues: primero la que el Inicio de AIO avisa (estrena hoy, mañana o pasado mañana); si no, el episodio que te toca en
 * Cine; y si tampoco, el siguiente estreno de tu calendario.
 */
fun serieDe(estrenos: List<Estreno>, inicio: VistaInicioCine?, ahora: Instant): SerieSalva? {
    fun de(e: Estreno) = SerieSalva(e.nombre, episodio(e.temporada, e.episodio, e.nombreEpisodio) ?: e.clase.titulo, e.fondo ?: e.imagen ?: e.poster, estreno = e)
    avisosDeEstreno(estrenos, ahora).firstOrNull()?.let { return de(it.estreno) }
    inicio?.seguirViendo.orEmpty().firstOrNull { it.titulo.esSerie }?.let { s ->
        return SerieSalva(s.titulo.nombre, episodio(s.temporada, s.episodio, s.tituloEpisodio), s.titulo.fondo ?: s.imagen ?: s.titulo.poster, seguir = s)
    }
    val hoy = diaEnMexico(ahora)
    return estrenos.filter { it.tipo == TipoEstreno.Serie && it.dia >= hoy }.minByOrNull { it.dia }?.let(::de)
}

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
