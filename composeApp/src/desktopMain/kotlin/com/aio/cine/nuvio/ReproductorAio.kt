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
 * - [json]: lo de AIO que viaja con los controles de Nuvio, en `"aio": {…}` (ajustes, estilos…).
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

    /** La relación de aspecto elegida (la pone el reproductor de Cine abierto); null: la de Nuvio. */
    var aspecto: () -> com.aio.cine.reproductor.AspectoVideo? = { null }

    /** Lo que lleva el reproductor abierto en `aio` además de lo de aquí. */
    var extra: JsonObjectBuilder.() -> Unit = {}

    /** Las opciones de la ventanita (imagen en imagen) están abiertas: los botones del control son de ella. */
    var opcionesVentanita by mutableStateOf(false)

    /** Lo que mantiene el usuario (B para salir, R3 para la imagen en imagen): la página dibuja el círculo encima del video. */
    var mantener: com.aio.entrada.Mantenido? = null
        set(v) { field = v; mensaje(mensajeMantener(v)) }

    /** La notificación de descarga de un juego: la página la dibuja encima del video. */
    var descarga: com.aio.cine.DescargaEnPelicula? = null
        set(v) { if (field == v) return; field = v; mensaje(mensajeDescarga(v)) }

    /** La página pidió ocultar o regresar la notificación de descarga. */
    var alOcultarDescarga: () -> Unit = {}

    /** La imagen en imagen se puede (Windows y macOS): la página pone su botón y su pista solo si es cierto. */
    var imagenEnImagenPosible = false

    fun conectar(c: NativePlayerController) { control = c }

    fun alCrear(c: NativePlayerController) { if (control === c) alCrearse() }

    fun desconectar(c: NativePlayerController) {
        if (control !== c) return
        control = null
        opcionesVentanita = false
    }

    private fun fps(): Double = control?.propiedadAio("container-fps")?.toDoubleOrNull() ?: 0.0

    /** El video ya se está viendo (mpv reporta sus fotogramas). */
    fun hayImagen(): Boolean = fps() > 0.0

    /** ¿Hay un reproductor conectado? */
    val conectado: Boolean get() = control != null

    /** Vuelve a mandar los controles (algo de AIO cambió). */
    fun refrescar() { control?.reenviarAio() }

    /** Manda [m] a la página al momento (si aún no carga, se pierde: lo que debe quedar va en [json]). */
    fun mensaje(m: JsonObject) { control?.mensajeAio(m.toString()) }

    /** Un botón del control: «Arriba», «A», «LB»…; [fase]: pulsar, repetir o soltar. */
    fun boton(nombre: String, fase: String) = mensaje(buildJsonObject { put("t", "boton"); put("b", nombre); put("f", fase) })

    /** Una orden: «atras» (un toque de B) u «opciones» (las de la ventanita). */
    fun ordenar(o: String) = mensaje(buildJsonObject { put("t", "orden"); put("o", o) })

    /** Sube o baja el volumen un paso (la página lo cambia y muestra el nivel); devuelve en cuánto queda, null sin reproductor. */
    fun cambiarVolumen(paso: Int): Float? {
        val antes = control?.nivelDeVolumen ?: return null
        mensaje(buildJsonObject { put("t", "orden"); put("o", "volumen"); put("d", paso) })
        return volumenSiguiente(antes, paso)
    }

    /** De 5 en 5 % hasta 200 %, con un descanso en 100 % (igual que `volumen.cambiar` de la página). */
    fun volumenSiguiente(antes: Float, paso: Int): Float {
        val n = Math.round((antes + 0.05f * paso) * 100) / 100f
        return if (antes < 1f && n > 1f) 1f else n.coerceIn(0f, 2f)
    }

    /** El círculo de «mantener»: [Mantenido.desdeMs] es su id (la página arranca el círculo una vez por id). */
    fun mensajeMantener(m: com.aio.entrada.Mantenido?, ahora: Long = System.currentTimeMillis()): JsonObject = buildJsonObject {
        put("t", "mantener")
        if (m != null) { put("id", m.desdeMs); put("etiqueta", m.etiqueta); put("ms", m.duracionMs); put("lleva", (ahora - m.desdeMs).coerceIn(0L, m.duracionMs)) }
    }

    /** La notificación de descarga, o sin ella (solo «t»). */
    fun mensajeDescarga(d: com.aio.cine.DescargaEnPelicula?): JsonObject = buildJsonObject {
        put("t", "descarga")
        if (d != null) {
            put("titulo", d.titulo); put("detalle", d.detalle); put("avance", d.avance); put("tono", d.tono); put("cuantas", d.cuantas)
            put("oculta", d.oculta); put("terminada", d.terminada); put("etiqueta", d.etiqueta)
            d.boton?.let { put("boton", it) }
        }
    }

    /** Lo de AIO para la página (objeto JSON). */
    fun json(): String = buildJsonObject {
        put("pip", imagenEnImagenPosible)
        put("pipDentro", com.nuvio.app.features.player.desktop.DesktopPlayerPictureInPicture.estaDentro)
        // también aquí: si la página cargó después del último mensaje, no se queda sin ella
        put("descarga", mensajeDescarga(descarga))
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
        if (nombre == "aioOpcionesVentanita") opcionesVentanita = valor != 0.0
        if (nombre == "aioDescarga") { alOcultarDescarga(); return true }
        if (nombre == "aioVentanitaArrastrar") {
            val (x, y) = tipo.substringAfter('|', "").split(',').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 } ?: return true
            com.nuvio.app.features.player.desktop.DesktopPlayerPictureInPicture.arrastrarDentro(x, y)
            return true
        }
        if (nombre == "aioVentanitaSoltar") { if (com.nuvio.app.features.player.desktop.DesktopPlayerPictureInPicture.estaDentro) com.aio.app.enfocarLienzo(); return true }
        alEvento(nombre, tipo.substringAfter('|', ""), valor)
        return true
    }
}
