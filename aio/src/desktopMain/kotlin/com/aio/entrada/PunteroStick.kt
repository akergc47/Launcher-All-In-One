package com.aio.entrada

import java.awt.MouseInfo
import java.awt.Rectangle
import java.awt.Robot
import java.awt.event.InputEvent
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

/** Lo que hace el puntero en pantalla: mover, apretar el botón y rodar la rueda. */
interface SalidaPuntero {
    /** Dónde está el puntero ahora, en la pantalla (null: no se sabe). */
    fun posicion(): Pair<Int, Int>?
    fun mover(x: Int, y: Int)
    fun boton(abajo: Boolean)
    /** Positivo: hacia abajo; negativo: hacia arriba. */
    fun rueda(muescas: Int)
}

/** El ratón del sistema, con java.awt.Robot (en Windows manda el movimiento y los clics con SendInput). Sin pantalla, no hace nada. */
class SalidaRobot : SalidaPuntero {
    private val robot: Robot? by lazy { runCatching { Robot() }.getOrNull() }
    override fun posicion(): Pair<Int, Int>? = runCatching { MouseInfo.getPointerInfo()?.location?.let { it.x to it.y } }.getOrNull()
    override fun mover(x: Int, y: Int) { runCatching { robot?.mouseMove(x, y) } }
    override fun boton(abajo: Boolean) { runCatching { if (abajo) robot?.mousePress(InputEvent.BUTTON1_DOWN_MASK) else robot?.mouseRelease(InputEvent.BUTTON1_DOWN_MASK) } }
    override fun rueda(muescas: Int) { runCatching { robot?.mouseWheel(muescas) } }
}

/**
 * La palanca derecha como ratón, SOLO dentro de AIO: la palanca mueve el puntero (con zona muerta y una curva que da
 * precisión con poca inclinación), A hace clic (mantenerlo arrastra) y LT / RT desplazan hacia arriba / abajo. Se usa el
 * puntero del sistema (con Robot), recortado a las ventanas de AIO ([limites]); fuera de AIO no se mueve nada, porque
 * una palanca que mueve el ratón sobre un juego o sobre otra ventana sería un estorbo, y AIO no puede saber cuándo se quiere.
 *
 * El puntero está «en uso» mientras la palanca se mueva y [segundosEnUso] segundos después; en ese tiempo A, LT y RT son
 * del puntero. La cruceta, la palanca izquierda y B lo devuelven al enfoque de AIO.
 */
class PunteroStick(
    private val activo: () -> Boolean,
    private val velocidad: () -> VelocidadPuntero,
    private val zonaMuerta: () -> ZonaMuertaPuntero,
    private val desplazamiento: () -> VelocidadDesplazamiento,
    /** Las ventanas de AIO en la pantalla (null: no hay dónde). */
    private val limites: () -> Rectangle?,
    /** AIO está al frente (si no, no se hace nada). */
    private val puedeActuar: () -> Boolean,
    private val salida: SalidaPuntero = SalidaRobot(),
    /** Se avisa cuando el puntero empieza a usarse y cuando el clic lo hace él (para no tomar el ratón por teclado). */
    private val alUsarse: () -> Unit = {},
) {
    @Volatile private var enUsoHasta = 0L
    private var restoX = 0f
    private var restoY = 0f
    @Volatile private var botonAbajo = false
    private var ultimaMuesca = 0L

    fun enUso(ahoraMs: Long) = ahoraMs < enUsoHasta

    /** Hay un clic sostenido por el puntero (A). */
    val arrastrando get() = botonAbajo

    /** Un instante: la palanca derecha en ([rx], [ry]) (Y arriba positivo), los [botones] presionados y [dtMs] desde el instante anterior. */
    fun paso(rx: Float, ry: Float, botones: Set<Boton>, dtMs: Long, ahoraMs: Long) {
        if (!activo() || !puedeActuar()) { soltar(); return }
        val area = limites() ?: return
        val (dx, dy) = desplazamientoPx(rx, ry, zonaMuerta().fraccion, velocidad().pxPorSegundo, dtMs)
        if (dx != 0f || dy != 0f) {
            enUsoHasta = ahoraMs + SegundosEnUso * 1000L
            restoX += dx
            restoY += -dy // la pantalla crece hacia abajo
            val mx = restoX.roundToInt()
            val my = restoY.roundToInt()
            if (mx != 0 || my != 0) {
                restoX -= mx; restoY -= my
                val (x, y) = salida.posicion() ?: (area.centerX.toInt() to area.centerY.toInt())
                val nx = (x + mx).coerceIn(area.x, area.x + area.width - 1)
                val ny = (y + my).coerceIn(area.y, area.y + area.height - 1)
                salida.mover(nx, ny)
            }
        }
        if (enUso(ahoraMs)) {
            val arriba = Boton.LT in botones
            val abajo = Boton.RT in botones
            if ((arriba != abajo) && ahoraMs - ultimaMuesca >= desplazamiento().cadaMs) {
                ultimaMuesca = ahoraMs
                alUsarse()
                salida.rueda(if (abajo) 1 else -1)
                enUsoHasta = ahoraMs + SegundosEnUso * 1000L
            }
        }
    }

    /**
     * Antes de la pantalla activa: mientras el puntero está en uso, A hace clic (pulsar baja el botón, soltar lo sube) y
     * LT / RT no cambian de pestaña. Una dirección o B lo dejan de usar y pasan.
     */
    fun interceptar(e: EventoEntrada, ahoraMs: Long = System.currentTimeMillis()): Boolean {
        if (!activo()) return false
        if (!enUso(ahoraMs) && !botonAbajo) return false
        when (e.boton) {
            Boton.Arriba, Boton.Abajo, Boton.Izquierda, Boton.Derecha, Boton.B -> {
                if (e.baja) { soltar(); enUsoHasta = 0L }
                return false
            }
            Boton.A -> {
                when (e.tipo) {
                    TipoEvento.Pulsar -> if (!botonAbajo) { botonAbajo = true; alUsarse(); salida.boton(true) }
                    TipoEvento.Soltar -> if (botonAbajo) { botonAbajo = false; salida.boton(false); enUsoHasta = ahoraMs + SegundosEnUso * 1000L }
                    TipoEvento.Repetir -> {}
                }
                return true
            }
            Boton.LT, Boton.RT -> return true
            else -> return false
        }
    }

    private fun soltar() {
        if (botonAbajo) { botonAbajo = false; salida.boton(false) }
    }

    companion object {
        const val SegundosEnUso = 3

        /**
         * Cuántos píxeles se mueve el puntero en [dtMs] con la palanca en ([rx], [ry]): nada dentro de la zona muerta; fuera,
         * la inclinación que pasa de la zona (de 0 a 1) elevada a 1.6, para que lo poco sea fino y lo mucho rápido.
         */
        fun desplazamientoPx(rx: Float, ry: Float, zona: Float, pxPorSegundo: Float, dtMs: Long): Pair<Float, Float> {
            val m = hypot(rx, ry)
            if (m <= zona || m == 0f) return 0f to 0f
            val fuerza = ((m - zona) / (1f - zona)).coerceIn(0f, 1f).pow(1.6f)
            val px = fuerza * pxPorSegundo * dtMs / 1000f
            return (rx / m) * px to (ry / m) * px
        }
    }
}
