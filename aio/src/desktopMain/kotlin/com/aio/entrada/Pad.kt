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

/** Un control conectado, tal como lo muestra Configuración › Controles y atajos › Control y botones. */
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
 *
 * Aquí también se reconoce la combinación que abre el menú rápido ([combinacion], de Configuración › Juegos › Menú
 * rápido): sale como el botón [Boton.MenuRapido] y los botones que la forman no hacen otra cosa.
 * - Vista + Menú (de fábrica): Vista y Menú solos cuentan al soltarlos (se mandan Pulsar y Soltar juntos), y solo si no se
 *   juntaron con el otro mientras estaban presionados; así Vista + Menú abre el menú rápido y nada más, sin importar cuál
 *   se presionó primero (Menú solo abre el menú lateral).
 * - Mantener Vista: se mantiene [TiemposMantener.MenuRapido] ms (mientras, [mantenido] dice cuánto va); soltarlo antes
 *   cuenta como un toque de Vista (al soltarlo).
 * - L3 + R3: las dos palancas a la vez; salen sus Soltar para que lo que cada una mantenida hace (música, imagen en
 *   imagen) se cancele.
 * - LB + RB + Abajo: Abajo se pulsa con LB y RB ya presionados; ese Abajo no mueve el enfoque.
 */
class MezcladorControles(private val zonaMuerta: () -> Float = { ZonaMuertaDeFabrica }) {
    private val antes = mutableSetOf<Boton>()
    private val desde = HashMap<Boton, Long>()
    private val ultimaRepeticion = HashMap<Boton, Long>()
    private var palancaX = 0
    private var palancaY = 0
    /** Vista y Menú presionados en la lectura anterior y los que ya se usaron en la combinación (no cuentan al soltarlos). */
    private val toquesAntes = mutableSetOf<Boton>()
    private val gastados = mutableSetOf<Boton>()
    private var vistaDesde = 0L
    private var parejaActiva = false
    private var abajoGastado = false
    private var comboAntes: CombinacionMenuRapido? = null

    /** La combinación que abre el menú rápido (se lee en cada lectura: cambia al momento desde Configuración). */
    var combinacion: () -> CombinacionMenuRapido = { CombinacionMenuRapido.VistaMenu }

    /** Palanca derecha de lo último leído (la usa el puntero). */
    var derechaX = 0f
        private set
    var derechaY = 0f
        private set

    /** Lo que se está manteniendo para abrir el menú rápido (Mantener Vista); null si nada. */
    var mantenido: Mantenido? = null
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
        fun toque(b: Boton) {
            eventos += EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control)
            eventos += EventoEntrada(b, TipoEvento.Soltar, Aparato.Control)
        }

        // la combinación del menú rápido; si cambió, se empieza de cero
        val combo = combinacion()
        if (combo != comboAntes) {
            comboAntes = combo
            toquesAntes.clear(); gastados.clear(); parejaActiva = false; abajoGastado = false; mantenido = null
        }
        // los botones que cuentan al soltarse (porque pueden ser parte de la combinación)
        val delToque = when (combo) {
            CombinacionMenuRapido.VistaMenu -> setOf(Boton.Vista, Boton.Menu)
            CombinacionMenuRapido.MantenerVista -> setOf(Boton.Vista)
            else -> emptySet()
        }
        val toques = ahora.filterTo(mutableSetOf()) { it in delToque }
        ahora -= delToque
        when (combo) {
            CombinacionMenuRapido.VistaMenu -> if (toques.containsAll(delToque)) { ahora += Boton.MenuRapido; gastados += delToque }
            CombinacionMenuRapido.MantenerVista -> {
                if (Boton.Vista in toques) {
                    if (Boton.Vista !in toquesAntes) vistaDesde = ahoraMs
                    if (Boton.Vista !in gastados && ahoraMs - vistaDesde >= TiemposMantener.MenuRapido) {
                        toque(Boton.MenuRapido)
                        gastados += Boton.Vista
                    }
                    mantenido = if (Boton.Vista in gastados) null else Mantenido("menuRapido", "Menú rápido", vistaDesde, TiemposMantener.MenuRapido)
                } else mantenido = null
            }
            CombinacionMenuRapido.L3R3 -> {
                if (Boton.L3 in ahora && Boton.R3 in ahora && !parejaActiva) { parejaActiva = true; toque(Boton.MenuRapido) }
                if (parejaActiva) {
                    if (Boton.L3 !in ahora && Boton.R3 !in ahora) parejaActiva = false
                    else { ahora -= Boton.L3; ahora -= Boton.R3 }
                }
            }
            CombinacionMenuRapido.LbRbAbajo -> {
                if (Boton.Abajo !in ahora) abajoGastado = false
                else if (!abajoGastado && Boton.Abajo !in antes && Boton.LB in ahora && Boton.RB in ahora) { toque(Boton.MenuRapido); abajoGastado = true }
                if (abajoGastado) ahora -= Boton.Abajo
            }
        }
        for (b in toquesAntes - toques) {
            if (b !in gastados) toque(b)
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
    }
}

/** Convierte una palanca de 16 bits con signo (XInput) en −1…1. */
internal fun palanca16(v: Int): Float = (v / 32767f).coerceIn(-1f, 1f)

/** Convierte un byte sin signo de una palanca (0…255, centro 128) en −1…1, con Y hacia arriba si [invertir]. */
internal fun palanca8(v: Int, invertir: Boolean = false): Float {
    val f = ((v and 0xFF) - 127.5f) / 127.5f
    return (if (invertir) -f else f).coerceIn(-1f, 1f)
}
