package com.aio.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.aio.configuracion.AjustesApariencia
import com.aio.configuracion.CapaConEfecto
import com.aio.configuracion.GrupoAjustes
import com.aio.configuracion.NavegacionAjustes
import com.aio.configuracion.NivelAjustes
import com.aio.configuracion.PaginaAjustes
import com.aio.datos.Rutas
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.EfectoCapas
import com.aio.ui.NivelVidrio
import com.aio.ui.TinteCapas
import java.util.Properties

/** Lo que se ve encima de las secciones (pantallas completas). */
enum class Encima { Nada, Configuracion, AnimacionInicio }

/**
 * Estado de AIO y lo que se guarda entre sesiones (aio.properties en la carpeta de datos). AIO tiene un solo aspecto
 * (el Inicio Carrusel): no hay temas ni estilos de Inicio que elegir. [persistir]: false en las pruebas (no toca la
 * carpeta de datos).
 */
class EstadoAio(val persistir: Boolean = true) {
    var seccion by mutableStateOf(Seccion.Inicio)
    var encima by mutableStateOf(Encima.Nada)
    /** Dónde está Configuración (grupo, página, nivel del enfoque y buscador). Se abre por nombre con [abrirConfiguracion]. */
    val ajustes = NavegacionAjustes()

    var acento by mutableStateOf(AioColores.AcentoDeFabrica)
    var apariencia by mutableStateOf(AjustesApariencia())
    /** Los ajustes de AIO entero (primer inicio, carpeta principal, video de inicio, hora…). */
    val generales = AjustesGenerales()
    /** Se está viendo el asistente de primer inicio (lo abre el arranque si falta hacerlo). */
    var asistente by mutableStateOf(false)
    /** El menú lateral abierto (Guía, Menú, la tecla Inicio o el acceso de abajo a la izquierda). */
    var menuPrincipal by mutableStateOf(false)
    /** El centro de notificaciones abierto (Notificaciones del menú lateral). */
    var centroAvisos by mutableStateOf(false)
    /** Configuración › Pantalla y sonido › Notificaciones. */
    val avisos = com.aio.avisos.AjustesAvisos()
    /** Configuración › Controles y atajos. */
    val controles = com.aio.entrada.AjustesControles()

    /** Portada enfocada en el Inicio (con el control o el teclado). */
    var enfocadoInicio by mutableIntStateOf(0)
    /** El Inicio Carrusel: enfoque en los botones, panel de filtros y filtros puestos (mientras AIO está abierto). */
    val carrusel = com.aio.inicio.EstadoCarrusel()

    /** Los motores de Juegos que usa AppAio en una prueba que pone sus propios juegos (null: los suyos). */
    internal var motoresDePrueba: MotoresJuegos? = null

    /** Abre Configuración en [pagina]; con [ajuste], ese control enfocado y resaltado un momento. */
    fun abrirConfiguracion(pagina: PaginaAjustes, nivel: NivelAjustes = NivelAjustes.Paginas, ajuste: String? = null) {
        ajustes.cerrarBusqueda()
        ajustes.abrir(pagina, nivel, ajuste)
        centroAvisos = false
        encima = Encima.Configuracion
    }

    /** Abre Configuración › Cine en [pagina]. */
    fun abrirConfiguracionCine(pagina: com.aio.cine.PaginaCine = com.aio.cine.PaginaCine.SesentaFps) {
        ajustes.cerrarBusqueda()
        ajustes.abrirCine(pagina)
        centroAvisos = false
        encima = Encima.Configuracion
    }

    /** Abre Configuración en el grupo [g] (con el enfoque en su primera página). */
    fun abrirConfiguracion(g: GrupoAjustes) {
        if (g == GrupoAjustes.Cine) abrirConfiguracionCine(ajustes.paginaCine)
        else abrirConfiguracion(PaginaAjustes.de(g).first())
    }

    /** Abre el menú lateral (cierra el centro de notificaciones si estaba). */
    fun abrirMenuLateral() {
        centroAvisos = false
        menuPrincipal = true
    }

    /** El Inicio y la Biblioteca se están deslizando uno por el otro (ver DeslizarInicioYBiblioteca). */
    var deslizando by mutableStateOf(false)

    /** ↓ más allá de los botones del Inicio: la Biblioteca sube a ocupar su lugar, con el enfoque en su primer juego. */
    fun bajarABiblioteca(juegos: com.aio.juegos.EstadoJuegos) {
        juegos.abrirPestana(com.aio.juegos.PestanaJuegos.Biblioteca)
        juegos.enfocarPrimero = true
        deslizando = true
        seccion = Seccion.Juegos
    }

    /** ↑ en lo más alto de la Biblioteca: vuelve el Inicio, como se dejó. */
    fun subirAInicio() {
        deslizando = true
        seccion = Seccion.Inicio
    }

    // ───────────── Guardado ─────────────

    private val archivo get() = Rutas.archivo("aio.properties")

    fun cargar() {
        if (!persistir) return
        val p = Properties()
        runCatching { archivo.inputStream().use { p.load(it) } }.onFailure { return }
        p.getProperty("acento")?.toLongOrNull(16)?.let { acento = Color(it.toInt()) }
        p.getProperty("apariencia")?.let { runCatching { apariencia = leerApariencia(it) } }
        generales.leer(p)
        avisos.leer(p)
        controles.leer(p)
    }

    fun guardar() {
        if (!persistir) return
        val p = Properties()
        p.setProperty("acento", Integer.toHexString(acento.toArgb()))
        p.setProperty("apariencia", escribirApariencia(apariencia))
        generales.escribir(p)
        avisos.escribir(p)
        controles.escribir(p)
        runCatching { archivo.outputStream().use { p.store(it, "AIO") } }
    }
}

// Formatos de texto simples (campos separados por «;»).

private inline fun <reified E : Enum<E>> enumO(v: String): E? = enumValues<E>().find { it.name == v }

internal fun escribirApariencia(a: AjustesApariencia) =
    listOf(a.efecto.name, a.nivel.name, a.tinte.name, a.aplicaA.joinToString(",") { it.name }).joinToString(";")

/**
 * Lee la apariencia guardada. Un aio.properties viejo trae dos campos más al final («Sólido» sin cargador y pausar el
 * efecto al jugar, que nada usaba) y capas que ya no existen (barra de arriba, mini reproductor, menús y teclado): se
 * ignoran.
 */
internal fun leerApariencia(s: String): AjustesApariencia {
    val c = s.split(";")
    return AjustesApariencia(
        enumO<EfectoCapas>(c[0]) ?: EfectoCapas.LiquidGlass, enumO<NivelVidrio>(c.getOrElse(1) { "" }) ?: NivelVidrio.Normal,
        enumO<TinteCapas>(c.getOrElse(2) { "" }) ?: TinteCapas.Neutro,
        c.getOrNull(3)?.let { l -> l.split(",").mapNotNull { enumO<CapaConEfecto>(it) }.toSet() } ?: CapaConEfecto.entries.toSet(),
    )
}
