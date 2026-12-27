package com.aio.reproduccion

import com.aio.juegos.motor.DetectorLossless
import com.aio.juegos.motor.ExternalApps
import com.aio.juegos.motor.HotkeySender
import com.aio.juegos.motor.ProcessRunner
import com.aio.juegos.motor.ResultadoLossless
import com.aio.juegos.motor.WinEnv
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Lossless Scaling, el mismo para Juegos («Activar al abrir el juego») y para Cine (60 FPS en el
 * reproductor): abrirlo si se encuentra su ejecutable y mandarle su atajo (el de Configuración › Juegos › Mientras juegas).
 * Lossless Scaling aplica el efecto a la ventana que está al frente.
 */
object LosslessScaling {
    /**
     * Un ícono tuyo para el botón del reproductor de Cine: «lossless.png» o «lossless.svg» en la carpeta Iconos de los datos de
     * AIO (hasta 512 KB). Se pasa como imagen incrustada: un SVG así no puede ejecutar nada. null: el dibujo de AIO.
     */
    fun iconoPropio(carpeta: java.io.File = java.io.File(com.aio.datos.Rutas.datos, "Iconos")): String? = runCatching {
        for ((ext, tipo) in listOf("svg" to "svg+xml", "png" to "png")) {
            val f = java.io.File(carpeta, "lossless.$ext").takeIf { it.isFile && it.length() in 1..512L * 1024 } ?: continue
            val b = f.readBytes()
            val bueno = if (ext == "png") b.size > 8 && b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte() && b[2] == 'N'.code.toByte() else "<svg" in String(b, Charsets.UTF_8)
            if (bueno) return@runCatching "data:image/$tipo;base64," + java.util.Base64.getEncoder().encodeToString(b)
        }
        null
    }.getOrNull()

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

    /**
     * El único interruptor de AIO: el botón «LS» del reproductor de Cine y el de Conexiones rápidas son este mismo. Lossless Scaling no
     * dice si está puesto y su atajo lo prende y lo apaga: con dos cuentas, una apagaría lo que la otra prendió.
     */
    val interruptor: LosslessCine by lazy { LosslessCine(enviar = { enviarAtajo(it, com.aio.app.ventanaAio()) }) }

    /** Si ya estaba abierto, su ventana al frente. */
    fun traerAlFrente(): Boolean = compatible && runCatching {
        val suyos = ProcessHandle.allProcesses().filter { p -> p.info().command().orElse("").endsWith(com.aio.juegos.motor.DetectorLossless.Exe, ignoreCase = true) }.map { it.pid() }.toList().toSet()
        com.aio.juegos.motor.SystemActions.focusProcessWindow(suyos)
    }.getOrDefault(false)

    /** ¿Se encontró en esta PC? Mira muchas carpetas: fuera de la interfaz. */
    fun instalado(): Boolean = compatible && buscar().exe != null

    /** ¿Está abierto LosslessScaling.exe? Recorre los programas abiertos: fuera de la interfaz. */
    fun abierto(): Boolean = compatible && ExternalApps.isRunning(ExternalApps.lossless)

    /** Manda [atajo] («ctrl+alt+s») a la ventana de enfrente; false si no se pudo. */
    fun enviarAtajo(atajo: String): Boolean = HotkeySender.send(atajo)

    /** Pone [ventana] al frente (Lossless Scaling la escala a ella) y le manda [atajo]. */
    fun enviarAtajo(atajo: String, ventana: java.awt.Window?): Boolean {
        if (ventana != null) runCatching { com.aio.juegos.motor.SystemActions.focusAwtWindow(ventana) }
        return HotkeySender.send(atajo)
    }
}

/** Lo que se puede hacer con el botón de Lossless Scaling del reproductor. */
enum class DisponibleLossless(val id: String) {
    /** Está abierto: el botón manda el atajo. */
    Abierto("abierto"),
    /** Está en esta PC pero cerrado: el botón lo abre primero. */
    Cerrado("cerrado"),
    /** No se encontró su ejecutable: el botón solo dice dónde se buscó. */
    NoInstalado("no"),
}

/**
 * 60 FPS con Lossless Scaling en el reproductor de Cine: se prende al empezar la película (Configuración › Cine › 60 FPS ›
 * «Activar al empezar una película o serie») y, al salir del reproductor, se apaga.
 *
 * Lossless Scaling no dice si su efecto está puesto: [activo] es la cuenta de AIO (los atajos que mandó en esta película). Empieza
 * apagado y, si lo cambias tú con tu teclado, AIO no se entera: el botón manda el atajo igual y su letrero se
 * empareja con otro toque.
 *
 * [asegurar] y [enviar] son los de [LosslessScaling] (en las pruebas, otros).
 */
class LosslessCine(
    private val asegurar: suspend () -> String? = { LosslessScaling.asegurarAbierto() },
    private val enviar: (String) -> Boolean = { LosslessScaling.enviarAtajo(it) },
) {
    /** AIO mandó el atajo: el efecto corre sobre la película. */
    var activo by androidx.compose.runtime.mutableStateOf(false)
        private set
    /** Se está abriendo Lossless Scaling (tarda unos segundos): otro toque no hace nada. */
    var abriendo by androidx.compose.runtime.mutableStateOf(false)
        private set
    /** Lo que dice el botón (lo pone [revisar]). */
    var disponible by androidx.compose.runtime.mutableStateOf(DisponibleLossless.Cerrado)
        private set

    /** Lo que se vio de Lossless Scaling: si se cerró, su efecto también se fue. */
    fun revisar(d: DisponibleLossless) {
        disponible = d
        if (d != DisponibleLossless.Abierto && !abriendo) activo = false
    }

    /** El botón del reproductor: lo prende o lo apaga. null si salió bien; si no, qué pasó. */
    suspend fun alternar(atajo: String): String? {
        if (abriendo) return null
        if (!activo) return encender(atajo)
        if (!enviar(atajo)) return LosslessScaling.SinAtajo
        activo = false
        return null
    }

    /** Abre Lossless Scaling si hace falta y le manda [atajo]. null si salió bien (o ya estaba prendido); si no, qué pasó. */
    suspend fun encender(atajo: String): String? {
        if (activo) return null
        if (abriendo) return null
        abriendo = true
        try { asegurar()?.let { return it } } finally { abriendo = false }
        disponible = DisponibleLossless.Abierto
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
