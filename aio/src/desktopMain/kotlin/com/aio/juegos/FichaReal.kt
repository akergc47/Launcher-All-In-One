package com.aio.juegos

import androidx.compose.ui.graphics.Color
import com.aio.juegos.motor.FichaTienda
import com.aio.juegos.motor.Game
import java.io.File
import java.util.Locale
import kotlin.math.roundToLong

/** Otro color de la paleta para el degradado del fondo (el siguiente al del juego). */
private fun otroColor(id: String, salto: Int): Color {
    val base = colorDe(id)
    val paleta = listOf(0xFF7A2E2E, 0xFF2E4A7A, 0xFF3D2E7A, 0xFF2E6B5A, 0xFF7A5A2E, 0xFF4A4F5C, 0xFF2E5F7A, 0xFF6B2E5A, 0xFF5A6B2E, 0xFF2F6E3B, 0xFF6B4F2E).map { Color(it) }
    val i = paleta.indexOf(base).coerceAtLeast(0)
    return paleta[(i + salto) % paleta.size]
}

/** «Hace 3 días», «Hoy», «Ayer», «Hace 2 meses»… */
fun haceCuanto(ms: Long, ahora: Long = System.currentTimeMillis()): String {
    val dias = ((ahora - ms) / 86_400_000L).coerceAtLeast(0)
    return when {
        dias == 0L -> "Hoy"
        dias == 1L -> "Ayer"
        dias < 30 -> "Hace $dias días"
        dias < 60 -> "Hace 1 mes"
        dias < 365 -> "Hace ${dias / 30} meses"
        dias < 730 -> "Hace 1 año"
        else -> "Hace ${dias / 365} años"
    }
}

/** «121 GB», «850 MB». */
fun tamanoLegible(bytes: Long): String {
    val gb = bytes / 1_000_000_000.0
    return if (gb >= 1) "${gb.roundToLong()} GB" else "${(bytes / 1_000_000.0).roundToLong()} MB"
}

/** Cómo califica Steam según el % de reseñas positivas. */
fun etiquetaSteam(p: Int): String = when {
    p >= 95 -> "Extremadamente positivas"
    p >= 80 -> "Muy positivas"
    p >= 70 -> "Mayormente positivas"
    p >= 40 -> "Variadas"
    p >= 20 -> "Mayormente negativas"
    else -> "Negativas"
}

/** «Hoy, 22:14», «Ayer, 22:14» o «Hace 3 días». */
fun ultimaVez(ms: Long, ahora: Long = System.currentTimeMillis(), zona: java.time.ZoneId = java.time.ZoneId.systemDefault()): String {
    val t = java.time.Instant.ofEpochMilli(ms).atZone(zona)
    val hoy = java.time.Instant.ofEpochMilli(ahora).atZone(zona).toLocalDate()
    val hora = "%02d:%02d".format(t.hour, t.minute)
    return when (val dias = java.time.temporal.ChronoUnit.DAYS.between(t.toLocalDate(), hoy)) {
        in Long.MIN_VALUE..0 -> "Hoy, $hora"
        1L -> "Ayer, $hora"
        else -> haceCuanto(ahora - dias * 86_400_000L, ahora)
    }
}

/** «Supergiant Games» → «Supergiant»: el recuadro es chico. */
internal fun estudioCorto(s: String): String = s.replace(Regex("""(?i)[,.]?\s+(games?|studios?|entertainment|interactive|inc\.?|ltd\.?|llc|s\.?a\.?)\b.*$"""), "").ifBlank { s }.take(24)

/** La carpeta de instalación de un juego; sin ella, la de su ejecutable. null: no está en esta PC. Toca el disco. */
internal fun carpetaDe(g: Game): java.io.File? =
    g.installDir?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.isDirectory }
        ?: g.exePath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.isFile }?.absoluteFile?.parentFile

/** En qué va lo que se pide a Steam para la página de un juego de la biblioteca. */
internal enum class BusquedaTienda { Buscando, Lista, SinRed }

/**
 * De la biblioteca a la página del juego. [f]: lo que se sabe de su tienda (de qué trata, estudio, capturas); lo que tú
 * editaste y lo que ya decía tu biblioteca van primero. Los parecidos, la banda sonora y las imágenes se agregan aparte (ver
 * app/FichaViva.kt).
 */
internal fun fichaDe(
    g: Game, f: FichaTienda? = null, busqueda: BusquedaTienda = BusquedaTienda.Lista, logros: LogrosJuego? = null, amigos: List<String> = emptyList(), regresaA: String = "Biblioteca",
): FichaDatos {
    val color = colorDe(g.id)
    val tienda = tiendaDe(g.source)
    val sinDato = if (busqueda == BusquedaTienda.Buscando) "Buscando…" else "—"
    fun String?.oNulo() = this?.takeIf { it.isNotBlank() }
    val desarrollador = g.developer.oNulo() ?: f?.desarrollador
    val anio = g.releaseDate?.let { Regex("""\b(19|20)\d{2}\b""").find(it)?.value } ?: f?.anio?.toString() ?: g.releaseDate.oNulo()
    val datos = listOf(
        DatoPagina("Editor", g.publisher.oNulo() ?: f?.editor ?: sinDato),
        DatoPagina("Desarrollador", desarrollador ?: sinDato),
        DatoPagina("Lanzamiento", anio ?: sinDato),
        DatoPagina("Última vez", g.lastPlayedMs?.let { ultimaVez(it) } ?: "Nunca"),
        DatoPagina("Logros", logros?.let { "${it.tuyos} de ${it.total}" } ?: "—"),
        DatoPagina("Tamaño", g.sizeBytes?.takeIf { it > 0 }?.let { tamanoLegible(it) } ?: "—"),
    )
    val extras = listOfNotNull(
        DatoPagina("Tiempo jugado", if (g.playtimeMinutes > 0) textoHoras(g.playtimeMinutes) else "Sin jugar"),
        g.hltbMainHours?.let { DatoPagina("Historia principal", horasAprox(it)) },
        g.hltbCompletionistHours?.let { DatoPagina("Completarlo al 100 %", horasAprox(it)) },
        // Steam primero; sin Steam, la crítica (OpenCritic) o GOG
        when {
            g.communityPercent != null -> DatoPagina("Comunidad", "Steam ${g.communityPercent} % · ${etiquetaSteam(g.communityPercent)}")
            g.openCriticScore != null -> DatoPagina("Comunidad", "OpenCritic ${g.openCriticScore}")
            g.gogRating != null -> DatoPagina("Comunidad", "GOG ${"%.1f".format(Locale.US, g.gogRating)} ★")
            else -> null
        },
        amigos.takeIf { it.isNotEmpty() }?.let { l -> DatoPagina("Amigos que lo tienen", l.take(3).joinToString(", ") + if (l.size > 3) " y ${l.size - 3} más" else "") },
    )
    val misCategorias = categoriasDe(g)
    return FichaDatos(
        id = g.id,
        nombre = g.title,
        tienda = tienda,
        instalado = g.installed,
        degradadoPortada = listOf(0f to color, 0.55f to otroColor(g.id, 3), 1f to color),
        portada = g.artwork.cover?.location,
        degradadoFondo = listOf(0f to color, 0.55f to otroColor(g.id, 3), 1f to otroColor(g.id, 1)),
        fondo = g.artwork.hero?.location,
        // el nombre va escrito, como en el diseño, mientras no elijas un logo en «Cambiar portada»
        logo = g.artwork.logo?.location?.takeIf { g.isEdited(Game.artworkField(TipoImagen.Logo.clase())) },
        calificacion = g.userRating ?: 0,
        favorito = g.favorite,
        recuadros = listOfNotNull(desarrollador?.let(::estudioCorto), tienda.nombre, f?.clasificacion),
        categorias = misCategorias.map { it.titulo }.ifEmpty { f?.generos.orEmpty() }.take(3).joinToString(" · "),
        descripcion = f?.descripcion ?: g.description.oNulo() ?: when (busqueda) {
            BusquedaTienda.Buscando -> "Buscando de qué trata…"
            BusquedaTienda.SinRed -> "Sin conexión: no se pudo buscar de qué trata este juego."
            BusquedaTienda.Lista -> "Steam no tiene la descripción de este juego."
        },
        datos = datos,
        extras = extras,
        capturas = f?.capturas.orEmpty().take(CapturasALaVista),
        avisoCapturas = when (busqueda) {
            BusquedaTienda.Buscando -> "Buscando capturas…"
            BusquedaTienda.SinRed -> "Sin conexión: no se pudieron buscar sus capturas."
            BusquedaTienda.Lista -> "Steam no tiene capturas de este juego."
        },
        editables = DatosEditables(
            nombre = g.title,
            saga = g.tags.firstOrNull { it.startsWith("saga:") }?.removePrefix("saga:").orEmpty(),
            genero = g.genres.joinToString(" · "),
            lanzamiento = g.releaseDate.orEmpty(),
            ejecutable = g.exePath.orEmpty(),
            argumentos = g.launchArgs,
        ),
        temaSimilares = misCategorias.joinToString(" · ") { it.titulo },
        regresaA = regresaA,
        notaInicio = "${tienda.nombre} · la música se pausa sola",
    )
}

/** Cambios del panel Editar datos sobre el juego (los campos editados ya no los cambia una nueva búsqueda). */
internal fun Game.conDatos(x: DatosEditables): Game {
    val cambios = buildSet {
        if (x.nombre != title) add(Game.FIELD_TITLE)
        if (x.ejecutable != exePath.orEmpty()) add(Game.FIELD_EXE)
        if (x.argumentos != launchArgs) add(Game.FIELD_ARGS)
        if (x.genero != genres.joinToString(" · ")) add(Game.FIELD_GENRES)
        if (x.lanzamiento != releaseDate.orEmpty()) add(Game.FIELD_RELEASE)
    }
    return copy(
        title = x.nombre.ifBlank { title },
        exePath = x.ejecutable.ifBlank { null },
        launchArgs = x.argumentos,
        genres = x.genero.split("·", ",").map { it.trim() }.filter { it.isNotEmpty() },
        releaseDate = x.lanzamiento.ifBlank { null },
        tags = tags.filterNot { it.startsWith("saga:") } + listOfNotNull(x.saga.takeIf { it.isNotBlank() }?.let { "saga:$it" }),
        userEdited = userEdited + cambios,
    )
}
