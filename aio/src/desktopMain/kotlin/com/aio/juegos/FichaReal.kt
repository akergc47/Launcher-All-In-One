package com.aio.juegos

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.PlaySession
import java.nio.file.Path
import java.util.Locale
import kotlin.math.roundToLong

/** Un color más oscuro (mezclado con negro). */
private fun oscuro(c: Color, f: Float) = lerp(c, Color.Black, f)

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

/** La carpeta de la biblioteca (D:\SteamLibrary) a partir de la carpeta del juego. */
private fun carpetaBiblioteca(g: Game): String? {
    val dir = g.installDir ?: return null
    val i = dir.lowercase(Locale.ROOT).indexOf("\\steamapps")
    return if (i > 0) dir.substring(0, i) else dir
}

/** De la biblioteca a la página del juego. */
internal fun fichaDe(g: Game, todos: List<Game>, sesiones: List<PlaySession>, amigos: List<AmigoFicha> = emptyList()): FichaDatos {
    val color = colorDe(g.id)
    val tienda = tiendaDe(g.source)
    val ultimaSesion = sesiones.filter { it.gameId == g.id }.maxByOrNull { it.endMs }
    val propias = g.trackedMinutes
    val deTienda = g.importedMinutes
    val datos = listOf(
        DatoFicha(
            "Tiempo jugado",
            if (g.playtimeMinutes > 0) textoHoras(g.playtimeMinutes) else "Sin jugar",
            when {
                g.playtimeMinutes <= 0 -> "aún no lo abres"
                deTienda >= propias && g.source != GameSource.MANUAL -> "tomado de ${tienda.nombre}"
                else -> "contado por AIO"
            },
        ),
        DatoFicha(
            "Última vez",
            g.lastPlayedMs?.let { haceCuanto(it) } ?: "Nunca",
            ultimaSesion?.let { "sesión de ${it.minutes} min" } ?: "—",
        ),
        DatoFicha("Logros", "—", "sin datos de logros"),
        DatoFicha(
            "Tamaño",
            g.sizeBytes?.takeIf { it > 0 }?.let { tamanoLegible(it) } ?: "—",
            g.installDir?.takeIf { it.length >= 2 && it[1] == ':' }?.let { "en ${it.substring(0, 2)}" } ?: if (g.installed) "instalado" else "no instalado",
        ),
        // Steam primero; sin Steam, la crítica (OpenCritic) o GOG
        when {
            g.communityPercent != null -> DatoFicha("Comunidad", "Steam ${g.communityPercent} %", etiquetaSteam(g.communityPercent))
            g.openCriticScore != null -> DatoFicha("Comunidad", "Crítica ${g.openCriticScore}", "OpenCritic")
            g.gogRating != null -> DatoFicha("Comunidad", "GOG ${"%.1f".format(java.util.Locale.US, g.gogRating)} ★", "en GOG")
            else -> DatoFicha("Comunidad", "—", "sin calificación")
        },
    )
    val duracion = g.hltbMainHours?.let { h ->
        DuracionFicha(
            tuyas = g.playtimeHours,
            historia = h,
            extras = g.hltbExtraHours ?: h,
            completo = g.hltbCompletionistHours ?: g.hltbExtraHours ?: h,
        )
    }
    val misCategorias = categoriasDe(g)
    val similares = todos.asSequence()
        .filter { it.id != g.id && !it.hidden }
        .map { it to (categoriasDe(it) intersect misCategorias).size + (it.genres intersect g.genres.toSet()).size }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }
        .take(6)
        .map { it.first.aBiblioteca() }
        .toList()
    val exe = g.exePath?.let { runCatching { Path.of(it).fileName.toString() }.getOrNull() }
    val formatos = buildList {
        if (g.artwork.cover != null) add("Vertical ✓")
        if (g.artwork.hero != null) add("Fondo grande ✓")
        if (g.artwork.logo != null) add("Logo ✓")
        if (g.artwork.icon != null) add("Ícono ✓")
    }
    val fondoDe = g.artwork.hero?.location?.let { u ->
        when {
            "steamgriddb" in u -> "SteamGridDB"
            "steamstatic" in u || "steampowered" in u -> "Steam"
            u.startsWith("http") -> "internet"
            else -> "tu archivo"
        }
    }
    return FichaDatos(
        id = g.id,
        nombre = g.title,
        tienda = tienda,
        ubicacion = if (g.installed) carpetaBiblioteca(g)?.let { "Instalado en $it" } ?: "Instalado" else "No instalado",
        instalado = g.installed,
        degradadoPortada = listOf(0f to color, 0.55f to otroColor(g.id, 3), 1f to color),
        portada = g.artwork.cover?.location,
        degradadoBanda = listOf(0f to oscuro(color, 0.3f), 0.5f to oscuro(otroColor(g.id, 4), 0.5f), 1f to oscuro(color, 0.3f)),
        degradadoFondo = listOf(0f to color, 0.55f to otroColor(g.id, 3), 1f to otroColor(g.id, 1)),
        fondo = g.artwork.hero?.location,
        logo = g.artwork.logo?.location,
        etiquetaFondo = fondoDe?.let { "Fondo: imagen del juego · $it" },
        calificacion = g.userRating ?: 0,
        favorito = g.favorite,
        datos = datos,
        amigos = amigos,
        notaAmigos = "Tus amigos de Steam y sus horas",
        duracion = duracion,
        editables = DatosEditables(
            nombre = g.title,
            saga = g.tags.firstOrNull { it.startsWith("saga:") }?.removePrefix("saga:").orEmpty(),
            genero = g.genres.joinToString(" · "),
            lanzamiento = g.releaseDate.orEmpty(),
            ejecutable = g.exePath.orEmpty(),
            argumentos = g.launchArgs,
        ),
        opcionesPortada = listOfNotNull(
            g.artwork.cover?.let { OpcionPortada("Actual ✓", color, ubicacion = it.location, elegida = true) },
        ),
        formatosPortada = formatos,
        bandaSonora = BandaSonora(
            detalle = "Se busca en YouTube Music · sigue sonando aunque vuelvas al juego",
            pistas = emptyList(),
            degradado = listOf(0f to color, 0.55f to otroColor(g.id, 4), 1f to color),
            portada = g.artwork.cover?.location,
            aviso = "La banda sonora se buscará en YouTube Music cuando llegue la sección Música.",
        ),
        similares = similares,
        temaSimilares = misCategorias.joinToString(" · ") { it.titulo },
        carpeta = listOfNotNull(g.installDir, exe).joinToString(" · ").ifEmpty { "Sin carpeta registrada" },
        notaInicio = "${tienda.nombre} · la música se pausa sola · Vista + Menú abre el menú rápido",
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
