package com.aio.cine

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aio.entrada.Boton
import com.aio.entrada.TipoEvento
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto

internal const val FilaGrupos = "grupos"
internal const val FilaFuentes = "fuentes"

/** Colores de los grupos de fuentes, en orden (verde, azul, naranja, morado, rojo, turquesa). */
private val ColoresGrupos = listOf(AioColores.Verde, Color(0xFF2F7BFF), AioColores.Naranja, Color(0xFF7C5CFF), AioColores.Rojo, Color(0xFF2EC4C4))

/**
 * De dónde ver una película o episodio, como el selector de la app de Apple TV: el fondo borroso y oscuro, qué se va a ver a la
 * izquierda y, a la derecha, los chips de los complementos y la lista de fuentes en un panel de vidrio. A reproduce, X copia el
 * enlace, Y abre el reproductor externo, LT/RT filtran por complemento y Vista vuelve a pedir las fuentes.
 */
@Composable
internal fun FuentesCine(v: VistaFuentesCine, a: AccionesFuentesCine, foco: EnfoqueFilas) {
    val grupos = listOf<GrupoFuentesCine?>(null) + v.grupos
    fun filtrar(d: Int) { val i = grupos.indexOfFirst { it?.id == v.filtro }.coerceAtLeast(0); a.alFiltrar(grupos[(i + d + grupos.size) % grupos.size]?.id) }
    PonerFilas(foco, listOf(FilaFoco(FilaGrupos, grupos.size, entrada = grupos.indexOfFirst { it?.id == v.filtro }.coerceAtLeast(0), siempreEntrada = true), FilaFoco(FilaFuentes, v.fuentes.size, columnas = 1)), FilaFuentes)
    // al llegar las primeras fuentes, el enfoque pasa a ellas (se empieza en los chips porque aún no hay)
    LaunchedEffect(v.fuentes.isEmpty()) { if (v.fuentes.isNotEmpty() && foco.fila == FilaGrupos && !foco.porRaton) foco.enfocar(FilaFuentes, 0) }
    val enfocada = if (foco.fila == FilaFuentes) v.fuentes.getOrNull(foco.indice(FilaFuentes)) else null
    fun elegir(fila: String, i: Int) { if (fila == FilaGrupos) a.alFiltrar(grupos.getOrNull(i)?.id) else v.fuentes.getOrNull(i)?.let(a.alElegir) }
    ManejarFilas(foco, activa = !v.preparando, alElegir = ::elegir) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarFilas false
        when (e.boton) {
            Boton.LT, Boton.RT -> { filtrar(if (e.boton == Boton.LT) -1 else 1); SonidosNavegacion.mover(); true }
            Boton.X -> { enfocada?.let(a.alCopiarEnlace); enfocada != null }
            Boton.Y -> if (v.externoDisponible) { enfocada?.let(a.alAbrirExterno); enfocada != null } else false
            Boton.Vista -> { a.alRecargar(); true }
            else -> false
        }
    }
    Box(Modifier.fillMaxSize().ruedaCine { if (foco.mover(it)) SonidosNavegacion.mover() }) {
        FondoPantalla(ArteFondo(v.fondo?.takeIf { it.isNotBlank() }, Color(0xFF2E3A4A)), desenfoque = { 1f }, conDesenfoque = true)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
        Row(Modifier.fillMaxSize().padding(start = 80.tv, end = 80.tv, top = 60.tv, bottom = 76.tv), horizontalArrangement = Arrangement.spacedBy(60.tv)) {
            QueSeVe(v, Modifier.width(660.tv).fillMaxHeight())
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(20.tv)) {
                ChipsGrupos(v, grupos, foco) { elegir(FilaGrupos, it) }
                PanelFuentes(v, foco) { elegir(FilaFuentes, it) }
            }
        }
        PistasCine(
            listOfNotNull(
                Pista("A", if (enfocada != null) "Reproducir" else "Filtrar"), Pista("X", "Copiar enlace").takeIf { enfocada != null }, Pista("Y", "Abrir en reproductor externo").takeIf { v.externoDisponible && enfocada != null },
                Pista("LT", "/ RT Complemento"), Pista("Vista", "Volver a buscar"), Pista("B", "Atrás"),
            ),
            velo = false,
        )
        if (v.preparando) Preparando(v)
    }
}

/** A la izquierda: el nombre, el episodio, cuánto dura, desde dónde sigue y cómo va la búsqueda. */
@Composable
private fun QueSeVe(v: VistaFuentesCine, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(26.tv, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        val centro = { p: Int, w: FontWeight, a: Float, i: Int? -> letra(p, w, Color.White.copy(alpha = a), i).copy(textAlign = TextAlign.Center) }
        LogoTitulo(v.logo, v.titulo, 560.tv, 200.tv, 58)
        v.episodio?.let { Texto(it, centro(34, FontWeight.SemiBold, 1f, 44), lineas = 2) }
        listOfNotNull(v.duracion, v.reanudar).joinToString("  •  ").takeIf { it.isNotEmpty() }?.let { Texto(it, centro(28, FontWeight.Medium, 0.72f, null), lineas = 2) }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.tv)) {
            v.buscandoEn?.let { Texto("Se busca en $it", centro(21, FontWeight.Normal, 0.58f, 29), lineas = 3) }
            if (v.pendientes > 0) Texto("Falta${if (v.pendientes == 1) "" else "n"} ${v.pendientes} por responder…", letra(21, FontWeight.SemiBold, AioColores.Verde), lineas = 1)
        }
    }
}

@Composable
private fun ChipsGrupos(v: VistaFuentesCine, grupos: List<GrupoFuentesCine?>, foco: EnfoqueFilas, alElegir: (Int) -> Unit) {
    val lista = rememberLazyListState()
    val i = if (foco.fila == FilaGrupos) foco.indice(FilaGrupos) else grupos.indexOfFirst { it?.id == v.filtro }.coerceAtLeast(0)
    LaunchedEffect(i) { if (!foco.porRaton) lista.animateScrollToItem((i - 1).coerceAtLeast(0)) }
    LazyRow(state = lista, horizontalArrangement = Arrangement.spacedBy(14.tv), userScrollEnabled = false, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.tv, vertical = 4.tv)) {
        items(grupos.size) { k ->
            val g = grupos[k]
            val t = if (g == null) "Todas · ${v.grupos.sumOf { it.cantidad }}" else "${g.nombre} · ${if (g.cargando) "…" else g.cantidad}"
            ChipVidrio(t, foco.esta(FilaGrupos, k), Modifier.controlRaton(foco, FilaGrupos, k) { alElegir(k) }, elegido = g?.id == v.filtro, puntos = 22, puntoDeColor = g?.let { ColoresGrupos[(k - 1) % ColoresGrupos.size] })
        }
    }
}

@Composable
private fun PanelFuentes(v: VistaFuentesCine, foco: EnfoqueFilas, alElegir: (Int) -> Unit) {
    val lista = rememberLazyListState()
    val i = foco.indice(FilaFuentes)
    LaunchedEffect(i, foco.fila) { if (foco.fila == FilaFuentes && !foco.porRaton) lista.animateScrollToItem((i - 1).coerceAtLeast(0)) }
    Box(
        Modifier.fillMaxSize().clip(RoundedCornerShape(32.tv)).background(Color.White.copy(alpha = 0.10f))
            .drawBehind { drawRoundRect(Color.White.copy(alpha = 0.16f), cornerRadius = CornerRadius(32.tv.toPx()), style = Stroke(1.dp.toPx())) },
    ) {
        LazyColumn(Modifier.fillMaxSize(), state = lista, userScrollEnabled = false, contentPadding = androidx.compose.foundation.layout.PaddingValues(22.tv), verticalArrangement = Arrangement.spacedBy(14.tv)) {
            items(v.fuentes.size, key = { v.fuentes[it].id }) { k ->
                val s = v.fuentes[k]
                val n = v.grupos.indexOfFirst { it.id == s.grupo }.coerceAtLeast(0)
                TarjetaFuente(s, foco.fila == FilaFuentes && i == k, ColoresGrupos[n % ColoresGrupos.size], Modifier.controlRaton(foco, FilaFuentes, k) { alElegir(k) })
            }
        }
        if (v.fuentes.isEmpty()) {
            if (v.carga == EstadoCarga.Cargando || v.pendientes > 0) Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.tv)) {
                Cargando(tamano = 60.tv)
                Texto("Buscando fuentes en tus complementos…", letra(28, FontWeight.SemiBold), sinCorte = true)
            } else AvisoVacio("No se encontraron fuentes", v.mensaje ?: "Ninguno de tus complementos tiene esta película o episodio.")
        }
    }
}

/** Una fuente: de qué complemento, el archivo, sus etiquetas y, a la derecha, el tamaño y las semillas. */
@Composable
private fun TarjetaFuente(s: FuenteCine, enfocada: Boolean, color: Color, modifier: Modifier) {
    val a by animateFloatAsState(if (enfocada) 1f else 0f, MovimientoCine.foco(), label = "fuente")
    Row(
        modifier.graphicsLayer { val e = 1f + 0.018f * a; scaleX = e; scaleY = e }.fillMaxWidth().clip(RoundedCornerShape(22.tv)).background(Color.White.copy(alpha = 0.06f + 0.10f * a))
            .drawBehind { if (a > 0f) drawRoundRect(Color.White.copy(alpha = a), cornerRadius = CornerRadius(22.tv.toPx()), style = Stroke(MedidasCine.Contorno.toPx())) }
            .padding(horizontal = 26.tv, vertical = 18.tv),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.tv),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.tv)) {
            Texto(s.origen, letra(20, FontWeight.Bold, color), lineas = 1)
            Texto(s.archivo ?: s.nombre, letra(25, FontWeight.SemiBold), lineas = if (enfocada) 2 else 1)
            if (s.etiquetas.isNotEmpty() || s.destacadas.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.tv)) {
                (s.etiquetas.map { it to false } + s.destacadas.map { it to true }).take(9).forEach { (t, verde) ->
                    Box(Modifier.clip(RoundedCornerShape(7.tv)).background(if (verde) AioColores.Verde.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.14f)).padding(horizontal = 10.tv, vertical = 4.tv)) {
                        Texto(t, letra(17, FontWeight.Bold, if (verde) AioColores.Verde else Color.White.copy(alpha = 0.9f)), sinCorte = true)
                    }
                }
            }
        }
        if (s.tamano != null || s.semillas != null) Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.tv)) {
            s.tamano?.let { Texto(it, letra(22, FontWeight.SemiBold, Color.White.copy(alpha = 0.86f)), sinCorte = true) }
            s.semillas?.let { Texto(it, letra(19, color = Color.White.copy(alpha = 0.6f)), sinCorte = true) }
        }
    }
}

/** Preparando la reproducción (automática, Debrid, Usenet…): tapa la lista. */
@Composable
private fun BoxScope.Preparando(v: VistaFuentesCine) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.86f)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(26.tv)) {
            LogoTitulo(v.logo, v.titulo, 560.tv, 162.tv, 54)
            v.episodio?.let { Texto(it, letra(28, FontWeight.SemiBold), lineas = 1) }
            Cargando(tamano = 54.tv)
            Texto(v.mensajePreparando ?: "Preparando la reproducción…", letra(24, color = Color.White.copy(alpha = 0.7f)), lineas = 2)
        }
    }
}
