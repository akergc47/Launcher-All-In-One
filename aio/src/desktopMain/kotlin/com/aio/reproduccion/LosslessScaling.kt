package com.aio.reproduccion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.aio.juegos.motor.ExternalApps
import com.aio.juegos.motor.HotkeySender
import com.aio.juegos.motor.WinEnv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Lossless Scaling, el mismo para Juegos («Activar al abrir el juego») y para Cine (60 FPS desde el menú rápido del
 * reproductor): abrirlo si está instalado y mandarle su atajo (el de Configuración › Juegos › Rendimiento en juego).
 * Lossless Scaling aplica el efecto a la ventana que está al frente.
 */
object LosslessScaling {
    const val NoInstalado = "Lossless Scaling no está instalado: AIO solo lo activa si ya lo tienes."
    const val SinAtajo = "No se pudo enviar el atajo de Lossless Scaling."

    /** Solo en Windows. */
    val compatible: Boolean get() = WinEnv.isWindows

    /** Lo abre si no está abierto (solo si está instalado). null si quedó abierto; si no, qué pasó. */
    suspend fun asegurarAbierto(): String? = withContext(Dispatchers.IO) {
        if (!WinEnv.isWindows) return@withContext NoInstalado
        val app = ExternalApps.lossless
        val abierto = ExternalApps.isRunning(app)
        if (!abierto && ExternalApps.find(app, null) == null) return@withContext NoInstalado
        if (!abierto) {
            ExternalApps.launch(app, null)
            var espera = 0
            while (espera < 30 && !ExternalApps.isRunning(app)) { delay(500); espera++ }
            delay(2_000)
        }
        null
    }

    /** Manda [atajo] («ctrl+alt+s») a la ventana de enfrente; false si no se pudo. */
    fun enviarAtajo(atajo: String): Boolean = HotkeySender.send(atajo)

    /** Pone [ventana] al frente (Lossless Scaling la escala a ella) y le manda [atajo]. */
    fun enviarAtajo(atajo: String, ventana: java.awt.Window?): Boolean {
        if (ventana != null) runCatching { com.aio.juegos.motor.SystemActions.focusAwtWindow(ventana) }
        return HotkeySender.send(atajo)
    }
}

/**
 * 60 FPS con Lossless Scaling en el reproductor de Cine (menú rápido). Mientras el menú está abierto el efecto se
 * pausa (se manda el atajo) y vuelve al cerrarlo; al salir del reproductor se apaga.
 *
 * [asegurar] y [enviar] son los de [LosslessScaling] (en las pruebas, otros).
 */
class LosslessCine(
    private val asegurar: suspend () -> String? = { LosslessScaling.asegurarAbierto() },
    private val enviar: (String) -> Boolean = { LosslessScaling.enviarAtajo(it) },
) {
    /** Lo pidió el usuario (en el menú: «Activo»). */
    var activo by androidx.compose.runtime.mutableStateOf(false)
        private set
    /** Activo pero apagado mientras se ve el menú rápido. */
    var enPausa by androidx.compose.runtime.mutableStateOf(false)
        private set

    /** El efecto está corriendo ahora (activo y sin pausa). */
    val corriendo: Boolean get() = activo && !enPausa

    /** «60 FPS (LS)» en el menú: lo prende o lo apaga. null si salió bien; si no, qué pasó. */
    suspend fun alternar(atajo: String, menuAbierto: Boolean): String? {
        if (activo) {
            val e = if (corriendo && !enviar(atajo)) LosslessScaling.SinAtajo else null
            activo = false
            enPausa = false
            return e
        }
        asegurar()?.let { return it }
        activo = true
        if (menuAbierto) {
            // se prende al cerrar el menú
            enPausa = true
            return null
        }
        if (!enviar(atajo)) { activo = false; return LosslessScaling.SinAtajo }
        enPausa = false
        return null
    }

    fun alAbrirMenu(atajo: String) {
        if (corriendo && enviar(atajo)) enPausa = true
    }

    fun alCerrarMenu(atajo: String) {
        if (activo && enPausa && enviar(atajo)) enPausa = false
    }

    /** Al cerrar el reproductor: si el efecto corre, se apaga. */
    fun alSalir(atajo: String) {
        if (corriendo) enviar(atajo)
        activo = false
        enPausa = false
    }
}

/** Lo del sistema que usa el menú rápido del reproductor (batería, brillo, captura y energía). */
object SistemaAio {
    /** Porcentaje de batería del equipo (null: sin batería o desconocido). */
    fun bateria(): Int? = com.aio.juegos.motor.SystemActions.stats().batteryPercent

    /** Brillo de la pantalla (0–100; null si la pantalla no deja cambiarlo). */
    fun brillo(): Int? = if (WinEnv.isWindows) runCatching { com.aio.juegos.motor.WinControls.brightness() }.getOrNull() else null

    fun ponerBrillo(nivel: Int): Boolean = WinEnv.isWindows && runCatching { com.aio.juegos.motor.WinControls.setBrightness(nivel) }.getOrDefault(false)

    /** Guarda una captura de toda la pantalla en [carpeta]; devuelve el archivo (null si falló). */
    fun captura(carpeta: java.nio.file.Path): java.nio.file.Path? = com.aio.juegos.motor.SystemActions.screenshot(carpeta)

    enum class Energia { Suspender, Reiniciar, Apagar }

    fun energia(e: Energia): Boolean = com.aio.juegos.motor.SystemActions.power(
        when (e) {
            Energia.Suspender -> com.aio.juegos.motor.PowerAction.SLEEP
            Energia.Reiniciar -> com.aio.juegos.motor.PowerAction.RESTART
            Energia.Apagar -> com.aio.juegos.motor.PowerAction.SHUTDOWN
        },
    )
}
