package com.aio.cine

import com.aio.entrada.arrastrarConDedo
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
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
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto

/** «Volver a buscar» (0), «Todos» (1) y cada complemento (desde 2). */
internal const val FilaGrupos = "grupos"
internal const val FilaFuentes = "fuentes"

private val RadioPanel = 40.tv

/** Las fuentes a la vista y cuántas nuevas esperan [arriba] de la enfocada (que queda en [enfocada]). */
internal data class FuentesQuietas(val fuentes: List<FuenteCine>, val arriba: Int, val enfocada: Int)

/**
 * Los complementos contestan uno tras otro y cada respuesta puede caer arriba de donde estás. Para que la lista no se mueva
 * bajo el enfoque, lo que va de [antes] hasta la [enfocada] se queda como está y lo nuevo de arriba solo se cuenta.
 */
internal fun fuentesSinSaltos(antes: List<String>, enfocada: Int, nuevas: List<FuenteCine>): FuentesQuietas {
    val lugar = antes.getOrNull(enfocada)?.let { k -> nuevas.indexOfFirst { it.clave == k } } ?: -1
    if (lugar < 0) return FuentesQuietas(nuevas, 0, enfocada.coerceIn(0, nuevas.lastIndex.coerceAtLeast(0)))
    val porClave = nuevas.associateBy { it.clave }
    val fijas = antes.take(enfocada + 1).mapNotNull(porClave::get)
    val puestas = fijas.mapTo(HashSet()) { it.clave }
    return FuentesQuietas(fijas + nuevas.drop(lugar + 1).filter { it.clave !in puestas }, nuevas.take(lugar).count { it.clave !in puestas }, fijas.lastIndex)
}

/** Lo que estaba a la vista la última vez. */
private class MemoriaFuentes {
    var claves: List<String> = emptyList()
    var filtro: String? = null
    var soltadas = 0
    /** El lugar de la enfocada cambió: hay que decírselo al enfoque. */
    var mover = false
}

/**
 * De dónde ver una película o episodio, como el selector de la app de Apple TV: el fondo, qué se va a ver a la izquierda y, a la
 * derecha, las píldoras de los complementos y la lista de fuentes en un panel de vidrio. A reproduce, X copia el enlace, Y abre
 * el reproductor externo, LT/RT filtran por complemento y Vista (o el círculo) vuelve a pedir las fuentes.
 */
@Composable
internal fun FuentesCine(v: VistaFuentesCine, a: AccionesFuentesCine, foco: EnfoqueFilas) {
    // el botón «4K Latino» no encontró nada: se dice antes que la lista, con lo más parecido a un clic
    var verLista by remember { mutableStateOf(false) }
    val aviso = v.sinCoincidencia
    if (aviso != null && !verLista && !v.preparando) { SinCoincidencia(v, aviso, foco) { verLista = true; foco.enfocar(FilaFuentes, 0) }; return }
    val grupos = listOf<GrupoFuentesCine?>(null) + v.grupos
    val grupo = grupos.indexOfFirst { it?.id == v.filtro }.coerceAtLeast(0)
    val memoria = remember { MemoriaFuentes() }
    var soltadas by remember { mutableIntStateOf(0) }
    val lista = remember(v.fuentes, v.filtro, soltadas) {
        val i = foco.indice(FilaFuentes)
        val q = when {
            memoria.filtro != v.filtro || memoria.soltadas != soltadas -> FuentesQuietas(v.fuentes, 0, 0)
            foco.fila == FilaFuentes -> fuentesSinSaltos(memoria.claves, i, v.fuentes)
            else -> FuentesQuietas(v.fuentes, 0, i)
        }
        memoria.claves = q.fuentes.map { it.clave }; memoria.filtro = v.filtro; memoria.soltadas = soltadas; memoria.mover = q.enfocada != i
        q
    }
    fun filtrar(d: Int) = a.alFiltrar(grupos[(grupo + d + grupos.size) % grupos.size]?.id)
    SideEffect { if (memoria.mover) { memoria.mover = false; foco.recordar(FilaFuentes, lista.enfocada) } }
    PonerFilas(foco, listOf(FilaFoco(FilaGrupos, grupos.size + 1, entrada = grupo + 1, siempreEntrada = true), FilaFoco(FilaFuentes, lista.fuentes.size, columnas = 1)), FilaFuentes)
    // al llegar las primeras fuentes, el enfoque pasa a ellas (se empieza en las píldoras porque aún no hay)
    LaunchedEffect(v.fuentes.isEmpty()) { if (v.fuentes.isNotEmpty() && foco.fila == FilaGrupos && !foco.porRaton) foco.enfocar(FilaFuentes, 0) }
    // al salir de la lista, entra lo que esperaba arriba
    LaunchedEffect(foco.fila) { if (foco.fila == FilaGrupos && lista.arriba > 0) soltadas++ }
    val enfocada = if (foco.fila == FilaFuentes) lista.fuentes.getOrNull(foco.indice(FilaFuentes)) else null
    fun elegir(fila: String, i: Int) = when {
        fila == FilaFuentes -> lista.fuentes.getOrNull(i)?.let(a.alElegir) ?: Unit
        i == 0 -> a.alRecargar()
        else -> a.alFiltrar(grupos.getOrNull(i - 1)?.id)
    }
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
    val arte = ArteFondo(v.fondo?.takeIf { it.isNotBlank() }, Color(0xFF2E3A4A))
    BoxWithConstraints(Modifier.fillMaxSize().ruedaCine { if (foco.mover(it)) SonidosNavegacion.mover() }) {
        // las medidas del selector de tvOS; en pantallas más altas que 16:9 crece la lista
        val anchoPanel = (maxWidth * 0.56f).coerceAtMost(1080.tv)
        val altoPanel = (maxHeight - 360.tv).coerceAtLeast(440.tv)
        val izquierda = maxWidth - 64.tv - anchoPanel
        val arriba = (maxHeight - altoPanel - 118.tv) / 2
        FondoPantalla(arte)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.30f)).veloIzquierdo())
        QueSeVe(v, Modifier.offset(96.tv, arriba + 118.tv).width((maxWidth * 0.34f).coerceAtMost(620.tv)).height(altoPanel))
        Pildoras(v, grupos, foco, Modifier.offset(izquierda, arriba).width(anchoPanel).height(90.tv)) { elegir(FilaGrupos, it) }
        val forma = RoundedCornerShape(RadioPanel)
        Box(Modifier.offset(izquierda, arriba + 118.tv).size(anchoPanel, altoPanel)) {
            Box(Modifier.fillMaxSize().clip(forma)) {
                // el vidrio: el mismo fondo, borroso y en su lugar
                Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).offset(-izquierda, -(arriba + 118.tv)).requiredSize(this@BoxWithConstraints.maxWidth, this@BoxWithConstraints.maxHeight)) {
                    FondoPantalla(arte, desenfoque = { 1f }, conDesenfoque = true)
                }
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.22f)).background(Color.White.copy(alpha = 0.10f)))
                ListaDeFuentes(v, lista, foco, soltadas) { elegir(FilaFuentes, it) }
            }
            Box(Modifier.fillMaxSize().drawBehind { drawRoundRect(Color.White.copy(alpha = 0.18f), cornerRadius = CornerRadius(RadioPanel.toPx()), style = Stroke(1.dp.toPx())) })
            NuevasArriba(lista.arriba, Modifier.align(Alignment.TopCenter)) { soltadas++ }
        }
        PistasCine(
            listOfNotNull(
                Pista("A", if (enfocada != null) "Reproducir" else if (foco.esta(FilaGrupos, 0)) "Volver a buscar" else "Filtrar"),
                Pista("X", "Copiar enlace").takeIf { enfocada != null }, Pista("Y", "Abrir en reproductor externo").takeIf { v.externoDisponible && enfocada != null },
                Pista("LT", "/ RT Complemento"), Pista("Vista", "Volver a buscar"), Pista("B", "Atrás"),
            ),
            velo = false,
        )
        if (v.preparando) Preparando(v, arte)
    }
}

private const val FilaAlternativas = "alternativas"

/** «No hay 4K en Latino», y debajo lo que sí hay: la misma calidad en otro idioma, otra calidad en el tuyo o elegir la fuente. */
@Composable
private fun SinCoincidencia(v: VistaFuentesCine, s: SinCoincidenciaCine, foco: EnfoqueFilas, alVerLista: () -> Unit) {
    val todas = s.alternativas + AlternativaCine("Elegir la fuente", "Ver la lista completa", alVerLista)
    PonerFilas(foco, listOf(FilaFoco(FilaAlternativas, todas.size, columnas = 1)), FilaAlternativas)
    ManejarFilas(foco, alElegir = { _, i -> todas.getOrNull(i)?.hacer?.invoke() })
    val arte = ArteFondo(v.fondo?.takeIf { it.isNotBlank() }, Color(0xFF2E3A4A))
    val centro = { p: Int, w: FontWeight, a: Float -> letra(p, w, Color.White.copy(alpha = a), (p * 1.35f).toInt()).copy(textAlign = TextAlign.Center) }
    Box(Modifier.fillMaxSize().ruedaCine { if (foco.mover(it)) SonidosNavegacion.mover() }, contentAlignment = Alignment.Center) {
        FondoPantalla(arte, desenfoque = { 1f }, conDesenfoque = true)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
        Column(Modifier.width(980.tv).padding(bottom = 60.tv), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.tv)) {
            Texto(listOfNotNull(v.titulo, v.episodio).joinToString(" · "), centro(26, FontWeight.Medium, 0.7f), lineas = 2)
            Texto(s.titulo, centro(48, FontWeight.Bold, 1f), lineas = 2)
            Texto(s.detalle, centro(26, FontWeight.Medium, 0.8f), Modifier.padding(bottom = 16.tv), lineas = 3)
            todas.forEachIndexed { i, o ->
                val a by animateFloatAsState(if (foco.esta(FilaAlternativas, i)) 1f else 0f, MovimientoCine.foco(), label = "alternativa")
                val tinta = androidx.compose.ui.graphics.lerp(Color.White, Color.Black, a)
                Row(
                    Modifier.graphicsLayer { val e = 1f + 0.02f * a; scaleX = e; scaleY = e }.width(860.tv).heightIn(min = 96.tv).clip(RoundedCornerShape(26.tv))
                        .drawBehind { drawRect(Color.White.copy(alpha = 0.14f + 0.86f * a)) }.controlRaton(foco, FilaAlternativas, i) { o.hacer() }.padding(horizontal = 36.tv, vertical = 16.tv),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.tv),
                ) {
                    AioIcono(if (i == todas.lastIndex) AioIconos.Lista else com.aio.ui.rellenar(AioIconos.Reproducir), tinta, 30.tv)
                    Texto(o.titulo, letra(30, FontWeight.SemiBold, tinta), Modifier.weight(1f), lineas = 1)
                    Texto(o.detalle, letra(22, FontWeight.Medium, tinta.copy(alpha = 0.66f)).copy(textAlign = TextAlign.End), lineas = 1)
                }
            }
            if (v.pendientes > 0) Row(Modifier.padding(top = 6.tv), horizontalArrangement = Arrangement.spacedBy(16.tv), verticalAlignment = Alignment.CenterVertically) {
                Cargando(tamano = 28.tv)
                Texto("Faltan ${v.pendientes} ${if (v.pendientes == 1) "complemento" else "complementos"} de contestar", letra(22, FontWeight.Medium, Color.White.copy(alpha = 0.62f)), sinCorte = true)
            }
        }
        PistasCine(listOf(Pista("A", if (foco.esta(FilaAlternativas, todas.lastIndex)) "Ver las fuentes" else "Reproducir"), Pista("B", "Atrás")), velo = false)
    }
}

/** A la izquierda: el logo, el episodio, el año, cuánto dura y desde dónde sigue. */
@Composable
private fun QueSeVe(v: VistaFuentesCine, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(30.tv, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        val centro = { p: Int, w: FontWeight, a: Float, i: Int? -> letra(p, w, Color.White.copy(alpha = a), i).copy(textAlign = TextAlign.Center) }
        LogoTitulo(v.logo, v.titulo, 560.tv, 240.tv, 60)
        v.episodio?.let { Texto(it, centro(36, FontWeight.SemiBold, 1f, 46), lineas = 2) }
        listOfNotNull(v.anio.takeIf { v.episodio == null }, v.duracion).joinToString("  •  ").takeIf { it.isNotEmpty() }?.let { Texto(it, centro(34, FontWeight.Medium, 0.68f, null), lineas = 2) }
        v.reanudar?.let { Texto(it, centro(24, FontWeight.Medium, 0.6f, null), lineas = 1) }
        // la fuente automática no encontró una que cumpla: por qué, y cuál es la mejor
        v.motivoSugerida?.let { Texto(it, centro(24, FontWeight.Medium, 0.85f, 32), lineas = 4) }
    }
}

@Composable
private fun Pildoras(v: VistaFuentesCine, grupos: List<GrupoFuentesCine?>, foco: EnfoqueFilas, modifier: Modifier, alElegir: (Int) -> Unit) {
    val lista = rememberLazyListState()
    val i = if (foco.fila == FilaGrupos) foco.indice(FilaGrupos) - 1 else grupos.indexOfFirst { it?.id == v.filtro }
    LaunchedEffect(i) { if (!foco.porRaton) lista.animateScrollToItem((i - 1).coerceAtLeast(0)) }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.tv), verticalAlignment = Alignment.CenterVertically) {
        BotonRecargar(foco.esta(FilaGrupos, 0), Modifier.controlRaton(foco, FilaGrupos, 0) { alElegir(0) })
        LazyRow(Modifier.arrastrarConDedo(lista, Orientation.Horizontal, conRaton = true), state = lista, horizontalArrangement = Arrangement.spacedBy(18.tv), userScrollEnabled = false, verticalAlignment = Alignment.CenterVertically, contentPadding = PaddingValues(horizontal = 8.tv, vertical = 12.tv)) {
            items(grupos.size) { k ->
                val g = grupos[k]
                val n = when { g == null -> "(${v.grupos.sumOf { it.cantidad }})"; g.cargando -> "…"; else -> "(${g.cantidad})" }
                ChipVidrio("${g?.nombre ?: "Todos"} $n", foco.esta(FilaGrupos, k + 1), Modifier.controlRaton(foco, FilaGrupos, k + 1) { alElegir(k + 1) }, elegido = g?.id == v.filtro, llenaConFoco = true)
            }
        }
    }
}

/** El círculo de «volver a buscar», al principio de las píldoras. */
@Composable
private fun BotonRecargar(enfocado: Boolean, modifier: Modifier) {
    val a by animateFloatAsState(if (enfocado) 1f else 0f, MovimientoCine.foco(), label = "recargar")
    Box(
        modifier.graphicsLayer { val e = 1f + 0.08f * a; scaleX = e; scaleY = e }.size(60.tv).clip(CircleShape)
            .drawBehind { drawRect(Color.White.copy(alpha = 0.16f + 0.84f * a)); drawCircle(Color.White.copy(alpha = 0.16f), style = Stroke(1.dp.toPx())) },
        contentAlignment = Alignment.Center,
    ) { AioIcono(AioIconos.Recargar, if (enfocado) Color.Black else Color.White, 28.tv) }
}

@Composable
private fun BoxScope.ListaDeFuentes(v: VistaFuentesCine, q: FuentesQuietas, foco: EnfoqueFilas, soltadas: Int, alElegir: (Int) -> Unit) {
    val lista = rememberLazyListState()
    val i = foco.indice(FilaFuentes)
    // la enfocada queda a la mitad, como en tvOS; las de las orillas, pegadas a su orilla
    LaunchedEffect(i, foco.fila, v.filtro) {
        if (foco.fila != FilaFuentes || foco.porRaton) return@LaunchedEffect
        val item = lista.layoutInfo.visibleItemsInfo.firstOrNull { it.index == i }
        if (item == null) { lista.animateScrollToItem((i - 1).coerceAtLeast(0)); return@LaunchedEffect }
        val alto = lista.layoutInfo.viewportSize.height
        lista.animateScrollToItem(i, if (i == 0) 0 else -((alto - item.size) / 2 - lista.layoutInfo.beforeContentPadding).coerceAtLeast(0))
    }
    LaunchedEffect(soltadas) { if (soltadas > 0) lista.animateScrollToItem(0) }
    // las primeras tarjetas entran una tras otra
    val entrada = remember { Animatable(0f) }
    LaunchedEffect(q.fuentes.isEmpty()) { if (q.fuentes.isEmpty()) entrada.snapTo(0f) else entrada.animateTo(1f, tween(720, easing = LinearEasing)) }
    val buscando = v.carga == EstadoCarga.Cargando || v.pendientes > 0
    LazyColumn(Modifier.fillMaxSize().arrastrarConDedo(lista, Orientation.Vertical, alArrastrar = foco::soltarVista), state = lista, userScrollEnabled = false, contentPadding = PaddingValues(40.tv), verticalArrangement = Arrangement.spacedBy(28.tv)) {
        items(q.fuentes.size, key = { q.fuentes[it].clave }) { k ->
            TarjetaFuente(q.fuentes[k], foco.fila == FilaFuentes && i == k, { ((entrada.value - 0.10f * k.coerceAtMost(5)) / 0.45f).coerceIn(0f, 1f) }, Modifier.controlRaton(foco, FilaFuentes, k) { alElegir(k) })
        }
        if (buscando && q.fuentes.isNotEmpty()) item("buscando") {
            Row(Modifier.padding(top = 8.tv, bottom = 12.tv), horizontalArrangement = Arrangement.spacedBy(18.tv), verticalAlignment = Alignment.CenterVertically) {
                Cargando(tamano = 34.tv)
                Texto("Buscando en más complementos…", letra(26, FontWeight.Medium, Color.White.copy(alpha = 0.62f)), sinCorte = true)
            }
        }
    }
    if (q.fuentes.isEmpty()) {
        if (buscando) Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.tv)) {
            Cargando(tamano = 64.tv)
            Texto("Buscando fuentes", letra(30, FontWeight.SemiBold, Color.White.copy(alpha = 0.74f)), sinCorte = true)
        } else AvisoVacio("No se encontraron fuentes", v.mensaje ?: "Ninguno de tus complementos tiene esta película o episodio.")
    }
}

/** «27 fuentes nuevas arriba · Presiona ↑ para verlas», montada en la orilla de arriba del panel. */
@Composable
private fun NuevasArriba(cuantas: Int, modifier: Modifier, alElegir: () -> Unit) {
    val a by animateFloatAsState(if (cuantas > 0) 1f else 0f, tween(180, easing = MovimientoCine.EaseOut), label = "nuevas")
    var n by remember { mutableIntStateOf(cuantas) }
    SideEffect { if (cuantas > 0) n = cuantas }
    if (a == 0f) return
    Row(
        modifier.offset(y = (-18).tv).graphicsLayer { alpha = a; translationY = -(1f - a) * 24.tv.toPx() }.clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.84f)).drawBehind { drawRoundRect(Color.White.copy(alpha = 0.22f), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.dp.toPx())) }
            .clickable(remember { MutableInteractionSource() }, null, onClick = alElegir).padding(horizontal = 20.tv, vertical = 8.tv),
        horizontalArrangement = Arrangement.spacedBy(10.tv), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(20.tv).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { AioIcono(AioIconos.Subir, Color.Black, 14.tv) }
        Texto(if (n == 1) "1 fuente nueva arriba · Presiona ↑ para verla" else "$n fuentes nuevas arriba · Presiona ↑ para verlas", letra(20, FontWeight.SemiBold), sinCorte = true)
    }
}

/** Una fuente como la escribe su complemento: el nombre, sus renglones, sus sellos y, a la derecha, de quién es. */
@Composable
private fun TarjetaFuente(s: FuenteCine, enfocada: Boolean, entrada: () -> Float, modifier: Modifier) {
    val a by animateFloatAsState(if (enfocada) 1f else 0f, MovimientoCine.foco(), label = "fuente")
    Row(
        modifier.graphicsLayer {
            val p = MovimientoCine.EaseOut.transform(entrada())
            val e = 1f + 0.025f * a
            scaleX = e; scaleY = e; alpha = p; translationY = (1f - p) * 48.tv.toPx()
        }
            .fillMaxWidth().heightIn(min = 190.tv).clip(RoundedCornerShape(22.tv)).background(Color.White.copy(alpha = 0.06f + 0.12f * a))
            .drawBehind { drawRoundRect(Color.White.copy(alpha = 0.10f + 0.90f * a), cornerRadius = CornerRadius(22.tv.toPx()), style = Stroke((1.dp + (MedidasCine.Contorno - 1.dp) * a).toPx())) }
            .padding(horizontal = 36.tv, vertical = 30.tv),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(34.tv),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.tv)) {
            Texto(s.nombre, letra(30, FontWeight.Bold, interlineado = 38), lineas = 2)
            (s.descripcion ?: s.archivo?.takeIf { it != s.nombre })?.let { Texto(it, letra(24, color = Color.White.copy(alpha = 0.66f), interlineado = 33), lineas = 6) }
            val sellos = s.etiquetas.map { it to false } + s.destacadas.map { it to true } + listOfNotNull(s.tamano, s.semillas).map { it to false }
            if (sellos.isNotEmpty()) Row(Modifier.padding(top = 4.tv), horizontalArrangement = Arrangement.spacedBy(10.tv)) {
                sellos.take(8).forEach { (t, verde) ->
                    Box(Modifier.clip(RoundedCornerShape(8.tv)).background(if (verde) AioColores.Verde.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.18f)).padding(horizontal = 11.tv, vertical = 5.tv)) {
                        Texto(t, letra(18, FontWeight.Bold, if (verde) Color(0xFF06210F) else Color.White.copy(alpha = 0.92f)), sinCorte = true)
                    }
                }
            }
        }
        Texto(s.origen, letra(22, FontWeight.Medium, Color.White.copy(alpha = 0.42f)).copy(textAlign = TextAlign.End), Modifier.width(170.tv), lineas = 3)
    }
}

/**
 * Preparando la reproducción (automática, Debrid, Usenet…): la misma pantalla de carga del reproductor, para que de aquí a la
 * película no se note el cambio.
 */
@Composable
private fun BoxScope.Preparando(v: VistaFuentesCine, arte: ArteFondo) {
    val entra = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entra.animateTo(1f, tween(300, easing = MovimientoCine.EaseInOut)) }
    val respirar = rememberInfiniteTransition(label = "respirar").animateFloat(1f, 1.04f, infiniteRepeatable(tween(2000, easing = MovimientoCine.EaseInOut), RepeatMode.Reverse), label = "logo")
    Box(Modifier.matchParentSize().graphicsLayer { alpha = entra.value }.background(Color.Black), contentAlignment = Alignment.Center) {
        FondoPantalla(arte)
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(Brush.radialGradient(0.18f to Color.Black.copy(alpha = 0.08f), 1f to Color.Black.copy(alpha = 0.5f), radius = 1100.tv.toPx()))
                drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.12f), 0.38f to Color.Black.copy(alpha = 0.34f), 0.72f to Color.Black.copy(alpha = 0.66f), 1f to Color.Black.copy(alpha = 0.86f)))
            },
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.tv)) {
            Box(Modifier.graphicsLayer { scaleX = respirar.value; scaleY = respirar.value }) { LogoTitulo(v.logo, v.titulo, 440.tv, 180.tv, 54) }
            Texto(v.mensajePreparando ?: "Preparando la reproducción…", letra(22, FontWeight.Medium, Color.White.copy(alpha = 0.85f)), lineas = 2)
            // mientras contestan los complementos: cuántos van y cuántas fuentes hay
            if (v.grupos.isNotEmpty() && v.pendientes > 0) {
                val van = v.grupos.size - v.pendientes
                val parte by animateFloatAsState(van.toFloat() / v.grupos.size, tween(250), label = "avance")
                Box(Modifier.width(420.tv).height(6.tv).clip(CircleShape).background(Color.White.copy(alpha = 0.22f))) {
                    Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.White, size = size.copy(width = size.width * parte)) })
                }
                val n = v.grupos.sumOf { it.cantidad }
                Texto("$van de ${v.grupos.size} complementos · $n ${if (n == 1) "fuente" else "fuentes"}", letra(20, FontWeight.Medium, Color.White.copy(alpha = 0.62f)), sinCorte = true)
            }
        }
        PistasCine(listOf(Pista("B", "Cancelar")), velo = false)
    }
}
