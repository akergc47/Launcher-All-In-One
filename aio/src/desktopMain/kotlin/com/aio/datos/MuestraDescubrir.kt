package com.aio.datos

import androidx.compose.ui.graphics.Color
import com.aio.juegos.AmigoJuego
import com.aio.juegos.DestacadoDescubrir
import com.aio.juegos.FuenteJuego
import com.aio.juegos.TarjetaDescubrir

/** Catálogo de ejemplo de la ilustración de Descubrir (capturas de revisión). */
object MuestraDescubrir {
    private val ana = AmigoJuego("Ana", Color(0xFFE5484D))
    private val beto = AmigoJuego("Beto", Color(0xFF2F7BFF))
    private val caro = AmigoJuego("Caro", Color(0xFF3FCF8E))
    private val fitgirl = FuenteJuego("FitGirl")
    private val dodi = FuenteJuego("DODI")
    private val f1 = FuenteJuego("F1")

    private fun t(nombre: String, detalle: String, color: Long, varias: Boolean, amigos: Int, precio: String) = TarjetaDescubrir(
        id = nombre.lowercase().replace(Regex("[^a-z0-9]+"), "-"),
        nombre = nombre,
        detalle = detalle,
        color = Color(color),
        fuentes = if (varias) listOf(fitgirl, dodi) else listOf(f1),
        amigos = listOf(ana, beto, caro).take(amigos),
        precio = precio,
    )

    val tarjetas = listOf(
        t("Clair Obscur: Expedition 33", "RPG · 46 GB", 0xFF7A2E2E, true, 0, "$ 699 · Fanatical"),
        t("Hollow Knight: Silksong", "Metroidvania · 7 GB", 0xFF2E4A7A, true, 0, "$ 289 · Steam"),
        t("Elden Ring Nightreign", "Acción · Coop. · 30 GB", 0xFF3D2E7A, false, 2, "$ 519 · Humble"),
        t("Split Fiction", "Coop. local · 85 GB", 0xFF2E6B5A, true, 1, "$ 649 · GOG").copy(
            degradado = listOf(0f to Color(0xFF2E6B5A), 0.55f to Color(0xFF2E5F7A), 1f to Color(0xFF2E6B5A)),
        ),
        t("Kingdom Come: Deliverance II", "RPG · Mundo abierto · 98 GB", 0xFF7A5A2E, false, 0, "$ 799 · Fanatical"),
        t("Monster Hunter Wilds", "Acción · Coop. · 75 GB", 0xFF4A4F5C, true, 3, "$ 899 · Steam"),
        t("Hades II", "Roguelike · 10 GB", 0xFF2E5F7A, false, 0, "$ 389 · Steam"),
        t("Baldur's Gate 3", "RPG · 122 GB", 0xFF6B2E5A, true, 2, "$ 749 · GOG"),
        t("Balatro", "Cartas · 0.3 GB", 0xFF5A6B2E, false, 0, "$ 129 · Fanatical"),
        t("Cyberpunk 2077", "RPG · Mundo abierto · 70 GB", 0xFF7A3D2E, true, 1, "$ 499 · Fanatical"),
        t("It Takes Two", "Coop. local · 50 GB", 0xFF2F6E3B, true, 0, "$ 349 · Fanatical"),
        t("Celeste", "Plataformas · 1.2 GB", 0xFF6B4F2E, false, 0, "$ 99 · GOG"),
        t("Resident Evil 4", "Terror · Acción · 67 GB", 0xFF7A2E2E, true, 1, "$ 419 · Fanatical"),
        t("Forza Horizon 5", "Carreras · 110 GB", 0xFF2E4A7A, false, 2, "$ 599 · Humble"),
        t("Stardew Valley", "Simulación · 0.6 GB", 0xFF3D2E7A, true, 1, "$ 119 · Steam"),
        t("Sea of Thieves", "Aventura · Coop. · 85 GB", 0xFF2E6B5A, false, 3, "$ 459 · Fanatical"),
    )

    val destacado = DestacadoDescubrir(
        etiqueta = "NUEVO EN TUS FUENTES",
        titulo = "Clair Obscur: Expedition 33",
        datos = listOf("RPG por turnos", "46 GB", "FitGirl +1", "Steam 95 %"),
        precio = "Desde $ 699 MXN · Fanatical",
        degradado = listOf(0f to Color(0xFF2E4A7A), 0.55f to Color(0xFF3D2E7A), 1f to Color(0xFF0B0D12)),
        id = "clair-obscur-expedition-33",
    )

    /** La página de un juego de ejemplo (diseño V). */
    val pagina = com.aio.juegos.DatosPaginaFuente(
        id = "hades-ii", nombre = "Hades II", recuadros = listOf("Supergiant", "Steam", "PEGI 16"), categorias = "Acción · Roguelike",
        descripcion = "Melinoë, princesa del inframundo, lucha por romper la maldición de Cronos y llegar a la cima del Olimpo. Cada intento mejora tu arsenal, tus aliados y tus bendiciones.",
        acerca = "Texto de ejemplo: el universo del juego, quién eres y qué buscas.\n\n• Un combate que cambia en cada intento\n• Un mundo que se descubre poco a poco",
        fuentes = 3, comprar = "Comprar · $ 201 en Steam",
        datos = listOf(
            "Editor" to "Supergiant Games", "Desarrollador" to "Supergiant Games", "Lanzamiento" to "2025", "Historia principal" to "—", "Completarlo al 100 %" to "—",
            "Reseñas en Steam" to "95 % positivas", "Precio más bajo" to "$ 201 · Steam", "Tamaño" to "18 GB", "Similares" to "10 juegos",
        ).map { (t, v) -> com.aio.juegos.DatoPagina(t, v, "similares".takeIf { t == "Similares" }) },
        capturas = (1..8).map { com.aio.juegos.motor.CapturaJuego("", "") },
        tiendas = listOf(
            com.aio.juegos.PrecioEnTienda("Steam", 201.0, "", oferta = true, menor = true), com.aio.juegos.PrecioEnTienda("GOG", null, ""),
            com.aio.juegos.PrecioEnTienda("Epic", 335.0, "", aprox = true), com.aio.juegos.PrecioEnTienda("Xbox", null, ""),
        ),
    )
}
