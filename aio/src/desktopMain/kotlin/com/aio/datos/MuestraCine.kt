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

/**
 * Lo que muestran las ilustraciones de Cine (CineInicio, CineFicha, CineFuentes…). Solo para las capturas de prueba
 * y las pruebas: en la app real Cine siempre muestra lo de Nuvio (MotorCineNuvio), aunque esté vacío.
 */
object MuestraCine {
    private fun t(nombre: String, anio: String = "2024", tipo: String = "movie", cal: String? = null) =
        TituloCine(id = "tt" + nombre.hashCode().toUInt().toString(), tipo = tipo, nombre = nombre, anio = anio, calificacion = cal)

    val dune = TituloCine(
        id = "tt15239678", tipo = "movie", nombre = "Dune: Parte Dos", anio = "2024", duracion = "2 h 46 min",
        generos = listOf("Ciencia ficción"), calificacion = "8.5",
        descripcion = "Paul Atreides se une a Chani y los Fremen en su guerra de venganza contra quienes destruyeron a su familia.",
    )

    val tlou = TituloCine(id = "tt3581920", tipo = "series", nombre = "The Last of Us", anio = "2023", calificacion = "8.6",
        descripcion = "Joel y Ellie, un dúo conectado por la dureza del mundo en el que viven, se ven obligados a soportar circunstancias brutales y asesinos despiadados en un viaje por Estados Unidos.")

    val seguirViendo = listOf(
        SeguirViendoCine(tlou, "tt3581920:2:3", 2, 3, null, "T2 E3 · faltan 24 min", 0.6f, 36 * 60_000L, 60 * 60_000L),
        SeguirViendoCine(t("Oppenheimer", "2023"), "oppenheimer", null, null, null, "Faltan 1 h 12 min", 0.4f, 0, 0),
        SeguirViendoCine(t("Shōgun", tipo = "series"), "shogun:1:6", 1, 6, null, "T1 E6 · faltan 41 min", 0.15f, 0, 0),
        SeguirViendoCine(t("Arcane", tipo = "series"), "arcane:2:1", 2, 1, null, "T2 E1 · siguiente", 0f, 0, 0),
        SeguirViendoCine(t("Interestelar", "2014"), "interestelar", null, null, null, "Faltan 18 min", 0.88f, 0, 0),
        SeguirViendoCine(t("Severance", tipo = "series"), "severance:2:2", 2, 2, null, "T2 E2", 0.05f, 0, 0),
    )

    val populares = FilaCine(
        "cinemeta:movie:top", "Populares · Películas", "Películas", "Cinemeta",
        listOf("Gladiator II", "Wicked", "Deadpool y Wolverine", "Alien: Romulus", "Furiosa", "Civil War", "Godzilla x Kong", "Kung Fu Panda 4", "Twisters", "Inside Out 2")
            .map { t(it, cal = if (it == "Deadpool y Wolverine") "7.7" else null) },
        total = 20,
    )

    val ghibli = FilaCine(
        "coleccion:ghibli", "Colección · Studio Ghibli", "", "",
        listOf("El viaje de Chihiro", "Mi vecino Totoro", "La princesa Mononoke", "El castillo ambulante", "Ponyo", "Nausicaä", "Kiki", "El niño y la garza", "Porco Rosso", "Arrietty")
            .map { t(it, "") },
        total = 12,
    )

    val inicio = VistaInicioCine(EstadoCarga.Listo, listOf(dune), seguirViendo, listOf(populares, ghibli))

    fun buscar(texto: String) = if (texto.isBlank()) VistaBuscarCine(texto, EstadoCarga.Vacio, recientes = listOf("arcane", "studio ghibli", "tom hanks", "severance"))
    else VistaBuscarCine(
        texto, EstadoCarga.Listo,
        listOf(
            FilaCine("buscar:movie", "Películas", "Películas", "Cinemeta", listOf(t("Dune", "2021"), dune, t("Dune (1984)", "1984"), t("Dunkerque", "2017"), t("Duna de Jodorowsky", "2013")), total = 8),
            FilaCine("buscar:series", "Series", "Series", "Cinemeta", listOf(t("Dune: Prophecy", tipo = "series"), t("Frank Herbert's Dune", "2000", "series"), t("Children of Dune", "2003", "series"), t("Dune Drifter", "2020", "series"))),
        ),
    )

    val biblioteca = VistaBibliotecaCine(
        EstadoCarga.Listo,
        secciones = listOf(
            FilaCine("lib:series", "Series", "", "", listOf("Arcane", "Shōgun", "The Last of Us", "Severance", "Fallout", "Andor", "Chernobyl", "The Bear", "Dark").map { t(it, "", "series") }),
            FilaCine("lib:movie", "Películas", "", "", listOf("Interestelar" to "2014", "Oppenheimer" to "2023", "Blade Runner 2049" to "2017", "Parásitos" to "2019", "Her" to "2013", "Whiplash" to "2014").map { (n, a) -> t(n, a) }),
        ),
    )

    val colecciones = VistaColeccionesCine(
        listOf(
            ColeccionCine("ghibli", "Studio Ghibli", 12, "🌿", forma = "Póster"),
            ColeccionCine("marvel", "Marvel", 4, "🦸", forma = "Panorámico"),
            ColeccionCine("terror", "Noches de terror", 3, "🎃", forma = "Póster"),
            ColeccionCine("nolan", "Christopher Nolan", 1, "🎬", forma = "TMDB Director"),
            ColeccionCine("netflix", "Originales de Netflix", 1, "📺", forma = "Pestañas"),
        ),
    )

    val descargas = VistaDescargasCine(
        listOf(
            DescargaCine("d1", "Oppenheimer", "1080p · 6,2 GB · Lista para ver sin internet", EstadoDescargaCine.Completa, 1f, tipo = "movie", idPadre = "oppenheimer"),
            DescargaCine("d2", "The Last of Us · T1 E4", "4K · 9,8 GB · 64 % · 12,4 MB/s · quedan 6 min", EstadoDescargaCine.Bajando, 0.64f, tipo = "series", idPadre = tlou.id),
            DescargaCine("d3", "The Last of Us · T1 E5", "4K · 9,1 GB · En cola", EstadoDescargaCine.Pausada, 0f, tipo = "series", idPadre = tlou.id),
            DescargaCine("d4", "Arcane · T2 E1", "1080p · 1,9 GB · En pausa", EstadoDescargaCine.Pausada, 0.3f, tipo = "series", idPadre = "arcane"),
        ),
        carpeta = "D:\\AIO\\Cine",
    )

    val complementos = VistaComplementosCine(
        listOf(
            ComplementoCine("https://v3-cinemeta.strem.io/manifest.json", "Cinemeta", "3.0.13", activo = true, catalogos = 6, recursos = listOf("Catálogos", "Metadatos")),
            ComplementoCine("https://torrentio.strem.fun/manifest.json", "Torrentio", "0.0.15", activo = true, recursos = listOf("Streams"), configurable = true),
            ComplementoCine("https://opensubtitles-v3.strem.io/manifest.json", "OpenSubtitles v3", "1.0.4", activo = true, recursos = listOf("Subtítulos")),
            ComplementoCine("https://comet.elfhosted.com/manifest.json", "Comet", "2.1.0", activo = true, recursos = listOf("Streams"), configurable = true),
            ComplementoCine("https://anime-kitsu.strem.fun/manifest.json", "Anime Kitsu", "0.0.9", activo = false, catalogos = 4, recursos = listOf("Catálogos")),
        ),
        listOf(
            RepositorioPluginsCine("https://ejemplo.invalid/a/manifest.json", "Repositorio A", 8),
            RepositorioPluginsCine("https://ejemplo.invalid/b/manifest.json", "Repositorio B", 3),
        ),
    )

    val episodios = listOf(
        "Futuro días" to 52, "Por la noche" to 58, "El camino" to 60, "Día uno" to 55, "Pantano" to 49, "El precio" to 63,
        "Convergencia" to 61, "Cuando estamos necesitados" to 52, "Busca la luz" to 43,
    ).mapIndexed { i, (n, m) -> EpisodioCine("${tlou.id}:1:${i + 1}", 1, i + 1, n, duracion = m, visto = i < 2, progreso = if (i == 2) 0.6f else null) }

    val ficha = FichaCine(
        tlou, "Serie · 2023 · HBO · 2 temporadas",
        listOf("IMDb" to "8.6", "TMDB" to "86 %", "RT" to "96 %"),
        listOf("Pedro Pascal" to "Joel", "Bella Ramsey" to "Ellie", "Gabriel Luna" to "Tommy", "Anna Torv" to "Tess", "Nick Offerman" to "Bill").map { (n, p) -> PersonaCine(n, p) },
        listOf(1, 2), episodios, enBiblioteca = true,
        reanudar = SeguirViendoCine(tlou, "${tlou.id}:1:3", 1, 3, "El camino", "T1 E3 · faltan 24 min", 0.6f, 36 * 60_000L, 60 * 60_000L),
        conTrailer = true,
    )

    val fuentes = VistaFuentesCine(
        "The Last of Us", "T1 E3 · El camino", "Reanudar desde 36 min", carga = EstadoCarga.Listo,
        grupos = listOf(GrupoFuentesCine("torrentio", "Torrentio", 12), GrupoFuentesCine("comet", "Comet", 5), GrupoFuentesCine("plugins", "Plugins", 4), GrupoFuentesCine("jellyfin", "Jellyfin", 1), GrupoFuentesCine("usenet", "Usenet", 2)),
        fuentes = listOf(
            FuenteCine(0, "Torrentio", "Torrentio 4K", "The.Last.of.Us.S01E03.2160p.WEB-DL.DV.HDR.DDP5.1.Atmos\n18,4 GB · 412 semillas", listOf("4K", "DV", "HDR10", "Atmos", "RD+ en caché")),
            FuenteCine(1, "Torrentio", "Torrentio 1080p", "The.Last.of.Us.S01E03.1080p.WEB-DL.x265.10bit\n2,1 GB · 1 280 semillas", listOf("1080p", "HEVC", "RD+ en caché")),
            FuenteCine(2, "Comet", "Comet 4K", "The Last of Us S01E03 2160p REMUX\n41,8 GB · 96 semillas", listOf("4K", "HDR10", "REMUX")),
            FuenteCine(3, "Plugin · Repositorio A", "Fuente directa · 1080p", null, listOf("1080p", "HTTP"), conEnlace = true),
            FuenteCine(4, "Jellyfin · Casa", "Servidor local · 1080p · H.264", "3,0 GB", listOf("1080p", "Local")),
            FuenteCine(5, "Usenet", "The.Last.of.Us.S01E03.720p.WEB", "1,2 GB", listOf("720p", "Usenet")),
        ),
    )
}

/**
 * Motor de Cine con lo de las ilustraciones ([MuestraCine]), para las capturas y las pruebas. Anota lo que se le
 * pide (para revisar la navegación y las reglas de reproducción).
 */
class MotorCineMuestra : MotorCine {
    val pedidos = mutableListOf<String>()
    var menuAbierto by mutableStateOf(false)
    private var siguiente = 1L
    /** Si es true, pedir fuentes pasa directo al reproductor (como «Reutilizar el último enlace»). */
    var directoAlReproductor = false
    private val pendientes = mutableSetOf<Long>()

    @Composable override fun vistaInicio() = MuestraCine.inicio
    @Composable override fun vistaBuscar(texto: String) = MuestraCine.buscar(texto)
    @Composable override fun vistaBiblioteca() = MuestraCine.biblioteca
    @Composable override fun vistaColecciones() = MuestraCine.colecciones
    @Composable override fun vistaDescargas() = MuestraCine.descargas
    @Composable override fun vistaComplementos() = MuestraCine.complementos
    @Composable override fun vistaFicha(tipo: String, id: String) = VistaFichaCine(EstadoCarga.Listo, MuestraCine.ficha)
    @Composable override fun perfil() = "Sala"

    override fun instalarCinemeta() { pedidos += "cinemeta" }
    override fun alternarBiblioteca(titulo: TituloCine) { pedidos += "biblioteca:${titulo.id}" }
    override fun cambiarOrigenBiblioteca(origen: OrigenBiblioteca) { pedidos += "origen:$origen" }
    override fun alternarVisto(titulo: TituloCine, episodio: EpisodioCine?) { pedidos += "visto:${titulo.id}" }
    override fun revisarColecciones(json: String) = RevisionColecciones(json.isNotBlank(), 1, 1, if (json.isBlank()) "Vacío" else null)
    override fun importarColecciones(json: String): String? { pedidos += "importar"; return null }
    override fun exportarColecciones() = "[]"
    override fun quitarColeccion(id: String) { pedidos += "quitarColeccion:$id" }
    override fun pausarDescarga(id: String) { pedidos += "pausar:$id" }
    override fun reanudarDescarga(id: String) { pedidos += "reanudar:$id" }
    override fun eliminarDescarga(id: String) { pedidos += "eliminar:$id" }
    override suspend fun instalarComplemento(url: String): String? { pedidos += "instalar:$url"; return null }
    override fun quitarComplemento(url: String) { pedidos += "quitar:$url" }
    override fun activarComplemento(url: String, activo: Boolean) { pedidos += "activar:$url:$activo" }
    override fun moverComplemento(desde: Int, hasta: Int) { pedidos += "mover:$desde:$hasta" }
    override fun actualizarComplemento(url: String) { pedidos += "actualizar:$url" }
    override fun paginaConfiguracion(url: String): String? = null
    override suspend fun instalarRepositorioPlugins(url: String): String? = null
    override fun quitarRepositorioPlugins(url: String) {}
    override fun activarPlugins(activos: Boolean) {}

    override fun pedirFuentes(pedido: PedidoReproduccion): Long {
        val c = siguiente++
        pedidos += "fuentes:${pedido.titulo.id}" + (pedido.episodio?.let { ":${it.temporada}x${it.episodio}" } ?: "")
        if (directoAlReproductor) pendientes += c
        return c
    }

    override fun reproducirDescarga(id: String): Long? { pedidos += "verDescarga:$id"; return siguiente++ }

    @Composable
    override fun Fuentes(clave: Long, navegacion: NavegacionCine, contenido: @Composable (VistaFuentesCine, AccionesFuentesCine) -> Unit) {
        if (clave in pendientes) {
            androidx.compose.runtime.LaunchedEffect(clave) { pendientes -= clave; navegacion.reemplazarPorReproductor(siguiente++) }
        }
        contenido(MuestraCine.fuentes, AccionesFuentesCine(
            alElegir = { f -> pedidos += "elegir:${f.id}"; navegacion.abrirReproductor(siguiente++) },
            alFiltrar = { pedidos += "filtrar:$it" },
            alVolver = { navegacion.volver() },
        ))
    }

    @Composable
    override fun Reproductor(clave: Long, navegacion: NavegacionCine) {
        Box(Modifier.fillMaxSize())
    }

    override fun ordenReproductor(orden: OrdenReproductor): Boolean {
        pedidos += "orden:$orden"
        when (orden) {
            OrdenReproductor.MenuRapido -> menuAbierto = !menuAbierto
            OrdenReproductor.MenuCerrar -> menuAbierto = false
            OrdenReproductor.Salir -> return false
            else -> {}
        }
        return true
    }

    override val menuRapidoAbierto: Boolean get() = menuAbierto
    var servicios: ServiciosCine? = null
    override fun conectar(servicios: ServiciosCine) { this.servicios = servicios }
    override fun soltar(pantalla: PantallaCine) { pedidos += "soltar:$pantalla" }
}
