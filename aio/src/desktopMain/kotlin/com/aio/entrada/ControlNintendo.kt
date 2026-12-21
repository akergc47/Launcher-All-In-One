package com.aio.entrada

/**
 * Joy-Con (I) y (D) y Pro Controller de Nintendo por HID (Bluetooth), con el mapa de bytes que documenta
 * dekuNukem/Nintendo_Switch_Reverse_Engineering. SIN PROBAR con el aparato: los mapas se prueban contra reportes de
 * ejemplo armados a mano (ControlNintendoTest).
 *
 * El control manda por defecto un reporte simple (0x3F); para tener los botones de cada Joy-Con por separado, AIO le pide
 * el reporte estándar (0x30) con la orden 0x03 (modo de reporte de entrada) apenas lo abre ([pedirReporteCompleto]).
 *
 * Reporte 0x30: 0 id, 1 contador, 2 batería (nibble alto: 8 llena, 6 media, 4 baja, 2 crítica, 0 vacía; bit 4 = cargando),
 * 3 botones de la derecha (0x01 Y, 0x02 X, 0x04 B, 0x08 A, 0x10 SR, 0x20 SL, 0x40 R, 0x80 ZR), 4 compartidos (0x01 −,
 * 0x02 +, 0x04 clic de la palanca derecha, 0x08 clic de la izquierda, 0x10 Inicio, 0x20 Captura), 5 botones de la izquierda
 * (0x01 abajo, 0x02 arriba, 0x04 derecha, 0x08 izquierda, 0x10 SR, 0x20 SL, 0x40 L, 0x80 ZL), 6-8 palanca izquierda y
 * 9-11 la derecha (12 bits cada eje: x = d0 | (d1 & 0xF) << 8, y = d1 >> 4 | d2 << 4; centro cerca de 2048).
 * Un Joy-Con solo manda lo suyo (el otro lado va en cero): al leer los dos aparatos y juntarlos salen todos los botones;
 * un solo Joy-Con no tiene todos (el (I) no tiene A, B, X ni Y).
 */
object ControlNintendo {
    const val VendorNintendo = 0x057E
    const val JoyConIzquierdo = 0x2006
    const val JoyConDerecho = 0x2007
    const val ProController = 0x2009

    fun esNintendo(vid: Int, pid: Int) = vid == VendorNintendo && (pid == JoyConIzquierdo || pid == JoyConDerecho || pid == ProController)

    fun nombre(pid: Int) = when (pid) {
        JoyConIzquierdo -> "Joy-Con (I)"
        JoyConDerecho -> "Joy-Con (D)"
        else -> "Pro Controller"
    }

    class Entrada(val pad: LecturaPad, val bateria: String?)

    /** Entiende un reporte estándar 0x30; null si es de otra clase (respuestas a órdenes, reporte simple…). */
    fun parsear(r: ByteArray, largo: Int = r.size): Entrada? {
        if (largo < 12 || (r[0].toInt() and 0xFF) != 0x30) return null
        fun b(i: Int) = r[i].toInt() and 0xFF
        val der = b(3)
        val comp = b(4)
        val izq = b(5)
        val botones = mutableSetOf<Boton>()
        // posición, no letra: la B de Nintendo está abajo (= A de Xbox), la A a la derecha (= B), la Y a la izquierda (= X)
        // y la X arriba (= Y)
        if (der and 0x04 != 0) botones += Boton.A
        if (der and 0x08 != 0) botones += Boton.B
        if (der and 0x01 != 0) botones += Boton.X
        if (der and 0x02 != 0) botones += Boton.Y
        if (der and 0x40 != 0) botones += Boton.RB
        if (der and 0x80 != 0) botones += Boton.RT
        if (izq and 0x01 != 0) botones += Boton.Abajo
        if (izq and 0x02 != 0) botones += Boton.Arriba
        if (izq and 0x04 != 0) botones += Boton.Derecha
        if (izq and 0x08 != 0) botones += Boton.Izquierda
        if (izq and 0x40 != 0) botones += Boton.LB
        if (izq and 0x80 != 0) botones += Boton.LT
        if (comp and 0x01 != 0) botones += Boton.Vista // −
        if (comp and 0x02 != 0) botones += Boton.Menu // +
        if (comp and 0x10 != 0) botones += Boton.Guia // Inicio
        // el clic de cada palanca lo manda su propio Joy-Con (con dos, cada uno el suyo; el Pro Controller, los dos)
        if (comp and 0x08 != 0) botones += Boton.L3
        if (comp and 0x04 != 0) botones += Boton.R3
        val (lx, ly) = palanca12(r, 6)
        val (rx, ry) = palanca12(r, 9)
        return Entrada(LecturaPad(botones, lx, ly, rx, ry), bateria(b(2)))
    }

    /** Una palanca de 12 bits por eje a partir de [i], con el centro en 2048 (Y ya hacia arriba). */
    private fun palanca12(r: ByteArray, i: Int): Pair<Float, Float> {
        val d0 = r[i].toInt() and 0xFF
        val d1 = r[i + 1].toInt() and 0xFF
        val d2 = r[i + 2].toInt() and 0xFF
        val x = d0 or ((d1 and 0x0F) shl 8)
        val y = (d1 shr 4) or (d2 shl 4)
        // sin palanca (el Joy-Con del otro lado) llega todo en cero: eso es «sin inclinar», no «todo a la izquierda»
        if (x == 0 && y == 0) return 0f to 0f
        return ((x - 2048) / 1700f).coerceIn(-1f, 1f) to ((y - 2048) / 1700f).coerceIn(-1f, 1f)
    }

    /** El nibble alto del byte de batería, en palabras. */
    fun bateria(byte: Int): String? = when ((byte shr 4) and 0x0E) {
        8 -> "llena"
        6 -> "media"
        4 -> "baja"
        2 -> "crítica"
        0 -> "vacía"
        else -> null
    }?.let { if (byte and 0x10 != 0) "$it (cargando)" else it }

    /** La orden que pasa al control al reporte estándar: salida 0x01, contador, vibración neutra, orden 0x03 con el valor 0x30. */
    fun pedirReporteCompleto(contador: Int = 0, largo: Int = 49): ByteArray {
        val r = ByteArray(largo)
        r[0] = 0x01
        r[1] = (contador and 0x0F).toByte()
        neutra(r, 2)
        r[10] = 0x03
        r[11] = 0x30
        return r
    }

    private fun neutra(r: ByteArray, desde: Int) {
        // «00 01 40 40» por cada lado: sin vibración
        for (lado in 0..1) {
            r[desde + lado * 4] = 0x00; r[desde + lado * 4 + 1] = 0x01; r[desde + lado * 4 + 2] = 0x40; r[desde + lado * 4 + 3] = 0x40
        }
    }
}
