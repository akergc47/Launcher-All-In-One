package com.aio.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.composed
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.Boton
import com.aio.ui.BotonIcono
import com.aio.ui.CajaCss
import com.aio.ui.DatosCss
import com.aio.ui.FilaCss
import com.aio.ui.Kbd
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.bordeCss
import com.aio.ui.texto
import kotlin.math.floor
import kotlin.math.max

/** Secciones de AIO en el orden de la barra (LB/RB). */
enum class Seccion(val titulo: String, val icono: () -> ImageVector) {
    Inicio("Inicio", { AioIconos.Inicio }),
    Juegos("Juegos", { AioIconos.Juegos }),
    Musica("Música", { AioIconos.Musica }),
    Cine("Cine", { AioIconos.Cine }),
}

/** Qué hacen los botones de la barra (los pone la app; en las capturas no hacen nada). */
class AccionesBarra(
    val alElegirSeccion: (Seccion) -> Unit = {},
    val alAbrirConfiguracion: () -> Unit = {},
    val alBuscar: () -> Unit = {},
    val alAbrirNotificaciones: () -> Unit = {},
)

val LocalAccionesBarra = androidx.compose.runtime.staticCompositionLocalOf { AccionesBarra() }

/** Modo escritorio (sin control conectado); en Big Picture (con control) vale falso. */
val LocalModoEscritorio = androidx.compose.runtime.compositionLocalOf { true }

/** Clic sin efecto de onda (como en las ilustraciones). */
private fun Modifier.alTocar(accion: () -> Unit): Modifier = this.composed {
    this.clickable(androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClick = accion)
}

/** Estado del sistema que muestra la pastilla de la derecha. */
data class EstadoSistema(
    val bateriaControl: Float? = 0.7f,
    val bateriaPc: Int? = 82,
    val hora: String = "7:24 p. m.",
)

/** Lo que muestra la pastilla de estado: AIO lo da con la hora y la batería de verdad; sin dárselo, es el de las ilustraciones. */
val LocalEstadoSistema = androidx.compose.runtime.compositionLocalOf { EstadoSistema() }

/**
 * Barra de arriba de todas las secciones: AIO a la izquierda; LB, la sección activa (pastilla con el color principal)
 * y las demás, RB al centro; buscar, notificaciones, engrane, estado y perfil a la derecha.
 * Rejilla «1fr auto 1fr» con 18 de separación y relleno 14×32, como en las ilustraciones.
 */
@Composable
fun BarraSuperior(
    activa: Seccion?,
    modifier: Modifier = Modifier,
    enConfiguracion: Boolean = false,
    estado: EstadoSistema = LocalEstadoSistema.current,
    /** «minmax(0,1fr) auto minmax(0,1fr)» (algunas ilustraciones): los lados miden igual aunque la derecha no quepa. */
    ladosIguales: Boolean = false,
) {
    val acento = LocalAioTema.current.acento
    val acciones = LocalAccionesBarra.current
    RejillaTresColumnas(
        modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 32.dp),
        separacion = 18.dp,
        ladosIguales = ladosIguales,
        izquierda = {
            CajaCss(
                Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(acento),
                alineacion = Alignment.Center,
            ) { Texto("AIO", texto(12.sp, FontWeight.ExtraBold), sinCorte = true) }
        },
        centro = {
            // justify-content:center no mueve nada: la columna del centro ya mide lo que su contenido
            FilaCss(separacion = 6.dp, envolver = true) {
                Kbd("LB", Modifier.padding(end = 4.dp))
                Seccion.entries.forEach { s ->
                    if (s == activa) {
                        Boton(
                            Modifier.alTocar { acciones.alElegirSeccion(s) },
                            fondo = acento,
                            forma = RoundedCornerShape(999.dp),
                            relleno = PaddingValues(vertical = 9.dp, horizontal = 16.dp),
                        ) {
                            AioIcono(s.icono(), Color.White, 18.dp)
                            Texto(s.titulo, texto(14.sp, color = Color.White), sinCorte = true)
                        }
                    } else {
                        BotonIcono(s.icono(), Modifier.alTocar { acciones.alElegirSeccion(s) }, tamanoIcono = 21.dp)
                    }
                }
                Kbd("RB", Modifier.padding(start = 4.dp))
            }
        },
        derecha = {
            FilaCss(separacion = 4.dp) {
                BotonIcono(AioIconos.Buscar, Modifier.alTocar(acciones.alBuscar))
                // la campana; con avisos sin ver, un punto rojo (en las capturas no hay avisos)
                val sinLeer = (com.aio.avisos.LocalAvisos.current?.sinLeer ?: 0) > 0
                CajaCss {
                    BotonIcono(AioIconos.Campana, Modifier.alTocar(acciones.alAbrirNotificaciones))
                    if (sinLeer) com.aio.avisos.PuntoSinLeer(Modifier.padding(start = 26.dp, top = 8.dp))
                }
                if (enConfiguracion) BotonIcono(AioIconos.Engrane, Modifier.alTocar(acciones.alAbrirConfiguracion), color = Color.White, fondo = acento)
                else BotonIcono(AioIconos.Engrane, Modifier.alTocar(acciones.alAbrirConfiguracion))
                PastillaEstado(estado)
                Box(
                    Modifier.padding(start = 2.dp).size(34.dp).clip(CircleShape).background(AioColores.Circulo),
                    contentAlignment = Alignment.Center,
                ) { AioIcono(AioIconos.Usuario, AioColores.TextoSecundario, 18.dp) }
            }
        },
    )
}

@Composable
private fun PastillaEstado(estado: EstadoSistema) {
    FilaCss(
        Modifier.clip(RoundedCornerShape(999.dp)).background(AioColores.Tarjeta).padding(vertical = 8.dp, horizontal = 12.dp),
        separacion = 8.dp,
    ) {
        AioIcono(AioIconos.Wifi, AioColores.TextoSecundario, 17.dp)
        AioIcono(AioIconos.Bluetooth, AioColores.TextoSecundario, 17.dp)
        AioIcono(AioIconos.Volumen, AioColores.TextoSecundario, 17.dp)
        if (estado.bateriaControl != null) {
            FilaCss(
                Modifier.clip(RoundedCornerShape(999.dp)).background(AioColores.Verde.copy(alpha = 0.16f)).padding(vertical = 4.dp, horizontal = 9.dp),
                separacion = 5.dp,
            ) {
                AioIcono(AioIconos.Juegos, AioColores.Verde, 18.dp)
                IconoBateria(estado.bateriaControl)
            }
        }
        if (estado.bateriaPc != null) {
            FilaCss(separacion = 5.dp) {
                AioIcono(AioIconos.BateriaPc, AioColores.TextoSecundario, 17.dp)
                Texto("${estado.bateriaPc}%", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
            }
        }
        Texto(estado.hora, texto(14.sp, FontWeight.SemiBold, AioColores.TextoSecundario), sinCorte = true)
    }
}

/**
 * Pila del control: caja de 24×12 con borde de 1.5 y relleno de 1.5, la carga al porcentaje del interior
 * y el borne de 2×5 (como en la ilustración: el interior mide 24 − 2·borde − 3 de ancho y 12 − 2·borde − 3 de alto).
 */
@Composable
private fun IconoBateria(nivel: Float) {
    val borde = bordeCss(1.5.dp)
    FilaCss(separacion = 2.dp) {
        Box(Modifier.size(24.dp, 12.dp).border(borde, AioColores.TextoSecundario, RoundedCornerShape(3.dp)).padding(borde + 1.5.dp)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(nivel.coerceIn(0f, 1f)).clip(RoundedCornerShape(1.dp)).background(AioColores.Verde))
        }
        Box(Modifier.size(2.dp, 5.dp).clip(RoundedCornerShape(topEnd = 1.dp, bottomEnd = 1.dp)).background(AioColores.TextoSecundario))
    }
}

/**
 * grid-template-columns: 1fr auto 1fr. La columna del centro mide lo que su contenido; las dos de los lados se
 * reparten el resto, salvo que la derecha no quepa: entonces la derecha toma su ancho y la izquierda lo que quede
 * (como CSS). La derecha va pegada al final (justify-self: end). Todo con las medidas exactas de cada lado.
 */
@Composable
fun RejillaTresColumnas(
    modifier: Modifier,
    separacion: androidx.compose.ui.unit.Dp,
    ladosIguales: Boolean = false,
    /** Alto fijo de la rejilla (cada hijo va centrado en él con su alto exacto, como align-items:center). */
    altoFijo: androidx.compose.ui.unit.Dp? = null,
    izquierda: @Composable () -> Unit,
    centro: @Composable () -> Unit,
    derecha: @Composable () -> Unit,
) {
    Layout(contents = listOf(izquierda, centro, derecha), modifier = modifier) { (l, c, r), restr ->
        val sep = separacion.toPx()
        val total = restr.maxWidth.toFloat()
        val libre = Constraints(maxWidth = restr.maxWidth, maxHeight = restr.maxHeight)
        fun exacto(m: Measurable, p: Placeable) =
            p.width - ((m.parentData as? DatosCss)?.sobraAncho ?: 0f)
        val pc = c.map { it.measure(libre) }
        val anchoC = c.indices.maxOfOrNull { exacto(c[it], pc[it]) } ?: 0f
        val lado = max(0f, (total - anchoC - 2 * sep) / 2f)
        val pr = r.map { it.measure(libre) }
        val anchoR = r.indices.maxOfOrNull { exacto(r[it], pr[it]) } ?: 0f
        val izq = if (anchoR > lado && !ladosIguales) max(0f, total - anchoC - 2 * sep - anchoR) else lado
        val pl = l.map { it.measure(Constraints(maxWidth = floor(izq).toInt(), maxHeight = restr.maxHeight)) }
        val alto = altoFijo?.roundToPx() ?: (listOf(pl, pc, pr).flatten().maxOfOrNull { it.height } ?: 0)
        fun px(v: Float) = floor(v + 0.5f).toInt()
        // coloca y le pasa al hijo lo que se redondeó (ver DatosCss.residuoX)
        fun Placeable.PlacementScope.colocar(m: Measurable, p: Placeable, x: Float) {
            val d = m.parentData as? DatosCss
            d?.residuoX = x - px(x)
            if (altoFijo != null) {
                val y = (alto - (p.height - (d?.sobraAlto ?: 0f))) / 2f
                d?.residuoY = y - px(y)
                p.place(px(x), px(y))
            } else p.place(px(x), (alto - p.height) / 2)
        }
        layout(restr.maxWidth, alto) {
            l.indices.forEach { i -> colocar(l[i], pl[i], 0f) }
            c.indices.forEach { i -> colocar(c[i], pc[i], izq + sep) }
            r.indices.forEach { i -> colocar(r[i], pr[i], total - exacto(r[i], pr[i])) }
        }
    }
}
