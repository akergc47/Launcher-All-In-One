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
import com.aio.datos.MuestraJuegos
import com.aio.datos.MuestraFicha
import com.aio.juegos.EstadoFicha
import com.aio.juegos.FichaJuego
import com.aio.juegos.PanelFicha
import com.aio.juegos.PaginaJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.datos.MuestraCarrusel
import com.aio.inicio.InicioCarrusel
import com.aio.configuracion.Clave
import com.aio.configuracion.EstadoClave
import com.aio.configuracion.FuenteAjuste
import com.aio.configuracion.AjustesAlDescargar
import com.aio.configuracion.PaginaAjustes
import com.aio.configuracion.apartadoBiblioteca
import com.aio.configuracion.apartadoClaves
import com.aio.configuracion.apartadoFuentes
import com.aio.configuracion.apartadoSonidos
import com.aio.configuracion.ServicioClave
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

    private val barra: @Composable () -> Unit = { com.aio.juegos.BarraPestanasJuegos(null) }
    private val ahora = 1_798_500_000_000L

    /** Unos juegos con arte dibujado aquí (a lo ancho, como el de Steam) y otros sin nada, para el tema Brasa. */
    private val conArte by lazy {
        val m = com.aio.cine.ImagenesMuestra(salida.resolve("muestra"))
        listOf(
            Triple("Ceniza: Cráter de Halcyon", 0xFFE9702A, 48_200_000_000L), Triple("Luna Ámbar", 0xFF8A5A9A, null), Triple("Órbitas", 0xFF1B3A5A, null), Triple("Emblema del Alba", 0xFF8FA8FF, null),
            Triple("Rally 26", 0xFFB01030, null), Triple("Engrane", 0xFF4A4A4A, null), Triple("Stardew Valley", 0xFF3D5A3D, null), Triple("Hades II", 0xFF7A5A2E, null),
        ).mapIndexed { i, (n, c, tam) ->
            com.aio.datos.JuegoCarrusel(
                n, androidx.compose.ui.graphics.Color(c), com.aio.datos.Tienda.Steam, id = "m$i", fondo = if (i == 2) null else m.fondo("brasa$i", c.toInt()),
                ultimaVez = ahora - (9 + i * 40) * 3_600_000L, tamanoBytes = tam, oculto = i == 4,
            )
        }
    }

    private fun filtrado(panel: Boolean = false) = com.aio.inicio.EstadoCarrusel(panel, com.aio.inicio.MostrarCarrusel.Instalados)

    /** Captura esperando a que se lean las imágenes. */
    private fun capturarConImagenes(nombre: String, ancho: Int = 1440, alto: Int = 810, contenido: @Composable () -> Unit) = enHiloUi {
        val e = ImageComposeScene(ancho, alto, Density(1f)) { ConEstiloBase(contenido) }
        try {
            var t = 0L
            repeat(90) { t += 16_000_000L; e.render(t).close(); Thread.sleep(8) }
            File(salida, "$nombre.png").writeBytes(e.render(t + 16_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        } finally { e.close() }
    }

    /** Los dos temas del Inicio con la barra de pestañas y el filtro «Instalados», como en la app. */
    @Test fun temasDeInicio() {
        val filtros = MuestraCarrusel.filtros.map { if (it.titulo == "Mostrar") it.copy(opciones = it.opciones + "Ocultos", elegidos = setOf("Instalados", "Ocultos")) else it }
        capturarConImagenes("E33_Orbita") { InicioCarrusel(MuestraCarrusel.juegos, MuestraCarrusel.enfocado, filtros, estado = filtrado(), animar = false, barra = barra) }
        capturarConImagenes("E33_Orbita_filtros") { InicioCarrusel(MuestraCarrusel.juegos, MuestraCarrusel.enfocado, filtros, estado = filtrado(true), animar = false, barra = barra) }
        capturarConImagenes("E33_Brasa") { com.aio.inicio.InicioConsola(conArte, 0, filtros, estado = filtrado(), animar = false, barra = barra, ahora = ahora) }
        capturarConImagenes("E33_Brasa_filtros") { com.aio.inicio.InicioConsola(conArte, 0, filtros, estado = filtrado(true), animar = false, barra = barra, ahora = ahora) }
        capturarConImagenes("E33_Brasa_1610", alto = 900) { com.aio.inicio.InicioConsola(conArte, 0, filtros, estado = filtrado().apply { zona = com.aio.inicio.ZonaCarrusel.Acciones }, animar = false, barra = barra, ahora = ahora) }
        // sin arte a lo ancho, a media fila
        capturarConImagenes("E33_Brasa_sinArte") { com.aio.inicio.InicioConsola(conArte, 2, filtros, estado = filtrado(), animar = false, barra = barra, ahora = ahora) }
        capturarConImagenes("E33_Brasa_vacio") { com.aio.inicio.InicioConsola(emptyList(), 0, filtros, estado = filtrado(), animar = false, barra = barra, ahora = ahora) }
        for (t in com.aio.inicio.TemaInicio.entries) capturarConImagenes("E33_Ajuste_$t") {
            MarcoEn(PaginaAjustes.Aspecto, com.aio.configuracion.apartadoAspecto(com.aio.ui.AioColores.AcentoDeFabrica, false, false, com.aio.app.FormatoHora.Sistema, "9:41", tema = t), "temaInicio")
        }
    }

    private val fuentes = apartadoFuentes(
        listOf(
            FuenteAjuste("1", "Mi fuente 1", "https://ejemplo.com/fuente-1.json", "2 431 juegos · hace 3 h"),
            FuenteAjuste("2", "Mi fuente 2", "D:\\AIO\\Juegos\\fuentes\\mi-lista.json", "812 juegos · hace 1 día"),
            FuenteAjuste("3", "Fuente de prueba", "https://ejemplo.org/lista.json", "No se pudo leer", error = true),
        ),
        AjustesAlDescargar("D:\\AIO\\Juegos", 2, true),
    )

    @Test fun ajustesFuentes() {
        capturar("AjustesFuentes", 1440, 810) { MarcoEn(PaginaAjustes.Fuentes, fuentes, "fuente:1") }
        capturar("AjustesFuentes__panel", 1440, 810) { MarcoEn(PaginaAjustes.Fuentes, fuentes, "fuente:3", panel = true) }
        capturar("AjustesFuentes__agregar", 1440, 810) { MarcoEn(PaginaAjustes.Fuentes, fuentes, "agregarFuente", panel = true) }
    }

    @Test fun ajustesJuegos() = capturar("AjustesJuegos", 1440, 810) { MarcoEn(PaginaAjustes.Biblioteca, apartadoBiblioteca(PreferenciasJuegos(), "Portal"), "ocultos") }

    @Test fun ajustesSonidos() = capturar("AjustesSonidos", 1440, 810) { MarcoEn(PaginaAjustes.Sonidos, apartadoSonidos(PreferenciasJuegos(), "D:\\AIO\\Juegos\\Sonidos"), "sonidosVolumen") }

    @Test fun ajustesAnimInicio() = capturar("AjustesAnimInicio", 1440, 1240) { PaginaAnimacionInicio(elegida = 1) }

    /** Sin ilustración: se revisan a ojo (Tiendas, Mientras juegas). */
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
                com.aio.configuracion.DatosEspacio(com.aio.datos.QueOcupa.entries.map { com.aio.configuracion.ParteDeEspacio(it, (it.ordinal + 1) * 23_000_000L) }), 200,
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

    /** La Biblioteca con la barra de pestañas nueva. */
    @Test fun juegosBiblioteca() {
        val lista = com.aio.juegos.ordenDeBiblioteca(MuestraJuegos.biblioteca, "", setOf(MuestraJuegos.biblioteca[2].id))
        capturar("App_JuegosBiblioteca_muestra", 1440, 810) {
            PaginaJuegos(PestanaJuegos.Biblioteca) { m -> com.aio.juegos.BibliotecaJuegos(lista, "", {}, total = MuestraJuegos.biblioteca.size, abiertos = setOf(MuestraJuegos.biblioteca[2].id), modifier = m) }
        }
        capturar("App_JuegosBiblioteca_vacia", 1440, 810) {
            PaginaJuegos(PestanaJuegos.Biblioteca) { m -> com.aio.juegos.BibliotecaJuegos(emptyList(), "zz", {}, total = 26, abiertos = emptySet(), modifier = m, aviso = "Ninguno de tus juegos se llama así.") }
        }
    }

    @Test fun ajustesDiagnostico() {
        val l = List(4) { i -> com.aio.sistema.Arranque(1_798_400_000_000L - i * 86_400_000L, 59, "portable", if (i < 3) "Sí" else "No: se crea al cerrar AIO", listOf("Java lista" to 160L, "Ajustes leídos" to 480L, "Ventana con el logo" to 790L, "Se puede usar" to 1_600L + i * 900)) }
        val d = com.aio.configuracion.apartadoAyuda(false, "Tienes la versión 2.1.", {}, {}, com.aio.configuracion.grupoDiagnostico(l, false) {})
        capturar("AjustesDiagnostico", 1440, 810) { MarcoEn(PaginaAjustes.Ayuda, d, "arranques") }
        capturar("AjustesDiagnostico__panel", 1440, 810) { MarcoEn(PaginaAjustes.Ayuda, d, "arranques", panel = true) }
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
