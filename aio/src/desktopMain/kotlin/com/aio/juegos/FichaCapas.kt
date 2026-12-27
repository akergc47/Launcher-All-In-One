package com.aio.juegos

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.aio.entrada.verticalConDedo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.app.LocalFocoRaiz
import com.aio.cine.tv
import com.aio.cine.tvsp
import com.aio.configuracion.ColoresAjustes
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.musica.clicDerecho
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.EaseCss
import com.aio.ui.EaseInOutCss
import com.aio.ui.FilaCss
import com.aio.ui.ImagenAjustada
import com.aio.ui.ImagenPortada
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.LocalAioTema
import com.aio.ui.PortadaBase
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.clavesCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.medida
import com.aio.ui.rellenar
import com.aio.ui.sombras
import com.aio.ui.sombraHorneada
import com.aio.ui.tapaElRaton
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Lo que se abre encima de la página de un juego: «Cambiar imagen» (diseño Y), la banda sonora (X), el aviso de la carpeta, la
 * animación de inicio y, desde Opciones, Editar datos, Partidas guardadas y Similares (con el estilo de los paneles de
 * Configuración). Sin vidrio ni desenfoques.
 */

@Composable
internal fun Modifier.clicFicha(alTocar: () -> Unit): Modifier {
    val accion by rememberUpdatedState(alTocar)
    return this.clickable(remember { MutableInteractionSource() }, null) { accion() }
}

@Composable
internal fun PanelesFicha(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha, trailers: TrailersDeJuegos?, cerrar: () -> Unit) {
    when (estado.panel) {
        PanelFicha.Editar -> PanelLiso("Editar datos", d.nombre, 760.dp, cerrar) { PanelEditar(d, acciones, cerrar) }
        PanelFicha.Partidas -> PanelLiso("Partidas guardadas", d.nombre, 760.dp, cerrar) { PanelPartidas(d) }
        PanelFicha.Similares -> PanelLiso(
            "Juegos similares", listOf("Parecidos a ${d.nombre}", d.temaSimilares).filter { it.isNotBlank() }.joinToString(" · "), 1240.dp, cerrar, llenar = true,
        ) { PanelSimilares(d, estado, acciones, trailers) }
        PanelFicha.Portadas, PanelFicha.Ninguno -> {}
    }
}

/** El panel: título, de qué es y su contenido. Un clic afuera o en la ✕ lo cierran (con el control, B). [llenar]: usa todo el alto. */
@Composable
private fun PanelLiso(nombre: String, debajo: String, ancho: Dp, cerrar: () -> Unit, llenar: Boolean = false, contenido: @Composable () -> Unit) {
    com.aio.entrada.VentanaAbierta()
    val soltar = LocalFocoRaiz.current
    val forma = RoundedCornerShape(21.dp)
    val entrada = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrada.animateTo(1f, tween(180)) }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = entrada.value }.background(AioColores.Fondo.copy(alpha = 0.82f)).clicFicha { runCatching { soltar?.requestFocus() }; cerrar() }.padding(top = 24.dp, bottom = AltoBarraPagina),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.medida("caja", "panel").width(ancho).let { if (llenar) it.fillMaxHeight() else it }.clip(forma).background(ColoresAjustes.Panel)
                .border(1.dp, Color(0xFF232A3C), forma).clicFicha {}.padding(26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Texto(nombre, titulo(24.sp), lineas = 1)
                    Texto(debajo, texto(13.sp, color = ColoresAjustes.Detalle), lineas = 1)
                }
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).clicFicha(cerrar), contentAlignment = Alignment.Center) { AioIcono(AioIconos.Cerrar, ColoresAjustes.Detalle, 18.dp) }
            }
            contenido()
        }
    }
}

/** Al abrir (y cuando llega lo que se esperaba, [cuando]) el enfoque va a lo primero que cumpla [cuales], si no hay nada enfocado. */
@Composable
internal fun EnfocarAlAbrir(cuando: Any?, listo: Boolean = true, cuales: (Any) -> Boolean = { true }) {
    val mapa = LocalMapaEnfoque.current ?: return
    LaunchedEffect(cuando, listo) {
        if (!listo) return@LaunchedEffect
        repeat(3) { withFrameNanos { } }
        if (mapa.enfocado == null) mapa.enfocarPrimero(cuales) || mapa.enfocarPrimero()
    }
}

/** Un botón de panel: enfocado, lleno de blanco; [principal]: con el color principal. */
@Composable
private fun BotonPanel(clave: String, nombre: String, icono: ImageVector? = null, principal: Boolean = false, chico: Boolean = false, alElegir: () -> Unit) {
    val si = enfocada(clave)
    val fondo = when { si -> Color.White; principal -> LocalAioTema.current.acento; else -> Color(0xFF242A3B) }
    val tinta = if (si) AioColores.FondoOscuro else AioColores.Texto
    Row(
        Modifier.medida("caja", "btn").height(if (chico) 38.dp else 44.dp).accionFicha(clave, 12.dp, alElegir = alElegir).clip(RoundedCornerShape(12.dp)).background(fondo)
            .padding(horizontal = if (chico) 13.dp else 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) AioIcono(icono, tinta, 16.dp)
        Texto(nombre, texto(if (chico) 13.sp else 14.5.sp, FontWeight.SemiBold, tinta), sinCorte = true)
    }
}

/** Un mensaje claro en lugar de un hueco: qué pasa y, si se puede, qué hacer. */
@Composable
private fun MensajePanel(icono: ImageVector, nombre: String, detalle: String, modifier: Modifier = Modifier, boton: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(vertical = 26.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AioIcono(icono, ColoresAjustes.Tenue, 34.dp)
        Texto(nombre, titulo(19.sp), lineas = 2)
        if (detalle.isNotEmpty()) Texto(detalle, texto(14.sp, color = ColoresAjustes.Detalle, interlineado = 20.sp).copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center), Modifier.width(520.dp))
        boton?.invoke()
    }
}

// ───────────── Editar datos

@Composable
private fun PanelEditar(d: FichaDatos, acciones: AccionesFicha, cerrar: () -> Unit) {
    var x by remember(d.editables) { mutableStateOf(d.editables) }
    val raiz = LocalFocoRaiz.current
    fun soltar() { runCatching { raiz?.requestFocus() } }
    EnfocarAlAbrir(Unit)
    val campos: List<Triple<String, String, (String) -> Unit>> = listOf(
        Triple("Nombre", x.nombre) { v -> x = x.copy(nombre = v) }, Triple("Saga", x.saga) { v -> x = x.copy(saga = v) },
        Triple("Género", x.genero) { v -> x = x.copy(genero = v) }, Triple("Lanzamiento", x.lanzamiento) { v -> x = x.copy(lanzamiento = v) },
        Triple("Ejecutable", x.ejecutable) { v -> x = x.copy(ejecutable = v) }, Triple("Argumentos", x.argumentos) { v -> x = x.copy(argumentos = v) },
    )
    campos.chunked(2).forEach { par ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            par.forEach { (nombre, valor, cambiar) -> Campo(nombre, valor, cambiar, ::soltar, Modifier.weight(1f)) }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
        BotonPanel("cancelarDatos", "Cancelar") { soltar(); cerrar() }
        BotonPanel("guardarDatos", "Guardar", AioIconos.Palomita, principal = true) { soltar(); acciones.alGuardarDatos(x); cerrar() }
    }
}

/** Un dato que se edita: se llega con la cruceta y A empieza a escribir. */
@Composable
private fun Campo(etiqueta: String, valor: String, alCambiar: (String) -> Unit, soltar: () -> Unit, modifier: Modifier) {
    val clave = "campo:$etiqueta"
    val si = enfocada(clave)
    val pedir = remember { FocusRequester() }
    val forma = RoundedCornerShape(12.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Texto(etiqueta, texto(13.sp, color = ColoresAjustes.Detalle), sinCorte = true)
        Row(
            Modifier.fillMaxWidth().height(48.dp).accionFicha(clave, 12.dp) { runCatching { pedir.requestFocus() } }.clip(forma)
                .background(if (si) ColoresAjustes.foco else AioColores.Fondo).border(1.5.dp, if (si) ColoresAjustes.acento else ColoresAjustes.Apagado, forma).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { CampoTexto(valor, valor.ifEmpty { "—" }, texto(15.sp), alCambiar, Modifier.weight(1f), pedir = pedir, alEnter = soltar) }
    }
}

// ───────────── Cambiar imagen (diseño Y)

/** Las opciones van en dos filas de cinco. */
internal const val ColumnasArte = 5

/** El tamaño en que se ve cada opción de «Cambiar imagen». */
private fun tamanoOpcion(t: TipoImagen): Pair<Dp, Dp> = if (t == TipoImagen.Portada) 206.tv to 309.tv else 328.tv to 185.tv

internal fun pluralDe(t: TipoImagen) = when (t) { TipoImagen.Portada -> "portadas"; TipoImagen.Fondo -> "fondos"; TipoImagen.Logo -> "logos" }

/** «Cambiar imagen»: portada, fondo o logo (LB y RB), 10 opciones a la vez y «Buscar otras 10» (X). La elegida se guarda en el juego. */
@Composable
internal fun CambiarImagen(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha, cambiarTipo: (TipoImagen) -> Unit) {
    val t = estado.tipoArte
    val v = d.arte[t] ?: VistaArte()
    // con qué nombre se busca: el del juego o el que escribas aquí (el juego no cambia de nombre)
    var escrito by remember(d.nombre) { mutableStateOf(d.nombre) }
    var buscadoAntes by remember(d.nombre) { mutableStateOf(false) }
    val raiz = LocalFocoRaiz.current
    com.aio.entrada.VentanaAbierta()
    val pedir = remember { FocusRequester() }
    fun buscar() { runCatching { raiz?.requestFocus() }; acciones.alBuscarImagen(t, escrito) }
    LaunchedEffect(estado.pedirTextoArte) { if (estado.pedirTextoArte > 0) runCatching { pedir.requestFocus() } }
    // al dejar de escribir se busca solo
    LaunchedEffect(escrito) { if (escrito != d.nombre || buscadoAntes) { buscadoAntes = true; kotlinx.coroutines.delay(EdicionAgregar.EsperaNombreMs); acciones.alBuscarImagen(t, escrito) } }
    Box(Modifier.fillMaxSize().background(Color(0xFF08090E).copy(alpha = 0.86f)).tapaElRaton()) {
        val siTexto = enfocada("textoArte")
        val formaTexto = RoundedCornerShape(14.tv)
        Row(
            Modifier.align(Alignment.TopEnd).padding(end = 84.tv, top = 56.tv).width(560.tv).height(60.tv).accion("textoArte", 14.tv, 4.tv) { runCatching { pedir.requestFocus() } }.clip(formaTexto)
                .background(if (siTexto) FocoLila else Color.White.copy(alpha = 0.10f)).padding(horizontal = 20.tv),
            horizontalArrangement = Arrangement.spacedBy(12.tv), verticalAlignment = Alignment.CenterVertically,
        ) {
            AioIcono(AioIconos.Buscar, TextoTenue, 24.tv)
            CampoTexto(escrito, escrito.ifEmpty { "Buscar con otro nombre" }, texto(20.tvsp, color = if (escrito.isEmpty()) TextoTenue else Color.White), { escrito = it }, Modifier.weight(1f), pedir = pedir, alEnter = ::buscar, etiquetaListo = "Buscar")
        }
        Row(Modifier.padding(start = 84.tv, top = 56.tv), horizontalArrangement = Arrangement.spacedBy(24.tv), verticalAlignment = Alignment.CenterVertically) {
            Texto("Cambiar imagen", titulo(44.tvsp), sinCorte = true)
            Row(horizontalArrangement = Arrangement.spacedBy(10.tv)) {
                TipoImagen.entries.forEach { x -> PastillaCategoria(x.titulo, elegida = x == t, enfocada = false, Modifier.medida("caja", "tipo").clicFicha { cambiarTipo(x) }) }
            }
        }
        val (ancho, alto) = tamanoOpcion(t)
        val arriba = if (t == TipoImagen.Portada) 146.tv else 200.tv
        if (v.opciones.isEmpty() && !v.buscando) MensajeArte("No hay imágenes para elegir", v.mensaje ?: "Busca otras ${SelectorArte.Cuantas} para intentarlo de nuevo.")
        else {
            RejillaArte(v, t, ancho, alto, 28.tv, 16.tv, Modifier.padding(start = 84.tv, top = arriba)) { acciones.alElegirImagen(t, it) }
            // las portadas dejan lugar a la derecha: la enfocada, en grande (la misma imagen chica, sin bajar otra)
            if (t == TipoImagen.Portada) v.opciones.firstOrNull { enfocada("arte:${it.id}") }?.let { o ->
                Column(Modifier.align(Alignment.TopEnd).padding(end = 84.tv, top = arriba).width(440.tv)) {
                    Box(Modifier.size(440.tv, 660.tv).clip(RoundedCornerShape(18.tv)).arteDeColor(o.color)) {
                        o.miniatura?.let { m -> ImagenPortadaEscalada(m, 440.tv, 660.tv, Modifier.fillMaxSize()) }
                    }
                    Texto("${o.fuente} · ${o.detalle}", texto(18.tvsp, color = TextoTenue), Modifier.padding(top = 14.tv), lineas = 1)
                }
            }
        }
        // debajo de las opciones
        Row(
            Modifier.padding(start = 84.tv, top = arriba + (alto + PieOpcion) * 2 + 16.tv + 18.tv).height(60.tv),
            horizontalArrangement = Arrangement.spacedBy(16.tv), verticalAlignment = Alignment.CenterVertically,
        ) {
            BotonGrande("Buscar otras ${SelectorArte.Cuantas}", TonoBoton.Vidrio, false, Modifier.accion("otras", 30.tv, 4.tv) { acciones.alOtrasImagenes(t) }, glifo = "X", relleno = 30, puntos = 20, apagado = v.buscando)
            BotonGrande("Usar una imagen mía", TonoBoton.Vidrio, false, Modifier.accion("subirArte", 30.tv, 4.tv) { acciones.alSubirImagen(t) }, relleno = 30, puntos = 20)
            if (v.faltaClave) BotonGrande("Poner mi clave de SteamGridDB", TonoBoton.Vidrio, false, Modifier.accion("ponerClave", 30.tv, 4.tv, alElegir = acciones.alPonerClave), relleno = 30, puntos = 20)
            val aviso = estado.avisoArte ?: if (v.buscando) "Buscando ${pluralDe(t)}…" else v.mensaje
            if (aviso != null && (estado.avisoArte != null || v.opciones.isNotEmpty() || v.buscando)) Texto(aviso, texto(18.tvsp, color = TextoTenue), Modifier.padding(start = 12.tv).widthIn(max = if (v.faltaClave) 420.tv else 700.tv), lineas = 2)
        }
    }
    LaunchedEffect(estado.avisoArte) { if (estado.avisoArte != null) { kotlinx.coroutines.delay(5_000); estado.avisoArte = null } }
    // el enfoque empieza en la que está puesta (y no se mueve al llegar las demás)
    val actual = v.opciones.firstOrNull { it.enUso } ?: v.opciones.firstOrNull()
    EnfocarAlAbrir(Triple(t, v.buscando, actual?.id), listo = v.opciones.isNotEmpty() || !v.buscando) { it == "arte:${actual?.id}" }
}

@Composable
private fun MensajeArte(nombre: String, detalle: String) {
    Column(Modifier.padding(start = 84.tv, top = 230.tv).width(900.tv), verticalArrangement = Arrangement.spacedBy(10.tv)) {
        Texto(nombre, titulo(30.tvsp), lineas = 2)
        Texto(detalle, texto(20.tvsp, color = TextoTenue, interlineado = 30.tvsp))
    }
}

/** Lo que ocupa el nombre de debajo de cada opción. */
internal val PieOpcion = 34.tv

/**
 * Las opciones de [v] en dos filas de cinco (la misma en «Cambiar imagen» y en «Agregar juegos»). Mientras se busca, los lugares
 * que faltan son marcadores: cada imagen entra con un fundido en el suyo. [marca]: lo que dice la que está puesta.
 */
@Composable
internal fun RejillaArte(
    v: VistaArte, t: TipoImagen, ancho: Dp, alto: Dp, entre: Dp, entreFilas: Dp, modifier: Modifier = Modifier, marca: String = "Actual", alElegir: (String) -> Unit,
) {
    val lugares = if (v.buscando) SelectorArte.Cuantas else v.opciones.size
    Column(modifier, verticalArrangement = Arrangement.spacedBy(entreFilas)) {
        for (fila in 0 until (lugares + ColumnasArte - 1) / ColumnasArte) Row(horizontalArrangement = Arrangement.spacedBy(entre)) {
            for (i in fila * ColumnasArte until minOf(lugares, (fila + 1) * ColumnasArte)) {
                val o = v.opciones.getOrNull(i)
                if (o == null) Marcador(ancho, alto) else key(o.id) { OpcionDeArte(t, i, o, v.guardando == o.id, ancho, alto, marca) { alElegir(o.id) } }
            }
        }
    }
}

/** El lugar de una imagen que todavía no llega. */
@Composable
private fun Marcador(ancho: Dp, alto: Dp) {
    val brillo = rememberInfiniteTransition(label = "marcador").animateFloat(0.05f, 0.13f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "brillo")
    Box(Modifier.padding(bottom = PieOpcion).size(ancho, alto).clip(RoundedCornerShape(14.tv)).drawBehind { drawRect(Color.White.copy(alpha = brillo.value)) })
}

/** Una opción: «Opción 1» o «Actual · Opción 2»; enfocada, con el anillo lila de 4 a 5 del borde. */
@Composable
private fun OpcionDeArte(t: TipoImagen, i: Int, o: OpcionArte, guardando: Boolean, ancho: Dp, alto: Dp, marca: String, alElegir: () -> Unit) {
    val clave = "arte:${o.id}"
    val si = enfocada(clave)
    val forma = RoundedCornerShape(14.tv)
    val entrada = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrada.animateTo(1f, tween(220)) }
    Column(Modifier.width(ancho).height(alto + PieOpcion).graphicsLayer { alpha = entrada.value }.accionFicha(clave, 14.tv, alElegir = alElegir)) {
        Box(Modifier.anilloFoco(si, 14.tv, 5.tv, 4.tv, Lila).medida("caja", "opcionArte").size(ancho, alto).clip(forma).arteDeColor(if (t == TipoImagen.Logo) Color(0xFF232838) else o.color)) {
            if (o.miniatura != null) {
                if (t == TipoImagen.Logo) ImagenAjustada(o.miniatura, Modifier.fillMaxSize().padding(20.tv), Alignment.Center)
                else ImagenPortadaEscalada(o.miniatura, ancho, alto, Modifier.fillMaxSize())
            }
            if (guardando) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) { Texto("Guardando…", texto(18.tvsp, FontWeight.Bold), sinCorte = true) }
            if (o.enUso) Box(Modifier.align(Alignment.TopEnd).padding(8.tv).size(30.tv).clip(CircleShape).background(Color(0xFF1AAE57)), contentAlignment = Alignment.Center) { AioIcono(AioIconos.Palomita, Color.White, 18.tv) }
        }
        val destaca = o.enUso || si
        Texto(
            (if (o.enUso) "$marca · " else "") + "Opción ${i + 1}" + if (o.enUso) "" else " · ${o.fuente}",
            texto(16.tvsp, if (destaca) FontWeight.SemiBold else FontWeight.Medium, if (destaca) Color.White else Color(0xFFC9D0DD)), Modifier.padding(top = 9.tv), lineas = 1,
        )
    }
}

// ───────────── Partidas guardadas

@Composable
private fun PanelPartidas(d: FichaDatos) {
    EnfocarAlAbrir(Unit)
    if (d.partidas.isEmpty()) MensajePanel(AioIconos.Sincronizar, "Aún no hay respaldos de este juego", "")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        d.partidas.forEachIndexed { i, p ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                AioIcono(AioIconos.Carpeta, ColoresAjustes.Detalle, 20.dp)
                Column(Modifier.weight(1f)) {
                    Texto(p.titulo, texto(15.sp, FontWeight.SemiBold), lineas = 1)
                    Texto(p.detalle, texto(12.sp, color = ColoresAjustes.Tenue), lineas = 1)
                }
                BotonPanel("restaurar:$i", "Restaurar", chico = true) {}
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BotonPanel("respaldar", "Respaldar ahora", AioIconos.Sincronizar, principal = true) {}
        BotonPanel("carpetaPartidas", "Abrir carpeta de partidas", AioIconos.Carpeta) {}
    }
}

// ───────────── Similares

/**
 * Los 10 juegos parecidos de Descubrir, en lista: cada fila con su portada y qué tienen en común. A la derecha, los datos de la
 * enfocada y su mini tráiler, que empieza solo. A la abre en Descubrir (con el dedo o el mouse: un toque la enfoca y otro la abre).
 */
@Composable
private fun PanelSimilares(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha, trailers: TrailersDeJuegos?) {
    if (d.similares.isEmpty()) {
        MensajePanel(AioIconos.Capas, if (d.sinFuentes) "Todavía no hay juegos en Descubrir" else d.avisoSimilares ?: "Buscando juegos parecidos…", if (d.sinFuentes) d.avisoSimilares.orEmpty() else "") {
            if (d.sinFuentes) BotonPanel("agregarFuentes", "Agregar una fuente", AioIconos.Mas, principal = true) { acciones.alAgregarFuentes() }
        }
        EnfocarAlAbrir(d.sinFuentes)
        return
    }
    val mapa = LocalMapaEnfoque.current
    val enfocadoId = (mapa?.enfocado as? String)?.takeIf { it.startsWith("similar:") }?.removePrefix("similar:")
    SideEffect { if (enfocadoId != null) estado.similarActual = enfocadoId }
    val actual = d.similares.firstOrNull { it.id == (enfocadoId ?: estado.similarActual) } ?: d.similares.first()
    EnfocarAlAbrir(d.similares.map { it.id }) { it is String && it.startsWith("similar:") }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight().verticalConDedo(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            d.similares.forEach { s -> key(s.id) { FilaSimilar(s, s.id == enfocadoId, acciones) } }
        }
        Column(Modifier.width(400.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CajaTrailer(d.trailer?.takeIf { it.id == actual.id }, actual, trailers)
            Texto(actual.nombre, titulo(21.sp), lineas = 2)
            Texto(actual.detalle, texto(14.sp, color = ColoresAjustes.Ayuda), lineas = 2)
            Texto(actual.motivo, texto(14.sp, color = if (actual.parecido) AioColores.Texto else ColoresAjustes.Tenue), lineas = 2)
            if (actual.precio != null) Texto(actual.precio, texto(15.sp, FontWeight.Bold, AioColores.Verde), lineas = 1)
            val nota = d.avisoSimilares ?: "Los últimos de la lista no se parecen tanto: son lo más reciente de tus fuentes.".takeIf { d.similares.any { !it.parecido } }
            if (nota != null) Texto(nota, texto(12.5.sp, color = ColoresAjustes.Tenue, interlineado = 18.sp))
        }
    }
}

@Composable
private fun FilaSimilar(s: SimilarFicha, si: Boolean, acciones: AccionesFicha) {
    val forma = RoundedCornerShape(12.dp)
    val clave = "similar:${s.id}"
    val mapa = LocalMapaEnfoque.current
    Row(
        Modifier.medida("caja", "similar").fillMaxWidth().height(57.dp).accion(clave, 12.dp, anillo = false) { if (mapa == null || mapa.enfocado == clave) acciones.alAbrirEnDescubrir(s) else mapa.enfocado = clave }
            .clip(forma).background(if (si) ColoresAjustes.foco else Color.Transparent).let { if (si) it.border(1.5.dp, ColoresAjustes.acento, forma) else it }.padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(33.dp, 48.dp).clip(RoundedCornerShape(6.dp)).background(s.color)) { s.portada?.let { ImagenPortadaEscalada(it, 33.dp, 48.dp, Modifier.fillMaxSize()) } }
        Column(Modifier.weight(1f)) {
            Texto(s.nombre, texto(15.5.sp, FontWeight.SemiBold), lineas = 1)
            Texto(s.motivo, texto(12.sp, color = ColoresAjustes.Detalle), lineas = 1)
        }
        if (si) Texto("Abrir en Descubrir  ›", texto(13.sp, FontWeight.SemiBold, ColoresAjustes.Valor), sinCorte = true)
    }
}

/** Donde se ve el mini tráiler: el video o, mientras tanto (o si no hay), la portada. */
@Composable
private fun CajaTrailer(t: TrailerFicha?, actual: SimilarFicha, trailers: TrailersDeJuegos?) {
    Box(Modifier.medida("caja", "trailer").size(400.dp, 225.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
        actual.portada?.let { ImagenPortadaEscalada(it, 400.dp, 225.dp, Modifier.fillMaxSize().graphicsLayer { alpha = 0.3f }) }
        when (t?.fase) {
            FaseTrailer.Sonando -> {
                CuadroTrailerJuego(trailers, actual.id)
                if (trailers?.clave == actual.id) { EtiquetaSonido(trailers, Modifier.align(Alignment.TopStart).padding(9.dp)); BarraTrailer(trailers, Modifier.align(Alignment.BottomStart)) }
            }
            FaseTrailer.Buscando -> Texto("Abriendo el tráiler…", texto(14.sp, FontWeight.SemiBold), sinCorte = true)
            FaseTrailer.NoHay, FaseTrailer.Fallo -> Texto(t.mensaje, texto(14.sp, color = ColoresAjustes.Ayuda).copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center), Modifier.padding(24.dp))
            null -> {}
        }
    }
}

// ───────────── Banda sonora

/**
 * Banda sonora (diseño X): un panel que baja desde arriba y sube al cerrarlo («Transiciones entre páginas»). A la izquierda, el
 * álbum; a la derecha, sus canciones (A toca desde esa). Si no se encontró o no hay red, lo dice y ofrece buscarla otra vez. La
 * música sigue sonando al volver.
 */
@Composable
internal fun BandaSonoraFicha(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha) {
    val t = remember { Animatable(0f) }
    // mientras baja no cambia lo de adentro: componer todas las canciones a media animación la hacía brincar
    var quieta by remember { mutableStateOf(false) }
    LaunchedEffect(estado.musicaSaliendo) {
        // Completas (con rebote), Sencillas (sin rebote y más rápidas) o Ninguna
        if (!estado.musicaSaliendo) {
            // el panel se arma antes de moverse: si no, el tiempo que tarda en armarse se lo come la animación
            if (t.value == 0f) repeat(2) { withFrameNanos { } }
            // desde donde esté: abrirla otra vez mientras sube la regresa sin saltos
            when (estado.transicionesBanda) {
                Transiciones.Completas -> t.animateTo(1f, tween(600, easing = CubicBezierEasing(0.2f, 1.02f, 0.3f, 1f)))
                Transiciones.Sencillas -> t.animateTo(1f, tween(300, easing = LinearOutSlowInEasing))
                Transiciones.Ninguna -> t.snapTo(1f)
            }
            quieta = true
        } else {
            when (estado.transicionesBanda) {
                Transiciones.Completas -> t.animateTo(0f, tween(480, easing = CubicBezierEasing(0.5f, 0f, 0.75f, 0f)))
                Transiciones.Sencillas -> t.animateTo(0f, tween(220, easing = FastOutLinearInEasing))
                Transiciones.Ninguna -> t.snapTo(0f)
            }
            estado.musica = false
            estado.musicaSaliendo = false
        }
    }
    com.aio.entrada.VentanaAbierta()
    val viva = d.bandaSonora ?: BandaSonora(EstadoBanda.Buscando)
    val alAbrir = remember { viva }
    val b = if (quieta) viva else alAbrir
    val cerrar = { estado.musicaSaliendo = true }
    Box(Modifier.fillMaxSize().tapaElRaton()) {
        // la página se oscurece mientras baja; un clic en lo que queda a la vista lo cierra
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = t.value.coerceIn(0f, 1f) }.background(Color(0xFF08090E).copy(alpha = 0.8f)).clicFicha(cerrar))
        Box(
            Modifier.fillMaxWidth().height(880.tv).graphicsLayer { translationY = -(1f - t.value) * (size.height + 70.tv.toPx()) }
                .sombraHorneada(27f, 80f, Sombra(Color.Black.copy(alpha = 0.7f), y = 22.5f, desenfoque = 52.5f))
                // la curva de la entrada pasa un poco de largo: el fondo sigue hacia arriba para que no se vea un hueco
                .drawBehind { drawRect(PanelBanda, Offset(0f, -40.tv.toPx()), Size(size.width, 80.tv.toPx())) }
                .clip(RoundedCornerShape(bottomStart = 36.tv, bottomEnd = 36.tv)).background(PanelBanda).clicFicha {},
        ) {
            Row(Modifier.fillMaxSize().padding(start = 84.tv, end = 84.tv, top = 56.tv), horizontalArrangement = Arrangement.spacedBy(56.tv)) {
                Column(Modifier.width(420.tv)) {
                    Box(Modifier.medida("caja", "portadaBanda").size(420.tv).clip(RoundedCornerShape(24.tv)).arteDeColor(d.degradadoPortada.first().second)) {
                        b.portada?.let { ImagenPortadaEscalada(it, 420.tv, 420.tv, Modifier.fillMaxSize()) }
                    }
                    Texto(d.nombre, titulo(40.tvsp), Modifier.padding(top = 24.tv), lineas = 2)
                    val pistas = if (b.pistas.size == 1) "1 pista" else "${b.pistas.size} pistas"
                    // una lista que no es el álbum se dice con su nombre
                    if (b.estado == EstadoBanda.Lista) Texto("${if (b.esAlbum) "Banda sonora original" else b.titulo.ifBlank { "Canciones del juego" }} · $pistas", texto(22.tvsp, color = Color(0xFFC9D0DD)), Modifier.padding(top = 6.tv), lineas = 2)
                    Texto("Se reproduce con el reproductor de Música", texto(18.tvsp, color = TextoTenue), Modifier.padding(top = 6.tv), lineas = 2)
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Texto("Banda sonora", titulo(44.tvsp), Modifier.padding(bottom = 20.tv), sinCorte = true)
                    when (b.estado) {
                        EstadoBanda.Buscando -> MensajeBanda("Buscando la banda sonora…", "En YouTube Music.")
                        EstadoBanda.NoEncontrada -> MensajeBanda("No se encontró la banda sonora", "YouTube Music no tiene un álbum ni una lista con la música de ${d.nombre}.", acciones.alBuscarBanda)
                        EstadoBanda.SinRed -> MensajeBanda("No se pudo buscar", "No hubo respuesta de YouTube Music. Revisa tu internet y busca otra vez.", acciones.alBuscarBanda)
                        EstadoBanda.SinMusica -> MensajeBanda("Música no está disponible", "La banda sonora se toca con la sección Música, y esta compilación no la trae.")
                        EstadoBanda.Lista -> Column(Modifier.fillMaxWidth().weight(1f).padding(bottom = 60.tv).verticalConDedo(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.tv)) {
                            b.pistas.forEachIndexed { i, p -> FilaPista(i, p, b.suena == i, b.sonando, { estado.opcionesPista = i }) { acciones.alReproducirPista(i) } }
                        }
                    }
                }
            }
            // la flecha de abajo: con el mouse, también lo cierra
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.tv).size(80.tv, 44.tv).clicFicha(cerrar), contentAlignment = Alignment.Center) {
                Box(Modifier.size(48.tv, 28.tv).drawBehind {
                    val u = size.width / 48f
                    val trazo = androidx.compose.ui.graphics.Path().apply { moveTo(8 * u, 20 * u); lineTo(24 * u, 8 * u); lineTo(40 * u, 20 * u) }
                    drawPath(trazo, Color(0xFFC9D0DD), style = Stroke(4 * u, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                })
            }
        }
    }
    val primera = "pista:${b.suena ?: 0}"
    EnfocarAlAbrir(b.estado) { it == primera || it == "buscarBanda" }
}

private val PanelBanda = Color(0xFF0F1220)

@Composable
private fun MensajeBanda(nombre: String, detalle: String, buscar: (() -> Unit)? = null) {
    Column(Modifier.padding(top = 24.tv).width(900.tv), verticalArrangement = Arrangement.spacedBy(12.tv)) {
        Texto(nombre, titulo(30.tvsp), lineas = 2)
        Texto(detalle, texto(20.tvsp, color = TextoTenue, interlineado = 30.tvsp))
        if (buscar != null) BotonGrande("Buscar otra vez", TonoBoton.Vidrio, false, Modifier.padding(top = 12.tv).accion("buscarBanda", 30.tv, 4.tv, alElegir = buscar), relleno = 30, puntos = 20)
    }
}

@Composable
private fun FilaPista(i: Int, p: PistaBanda, puesta: Boolean, sonando: Boolean, alOpciones: () -> Unit, alElegir: () -> Unit) {
    val mapa = LocalMapaEnfoque.current
    val clave = "pista:$i"
    val si = enfocada(clave)
    Row(Modifier.medida("caja", "pista").filaLila(clave, 64, alElegir).clicDerecho { mapa?.enfocado = clave; alOpciones() }.padding(horizontal = 20.tv), horizontalArrangement = Arrangement.spacedBy(18.tv), verticalAlignment = Alignment.CenterVertically) {
        Texto("${i + 1}", texto(18.tvsp, color = TextoTenue), Modifier.width(28.tv), sinCorte = true)
        Texto(p.titulo, texto(21.tvsp, if (si || puesta) FontWeight.SemiBold else FontWeight.Medium), Modifier.weight(1f), lineas = 1)
        Texto((if (puesta) (if (sonando) "Reproduciendo · " else "En pausa · ") else "") + p.duracion, texto(18.tvsp, color = TextoTenue), sinCorte = true)
        // «Opciones»: con X en la enfocada; con el dedo o el mouse, en cualquiera
        Row(
            Modifier.medida("caja", "opcionesPista").height(40.tv).clip(RoundedCornerShape(20.tv)).background(Color.White.copy(alpha = if (si) 0.16f else 0.06f)).clicFicha { mapa?.enfocado = clave; alOpciones() }.padding(horizontal = 16.tv),
            horizontalArrangement = Arrangement.spacedBy(8.tv), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (si) { com.aio.shell.GlifoBoton("X"); Texto("Opciones", texto(17.tvsp, FontWeight.SemiBold), sinCorte = true) } else Texto("···", texto(17.tvsp, FontWeight.Bold, TextoTenue), sinCorte = true)
        }
    }
}

/** Las opciones de una canción de la banda sonora: a la derecha, encima del panel. */
@Composable
internal fun OpcionesDePista(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha) {
    // al cerrarse se queda la última mientras se desvanece
    var i by remember { mutableIntStateOf(estado.opcionesPista) }
    if (estado.opcionesPista >= 0) i = estado.opcionesPista
    val p = d.bandaSonora?.pistas?.getOrNull(i) ?: return
    val opciones = acciones.opcionesDePista(i)
    Box(Modifier.fillMaxSize().background(Color(0xFF08090E).copy(alpha = 0.6f)).clicFicha { estado.opcionesPista = -1 }) {
        Column(
            Modifier.medida("caja", "menuPista").align(Alignment.TopEnd).padding(top = 80.tv, end = 84.tv).width(560.tv).clip(RoundedCornerShape(24.tv)).background(Color(0xFF131723))
                .border(1.dp, Color(0xFF2E3650), RoundedCornerShape(24.tv)).clicFicha {}.padding(26.tv),
            verticalArrangement = Arrangement.spacedBy(8.tv),
        ) {
            Texto(p.titulo, titulo(26.tvsp), lineas = 2)
            Texto(listOf(d.nombre, p.duracion).filter { it.isNotBlank() }.joinToString(" · "), texto(17.tvsp, color = TextoTenue), Modifier.padding(bottom = 8.tv), lineas = 1)
            opciones.forEach { o ->
                val clave = "opcionPista:${o.clave}"
                Row(
                    Modifier.filaLila(clave, 58) { estado.opcionesPista = -1; acciones.alOpcionPista(i, o) }.padding(horizontal = 18.tv),
                    horizontalArrangement = Arrangement.spacedBy(16.tv), verticalAlignment = Alignment.CenterVertically,
                ) {
                    AioIcono(
                        when (o) {
                            OpcionPista.Siguiente -> AioIconos.Reproducir; OpcionPista.Cola -> AioIconos.Lista
                            OpcionPista.Biblioteca, OpcionPista.QuitarBiblioteca -> AioIconos.Corazon
                            OpcionPista.Descargar, OpcionPista.QuitarDescarga -> AioIconos.Descargar
                            OpcionPista.VerEnMusica -> AioIconos.Musica; OpcionPista.Artista -> AioIconos.Usuario; OpcionPista.Album -> AioIconos.Album; OpcionPista.Enlace -> AioIconos.Enlace
                        },
                        if (enfocada(clave)) Color.White else TextoTenue, 22.tv,
                    )
                    Texto(o.titulo, texto(19.tvsp, FontWeight.Medium), Modifier.weight(1f), lineas = 1)
                }
            }
        }
    }
    // cada vez que se abre, en la primera
    val mapa = LocalMapaEnfoque.current
    LaunchedEffect(i) { mapa?.enfocado = null }
    EnfocarAlAbrir(i) { it == "opcionPista:${opciones.firstOrNull()?.clave}" }
}

// ───────────── El aviso y la animación de inicio

/** «Abriendo la carpeta del juego» (o que no tiene): aviso abajo al centro que se va a los 2.8 s. */
@Composable
internal fun AvisoCarpeta(a: AvisoDeCarpeta, estado: EstadoFicha) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(a) {
        launch { t.animateTo(1f, tween(250, easing = LinearOutSlowInEasing)) }
        delay(2800)
        estado.avisoCarpeta = null
    }
    Box(Modifier.fillMaxSize().padding(bottom = AltoBarraPagina), contentAlignment = Alignment.BottomCenter) {
        val forma = RoundedCornerShape(16.dp)
        Row(
            Modifier.graphicsLayer { alpha = t.value; translationY = (1f - t.value) * 20f * density }.clip(forma).background(ColoresAjustes.Panel).border(1.dp, Color(0xFF2E3650), forma)
                .padding(vertical = 12.dp, horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            AioIcono(AioIconos.Carpeta, AioColores.Naranja, 20.dp)
            Column {
                Texto(if (a.carpeta != null) "Abriendo la carpeta del juego" else "No se pudo abrir la carpeta", texto(14.sp, FontWeight.Bold), sinCorte = true)
                Texto(a.carpeta ?: "Este juego no tiene una carpeta en esta PC.", texto(12.sp, color = AioColores.TextoSecundario), Modifier.widthIn(max = 900.dp), lineas = 1)
            }
        }
    }
}

/**
 * Animación de inicio (3.4 s): el fondo se oscurece, la portada viaja al centro y crece (con un brillo
 * que la cruza dos veces) y abajo el anillo de carga con «Iniciando …». Tocar la cierra.
 */
@Composable
internal fun AnimacionInicio(d: FichaDatos, estado: EstadoFicha) {
    val acento = LocalAioTema.current.acento
    val ms = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        ms.animateTo(3600f, tween(3600, easing = LinearEasing))
        estado.iniciando = false
    }
    CajaCss(
        Modifier.fillMaxSize()
            .clickable(remember { MutableInteractionSource() }, null) { estado.iniciando = false },
        alineacion = Alignment.Center,
    ) {
        // launchBg: velo del fondo (ease por tramo)
        val tb = (ms.value / 3400f).coerceIn(0f, 1f)
        val veloAlfa = clavesCss(tb, EaseCss, 0f to 0f, 0.15f to 0.82f, 0.85f to 0.9f, 1f to 1f)
        Box(
            Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)
                .background(if (tb >= 1f) Color.Black else Color(5, 6, 10).copy(alpha = veloAlfa)),
        )
        ColumnaCss(separacion = 22.dp, alinear = AlinearCss.Centro) {
            val curvaPortada = CubicBezierEasing(0.2f, 0.9f, 0.25f, 1f)
            Box(
                Modifier.graphicsLayer {
                    val v = tb
                    translationX = clavesCss(v, curvaPortada, 0f to -470f, 0.35f to 0f, 1f to 0f) * density
                    translationY = clavesCss(v, curvaPortada, 0f to 90f, 0.35f to 0f, 1f to 0f) * density
                    val e = clavesCss(v, curvaPortada, 0f to 0.8f, 0.35f to 1.08f, 0.5f to 1f, 0.85f to 1.02f, 1f to 1.25f)
                    scaleX = e; scaleY = e
                    // la página no tiene portada: sale de donde está Jugar
                    alpha = clavesCss(v, curvaPortada, 0f to 0f, 0.12f to 1f, 0.85f to 1f, 1f to 0f).coerceIn(0f, 1f)
                },
            ) {
                Box(
                    Modifier.sombras(
                        18f,
                        Sombra(Color.White.copy(alpha = 0.9f), extension = 3f),
                        Sombra(acento, desenfoque = 80f),
                    ),
                ) {
                    PortadaBase(
                        color = d.degradadoPortada.first().second,
                        enfocada = false,
                        ancho = 230.dp,
                        alto = 324.dp,
                        radio = 18.dp,
                        fondoMovil = if (d.portada == null) d.degradadoInicio else null,
                    ) {
                        d.portada?.let { ImagenPortada(it, Modifier.fillMaxSize(), estado.portadaAnimada) }
                        if (d.portada == null) CajaCss(Modifier.fillMaxSize().padding(10.dp), alineacion = Alignment.BottomStart) {
                            Texto(d.nombre, texto(13.sp, FontWeight.Bold, Color.White, interlineado = 15.6.sp))
                        }
                    }
                }
                // sweep: franja de luz de 60 % que cruza dos veces (1.4 s cada una, desde los 0.3 s)
                Box(Modifier.size(230.dp, 324.dp).clip(RoundedCornerShape(18.dp)).drawBehind {
                    val pasada = ((ms.value - 300f) / 1400f)
                    if (pasada in 0f..2f) {
                        val p = EaseInOutCss.transform(pasada - kotlin.math.floor(pasada))
                        val x = size.width * (-0.7f + 1.9f * p)
                        val w = size.width * 0.6f
                        drawRect(
                            degradadoLinealCss(100f, 0f to Color.Transparent, 0.5f to Color.White.copy(alpha = 0.45f), 1f to Color.Transparent),
                            topLeft = Offset(x, 0f),
                            size = Size(w, size.height),
                        )
                    }
                })
            }
            // fadeUp 0.5 s desde los 0.5 s
            val f = ((ms.value - 500f) / 500f).coerceIn(0f, 1f)
            val fv = EaseCss.transform(f)
            FilaCss(Modifier.graphicsLayer { alpha = fv; translationY = (1f - fv) * 10f * density }, separacion = 12.dp) {
                // anillo: 2.6 s desde los 0.4 s (ease), girado -90°
                val anillo = EaseCss.transform(((ms.value - 400f) / 2600f).coerceIn(0f, 1f))
                Box(Modifier.size(34.dp).medida("icon", "icono-098").drawBehind {
                    val r = 16f / 40f * size.width
                    val g = 4f / 40f * size.width
                    drawCircle(Color.White.copy(alpha = 0.15f), r, style = Stroke(g))
                    rotate(-90f) {
                        drawArc(
                            acento, 0f, 360f * anillo, false,
                            topLeft = Offset(center.x - r, center.y - r), size = Size(2 * r, 2 * r),
                            style = Stroke(g, cap = StrokeCap.Round),
                        )
                    }
                })
                ColumnaCss {
                    Texto("Iniciando ${d.nombre}…", texto(20.sp, FontWeight.ExtraBold), sinCorte = true)
                    Texto(com.aio.ui.GlifosBotones.texto(d.notaInicio, com.aio.ui.GlifosBotones.Local.current), texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                }
            }
        }
    }
}

