package com.aio.conexiones

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.aio.reproduccion.DisponibleLossless
import com.aio.reproduccion.LosslessCine
import com.aio.reproduccion.LosslessScaling
import com.aio.ui.Texto
import com.aio.ui.titulo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lossless Scaling en Conexiones rápidas. No sabe nada nuevo: la búsqueda, abrirlo y el atajo son los de [LosslessScaling], y
 * [interruptor] es el mismo del botón «LS» del reproductor de Cine.
 */
interface AccesoLossless {
    val interruptor: LosslessCine
    /** El atajo de Configuración › Juegos › Mientras juegas. */
    val atajo: () -> String
    /** Si está abierto, cerrado o no está. [buscar]: mira otra vez las carpetas (tarda más). */
    suspend fun mirar(buscar: Boolean): DisponibleLossless
    /** Lo abre o trae su ventana al frente. null si salió bien; si no, qué pasó. */
    suspend fun abrir(): String?
    /** Dónde se buscó, cuando no está. */
    suspend fun dondeSeBusco(): String
}

/** El de esta PC. */
internal class LosslessDeEstaPc(override val atajo: () -> String) : AccesoLossless {
    override val interruptor get() = LosslessScaling.interruptor
    private var instalado: Boolean? = null

    override suspend fun mirar(buscar: Boolean): DisponibleLossless = withContext(Dispatchers.IO) {
        if (!LosslessScaling.compatible) throw FallaConexion(LosslessScaling.SoloWindows)
        if (LosslessScaling.abierto()) return@withContext DisponibleLossless.Abierto
        val esta = instalado?.takeUnless { buscar } ?: runCatching { LosslessScaling.instalado() }.getOrDefault(false).also { instalado = it }
        if (esta) DisponibleLossless.Cerrado else DisponibleLossless.NoInstalado
    }

    override suspend fun abrir(): String? = withContext(Dispatchers.IO) {
        if (LosslessScaling.abierto()) { LosslessScaling.traerAlFrente(); null }
        else if (!LosslessScaling.instalado()) if (LosslessScaling.compatible) NoEsta else LosslessScaling.SoloWindows
        else LosslessScaling.asegurarAbierto()
    }

    override suspend fun dondeSeBusco(): String = withContext(Dispatchers.IO) { LosslessScaling.buscar().resumenUnaLinea() }

    companion object { const val NoEsta = "No está instalado, o AIO no lo encuentra." }
}

/** Uno de mentira, para las pruebas. */
class LosslessSimulado(var estado: DisponibleLossless = DisponibleLossless.Cerrado) : AccesoLossless {
    /** Los atajos que se mandaron y las veces que se abrió. */
    val enviados = mutableListOf<String>()
    var abiertas = 0
        private set
    override val atajo = { "ctrl+alt+s" }
    override val interruptor = LosslessCine(asegurar = { abrir() }, enviar = { enviados += it; true })
    override suspend fun mirar(buscar: Boolean) = estado
    override suspend fun abrir(): String? {
        if (estado == DisponibleLossless.NoInstalado) return LosslessDeEstaPc.NoEsta
        if (estado == DisponibleLossless.Cerrado) { abiertas++; estado = DisponibleLossless.Abierto }
        return null
    }
    override suspend fun dondeSeBusco() = "No lo encontré. Busqué en: C:\\Program Files (x86)\\Steam\\steamapps\\common\\Lossless Scaling\\LosslessScaling.exe"
}

/** El monograma «LS» del reproductor (base.js, `monogramaLs`): verde encendido; gris y tachado en rojo, apagado. */
@Composable
internal fun MonogramaLs(si: Boolean, lado: Dp, modifier: Modifier = Modifier) {
    val letras = if (si) Color(0xFF06130D) else Color(0xFF6B7490)
    @Composable fun dibujo(d: androidx.compose.ui.graphics.drawscope.DrawScope.(Float) -> Unit) = Canvas(Modifier.size(lado)) { d(size.width / 100f) }
    Box(modifier.size(lado), contentAlignment = Alignment.Center) {
        dibujo { u ->
            if (si) drawRoundRect(Color(0xFF3FCF8E), Offset(6 * u, 6 * u), Size(88 * u, 88 * u), CornerRadius(24 * u))
            else {
                drawRoundRect(Color(0xFF1B2030), Offset(8 * u, 8 * u), Size(84 * u, 84 * u), CornerRadius(22 * u))
                drawRoundRect(letras, Offset(8 * u, 8 * u), Size(84 * u, 84 * u), CornerRadius(22 * u), style = Stroke(4 * u))
            }
        }
        Texto("LS", titulo((lado.value * 0.44f).sp, FontWeight.Bold).copy(color = letras), sinCorte = true)
        if (!si) dibujo { u -> drawLine(Color(0xFFFF6B6B), Offset(14 * u, 86 * u), Offset(86 * u, 14 * u), 7 * u, StrokeCap.Round) }
    }
}
