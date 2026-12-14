package com.aio.capturas

import com.aio.juegos.PaginaAnimacionInicio
import com.aio.juegos.PreferenciasJuegos
import com.aio.configuracion.PaginaSonidos
import com.aio.configuracion.PaginaBibliotecaPortadas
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
import com.aio.datos.Muestra
import com.aio.datos.MuestraDescarga
import com.aio.datos.MuestraDescargas
import com.aio.datos.MuestraDescubrir
import com.aio.datos.MuestraJuegos
import com.aio.datos.MuestraFicha
import com.aio.juegos.DescargaDescubrir
import com.aio.juegos.DescargasJuegos
import com.aio.juegos.EstadoDescargas
import com.aio.juegos.FiltroBusqueda
import com.aio.juegos.DescubrirJuegos
import com.aio.juegos.EstadoDescarga
import com.aio.juegos.EstadoDescubrir
import com.aio.juegos.GeneroJuego
import com.aio.juegos.PanelFiltrosDescubrir
import com.aio.juegos.PesoJuego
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
import com.aio.datos.MuestraPanel
import com.aio.inicio.InicioCarrusel
import com.aio.inicio.InicioColumnas
import com.aio.inicio.InicioConsola
import com.aio.inicio.InicioEscritorio
import com.aio.inicio.InicioMinimal
import com.aio.inicio.InicioMosaico
import com.aio.inicio.InicioPanel
import com.aio.inicio.EstiloInicio
import com.aio.inicio.PrimerInicioInicio
import com.aio.configuracion.AjustesApariencia
import com.aio.configuracion.Clave
import com.aio.configuracion.EstadoClave
import com.aio.configuracion.EstadoClaves
import com.aio.configuracion.MarcoConfiguracion
import com.aio.configuracion.PaginaApariencia
import com.aio.configuracion.PaginaClaves
import com.aio.configuracion.PaginaFuentes
import com.aio.configuracion.FuenteAjuste
import com.aio.configuracion.ServicioDescarga
import com.aio.configuracion.AjustesAlDescargar
import com.aio.configuracion.SeccionAjustes
import com.aio.configuracion.ServicioClave
import com.aio.temas.AjustesDeTema
import com.aio.ui.EfectoCapas
import com.aio.ui.TinteCapas
import com.aio.temas.EditorTema
import com.aio.temas.EstadoEditorTema
import com.aio.temas.TemasJuegos
import com.aio.temas.TemasMas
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

    @Test fun inicioConsola() = capturar("Main", 1440, 810) { InicioConsola(Muestra.inicio) }

    @Test fun inicioEscritorio() = capturar("InicioEscritorio", 1440, 810) { InicioEscritorio(Muestra.inicio) }

    @Test fun inicioMosaico() = capturar("InicioMosaico", 1440, 810) { InicioMosaico(Muestra.inicio) }

    @Test fun inicioMinimal() = capturar("InicioMinimal", 1440, 810) { InicioMinimal(Muestra.inicio) }

    @Test fun inicioColumnas() = capturar("InicioColumnas", 1440, 810) { InicioColumnas(Muestra.inicio) }

    @Test fun inicioPanel() = capturar("InicioPanel", 1440, 810) { InicioPanel(MuestraPanel.panel) }

    @Test fun inicioCarrusel() = capturar("InicioCarrusel", 1440, 810) {
        InicioCarrusel(Muestra.inicio, MuestraCarrusel.juegos, MuestraCarrusel.enfocado, MuestraCarrusel.filtros)
    }

    @Test fun temasJuegos() = capturar("TemasJuegos", 1440, 1700) { TemasJuegos(AjustesDeTema()) }

    @Test fun temasMas() = capturar("TemasMas", 1440, 2050) { TemasMas() }

    @Test fun editorTema() = capturar("EditorTema", 1440, 900) { EditorTema(EstadoEditorTema()) }

    @Test fun editorTemaPestanas() {
        for (i in 1..6) capturar("EditorTema__pestana$i", 1440, 900) { EditorTema(EstadoEditorTema().apply { pestana = i }) }
    }

    @Test fun editorTemaEditando() = capturar("EditorTema__editando", 1440, 900) { EditorTema(EstadoEditorTema().apply { editando = true }) }

    @Test fun editorTemaVistaInicio() = capturar("EditorTema__vista_inicio", 1440, 900) { EditorTema(EstadoEditorTema().apply { vista = 1 }) }

    private fun apariencia(nombre: String, a: AjustesApariencia) =
        capturar(nombre, 1440, 1040) { MarcoConfiguracion(SeccionAjustes.General, 0) { PaginaApariencia(a) } }

    @Test fun ajustesApariencia() {
        apariencia("AjustesApariencia", AjustesApariencia())
        apariencia("AjustesApariencia__efecto1", AjustesApariencia(efecto = EfectoCapas.Desenfoque))
        apariencia("AjustesApariencia__efecto2", AjustesApariencia(efecto = EfectoCapas.Transparente))
        apariencia("AjustesApariencia__efecto3", AjustesApariencia(efecto = EfectoCapas.Solido))
        apariencia("AjustesApariencia__tinte1", AjustesApariencia(tinte = TinteCapas.ColorPrincipal))
        apariencia("AjustesApariencia__tinte2", AjustesApariencia(tinte = TinteCapas.Oscuro))
    }

    @Test fun ajustesFuentes() = capturar("AjustesFuentes", 1440, 900) {
        MarcoConfiguracion(SeccionAjustes.Juegos, 4) {
            PaginaFuentes(
                listOf(
                    FuenteAjuste("1", "Mi fuente 1", "https://ejemplo.com/fuente-1.json", "2 431 juegos · hace 3 h"),
                    FuenteAjuste("2", "Mi fuente 2", "D:\\AIO\\Juegos\\fuentes\\mi-lista.json", "812 juegos · hace 1 día"),
                    FuenteAjuste("3", "Fuente de prueba", "https://ejemplo.org/lista.json", "No se pudo leer", error = true, activa = false),
                ),
                listOf(
                    ServicioDescarga(ServicioClave.TorBox, "TO", "TorBox", true, "descargas en la nube"),
                    ServicioDescarga(ServicioClave.RealDebrid, "RE", "Real-Debrid", false, ""),
                    ServicioDescarga(ServicioClave.AllDebrid, "AL", "AllDebrid", false, ""),
                ),
                AjustesAlDescargar("D:\\AIO\\Juegos", 2, true),
            )
        }
    }

    @Test fun ajustesJuegos() = capturar("AjustesJuegos", 1440, 1130) {
        MarcoConfiguracion(SeccionAjustes.Juegos, 0) { PaginaBibliotecaPortadas(PreferenciasJuegos()) }
    }

    @Test fun ajustesSonidos() = capturar("AjustesSonidos", 1440, 1130) {
        MarcoConfiguracion(SeccionAjustes.Juegos, 3) {
            PaginaSonidos(PreferenciasJuegos(), "Cristal", "Despegue", "D:\\AIO\\Juegos\\Sonidos", "CD a consola")
        }
    }

    @Test fun ajustesAnimInicio() = capturar("AjustesAnimInicio", 1440, 1240) { PaginaAnimacionInicio(elegida = 1) }

    /** Sin ilustración: se revisan a ojo (Tiendas y cuentas, Menú rápido y Big Picture, Rendimiento, Estadísticas). */
    @Test fun ajustesTiendas() = capturar("App_AjustesTiendas", 1440, 1160) {
        val p = com.aio.juegos.PreferenciasJuegos().apply { tiendasApagadas = setOf("UBISOFT", "BATTLENET") }
        MarcoConfiguracion(SeccionAjustes.Juegos, 1) {
            com.aio.configuracion.PaginaTiendas(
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
                busqueda = null, claves = setOf(com.aio.configuracion.ServicioClave.SteamGridDB),
            )
        }
    }

    @Test fun ajustesMenuRapido() = capturar("App_AjustesMenuRapido", 1440, 810) {
        MarcoConfiguracion(SeccionAjustes.Juegos, 5) { com.aio.configuracion.PaginaMenuRapido(com.aio.juegos.PreferenciasJuegos(), enBigPicture = true) }
    }

    @Test fun ajustesRendimiento() = capturar("App_AjustesRendimiento", 1440, 810) {
        MarcoConfiguracion(SeccionAjustes.Juegos, 6) { com.aio.configuracion.PaginaRendimiento(com.aio.juegos.PreferenciasJuegos(), "Ctrl+Alt+S", capturando = false) }
    }

    @Test fun ajustesEstadisticasCalificaciones() = capturar("App_AjustesEstadisticas", 1440, 810) {
        MarcoConfiguracion(SeccionAjustes.Juegos, 7) {
            com.aio.configuracion.PaginaEstadisticasCalificaciones(com.aio.juegos.PreferenciasJuegos(), conOpenCritic = false)
        }
    }

    /** Sin ilustración: se revisa a ojo. */
    @Test fun ajustesCarpetas() = capturar("App_AjustesCarpetas", 1440, 810) {
        MarcoConfiguracion(SeccionAjustes.General, 4) {
            com.aio.configuracion.PaginaCarpetas(
                listOf(
                    com.aio.configuracion.CarpetaAio("Datos de AIO", "Ajustes, temas y lo que AIO guarda", "C:\\Users\\Ana\\AppData\\Roaming\\AIO", "1.6 GB"),
                    com.aio.configuracion.CarpetaAio("Juegos", "Tu biblioteca, portadas elegidas, sonidos y fuentes", "C:\\Users\\Ana\\AppData\\Roaming\\AIO\\Juegos", "1.5 GB"),
                    com.aio.configuracion.CarpetaAio("Descargas de juegos", "Donde se guardan los juegos que bajas", "D:\\Juegos", "212.4 GB"),
                ),
                "48 MB de 200 MB", 200, false,
            )
        }
    }

    @Test fun ajustesClaves() = capturar("AjustesClaves", 1440, 1360) {
        val claves = mapOf(
            ServicioClave.SteamGridDB to Clave("d41d8cd98f00b204e9800998ec3f9a", EstadoClave.Funciona),
            ServicioClave.TorBox to Clave("tb-0000000000000000", EstadoClave.Funciona),
        )
        MarcoConfiguracion(SeccionAjustes.General, 11) { PaginaClaves(EstadoClaves(claves)) }
    }

    @Test fun primerInicioInicio() = capturar("PrimerInicioInicio", 1440, 810) { PrimerInicioInicio(EstiloInicio.Consola) }

    @Test fun juegosBiblioteca() = capturar("JuegosBiblioteca", 1440, 900) {
        val estado = EstadoBiblioteca(mostrar = Mostrar.Instalados, orden = OrdenBiblioteca.MasJugados, panelAbierto = true).apply { tiendas = setOf(FiltroTienda.Steam, FiltroTienda.Epic) }
        PaginaJuegos(PestanaJuegos.Biblioteca) { m -> BibliotecaJuegos(estado, MuestraJuegos.biblioteca, 26, m, enfocadoSinMapa = 9) }
    }

    /** Lo elegido en las ilustraciones de Descubrir: dos fuentes, Acción y RPG, y hasta 100 GB (3 filtros). */
    private fun estadoDescubrir(panel: Boolean = false) = EstadoDescubrir().apply {
        fuentes = setOf("Mi fuente 1", "Mi fuente 2")
        generos = setOf(GeneroJuego.Accion, GeneroJuego.RPG)
        pesos = setOf(PesoJuego.Menos10, PesoJuego.De10a30, PesoJuego.De30a60, PesoJuego.De60a100)
        panelFiltros = panel
    }

    @Test fun juegosDescubrir() {
        capturar("JuegosDescubrir", 1440, 900) {
            PaginaJuegos(PestanaJuegos.Descubrir) { m ->
                DescubrirJuegos(estadoDescubrir(), MuestraDescubrir.tarjetas, MuestraDescubrir.destacado, m, enfocadoSinMapa = 3)
            }
        }
        capturar("JuegosDescubrirFiltros", 1440, 900) {
            val e = estadoDescubrir(panel = true)
            PaginaJuegos(
                PestanaJuegos.Descubrir,
                encima = { PanelFiltrosDescubrir(e, listOf("Mi fuente 1", "Mi fuente 2"), 9870, {}, LocalDate.of(2026, 6, 1)) },
            ) { m ->
                DescubrirJuegos(e, MuestraDescubrir.tarjetas, MuestraDescubrir.destacado, m, enfocadoSinMapa = 3)
            }
        }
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

    // la ilustración tiene la barra de arriba de antes, 6 px más baja: se captura 6 px más alta (ver medir.py)
    @Test fun juegosAgregarEditar() = capturar("JuegosAgregarEditar", 1440, 816) {
        PaginaJuegos(PestanaJuegos.Agregar, conAgregar = true) { m -> AgregarJuegos(MuestraAgregar.datos, EstadoAgregar(), m) }
    }

    @Test fun juegosLossless() = capturar("JuegosLossless", 1440, 1000) { LosslessJuego(activo = true) }

    private fun ficha(nombre: String, cambio: EstadoFicha.() -> Unit = {}) = capturar(nombre, 1440, 810) {
        FichaJuego(MuestraFicha.ficha, EstadoFicha(calificacion = 4).apply(cambio))
    }

    @Test fun juegosFicha() {
        ficha("JuegosFicha")
        ficha("JuegosFicha__edit") { panel = PanelFicha.Editar }
        ficha("JuegosFicha__covers") { panel = PanelFicha.Portadas }
        ficha("JuegosFicha__saves") { panel = PanelFicha.Partidas }
        ficha("JuegosFicha__similar") { panel = PanelFicha.Similares }
        ficha("JuegosFicha__banda_sonora") { musica = true }
        ficha("JuegosFicha__carpeta") { avisoCarpeta = true }
        ficha("JuegosFicha__iniciando") { iniciando = true }
    }
}
