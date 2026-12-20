package com.aio.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.aio.configuracion.AjustesApariencia
import com.aio.configuracion.CapaConEfecto
import com.aio.configuracion.SeccionAjustes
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
    var seccionAjustes by mutableStateOf(SeccionAjustes.General)
    var entradaAjustes by mutableIntStateOf(0)
    /** El servicio que se abre en Claves de servicios (al tocar «Conectar» en Descargas de otras fuentes). */
    var claveAbierta by mutableStateOf<com.aio.configuracion.ServicioClave?>(null)

    var acento by mutableStateOf(AioColores.AcentoDeFabrica)
    var apariencia by mutableStateOf(AjustesApariencia())
    /** Los ajustes de AIO entero (primer inicio, carpeta principal, video de inicio, hora…). */
    val generales = AjustesGenerales()
    /** Se está viendo el asistente de primer inicio (lo abre el arranque si falta hacerlo). */
    var asistente by mutableStateOf(false)
    /** El menú rápido abierto (null: cerrado). */
    internal var menuRapido by mutableStateOf<AperturaMenuRapido?>(null)
    /** El menú lateral abierto (Guía, Menú, la tecla Inicio o el acceso de abajo a la izquierda). */
    var menuPrincipal by mutableStateOf(false)
    /** El centro de notificaciones abierto (Notificaciones del menú lateral). */
    var centroAvisos by mutableStateOf(false)
    /** Configuración › General › Notificaciones. */
    val avisos = com.aio.avisos.AjustesAvisos()
    /** Configuración › General › Controles, Teclado en pantalla y Puntero con el stick. */
    val controles = com.aio.entrada.AjustesControles()

    /** Portada enfocada en el Inicio (con el control o el teclado). */
    var enfocadoInicio by mutableIntStateOf(0)
    /** El Inicio Carrusel: enfoque en los botones, panel de filtros y filtros puestos (mientras AIO está abierto). */
    val carrusel = com.aio.inicio.EstadoCarrusel()

    /** Abre el menú lateral (cierra el centro de notificaciones si estaba). */
    fun abrirMenuLateral() {
        centroAvisos = false
        menuPrincipal = true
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

private fun escribirApariencia(a: AjustesApariencia) =
    listOf(a.efecto.name, a.nivel.name, a.tinte.name, a.aplicaA.joinToString(",") { it.name }, a.solidoSinCargador, a.pausarEnJuego).joinToString(";")

private fun leerApariencia(s: String): AjustesApariencia {
    val c = s.split(";")
    return AjustesApariencia(
        enumO<EfectoCapas>(c[0]) ?: EfectoCapas.LiquidGlass, enumO<NivelVidrio>(c[1]) ?: NivelVidrio.Normal, enumO<TinteCapas>(c[2]) ?: TinteCapas.Neutro,
        c[3].split(",").mapNotNull { enumO<CapaConEfecto>(it) }.toSet(), c[4].toBoolean(), c[5].toBoolean(),
    )
}
