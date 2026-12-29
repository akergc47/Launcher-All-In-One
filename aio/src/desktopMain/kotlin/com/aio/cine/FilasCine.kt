package com.aio.cine

import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineStart
import com.aio.entrada.arrastrable
import com.aio.entrada.RatonDeVerdad
import com.aio.entrada.Toque
import com.aio.entrada.Inercia
import com.aio.entrada.Arrastre
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * Las filas de Cine: lo enfocado se queda quieto debajo del título de la fila y la fila es la que se corre (como en la
 * app de Apple TV). La posición y lo abierto de una tarjeta se leen al medir y al colocar: moverse no vuelve a componer
 * las tarjetas (solo las dos que cambian de enfoque), y solo se componen las que caben en la pantalla.
 */

/** En qué elemento queda una fila que se suelta en [x] con la velocidad [v]: donde la llevaría su inercia y, con un empujón corto, al menos uno. */
internal fun dondeQueda(inicios: FloatArray, x: Float, v: Float, desde: Float, empujon: Float = 250f): Int {
    val ultimo = inicios.size - 2
    if (ultimo <= 0) return 0
    fun cerca(y: Float) = (0..ultimo).minBy { kotlin.math.abs(inicios[it] - y) }
    val k = cerca(Inercia.calculateTargetValue(x, v))
    val antes = cerca(desde)
    return if (k == antes && kotlin.math.abs(v) > empujon && (x - desde) * v > 0f) (k + if (v > 0) 1 else -1).coerceIn(0, ultimo) else k
}

/** El arrastre de una página que se mueve con [corrida] (en puntos, de 0 a [tope]), con su inercia. */
@Composable
internal fun rememberDesplazamiento(corrida: Animatable<Float, *>, tope: () -> Float, alArrastrar: () -> Unit, alMoverse: (Float) -> Unit = {}): Arrastre {
    val alcance = rememberCoroutineScope()
    val densidad by rememberUpdatedState(LocalDensity.current.density)
    val hasta by rememberUpdatedState(tope)
    val empezar by rememberUpdatedState(alArrastrar)
    val avisar by rememberUpdatedState(alMoverse)
    return remember(corrida) {
        var inercia: Job? = null
        @Suppress("UNCHECKED_CAST") val a = corrida as Animatable<Float, androidx.compose.animation.core.AnimationVector1D>
        fun mover(y: Float) { alcance.launch(start = CoroutineStart.UNDISPATCHED) { a.snapTo(y.coerceIn(0f, hasta())); avisar(a.value) } }
        Arrastre(Orientation.Vertical).apply {
            alTocar = { (inercia?.isActive == true).also { if (it) mover(a.value) } }
            alEmpezar = { empezar(); mover(a.value) }
            alMover = { mover(a.value - it / densidad) }
            alSoltar = { v ->
                inercia = alcance.launch(start = CoroutineStart.UNDISPATCHED) {
                    // se detiene en la orilla
                    var antes = a.value
                    androidx.compose.animation.core.AnimationState(a.value, -v / densidad).animateDecay(Inercia) {
                        val y = value.coerceIn(0f, hasta())
                        if (a.value != antes) { cancelAnimation(); return@animateDecay }
                        mover(y); antes = a.value
                        if (y != value) cancelAnimation()
                    }
                }
            }
        }
    }
}

/**
 * Filas de [paso] de alto que se recorren enteras ([corrida]: cuántas filas van; [n]: la enfocada, a la que va sola). Con [vertical]
 * siguen al dedo y al soltarlas queda una completa, que se enfoca con [alLlegar]. Devuelve la fila alrededor de la que hay que componer.
 */
@Composable
internal fun ArrastrarFilas(vertical: Arrastre, corrida: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>, n: Int, ultima: Int, paso: Dp, alLlegar: (Int) -> Unit): Int {
    val alcance = rememberCoroutineScope()
    val pasoPx by rememberUpdatedState(paso.value * LocalDensity.current.density)
    val fin by rememberUpdatedState(ultima)
    val llegar by rememberUpdatedState(alLlegar)
    var apoyado by remember { mutableStateOf(false) }
    var suelta by remember { mutableStateOf(false) }
    LaunchedEffect(n) { if (!apoyado && corrida.targetValue != n.toFloat()) corrida.animateTo(n.toFloat(), MovimientoCine.Vertical) }
    remember(vertical) {
        var desde = 0f
        var inercia: Job? = null
        fun mover(x: Float) { alcance.launch(start = CoroutineStart.UNDISPATCHED) { corrida.snapTo(x) } }
        vertical.alTocar = { (inercia?.isActive == true).also { if (it) { apoyado = true; desde = corrida.value; mover(corrida.value) } } }
        vertical.alEmpezar = { apoyado = true; suelta = true; desde = corrida.value; mover(desde) }
        vertical.alMover = { px -> val d = -px / pasoPx; mover(corrida.value + if (corrida.value + d in 0f..fin.toFloat()) d else d * 0.3f) }
        vertical.alSoltar = { vPx ->
            val v = -vPx / pasoPx
            // los lugares van de uno en uno: 0, 1, 2…
            val k = dondeQueda(FloatArray(fin + 2) { it.toFloat() }, corrida.value, v, desde, empujon = 0.8f)
            apoyado = false
            inercia = alcance.launch(start = CoroutineStart.UNDISPATCHED) { try { corrida.animateTo(k.toFloat(), MovimientoCine.Soltar, initialVelocity = v) } finally { if (!apoyado) suelta = false } }
            llegar(k)
        }
        vertical
    }
    val pasada by remember { derivedStateOf { corrida.value.roundToInt() } }
    return if (suelta) pasada.coerceIn(0, ultima.coerceAtLeast(0)) else n
}

/** El dedo sobre algo que no se desplaza punto por punto: [alPaso] cada [paso] que recorre (a la izquierda es →, hacia arriba es ↓). */
@Composable
internal fun Modifier.pasosConDedo(paso: Dp = 110.dp, alPaso: (com.aio.entrada.Boton) -> Unit): Modifier {
    val dar by rememberUpdatedState(alPaso)
    val densidad by rememberUpdatedState(LocalDensity.current.density)
    fun de(o: Orientation, atras: com.aio.entrada.Boton, adelante: com.aio.entrada.Boton) = Arrastre(o, conRaton = false).apply {
        var van = 0f
        alEmpezar = { van = 0f }
        alMover = { px ->
            van += px / densidad
            while (kotlin.math.abs(van) >= paso.value) { dar(if (van > 0) atras else adelante); van -= kotlin.math.sign(van) * paso.value }
        }
    }
    val lados = remember(paso) { de(Orientation.Horizontal, com.aio.entrada.Boton.Izquierda, com.aio.entrada.Boton.Derecha) }
    val alto = remember(paso) { de(Orientation.Vertical, com.aio.entrada.Boton.Arriba, com.aio.entrada.Boton.Abajo) }
    return this.arrastrable(lados).arrastrable(alto)
}

/** El título de una fila (30 puntos en negritas) y, a su lado, de qué complemento viene. */
@Composable
internal fun TituloFila(titulo: String, modifier: Modifier = Modifier, complemento: String = "") {
    Row(modifier.height(36.tv), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.tv)) {
        Texto(titulo, letra(30, FontWeight.Bold), sinCorte = true)
        if (complemento.isNotBlank()) Box(
            Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.18f))
                .drawBehind { drawRoundRect(Color.White.copy(alpha = 0.35f), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.dp.toPx())) }
                .padding(horizontal = 10.tv, vertical = 4.tv),
        ) { Texto(complemento, letra(16, FontWeight.SemiBold), sinCorte = true) }
    }
}

/**
 * Una tira horizontal de tarjetas de [alto] y de los [anchos] dados, con lo de [indice] pegado a [margen]. [abierta]: la
 * tarjeta que se abre a [anchoAbierta] (−1: ninguna) y empuja a las que siguen. El ratón: un clic enfoca una tarjeta y otro
 * en la enfocada la abre; con el puntero encima salen las flechas de los lados.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun TiraCine(
    anchos: List<Dp>,
    indice: Int,
    alto: Dp,
    modifier: Modifier = Modifier,
    separacion: Dp = MedidasCine.Separacion,
    margen: Dp = MargenCine,
    aire: Dp = MedidasCine.AireFila,
    abierta: Int = -1,
    anchoAbierta: Dp = MedidasCine.AnchoFondo,
    alTocar: (Int) -> Unit = {},
    /** Las flechas del ratón: mueven el enfoque [Int] lugares. */
    alPasar: ((Int) -> Unit)? = null,
    /** El dedo dejó la fila en este elemento (sin esto, no se arrastra). */
    alArrastrar: ((Int) -> Unit)? = null,
    clave: (Int) -> Any = { it },
    /** Lo que se ve de ancho: la fila no se corre más de lo que hace falta para llegar a su final (null: lo enfocado siempre va en el margen). */
    anchoVisto: Dp? = null,
    elemento: @Composable (i: Int, progreso: State<Float>) -> Unit,
) {
    SideEffect { MedidorCine.filas++ }
    val densidad = LocalDensity.current.density
    val densidadAhora by rememberUpdatedState(densidad)
    val anchoPantalla = LocalAnchoCine.current
    // dónde empieza cada tarjeta con la fila en reposo
    val inicio = remember(anchos, separacion) {
        FloatArray(anchos.size + 1).also { a -> anchos.forEachIndexed { i, w -> a[i + 1] = a[i] + w.value + separacion.value } }
    }
    // hasta dónde se corre para enseñar cada una
    val metas = remember(inicio, anchoVisto) {
        if (anchoVisto == null) inicio else (inicio.last() - separacion.value - anchoVisto.value).coerceAtLeast(0f).let { tope -> FloatArray(inicio.size) { inicio[it].coerceAtMost(tope) } }
    }
    val i = indice.coerceIn(0, max(0, anchos.lastIndex))
    val corrida = remember { Animatable(metas[i]) }
    // el dedo (o su inercia) la está moviendo: no regresa a la enfocada hasta que termine
    var suelta by remember { mutableStateOf(false) }
    var apoyado by remember { mutableStateOf(false) }
    LaunchedEffect(i, metas) { if (!apoyado && corrida.targetValue != metas[i]) corrida.animateTo(metas[i], MovimientoCine.Fila) }
    val alcance = rememberCoroutineScope()
    val inicioAhora by rememberUpdatedState(metas)
    val indiceAhora by rememberUpdatedState(i)
    val dejar by rememberUpdatedState(alArrastrar)
    val arrastre = remember {
        Arrastre(Orientation.Horizontal).apply {
            var desde = 0f
            var pulsoPropio: Job? = null
            fun mover(x: Float) { alcance.launch(start = CoroutineStart.UNDISPATCHED) { corrida.snapTo(x) } }
            this.alTocar = { (pulsoPropio?.isActive == true).also { if (it) { apoyado = true; desde = corrida.value; mover(corrida.value) } } }
            alEmpezar = { apoyado = true; suelta = true; mover(corrida.value); desde = corrida.value }
            alMover = { px ->
                val fin = inicioAhora[(inicioAhora.size - 2).coerceAtLeast(0)]
                val d = -px / densidadAhora
                // pasando la orilla cuesta más
                mover(corrida.value + if (corrida.value + d in 0f..fin) d else d * 0.3f)
            }
            alSoltar = { vPx ->
                val puntos = inicioAhora
                val v = -vPx / densidadAhora
                val k = dondeQueda(puntos, corrida.value, v, desde)
                apoyado = false
                pulsoPropio = alcance.launch(start = CoroutineStart.UNDISPATCHED) {
                    try { corrida.animateTo(puntos[k], MovimientoCine.Soltar, initialVelocity = v) } finally { if (!apoyado) suelta = false }
                }
                if (puntos.size > 1) dejar?.invoke(k)
            }
        }
    }
    // la que se abre: al irse el enfoque se cierra mientras la fila se corre
    var cual by remember { mutableIntStateOf(-1) }
    val apertura = remember { Animatable(0f) }
    val progreso = apertura.asState()
    LaunchedEffect(abierta) {
        if (abierta >= 0) {
            if (cual != abierta) { apertura.snapTo(0f); cual = abierta }
            apertura.animateTo(1f, MovimientoCine.Abrir)
        } else if (cual >= 0) { apertura.animateTo(0f, MovimientoCine.Cerrar); cual = -1 }
    }
    val cerrada = remember { mutableStateOf(0f) }
    val porVista = ceil(anchoPantalla.value / ((anchos.minOfOrNull { it.value } ?: 100f) + separacion.value)).toInt() + 2
    // mientras se arrastra se componen las de donde va la fila (por pasos enteros), no las de alrededor de la enfocada
    val pasada by remember(inicio) { derivedStateOf { var k = 0; while (k + 1 < inicio.size - 1 && inicio[k + 1] <= corrida.value) k++; k } }
    val centro = if (suelta) pasada else i
    val desde = (centro - 3).coerceAtLeast(0)
    val hasta = (centro + porVista).coerceAtMost(anchos.lastIndex)
    val tocar by rememberUpdatedState(alTocar)
    var encima by remember { mutableStateOf(false) }
    Box(
        modifier.fillMaxWidth().height(alto + aire * 2)
            .let { if (alArrastrar != null) it.arrastrable(arrastre) else it }
            .onPointerEvent(PointerEventType.Enter) { encima = !Toque.reciente() }.onPointerEvent(PointerEventType.Exit) { encima = false },
    ) {
        Layout(
            content = {
                for (k in desde..hasta) key(clave(k), k) {
                    val clic = remember { Modifier.clickable(MutableInteractionSource(), null) {
                        // el primer clic enfoca y el segundo abre; con el dedo no hay enfoque que mostrar antes: un toque abre
                        if (Toque.reciente() && k != indiceAhora) tocar(k)
                        tocar(k)
                    } }
                    Box(clic, propagateMinConstraints = true) { elemento(k, if (k == cual) progreso else cerrada) }
                }
            },
            modifier = Modifier.fillMaxWidth().height(alto + aire * 2),
        ) { medibles, restr ->
            val altoPx = (alto.value * densidad).roundToInt()
            val extra = (anchoAbierta.value - (anchos.getOrNull(cual)?.value ?: 0f)).coerceAtLeast(0f)
            val colocadas = medibles.mapIndexed { n, m ->
                val k = desde + n
                val w = anchos[k].value + if (k == cual) extra * progreso.value.coerceIn(0f, 1f) else 0f
                m.measure(Constraints.fixed((w * densidad).roundToInt(), altoPx))
            }
            layout(restr.maxWidth, restr.maxHeight) {
                val x0 = corrida.value
                val y = (aire.value * densidad).roundToInt()
                colocadas.forEachIndexed { n, p ->
                    val k = desde + n
                    val x = margen.value + inicio[k] - x0 + if (cual in 0 until k) extra * progreso.value.coerceIn(0f, 1f) else 0f
                    val xp = (x * densidad).roundToInt()
                    if (xp < restr.maxWidth && xp + p.width > 0) p.place(xp, y, if (k == i) 1f else 0f)
                }
            }
        }
        if (encima && RatonDeVerdad.manda && alPasar != null) {
            if (i > 0) FlechaTira(Modifier.align(Alignment.CenterStart).padding(start = 20.tv), izquierda = true) { alPasar(-1) }
            if (i < anchos.lastIndex) FlechaTira(Modifier.align(Alignment.CenterEnd).padding(end = 20.tv), izquierda = false) { alPasar(1) }
        }
    }
}

/** La flecha redonda de los lados de una tira (solo con el ratón encima). */
@Composable
private fun FlechaTira(modifier: Modifier, izquierda: Boolean, alTocar: () -> Unit) {
    Box(
        modifier.size(56.tv).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
            .clickable(remember { MutableInteractionSource() }, null, onClick = alTocar),
        contentAlignment = Alignment.Center,
    ) { AioIcono(if (izquierda) AioIconos.FlechaIzquierda else AioIconos.FlechaDerecha, Color.White, 26.tv) }
}

/**
 * El marco de una tarjeta de Cine: recorta a [radio], borde de luz de 1 y, enfocada, el contorno blanco de 4 puntos y su
 * sombra. Con [escala], la enfocada crece (en las rejillas y las filas de la ficha: 1.06; en el Inicio no crece).
 */
@Composable
internal fun Modifier.marcoCine(enfocada: Boolean, radio: Dp = MedidasCine.Radio, escala: Float = 1f, sombra: Boolean = true, forma: Shape? = null, borde: Boolean = true): Modifier {
    val foco by animateFloatAsState(if (enfocada) 1f else 0f, MovimientoCine.foco(), label = "foco")
    return this
        .graphicsLayer {
            val e = 1f + (escala - 1f) * foco
            scaleX = e; scaleY = e
        }
        .drawWithContent {
            val r = if (forma === CircleShape) size.minDimension / 2 else radio.toPx()
            if (sombra && foco > 0f) sombraSuave(r, foco)
            drawContent()
            if (borde) drawRoundRect(Color.White.copy(alpha = 0.16f), Offset(0.5f, 0.5f), Size(size.width - 1f, size.height - 1f), CornerRadius(r), style = Stroke(1.dp.toPx()))
            if (foco > 0f) {
                val g = MedidasCine.Contorno.toPx()
                drawRoundRect(Color.White.copy(alpha = foco), Offset.Zero, size, CornerRadius(r), style = Stroke(g))
            }
        }
        .clip(forma ?: androidx.compose.foundation.shape.RoundedCornerShape(radio))
}

/** Sombra de la enfocada: anillos cada vez más tenues (sin desenfocar nada en cada cuadro). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.sombraSuave(r: Float, a: Float) {
    val paso = 3.dp.toPx()
    for (n in 5 downTo 1) {
        val d = n * paso
        drawRoundRect(Color.Black.copy(alpha = 0.10f * a), Offset(-d, -d + paso), Size(size.width + 2 * d, size.height + 2 * d), CornerRadius(r + d))
    }
}

/** Hacia dónde rueda la rueda del ratón: abajo o arriba (o, con Mayúsculas o una rueda de lado, a los lados). */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Modifier.ruedaCine(alRodar: (com.aio.entrada.Boton) -> Unit): Modifier {
    val rodar by rememberUpdatedState(alRodar)
    var ultimo by remember { mutableStateOf(0L) }
    // lo que ninguna lista de adentro arrastra: el enfoque avanza uno cada tantos puntos que recorre el dedo
    return this.pasosConDedo { rodar(it) }.onPointerEvent(PointerEventType.Scroll) { ev ->
        // el dedo no es la rueda (en Windows su arrastre también llega así)
        if (Toque.reciente(150)) return@onPointerEvent
        val d = ev.changes.firstOrNull()?.scrollDelta ?: return@onPointerEvent
        val ahora = relojCineMs()
        if (ahora - ultimo < 120L) return@onPointerEvent
        val b = when {
            kotlin.math.abs(d.x) > kotlin.math.abs(d.y) -> if (d.x > 0) com.aio.entrada.Boton.Derecha else com.aio.entrada.Boton.Izquierda
            d.y > 0 -> com.aio.entrada.Boton.Abajo
            d.y < 0 -> com.aio.entrada.Boton.Arriba
            else -> return@onPointerEvent
        }
        ultimo = ahora
        rodar(b)
    }
}

/** El ratón al entrar en un control (los que no se mueven: botones, pestañas, rejillas). */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Modifier.alPasarRaton(alEntrar: () -> Unit): Modifier {
    val entrar by rememberUpdatedState(alEntrar)
    // con el control, lo que se mueve es la pantalla y no el ratón: «entrar» en lo que pasa por debajo de un puntero quieto no
    // cuenta. En cuanto el ratón se mueve de verdad, toma lo que tenga debajo aunque ya estuviera ahí
    val visto = remember { intArrayOf(-1) }
    fun revisar(entro: Boolean) {
        if (Toque.reciente() || !RatonDeVerdad.manda || (!entro && visto[0] == RatonDeVerdad.vuelta)) return
        visto[0] = RatonDeVerdad.vuelta
        entrar()
    }
    return this.onPointerEvent(PointerEventType.Enter) { revisar(true) }.onPointerEvent(PointerEventType.Move) { revisar(false) }
}

/** Un control que se enfoca al pasar el ratón y se elige con un clic. */
@Composable
internal fun Modifier.controlRaton(foco: EnfoqueFilas, fila: String, i: Int, alElegir: () -> Unit): Modifier {
    val elegir by rememberUpdatedState(alElegir)
    return this.alPasarRaton { if (!foco.esta(fila, i)) { foco.enfocar(fila, i, raton = true); SonidosNavegacion.mover() } }
        .clickable(remember { MutableInteractionSource() }, null) { foco.enfocar(fila, i, raton = true); SonidosNavegacion.elegir(); elegir() }
}

/**
 * Una rejilla de [columnas] que solo compone las filas que se ven (y dos más), con la fila enfocada siempre a la vista. Va en
 * un lugar de alto fijo y lo recorta.
 */
@Composable
internal fun RejillaCine(
    cantidad: Int,
    columnas: Int,
    indice: Int,
    enfocada: Boolean,
    anchoTarjeta: Dp,
    altoTarjeta: Dp,
    modifier: Modifier = Modifier,
    margen: Dp = MargenRejilla,
    separacion: Dp = MedidasCine.Separacion,
    aireArriba: Dp = 18.dp,
    aireAbajo: Dp = 60.dp,
    seguir: Boolean = true,
    /** Se empezó a mover con el dedo. */
    alArrastrar: () -> Unit = {},
    clave: (Int) -> Any = { it },
    /** Se ve el final (para pedir más). */
    alFinal: () -> Unit = {},
    elemento: @Composable (Int) -> Unit,
) {
    val densidad = LocalDensity.current.density
    var altoVista by remember { mutableStateOf(0f) }
    val paso = altoTarjeta.value + separacion.value
    val filas = (cantidad + columnas - 1) / columnas
    val fila = indice / columnas
    val largo = aireArriba.value + filas * paso - separacion.value + aireAbajo.value
    val tope = (largo - altoVista).coerceAtLeast(0f)
    // la fila enfocada queda hacia el centro (la primera, arriba del todo)
    val destino = if (fila == 0 || !enfocada && indice == 0) 0f else (aireArriba.value + fila * paso - (altoVista - altoTarjeta.value) / 2f).coerceIn(0f, tope)
    val corrida = remember { Animatable(destino) }
    LaunchedEffect(destino, seguir, altoVista) {
        if (altoVista <= 0f || (!seguir && corrida.targetValue <= tope)) return@LaunchedEffect
        corrida.animateTo(destino, MovimientoCine.Vertical)
    }
    val libre = rememberDesplazamiento(corrida, { tope }, alArrastrar)
    val vistas = ceil((if (altoVista > 0f) altoVista else 700f) / paso).toInt()
    // alrededor de la fila que se ve (la de la animación, por pasos enteros)
    val primera by remember(paso) { androidx.compose.runtime.derivedStateOf { ((corrida.value - aireArriba.value) / paso).toInt() } }
    val desde = (primera - 1).coerceAtLeast(0) * columnas
    val hasta = ((primera + vistas + 2) * columnas - 1).coerceAtMost(cantidad - 1)
    val final by rememberUpdatedState(alFinal)
    LaunchedEffect(hasta, cantidad) { if (cantidad > 0 && hasta >= cantidad - columnas) final() }
    Layout(
        content = { for (k in desde..hasta) key(clave(k), k) { Box(propagateMinConstraints = true) { elemento(k) } } },
        modifier = modifier.fillMaxWidth().clipToBounds().arrastrable(libre),
    ) { medibles, restr ->
        val w = (anchoTarjeta.value * densidad).roundToInt()
        val h = (altoTarjeta.value * densidad).roundToInt()
        val colocadas = medibles.map { it.measure(Constraints.fixed(w, h)) }
        val v = restr.maxHeight / densidad
        if (v != altoVista) altoVista = v
        layout(restr.maxWidth, restr.maxHeight) {
            val y0 = corrida.value
            // la fila de tarjetas va centrada a lo ancho
            val anchoTotal = columnas * anchoTarjeta.value + (columnas - 1) * separacion.value
            val x0 = if (margen == MargenRejilla) (restr.maxWidth / densidad - anchoTotal) / 2f else margen.value
            colocadas.forEachIndexed { n, p ->
                val k = desde + n
                val x = x0 + (k % columnas) * (anchoTarjeta.value + separacion.value)
                val y = aireArriba.value + (k / columnas) * paso - y0
                p.place((x * densidad).roundToInt(), (y * densidad).roundToInt(), if (k == indice && enfocada) 1f else 0f)
            }
        }
    }
}

/** Cuántas columnas de pósteres caben con los márgenes de la rejilla (7 en 16:9 y 16:10). */
internal fun columnasQueCaben(ancho: Dp): Int =
    (((ancho.value - MargenRejilla.value * 2 + MedidasCine.Separacion.value) + 1f) / (MedidasCine.AnchoPoster.value + MedidasCine.Separacion.value)).toInt().coerceAtLeast(2)
