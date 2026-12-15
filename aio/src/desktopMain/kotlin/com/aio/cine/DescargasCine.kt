package com.aio.cine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo

/** Clave en el mapa de enfoque de una descarga. */
internal data class EnDescarga(val id: String)

/**
 * Descargas de Cine (CineDescargas.dc.html): la lista con su avance y, a la derecha, el espacio que usan y la
 * carpeta. A pausa o reanuda (o reproduce una completa), X elimina (pide confirmar con otra X), Y abre la ficha.
 */
@Composable
internal fun DescargasCine(motor: MotorCine, estado: EstadoCine, mapa: MapaEnfoque) {
    val v = motor.vistaDescargas()
    val acento = LocalAioTema.current.acento
    var porEliminar by remember { mutableStateOf<String?>(null) }
    val enfocada = (mapa.enfocado as? EnDescarga)?.let { e -> v.descargas.indexOfFirst { it.id == e.id }.takeIf { it >= 0 } }
    fun principal(d: DescargaCine) = when (d.estado) {
        EstadoDescargaCine.Completa -> motor.reproducirDescarga(d.id)?.let { estado.abrir(PantallaCine.Reproductor(it)) }
        EstadoDescargaCine.Bajando -> motor.pausarDescarga(d.id)
        else -> motor.reanudarDescarga(d.id)
    }
    ManejarEntrada { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada false
        val d = enfocada?.let { v.descargas[it] } ?: return@ManejarEntrada false
        when (e.boton) {
            Boton.X -> {
                if (porEliminar == d.id) { motor.eliminarDescarga(d.id); porEliminar = null; estado.aviso = "Se eliminó «${d.titulo}»." }
                else { porEliminar = d.id; estado.aviso = "Presiona X otra vez para eliminar «${d.titulo}»." }
                true
            }
            Boton.Y -> { estado.abrir(PantallaCine.Ficha(d.tipo, d.idPadre)); true }
            else -> false
        }
    }
    CajaCss(Modifier.fillMaxSize()) {
        FilaCss(Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, top = 6.dp), separacion = 24.dp, alinear = AlinearCss.Inicio) {
            ColumnaCss(Modifier.pesoCss(1f).fillMaxHeight(), separacion = 10.dp) {
                FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                    Texto("Descargas", titulo(20.sp, FontWeight.Normal), sinCorte = true)
                    val activas = "${v.activas} activa${if (v.activas == 1) "" else "s"}"
                    if (enfocada != null) Texto(posicionDe(enfocada + 1, v.descargas.size, "de ${v.descargas.size} · $activas"), texto(12.sp, FontWeight.Bold), sinCorte = true)
                    else Texto(AnnotatedString("${v.descargas.size} · $activas"), texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                }
                ColumnaCss(Modifier.fillMaxWidth().pesoCss(1f).verticalScroll(rememberScrollState()).padding(4.dp), separacion = 10.dp) {
                    v.descargas.forEach { d ->
                        FilaDescarga(d, mapa.enfocado == EnDescarga(d.id), acento) { principal(d) }
                    }
                    if (v.descargas.isEmpty()) MensajeCine("No hay descargas. En Fuentes, elige una y descárgala para verla sin internet.")
                    Box(Modifier.height(60.dp))
                }
            }
            Espacio(v, acento)
        }
        CapasCine(
            listOf(Pista("A", "Pausar / reanudar"), Pista("X", "Eliminar"), Pista("Y", "Abrir ficha"), Pista("LT", "/ RT Pestañas de Cine"), Pista("B", "Atrás")),
            listOfNotNull("Cine", "Descargas", enfocada?.let { "${it + 1} de ${v.descargas.size}" }),
        )
    }
}

@Composable
private fun FilaDescarga(d: DescargaCine, enfocada: Boolean, acento: Color, alElegir: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    FilaCss(
        Modifier.fillMaxWidth().accion(EnDescarga(d.id), 14.dp, anillo = false, alElegir = alElegir).filaEnfocada(enfocada, 14.dp)
            .clip(forma).background(if (enfocada) AioColores.Boton else AioColores.Tarjeta).border(1.dp, AioColores.BordeTarjeta, forma)
            .padding(13.dp),
        separacion = 16.dp,
    ) {
        CajaCss(Modifier.size(120.dp, 68.dp).clip(RoundedCornerShape(10.dp)).background(colorDe(d.id, d.color))) {
            d.poster?.let { com.aio.ui.ImagenPortada(it, Modifier.fillMaxSize()) }
        }
        ColumnaCss(Modifier.pesoCss(1f), separacion = 6.dp) {
            Texto(d.titulo, texto(14.sp, FontWeight.Bold), sinCorte = true)
            Texto(d.error ?: d.detalle, texto(12.sp, color = if (d.error != null) AioColores.Naranja else AioColores.Apagado), sinCorte = true)
            Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(AioColores.BordeTarjeta)) {
                val p = if (d.estado == EstadoDescargaCine.Completa) 1f else d.progreso
                Box(Modifier.fillMaxHeight().fillMaxWidth(p.coerceIn(0f, 1f)).background(if (d.estado == EstadoDescargaCine.Completa) AioColores.Verde else acento))
            }
        }
        val texto = when (d.estado) {
            EstadoDescargaCine.Completa -> "Ver"
            EstadoDescargaCine.Bajando -> "Pausar"
            EstadoDescargaCine.Fallida -> "Reintentar"
            EstadoDescargaCine.Pausada -> "Reanudar"
        }
        com.aio.ui.Boton(
            Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = alElegir),
            relleno = PaddingValues(vertical = 8.dp, horizontal = 12.dp),
        ) { Texto(texto, texto(14.sp), sinCorte = true) }
    }
}

/** La tarjeta «Espacio» (360 de ancho): lo que usan las descargas, la carpeta y dónde se cambia. */
@Composable
private fun Espacio(v: VistaDescargasCine, acento: Color) {
    ColumnaCss(Modifier.width(360.dp).tarjeta().padding(16.dp), separacion = 10.dp) {
        Texto("Espacio", texto(14.sp, FontWeight.Bold), sinCorte = true)
        val usado = v.usadoBytes ?: 0L
        val total = v.totalBytes
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(AioColores.BordeTarjeta)) {
            if (total != null && total > 0) Box(Modifier.fillMaxHeight().fillMaxWidth((usado.toFloat() / total).coerceIn(0f, 1f)).background(acento))
        }
        val partes = listOfNotNull(
            if (total != null) "${gb(usado)} usados de ${gb(total)}" else if (v.usadoBytes != null) "${gb(usado)} usados" else null,
            v.carpeta?.let { "Carpeta: $it" },
        )
        if (partes.isNotEmpty()) Texto(partes.joinToString(" · "), texto(12.sp, color = AioColores.Apagado))
        Texto(
            if (v.carpetaEditable) "La carpeta se cambia en Configuración › Carpetas y almacenamiento, junto a las de Juegos y Música."
            else "Cine guarda siempre sus descargas en esa carpeta: no se puede cambiar.",
            texto(12.sp, color = AioColores.Apagado),
        )
    }
}

/** «27 GB», «6,2 GB», «850 MB». */
internal fun gb(bytes: Long): String {
    val g = bytes / 1_073_741_824.0
    return when {
        g >= 10 -> "${kotlin.math.round(g).toLong()} GB"
        g >= 1 -> String.format(java.util.Locale("es", "MX"), "%.1f GB", g).replace('.', ',')
        else -> "${(bytes / 1_048_576.0).toLong()} MB"
    }
}

