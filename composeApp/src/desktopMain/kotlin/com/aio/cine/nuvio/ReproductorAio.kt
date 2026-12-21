package com.aio.cine.nuvio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Puente entre AIO y la interfaz HTML del reproductor (resources/player-ui, con aio.css y aio.js encima de la de
 * Nuvio). NativePlayerController lo usa en dos sentidos:
 * - Al mandar los controles a la página les agrega `"aio": {…}` ([json]): el color principal, el menú rápido, 60 FPS
 *   con Lossless Scaling, la batería y la última orden del control ([ordenar], con número para que se haga una vez).
 * - Los eventos de la página que empiezan con «aio» ([evento]) no son de Nuvio: los recibe el motor de Cine.
 *
 * Todo corre en el hilo de la interfaz (el de AWT), como NativePlayerController.
 */
internal object ReproductorAio {
    private var dueno: Any? = null
    private var reenviar: () -> Unit = {}
    private var fps: () -> Double? = { null }
    private var enfocar: () -> Unit = {}

    /** Lo que hace cada evento «aio…» de la página (lo pone el motor de Cine). */
    var alEvento: (tipo: String, valor: Double) -> Unit = { _, _ -> }

    /** El menú rápido está abierto (lo dice la página; con él, la cruceta y A/B del control lo recorren). */
    var menuAbierto by mutableStateOf(false)

    /** Datos de lo que se ve (para «Viendo ahora · Cine»). */
    var poster: String? = null
    var acento: Int = 0xFF7C5CFF.toInt()
    var bateria: Int? = null
    var brillo: Int? = null
    /** Lossless Scaling: se puede (Windows), lo pidió el usuario, está en pausa por el menú. */
    var losslessPosible = false
    var losslessActivo = false
    var losslessEnPausa = false
    var saltarIntro = false
    /** Configuración › Cine › 60 FPS: si «60 FPS (LS)» sale en el menú y el factor elegido (2 o 3). */
    var losslessEnMenu = true
    var losslessFactor = 2

    /** Lo que mantiene el usuario (B para salir, R3 para la imagen en imagen): la página dibuja el círculo encima del video. */
    var mantener: com.aio.entrada.Mantenido? = null

    /** La imagen en imagen se puede (Windows y macOS): la página muestra su pista solo si es cierto. */
    var imagenEnImagenPosible = false

    private var secuencia = 0
    private var orden = ""

    fun conectar(dueno: Any, reenviar: () -> Unit, fps: () -> Double?, enfocar: () -> Unit) {
        this.dueno = dueno
        this.reenviar = reenviar
        this.fps = fps
        this.enfocar = enfocar
    }

    fun desconectar(dueno: Any) {
        if (this.dueno !== dueno) return
        this.dueno = null
        reenviar = {}
        fps = { null }
        enfocar = {}
        menuAbierto = false
    }

    /** El video ya se está viendo (mpv reporta sus fotogramas). */
    fun hayImagen(): Boolean = (fps() ?: 0.0) > 0.0

    /** ¿Hay un reproductor conectado? */
    val conectado: Boolean get() = dueno != null

    /** Vuelve a mandar los controles (algo de AIO cambió). */
    fun refrescar() = reenviar()

    /** Le da el teclado a la página del reproductor. */
    fun darFoco() = enfocar()

    /** Una orden del control para la página: «abrir», «cerrar», «arriba», «abajo», «izquierda», «derecha», «elegir». */
    fun ordenar(o: String) {
        secuencia++
        orden = o
        reenviar()
    }

    /** Lo de AIO para la página (objeto JSON). */
    fun json(): String = buildString {
        append('{')
        append("\"on\":true")
        append(",\"accent\":\"").append(String.format("#%06X", acento and 0xFFFFFF)).append('"')
        append(",\"menu\":").append(menuAbierto)
        append(",\"seq\":").append(secuencia)
        append(",\"cmd\":\"").append(orden).append('"')
        poster?.let { append(",\"poster\":\"").append(escapar(it)).append('"') }
        bateria?.let { append(",\"battery\":").append(it) }
        brillo?.let { append(",\"brightness\":").append(it) }
        append(",\"skipIntro\":").append(saltarIntro)
        append(",\"pip\":").append(imagenEnImagenPosible)
        mantener?.let { m ->
            // id: cuándo empezó (la página arranca el círculo una vez por id); elapsed: lo que ya llevaba al mandarse
            val llevaba = (System.currentTimeMillis() - m.desdeMs).coerceIn(0L, m.duracionMs)
            append(",\"hold\":{\"id\":").append(m.desdeMs).append(",\"label\":\"").append(escapar(m.etiqueta))
            append("\",\"ms\":").append(m.duracionMs).append(",\"elapsed\":").append(llevaba).append('}')
        }
        append(",\"ls\":{")
        append("\"available\":").append(losslessPosible)
        append(",\"active\":").append(losslessActivo)
        append(",\"show\":").append(losslessEnMenu)
        append(",\"factor\":").append(losslessFactor)
        append(",\"paused\":").append(losslessEnPausa)
        fps()?.takeIf { it > 0.0 && it.isFinite() }?.let { append(",\"fps\":").append(String.format(java.util.Locale.ROOT, "%.3f", it)) }
        append('}')
        append('}')
    }

    /** [controles] (el JSON de Nuvio) con `"aio": [aio]` al final. */
    fun agregarA(controles: String, aio: String): String {
        val t = controles.trimEnd()
        if (aio.isEmpty() || !t.endsWith("}")) return controles
        return t.dropLast(1) + (if (t.length > 2) "," else "") + "\"aio\":" + aio + "}"
    }

    /** Un evento de la página; true si era de AIO. */
    fun evento(tipo: String, valor: Double): Boolean {
        if (!tipo.startsWith("aio")) return false
        if (tipo == "aioMenu") menuAbierto = valor != 0.0
        alEvento(tipo, valor)
        return true
    }

    private fun escapar(s: String): String = buildString {
        s.forEach { c ->
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (c < ' ') append(String.format("\\u%04x", c.code)) else append(c)
            }
        }
    }
}
