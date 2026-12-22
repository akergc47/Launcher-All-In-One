package com.aio.cine.nuvio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nuvio.app.features.player.desktop.NativePlayerController
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * Puente entre AIO y la interfaz del reproductor (resources/player-ui: la página que va encima del video). La página
 * decide qué hace cada botón y qué se ve; AIO le da los datos y hace lo que ella pide. En tres sentidos:
 * - [json]: lo de AIO que viaja con los controles de Nuvio, en `"aio": {…}` (ajustes, menú rápido, estilos…).
 * - [mensaje]: avisos cortos y al momento (un botón del control, una miniatura lista, lo que se está manteniendo).
 * - [evento]: lo que manda la página con un nombre que empieza con «aio», y las respuestas de mpv a AIO.
 *
 * Todo corre en el hilo de la interfaz (el de AWT), como NativePlayerController.
 */
internal object ReproductorAio {
    var control: NativePlayerController? = null
        private set

    /** Lo que hace cada evento de la página: «aioX» o «aioX|texto» (lo pone el reproductor abierto). */
    var alEvento: (tipo: String, texto: String, valor: Double) -> Unit = { _, _, _ -> }

    /** El motor de video ya existe (también cada vez que se cambia de fuente): hay que ponerle lo de AIO otra vez. */
    var alCrearse: () -> Unit = {}

    /** Nuvio cambió el subtítulo principal y con eso quitó todos los externos (también el secundario de AIO). */
    var alQuitarSubtitulos: () -> Unit = {}

    /** Lo que lleva el reproductor abierto en `aio` además de lo de aquí. */
    var extra: JsonObjectBuilder.() -> Unit = {}

    /** El menú rápido está abierto (lo dice la página: Lossless Scaling se pausa mientras tanto). */
    var menuAbierto by mutableStateOf(false)

    /** Las opciones de la ventanita (imagen en imagen) están abiertas: los botones del control son de ella. */
    var opcionesVentanita by mutableStateOf(false)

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
        set(v) { field = v; mensaje(mensajeMantener(v)) }

    /** La imagen en imagen se puede (Windows y macOS): la página pone su botón y su pista solo si es cierto. */
    var imagenEnImagenPosible = false

    fun conectar(c: NativePlayerController) { control = c }

    fun alCrear(c: NativePlayerController) { if (control === c) alCrearse() }

    fun desconectar(c: NativePlayerController) {
        if (control !== c) return
        control = null
        menuAbierto = false
        opcionesVentanita = false
    }

    private fun fps(): Double = control?.propiedadAio("container-fps")?.toDoubleOrNull() ?: 0.0

    /** El video ya se está viendo (mpv reporta sus fotogramas). */
    fun hayImagen(): Boolean = fps() > 0.0

    /** ¿Hay un reproductor conectado? */
    val conectado: Boolean get() = control != null

    /** Vuelve a mandar los controles (algo de AIO cambió). */
    fun refrescar() { control?.reenviarAio() }

    /** Le da el teclado a la página del reproductor. */
    fun darFoco() { control?.requestKeyboardFocus() }

    /** Manda [m] a la página al momento (si aún no carga, se pierde: lo que debe quedar va en [json]). */
    fun mensaje(m: JsonObject) { control?.mensajeAio(m.toString()) }

    /** Un botón del control: «Arriba», «A», «LB»…; [fase]: pulsar, repetir o soltar. */
    fun boton(nombre: String, fase: String) = mensaje(buildJsonObject { put("t", "boton"); put("b", nombre); put("f", fase) })

    /** Una orden: «menu» (abre o cierra el menú rápido), «atras» (un toque de B) u «opciones» (las de la ventanita). */
    fun ordenar(o: String) = mensaje(buildJsonObject { put("t", "orden"); put("o", o) })

    /** El círculo de «mantener»: [Mantenido.desdeMs] es su id (la página arranca el círculo una vez por id). */
    fun mensajeMantener(m: com.aio.entrada.Mantenido?, ahora: Long = System.currentTimeMillis()): JsonObject = buildJsonObject {
        put("t", "mantener")
        if (m != null) { put("id", m.desdeMs); put("etiqueta", m.etiqueta); put("ms", m.duracionMs); put("lleva", (ahora - m.desdeMs).coerceIn(0L, m.duracionMs)) }
    }

    /** Lo de AIO para la página (objeto JSON). */
    fun json(): String = buildJsonObject {
        put("acento", String.format("#%06X", acento and 0xFFFFFF))
        poster?.let { put("poster", it) }
        bateria?.let { put("bateria", it) }
        brillo?.let { put("brillo", it) }
        put("saltarIntro", saltarIntro)
        put("pip", imagenEnImagenPosible)
        putJsonObject("ls") {
            put("disponible", losslessPosible); put("activo", losslessActivo); put("enMenu", losslessEnMenu)
            put("factor", losslessFactor); put("pausa", losslessEnPausa); put("fps", fps().takeIf { it.isFinite() } ?: 0.0)
        }
        extra()
    }.toString()

    /** [controles] (el JSON de Nuvio) con `"aio": [aio]` al final. */
    fun agregarA(controles: String, aio: String): String {
        val t = controles.trimEnd()
        if (aio.isEmpty() || !t.endsWith("}")) return controles
        return t.dropLast(1) + (if (t.length > 2) "," else "") + "\"aio\":" + aio + "}"
    }

    /** Un evento de la página o de mpv; true si era de AIO. */
    fun evento(tipo: String, valor: Double): Boolean {
        if (!tipo.startsWith("aio") && !tipo.startsWith("mpvReply")) return false
        val nombre = tipo.substringBefore('|')
        when (nombre) {
            "aioMenu" -> menuAbierto = valor != 0.0
            "aioOpcionesVentanita" -> opcionesVentanita = valor != 0.0
        }
        alEvento(nombre, tipo.substringAfter('|', ""), valor)
        return true
    }
}
