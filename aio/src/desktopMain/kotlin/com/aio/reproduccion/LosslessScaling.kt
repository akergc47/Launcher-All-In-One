package com.aio.reproduccion

import com.aio.juegos.motor.DetectorLossless
import com.aio.juegos.motor.ExternalApps
import com.aio.juegos.motor.HotkeySender
import com.aio.juegos.motor.ProcessRunner
import com.aio.juegos.motor.ResultadoLossless
import com.aio.juegos.motor.WinEnv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Lossless Scaling, el mismo para Juegos («Activar al abrir el juego») y para Cine (60 FPS en el
 * reproductor): abrirlo si se encuentra su ejecutable y mandarle su atajo (el de Configuración › Juegos › Mientras juegas).
 * Lossless Scaling aplica el efecto a la ventana que está al frente.
 */
object LosslessScaling {
    const val SinAtajo = "No se pudo enviar el atajo de Lossless Scaling."
    const val SoloWindows = "Lossless Scaling solo existe en Windows."

    /** Solo en Windows. */
    val compatible: Boolean get() = WinEnv.isWindows

    /** La ruta que el usuario puso en Configuración (un archivo o la carpeta); null: la que se encuentre sola. Lo pone la app. */
    @Volatile var rutaManual: () -> String? = { null }

    /** Dónde buscarlo (en las pruebas, carpetas de mentira). */
    @Volatile internal var detector: DetectorLossless = DetectorLossless()

    /** Busca LosslessScaling.exe (la ruta del usuario primero) y dice dónde miró. Sin importar cómo lo compraste o instalaste. */
    internal fun buscar(): ResultadoLossless = detector.buscar(rutaManual())

    /** Para Configuración: lo que se ve debajo del campo de ruta («Encontrado: …» o dónde se buscó). */
    internal fun resumenDeteccion(ruta: String?): String {
        if (!compatible) return SoloWindows
        val r = detector.buscar(ruta)
        return r.exe?.let { "Encontrado: $it" } ?: r.resumenUnaLinea()
    }

    /**
     * Lo abre si no está abierto: si el ejecutable existe, se abre (no se pregunta cómo se consiguió). null si quedó
     * abierto; si no, qué pasó (con las rutas donde se buscó).
     */
    suspend fun asegurarAbierto(): String? = withContext(Dispatchers.IO) {
        if (!WinEnv.isWindows) return@withContext SoloWindows
        asegurarAbierto(buscar(), { ExternalApps.isRunning(ExternalApps.lossless) }, { exe -> ProcessRunner.spawn(listOf(exe.toString()), exe.parent?.toFile()) != null })
    }

    /** La parte que no toca el sistema: con [resultado] ya buscado, [abierto] dice si corre y [lanzar] lo abre. */
    internal suspend fun asegurarAbierto(
        resultado: ResultadoLossless,
        abierto: () -> Boolean,
        lanzar: (java.nio.file.Path) -> Boolean,
        esperaMs: Long = 500,
        pausaFinalMs: Long = 2_000,
    ): String? {
        if (abierto()) return null
        val exe = resultado.exe ?: return resultado.mensajeNoEncontrado()
        if (!lanzar(exe)) return "No se pudo abrir Lossless Scaling ($exe)."
        var espera = 0
        while (espera < 30 && !abierto()) { delay(esperaMs); espera++ }
        delay(pausaFinalMs)
        return null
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
 * 60 FPS con Lossless Scaling en el reproductor de Cine: se prende al empezar la película (Configuración › Cine › 60 FPS ›
 * «Activar al empezar una película o serie») y, al salir del reproductor, se apaga.
 *
 * [asegurar] y [enviar] son los de [LosslessScaling] (en las pruebas, otros).
 */
class LosslessCine(
    private val asegurar: suspend () -> String? = { LosslessScaling.asegurarAbierto() },
    private val enviar: (String) -> Boolean = { LosslessScaling.enviarAtajo(it) },
) {
    /** AIO mandó el atajo: el efecto corre sobre la película. */
    var activo = false
        private set

    /** Abre Lossless Scaling si hace falta y le manda [atajo]. null si salió bien (o ya estaba prendido); si no, qué pasó. */
    suspend fun encender(atajo: String): String? {
        if (activo) return null
        asegurar()?.let { return it }
        if (!enviar(atajo)) return LosslessScaling.SinAtajo
        activo = true
        return null
    }

    /** Al cerrar el reproductor: si el efecto corre, se apaga. */
    fun alSalir(atajo: String) {
        if (activo) enviar(atajo)
        activo = false
    }
}
