package com.aio.entrada

import kotlin.math.abs

/**
 * Lo que dice un control en este instante: sus botones (ya como los de un control de Xbox: A es el de abajo, B el de la
 * derecha, X el de la izquierda y Y el de arriba, sea cual sea la marca) y sus palancas, de −1 a 1 (Y positivo = arriba).
 */
data class LecturaPad(
    val botones: Set<Boton> = emptySet(),
    val lx: Float = 0f,
    val ly: Float = 0f,
    val rx: Float = 0f,
    val ry: Float = 0f,
)

/** La marca del control: decide los íconos de los botones (✕ ○ □ △, A B X Y o B A Y X). */
enum class FamiliaControl(val titulo: String) {
    Xbox("Xbox"),
    PlayStation("PlayStation"),
    Nintendo("Nintendo"),
}

/** Un control conectado, tal como lo muestra Configuración › General › Controles. */
data class InfoControl(
    val id: String,
    val nombre: String,
    val familia: FamiliaControl,
    /** «USB», «Bluetooth», «Cable o inalámbrico (XInput)». */
    val conexion: String,
    /** «70 %», «Media», «Con cable»; null si el control no lo dice. */
    val bateria: String? = null,
    /** AIO sabe hacerlo vibrar (Xbox por XInput y DualSense por HID; Joy-Con no). */
    val vibra: Boolean = false,
) {
    /** «USB · batería 70 %». */
    val detalle: String get() = listOfNotNull(conexion, bateria?.let { "batería $it" }).joinToString(" · ")
}

/**
 * Junta lo que dicen todos los controles en una sola lista de botones y manda al [Despachador] solo los cambios: pulsar
 * y soltar, y repetir las direcciones mientras se mantienen (la primera vez al pulsar, luego a los 400 ms y cada 120 ms).
 * Dos aparatos que dicen lo mismo (p. ej. un control de PlayStation y el Xbox virtual de Steam) no duplican nada.
 * Las palancas izquierdas valen como cruceta: entran a [zonaMuerta] de su recorrido y salen a dos tercios de eso.
 * Vista + Menú juntos se vuelven el botón del menú rápido. Por eso Vista y Menú solos cuentan al soltarlos (se mandan
 * Pulsar y Soltar juntos), y solo si no se juntaron con el otro mientras estaban presionados: así Vista + Menú abre el
 * menú rápido y nada más, sin importar cuál se presionó primero (Menú solo abre el menú lateral).
 */
class MezcladorControles(private val zonaMuerta: () -> Float = { ZonaMuertaDeFabrica }) {
    private val antes = mutableSetOf<Boton>()
    private val desde = HashMap<Boton, Long>()
    private val ultimaRepeticion = HashMap<Boton, Long>()
    private var palancaX = 0
    private var palancaY = 0
    /** Vista y Menú presionados en la lectura anterior y los que ya se usaron en Vista + Menú (no cuentan al soltarlos). */
    private val toquesAntes = mutableSetOf<Boton>()
    private val gastados = mutableSetOf<Boton>()

    /** Palanca derecha de lo último leído (la usa el puntero). */
    var derechaX = 0f
        private set
    var derechaY = 0f
        private set

    /** Los eventos de este instante ([ahoraMs]: reloj en milisegundos). */
    fun paso(lecturas: List<LecturaPad>, ahoraMs: Long): List<EventoEntrada> {
        val ahora = mutableSetOf<Boton>()
        var lx = 0f
        var ly = 0f
        var rx = 0f
        var ry = 0f
        for (l in lecturas) {
            ahora += l.botones
            // de cada palanca vale la que más se inclina
            if (abs(l.lx) > abs(lx)) lx = l.lx
            if (abs(l.ly) > abs(ly)) ly = l.ly
            if (abs(l.rx) > abs(rx)) rx = l.rx
            if (abs(l.ry) > abs(ry)) ry = l.ry
        }
        derechaX = rx
        derechaY = ry
        val entra = zonaMuerta().coerceIn(0.15f, 0.9f)
        val sale = entra * 0.67f
        palancaX = when { lx > entra -> 1; lx < -entra -> -1; abs(lx) < sale -> 0; else -> palancaX }
        palancaY = when { ly > entra -> 1; ly < -entra -> -1; abs(ly) < sale -> 0; else -> palancaY }
        if (palancaX > 0) ahora += Boton.Derecha
        if (palancaX < 0) ahora += Boton.Izquierda
        if (palancaY > 0) ahora += Boton.Arriba
        if (palancaY < 0) ahora += Boton.Abajo
        val eventos = mutableListOf<EventoEntrada>()
        // Vista + Menú juntos: menú rápido; Vista o Menú solos, al soltarlos
        val toques = ahora.filterTo(mutableSetOf()) { it in Toques }
        ahora -= Toques
        if (toques.containsAll(Toques)) { ahora += Boton.MenuRapido; gastados += Toques }
        for (b in toquesAntes - toques) {
            if (b !in gastados) {
                eventos += EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control)
                eventos += EventoEntrada(b, TipoEvento.Soltar, Aparato.Control)
            }
            gastados -= b
        }
        toquesAntes.clear(); toquesAntes += toques

        for (b in ahora - antes) { eventos += EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control); desde[b] = ahoraMs; ultimaRepeticion[b] = ahoraMs }
        for (b in antes - ahora) { eventos += EventoEntrada(b, TipoEvento.Soltar, Aparato.Control); desde.remove(b) }
        for (b in ahora intersect antes) {
            if (b !in Direcciones) continue
            val d0 = desde[b] ?: continue
            val r = ultimaRepeticion[b] ?: d0
            if (ahoraMs - d0 >= 400 && ahoraMs - r >= 120) { eventos += EventoEntrada(b, TipoEvento.Repetir, Aparato.Control); ultimaRepeticion[b] = ahoraMs }
        }
        antes.clear(); antes += ahora
        return eventos
    }

    companion object {
        /** Entra a la mitad del recorrido (16000 de 32768, como siempre). */
        const val ZonaMuertaDeFabrica = 0.49f
        private val Direcciones = setOf(Boton.Arriba, Boton.Abajo, Boton.Izquierda, Boton.Derecha)
        /** Los que forman el menú rápido: solos cuentan al soltarlos. */
        private val Toques = setOf(Boton.Vista, Boton.Menu)
    }
}

/** Convierte una palanca de 16 bits con signo (XInput) en −1…1. */
internal fun palanca16(v: Int): Float = (v / 32767f).coerceIn(-1f, 1f)

/** Convierte un byte sin signo de una palanca (0…255, centro 128) en −1…1, con Y hacia arriba si [invertir]. */
internal fun palanca8(v: Int, invertir: Boolean = false): Float {
    val f = ((v and 0xFF) - 127.5f) / 127.5f
    return (if (invertir) -f else f).coerceIn(-1f, 1f)
}
