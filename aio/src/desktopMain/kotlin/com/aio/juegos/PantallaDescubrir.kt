package com.aio.juegos

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.accion
import com.aio.entrada.horizontalConDedo
import com.aio.entrada.verticalConDedo
import com.aio.juegos.motor.JuegoTienda
import com.aio.juegos.motor.RequisitosJuego
import com.aio.shell.BotonPlano
import com.aio.ui.AioColores
import com.aio.ui.CurvaEnfoque
import com.aio.ui.ImagenMiniatura
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.LocalAioTema
import com.aio.ui.LocalAnimacionesVivas
import com.aio.ui.Texto
import com.aio.ui.medida
import com.aio.ui.texto
import com.aio.ui.titulo
import com.aio.ui.velo
import java.time.LocalDate

/*
 * Descubrir (diseño «Descubrir 1 · Estilo Steam»): las categorías a la izquierda, un destacado grande con sus cinco miniaturas y, debajo, las filas de
 * portadas. El diseño es de 1280 × 720 y AIO se dibuja a 1440 × 810: sus medidas van por 1.125 ([d]).
 */

internal val Int.d: Dp get() = (this * 1.125f).dp

/** Lo que se eligió en Descubrir mientras AIO está abierto: al volver a la pestaña, todo sigue en su lugar. */
internal class EstadoTienda {
    var categoria by mutableStateOf(CategoriaTienda.Estrenos)
        private set
    var destacado by mutableIntStateOf(0)
    /** La clave de la fila de la que se ven todos sus juegos (null: la pantalla de siempre). */
    var verTodo by mutableStateOf<String?>(null)
    var busqueda by mutableStateOf("")
    /** Lo que contestó la tienda a [busqueda]; null: buscando. */
    var hallados by mutableStateOf<List<JuegoTienda>?>(null)
    var sinRedAlBuscar by mutableStateOf(false)
    /** De qué texto son los [hallados]. */
    var buscado = ""
    /** El control que recibe el enfoque al volver de «Ver todo». */
    var enfocarAlVolver by mutableStateOf<String?>(null)
    /** Sube al pedir que se intente otra vez. */
    var intento by mutableIntStateOf(0)
    var desplazado by mutableStateOf(ScrollState(0))
        private set
    val desplazadoTodo = ScrollState(0)

    fun elegir(c: CategoriaTienda) {
        verTodo = null; busqueda = ""
        if (c == categoria) return
        categoria = c; destacado = 0; desplazado = ScrollState(0)
    }
}

/** Lo que se dibuja. [juegos] null: todavía no llega nada. */
internal class DatosDescubrir(
    val juegos: List<JuegoTienda>?, val vista: VistaTienda, val hoy: LocalDate, val problema: String?, val cuentas: Map<CategoriaTienda, Int> = emptyMap(),
    val requisitos: Map<String, RequisitosJuego> = emptyMap(),
    /** Cuándo se guardó lo que se ve («hace 3 h»), si no se pudo actualizar. */
    val guardado: String? = null,
)

private val AnchoCategorias = 200.d
private val AltoPortada = 172.d
private val AnchoPortada = 128.d

@Composable
internal fun PantallaDescubrir(e: EstadoTienda, x: DatosDescubrir, modifier: Modifier = Modifier, alAbrir: (JuegoTienda) -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = 32.dp), horizontalArrangement = Arrangement.spacedBy(16.d)) {
        Categorias(e, x)
        // cada categoría entra con un fundido corto
        val vivas = LocalAnimacionesVivas.current
        key(e.categoria, e.verTodo, e.busqueda.isNotBlank()) {
            val entra = remember { Animatable(if (vivas) 0f else 1f) }
            LaunchedEffect(Unit) { entra.animateTo(1f, tween(220, easing = CurvaEnfoque)) }
            Box(Modifier.weight(1f).graphicsLayer { alpha = entra.value; translationY = (1f - entra.value) * 10.dp.toPx() }) {
                val fila = x.vista.filas.firstOrNull { it.clave == e.verTodo }
                when {
                    e.busqueda.isNotBlank() -> Rejilla(
                        e, "Resultados de «${e.busqueda.trim()}»", e.hallados.orEmpty(), x.hoy, alAbrir,
                        aviso = when { e.sinRedAlBuscar -> "Sin conexión: no se pudo buscar en la tienda."; e.hallados == null -> "Buscando en la tienda…"; e.hallados!!.isEmpty() -> "La tienda no tiene un juego que se llame así."; else -> null },
                    )
                    // «Ver todo» de la primera fila es la categoría completa
                    fila != null -> Rejilla(e, fila.titulo, if (fila.clave == "principal") x.juegos.orEmpty() else fila.juegos, x.hoy, alAbrir)
                    x.juegos.isNullOrEmpty() -> SinJuegos(e, x)
                    else -> Principal(e, x, alAbrir)
                }
            }
        }
    }
}

@Composable
private fun Categorias(e: EstadoTienda, x: DatosDescubrir) {
    val acento = LocalAioTema.current.acento
    Column(Modifier.width(AnchoCategorias).padding(top = 20.d)) {
        Texto("CATEGORÍAS", texto(13.sp, color = Color(0xFF7C86A3)).copy(letterSpacing = 1.sp), Modifier.padding(start = 14.d, top = 4.d, bottom = 8.d), sinCorte = true)
        val mapa = LocalMapaEnfoque.current
        for (c in CategoriaTienda.entries) {
            val si = c == e.categoria && e.busqueda.isBlank()
            Row(
                Modifier.fillMaxWidth().accion("categoria:${c.name}", 10.d) { mapa?.enfocado = "categoria:${c.name}"; e.elegir(c) }.medida("caja", "categoria")
                    .height(38.d).clip(RoundedCornerShape(10.d)).background(if (si) acento.copy(alpha = 0.18f) else Color.Transparent).padding(horizontal = 14.d),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            ) {
                Texto(c.titulo, texto(15.5.sp, if (si) FontWeight.Bold else FontWeight.Normal, if (si) Color.White else AioColores.Apagado), sinCorte = true)
                // solo de las que ya se abrieron: contar las demás sería pedirlas
                x.cuentas[c]?.let { Texto("$it", texto(12.sp, color = Color(0xFF7C86A3)), sinCorte = true) }
            }
        }
        Texto("Datos de la tienda de Steam", texto(12.sp, color = Color(0xFF7C86A3)), Modifier.padding(start = 14.d, top = 14.d), sinCorte = true)
        if (x.problema != null && !x.juegos.isNullOrEmpty()) {
            Texto(listOfNotNull(x.problema, x.guardado?.let { "Ves lo guardado $it." }).joinToString(". ").replace("..", "."), texto(12.sp, color = AioColores.Naranja), Modifier.padding(start = 14.d, top = 8.d))
        }
    }
}

@Composable
private fun SinJuegos(e: EstadoTienda, x: DatosDescubrir) {
    Column(Modifier.fillMaxSize().padding(end = 32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        if (x.problema == null) { Texto(if (x.juegos == null) "Trayendo los juegos de la tienda…" else "Por ahora no hay juegos en esta categoría.", texto(16.sp, color = AioColores.Apagado)); return@Column }
        Texto(x.problema, titulo(22.sp))
        Texto(if (x.problema == MotorTienda.SinConexion) "Descubrir necesita internet la primera vez. Después verás aquí lo último guardado." else "No hay nada guardado de esta categoría todavía.", texto(14.sp, color = AioColores.Apagado), Modifier.padding(top = 8.dp, bottom = 18.dp))
        BotonPlano("Reintentar", Modifier.accion("reintentar", 8.dp) { e.intento++ })
    }
}

@Composable
private fun Principal(e: EstadoTienda, x: DatosDescubrir, alAbrir: (JuegoTienda) -> Unit) {
    val mapa = LocalMapaEnfoque.current
    // al subir de las filas al destacado, la pantalla vuelve arriba: si no, solo se verían las miniaturas
    LaunchedEffect(mapa, e.desplazado) {
        androidx.compose.runtime.snapshotFlow { (mapa?.enfocado as? String)?.let { it.startsWith("destacado:") || it == "verDestacado" } == true }.collect { if (it) e.desplazado.animateScrollTo(0, tween(240)) }
    }
    Column(Modifier.fillMaxSize().verticalConDedo(e.desplazado).padding(top = 20.d, bottom = 28.dp)) {
        x.vista.destacados.getOrNull(e.destacado.coerceIn(0, (x.vista.destacados.size - 1).coerceAtLeast(0)))?.let { Destacado(e, x, it, alAbrir) }
        x.vista.filas.forEachIndexed { i, f -> key(f.clave) { Fila(e, f, x.hoy, if (i == 0 && x.vista.destacados.isNotEmpty()) 14.d else 22.d, nota = NotaLigeros.takeIf { i == 0 && e.categoria == CategoriaTienda.Ligeros }, alAbrir) } }
    }
}

private const val NotaLigeros = "Elegidos por su estilo; AIO va confirmando que pidan 4 GB de RAM o menos."

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Destacado(e: EstadoTienda, x: DatosDescubrir, j: JuegoTienda, alAbrir: (JuegoTienda) -> Unit) {
    val acento = LocalAioTema.current.acento
    val mapa = LocalMapaEnfoque.current
    Row(Modifier.padding(end = 32.dp), horizontalArrangement = Arrangement.spacedBy(20.d)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.d)) {
            Box(Modifier.medida("caja", "destacado").size(520.d, 270.d).clip(RoundedCornerShape(16.d)).accion("imagenDestacado", 16.d) { alAbrir(j) }) {
                Crossfade(j, animationSpec = tween(if (LocalAnimacionesVivas.current) 260 else 0)) { v ->
                    Box(Modifier.fillMaxSize().arteDeColor(colorDe(v.appId))) { v.fondo?.let { ImagenPortadaEscalada(it, 520.d, 270.d, Modifier.fillMaxSize()) } }
                }
                Box(Modifier.fillMaxSize().velo(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.6f), vertical = true))
                Etiqueta(if (ClasificarTienda.estreno(j, x.hoy)) "Estreno · ${j.lanzamiento?.year}" else "${j.lanzamiento?.year ?: ""}", Modifier.align(Alignment.TopStart).padding(8.d))
                Texto(j.nombre, titulo(33.sp, color = Color.White).copy(lineHeight = 37.sp), Modifier.align(Alignment.BottomStart).padding(horizontal = 14.d, vertical = 12.d), lineas = 2)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.d)) {
                x.vista.destacados.forEachIndexed { i, m ->
                    val si = m.appId == j.appId
                    Box(
                        // un clic lo muestra; otro lo abre. Con el control, el enfoque ya lo mostró
                        Modifier.accion("destacado:$i", 10.d) { mapa?.enfocado = "destacado:$i"; if (e.destacado == i) alAbrir(m) else e.destacado = i }
                            .graphicsLayer { alpha = if (si) 1f else 0.7f }.let { if (si) it.border(2.dp, acento, RoundedCornerShape(10.d)) else it }
                            .size((520 - 40).d / 5, 62.d).clip(RoundedCornerShape(10.d)).arteDeColor(colorDe(m.appId)),
                    ) { (m.capsula ?: m.fondo)?.let { ImagenMiniatura(it, true, Modifier.fillMaxSize()) } }
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Texto(j.nombre, titulo(29.sp), lineas = 2)
            Texto(listOfNotNull(EtiquetaSteam.genero(j).ifEmpty { null }, cuandoSalio(j.lanzamiento, x.hoy)).joinToString(" · "), texto(14.5.sp, color = TextoTenue), Modifier.padding(top = 6.d), lineas = 1)
            j.descripcion?.let { Texto(it, texto(14.5.sp, color = AioColores.TextoSecundario, interlineado = 21.5.sp), Modifier.padding(top = 14.d), lineas = 5) }
            FlowRow(Modifier.padding(top = 18.d), horizontalArrangement = Arrangement.spacedBy(10.d), verticalArrangement = Arrangement.spacedBy(8.d)) {
                j.porcentaje?.let { Dato("Steam $it %", acento) }
                x.requisitos[j.appId]?.discoMb?.let { Dato("${espacio(it)} en disco") }
                if (j.conMando) Dato("Mando")
            }
            Box(
                Modifier.padding(top = 22.d).accion("verDestacado", 21.d) { alAbrir(j) }.medida("caja", "btn").height(42.d).clip(CircleShape).background(acento).padding(horizontal = 22.d),
                contentAlignment = Alignment.Center,
            ) { Texto("Ver página del juego", texto(16.sp, FontWeight.Bold, Color.White), sinCorte = true) }
        }
    }
}

/** «18 GB», «500 MB»: lo que pide la tienda de espacio en disco. */
internal fun espacio(mb: Int): String = if (mb >= 1024) "${Math.round(mb / 1024f)} GB" else "$mb MB"

@Composable
private fun Dato(t: String, acento: Color? = null) {
    val f = RoundedCornerShape(10.d)
    Box(Modifier.height(34.d).clip(f).background(acento?.copy(alpha = 0.18f) ?: Color.Transparent).border(1.dp, acento ?: Color(0xFF2A3142), f).padding(horizontal = 14.d), contentAlignment = Alignment.Center) {
        Texto(t, texto(14.5.sp, if (acento != null) FontWeight.Bold else FontWeight.Normal, if (acento != null) Color.White else AioColores.TextoSecundario), sinCorte = true)
    }
}

@Composable
private fun Etiqueta(t: String, modifier: Modifier) {
    if (t.isBlank()) return
    Box(modifier.height(20.d).clip(CircleShape).background(Color(0xCC0C0E14)).padding(horizontal = 8.d), contentAlignment = Alignment.Center) { Texto(t, texto(12.sp, FontWeight.Bold, Color.White), sinCorte = true) }
}

@Composable
private fun Fila(e: EstadoTienda, f: FilaTienda, hoy: LocalDate, arriba: Dp, nota: String?, alAbrir: (JuegoTienda) -> Unit) {
    Row(Modifier.padding(top = arriba, bottom = 6.d), horizontalArrangement = Arrangement.spacedBy(12.d), verticalAlignment = Alignment.CenterVertically) {
        Texto(f.titulo, titulo(19.sp), sinCorte = true)
        Box(Modifier.accion("verTodo:${f.clave}", 6.dp) { e.verTodo = f.clave }.padding(horizontal = 4.dp, vertical = 2.dp)) { Texto("Ver todo", texto(13.5.sp, color = TextoTenue), sinCorte = true) }
        nota?.let { Texto(it, texto(12.sp, color = Color(0xFF7C86A3)), lineas = 1) }
    }
    // el margen de adentro es para el anillo y lo que crece la enfocada
    Row(Modifier.offset(x = -MargenFila).horizontalConDedo(remember(f.clave) { ScrollState(0) }).padding(horizontal = MargenFila, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.d)) {
        for (j in f.juegos) key(j.appId) { PortadaTienda(j, "tienda:${f.clave}:${j.appId}", hoy, alAbrir = alAbrir) }
    }
}

private val MargenFila = 10.dp

/** Todos los de una fila, o los de una búsqueda. */
@Composable
private fun Rejilla(e: EstadoTienda, encabezado: String, juegos: List<JuegoTienda>, hoy: LocalDate, alAbrir: (JuegoTienda) -> Unit, aviso: String? = null) {
    LaunchedEffect(Unit) { e.desplazadoTodo.scrollTo(0) }
    Column(Modifier.fillMaxSize().verticalConDedo(e.desplazadoTodo).padding(top = 20.d, end = 32.dp, bottom = 28.dp)) {
        Texto(encabezado, titulo(22.sp), Modifier.padding(bottom = 14.d), lineas = 1)
        aviso?.let { Texto(it, texto(14.sp, color = AioColores.Apagado)) }
        com.aio.ui.RejillaCss(1, autoLlenar = AnchoPortada, separacion = 14.d, separacionFilas = 16.d) {
            for (j in juegos) key(j.appId) { PortadaTienda(j, "todo:${j.appId}", hoy, alAbrir = alAbrir) }
        }
    }
}

/** Una portada. Su enfoque se lee aquí: al moverlo no se vuelven a componer las demás. Su imagen se pide al acercarse a la vista. */
@Composable
private fun PortadaTienda(j: JuegoTienda, clave: String, hoy: LocalDate, alAbrir: (JuegoTienda) -> Unit) {
    val mapa = LocalMapaEnfoque.current
    val enfocada = enfocada(clave)
    val escala by animateFloatAsState(if (enfocada) 1.05f else 1f, tween(if (LocalAnimacionesVivas.current) 180 else 0, easing = CurvaEnfoque))
    var cerca by remember { mutableStateOf(false) }
    Box(
        Modifier.onGloballyPositioned { c ->
            val raiz = c.findRootCoordinates().size
            val p = c.positionInRoot()
            // la que está a menos de una portada de verse ya se va pidiendo
            cerca = p.x < raiz.width + c.size.width && p.x + 2 * c.size.width > 0 && p.y < raiz.height + c.size.height / 2 && p.y + c.size.height * 1.5f > 0
        }.graphicsLayer { scaleX = escala; scaleY = escala }.accion(clave, 12.d) { mapa?.enfocado = clave; alAbrir(j) }.medida("caja", "cov")
            .size(AnchoPortada, AltoPortada).clip(RoundedCornerShape(12.d)).arteDeColor(colorDe(j.appId)),
    ) {
        j.portada?.let { ImagenMiniatura(it, cerca, Modifier.fillMaxSize()) }
        Box(Modifier.fillMaxSize().velo(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.72f), vertical = true))
        when {
            j.descuento > 0 -> Etiqueta("−${j.descuento} %", Modifier.align(Alignment.TopStart).padding(8.d))
            j.lanzamiento?.isAfter(hoy.minusDays(30)) == true -> Etiqueta("Nuevo", Modifier.align(Alignment.TopStart).padding(8.d))
        }
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 12.d, vertical = 10.d)) {
            Texto(j.nombre, titulo(14.5.sp, color = Color.White).copy(lineHeight = 16.5.sp), lineas = 2)
            j.precioTexto?.let { Texto(it, texto(12.sp, color = Color.White.copy(alpha = 0.85f)), Modifier.padding(top = 3.dp), sinCorte = true) }
        }
    }
}
