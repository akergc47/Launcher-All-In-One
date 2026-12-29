package com.aio.datos

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.cine.AccionesFuentesCine
import com.aio.cine.ColeccionCine
import com.aio.cine.ComplementoCine
import com.aio.cine.DescargaCine
import com.aio.cine.EpisodioCine
import com.aio.cine.EstadoCarga
import com.aio.cine.EstadoDescargaCine
import com.aio.cine.FichaCine
import com.aio.cine.FilaCine
import com.aio.cine.FuenteCine
import com.aio.cine.GrupoFuentesCine
import com.aio.cine.MotorCine
import com.aio.cine.NavegacionCine
import com.aio.cine.OrdenReproductor
import com.aio.cine.OrigenBiblioteca
import com.aio.cine.PantallaCine
import com.aio.cine.PedidoReproduccion
import com.aio.cine.PersonaCine
import com.aio.cine.RepositorioPluginsCine
import com.aio.cine.RevisionColecciones
import com.aio.cine.SeguirViendoCine
import com.aio.cine.ServiciosCine
import com.aio.cine.TituloCine
import com.aio.cine.VistaBibliotecaCine
import com.aio.cine.VistaBuscarCine
import com.aio.cine.VistaColeccionesCine
import com.aio.cine.VistaComplementosCine
import com.aio.cine.VistaDescargasCine
import com.aio.cine.VistaFichaCine
import com.aio.cine.VistaFuentesCine
import com.aio.cine.VistaInicioCine
import com.aio.cine.VistaDescubrirCine
import com.aio.cine.VistaPaginaCine
import com.aio.cine.CarpetaCine
import com.aio.cine.CompaniaCine
import com.aio.cine.FormaCarpeta
import com.aio.cine.AvisoPadresCine
import com.aio.cine.NivelAviso
import com.aio.cine.TrailerCine
import com.aio.cine.calendario.FuentesCalendario
import com.aio.cine.calendario.Seguido

/**
 * Un Cine de ejemplo, solo para las capturas de prueba y las pruebas: en la app real Cine siempre muestra lo de Nuvio
 * (MotorCineNuvio), aunque esté vacío.
 */
object MuestraCine {
    private fun t(nombre: String, anio: String = "2024", tipo: String = "movie", cal: String? = null, color: Long? = null) =
        TituloCine(id = "tt" + nombre.hashCode().toUInt().toString(), tipo = tipo, nombre = nombre, anio = anio, calificacion = cal, color = color)

    /** Títulos con su color (el de la ilustración). */
    private fun lista(nombres: List<String>, colores: List<Long>, anio: String = "2024", tipo: String = "movie") =
        nombres.mapIndexed { i, n -> t(n, anio, tipo, color = colores[i % colores.size]) }

    val dune = TituloCine(
        id = "tt15239678", tipo = "movie", nombre = "Dune: Parte Dos", anio = "2024", duracion = "2 h 46 min",
        generos = listOf("Ciencia ficción"), calificacion = "8.5", complemento = "Cinemeta",
        descripcion = "Paul Atreides se une a Chani y los Fremen en su guerra de venganza contra quienes destruyeron a su familia.",
        calificaciones = listOf("IMDb" to "8.5", "TMDB" to "82 %", "RT" to "92 %"), color = 0xFF7A5A2E,
    )

    val tlou = TituloCine(id = "tt3581920", tipo = "series", nombre = "The Last of Us", anio = "2023–", calificacion = "8.6", generos = listOf("Drama", "Terror"),
        estado = "Returning Series", duracion = "55 min", calificaciones = listOf("IMDb" to "8.6", "TMDB" to "86 %", "RT" to "96 %"), color = 0xFF2E4A3A,
        descripcion = "Joel y Ellie, un dúo conectado por la dureza del mundo en el que viven, se ven obligados a soportar circunstancias brutales y asesinos despiadados en un viaje por Estados Unidos.")

    val seguirViendo = listOf(
        SeguirViendoCine(tlou.copy(color = 0xFF2E4A3A), "tt3581920:2:3", 2, 3, null, "T2 E3 · faltan 24 min", 0.58f, 36 * 60_000L, 60 * 60_000L),
        SeguirViendoCine(t("Oppenheimer", "2023", color = 0xFF5A3A2E), "oppenheimer", null, null, null, "Faltan 1 h 12 min", 0.4f, 0, 0),
        SeguirViendoCine(t("Shōgun", tipo = "series", color = 0xFF6B2E2E), "shogun:1:6", 1, 6, null, "T1 E6 · faltan 41 min", 0.22f, 0, 0),
        SeguirViendoCine(t("Arcane", tipo = "series", color = 0xFF2E3F6B), "arcane:2:1", 2, 1, null, "T2 E1 · siguiente", 0f, 0, 0),
        SeguirViendoCine(t("Interestelar", "2014", color = 0xFF1E2A3A), "interestelar", null, null, null, "Faltan 18 min", 0.88f, 0, 0),
        SeguirViendoCine(t("Severance", tipo = "series", color = 0xFF3A4A5A), "severance:2:2", 2, 2, null, "T2 E2", 0.1f, 0, 0),
    )

    val populares = FilaCine(
        "cinemeta:movie:top", "Populares · Películas", "Películas", "Cinemeta",
        lista(
            listOf("Gladiator II", "Wicked", "Deadpool y Wolverine", "Alien: Romulus", "Furiosa", "Civil War", "Godzilla x Kong", "Kung Fu Panda 4", "Twisters", "Inside Out 2"),
            listOf(0xFF7A2E2E, 0xFF2E4A7A, 0xFF3D2E7A, 0xFF2E6B5A, 0xFF7A5A2E, 0xFF4A4F5C, 0xFF2E5F7A, 0xFF5A2E6B, 0xFF6B3A2E, 0xFF2E3F6B),
        ).map { if (it.nombre == "Deadpool y Wolverine") it.copy(calificacion = "7.7") else it },
        total = 20,
    )

    /** Una colección: sus carpetas, como tarjetas. */
    val plataformas = FilaCine(
        "coleccion:plataformas", "Plataformas",
        carpetas = listOf("Netflix" to 0xFF7A1E22, "Max" to 0xFF1E3A7A, "Disney+" to 0xFF123A6B, "Prime Video" to 0xFF1E5A7A, "Apple TV+" to 0xFF2A2C33, "Paramount+" to 0xFF1E4AA0, "Crunchyroll" to 0xFF9A4E1E)
            .map { (n, c) -> CarpetaCine("plataformas", n.lowercase(), n, forma = FormaCarpeta.Apaisada, color = c) },
    )

    /** Más catálogos debajo. */
    private val masFilas = listOf(
        FilaCine("cinemeta:series:top", "Populares · Series", "Series", "Cinemeta", lista(listOf("Arcane", "Shōgun", "Fallout", "The Bear"), listOf(0xFF2E3F6B), tipo = "series")),
        FilaCine("cinemeta:movie:imdbRating", "Mejor valoradas · Películas", "Películas", "Cinemeta", lista(listOf("Parásitos", "Whiplash", "Her"), listOf(0xFF4A4F5C))),
    )

    val inicio = VistaInicioCine(
        EstadoCarga.Listo, seguirViendo, listOf(populares, plataformas) + masFilas,
        vistos = setOf(populares.titulos[3].clave),
    )

    val descubrir = VistaDescubrirCine(
        EstadoCarga.Listo, listOf("movie", "series"), "movie", listOf("cinemeta:top" to "Populares", "cinemeta:imdbRating" to "Mejor valoradas"), "cinemeta:top",
        listOf("Acción", "Comedia", "Drama", "Terror"), titulos = populares.titulos + masFilas.flatMap { it.titulos },
    )

    fun buscar(texto: String) = if (texto.isBlank()) VistaBuscarCine(texto, EstadoCarga.Vacio, recientes = recientes)
    else VistaBuscarCine(
        texto, EstadoCarga.Listo,
        listOf(
            FilaCine(
                "buscar:movie", "Películas", "Películas", "Cinemeta",
                listOf(t("Dune", "2021", color = 0xFF7A2E2E), dune.copy(color = 0xFF2E4A7A), t("Dune (1984)", "1984", color = 0xFF3D2E7A), t("Dunkerque", "2017", color = 0xFF2E6B5A), t("Duna de Jodorowsky", "2013", color = 0xFF7A5A2E), t("Dune: Prophecy", tipo = "series", color = 0xFF4A4F5C)),
                total = 8,
            ),
            FilaCine(
                "buscar:series", "Series", "Series", "Cinemeta",
                listOf(t("Dune: Prophecy", tipo = "series", color = 0xFF4A4F5C), t("Frank Herbert's Dune", "2000", "series", color = 0xFF2E5F7A), t("Children of Dune", "2003", "series", color = 0xFF5A2E6B), t("Dune Drifter", "2020", "series", color = 0xFF6B3A2E)),
            ),
        ),
        recientes = recientes,
        personas = listOf(
            PersonaCine("Denis Villeneuve", "Director", color = 0xFF4A3A2E, id = "137427"), PersonaCine("Timothée Chalamet", "Actor", color = 0xFF3A4A5A, id = "1190668"),
            PersonaCine("Zendaya", "Actriz", color = 0xFF5A3A4A, id = "505710"), PersonaCine("Frank Herbert", "Autor", color = 0xFF2E4A3A, id = "11444"),
        ),
    )

    /** Los géneros y la calificación de lo que sale al buscar «dune». */
    fun conDatos(t: TituloCine): TituloCine {
        val (generos, nota) = when (t.nombre) {
            "Dune" -> listOf("Ciencia ficción", "Aventura") to "8.0"
            "Dune (1984)" -> listOf("Ciencia ficción") to "6.3"
            "Dunkerque" -> listOf("Guerra", "Drama") to "7.8"
            "Duna de Jodorowsky" -> listOf("Documental") to "8.0"
            "Dune: Prophecy" -> listOf("Ciencia ficción", "Drama") to "7.3"
            "Frank Herbert's Dune", "Children of Dune" -> listOf("Ciencia ficción", "Aventura") to "7.0"
            else -> return t
        }
        return t.copy(generos = generos, calificacion = nota)
    }

    val recientes = listOf("arcane", "studio ghibli", "tom hanks", "severance")

    /** Treinta títulos; Arcane, The Last of Us y Severance, «Viendo». */
    val biblioteca: VistaBibliotecaCine = run {
        val datos = listOf(
            "Arcane" to "S", "Shōgun" to "S", "Interestelar" to "2014", "The Last of Us" to "S", "Oppenheimer" to "2023",
            "Severance" to "S", "Blade Runner 2049" to "2017", "Spider-Verse" to "2023", "Parásitos" to "2019", "Fallout" to "S",
            "Pobres criaturas" to "2023", "Andor" to "S", "Past Lives" to "2023", "Chernobyl" to "S", "Her" to "2013",
            "The Bear" to "S", "Whiplash" to "2014", "Dark" to "S", "Coco" to "2017", "Mad Max: Fury Road" to "2015",
            "Amélie" to "2001", "Succession" to "S", "Up" to "2009", "Fargo" to "S", "Roma" to "2018",
            "Atlanta" to "S", "Akira" to "1988", "Ted Lasso" to "S", "Alien" to "1979", "Mindhunter" to "S",
        )
        val colores = listOf(0xFF7A2E2E, 0xFF2E4A7A, 0xFF3D2E7A, 0xFF2E6B5A, 0xFF7A5A2E, 0xFF4A4F5C, 0xFF2E5F7A, 0xFF5A2E6B, 0xFF6B3A2E, 0xFF2E3F6B, 0xFF3A6B2E)
        val generos = listOf("Drama", "Ciencia ficción", "Comedia", "Terror")
        val titulos = datos.mapIndexed { i, (n, a) -> (if (a == "S") t(n, "2022", "series", color = colores[i % 11]) else t(n, a, color = colores[i % 11])).copy(generos = listOf(generos[i % 4])) }
        VistaBibliotecaCine(
            EstadoCarga.Listo,
            titulos = titulos,
            estados = titulos.filter { it.nombre in setOf("Arcane", "The Last of Us", "Severance") }.associate { it.clave to com.aio.cine.EstadoBiblioteca.Viendo },
        )
    }

    val colecciones = VistaColeccionesCine(
        listOf(
            ColeccionCine("ghibli", "Studio Ghibli", 12, "🌿", forma = "Póster", color = 0xFF2E6B5A),
            ColeccionCine("marvel", "Marvel", 4, "🦸", forma = "Panorámico", color = 0xFF7A2E2E),
            ColeccionCine("terror", "Noches de terror", 3, "🎃", forma = "Póster", color = 0xFF5A2E6B),
            ColeccionCine("nolan", "Christopher Nolan", 1, "🎬", forma = "TMDB Director", color = 0xFF2E3F6B),
            ColeccionCine("netflix", "Originales de Netflix", 1, "📺", forma = "Pestañas", detalle = "Cadena 213", color = 0xFF6B3A2E),
        ),
    )

    /** Un JSON para la ventana «Importar colecciones». */
    val jsonColecciones = """[
  { "id": "ghibli", "title": "Studio Ghibli",
    "folders": [ { "id": "peliculas", "title": "Películas", "coverEmoji": "🌿",
      "sources": [ { "provider": "tmdb", "tmdbSourceType": "COMPANY",
                     "tmdbId": 10342 } ] } ] },
  { "id": "nolan", "title": "Christopher Nolan", "folders": [ … ] }
]"""

    val descargas = VistaDescargasCine(
        listOf(
            DescargaCine("d1", "Oppenheimer", "1080p · 6,2 GB · Lista para ver sin internet", EstadoDescargaCine.Completa, 1f, tipo = "movie", idPadre = "oppenheimer", color = 0xFF5A3A2E),
            DescargaCine("d2", "The Last of Us · T1 E4", "4K · 9,8 GB · 64 % · 12,4 MB/s · quedan 6 min", EstadoDescargaCine.Bajando, 0.64f, tipo = "series", idPadre = tlou.id, color = 0xFF2E4A3A),
            DescargaCine("d3", "The Last of Us · T1 E5", "4K · 9,1 GB · En cola", EstadoDescargaCine.Pausada, 0f, tipo = "series", idPadre = tlou.id, color = 0xFF2E4A3A),
            DescargaCine("d4", "Arcane · T2 E1", "1080p · 1,9 GB · En pausa", EstadoDescargaCine.Pausada, 0f, tipo = "series", idPadre = "arcane", color = 0xFF2E3F6B),
        ),
        carpeta = "D:\\AIO\\Cine",
        carpetaEditable = true,
        usadoBytes = 27L * 1_073_741_824L,
        totalBytes = 70L * 1_073_741_824L,
    )

    val complementos = VistaComplementosCine(
        listOf(
            ComplementoCine("https://v3-cinemeta.strem.io/manifest.json", "Cinemeta", "3.0.13", activo = true, catalogos = 6, recursos = listOf("Catálogos", "Metadatos"), oficial = true),
            ComplementoCine("https://torrentio.strem.fun/manifest.json", "Torrentio", "0.0.15", activo = true, recursos = listOf("Streams"), configurable = true),
            ComplementoCine("https://opensubtitles-v3.strem.io/manifest.json", "OpenSubtitles v3", "1.0.4", activo = true, recursos = listOf("Subtítulos")),
            ComplementoCine("https://comet.elfhosted.com/manifest.json", "Comet", "2.1.0", activo = true, configurable = true),
            ComplementoCine("https://anime-kitsu.strem.fun/manifest.json", "Anime Kitsu", "0.0.9", activo = false, catalogos = 4, recursos = listOf("Catálogos")),
        ),
        listOf(
            RepositorioPluginsCine("https://ejemplo.invalid/a/manifest.json", "Repositorio A", 8, actualizado = "actualizado hoy"),
            RepositorioPluginsCine("https://ejemplo.invalid/b/manifest.json", "Repositorio B", 3, actualizado = "actualizado hace 2 días"),
        ),
        totalCatalogos = 16,
        etiquetas = listOf(com.aio.cine.EtiquetasStreamsCine("https://ejemplo.invalid/fusion-1.json", "Fusion 1", true), com.aio.cine.EtiquetasStreamsCine("https://ejemplo.invalid/fusion-2.json", "Fusion 2")),
    )

    /** Los 7 que se ven de la temporada 1 (tiene 9). */
    val episodios = listOf(
        "Futuro días" to 52, "Por la noche" to 58, "El camino" to 60, "Día uno" to 55, "Pantano" to 49, "El precio" to 63, "Convergencia" to 61,
    ).mapIndexed { i, (n, m) ->
        val colores = listOf(0xFF2E4A3A, 0xFF3A4A2E, 0xFF2E3A4A, 0xFF4A3A2E, 0xFF2E4A4A, 0xFF3A2E4A, 0xFF4A2E3A)
        EpisodioCine("${tlou.id}:1:${i + 1}", 1, i + 1, n, duracion = m, visto = i < 2, progreso = if (i == 2) 0.6f else null, color = colores[i])
    }

    val ficha = FichaCine(
        tlou, creditos = "Creador: Craig Mazin, Neil Druckmann", clasificacion = "D", fecha = "2023-", pais = "Estados Unidos", idioma = "Inglés",
        reparto = listOf(
            Triple("Pedro Pascal", "Joel", 0xFF4A3A2E), Triple("Bella Ramsey", "Ellie", 0xFF3A4A5A), Triple("Gabriel Luna", "Tommy", 0xFF2E4A3A),
            Triple("Anna Torv", "Tess", 0xFF5A3A4A), Triple("Nick Offerman", "Bill", 0xFF3A3A5A), Triple("Murray Bartlett", "Frank", 0xFF4A4A2E),
            Triple("Merle Dandridge", "Marlene", 0xFF2E3A4A),
        ).mapIndexed { i, (n, p, c) -> PersonaCine(n, p, color = c, id = "${100 + i}") },
        temporadas = listOf(1, 2), episodios = episodios + (1..7).map { EpisodioCine("${tlou.id}:2:$it", 2, it, "Episodio $it", duracion = 55) }, enBiblioteca = true,
        reanudar = SeguirViendoCine(tlou, "${tlou.id}:1:3", 1, 3, "El camino", "T1 E3 · faltan 24 min", 0.6f, 36 * 60_000L, 60 * 60_000L),
        trailers = listOf(TrailerCine("Tráiler oficial", "https://www.youtube.com/watch?v=uLtkt8BonwM")),
        cadenas = listOf(CompaniaCine("HBO", id = 49, esCadena = true)), productoras = listOf(CompaniaCine("PlayStation Productions", id = 125281), CompaniaCine("Naughty Dog", id = 120000)),
        masComoEsto = listOf("Chernobyl" to 0xFF4A4F5C, "Fallout" to 0xFF2E5F7A, "Station Eleven" to 0xFF5A2E6B, "The Walking Dead" to 0xFF6B3A2E, "Sweet Tooth" to 0xFF2E6B5A, "Black Summer" to 0xFF7A2E2E, "Kingdom" to 0xFF2E3F6B)
            .map { (n, c) -> t(n, "2021", "series", color = c) },
    )

    val fichaDune = FichaCine(
        dune, creditos = "Dirección: Denis Villeneuve", clasificacion = "B", fecha = "1 de marzo de 2024", pais = "Estados Unidos", idioma = "Inglés",
        reparto = listOf(PersonaCine("Timothée Chalamet", "Paul Atreides", color = 0xFF3A4A5A, id = "1190668"), PersonaCine("Zendaya", "Chani", color = 0xFF5A3A4A, id = "505710"), PersonaCine("Rebecca Ferguson", "Lady Jessica", color = 0xFF4A3A2E, id = "933238")),
        trailers = listOf(TrailerCine("Tráiler oficial", "https://www.youtube.com/watch?v=Way9Dexny3w")),
        productoras = listOf(CompaniaCine("Legendary Pictures", id = 923)), saga = "Dune (saga)", deLaSaga = listOf(t("Dune", "2021", color = 0xFF7A2E2E), dune),
        masComoEsto = populares.titulos.take(6),
    )

    val guia = listOf(AvisoPadresCine("Violencia", NivelAviso.Severo), AvisoPadresCine("Lenguaje inapropiado", NivelAviso.Severo), AvisoPadresCine("Escenas aterradoras", NivelAviso.Moderado), AvisoPadresCine("Alcohol/Drogas", NivelAviso.Leve))

    fun persona(p: PersonaCine) = VistaPaginaCine(
        EstadoCarga.Listo, p.papel, p.nombre, "Nació el 2 de abril de 1975 (51 años) • Santiago, Chile",
        "José Pedro Balmaceda Pascal es un actor chileno-estadounidense. Después de casi dos décadas de papeles pequeños en cine y televisión, saltó a la fama como Oberyn Martell en la cuarta temporada de «Game of Thrones».",
        filas = listOf(FilaCine("persona:movie", "Películas", titulos = populares.titulos), FilaCine("persona:series", "Series", titulos = ficha.masComoEsto)),
    )

    fun compania(k: CompaniaCine) = VistaPaginaCine(
        EstadoCarga.Listo, if (k.esCadena) "Cadena" else "Productora", k.nombre, "Nueva York · Estados Unidos",
        filas = listOf(FilaCine("compania:populares", "Series populares", titulos = ficha.masComoEsto), FilaCine("compania:mejores", "Mejor calificadas", titulos = populares.titulos)),
    )

    fun carpeta(id: String) = VistaPaginaCine(EstadoCarga.Listo, titulo = plataformas.carpetas.firstOrNull { it.id == id }?.titulo ?: id, filas = listOf(populares.copy(clave = "carpeta:1", titulo = "Películas"), FilaCine("carpeta:2", "Series", titulos = ficha.masComoEsto)))

    val fuentes = VistaFuentesCine(
        "The Last of Us", "T1 E3 · El camino", "Reanudar desde 36 min", carga = EstadoCarga.Listo,
        externoDisponible = true, logo = null,
        grupos = listOf(GrupoFuentesCine("torrentio", "Torrentio", 12), GrupoFuentesCine("comet", "Comet", 5), GrupoFuentesCine("plugins", "Plugins", 4), GrupoFuentesCine("jellyfin", "Jellyfin", 1), GrupoFuentesCine("usenet", "Usenet", 2)),
        fuentes = listOf(
            FuenteCine(0, "Torrentio", "[RD+] Torrentio\n4K DV | HDR", "The.Last.of.Us.S01E03.2160p.WEB-DL.DV.HDR.DDP5.1.Atmos\n👤 412 💾 18.4 GB ⚙️ TorrentGalaxy\n🌐 Latino / Inglés / Francés", listOf("4K", "DV", "HDR10", "Atmos"), grupo = "torrentio", archivo = "The.Last.of.Us.S01E03.2160p.WEB-DL.DV.HDR.DDP5.1.Atmos", tamano = "18,4 GB", semillas = "412 semillas", destacadas = listOf("RD+ en caché")),
            FuenteCine(1, "Torrentio", "[RD+] Torrentio\n1080p", "The.Last.of.Us.S01E03.1080p.WEB-DL.x265.10bit\n👤 1280 💾 2.1 GB ⚙️ RARBG", listOf("1080p", "HEVC"), grupo = "torrentio", archivo = "The.Last.of.Us.S01E03.1080p.WEB-DL.x265.10bit", tamano = "2,1 GB", semillas = "1 280 semillas", destacadas = listOf("RD+ en caché")),
            FuenteCine(2, "Comet", "Comet 4K", null, listOf("4K", "HDR10", "REMUX"), grupo = "comet", archivo = "The Last of Us S01E03 2160p REMUX", tamano = "41,8 GB", semillas = "96 semillas"),
            FuenteCine(3, "Plugin · Repositorio A", "Fuente directa · 1080p", null, listOf("1080p"), conEnlace = true, grupo = "plugins", archivo = "Fuente directa · 1080p", destacadas = listOf("HTTP")),
            FuenteCine(4, "Jellyfin · Casa", "Servidor local · 1080p · H.264", null, listOf("1080p", "Local"), grupo = "jellyfin", archivo = "Servidor local · 1080p · H.264", tamano = "3,0 GB", destacadas = listOf("Tu servidor")),
            FuenteCine(5, "Usenet", "The.Last.of.Us.S01E03.720p.WEB", null, listOf("720p"), grupo = "usenet", archivo = "The.Last.of.Us.S01E03.720p.WEB", tamano = "1,2 GB", destacadas = listOf("Usenet")),
        ),
        duracion = "1 h 0 min",
        pendientes = 2,
    )
}

/**
 * Motor de Cine de ejemplo ([MuestraCine]), para las capturas y las pruebas. Anota lo que se le
 * pide (para revisar la navegación y las reglas de reproducción).
 */
class MotorCineMuestra(
    /** Las capturas le ponen aquí imágenes a los títulos, las carpetas y las personas. */
    private val vestir: Vestir = Vestir(),
    override val fuentesCalendario: FuentesCalendario = SinFuentesCalendario,
) : MotorCine {
    /** Le cambia las imágenes a lo de ejemplo. */
    open class Vestir {
        open fun titulo(t: TituloCine): TituloCine = t
        open fun carpeta(c: CarpetaCine): CarpetaCine = c
        open fun persona(p: PersonaCine): PersonaCine = p
        open fun episodio(e: EpisodioCine): EpisodioCine = e
        fun fila(f: FilaCine) = f.copy(titulos = f.titulos.map(::titulo), carpetas = f.carpetas.map(::carpeta))
        fun seguir(s: SeguirViendoCine) = s.copy(titulo = titulo(s.titulo))
        fun pagina(v: VistaPaginaCine) = v.copy(filas = v.filas.map(::fila))
    }

    val pedidos = mutableListOf<String>()
    private var siguiente = 1L
    /** Si es true, pedir fuentes pasa directo al reproductor (como «Reutilizar el último enlace»). */
    var directoAlReproductor = false
    private val pendientes = mutableSetOf<Long>()

    /** El Inicio (las pruebas lo cambian: sin complementos, cargando…). */
    var inicio by mutableStateOf(MuestraCine.inicio)
    private val biblioteca = mutableSetOf(MuestraCine.tlou.id)
    @Composable override fun vistaInicio() = androidx.compose.runtime.remember(inicio) { inicio.copy(seguirViendo = inicio.seguirViendo.map(vestir::seguir), filas = inicio.filas.map(vestir::fila)) }
    @Composable override fun vistaBuscar(texto: String) = androidx.compose.runtime.remember(texto, recientes) { MuestraCine.buscar(texto).let { v -> v.copy(filas = v.filas.map(vestir::fila), personas = v.personas.map(vestir::persona), recientes = recientes) } }
    /** Como los complementos de verdad: al buscar no vienen los géneros ni la calificación; llegan al leerlos. */
    @Composable override fun conDatos(titulos: List<TituloCine>, leer: Boolean) = androidx.compose.runtime.remember(titulos, leer) {
        if (leer) pedidos += "datos:${titulos.size}"
        com.aio.cine.DatosResultados(if (leer) titulos.map(MuestraCine::conDatos) else titulos)
    }
    @Composable override fun detalle(titulo: TituloCine) = androidx.compose.runtime.remember(titulo) { MuestraCine.conDatos(titulo).let { if (it.nombre == "Dune") it.copy(duracion = "155 min", descripcion = "Paul Atreides viaja al planeta más peligroso del universo para asegurar el futuro de su familia y de su gente.") else it } }
    @Composable override fun vistaDescubrir() = androidx.compose.runtime.remember(genero) { MuestraCine.descubrir.copy(titulos = MuestraCine.descubrir.titulos.map(vestir::titulo), genero = genero) }
    @Composable override fun vistaBiblioteca() = androidx.compose.runtime.remember { MuestraCine.biblioteca.copy(titulos = MuestraCine.biblioteca.titulos.map(vestir::titulo)) }
    @Composable override fun vistaPersona(persona: PersonaCine) = androidx.compose.runtime.remember(persona) { vestir.pagina(MuestraCine.persona(persona)).copy(foto = vestir.persona(persona).foto) }
    @Composable override fun vistaCompania(compania: CompaniaCine) = androidx.compose.runtime.remember(compania) { vestir.pagina(MuestraCine.compania(compania)) }
    @Composable override fun vistaCarpeta(coleccion: String, carpeta: String) = androidx.compose.runtime.remember(carpeta) { vestir.pagina(MuestraCine.carpeta(carpeta)) }
    @Composable override fun guiaParaPadres(tipo: String, id: String) = MuestraCine.guia
    var recientes by mutableStateOf(MuestraCine.recientes)
    var genero by mutableStateOf<String?>(null)
    @Composable override fun vistaColecciones() = MuestraCine.colecciones
    @Composable override fun vistaDescargas() = MuestraCine.descargas
    private var complementos by mutableStateOf(MuestraCine.complementos)
    @Composable override fun vistaComplementos() = complementos
    @Composable override fun vistaFicha(tipo: String, id: String) = androidx.compose.runtime.remember(tipo, id) {
        val f = if (tipo == "movie") MuestraCine.fichaDune else MuestraCine.ficha
        VistaFichaCine(
            EstadoCarga.Listo,
            f.copy(
                titulo = vestir.titulo(f.titulo), reparto = f.reparto.map(vestir::persona), episodios = f.episodios.map(vestir::episodio), masComoEsto = f.masComoEsto.map(vestir::titulo),
                deLaSaga = f.deLaSaga.map(vestir::titulo), reanudar = f.reanudar?.let(vestir::seguir),
            ),
        )
    }

    // Configuración › Cine: unas filas de ejemplo de cada tipo, que sí cambian
    var negrita by mutableStateOf(false)
    var tipografia by mutableStateOf(0)
    var nombreCatalogo by mutableStateOf("Popular")
    /** Cinemeta y un complemento de plataformas de streaming con sus carpetas (Configuración › Cine › Catálogos). */
    private var catalogos by mutableStateOf(catalogosDeMuestra())
    val estadoCatalogos = com.aio.cine.EstadoCatalogos()
    private val accionesCatalogos = object : com.aio.cine.AccionesCatalogos {
        override fun activar(claves: Set<String>, activo: Boolean) { pedidos += "catalogos:${claves.size}:$activo"; catalogos = catalogos.map { if (it.clave in claves) it.copy(activo = activo) else it } }
        override fun ordenar(claves: List<String>) { pedidos += "ordenar"; catalogos = claves.map { c -> catalogos.first { it.clave == c } } }
        override fun renombrar(clave: String, nombre: String) { catalogos = catalogos.map { if (it.clave == clave) it.copy(titulo = nombre, renombrado = true) else it } }
        override fun verCarpeta(clave: String, carpeta: String, visible: Boolean) {
            catalogos = catalogos.map { c -> if (c.clave == clave) c.copy(carpetas = c.carpetas.map { if (it.id == carpeta) it.copy(visible = visible) else it }) else c }
        }
    }

    @Composable
    override fun cuentaNuvio() = com.aio.cine.GrupoCineAjustes(
        "Cuenta de Nuvio",
        listOf(com.aio.cine.FilaPanel("s:nuvio", "Cuenta de Nuvio", "Tus complementos, ajustes, biblioteca y avance de Nuvio, también aquí.", "Sin cuenta") { emptyList() }),
    )

    @Composable
    override fun ajustes(pagina: com.aio.cine.PaginaCine): List<com.aio.cine.GrupoCineAjustes> = when (pagina) {
        com.aio.cine.PaginaCine.Fuentes -> com.aio.asistente.gruposDeEleccion(eleccion, ::elegir)
        com.aio.cine.PaginaCine.VistaPrevia -> com.aio.cine.gruposDeVistaPrevia(servicios ?: com.aio.cine.ServiciosCine(), "español latino")
        com.aio.cine.PaginaCine.Idiomas -> listOf(
            com.aio.cine.GrupoCineAjustes(
                "Letra",
                listOf(
                    com.aio.cine.FilaOpciones("fuente", "Tipografía", "Las importadas se guardan en tu PC", listOf("Predeterminada", "Atkinson", "Comic Neue"), tipografia) { tipografia = it; pedidos += "fuente:$it" },
                    com.aio.cine.FilaInterruptor("negrita", "Negrita", "", negrita) { negrita = it; pedidos += "negrita:$it" },
                    com.aio.cine.FilaTexto("nombre", "Nombre del catálogo", "", nombreCatalogo) { nombreCatalogo = it },
                    com.aio.cine.FilaBoton("borrar", "Restablecer la apariencia", "", "Restablecer", confirmar = "Se pierde la apariencia actual.") { pedidos += "restablecer" },
                ),
            ),
        )
        com.aio.cine.PaginaCine.Complementos -> listOf(com.aio.cine.grupoDeComplementos(vistaComplementos().complementos, this))
        com.aio.cine.PaginaCine.Catalogos -> com.aio.cine.gruposDeCatalogos(
            catalogos, vistaComplementos().complementos.map { com.aio.cine.OrigenCatalogos(it.url, it.nombre, "Está desactivado. Actívalo en Configuración › Cine › Complementos".takeIf { _ -> !it.activo }, estado = "Desactivado") }, estadoCatalogos, accionesCatalogos,
        )
        else -> emptyList()
    }

    val ordenCatalogos: List<String> get() = catalogos.map { it.clave }
    fun urls(): List<String> = complementos.complementos.map { it.url }
    val catalogosActivos: List<String> get() = catalogos.filter { it.activo }.map { it.clave }

    override var eleccion by mutableStateOf(com.aio.cine.reproductor.EleccionCine())
        private set
    override fun elegir(e: com.aio.cine.reproductor.EleccionCine) {
        eleccion = e
    }
    /** El tráiler que da a las tarjetas del Inicio (las pruebas ponen uno). */
    var trailer: (TituloCine) -> String? = { null }
    var video: () -> com.aio.cine.VideoTarjeta? = { null }
    override suspend fun trailerCorto(titulo: TituloCine) = trailer(titulo)?.let { com.aio.cine.TrailerCorto(it) }
    override fun videoDeTarjeta() = video()
    override fun videoDeJuego() = video()

    override fun videoDePrueba(): Long { pedidos += "videoDePrueba"; return siguiente++ }

    override fun instalarCinemeta() { pedidos += "cinemeta" }
    override fun guardarBusqueda(texto: String) { pedidos += "guardar:$texto" }
    override fun borrarBusquedas() { pedidos += "borrarBusquedas"; recientes = emptyList() }
    override fun elegirTipoDescubrir(tipo: String) { pedidos += "descubrir:$tipo" }
    override fun elegirCatalogoDescubrir(clave: String) { pedidos += "descubrirCatalogo:$clave" }
    override fun elegirGeneroDescubrir(genero: String?) { pedidos += "descubrirGenero:$genero"; this.genero = genero }
    override fun masDeDescubrir() { pedidos += "masDescubrir" }
    override fun masDeFila(clave: String) { pedidos += "mas:$clave" }
    override fun quitarDeSeguirViendo(s: SeguirViendoCine) { pedidos += "quitarSeguir:${s.videoId}"; inicio = inicio.copy(seguirViendo = inicio.seguirViendo.filterNot { it.videoId == s.videoId }) }
    override fun enBiblioteca(titulo: TituloCine) = titulo.id in biblioteca
    override fun marcarVistos(titulo: TituloCine, episodios: List<EpisodioCine>, vistos: Boolean) { pedidos += "vistos:${episodios.size}:$vistos" }
    override fun alternarBiblioteca(titulo: TituloCine) { pedidos += "biblioteca:${titulo.id}"; if (!biblioteca.remove(titulo.id)) biblioteca += titulo.id }
    override fun reproducirTrailer(trailer: com.aio.cine.TrailerCine) { pedidos += "trailer:${trailer.url}" }
    @Composable override fun comentarios(tipo: String, id: String): List<com.aio.cine.ComentarioCine>? = null
    override fun cambiarOrigenBiblioteca(origen: OrigenBiblioteca) { pedidos += "origen:$origen" }
    override fun cambiarEstadoBiblioteca(titulo: TituloCine, estado: com.aio.cine.EstadoBiblioteca) { pedidos += "estado:${titulo.id}:$estado" }
    override fun alternarVisto(titulo: TituloCine, episodio: EpisodioCine?) { pedidos += "visto:${titulo.id}" }
    // válido y, de ejemplo, cómo se ve un aviso
    override fun revisarColecciones(json: String) = if (json.isBlank()) RevisionColecciones(false, error = "Vacío")
    else RevisionColecciones(true, 2, 3, "Ejemplo de aviso: «La colección \"nolan\" tiene el título vacío.» El aviso dice qué colección o carpeta corregir antes de importar.")
    override fun importarColecciones(json: String): String? { pedidos += "importar"; return null }
    override fun exportarColecciones() = "[]"
    override fun quitarColeccion(id: String) { pedidos += "quitarColeccion:$id" }
    override fun pausarDescarga(id: String) { pedidos += "pausar:$id" }
    override fun reanudarDescarga(id: String) { pedidos += "reanudar:$id" }
    override fun eliminarDescarga(id: String) { pedidos += "eliminar:$id" }
    override suspend fun instalarComplemento(url: String): String? { pedidos += "instalar:$url"; return null }
    override fun quitarComplemento(url: String) { pedidos += "quitar:$url" }
    override fun activarComplemento(url: String, activo: Boolean) { pedidos += "activar:$url:$activo"; complementos = complementos.copy(complementos = complementos.complementos.map { if (it.url == url) it.copy(activo = activo) else it }) }
    override fun moverComplemento(desde: Int, hasta: Int) { pedidos += "mover:$desde:$hasta"; complementos = complementos.copy(complementos = complementos.complementos.toMutableList().apply { add(hasta, removeAt(desde)) }) }
    override fun actualizarComplemento(url: String) { pedidos += "actualizar:$url" }
    override fun paginaConfiguracion(url: String): String? = null
    override suspend fun instalarRepositorioPlugins(url: String): String? = null
    override fun quitarRepositorioPlugins(url: String) {}
    override fun actualizarRepositorioPlugins(url: String) { pedidos += "actualizarRepo:$url" }
    override fun activarPlugins(activos: Boolean) {}
    override fun agruparPorRepositorio(activo: Boolean) { pedidos += "agrupar:$activo" }
    override suspend fun probarProveedor(id: String) = "Encontró 3 streams."
    override suspend fun importarEtiquetas(url: String): String? { pedidos += "etiquetas:$url"; return null }
    override fun quitarEtiquetas(url: String) {}
    override fun activarEtiquetas(url: String) {}
    override fun importarTipografia(nombre: String, bytes: ByteArray): String? = null

    override fun pedirFuentes(pedido: PedidoReproduccion): Long {
        val c = siguiente++
        pedidos += "fuentes:${pedido.titulo.id}" + (pedido.episodio?.let { ":${it.temporada}x${it.episodio}" } ?: "") + (pedido.objetivo?.let { ":${it.nombre}" } ?: "")
        if (directoAlReproductor) pendientes += c
        return c
    }

    override fun reproducirDescarga(id: String): Long? { pedidos += "verDescarga:$id"; return siguiente++ }

    /** Lo que responden los complementos (las pruebas lo cambian, como cuando llegan más). */
    var fuentes by mutableStateOf(MuestraCine.fuentes)

    @Composable
    override fun Fuentes(clave: Long, navegacion: NavegacionCine, contenido: @Composable (VistaFuentesCine, AccionesFuentesCine) -> Unit) {
        if (clave in pendientes) {
            androidx.compose.runtime.LaunchedEffect(clave) { pendientes -= clave; navegacion.reemplazarPorReproductor(siguiente++) }
        }
        contenido(fuentes.copy(fondo = vestir.titulo(MuestraCine.tlou).fondo), AccionesFuentesCine(
            alElegir = { f -> pedidos += "elegir:${f.id}"; navegacion.abrirReproductor(siguiente++) },
            alFiltrar = { pedidos += "filtrar:$it" },
            alRecargar = { pedidos += "recargar" },
            alVolver = { navegacion.volver() },
        ))
    }

    /** La navegación del reproductor que está compuesto (para simular la imagen en imagen). */
    private var navegacionReproductor: NavegacionCine? = null
    /** La navegación que le dio Cine al reproductor abierto (las pruebas simulan con ella lo que haría el motor de verdad). */
    fun navegacionDelReproductor(): NavegacionCine? = navegacionReproductor
    var enPip by mutableStateOf(false)
    /** Lo último que AIO pidió dibujar como «mantener» sobre el video (null: nada). */
    var mantenidoIndicado: com.aio.entrada.Mantenido? = null
        private set

    @Composable
    override fun Reproductor(clave: Long, navegacion: NavegacionCine) {
        androidx.compose.runtime.SideEffect { navegacionReproductor = navegacion }
        androidx.compose.runtime.DisposableEffect(clave) {
            onDispose { navegacionReproductor = null; enPip = false; opciones = false }
        }
        Box(Modifier.fillMaxSize())
    }

    override val enImagenEnImagen: Boolean get() = enPip
    /** La película de la ventanita está en pausa (lo ponen las pruebas). */
    @Volatile var ventanitaEnPausa = false
    override val corriendoEnVentanita: Boolean get() = enPip && !ventanitaEnPausa
    override val admiteImagenEnImagen: Boolean get() = true
    override fun alternarImagenEnImagen(): Boolean {
        val n = navegacionReproductor ?: return false
        enPip = !enPip
        pedidos += "pip:$enPip"
        n.imagenEnImagen(enPip)
        return true
    }

    override fun indicarMantener(m: com.aio.entrada.Mantenido?) { mantenidoIndicado = m }

    /** Lo último que AIO pidió mostrar de las descargas sobre el video (null: nada). */
    var descargaMostrada: com.aio.cine.DescargaEnPelicula? = null
        private set
    override fun mostrarDescarga(d: com.aio.cine.DescargaEnPelicula?) { descargaMostrada = d }

    private var volumen = 1f
    override fun cambiarVolumen(paso: Int): Float? {
        if (navegacionReproductor == null) return null
        volumen = (volumen + 0.05f * paso).coerceIn(0f, 2f)
        pedidos += "volumen:${Math.round(volumen * 100)}"
        return volumen
    }

    override fun ordenReproductor(orden: OrdenReproductor): Boolean {
        pedidos += "orden:$orden"
        when (orden) {
            OrdenReproductor.CerrarPanel -> opciones = false
            OrdenReproductor.Salir -> return false
            OrdenReproductor.OpcionesVentanita -> opciones = !opciones
        }
        return true
    }

    private var opciones by mutableStateOf(false)
    override val opcionesVentanita: Boolean get() = opciones
    /** Los botones que le llegaron al reproductor («A:Pulsar»). */
    val botones = mutableListOf<String>()
    override fun botonReproductor(e: com.aio.entrada.EventoEntrada) { botones += "${e.boton}:${e.tipo}" }
    var servicios: ServiciosCine? = null
    override fun conectar(servicios: ServiciosCine) { this.servicios = servicios }
    override fun soltar(pantalla: PantallaCine) { pedidos += "soltar:$pantalla" }
}

/** Un Calendario sin de dónde sacar fechas (las pruebas que lo revisan ponen las suyas). */
object SinFuentesCalendario : FuentesCalendario {
    override val hayTmdb get() = false
    override suspend fun tmdb(ruta: String, consulta: Map<String, String>): String = throw com.aio.cine.calendario.FalloFuente(com.aio.cine.calendario.MotivoFallo.NoEncontrado)
    override suspend fun tvmaze(ruta: String): String = throw com.aio.cine.calendario.FalloFuente(com.aio.cine.calendario.MotivoFallo.NoEncontrado)
    override suspend fun trakt(ruta: String): String? = null
    override suspend fun idTmdb(id: String, serie: Boolean): Int? = null
    override suspend fun idImdb(tmdb: Int, serie: Boolean): String? = null
    override suspend fun automaticos(): List<Seguido> = emptyList()
}


private fun catalogosDeMuestra(): List<com.aio.cine.CatalogoCine> {
    val cinemeta = "https://v3-cinemeta.strem.io/manifest.json"
    val plataformas = "https://plataformas.example/manifest.json"
    fun de(origen: String, nombre: String, clave: String, titulo: String, tipo: String, activo: Boolean, carpeta: String? = null, dentro: String = titulo) =
        com.aio.cine.CatalogoCine("$clave:$tipo", "$titulo - ${if (tipo == "movie") "Películas" else "Series"}", tipo, origen, nombre, carpeta, dentro, activo)
    return listOf("movie", "series").map { de(cinemeta, "Cinemeta", "top", "Popular", it, true) } +
        listOf("Netflix" to "nfx", "Disney+" to "dnp", "HBO Max" to "hbm", "Prime Video" to "amp").flatMap { (p, id) ->
            listOf("Populares", "Estrenos").flatMap { n -> listOf("movie", "series").map { t -> de(plataformas, "Catálogos de streaming", "$id.$n", "$p · $n", t, p == "Netflix" && n == "Populares", p, n) } }
        } + de(plataformas, "Catálogos de streaming", "tendencias", "Tendencias de la semana", "movie", false)
}
