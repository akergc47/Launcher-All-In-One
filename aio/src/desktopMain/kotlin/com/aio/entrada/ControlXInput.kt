package com.aio.entrada

import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Lee los controles XInput (Xbox, Legion Go y compatibles) 60 veces por segundo y manda sus botones al
 * [Despachador]. Las direcciones (cruceta o palanca izquierda) se repiten si se mantienen: la primera vez al
 * pulsar, luego a los 400 ms y cada 120 ms. Los gatillos cuentan como botón a la mitad. Solo en Windows.
 */
class ControlXInput(private val despachador: Despachador) {
    private interface XInput : Library {
        fun XInputGetState(indice: Int, estado: Pointer): Int
    }

    private val lib: XInput? = runCatching {
        if (!System.getProperty("os.name", "").contains("win", true)) null
        else listOf("xinput1_4", "xinput9_1_0", "xinput1_3").firstNotNullOfOrNull { n -> runCatching { Native.load(n, XInput::class.java) }.getOrNull() }
    }.getOrNull()

    /**
     * XInputGetStateEx (sin nombre, ordinal 100 de xinput1_4 / xinput1_3): lo mismo que XInputGetState más el botón
     * Guía (Xbox). Si no está, el botón Guía no se lee (la tecla Inicio hace lo mismo).
     */
    private val conGuia: com.sun.jna.Function? = runCatching {
        if (lib == null) null
        else {
            val k = com.sun.jna.platform.win32.Kernel32.INSTANCE
            listOf("xinput1_4.dll", "xinput1_3.dll").firstNotNullOfOrNull { n ->
                runCatching { k.GetModuleHandle(n)?.let { h -> k.GetProcAddress(h, 100) }?.let { com.sun.jna.Function.getFunction(it) } }.getOrNull()
            }
        }
    }.getOrNull()

    private fun leerEstado(i: Int, estado: Pointer): Int =
        conGuia?.let { f -> runCatching { f.invokeInt(arrayOf<Any>(i, estado)) }.getOrNull() } ?: lib!!.XInputGetState(i, estado)

    private var trabajo: Job? = null

    fun iniciar(alcance: CoroutineScope) {
        if (lib == null || trabajo != null) return
        trabajo = alcance.launch(Dispatchers.Default) { leer() }
    }

    fun detener() { trabajo?.cancel(); trabajo = null }

    private suspend fun leer() {
        val estado = Memory(24) // XINPUT_STATE (16) y lo que XInputGetStateEx agregue
        val antes = mutableSetOf<Boton>()
        val desde = HashMap<Boton, Long>()
        val ultimaRepeticion = HashMap<Boton, Long>()
        var palancaX = 0
        var palancaY = 0
        var vueltasSinControl = 0
        // XInputGetState tarda en los lugares sin control: esos se revisan cada 2 s, no en cada vuelta
        val conectados = BooleanArray(4)
        var vuelta = 0
        while (kotlinx.coroutines.currentCoroutineContext().isActive) {
            val ahora = mutableSetOf<Boton>()
            var conectado = false
            val revisarTodos = vuelta++ % 120 == 0 || conectados.none { it }
            for (i in 0 until 4) {
                if (!conectados[i] && !revisarTodos) continue
                conectados[i] = leerEstado(i, estado) == 0
                if (!conectados[i]) continue
                conectado = true
                val b = estado.getShort(4).toInt() and 0xFFFF
                fun si(mascara: Int, boton: Boton) { if (b and mascara != 0) ahora += boton }
                si(0x0001, Boton.Arriba); si(0x0002, Boton.Abajo); si(0x0004, Boton.Izquierda); si(0x0008, Boton.Derecha)
                si(0x0010, Boton.Menu); si(0x0020, Boton.Vista)
                si(0x0100, Boton.LB); si(0x0200, Boton.RB); si(0x0400, Boton.Guia)
                si(0x1000, Boton.A); si(0x2000, Boton.B); si(0x4000, Boton.X); si(0x8000, Boton.Y)
                if ((estado.getByte(6).toInt() and 0xFF) > 127) ahora += Boton.LT
                if ((estado.getByte(7).toInt() and 0xFF) > 127) ahora += Boton.RT
                // palanca izquierda, con un margen para que no tiemble (entra a la mitad, sale a un tercio)
                val lx = estado.getShort(8).toInt()
                val ly = estado.getShort(10).toInt()
                palancaX = when { lx > 16000 -> 1; lx < -16000 -> -1; kotlin.math.abs(lx) < 11000 -> 0; else -> palancaX }
                palancaY = when { ly > 16000 -> 1; ly < -16000 -> -1; kotlin.math.abs(ly) < 11000 -> 0; else -> palancaY }
                if (palancaX > 0) ahora += Boton.Derecha
                if (palancaX < 0) ahora += Boton.Izquierda
                if (palancaY > 0) ahora += Boton.Arriba
                if (palancaY < 0) ahora += Boton.Abajo
            }
            // Vista + Menú juntos: menú rápido
            if (Boton.Vista in ahora && Boton.Menu in ahora) { ahora -= Boton.Vista; ahora -= Boton.Menu; ahora += Boton.MenuRapido }
            val t = System.currentTimeMillis()
            val eventos = mutableListOf<EventoEntrada>()
            for (b in ahora - antes) { eventos += EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control); desde[b] = t; ultimaRepeticion[b] = t }
            for (b in antes - ahora) { eventos += EventoEntrada(b, TipoEvento.Soltar, Aparato.Control); desde.remove(b) }
            for (b in ahora intersect antes) {
                if (b !in Direcciones) continue
                val d0 = desde[b] ?: continue
                val r = ultimaRepeticion[b] ?: d0
                if (t - d0 >= 400 && t - r >= 120) { eventos += EventoEntrada(b, TipoEvento.Repetir, Aparato.Control); ultimaRepeticion[b] = t }
            }
            antes.clear(); antes += ahora
            if (conectado) vueltasSinControl = 0 else vueltasSinControl++
            val hay = conectado || vueltasSinControl < 4
            if (eventos.isNotEmpty() || hay != despachador.hayControl) {
                withContext(Dispatchers.Main) {
                    despachador.hayControl = hay
                    eventos.forEach { despachador.enviar(it) }
                }
            }
            delay(if (conectado) 16 else 500)
        }
    }

    private companion object {
        val Direcciones = setOf(Boton.Arriba, Boton.Abajo, Boton.Izquierda, Boton.Derecha)
    }
}
