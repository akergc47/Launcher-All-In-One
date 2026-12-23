package com.aio.capturas

import com.aio.juegos.PaginaAnimacionInicio
import com.aio.juegos.PreferenciasJuegos
import com.aio.juegos.LosslessJuego
import com.aio.datos.MuestraAgregar
import com.aio.juegos.EstadoAgregar
import com.aio.juegos.AgregarJuegos
import com.aio.juegos.estadisticasDe
import com.aio.datos.MuestraEstadisticas
import com.aio.juegos.EstadoEstadisticas
import com.aio.juegos.EstadisticasJuegos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.datos.MuestraDescarga
import com.aio.datos.MuestraDescargas
import com.aio.datos.MuestraDescubrir
import com.aio.datos.MuestraJuegos
import com.aio.datos.MuestraFicha
import com.aio.juegos.AccionesDescubrir
import com.aio.juegos.AccionesPaginaFuente
import com.aio.juegos.AccionesVerMas
import com.aio.juegos.CategoriaDescubrir
import com.aio.juegos.EstadoPaginaFuente
import com.aio.juegos.FilasDescubrir
import com.aio.juegos.MenuVerMas
import com.aio.juegos.PaginaFuente
import com.aio.juegos.PanelFuente
import com.aio.juegos.PantallaDescubrir
import com.aio.juegos.PrecioEnTienda
import com.aio.juegos.RenglonPanel
import com.aio.juegos.TarjetaDescubrir
import com.aio.juegos.VerMasDescubrir
import com.aio.juegos.DescargaDescubrir
import com.aio.juegos.DescargasJuegos
import com.aio.juegos.EstadoDescargas
import com.aio.juegos.FiltroBusqueda
import com.aio.juegos.EstadoDescarga
import com.aio.juegos.EstadoDescubrir
import java.time.LocalDate
import com.aio.juegos.EstadoFicha
import com.aio.juegos.FichaJuego
import com.aio.juegos.PanelFicha
import com.aio.juegos.BibliotecaJuegos
import com.aio.juegos.EstadoBiblioteca
import com.aio.juegos.FiltroTienda
import com.aio.juegos.Mostrar
import com.aio.juegos.OrdenBiblioteca
import com.aio.juegos.PaginaJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.datos.MuestraCarrusel
import com.aio.inicio.InicioCarrusel
import com.aio.configuracion.AjustesApariencia
import com.aio.configuracion.Clave
import com.aio.configuracion.EstadoClave
import com.aio.configuracion.FuenteAjuste
import com.aio.configuracion.ServicioDescarga
import com.aio.configuracion.AjustesAlDescargar
import com.aio.configuracion.PaginaAjustes
import com.aio.configuracion.apartadoBiblioteca
import com.aio.configuracion.apartadoClaves
import com.aio.configuracion.apartadoEfecto
import com.aio.configuracion.apartadoFuentes
import com.aio.configuracion.apartadoSonidos
import com.aio.configuracion.ServicioClave
import com.aio.ui.EfectoCapas
import com.aio.ui.TinteCapas
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import com.aio.prueba.enHiloUi

/**
 * Captura cada pantalla de AIO al tamaño de su ilustración (densidad 1, como las referencias)
 * en build/aio-capturas/<Ilustración>.png, para compararla con diseno/referencias.
 */
class CapturasTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }

    private fun capturar(nombre: String, ancho: Int, alto: Int, contenido: @Composable () -> Unit) = enHiloUi {
        val registro = RegistroMedidas()
        val escena = ImageComposeScene(ancho, alto, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) { ConEstiloBase(contenido) }
        }
        try {
            // Primer cuadro y luego 740 ms después: las animaciones de enfoque ya terminaron y las que no paran
            // (fondos que se mueven) quedan en el mismo momento que en las referencias (Chrome a ~740 ms de cargar).
            // (las animaciones arrancan en el primer cuadro después de componer: por eso el cuadro de 1 ms)
            escena.render(0)
            escena.render(1_000_000L)
            val imagen = escena.render(741_000_000L)
            val png = imagen.encodeToData(EncodedImageFormat.PNG) ?: error("No se pudo codificar $nombre")
            File(salida, "$nombre.png").writeBytes(png.bytes)
            File(salida, "$nombre.medidas.json").writeText(registro.json())
        } finally {
            escena.close()
        }
    }

    /**
     * Para medir.py y comparar.py: las piezas en el lugar de la ilustración (con el panel de filtros abierto y el hueco
     * de la barra de antes, que ya no existe). Así se comprueba que portadas, ficha y panel miden lo mismo.
     */
    @Test fun inicioCarrusel() = capturar("InicioCarrusel", 1440, 810) {
        InicioCarrusel(
            MuestraCarrusel.juegos, MuestraCarrusel.enfocado, MuestraCarrusel.filtros,
            estado = com.aio.inicio.EstadoCarrusel(panelAbierto = true), animar = false, comoIlustracion = true,
        )
    }

    /**
     * Como se ve en la app: sin barra arriba (todo sube 50), el panel de filtros escondido y el carrusel a todo lo
     * ancho; y con el panel abierto (sale del botón de filtro, el carrusel se corre a la izquierda).
     */
    @Test fun inicioCarruselComoEnLaApp() {
        capturar("App_InicioCarrusel", 1440, 810) {
            InicioCarrusel(MuestraCarrusel.juegos, MuestraCarrusel.enfocado, MuestraCarrusel.filtros, animar = false)
        }
        capturar("App_InicioCarrusel_filtros", 1440, 810) {
            InicioCarrusel(
                MuestraCarrusel.juegos, MuestraCarrusel.enfocado, MuestraCarrusel.filtros,
                estado = com.aio.inicio.EstadoCarrusel(panelAbierto = true), animar = false,
            )
        }
        // en pantallas 16:10 (la Legion Go) el bloque del carrusel queda centrado en el alto que sobra
        capturar("App_InicioCarrusel_1610", 1440, 900) {
            InicioCarrusel(MuestraCarrusel.juegos, MuestraCarrusel.enfocado, MuestraCarrusel.filtros, animar = false)
        }
    }

    private fun apariencia(nombre: String, a: AjustesApariencia) =
        capturar(nombre, 1440, 810) { MarcoEn(PaginaAjustes.Efecto, apartadoEfecto(a), "efecto") }

    @Test fun ajustesApariencia() {
        apariencia("AjustesApariencia", AjustesApariencia())
        apariencia("AjustesApariencia__efecto1", AjustesApariencia(efecto = EfectoCapas.Desenfoque))
        apariencia("AjustesApariencia__efecto2", AjustesApariencia(efecto = EfectoCapas.Transparente))
        apariencia("AjustesApariencia__efecto3", AjustesApariencia(efecto = EfectoCapas.Solido))
        apariencia("AjustesApariencia__tinte1", AjustesApariencia(tinte = TinteCapas.ColorPrincipal))
        apariencia("AjustesApariencia__tinte2", AjustesApariencia(tinte = TinteCapas.Oscuro))
    }

    private val fuentes = apartadoFuentes(
        listOf(
            FuenteAjuste("1", "Mi fuente 1", "https://ejemplo.com/fuente-1.json", "2 431 juegos · hace 3 h"),
            FuenteAjuste("2", "Mi fuente 2", "D:\\AIO\\Juegos\\fuentes\\mi-lista.json", "812 juegos · hace 1 día"),
            FuenteAjuste("3", "Fuente de prueba", "https://ejemplo.org/lista.json", "No se pudo leer", error = true),
        ),
        listOf(
            ServicioDescarga(ServicioClave.TorBox, "TO", "TorBox", true, "descargas en la nube"),
            ServicioDescarga(ServicioClave.RealDebrid, "RE", "Real-Debrid", false, ""),
            ServicioDescarga(ServicioClave.AllDebrid, "AL", "AllDebrid", false, ""),
        ),
        AjustesAlDescargar("D:\\AIO\\Juegos", 2, true),
    )

    @Test fun ajustesFuentes() {
        capturar("AjustesFuentes", 1440, 810) { MarcoEn(PaginaAjustes.Fuentes, fuentes, "fuente:1") }
        capturar("AjustesFuentes__panel", 1440, 810) { MarcoEn(PaginaAjustes.Fuentes, fuentes, "fuente:3", panel = true) }
        capturar("AjustesFuentes__agregar", 1440, 810) { MarcoEn(PaginaAjustes.Fuentes, fuentes, "agregarFuente", panel = true) }
    }

    @Test fun ajustesJuegos() = capturar("AjustesJuegos", 1440, 810) { MarcoEn(PaginaAjustes.Biblioteca, apartadoBiblioteca(PreferenciasJuegos(), "Portal"), "tamano") }

    @Test fun ajustesSonidos() = capturar("AjustesSonidos", 1440, 810) { MarcoEn(PaginaAjustes.Sonidos, apartadoSonidos(PreferenciasJuegos(), "D:\\AIO\\Juegos\\Sonidos"), "sonidosVolumen") }

    @Test fun ajustesAnimInicio() = capturar("AjustesAnimInicio", 1440, 1240) { PaginaAnimacionInicio(elegida = 1) }

    /** Sin ilustración: se revisan a ojo (Tiendas, Mientras juegas, Horas y calificaciones). */
    @Test fun ajustesTiendas() = capturar("App_AjustesTiendas", 1440, 810) {
        val p = com.aio.juegos.PreferenciasJuegos().apply { tiendasApagadas = setOf("UBISOFT", "BATTLENET") }
        MarcoEn(
            PaginaAjustes.Tiendas,
            com.aio.configuracion.apartadoTiendas(
                p,
                listOf(
                    com.aio.configuracion.InfoTienda("STEAM", com.aio.datos.Tienda.Steam, "Steam", "Horas desde tu PC, sin iniciar sesión", 84, true),
                    com.aio.configuracion.InfoTienda("EPIC", com.aio.datos.Tienda.Epic, "Epic Games", "AIO cuenta las horas que juegues desde aquí", 23, true),
                    com.aio.configuracion.InfoTienda("XBOX", com.aio.datos.Tienda.Xbox, "Xbox (PC)", "Horas no disponibles; AIO cuenta las suyas", 11, true),
                    com.aio.configuracion.InfoTienda("GOG", com.aio.datos.Tienda.Gog, "GOG Galaxy", "Horas desde GOG Galaxy", 7, true),
                    com.aio.configuracion.InfoTienda("EA", com.aio.datos.Tienda.Ea, "EA app", "", 4, true),
                    com.aio.configuracion.InfoTienda("UBISOFT", com.aio.datos.Tienda.Ubisoft, "Ubisoft Connect", "Se agregará cuando lo instales", 0, false),
                    com.aio.configuracion.InfoTienda("AMAZON", com.aio.datos.Tienda.Amazon, "Amazon Games", "", 2, true),
                    com.aio.configuracion.InfoTienda("BATTLENET", com.aio.datos.Tienda.BattleNet, "Battle.net", "Se agregará cuando lo instales", 0, false),
                ),
                busqueda = null,
            ),
        )
    }

    @Test fun ajustesRendimiento() = capturar("App_AjustesMientrasJuegas", 1440, 810) {
        MarcoEn(PaginaAjustes.AlJugar, com.aio.configuracion.apartadoAlJugar(com.aio.juegos.PreferenciasJuegos(), "Ctrl+Alt+S", capturando = false, prioridadBaja = false))
    }

    @Test fun ajustesEstadisticasCalificaciones() = capturar("App_AjustesHoras", 1440, 810) {
        MarcoEn(PaginaAjustes.Horas, com.aio.configuracion.apartadoHoras(com.aio.juegos.PreferenciasJuegos()))
    }

    /** Sin ilustración: se revisa a ojo. */
    @Test fun ajustesCarpetas() = capturar("App_AjustesCarpetas", 1440, 810) {
        MarcoEn(
            PaginaAjustes.Carpetas,
            com.aio.configuracion.apartadoCarpetas(
                listOf(
                    com.aio.configuracion.CarpetaAio("Datos de AIO", "Ajustes y lo que AIO guarda", "C:\\Users\\Ana\\AppData\\Roaming\\AIO", "1.6 GB"),
                    com.aio.configuracion.CarpetaAio("Juegos", "Tu biblioteca, portadas elegidas, sonidos y fuentes", "C:\\Users\\Ana\\AppData\\Roaming\\AIO\\Juegos", "1.5 GB"),
                    com.aio.configuracion.CarpetaAio("Descargas de juegos", "Donde se guardan los juegos que bajas", "D:\\Juegos", "212.4 GB"),
                ),
                "48 MB de 200 MB", 200, false,
            ),
        )
    }

    @Test fun ajustesClaves() {
        val claves = mapOf(
            ServicioClave.SteamGridDB to Clave("d41d8cd98f00b204e9800998ec3f9a", EstadoClave.Funciona),
            ServicioClave.TorBox to Clave("tb-0000000000000000", EstadoClave.Funciona),
        )
        capturar("AjustesClaves", 1440, 810) { MarcoEn(PaginaAjustes.Claves, apartadoClaves(claves, false), "clave:SteamGridDB") }
        capturar("AjustesClaves__panel", 1440, 810) { MarcoEn(PaginaAjustes.Claves, apartadoClaves(claves, false), "clave:SteamGridDB", panel = true) }
    }

    @Test fun juegosBiblioteca() = capturar("JuegosBiblioteca", 1440, 900) {
        val estado = EstadoBiblioteca(mostrar = Mostrar.Instalados, orden = OrdenBiblioteca.MasJugados, panelAbierto = true).apply { tiendas = setOf(FiltroTienda.Steam, FiltroTienda.Epic) }
        PaginaJuegos(PestanaJuegos.Biblioteca) { m -> BibliotecaJuegos(estado, MuestraJuegos.biblioteca, 26, m, enfocadoSinMapa = 9) }
    }

    /** Descubrir (diseño Q): el destacado, las filas y una portada abierta. */
    @Test fun juegosDescubrir() {
        val filas = FilasDescubrir.de(CategoriaDescubrir.Destacados, MuestraDescubrir.tarjetas)
        capturar("DescubrirQ", 1440, 810) { PantallaDescubrir(EstadoDescubrir(), filas, MuestraDescubrir.destacado, AccionesDescubrir(), totalJuegos = 16) }
        // sin nada: lo dice
        capturar("DescubrirQ__sinFuentes", 1440, 810) { PantallaDescubrir(EstadoDescubrir(), emptyList(), null, AccionesDescubrir(), aviso = "Todavía no tienes fuentes.") }
    }

    /** «Ver más» (diseño R) con sus precios a la derecha, y su menú de orden. */
    @Test fun juegosVerMas() {
        fun precios(t: TarjetaDescubrir) = listOf(
            PrecioEnTienda("Steam", 289.0, "https://ejemplo.test"), PrecioEnTienda("GOG", 251.0, "https://ejemplo.test", aprox = true, oferta = true, menor = true),
            PrecioEnTienda("Epic", null, "https://ejemplo.test"), PrecioEnTienda("Xbox", null, "https://ejemplo.test"),
        )
        capturar("DescubrirR", 1440, 810) { VerMasDescubrir(EstadoDescubrir(), MuestraDescubrir.tarjetas, ::precios, AccionesVerMas()) }
        capturar("DescubrirR__orden", 1440, 810) { VerMasDescubrir(EstadoDescubrir().apply { menu = MenuVerMas.Orden }, MuestraDescubrir.tarjetas, ::precios, AccionesVerMas()) }
        capturar("DescubrirR__filtros", 1440, 810) {
            VerMasDescubrir(EstadoDescubrir().apply { panelFiltros = true }, MuestraDescubrir.tarjetas, ::precios, AccionesVerMas(), fuentesDisponibles = listOf("Mi fuente 1", "Mi fuente 2"), hoy = LocalDate.of(2026, 6, 1))
        }
    }

    /** La página de un juego (diseño V) y lo que se abre encima. */
    @Test fun juegosPaginaFuente() {
        val d = MuestraDescubrir.pagina
        capturar("PaginaFuenteV", 1440, 810) { PaginaFuente(d, EstadoPaginaFuente(), AccionesPaginaFuente()) }
        capturar("PaginaFuenteV__acerca", 1440, 810) { PaginaFuente(d, EstadoPaginaFuente().apply { panel = PanelFuente.Acerca }, AccionesPaginaFuente()) }
        capturar("PaginaFuenteV__similares", 1440, 810) {
            PaginaFuente(d, EstadoPaginaFuente().apply { panel = PanelFuente.Similares }, AccionesPaginaFuente(), MuestraDescubrir.tarjetas.take(10).map { RenglonPanel(it.id, it.nombre, it.detalle, it.precio) })
        }
        capturar("PaginaFuenteV__captura", 1440, 810) { PaginaFuente(d, EstadoPaginaFuente().apply { captura = 2 }, AccionesPaginaFuente()) }
    }

    @Test fun juegosDescargaDescubrir() = capturar("JuegosDescargaDescubrir", 1440, 900) {
        DescargaDescubrir(MuestraDescarga.datos, EstadoDescarga().apply { panelFiltro = true }, seleccionSinMapa = 0)
    }

    @Test fun juegosDescargas() = capturar("JuegosDescargas", 1440, 810) {
        val e = EstadoDescargas().apply { busqueda = "Bodycam"; filtros = setOf(FiltroBusqueda.SoloConfianza) }
        PaginaJuegos(PestanaJuegos.Descargas) { m ->
            DescargasJuegos(e, MuestraDescargas.resultados, MuestraDescargas.enCurso, "TorBox · 48 MB/s", MuestraDescargas.fuentes, m, enfocadoSinMapa = 0)
        }
    }

    @Test fun juegosEstadisticas() = capturar("JuegosEstadisticas", 1440, 900) {
        PaginaJuegos(PestanaJuegos.Estadisticas) { m -> EstadisticasJuegos(MuestraEstadisticas.datos, EstadoEstadisticas(), m) }
    }

    /** Sin juegos todavía (no hay ilustración: se revisa a ojo). */
    @Test fun juegosEstadisticasVacia() = capturar("App_JuegosEstadisticasVacia", 1440, 900) {
        val e = EstadoEstadisticas()
        PaginaJuegos(PestanaJuegos.Estadisticas) { m -> EstadisticasJuegos(estadisticasDe(emptyList(), emptyList(), e), e, m) }
    }

    // la ilustración mide 816 de alto (tiene la barra de arriba de antes, que ya no existe)
    @Test fun juegosAgregarEditar() = capturar("JuegosAgregarEditar", 1440, 816) {
        PaginaJuegos(PestanaJuegos.Agregar, conAgregar = true) { m -> AgregarJuegos(MuestraAgregar.datos, EstadoAgregar(), m) }
    }

    @Test fun juegosLossless() = capturar("JuegosLossless", 1440, 1000) { LosslessJuego(activo = true) }

    private fun ficha(nombre: String, cambio: EstadoFicha.() -> Unit = {}) = capturar(nombre, 1440, 810) {
        // con un control a mano se ve el enfoque
        CompositionLocalProvider(com.aio.entrada.LocalDespachador provides com.aio.entrada.Despachador()) { FichaJuego(MuestraFicha.ficha, EstadoFicha(calificacion = 4).apply(cambio)) }
    }

    @Test fun juegosFicha() {
        ficha("BibliotecaU")
        ficha("JuegosFicha__edit") { panel = PanelFicha.Editar }
        ficha("BibliotecaU__opciones") { opciones = true }
        ficha("CapturaW") { captura = 2 }
        ficha("CambiarImagenY") { panel = PanelFicha.Portadas }
        ficha("CambiarImagenY__fondo") { panel = PanelFicha.Portadas; tipoArte = com.aio.juegos.TipoImagen.Fondo }
        ficha("JuegosFicha__saves") { panel = PanelFicha.Partidas }
        ficha("JuegosFicha__similar") { panel = PanelFicha.Similares }
        ficha("BandaSonoraX") { musica = true }
        ficha("JuegosFicha__carpeta") { avisoCarpeta = com.aio.juegos.AvisoDeCarpeta("D:\\SteamLibrary\\steamapps\\common\\Hades II") }
        ficha("JuegosFicha__iniciando") { iniciando = true }
    }
}
