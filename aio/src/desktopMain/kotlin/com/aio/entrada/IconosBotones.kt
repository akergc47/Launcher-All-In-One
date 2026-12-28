package com.aio.entrada

/**
 * Qué íconos llevan las leyendas: los de la marca [familia] o, con [teclas], los del teclado.
 *
 * Cómo se sabe la marca (Windows): el DualSense, los Joy-Con y el Pro Controller se leen por HID y dicen quiénes son (fabricante y
 * producto). Por XInput todos se presentan igual, así que lo que llega por ahí es «Xbox», menos cuando hay un DualShock conectado y un solo
 * control XInput: entonces ese XInput es el que imita Steam o DS4Windows (ver [familiaDeXInput]). Un control de otra marca que se hace
 * pasar por Xbox sin decirlo sale como Xbox: para eso está «Iconos de botones» en Configuración › Control.
 */
data class IconosBotones(val familia: FamiliaControl, val teclas: Boolean) {
    companion object {
        /**
         * Con [estilo] fijo, siempre esos. En «Automático» manda lo último que se usó: la marca [usado] del control o, si fue el teclado o el
         * ratón ([aparato]) o no hay ningún control ([sinControl]), las teclas.
         */
        fun elegir(estilo: EstiloBotones, aparato: Aparato, sinControl: Boolean, usado: FamiliaControl?): IconosBotones = when {
            estilo == EstiloBotones.Teclado -> IconosBotones(usado ?: FamiliaControl.Xbox, true)
            estilo.familia != null -> IconosBotones(estilo.familia, false)
            else -> IconosBotones(usado ?: FamiliaControl.Xbox, aparato == Aparato.Teclado || sinControl)
        }
    }
}

/** La marca de un control por su fabricante, su producto y su nombre. */
internal fun familiaDe(fabricante: Int, nombre: String = ""): FamiliaControl {
    val n = nombre.lowercase()
    return when {
        fabricante == DualSense.VendorSony || listOf("dualsense", "dualshock", "playstation", "ps4", "ps5").any { it in n } -> FamiliaControl.PlayStation
        fabricante == VendorNintendo || listOf("joy-con", "pro controller", "nintendo").any { it in n } -> FamiliaControl.Nintendo
        else -> FamiliaControl.Xbox
    }
}

private const val VendorNintendo = 0x057E

/** DualShock 4 (sus dos versiones y su adaptador USB): AIO no lo lee directo, pero sabe que está. */
internal fun esDualShock4(fabricante: Int, producto: Int) = fabricante == DualSense.VendorSony && producto in setOf(0x05C4, 0x09CC, 0x0BA0)

/** La marca de lo que llega por XInput con [cuantos] controles así y, a la vez, [dualShocks] conectados. */
internal fun familiaDeXInput(cuantos: Int, dualShocks: Int): FamiliaControl = if (dualShocks > 0 && cuantos == 1) FamiliaControl.PlayStation else FamiliaControl.Xbox

/** Cuál control se está usando: el último que presionó un botón o inclinó una palanca. Uno que se queda presionado no le gana al que se acaba de tocar. */
internal class UltimoControl {
    private val antes = HashMap<String, Set<Any>>()

    /** El que se empezó a usar en esta lectura; null: ninguno nuevo. */
    fun paso(lecturas: Map<String, LecturaPad>): String? {
        var nuevo: String? = null
        for ((id, l) in lecturas) {
            val ahora = l.botones + listOfNotNull("izq".takeIf { inclinada(l.lx, l.ly) }, "der".takeIf { inclinada(l.rx, l.ry) })
            if ((ahora - antes[id].orEmpty()).isNotEmpty()) nuevo = id
            antes[id] = ahora
        }
        antes.keys.retainAll(lecturas.keys)
        return nuevo
    }

    private fun inclinada(x: Float, y: Float) = maxOf(kotlin.math.abs(x), kotlin.math.abs(y)) > 0.5f
}
