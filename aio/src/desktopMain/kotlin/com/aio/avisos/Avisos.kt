package com.aio.avisos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.aio.ui.AioColores
import com.aio.ui.AioIconos

/*
 * Notificaciones de AIO: lo que pasa mientras la usas (un control que se conecta, una descarga lista, algo que falló, una
 * actualización). No salen encima de nada: se leen en la lista que abre «Notificaciones» en el menú lateral, y mientras haya
 * sin leer, el acceso al menú lleva un punto rojo. Son las de esta sesión.
 */

/** El dibujo de la notificación. */
enum class IconoAviso(val imagen: () -> ImageVector) {
    Control({ AioIconos.Juegos }), Descarga({ AioIconos.Descargar }), Error({ AioIconos.Info }), Info({ AioIconos.Campana })
}

/** Una notificación. [momento]: cuándo pasó (ms). [abrir]: a dónde lleva A o un clic (null: a ningún lado). */
class Aviso(
    val id: Long,
    val titulo: String,
    val detalle: String,
    val icono: IconoAviso,
    val momento: Long,
    /** Algo que falló o hay que ver: en amarillo. */
    val alerta: Boolean = false,
    val abrir: DestinoAviso? = null,
) {
    /** Amarillo (alerta), verde (control, descarga lista) o gris claro. */
    val color: Color get() = when {
        alerta -> AioColores.Naranja
        icono == IconoAviso.Control || icono == IconoAviso.Descarga -> AioColores.Verde
        else -> AioColores.TextoSecundario
    }
}

/** A dónde lleva una notificación. */
enum class DestinoAviso { DescargasJuegos, Juegos, Actualizaciones }

/** Recibe las notificaciones de todo AIO. [reloj]: la hora (en las pruebas, fija). */
class ServicioAvisos(private val reloj: () -> Long = System::currentTimeMillis) {
    /** Las de esta sesión, la más nueva primero. */
    val historial = mutableStateListOf<Aviso>()
    /** Las que llegaron desde que se abrió la lista (el punto rojo y el número del menú). */
    var sinLeer by mutableIntStateOf(0)
        private set
    private var siguienteId = 1L

    fun mandar(titulo: String, detalle: String = "", icono: IconoAviso = IconoAviso.Info, alerta: Boolean = false, abrir: DestinoAviso? = null): Aviso {
        val a = Aviso(siguienteId++, titulo, detalle, icono, reloj(), alerta, abrir)
        historial.add(0, a)
        while (historial.size > MaxHistorial) historial.removeAt(historial.lastIndex)
        sinLeer = (sinLeer + 1).coerceAtMost(historial.size)
        return a
    }

    fun vaciar() {
        historial.clear()
        sinLeer = 0
    }

    fun marcarLeidos() { sinLeer = 0 }

    /** «ahora», «hace 12 min», «hace 2 h». */
    fun hace(a: Aviso): String = textoHace(reloj() - a.momento)

    private companion object {
        const val MaxHistorial = 50
    }
}

/** «ahora», «hace 12 min», «hace 1 h». */
fun textoHace(ms: Long): String {
    val min = ms / 60_000
    return when {
        min < 1 -> "ahora"
        min < 60 -> "hace $min min"
        else -> "hace ${min / 60} h"
    }
}

/** Las notificaciones de AIO (en las capturas no hay: nadie avisa nada). */
val LocalAvisos = staticCompositionLocalOf<ServicioAvisos?> { null }

/** El punto de lo que no se ha leído (sobre el acceso al menú lateral, abajo a la izquierda). */
@Composable
fun PuntoSinLeer(modifier: Modifier = Modifier) {
    Box(modifier.size(8.dp).clip(CircleShape).background(AioColores.Rojo).border(1.dp, AioColores.Fondo, CircleShape))
}
