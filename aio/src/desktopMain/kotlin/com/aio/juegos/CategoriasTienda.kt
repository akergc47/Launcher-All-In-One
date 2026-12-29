package com.aio.juegos

import com.aio.juegos.motor.JuegoTienda
import com.aio.juegos.motor.LecturaCatalogo
import com.aio.juegos.motor.RequisitosJuego
import java.time.LocalDate

/** Las categorías de Descubrir, en su orden. [etiquetas]: las de la comunidad de Steam con que se piden (vacío: salen de los más populares). */
internal enum class CategoriaTienda(val titulo: String, val encabezado: String, val etiquetas: List<Int> = emptyList()) {
    Estrenos("Estrenos", "Estrenos de los últimos 12 meses"),
    Indie("Indie", "Indies populares", listOf(EtiquetaSteam.Indie)),
    Ligeros("Ligeros", "Para PC con pocos recursos", listOf(EtiquetaSteam.Pixelados, EtiquetaSteam.DosD, EtiquetaSteam.Casuales)),
    TripleA("Triple A", "De los estudios más grandes"),
    FPS("FPS", "Disparos en primera persona", listOf(EtiquetaSteam.FPS)),
    Estrategia("Estrategia", "Estrategia", listOf(EtiquetaSteam.Estrategia)),
    RPG("RPG", "Juegos de rol", listOf(EtiquetaSteam.Rol)),
    Carreras("Carreras", "Carreras", listOf(EtiquetaSteam.Carreras)),
}

/** Etiquetas de la comunidad de Steam (sus números no cambian). */
internal object EtiquetaSteam {
    const val Estrategia = 9
    const val Rol = 122
    const val Indie = 492
    const val Casuales = 597
    const val Carreras = 699
    const val FPS = 1663
    const val Hentai = 9130
    const val DosD = 3871
    const val Pixelados = 3964

    /** Suelen pedir una buena tarjeta de video: 3D, Realistas, Mundo abierto, Primera persona, FPS y realidad virtual. */
    val Pesadas = setOf(4191, 4175, 1695, 3839, FPS, 21978)
    /** Programas que la tienda lista como juegos: Utilidades y Software. */
    val Programas = setOf(87, 8013)

    /** Las que dicen de qué es un juego, como se escriben en AIO. */
    private val nombres = mapOf(
        19 to "Acción", 21 to "Aventura", 122 to "RPG", 9 to "Estrategia", 599 to "Simulación", 1663 to "FPS", 1774 to "Disparos", 1667 to "Terror", 1662 to "Supervivencia",
        1695 to "Mundo abierto", 3810 to "Sandbox", 597 to "Casual", 492 to "Indie", 699 to "Carreras", 701 to "Deportes", 1664 to "Puzles", 1625 to "Plataformas", 1628 to "Metroidvania",
        1716 to "Roguelike", 3959 to "Roguelite", 42804 to "Roguelike de acción", 4231 to "RPG de acción", 4434 to "JRPG", 29482 to "Soulslike", 1666 to "Cartas", 1643 to "Construcción",
        12472 to "Gestión", 4328 to "Ciudades", 7332 to "Construcción de bases", 1676 to "Estrategia en tiempo real", 1741 to "Estrategia por turnos", 4364 to "Gran estrategia", 1743 to "Peleas",
        1687 to "Sigilo", 1646 to "Hack and slash", 3814 to "Tercera persona", 3978 to "Terror", 1721 to "Terror", 3799 to "Novela visual", 1754 to "MMORPG", 1644 to "Conducción",
        10235 to "Simulación de vida", 7178 to "Fiesta", 1773 to "Arcade", 4106 to "Acción y aventura", 255534 to "Automatización", 1720 to "Mazmorras",
    )

    /** «Acción · Roguelike». */
    fun genero(j: JuegoTienda, cuantas: Int = 2): String = j.etiquetas.mapNotNull { nombres[it] }.distinct().take(cuantas).joinToString(" · ")
}

/**
 * Qué juego va en cada categoría. La tienda da las etiquetas, la fecha, el precio y quién lo publica; «Ligeros» y «Triple A» no existen como dato, y se
 * deciden con lo que sí hay (ver [ligero] y [tripleA]).
 */
internal object ClasificarTienda {
    /** Lo más que puede pedir de memoria un juego ligero. */
    const val RamLigeroMb = 4096
    /** Entre cuántas de sus etiquetas de más peso debe estar la de su género: más atrás, solo tiene algo de eso. */
    private const val EtiquetasQueCuentan = 10
    private const val PrecioTripleA = 110_000
    private const val PrecioMinimoGrande = 30_000

    private val grandes = listOf(
        "electronic arts", "ea ", "ubisoft", "activision", "blizzard", "xbox game studios", "microsoft", "bethesda", "playstation", "sony interactive", "2k", "take-two", "rockstar",
        "capcom", "square enix", "sega", "bandai namco", "konami", "warner bros", "wb games", "cd projekt", "fromsoftware", "koei tecmo", "valve", "larian", "krafton", "netease", "hoyoverse", "pearl abyss",
    )

    /** ¿Puede salir en Descubrir? Fuera lo que es solo para adultos, los programas y lo que todavía no sale. */
    fun visible(j: JuegoTienda, hoy: LocalDate): Boolean =
        !j.soloAdultos && EtiquetaSteam.Hentai !in j.etiquetas && j.etiquetas.none { it in EtiquetaSteam.Programas } && j.lanzamiento != null && !j.lanzamiento.isAfter(hoy)

    /** Salió en los últimos 12 meses, contando el mismo día del año pasado. */
    fun estreno(j: JuegoTienda, hoy: LocalDate): Boolean = j.lanzamiento != null && !j.lanzamiento.isAfter(hoy) && !j.lanzamiento.isBefore(hoy.minusMonths(12))

    /** Con requisitos: pide 4 GB de RAM o menos. Mientras no se sepan: es 2D, pixelado o casual y no lleva una etiqueta de los pesados. */
    fun ligero(j: JuegoTienda, r: RequisitosJuego?): Boolean =
        r?.ramMb?.let { it <= RamLigeroMb } ?: (j.etiquetas.any { it in CategoriaTienda.Ligeros.etiquetas } && j.etiquetas.none { it in EtiquetaSteam.Pesadas })

    fun editorGrande(j: JuegoTienda): Boolean = j.editores.any { e -> "${e.lowercase()} ".let { n -> grandes.any { n.startsWith(it) } } }

    /** No es indie y lo publica una editora grande (sin contar sus juegos chicos), o cuesta lo que un lanzamiento grande y lo jugó mucha gente. */
    fun tripleA(j: JuegoTienda): Boolean {
        if (EtiquetaSteam.Indie in j.etiquetas) return false
        val precio = j.precioNormal ?: j.precioCentavos ?: 0
        return if (editorGrande(j)) precio >= PrecioMinimoGrande || j.resenas >= 30_000 else precio >= PrecioTripleA && j.resenas >= 1_000
    }

    fun es(c: CategoriaTienda, j: JuegoTienda, hoy: LocalDate, r: RequisitosJuego? = null): Boolean = visible(j, hoy) && when (c) {
        CategoriaTienda.Estrenos -> estreno(j, hoy)
        CategoriaTienda.TripleA -> tripleA(j)
        CategoriaTienda.Ligeros -> ligero(j, r)
        CategoriaTienda.Indie -> EtiquetaSteam.Indie in j.etiquetas && !editorGrande(j)
        else -> j.etiquetas.take(EtiquetasQueCuentan).any { it in c.etiquetas }
    }
}

/** Una fila de portadas. [clave]: con la que se enfoca. */
internal data class FilaTienda(val clave: String, val titulo: String, val juegos: List<JuegoTienda>)

/** Lo que se ve de una categoría: hasta cinco destacados y sus filas. */
internal class VistaTienda(val destacados: List<JuegoTienda>, val filas: List<FilaTienda>)

internal object FilasTienda {
    const val Destacados = 5
    const val PorFila = 20
    private const val Minimo = 4

    fun de(c: CategoriaTienda, l: List<JuegoTienda>, hoy: LocalDate): VistaTienda {
        // para el destacado hace falta una imagen a lo ancho
        val arriba = l.filter { it.fondo != null }.take(Destacados)
        val resto = if (l.size >= Destacados + Minimo) l - arriba.toSet() else l
        fun fila(clave: String, titulo: String, juegos: List<JuegoTienda>) = juegos.take(PorFila).takeIf { it.size >= Minimo }?.let { FilaTienda(clave, titulo, it) }
        return VistaTienda(
            arriba,
            listOfNotNull(
                FilaTienda("principal", c.encabezado, resto.take(PorFila)).takeIf { it.juegos.isNotEmpty() },
                fila("nuevos", if (c == CategoriaTienda.Estrenos) "Los que acaban de salir" else "Nuevos en ${c.titulo}", l.filter { ClasificarTienda.estreno(it, hoy) }.sortedByDescending { it.lanzamiento }),
                fila("mejores", "Mejor calificados", l.filter { (it.porcentaje ?: 0) >= 90 && it.resenas >= 1_000 }.sortedByDescending { it.porcentaje }),
                fila("oferta", "En oferta", l.filter { it.descuento > 0 }.sortedByDescending { it.descuento }),
            ),
        )
    }
}

/** «$ 232», «Gratis»; null: la tienda no lo vende ahora. */
internal val JuegoTienda.precioTexto: String? get() = precioCentavos?.let { LecturaCatalogo.pesos(it / 100.0) }

/** «Salió hoy», «Estrenado hace 3 meses», «Salió en 2019». */
internal fun cuandoSalio(f: LocalDate?, hoy: LocalDate): String? {
    f ?: return null
    val dias = java.time.temporal.ChronoUnit.DAYS.between(f, hoy)
    return when {
        dias < 0 -> null
        dias == 0L -> "Salió hoy"
        dias == 1L -> "Salió ayer"
        dias < 30 -> "Estrenado hace $dias días"
        !f.isBefore(hoy.minusMonths(12)) -> java.time.temporal.ChronoUnit.MONTHS.between(f, hoy).coerceAtLeast(1).let { if (it == 1L) "Estrenado hace 1 mes" else "Estrenado hace $it meses" }
        else -> "Salió en ${f.year}"
    }
}
