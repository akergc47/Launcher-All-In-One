package com.aio.cine.calendario

import com.aio.entrada.arrastrarConDedo
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aio.cine.AvisoVacio
import com.aio.cine.Cargando
import com.aio.cine.ChipVidrio
import com.aio.cine.ContextoCine
import com.aio.cine.EnfoqueFilas
import com.aio.cine.FilaFoco
import com.aio.cine.FilaPestanas
import com.aio.cine.FiltroCalendario
import com.aio.cine.IconosCine
import com.aio.cine.ManejarFilas
import com.aio.cine.MedidasCine
import com.aio.cine.MovimientoCine
import com.aio.cine.OpcionMenu
import com.aio.cine.OpcionesMenu
import com.aio.cine.MenuCine
import com.aio.cine.PantallaCine
import com.aio.cine.PistasCine
import com.aio.cine.PonerFilas
import com.aio.cine.TituloCine
import com.aio.cine.alPasarRaton
import com.aio.cine.colorDe
import com.aio.cine.controlRaton
import com.aio.cine.elegirPestana
import com.aio.cine.filaPestanas
import com.aio.cine.letra
import com.aio.cine.menuDeTitulo
import com.aio.cine.relojCineMs
import com.aio.cine.ruedaCine
import com.aio.cine.tv
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.TipoEvento
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.LocalAioTema
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import com.aio.ui.conGrosor
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Las filas del Calendario en el enfoque. */
internal object FilasCalendario {
    const val Cabecera = "cal:cabecera"
    const val Mes = "cal:mes"
    const val Panel = "cal:panel"
}

private const val BotonAnterior = 0
private const val BotonSiguiente = 1
private const val BotonFiltro = 2
private const val BotonAgregar = 3
private const val BotonActualizar = 4

private val Meses = listOf("Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio", "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre")
/** La semana empieza en domingo, como en los calendarios de México. */
private val DiasSemana = listOf("dom", "lun", "mar", "mié", "jue", "vie", "sáb")

/** En qué columna (0: domingo) cae [d]. */
private fun columna(d: LocalDate): Int = d.dayOfWeek.value % 7

/** La hora de los estrenos, de 0 a 24 (como la de AIO: Configuración › Pantalla y sonido). La pone AppAio. */
val LocalHora24 = staticCompositionLocalOf { false }

/** El color principal, para el día de hoy y las etiquetas. */
private val Principal: Color @Composable @ReadOnlyComposable get() = LocalAioTema.current.acento

private val AltoEvento = 136.tv
private val SeparacionEventos = 10.tv
private val AltoDia = 40.tv

/**
 * El Calendario, como el de la app de Apple TV: a la izquierda el mes, con los pósteres de lo que se estrena cada día, y a la
 * derecha la lista de próximos por día, con su hora de México. La cruceta mueve el día (de la última columna se pasa a la
 * lista y con ← se regresa); A en un día va a sus estrenos y A en un estreno abre su ficha; LB y RB cambian de mes, X filtra
 * e Y vuelve a hoy.
 */
@Composable
internal fun CalendarioCinePantalla(c: ContextoCine, foco: EnfoqueFilas) {
    val cal = c.calendario
    val e = c.estado.calendario
    val datos = cal.datos
    val hoy = cal.hoy
    val alcance = rememberCoroutineScope()
    var menu by remember { mutableStateOf<OpcionesMenu?>(null) }
    LaunchedEffect(cal) { cal.actualizarSiHaceFalta() }
    val dia = e.dia ?: hoy
    val mes = e.mes ?: YearMonth.from(dia)
    val lista = remember(datos.estrenos, e.filtro) {
        datos.estrenos.filter { e.filtro == FiltroCalendario.Todo || (it.tipo == TipoEstreno.Serie) == (e.filtro == FiltroCalendario.Series) }
    }
    val porDia = remember(lista) { lista.groupBy { it.dia } }
    val dias = remember(porDia) { porDia.keys.sorted() }

    fun ponerDia(d: LocalDate, raton: Boolean = false, enfocar: Boolean = true) {
        e.dia = d; e.mes = YearMonth.from(d)
        foco.recordar(FilasCalendario.Mes, d.dayOfMonth - 1)
        if (enfocar) foco.enfocar(FilasCalendario.Mes, d.dayOfMonth - 1, raton)
    }
    fun cambiarMes(d: Int): Boolean {
        val m = mes.plusMonths(d.toLong())
        if (m !in cal.meses) return false
        ponerDia(if (m == YearMonth.from(hoy)) hoy else m.atDay(minOf(dia.dayOfMonth, m.lengthOfMonth())), enfocar = foco.fila == FilasCalendario.Mes || foco.fila == FilasCalendario.Panel)
        return true
    }
    fun filtrar(d: Int) { val f = FiltroCalendario.entries; e.filtro = f[(e.filtro.ordinal + d + f.size) % f.size] }

    PonerFilas(
        foco,
        listOf(
            filaPestanas(c.estado), FilaFoco(FilasCalendario.Cabecera, 5, entrada = BotonFiltro),
            FilaFoco(FilasCalendario.Mes, mes.lengthOfMonth(), entrada = dia.dayOfMonth - 1, siempreEntrada = true), FilaFoco(FilasCalendario.Panel, lista.size, columnas = 1),
        ),
        inicial = FilasCalendario.Mes,
    )
    /** El primer estreno del día elegido o, si no hay, el siguiente. */
    fun primeroDesde(d: LocalDate): Int = lista.indexOfFirst { it.dia >= d }.let { if (it < 0) lista.lastIndex else it }
    fun abrir(x: Estreno) = c.estado.abrirFicha(tituloDe(x), x.temporada, x.episodio)
    fun elegir(fila: String, i: Int) {
        when (fila) {
            FilaPestanas -> elegirPestana(c, foco, i)
            FilasCalendario.Cabecera -> when (i) {
                BotonAnterior -> cambiarMes(-1)
                BotonSiguiente -> cambiarMes(1)
                BotonFiltro -> menu = OpcionesMenu("Mostrar", FiltroCalendario.entries.map { f -> OpcionMenu(f.titulo, elegida = f == e.filtro) { e.filtro = f } })
                BotonAgregar -> c.estado.abrir(PantallaCine.Sugerencias)
                BotonActualizar -> alcance.launch { cal.actualizar() }
            }
            FilasCalendario.Mes -> { val d = mes.atDay(i + 1); if (porDia[d] != null) foco.enfocar(FilasCalendario.Panel, primeroDesde(d)) }
            FilasCalendario.Panel -> lista.getOrNull(i)?.let(::abrir)
        }
    }
    ManejarFilas(foco, activa = menu == null, alElegir = ::elegir) { ev ->
        val fila = foco.fila
        when (ev.boton) {
            // ← de la lista: al día del estreno que se estaba viendo
            Boton.Izquierda -> if (fila == FilasCalendario.Panel) { ponerDia(dia); SonidosNavegacion.mover(); true } else false
            Boton.B -> if (ev.tipo == TipoEvento.Pulsar && fila == FilasCalendario.Panel) { ponerDia(dia); true } else false
            Boton.X -> if (ev.tipo == TipoEvento.Pulsar && fila != FilaPestanas) {
                val x = lista.getOrNull(foco.indice(FilasCalendario.Panel)).takeIf { fila == FilasCalendario.Panel }
                if (x != null) { menu = menuDeTitulo(c, tituloDe(x)); SonidosNavegacion.elegir() } else { filtrar(1); SonidosNavegacion.mover() }
                true
            } else false
            Boton.Y -> if (ev.tipo == TipoEvento.Pulsar) { ponerDia(hoy); SonidosNavegacion.elegir(); true } else false
            Boton.LB, Boton.RB -> { if (fila != FilaPestanas && cambiarMes(if (ev.boton == Boton.LB) -1 else 1)) SonidosNavegacion.mover(); true }
            else -> false
        }
    }
    // el mes se recorre por semanas: aquí la cruceta (la lista y la cabecera, como cualquier fila)
    var ultimo by remember { mutableLongStateOf(0L) }
    ManejarEntrada(menu == null && foco.fila == FilasCalendario.Mes) { ev ->
        val salto = when (ev.boton) { Boton.Izquierda -> -1; Boton.Derecha -> 1; Boton.Arriba -> -7; Boton.Abajo -> 7; else -> 0 }
        if (!ev.baja || salto == 0) return@ManejarEntrada false
        val ahora = relojCineMs()
        if (ev.tipo == TipoEvento.Repetir && ahora - ultimo < MovimientoCine.PasoMinimoMs) return@ManejarEntrada true
        ultimo = ahora
        val otro = dia.plusDays(salto.toLong())
        val movio = when {
            salto == 1 && (columna(dia) == 6 || otro.month != dia.month) -> { if (lista.isNotEmpty()) { foco.enfocar(FilasCalendario.Panel, primeroDesde(dia)); true } else false }
            salto == -1 && columna(dia) == 0 -> false
            otro.month != dia.month -> if (salto == -7) { foco.enfocar(FilasCalendario.Cabecera, foco.indice(FilasCalendario.Cabecera)); true } else false
            else -> { ponerDia(otro); true }
        }
        if (movio) SonidosNavegacion.mover()
        true
    }
    // ↑ del primer estreno de la lista: a la cabecera (y no al mes, que está a su lado)
    ManejarEntrada(menu == null && foco.fila == FilasCalendario.Panel) { ev ->
        if (ev.boton == Boton.Arriba && ev.baja && foco.indice(FilasCalendario.Panel) == 0) {
            foco.enfocar(FilasCalendario.Cabecera, foco.indice(FilasCalendario.Cabecera)); SonidosNavegacion.mover(); true
        } else false
    }
    // en la lista, el mes acompaña al estreno enfocado
    val enPanel = foco.fila == FilasCalendario.Panel
    val iPanel = foco.indice(FilasCalendario.Panel)
    LaunchedEffect(enPanel, iPanel, lista) { if (enPanel) lista.getOrNull(iPanel)?.let { if (it.dia != e.dia) ponerDia(it.dia, enfocar = false) } }

    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize().padding(start = 80.tv, end = 80.tv, top = 146.tv, bottom = 62.tv), horizontalArrangement = Arrangement.spacedBy(40.tv)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(16.tv)) {
                Cabecera(mes, e.filtro, datos.cargando, foco) { elegir(FilasCalendario.Cabecera, it) }
                RejillaMes(mes, dia, hoy, porDia, foco, Modifier.weight(1f), alRodar = { cambiarMes(it) }, alPasar = { d -> ponerDia(d, raton = true) }, alElegir = { d -> ponerDia(d, raton = true); if (porDia[d] != null) elegir(FilasCalendario.Mes, d.dayOfMonth - 1) })
            }
            PanelProximos(datos, lista, porDia, dias, dia, hoy, e.filtro, foco, Modifier.width(610.tv).fillMaxHeight()) { elegir(FilasCalendario.Panel, it) }
        }
        PistasCine(
            when (foco.fila) {
                FilaPestanas -> listOf(Pista("A", "Entrar"), Pista("LT", "/ RT Pestañas"), Pista("B", "Menú"))
                FilasCalendario.Panel -> listOf(Pista("A", "Abrir ficha"), Pista("X", "Más opciones"), Pista("LB", "/ RB Mes"), Pista("Y", "Hoy"), Pista("LT", "/ RT Pestañas"), Pista("B", "Al mes"))
                else -> listOf(Pista("A", if (foco.fila == FilasCalendario.Mes) "Ver sus estrenos" else "Elegir"), Pista("LB", "/ RB Mes"), Pista("X", "Filtrar"), Pista("Y", "Hoy"), Pista("LT", "/ RT Pestañas"), Pista("B", "Menú"))
            },
            velo = false,
        )
        menu?.let { m -> MenuCine(m) { menu = null } }
    }
}

/** El título de Cine que abre este estreno. */
internal fun tituloDe(x: Estreno): TituloCine = TituloCine(x.id, x.tipoTitulo, x.nombre, x.poster, x.fondo ?: x.imagen)

/** El mes y el año con sus flechas y, a la derecha, qué se muestra, agregar y actualizar. */
@Composable
private fun Cabecera(mes: YearMonth, filtro: FiltroCalendario, cargando: Boolean, foco: EnfoqueFilas, alElegir: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().height(84.tv), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.tv)) {
        BotonRedondo(AioIconos.FlechaIzquierda, foco, BotonAnterior, alElegir)
        Column(Modifier.width(270.tv), horizontalAlignment = Alignment.CenterHorizontally) {
            Texto("${mes.year}", letra(22, FontWeight.Medium, Color.White.copy(alpha = 0.6f)), sinCorte = true)
            Texto(Meses[mes.monthValue - 1], letra(40, FontWeight.Bold), sinCorte = true)
        }
        BotonRedondo(AioIconos.FlechaDerecha, foco, BotonSiguiente, alElegir)
        Box(Modifier.weight(1f))
        ChipVidrio(filtro.titulo, foco.esta(FilasCalendario.Cabecera, BotonFiltro), Modifier.controlRaton(foco, FilasCalendario.Cabecera, BotonFiltro) { alElegir(BotonFiltro) }, llenaConFoco = true, flecha = true, alto = 72.tv, puntos = 26)
        BotonRedondo(IconosCine.CalendarioMas, foco, BotonAgregar, alElegir)
        if (cargando) Box(Modifier.size(76.tv), contentAlignment = Alignment.Center) { Cargando(tamano = 38.tv) } else BotonRedondo(AioIconos.Reiniciar, foco, BotonActualizar, alElegir)
    }
}

@Composable
private fun BotonRedondo(icono: ImageVector, foco: EnfoqueFilas, i: Int, alElegir: (Int) -> Unit) {
    val a by animateFloatAsState(if (foco.esta(FilasCalendario.Cabecera, i)) 1f else 0f, MovimientoCine.foco(), label = "boton")
    Box(
        Modifier.controlRaton(foco, FilasCalendario.Cabecera, i) { alElegir(i) }.graphicsLayer { val e = 1f + 0.08f * a; scaleX = e; scaleY = e }.size(76.tv).clip(CircleShape)
            .drawBehind { drawRect(Color.White.copy(alpha = 0.14f + 0.86f * a)) },
        contentAlignment = Alignment.Center,
    ) { AioIcono(conGrosor(icono, 2.4f), androidx.compose.ui.graphics.lerp(Color.White, Color.Black, a), 32.tv) }
}

// ───────────── El mes ─────────────

@Composable
private fun RejillaMes(
    mes: YearMonth, dia: LocalDate, hoy: LocalDate, porDia: Map<LocalDate, List<Estreno>>, foco: EnfoqueFilas, modifier: Modifier,
    alRodar: (Int) -> Unit, alPasar: (LocalDate) -> Unit, alElegir: (LocalDate) -> Unit,
) {
    val hueco = columna(mes.atDay(1))
    val semanas = (hueco + mes.lengthOfMonth() + 6) / 7
    val enfocado = foco.fila == FilasCalendario.Mes
    // quedarse 3 s en un día con más estrenos de los que caben lo agranda
    var abierto by remember { mutableStateOf<LocalDate?>(null) }
    LaunchedEffect(enfocado, dia, porDia) { abierto = null; if (enfocado && (porDia[dia]?.size ?: 0) > 3) { kotlinx.coroutines.delay(MovimientoCine.ExpandirMs); abierto = dia } }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.tv)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.tv)) {
            DiasSemana.forEach { d -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Texto(d, letra(20, FontWeight.SemiBold, Color.White.copy(alpha = 0.7f)), sinCorte = true) } }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).ruedaCine { b -> if (b == Boton.Arriba || b == Boton.Abajo) alRodar(if (b == Boton.Arriba) -1 else 1) }) {
            val sep = 10.tv
            val ancho = (maxWidth - sep * 6) / 7
            val alto = ((maxHeight - sep * (semanas - 1)) / semanas).coerceAtMost(150.tv)
            for (n in 1..mes.lengthOfMonth()) {
                val d = mes.atDay(n)
                val k = hueco + n - 1
                Box(Modifier.offset((ancho + sep) * (k % 7), (alto + sep) * (k / 7))) {
                    CeldaDia(d, porDia[d].orEmpty(), esHoy = d == hoy, elegido = d == dia, enfocado = enfocado && d == dia, ancho, alto, Modifier.controlRaton(foco, FilasCalendario.Mes, n - 1) { alElegir(d) }.alPasarRaton { alPasar(d) })
                }
            }
            abierto?.let { d -> val k = hueco + d.dayOfMonth - 1; DiaAbierto(porDia[d].orEmpty(), d, d == hoy, ancho, alto, (ancho + sep) * (k % 7), (alto + sep) * (k / 7), maxWidth, maxHeight) }
        }
    }
}


@Composable
private fun CeldaDia(d: LocalDate, estrenos: List<Estreno>, esHoy: Boolean, elegido: Boolean, enfocado: Boolean, ancho: Dp, alto: Dp, modifier: Modifier) {
    val a by animateFloatAsState(if (enfocado) 1f else 0f, MovimientoCine.foco(), label = "dia")
    val fondo = if (elegido) 0.12f else if (esHoy) 0.15f else 0.09f
    val vacio = estrenos.isEmpty()
    val principal = Principal
    Box(
        modifier.size(ancho, alto).clip(RoundedCornerShape(16.tv)).background(Color.White.copy(alpha = if (vacio && !elegido && !esHoy) 0.05f else fondo))
            .drawBehind {
                val r = CornerRadius(16.tv.toPx())
                if (esHoy && a < 1f) drawRoundRect(principal, cornerRadius = r, style = Stroke(3.tv.toPx() * 2))
                if (a > 0f) drawRoundRect(Color.White.copy(alpha = a), cornerRadius = r, style = Stroke(4.tv.toPx() * 2))
            }.padding(7.tv),
    ) {
        Numero(d.dayOfMonth, esHoy)
        if (!vacio) {
            // hasta tres pósteres (uno o dos se ven más grandes); el resto, en «+N»
            val unicos = remember(estrenos) { estrenos.distinctBy { it.claveTitulo } }
            val n = unicos.size.coerceAtMost(3)
            val anchoPoster = minOf((alto - 14.tv - 34.tv).coerceAtLeast(20.dp) * 2f / 3f, (ancho - 14.tv - 4.tv * (n - 1)) / n)
            Row(Modifier.align(Alignment.BottomCenter), horizontalArrangement = Arrangement.spacedBy(4.tv)) {
                unicos.take(3).forEach { PosterMini(it, anchoPoster, anchoPoster * 1.5f) }
            }
            // cuántos son (en el de hoy solo el número: ahí ya dice HOY)
            if (estrenos.size > 1) Texto(if (unicos.size > 3) "+${unicos.size - 3}" else if (esHoy) "${estrenos.size}" else "${estrenos.size} estrenos", letra(16, FontWeight.Bold, Color.White.copy(alpha = 0.8f)), Modifier.align(Alignment.TopEnd).padding(top = 6.tv, end = 4.tv), sinCorte = true)
        }
    }
}

@Composable
private fun Numero(n: Int, esHoy: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.tv)) {
        Box(Modifier.size(30.tv).clip(CircleShape).background(if (esHoy) Principal else Color.Transparent), contentAlignment = Alignment.Center) {
            Texto("$n", letra(18, FontWeight.Black, if (esHoy) Color.White else Color.White), sinCorte = true)
        }
        if (esHoy) Texto("HOY", letra(14, FontWeight.Black, Principal), sinCorte = true)
    }
}

@Composable
private fun PosterMini(x: Estreno, ancho: Dp, alto: Dp) {
    Box(Modifier.size(ancho, alto).clip(RoundedCornerShape(6.tv)).background(colorDe(x.id)), contentAlignment = Alignment.Center) {
        Texto(x.nombre, letra(12, FontWeight.Bold), Modifier.padding(3.tv), lineas = 3)
        x.poster?.takeIf { it.isNotBlank() }?.let { ImagenPortadaEscalada(it, ancho, alto, Modifier.fillMaxSize()) }
    }
}

/** El día agrandado (1.7 veces) con un mosaico de hasta doce pósteres. */
@Composable
private fun DiaAbierto(estrenos: List<Estreno>, d: LocalDate, esHoy: Boolean, ancho: Dp, alto: Dp, x: Dp, y: Dp, anchoMes: Dp, altoMes: Dp) {
    val crece = remember(d) { Animatable(0f) }
    LaunchedEffect(d) { crece.animateTo(1f, MovimientoCine.Abrir) }
    val w = ancho * 1.7f
    val h = (alto * 1.7f).coerceAtMost(altoMes)
    val unicos = remember(estrenos) { estrenos.distinctBy { it.claveTitulo } }
    Column(
        Modifier.offset((x - (w - ancho) / 2).coerceIn(0.dp, anchoMes - w), (y - (h - alto) / 2).coerceIn(0.dp, altoMes - h))
            .graphicsLayer { val e = 0.6f + 0.4f * crece.value; scaleX = e; scaleY = e; alpha = crece.value }
            .size(w, h).clip(RoundedCornerShape(20.tv)).background(Color(0xFF2B2E35))
            .drawBehind { drawRoundRect(Color.White, cornerRadius = CornerRadius(20.tv.toPx()), style = Stroke(4.tv.toPx() * 2)) }.padding(12.tv),
        verticalArrangement = Arrangement.spacedBy(6.tv),
    ) {
        Numero(d.dayOfMonth, esHoy)
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val filas = ((unicos.size.coerceAtMost(12) + 3) / 4).coerceAtLeast(1)
            val altoP = (maxHeight - 5.tv * (filas - 1)) / filas
            val anchoP = minOf(altoP * 2f / 3f, (maxWidth - 15.tv) / 4)
            val caben = 12
            Column(Modifier.align(Alignment.Center), verticalArrangement = Arrangement.spacedBy(5.tv)) {
                unicos.take(caben).chunked(4).forEachIndexed { f, l ->
                    Row(horizontalArrangement = Arrangement.spacedBy(5.tv)) {
                        l.forEachIndexed { i, x ->
                            if (f * 4 + i == caben - 1 && unicos.size > caben) Box(Modifier.size(anchoP, anchoP * 1.5f).clip(RoundedCornerShape(6.tv)).background(Color.White.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                Texto("+${unicos.size - caben + 1}", letra(18, FontWeight.Bold), sinCorte = true)
                            } else PosterMini(x, anchoP, anchoP * 1.5f)
                        }
                    }
                }
            }
        }
    }
}

// ───────────── La lista de próximos ─────────────

@Composable
private fun PanelProximos(
    datos: DatosCalendario, lista: List<Estreno>, porDia: Map<LocalDate, List<Estreno>>, dias: List<LocalDate>, dia: LocalDate, hoy: LocalDate,
    filtro: FiltroCalendario, foco: EnfoqueFilas, modifier: Modifier, alElegir: (Int) -> Unit,
) {
    val en24 = LocalHora24.current
    val principal = Principal
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.tv)) {
        Column(Modifier.height(84.tv), verticalArrangement = Arrangement.spacedBy(5.tv, Alignment.CenterVertically)) {
            Texto("Próximos estrenos", letra(32, FontWeight.Bold), sinCorte = true)
            Texto("Hora del centro de México" + (datos.actualizado?.let { " · actualizado ${actualizadoHace(it, hoy, en24)}" } ?: ""), letra(20, color = Color.White.copy(alpha = 0.6f)), lineas = 1)
        }
        datos.problema?.let { p ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.tv)).background(AioColores.Naranja.copy(alpha = 0.16f)).padding(horizontal = 16.tv, vertical = 12.tv), horizontalArrangement = Arrangement.spacedBy(12.tv), verticalAlignment = Alignment.CenterVertically) {
                AioIcono(AioIconos.Info, AioColores.Naranja, 26.tv)
                Texto(p.texto, letra(20, FontWeight.Medium, Color.White.copy(alpha = 0.9f), 27), lineas = 3)
            }
        }
        if (lista.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(20.tv)).background(Color.White.copy(alpha = 0.05f))) {
                if (datos.cargando) Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.tv)) { Cargando(tamano = 54.tv); Texto("Buscando fechas de estreno…", letra(24, FontWeight.Medium), sinCorte = true) }
                else Box(Modifier.fillMaxSize().padding(horizontal = 24.tv)) {
                    when {
                        datos.seguidos.isEmpty() -> AvisoVacio("Tu calendario está vacío", "Agrega series y películas con el botón «Agregar al calendario» de su ficha, o con el botón de agregar de arriba. Lo de tu biblioteca y lo que estás viendo entra solo.")
                        filtro != FiltroCalendario.Todo -> AvisoVacio("Sin estrenos de ${filtro.titulo.lowercase()}", "Cambia el filtro para ver lo demás.")
                        else -> AvisoVacio("Sin estrenos próximos", if (datos.seguidos.size == 1) "El título que sigues todavía no tiene fecha." else "Ninguno de los ${datos.seguidos.size} títulos que sigues tiene fecha todavía.")
                    }
                }
            }
            return
        }
        val estado = rememberLazyListState()
        val d = LocalDensity.current
        val enPanel = foco.fila == FilasCalendario.Panel
        val i = foco.indice(FilasCalendario.Panel).coerceIn(0, lista.lastIndex)
        // dónde empieza cada día en la lista (sus estrenos van seguidos)
        val inicios = remember(dias, porDia) { var n = 0; dias.associateWith { x -> n.also { n += porDia.getValue(x).size } } }
        LaunchedEffect(enPanel, if (enPanel) i else -1, dia, lista) {
            if (foco.porRaton && enPanel) return@LaunchedEffect
            val x = if (enPanel) lista[i].dia else dias.firstOrNull { it >= dia } ?: dias.last()
            val dentro = if (enPanel) i - inicios.getValue(x) else 0
            val px = with(d) { if (dentro == 0) 0 else (AltoDia + (AltoEvento + SeparacionEventos) * (dentro - 1)).roundToPx() }
            estado.animateScrollToItem(dias.indexOf(x), px)
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().ruedaCine { b -> if (b == Boton.Arriba || b == Boton.Abajo) { foco.enfocar(FilasCalendario.Panel, (i + if (b == Boton.Abajo) 1 else -1).coerceIn(0, lista.lastIndex)); SonidosNavegacion.mover() } }
                .arrastrarConDedo(estado, Orientation.Vertical, alArrastrar = foco::soltarVista),
            state = estado, userScrollEnabled = false, verticalArrangement = Arrangement.spacedBy(18.tv), contentPadding = PaddingValues(bottom = 20.tv),
        ) {
            items(dias.size, key = { "$${dias[it]}" }) { n ->
                val x = dias[n]
                val de = porDia.getValue(x)
                val primero = inicios.getValue(x)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.tv)).background(Color.White.copy(alpha = if (x == dia) 0.10f else 0.04f))
                        .drawBehind { if (x == hoy) drawRoundRect(principal.copy(alpha = 0.7f), cornerRadius = CornerRadius(16.tv.toPx()), style = Stroke(2.tv.toPx() * 2)) }.padding(14.tv),
                    verticalArrangement = Arrangement.spacedBy(SeparacionEventos),
                ) {
                    Box(Modifier.height(AltoDia - SeparacionEventos), contentAlignment = Alignment.CenterStart) { Texto(diaConAnio(x, hoy), letra(23, FontWeight.Bold, if (x == hoy) Principal else Color.White), lineas = 1) }
                    de.forEachIndexed { k, s -> TarjetaEstreno(s, foco.esta(FilasCalendario.Panel, primero + k), en24, Modifier.controlRaton(foco, FilasCalendario.Panel, primero + k) { alElegir(primero + k) }) }
                }
            }
            item(key = "pie") {
                Column(Modifier.padding(horizontal = 6.tv, vertical = 6.tv), verticalArrangement = Arrangement.spacedBy(8.tv)) {
                    if (datos.sinFecha > 0) Texto(if (datos.sinFecha == 1) "Un título de los que sigues aún no tiene fecha próxima." else "${datos.sinFecha} títulos de los que sigues aún no tienen fecha próxima.", letra(18, color = Color.White.copy(alpha = 0.6f), interlineado = 25), lineas = 2)
                    if (lista.any { it.fuenteHora == FuenteHora.TvMaze }) Texto("Horarios de series: TVmaze (CC BY-SA)", letra(17, color = Color.White.copy(alpha = 0.5f)), lineas = 1)
                }
            }
        }
    }
}

private fun diaConAnio(d: LocalDate, hoy: LocalDate): String = TextosEstreno.dia(d, hoy) + if (d.year != hoy.year) " de ${d.year}" else ""

private fun actualizadoHace(t: java.time.Instant, hoy: LocalDate, en24: Boolean): String {
    val d = diaEnMexico(t)
    return when (ChronoUnit.DAYS.between(d, hoy)) { 0L -> "a las ${TextosEstreno.hora(t, en24)}"; 1L -> "ayer"; else -> "el ${d.dayOfMonth} de ${Meses[d.monthValue - 1].lowercase()}" }
}

/** Un estreno: su imagen, la hora (o que falta por confirmar), qué es, el título y el episodio. */
@Composable
private fun TarjetaEstreno(x: Estreno, enfocado: Boolean, en24: Boolean, modifier: Modifier) {
    val a by animateFloatAsState(if (enfocado) 1f else 0f, MovimientoCine.foco(), label = "estreno")
    Row(
        modifier.graphicsLayer { val e = 1f + 0.02f * a; scaleX = e; scaleY = e }.fillMaxWidth().height(AltoEvento).clip(RoundedCornerShape(14.tv)).background(Color.White.copy(alpha = 0.06f + 0.14f * a))
            .drawBehind { if (a > 0f) drawRoundRect(Color.White.copy(alpha = a), cornerRadius = CornerRadius(14.tv.toPx()), style = Stroke(MedidasCine.Contorno.toPx() * 2)) }.padding(12.tv),
        horizontalArrangement = Arrangement.spacedBy(16.tv), verticalAlignment = Alignment.CenterVertically,
    ) {
        val imagen = (x.imagen ?: x.fondo)?.takeIf { it.isNotBlank() }
        Box(Modifier.size(200.tv, 112.tv).clip(RoundedCornerShape(9.tv)).background(colorDe(x.id))) {
            if (imagen != null) ImagenPortadaEscalada(imagen, 200.tv, 112.tv, Modifier.fillMaxSize())
            else x.poster?.takeIf { it.isNotBlank() }?.let { ImagenPortadaEscalada(it, 200.tv, 112.tv, Modifier.fillMaxSize()) }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.tv)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.tv), verticalAlignment = Alignment.CenterVertically) {
                if (x.tipo == TipoEstreno.Serie) {
                    AioIcono(AioIconos.Reloj, Color.White.copy(alpha = if (x.hora != null) 0.9f else 0.55f), 20.tv)
                    Texto(TextosEstreno.hora(x.hora, en24).replaceFirstChar { it.uppercase() }, letra(20, FontWeight.SemiBold, Color.White.copy(alpha = if (x.hora != null) 0.95f else 0.6f)), sinCorte = true)
                }
                x.clase.titulo?.let { Texto(it, letra(20, FontWeight.Bold, Principal), lineas = 1) }
            }
            Texto(x.nombre, letra(26, FontWeight.Bold), lineas = 1)
            val abajo = if (x.tipo == TipoEstreno.Serie) listOfNotNull(x.codigo, x.nombreEpisodio).joinToString(" · ") else TextosEstreno.paisPrestado(x.pais) ?: "Película · estreno en México"
            Texto(abajo, letra(20, FontWeight.Medium, Color.White.copy(alpha = 0.7f), 26), lineas = if (x.pais != null) 2 else 1)
        }
    }
}
