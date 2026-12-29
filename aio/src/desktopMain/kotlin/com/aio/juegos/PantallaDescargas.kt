package com.aio.juegos

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.accion
import com.aio.entrada.verticalConDedo
import com.aio.shell.BotonPlano
import com.aio.ui.AioColores
import com.aio.ui.ImagenMiniatura
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.medida
import com.aio.ui.tapaElRaton
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * Descargas (diseño «Descargas 3 · Espacio usado»): cuánto ocupa lo que bajaste, repartido por tipo, y la lista para borrar lo que ya no haga falta.
 */

internal enum class ListaDescargas(val titulo: String) { Pesados("Más pesados"), Historial("Historial") }

internal class EstadoDescargas {
    var lista by mutableStateOf(ListaDescargas.Pesados)
    var busqueda by mutableStateOf("")
    /** Lo último medido (al volver a la pestaña se ve mientras se mide otra vez). */
    var resumen by mutableStateOf<ResumenDescargas?>(null)
    /** Lo que se está preguntando si borrar. */
    var porBorrar by mutableStateOf<DescargaEnDisco?>(null)
        private set
    /** «Entiendo…», para una carpeta instalada. */
    var entendido by mutableStateOf(false)
    var borrando by mutableStateOf(false)
    val desplazado = ScrollState(0)

    fun preguntar(d: DescargaEnDisco) { entendido = false; porBorrar = d }
    fun cerrarPregunta() { if (!borrando) porBorrar = null }
    /** ¿Ya se puede confirmar? Una carpeta instalada necesita además el «Entiendo». */
    val sePuede: Boolean get() = porBorrar?.let { it.tipo != TipoDescarga.Carpeta || !it.enDisco || entendido } == true && !borrando

    fun visibles(): List<DescargaEnDisco> {
        val r = resumen ?: return emptyList()
        val q = sinAcentos(busqueda.trim())
        return (if (lista == ListaDescargas.Pesados) r.masPesados else r.historial).filter { q.isEmpty() || q in sinAcentos(it.juego) }
    }
}

private val FondoCaja = Color(0xFF151821)
private val Linea = Color(0xFF1C2130)
private fun Modifier.caja(): Modifier = RoundedCornerShape(18.d).let { clip(it).background(FondoCaja).border(1.dp, AioColores.BordeTarjeta, it) }

@Composable
internal fun PantallaDescargas(
    e: EstadoDescargas, portada: (DescargaEnDisco) -> String?, modifier: Modifier = Modifier,
    /** «Hades II · 45 %»: lo que se está bajando ahora. */
    enCurso: String? = null, alAbrirCarpeta: (DescargaEnDisco) -> Unit = {},
) {
    Column(modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 22.d), verticalArrangement = Arrangement.spacedBy(16.d)) {
        val r = e.resumen
        Espacio(r, enCurso)
        Row(Modifier.weight(1f).padding(bottom = 16.d), horizontalArrangement = Arrangement.spacedBy(20.d)) {
            PorTipo(r, Modifier.width(360.d).fillMaxHeight())
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.d), verticalAlignment = Alignment.CenterVertically) {
                    for (l in ListaDescargas.entries) BotonPlano(l.titulo, Modifier.accion("lista:${l.name}", 8.dp) { e.lista = l }, elegido = e.lista == l, alto = 32.dp)
                }
                val visibles = e.visibles()
                val aviso = when {
                    r == null -> "Midiendo tus descargas…"
                    visibles.isNotEmpty() -> null
                    e.busqueda.isNotBlank() -> "Ninguna descarga se llama así."
                    else -> "Todavía no hay descargas. Lo que bajes con AIO aparecerá aquí con su tamaño."
                }
                aviso?.let { Texto(it, texto(14.sp, color = AioColores.Apagado), Modifier.padding(top = 18.d)) }
                Column(Modifier.padding(top = 4.d).fillMaxSize().verticalConDedo(e.desplazado).padding(horizontal = 4.dp, vertical = 4.dp)) {
                    for (x in visibles.take(MaximoRenglones)) key(x.id) { Renglon(e, x, portada(x), alAbrirCarpeta) }
                    if (visibles.size > MaximoRenglones) Texto("Y ${visibles.size - MaximoRenglones} más: búscalas por su nombre.", texto(13.sp, color = AioColores.Apagado), Modifier.padding(12.d))
                }
            }
        }
    }
}

private const val MaximoRenglones = 100

@Composable
private fun Espacio(r: ResumenDescargas?, enCurso: String?) {
    Column(Modifier.fillMaxWidth().height(150.d).caja().padding(horizontal = 24.d, vertical = 20.d)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Texto("Ocupan en disco", texto(14.5.sp, color = TextoTenue), sinCorte = true)
                Texto(r?.let { pesoCorto(it.total) } ?: "…", titulo(42.sp), sinCorte = true)
            }
            Column(horizontalAlignment = Alignment.End) {
                r?.let { Texto("Disco ${it.disco} · ${pesoCorto(it.libres)} libres", texto(14.5.sp, color = TextoTenue), sinCorte = true) }
                enCurso?.let { Texto("Bajando $it", texto(14.sp, FontWeight.Bold), Modifier.padding(top = 6.dp), lineas = 1) }
            }
        }
        Row(Modifier.padding(top = 12.d).fillMaxWidth().height(16.d).clip(CircleShape).background(Color(0xFF232A39))) {
            if (r != null && r.total > 0) for ((t, b) in r.porTipo) if (b > 0) Box(Modifier.weight(b.toFloat()).fillMaxHeight().background(t.color))
        }
    }
}

@Composable
private fun PorTipo(r: ResumenDescargas?, modifier: Modifier) {
    Column(modifier.caja().padding(20.d), verticalArrangement = Arrangement.spacedBy(12.d)) {
        Texto("Por tipo", texto(17.sp, FontWeight.Bold), sinCorte = true)
        for (t in TipoDescarga.entries) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.d), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.d).clip(CircleShape).background(t.color))
            Texto(t.plural, texto(14.5.sp), Modifier.weight(1f), lineas = 1)
            Texto(pesoCorto(r?.porTipo?.get(t) ?: 0), texto(14.5.sp, FontWeight.Bold), sinCorte = true)
        }
        Spacer(Modifier.weight(1f))
        if (r != null && r.porLiberar > 0) Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.d)).background(LocalAioTema.current.acento.copy(alpha = 0.16f)).padding(12.d)) {
            Texto(buildAnnotatedString { append("Puedes liberar "); withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(pesoCorto(r.porLiberar)) }; append(" borrando los ZIP de juegos ya instalados.") }, texto(13.5.sp, interlineado = 19.5.sp))
        }
    }
}

@Composable
private fun Renglon(e: EstadoDescargas, x: DescargaEnDisco, portada: String?, alAbrirCarpeta: (DescargaEnDisco) -> Unit) {
    val mapa = LocalMapaEnfoque.current
    val historial = e.lista == ListaDescargas.Historial
    Row(
        Modifier.fillMaxWidth().accion("descarga:${x.id}", 8.dp) { mapa?.enfocado = "descarga:${x.id}"; if (x.enDisco) alAbrirCarpeta(x) }.medida("caja", "descarga").height(48.d)
            .drawBehind { drawLine(Linea, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }.padding(horizontal = 6.d),
        horizontalArrangement = Arrangement.spacedBy(12.d), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(28.d, 38.d).clip(RoundedCornerShape(6.d)).arteDeColor(colorDe(x.juego))) { portada?.let { ImagenMiniatura(it, true, Modifier.fillMaxSize()) } }
        Column(Modifier.weight(1f)) {
            Texto(x.juego, texto(15.5.sp), lineas = 1)
            val detalle = listOfNotNull(if (historial) ultimaVez(x.fechaMs) else null, if (!x.enDisco) "Ya no está en el disco" else if (x.archivos.size > 1) "${x.archivos.size} archivos" else null)
            if (detalle.isNotEmpty()) Texto(detalle.joinToString(" · "), texto(12.sp, color = AioColores.Apagado), lineas = 1)
        }
        Row(Modifier.height(22.d).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 9.d), horizontalArrangement = Arrangement.spacedBy(6.d), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.d).clip(CircleShape).background(x.tipo.color))
            Texto(x.tipo.titulo, texto(12.sp, FontWeight.Bold, x.tipo.color), sinCorte = true)
        }
        Box(Modifier.width(84.d), contentAlignment = Alignment.CenterEnd) { Texto(if (x.enDisco) pesoCorto(x.bytes) else "—", texto(17.sp, FontWeight.Bold), sinCorte = true) }
        BotonPlano("Eliminar", Modifier.accion("eliminar:${x.id}", 8.dp) { e.preguntar(x) }, alto = 30.dp, tamano = 13.sp)
    }
}

/** La pregunta antes de borrar, encima de la pestaña. */
@Composable
internal fun PreguntaBorrar(e: EstadoDescargas, alBorrar: () -> Unit) {
    val x = e.porBorrar ?: return
    val carpeta = x.tipo == TipoDescarga.Carpeta && x.enDisco
    Box(Modifier.fillMaxSize().background(Color(0xB808090E)).tapaElRaton(), contentAlignment = Alignment.Center) {
        Column(Modifier.width(560.dp).caja().padding(24.d), verticalArrangement = Arrangement.spacedBy(12.d)) {
            Texto(
                when { !x.enDisco -> "¿Quitar «${x.juego}» del historial?"; carpeta -> "¿Borrar el juego instalado «${x.juego}»?"; else -> "¿Eliminar ${if (x.archivos.size == 1) "este archivo" else "estos ${x.archivos.size} archivos"} de «${x.juego}»?" },
                titulo(20.sp),
            )
            Texto(
                when {
                    !x.enDisco -> "Sus archivos ya no están en el disco. Solo se quita el renglón."
                    carpeta -> "Se borra lo que hay en su carpeta (${x.archivos.size} ${if (x.archivos.size == 1) "archivo" else "archivos"}, ${pesoCorto(x.bytes)}): el juego dejará de abrir. Si guarda ahí tus partidas, también se pierden. No va a la Papelera."
                    else -> "Se liberan ${pesoCorto(x.bytes)}. No va a la Papelera: para tenerlo otra vez hay que volver a descargarlo."
                },
                texto(14.5.sp, color = AioColores.TextoSecundario, interlineado = 21.sp),
            )
            if (x.enDisco) Texto(if (x.archivos.size == 1) x.archivos.first().path else x.carpeta.path, texto(12.5.sp, color = AioColores.Apagado), lineas = 2)
            if (carpeta) BotonPlano(if (e.entendido) "✓  Entiendo que se borra el juego" else "Entiendo que se borra el juego", Modifier.accion("entiendo", 8.dp) { e.entendido = !e.entendido }, elegido = e.entendido)
            Row(Modifier.padding(top = 6.d), horizontalArrangement = Arrangement.spacedBy(10.d)) {
                BotonPlano("Cancelar", Modifier.accion("cancelarBorrar", 8.dp) { e.cerrarPregunta() })
                val f = RoundedCornerShape(8.dp)
                Box(
                    Modifier.accion("confirmarBorrar", 8.dp) { if (e.sePuede) alBorrar() }.height(AltoBoton).clip(f).background(AioColores.Rojo.copy(alpha = if (e.sePuede) 1f else 0.3f)).padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) { Texto(if (e.borrando) "Borrando…" else if (!x.enDisco) "Quitar" else if (carpeta) "Borrar el juego" else "Eliminar", texto(14.sp, FontWeight.Bold, Color.White.copy(alpha = if (e.sePuede) 1f else 0.6f)), sinCorte = true) }
            }
        }
    }
}

private val AltoBoton: Dp = 38.dp
