package com.aio.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.aio.configuracion.GrupoAjustes
import com.aio.configuracion.NavegacionAjustes
import com.aio.configuracion.NivelAjustes
import com.aio.configuracion.PaginaAjustes
import com.aio.datos.Rutas
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import java.util.Properties

/** Lo que se ve encima de las secciones (pantallas completas). */
enum class Encima { Nada, Configuracion, AnimacionInicio, Novedades }

/**
 * Estado de AIO y lo que se guarda entre sesiones (aio.properties en la carpeta de datos). AIO tiene un solo aspecto
 * y dos temas de Inicio ([com.aio.inicio.TemaInicio], en [generales]). [persistir]: false en las pruebas (no toca la
 * carpeta de datos).
 */
class EstadoAio(val persistir: Boolean = true) {
    var seccion by mutableStateOf(Seccion.Inicio)
    var encima by mutableStateOf(Encima.Nada)
    /** Dónde está Configuración (grupo, página, nivel del enfoque y buscador). Se abre por nombre con [abrirConfiguracion]. */
    val ajustes = NavegacionAjustes()

    var acento by mutableStateOf(AioColores.AcentoDeFabrica)
    /** Los ajustes de AIO entero (primer inicio, carpeta principal, video de inicio, hora…). */
    val generales = AjustesGenerales()
    /** Se está viendo el asistente de primer inicio (lo abre el arranque si falta hacerlo). */
    var asistente by mutableStateOf(false)
    /** El menú lateral abierto (Guía, Menú, la tecla Inicio o el acceso de abajo a la izquierda). */
    var menuPrincipal by mutableStateOf(false)
    /** Configuración › Control. */
    val controles = com.aio.entrada.AjustesControles()

    /** Qué cambió en cada actualización y lo que falta por leer. */
    val novedades = com.aio.novedades.EstadoNovedades({ generales.novedades }) { generales.novedades = it; guardar() }
    /** Las guías de primera vez. En las pruebas no salen solas (cada una enciende las suyas). */
    val guias = com.aio.guias.EstadoGuias({ generales.guiasVistas }) { generales.guiasVistas = it; guardar() }.apply { habilitadas = persistir }

    /** La notificación de descarga: qué sigue y si está guardada (mientras AIO está abierto). */
    val descargas = com.aio.descargas.EstadoAvisoDescargas()
    /** Cuánto se ve la que terminó (las pruebas lo acortan). */
    internal var celebracionMs = com.aio.descargas.EstadoAvisoDescargas.CelebracionMs

    /** Cuánto hace que no se usa AIO y el salvapantallas. En las pruebas no sale solo, a menos que pongan [esperaSalvaMs]. */
    internal var salvapantallas = com.aio.salvapantallas.EstadoSalvapantallas()
    /** La espera del salvapantallas en ms (null: no sale solo). Las pruebas ponen la suya. */
    internal var esperaSalvaDePrueba: Long? = null
    internal val esperaSalvaMs: Long? get() = if (!generales.salvaActivo) null else esperaSalvaDePrueba ?: if (persistir) generales.salvaMinutos * 60_000L else null

    /** El escalado de Windows para «Tamaño de la interfaz» en Automático. En las pruebas siempre se ve Normal, a menos que pongan el suyo. */
    internal var escaladoDePrueba: Float? = null
    internal fun factorInterfaz(escalado: Float): Float = factorDeInterfaz(generales.tamanoInterfaz, escaladoDePrueba ?: if (persistir) escalado else 2f)

    /** Abre la pantalla Novedades: con verla quedan leídas. */
    fun abrirNovedades() { novedades.cerrarVentana(); novedades.marcarLeidas(); encima = Encima.Novedades }

    /** Portada enfocada en el Inicio (con el control o el teclado). */
    var enfocadoInicio by mutableIntStateOf(0)
    /** El Inicio, en cualquiera de sus temas: enfoque en los botones, panel de filtros y filtros puestos. «Mostrar» y «Ocultos» se guardan; lo demás dura mientras AIO está abierto. */
    val carrusel = com.aio.inicio.EstadoCarrusel(mostrar = generales.inicioMostrar).apply {
        alCambiarMostrar = { generales.inicioMostrar = mostrar; generales.inicioOcultos = conOcultos; guardar() }
    }

    /** Si Música y Cine están en esta compilación (lo pone AppAio): a dónde lleva RB después de la última pestaña de Juegos. */
    internal var hayMusica = false
    internal var hayCine = false

    /** Dónde están los datos de AIO y los del motor de Cine (las pruebas, en una carpeta temporal). */
    internal var carpetaDatos: java.io.File = java.io.File("")
        get() { if (field.path.isEmpty()) field = if (persistir) Rutas.datos else java.nio.file.Files.createTempDirectory("aio-prueba-datos").toFile(); return field }
    internal var carpetaNuvio: java.io.File = java.io.File("")
        get() { if (field.path.isEmpty()) field = if (persistir) Rutas.nuvio else java.io.File(carpetaDatos, "nuvio"); return field }

    /** Los motores de Juegos que usa AppAio en una prueba que pone sus propios juegos (null: los suyos). */
    internal var motoresDePrueba: MotoresJuegos? = null
    /** El equipo que ve «Conexiones rápidas» en una prueba (null: uno simulado; en la app, el de verdad). */
    internal var conexionesDePrueba: com.aio.conexiones.ProveedorConexiones? = null
    internal var accionesModoJuegoDePrueba: AccionesModoJuego? = null
    internal var losslessDePrueba: com.aio.conexiones.AccesoLossless? = null
    /** El teclado en pantalla de la ventana (lo anota AppAio). */
    internal var teclado: com.aio.teclado.EstadoTeclado? = null
    /** El actualizador que usa AppAio en una prueba (null: el de verdad). */
    internal var actualizadorDePrueba: com.aio.actualizar.Actualizador? = null

    /** Abre Configuración en [pagina]; con [ajuste], ese control enfocado y resaltado un momento. */
    fun abrirConfiguracion(pagina: PaginaAjustes, nivel: NivelAjustes = NivelAjustes.Paginas, ajuste: String? = null) {
        ajustes.cerrarBusqueda()
        ajustes.abrir(pagina, nivel, ajuste)
        encima = Encima.Configuracion
    }

    /** Abre Configuración › Cine en [pagina]. */
    fun abrirConfiguracionCine(pagina: com.aio.cine.PaginaCine = com.aio.cine.PaginaCine.Fuentes) {
        ajustes.cerrarBusqueda()
        ajustes.abrirCine(pagina)
        encima = Encima.Configuracion
    }

    /** Abre Configuración en el grupo [g] (con el enfoque en su primera página). */
    fun abrirConfiguracion(g: GrupoAjustes) {
        if (g == GrupoAjustes.Cine) abrirConfiguracionCine(ajustes.paginaCine)
        else abrirConfiguracion(PaginaAjustes.de(g).first())
    }

    /** El menú lateral, desde cualquier parte: lo que lo taparía o le quitaría los botones se guarda. */
    fun abrirMenuLateral() {
        guias.actual?.let { guias.retirar(it.id) }
        novedades.cerrarVentana()
        com.aio.sistema.VentanasNativas.cancelar()
        menuPrincipal = true
    }

    /** Va a la sección [s], sin nada encima: ni Configuración ni la página de un juego, que se dibuja sobre cualquier sección. */
    fun irASeccion(s: Seccion, juegos: com.aio.juegos.EstadoJuegos) {
        juegos.cerrarPaginas()
        encima = Encima.Nada
        seccion = s
    }

    /** El explorador de archivos encima de Configuración (null: ninguno). */
    internal var explorador by mutableStateOf<com.aio.juegos.EstadoExplorador?>(null)

    // ───────────── Guardado ─────────────

    private val archivo get() = Rutas.archivo("aio.properties")

    fun cargar() {
        if (!persistir) return
        val p = Properties()
        runCatching { archivo.inputStream().use { p.load(it) } }.onFailure { return }
        p.getProperty("acento")?.toLongOrNull(16)?.let { acento = Color(it.toInt()) }
        generales.leer(p)
        carrusel.mostrar = generales.inicioMostrar
        carrusel.conOcultos = generales.inicioOcultos
        controles.leer(p)
    }

    fun guardar() {
        if (!persistir) return
        val p = Properties()
        p.setProperty("acento", Integer.toHexString(acento.toArgb()))
        generales.escribir(p)
        controles.escribir(p)
        runCatching { archivo.outputStream().use { p.store(it, "AIO") } }
    }
}
