package com.aio.inicio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.datos.EstiloFiltro
import com.aio.datos.GrupoFiltro
import com.aio.datos.Tienda
import com.aio.juegos.Categoria
import com.aio.juegos.JuegoBiblioteca

/**
 * Dónde está el enfoque del Inicio: en los juegos del carrusel, en la fila de botones del juego enfocado o en la serie que
 * está por estrenarse (abajo a la izquierda, junto a los botones).
 */
enum class ZonaCarrusel { Juegos, Acciones, Aviso }

/** Los botones de debajo del juego enfocado, en su orden (← →). */
enum class AccionCarrusel { Filtro, Jugar, Detalles, Favorito }

/** Cuántas series por estrenarse caben en el Inicio; las demás están en «Ver más» (el Calendario de Cine). */
const val AvisosEnInicio = 2

/** El enfoque en «Ver más». */
const val VerMasAvisos = AvisosEnInicio

/** «Mostrar» del panel de filtros. */
enum class MostrarCarrusel(val titulo: String) { Todos("Todos"), Instalados("Instalados"), Favoritos("Favoritos") }

/** «Horas jugadas» del panel de filtros (en minutos). */
enum class HorasCarrusel(val titulo: String, val desde: Long, val hasta: Long) {
    Menos10("Menos de 10 h", 0, 10 * 60 - 1),
    De10a50("10 a 50 h", 10 * 60, 50 * 60 - 1),
    Mas50("Más de 50 h", 50 * 60, Long.MAX_VALUE),
}

/** «Ordenar por» del panel de filtros. De fábrica, los que jugaste más recientemente primero. */
enum class OrdenCarrusel(val titulo: String) { AZ("A–Z"), ZA("Z–A"), MasJugados("Más jugados"), Recientes("Recientes") }

/** Títulos de los grupos del panel (también son su clave al elegir una opción). */
object GruposCarrusel {
    const val Mostrar = "Mostrar"
    const val Tienda = "Tienda o plataforma"
    const val Genero = "Género"
    const val Horas = "Horas jugadas"
    const val Orden = "Ordenar por"
}

/**
 * El Inicio Carrusel: el enfoque (carrusel o botones), el panel de filtros (escondido hasta que se pulsa el botón de
 * filtro) y los filtros puestos. Se recuerda mientras AIO está abierto.
 */
class EstadoCarrusel(panelAbierto: Boolean = false) {
    var zona by mutableStateOf(ZonaCarrusel.Juegos)
    var accion by mutableStateOf(AccionCarrusel.Jugar)
    var panelAbierto by mutableStateOf(panelAbierto)
    /** En [ZonaCarrusel.Aviso]: cuál serie (0 o 1) o «Ver más» ([VerMasAvisos]). */
    var aviso by androidx.compose.runtime.mutableIntStateOf(0)

    var mostrar by mutableStateOf(MostrarCarrusel.Todos)
    var tiendas by mutableStateOf(emptySet<Tienda>())
    var generos by mutableStateOf(emptySet<Categoria>())
    var horas by mutableStateOf(emptySet<HorasCarrusel>())
    var orden by mutableStateOf(OrdenCarrusel.Recientes)

    /** Hay algún filtro puesto (el orden no cuenta). */
    val hayFiltros: Boolean get() = mostrar != MostrarCarrusel.Todos || tiendas.isNotEmpty() || generos.isNotEmpty() || horas.isNotEmpty()

    fun quitarFiltros() {
        mostrar = MostrarCarrusel.Todos
        tiendas = emptySet(); generos = emptySet(); horas = emptySet()
        orden = OrdenCarrusel.Recientes
    }

    /** Los juegos que se ven en el carrusel, filtrados y en su orden. */
    fun aplicar(juegos: List<JuegoBiblioteca>): List<JuegoBiblioteca> {
        val lista = juegos.filter { j ->
            when (mostrar) {
                MostrarCarrusel.Todos -> true
                MostrarCarrusel.Instalados -> j.instalado
                MostrarCarrusel.Favoritos -> j.favorito
            } &&
                (tiendas.isEmpty() || j.tienda in tiendas) &&
                (generos.isEmpty() || generos.any { it in j.categorias }) &&
                (horas.isEmpty() || horas.any { h -> j.minutos.coerceAtLeast(0) in h.desde..h.hasta })
        }
        val porNombre = compareBy<JuegoBiblioteca, String>(String.CASE_INSENSITIVE_ORDER) { it.nombre }
        return when (orden) {
            OrdenCarrusel.AZ -> lista.sortedWith(porNombre)
            OrdenCarrusel.ZA -> lista.sortedWith(porNombre.reversed())
            OrdenCarrusel.MasJugados -> lista.sortedWith(compareByDescending<JuegoBiblioteca> { it.minutos }.then(porNombre))
            OrdenCarrusel.Recientes -> lista.sortedWith(compareByDescending<JuegoBiblioteca> { it.ultimaVez ?: 0L }.thenByDescending { it.minutos }.then(porNombre))
        }
    }

    /**
     * Los grupos del panel con lo que hay en [juegos]: solo las tiendas y los géneros que tiene tu biblioteca (un grupo
     * sin opciones no sale). No hay «Saga»: AIO no sabe a qué saga pertenece cada juego.
     */
    fun grupos(juegos: List<JuegoBiblioteca>): List<GrupoFiltro> {
        val tiendasHay = Tienda.entries.filter { t -> juegos.any { it.tienda == t } || t in tiendas }
        val generosHay = Categoria.entries.filter { c -> juegos.any { c in it.categorias } || c in generos }
        return listOfNotNull(
            GrupoFiltro(GruposCarrusel.Mostrar, MostrarCarrusel.entries.map { it.titulo }, setOf(mostrar.titulo), EstiloFiltro.Acento),
            GrupoFiltro(GruposCarrusel.Tienda, tiendasHay.map { it.nombre }, tiendas.map { it.nombre }.toSet()).takeIf { tiendasHay.isNotEmpty() },
            GrupoFiltro(GruposCarrusel.Genero, generosHay.map { it.titulo }, generos.map { it.titulo }.toSet()).takeIf { generosHay.isNotEmpty() },
            GrupoFiltro(GruposCarrusel.Horas, HorasCarrusel.entries.map { it.titulo }, horas.map { it.titulo }.toSet()),
            GrupoFiltro(GruposCarrusel.Orden, OrdenCarrusel.entries.map { it.titulo }, setOf(orden.titulo), EstiloFiltro.Resaltado),
        )
    }

    /** Elige o quita [opcion] del grupo [grupo] (Mostrar y Ordenar por son de una sola opción). */
    fun alternar(grupo: String, opcion: String) {
        fun <T> Set<T>.con(x: T) = if (x in this) this - x else this + x
        when (grupo) {
            GruposCarrusel.Mostrar -> MostrarCarrusel.entries.find { it.titulo == opcion }?.let { mostrar = it }
            GruposCarrusel.Tienda -> Tienda.entries.find { it.nombre == opcion }?.let { tiendas = tiendas.con(it) }
            GruposCarrusel.Genero -> Categoria.entries.find { it.titulo == opcion }?.let { generos = generos.con(it) }
            GruposCarrusel.Horas -> HorasCarrusel.entries.find { it.titulo == opcion }?.let { horas = horas.con(it) }
            GruposCarrusel.Orden -> OrdenCarrusel.entries.find { it.titulo == opcion }?.let { orden = it }
        }
    }
}
