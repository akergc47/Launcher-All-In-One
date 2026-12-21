package com.aio.entrada

import java.util.zip.CRC32

/**
 * DualSense (Sony, 054C:0CE6) y DualSense Edge (054C:0DF2) por HID, con el mapa de bytes que documenta el controlador
 * hid-playstation de Linux (los mismos que usa Windows por HID). SIN PROBAR con el aparato: lo que sí se prueba aquí son
 * estos mapas contra reportes de ejemplo armados a mano (DualSenseTest).
 *
 * Entrada:
 * - USB: reporte 0x01 de 64 bytes; los datos empiezan en el byte 1.
 * - Bluetooth completo: reporte 0x31 de 78 bytes; los datos empiezan en el byte 2 (el 1 es un contador) y al final va un
 *   CRC32 (no se revisa: Windows ya entrega solo reportes válidos).
 * - Bluetooth simple: reporte 0x01 de 10 bytes, el que manda el control hasta que alguien lee su calibración (reporte de
 *   característica 0x05); [ServicioHid] lo lee al abrirlo para que pase al completo.
 * Datos (desde su inicio): 0 X izq, 1 Y izq, 2 X der, 3 Y der, 4 gatillo izq, 5 gatillo der, 6 contador, 7 botones 0
 * (cruceta en el nibble bajo: 0 arriba, 1 arriba-der, 2 der, 3 abajo-der, 4 abajo, 5 abajo-izq, 6 izq, 7 arriba-izq,
 * 8 nada; 0x10 □, 0x20 ✕, 0x40 ○, 0x80 △), 8 botones 1 (0x01 L1, 0x02 R1, 0x04 L2, 0x08 R2, 0x10 Crear, 0x20 Opciones,
 * 0x40 L3, 0x80 R3), 9 botones 2 (0x01 PS, 0x02 panel táctil, 0x04 silencio), 52 estado de la batería.
 * Palancas de 0 a 255 con el centro en 128 y Y hacia abajo.
 */
object DualSense {
    const val VendorSony = 0x054C
    const val ProductoDualSense = 0x0CE6
    const val ProductoDualSenseEdge = 0x0DF2

    fun esDualSense(vid: Int, pid: Int) = vid == VendorSony && (pid == ProductoDualSense || pid == ProductoDualSenseEdge)

    /** Lo que se entendió de un reporte. */
    class Entrada(val pad: LecturaPad, val bateria: Bateria?)

    /** [porcentaje] de 0 a 100; [cargando] y [llena] según el estado que dice el control. */
    data class Bateria(val porcentaje: Int, val cargando: Boolean, val llena: Boolean) {
        val texto: String get() = if (llena) "100 % (llena)" else "$porcentaje %${if (cargando) " (cargando)" else ""}"
    }

    /** Entiende un reporte de entrada; null si no es de los que lleva botones. */
    fun parsear(r: ByteArray, largo: Int = r.size): Entrada? {
        if (largo < 1) return null
        val id = r[0].toInt() and 0xFF
        // dónde empiezan los datos y si hay estado de batería
        val (inicio, completo) = when {
            id == 0x01 && largo >= 64 -> 1 to true
            id == 0x31 && largo >= 78 -> 2 to true
            id == 0x01 && largo >= 10 -> 1 to false
            else -> return null
        }
        fun b(i: Int) = r[inicio + i].toInt() and 0xFF
        val botones = mutableSetOf<Boton>()
        val lx: Float; val ly: Float; val rx: Float; val ry: Float
        val b0: Int; val b1: Int; val b2: Int
        if (completo) {
            lx = palanca8(b(0)); ly = palanca8(b(1), invertir = true); rx = palanca8(b(2)); ry = palanca8(b(3), invertir = true)
            if (b(4) > 127) botones += Boton.LT
            if (b(5) > 127) botones += Boton.RT
            b0 = b(7); b1 = b(8); b2 = b(9)
        } else {
            // simple (Bluetooth): X izq, Y izq, X der, Y der, botones 0, botones 1, botones 2 (contador en los 6 bits altos), L2, R2
            lx = palanca8(b(0)); ly = palanca8(b(1), invertir = true); rx = palanca8(b(2)); ry = palanca8(b(3), invertir = true)
            b0 = b(4); b1 = b(5); b2 = b(6)
            if (b(7) > 127) botones += Boton.LT
            if (b(8) > 127) botones += Boton.RT
        }
        when (b0 and 0x0F) {
            0 -> botones += Boton.Arriba
            1 -> { botones += Boton.Arriba; botones += Boton.Derecha }
            2 -> botones += Boton.Derecha
            3 -> { botones += Boton.Abajo; botones += Boton.Derecha }
            4 -> botones += Boton.Abajo
            5 -> { botones += Boton.Abajo; botones += Boton.Izquierda }
            6 -> botones += Boton.Izquierda
            7 -> { botones += Boton.Arriba; botones += Boton.Izquierda }
        }
        // ✕ (abajo) = A, ○ (derecha) = B, □ (izquierda) = X, △ (arriba) = Y
        if (b0 and 0x20 != 0) botones += Boton.A
        if (b0 and 0x40 != 0) botones += Boton.B
        if (b0 and 0x10 != 0) botones += Boton.X
        if (b0 and 0x80 != 0) botones += Boton.Y
        if (b1 and 0x01 != 0) botones += Boton.LB
        if (b1 and 0x02 != 0) botones += Boton.RB
        if (b1 and 0x04 != 0) botones += Boton.LT
        if (b1 and 0x08 != 0) botones += Boton.RT
        if (b1 and 0x10 != 0) botones += Boton.Vista // Crear
        if (b1 and 0x20 != 0) botones += Boton.Menu // Opciones
        if (b1 and 0x40 != 0) botones += Boton.L3 // clic de la palanca izquierda
        if (b1 and 0x80 != 0) botones += Boton.R3 // clic de la palanca derecha
        if (b2 and 0x01 != 0) botones += Boton.Guia // PS
        val bateria = if (completo && largo > inicio + 52) bateria(r[inicio + 52].toInt() and 0xFF) else null
        return Entrada(LecturaPad(botones, lx, ly, rx, ry), bateria)
    }

    /** El byte de estado: nibble bajo = carga en décimos (0 a 10), nibble alto = 0 descarga, 1 carga, 2 llena. */
    fun bateria(estado: Int): Bateria? {
        val dato = estado and 0x0F
        return when ((estado shr 4) and 0x0F) {
            0x0 -> Bateria((dato * 10 + 5).coerceAtMost(100), cargando = false, llena = false)
            0x1 -> Bateria((dato * 10 + 5).coerceAtMost(100), cargando = true, llena = false)
            0x2 -> Bateria(100, cargando = false, llena = true)
            else -> null
        }
    }

    /**
     * El reporte de salida que pone los motores de vibración ([fuerte] a la izquierda y [debil] a la derecha, de 0 a 255)
     * sin tocar la luz ni lo demás. USB: reporte 0x02 de 63 bytes (más el 0x02: [largo] 64 en Windows). Bluetooth:
     * reporte 0x31 de 78 bytes con su etiqueta ([secuencia] de 0 a 15) y su CRC32.
     */
    fun salidaVibracion(bluetooth: Boolean, fuerte: Int, debil: Int, secuencia: Int = 0, largo: Int = if (bluetooth) 78 else 64): ByteArray {
        val r = ByteArray(largo)
        val comun: Int
        if (bluetooth) {
            r[0] = 0x31
            r[1] = ((secuencia and 0x0F) shl 4).toByte()
            r[2] = 0x10 // etiqueta fija
            comun = 3
        } else {
            r[0] = 0x02
            comun = 1
        }
        // valid_flag0: bit 0 (vibración compatible) y bit 1 (los motores de vibración se eligen en vez del haptic); valid_flag2: bit 2
        r[comun] = 0x03
        r[comun + 38] = 0x04
        r[comun + 2] = debil.coerceIn(0, 255).toByte() // motor derecho (débil)
        r[comun + 3] = fuerte.coerceIn(0, 255).toByte() // motor izquierdo (fuerte)
        if (bluetooth) {
            val crc = CRC32()
            crc.update(0xA2)
            crc.update(r, 0, 74)
            val v = crc.value
            for (i in 0..3) r[74 + i] = ((v shr (8 * i)) and 0xFF).toByte()
        }
        return r
    }
}
