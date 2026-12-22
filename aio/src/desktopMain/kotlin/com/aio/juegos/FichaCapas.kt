package com.aio.juegos

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.aio.configuracion.ColoresAjustes
import com.aio.entrada.LocalMapaEnfoque
import com.aio.shell.GlifoBoton
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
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
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Lo que se abre encima de la página de un juego: Editar datos, Portada fondo y logo, Partidas guardadas, Similares, la Banda
 * sonora, el aviso de la carpeta y la animación de inicio. Con el estilo de los paneles de Configuración: fondo liso, filas
 * grandes y lo enfocado con el color principal; sin vidrio ni desenfoques.
 */

@Composable
internal fun Modifier.clicFicha(alTocar: () -> Unit): Modifier {
    val accion by rememberUpdatedState(alTocar)
    return this.clickable(remember { MutableInteractionSource() }, null) { accion() }
}

@Composable
internal fun PanelesFicha(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha, cuadroTrailer: () -> ImageBitmap?, cerrar: () -> Unit) {
    when (estado.panel) {
        PanelFicha.Editar -> PanelLiso("Editar datos", d.nombre, 760.dp, cerrar) { PanelEditar(d, acciones, cerrar) }
        PanelFicha.Portadas -> PanelLiso("Portada, fondo y logo", d.nombre, 1160.dp, cerrar) { PanelArte(d, estado, acciones) }
        PanelFicha.Partidas -> PanelLiso("Partidas guardadas", d.nombre, 760.dp, cerrar) { PanelPartidas(d) }
        PanelFicha.Similares -> PanelLiso(
            "Juegos similares", listOf("Parecidos a ${d.nombre}", d.temaSimilares).filter { it.isNotBlank() }.joinToString(" · "), 1240.dp, cerrar, llenar = true,
        ) { PanelSimilares(d, estado, acciones, cuadroTrailer) }
        PanelFicha.Ninguno -> {}
    }
}

/** El panel: título, de qué es y su contenido. Un clic afuera o en la ✕ lo cierran (con el control, B). [llenar]: usa todo el alto. */
@Composable
private fun PanelLiso(nombre: String, debajo: String, ancho: Dp, cerrar: () -> Unit, llenar: Boolean = false, contenido: @Composable () -> Unit) {
    val soltar = LocalFocoRaiz.current
    val forma = RoundedCornerShape(21.dp)
    Box(
        Modifier.fillMaxSize().background(AioColores.Fondo.copy(alpha = 0.82f)).clicFicha { runCatching { soltar?.requestFocus() }; cerrar() }.padding(vertical = 24.dp),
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
private fun EnfocarAlAbrir(cuando: Any?, listo: Boolean = true, cuales: (Any) -> Boolean = { true }) {
    val mapa = LocalMapaEnfoque.current ?: return
    LaunchedEffect(cuando, listo) {
        if (!listo) return@LaunchedEffect
        repeat(3) { withFrameNanos { } }
        if (mapa.enfocado == null) mapa.enfocarPrimero(cuales) || mapa.enfocarPrimero()
    }
}

/** Un botón de panel: enfocado, lleno de blanco; [principal]: con el color principal. */
@Composable
private fun BotonPanel(clave: String, nombre: String, icono: ImageVector? = null, principal: Boolean = false, atajo: String? = null, chico: Boolean = false, alElegir: () -> Unit) {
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
        if (atajo != null) GlifoBoton(atajo, lado = 19.dp)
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

// ───────────── Portada, fondo y logo

/** El tamaño en que se ve cada opción (4 a la vez: en fila las portadas, de dos en dos lo ancho). */
private fun tamanoOpcion(t: TipoImagen): Pair<Dp, Dp> = when (t) {
    TipoImagen.Portada -> 176.dp to 264.dp
    TipoImagen.Fondo -> 496.dp to 160.dp
    TipoImagen.Logo -> 496.dp to 130.dp
}

@Composable
private fun PanelArte(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha) {
    val t = estado.tipoArte
    val v = d.arte[t] ?: VistaArte()
    // qué se cambia: LB y RB, o un clic
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        GlifoBoton("LB")
        TipoImagen.entries.forEach { x ->
            val si = x == t
            Box(Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(if (si) Color.White else Color(0xFF242A3B)).clicFicha { estado.tipoArte = x }.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                Texto(x.titulo, texto(14.sp, if (si) FontWeight.Bold else FontWeight.Normal, if (si) AioColores.FondoOscuro else AioColores.TextoSecundario), sinCorte = true)
            }
        }
        GlifoBoton("RB")
        if (t == TipoImagen.Fondo && d.etiquetaFondo != null) Texto(d.etiquetaFondo, texto(12.5.sp, color = ColoresAjustes.Tenue), Modifier.padding(start = 10.dp), sinCorte = true)
    }
    val (_, alto) = tamanoOpcion(t)
    val filas = if (t == TipoImagen.Portada) listOf(v.opciones) else v.opciones.chunked(2)
    // el alto no cambia mientras se buscan otras
    Box(Modifier.fillMaxWidth().heightIn(min = if (t == TipoImagen.Portada) alto + 58.dp else (alto + 50.dp) * 2 + 16.dp), contentAlignment = Alignment.Center) {
        when {
            v.buscando -> MensajePanel(AioIconos.Buscar, "Buscando ${when (t) { TipoImagen.Portada -> "portadas"; TipoImagen.Fondo -> "fondos"; TipoImagen.Logo -> "logos" }}…", "En Steam y, con tu clave, en SteamGridDB.")
            v.opciones.isEmpty() -> MensajePanel(AioIconos.Imagen, "No hay imágenes para elegir", v.mensaje ?: "Busca otras 4 para intentarlo de nuevo.")
            else -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                filas.forEach { fila ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally)) {
                        fila.forEach { o -> key(o.id) { OpcionDeArte(t, o, v.guardando == o.id) { acciones.alElegirImagen(t, o.id) } } }
                    }
                }
            }
        }
    }
    if (v.mensaje != null && v.opciones.isNotEmpty()) Texto(v.mensaje, texto(13.5.sp, color = ColoresAjustes.Ayuda), Modifier.fillMaxWidth())
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        BotonPanel("otras4", "Buscar otras 4", AioIconos.Recargar, principal = true, atajo = "Y") { acciones.alOtrasImagenes(t) }
        if (v.faltaClave) BotonPanel("ponerClave", "Poner mi clave de SteamGridDB", AioIconos.Llave) { acciones.alPonerClave() }
        Spacer(Modifier.weight(1f))
        Texto("Se guarda en tu PC y se usa en toda AIO.", texto(12.5.sp, color = ColoresAjustes.Tenue), sinCorte = true)
    }
    EnfocarAlAbrir(t to v.opciones.map { it.id }, listo = !v.buscando) { it is String && it.startsWith("arte:") }
}

@Composable
private fun OpcionDeArte(t: TipoImagen, o: OpcionArte, guardando: Boolean, alElegir: () -> Unit) {
    val clave = "arte:${o.id}"
    val si = enfocada(clave)
    val (ancho, alto) = tamanoOpcion(t)
    val forma = RoundedCornerShape(12.dp)
    Column(Modifier.width(ancho).accionFicha(clave, 12.dp, alElegir = alElegir), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.size(ancho, alto).clip(forma).background(if (t == TipoImagen.Logo) Color(0xFF232838) else o.color)
                .border(if (si) 3.dp else if (o.enUso) 2.dp else 1.dp, if (si) Color.White else if (o.enUso) AioColores.Verde else ColoresAjustes.Apagado, forma),
        ) {
            if (o.miniatura != null) {
                if (t == TipoImagen.Logo) ImagenAjustada(o.miniatura, Modifier.fillMaxSize().padding(16.dp), Alignment.Center)
                else ImagenPortadaEscalada(o.miniatura, ancho, alto, Modifier.fillMaxSize().padding(if (si) 3.dp else 1.dp).clip(RoundedCornerShape(10.dp)))
            }
            if (guardando) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) { Texto("Guardando…", texto(15.sp, FontWeight.Bold), sinCorte = true) }
        }
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (o.enUso) AioIcono(AioIconos.Palomita, AioColores.Verde, 15.dp)
                Texto(if (o.enUso) "En uso" else o.fuente, texto(13.5.sp, FontWeight.SemiBold, if (o.enUso) AioColores.Verde else AioColores.Texto), lineas = 1)
            }
            Texto(o.detalle, texto(11.5.sp, color = ColoresAjustes.Tenue), lineas = 1)
        }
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
 * Los 10 juegos parecidos de Descubrir, en lista: cada fila con su portada, qué tienen en común y sus dos botones (el mini
 * tráiler y abrirlo en Descubrir). A la derecha, el tráiler y los datos de la fila enfocada.
 */
@Composable
private fun PanelSimilares(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha, cuadroTrailer: () -> ImageBitmap?) {
    if (d.similares.isEmpty()) {
        MensajePanel(AioIconos.Capas, if (d.sinFuentes) "Todavía no hay juegos en Descubrir" else d.avisoSimilares ?: "Buscando juegos parecidos…", if (d.sinFuentes) d.avisoSimilares.orEmpty() else "") {
            if (d.sinFuentes) BotonPanel("agregarFuentes", "Agregar una fuente", AioIconos.Mas, principal = true) { acciones.alAgregarFuentes() }
        }
        EnfocarAlAbrir(d.sinFuentes)
        return
    }
    val mapa = LocalMapaEnfoque.current
    val enfocadoId = (mapa?.enfocado as? String)?.takeIf { it.startsWith("trailer:") || it.startsWith("descubrir:") }?.substringAfter(':')
    SideEffect { if (enfocadoId != null) estado.similarActual = enfocadoId }
    val actual = d.similares.firstOrNull { it.id == (enfocadoId ?: estado.similarActual) } ?: d.similares.first()
    EnfocarAlAbrir(d.similares.map { it.id }) { it is String && it.startsWith("trailer:") }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            d.similares.forEach { s -> key(s.id) { FilaSimilar(s, s.id == enfocadoId, d.trailer?.takeIf { it.id == s.id }, acciones) } }
        }
        Column(Modifier.width(400.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CajaTrailer(d, actual, cuadroTrailer)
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
private fun FilaSimilar(s: SimilarFicha, si: Boolean, trailer: TrailerFicha?, acciones: AccionesFicha) {
    val forma = RoundedCornerShape(12.dp)
    val viendo = trailer?.fase == FaseTrailer.Buscando || trailer?.fase == FaseTrailer.Sonando
    Row(
        Modifier.medida("caja", "similar").fillMaxWidth().height(57.dp).clip(forma).background(if (si) ColoresAjustes.foco else Color.Transparent)
            .let { if (si) it.border(1.5.dp, ColoresAjustes.acento, forma) else it }.padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(33.dp, 48.dp).clip(RoundedCornerShape(6.dp)).background(s.color)) { s.portada?.let { ImagenPortadaEscalada(it, 33.dp, 48.dp, Modifier.fillMaxSize()) } }
        Column(Modifier.weight(1f)) {
            Texto(s.nombre, texto(15.5.sp, FontWeight.SemiBold), lineas = 1)
            Texto(s.motivo, texto(12.sp, color = ColoresAjustes.Detalle), lineas = 1)
        }
        BotonPanel("trailer:${s.id}", if (viendo) "Detener" else "Mini tráiler", if (viendo) AioIconos.Cerrar else AioIconos.Reproducir, chico = true) { acciones.alTrailer(s) }
        BotonPanel("descubrir:${s.id}", "Abrir en Descubrir", AioIconos.FlechaDerecha, chico = true) { acciones.alAbrirEnDescubrir(s) }
    }
}

/** Donde se ve el mini tráiler: el video, su miniatura mientras abre o por qué no se puede. */
@Composable
private fun CajaTrailer(d: FichaDatos, actual: SimilarFicha, cuadro: () -> ImageBitmap?) {
    val t = d.trailer
    Box(Modifier.medida("caja", "trailer").size(400.dp, 225.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
        when (t?.fase) {
            FaseTrailer.Sonando -> CuadroTrailer(cuadro)
            FaseTrailer.Buscando -> {
                t.miniatura?.let { ImagenPortada(it, Modifier.fillMaxSize().graphicsLayer { alpha = 0.45f }) }
                Texto("Abriendo el tráiler…", texto(14.sp, FontWeight.SemiBold), sinCorte = true)
            }
            FaseTrailer.NoHay, FaseTrailer.Fallo -> Texto(t.mensaje, texto(14.sp, color = ColoresAjustes.Ayuda).copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center), Modifier.padding(24.dp))
            null -> {
                actual.portada?.let { ImagenPortada(it, Modifier.fillMaxSize().graphicsLayer { alpha = 0.3f }) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AioIcono(rellenar(AioIconos.Jugar), Color.White, 20.dp)
                    Texto("Mini tráiler de 30 s", texto(14.sp, FontWeight.SemiBold), sinCorte = true)
                }
            }
        }
    }
}

/** El video aparte: solo esto se dibuja otra vez con cada cuadro. */
@Composable
private fun CuadroTrailer(cuadro: () -> ImageBitmap?) { cuadro()?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }

// ───────────── Banda sonora

/**
 * Banda sonora: baja desde arriba y sube al volver al juego («Transiciones entre páginas»). Arriba, el álbum y qué hacer con
 * él; abajo, sus canciones (A toca desde esa). Si no se encontró o no hay red, lo dice y ofrece buscarla otra vez. La música
 * sigue sonando al volver.
 */
@Composable
internal fun BandaSonoraFicha(d: FichaDatos, estado: EstadoFicha, acciones: AccionesFicha) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(estado.musicaSaliendo) {
        // Completas (con rebote), Sencillas (sin rebote y más rápidas) o Ninguna
        if (!estado.musicaSaliendo) {
            t.snapTo(0f)
            when (estado.transiciones) {
                Transiciones.Completas -> t.animateTo(1f, tween(600, easing = CubicBezierEasing(0.2f, 1.02f, 0.3f, 1f)))
                Transiciones.Sencillas -> t.animateTo(1f, tween(300, easing = LinearOutSlowInEasing))
                Transiciones.Ninguna -> t.snapTo(1f)
            }
        } else {
            when (estado.transiciones) {
                Transiciones.Completas -> t.animateTo(0f, tween(480, easing = CubicBezierEasing(0.5f, 0f, 0.75f, 0f)))
                Transiciones.Sencillas -> t.animateTo(0f, tween(220, easing = FastOutLinearInEasing))
                Transiciones.Ninguna -> t.snapTo(0f)
            }
            estado.musica = false
            estado.musicaSaliendo = false
        }
    }
    val b = d.bandaSonora ?: BandaSonora(EstadoBanda.Buscando)
    val volver = { estado.musicaSaliendo = true }
    Column(
        Modifier.fillMaxSize().graphicsLayer { translationY = -(1f - t.value) * size.height }.background(AioColores.Fondo).clicFicha {}
            .padding(start = 48.dp, end = 48.dp, top = 36.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(150.dp).clip(RoundedCornerShape(14.dp)).background(d.degradadoPortada.first().second)) { b.portada?.let { ImagenPortada(it, Modifier.fillMaxSize()) } }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Texto("BANDA SONORA", texto(11.5.sp, color = ColoresAjustes.Tenue, espaciado = 1.4.sp), sinCorte = true)
                Texto(if (b.estado == EstadoBanda.Lista) b.titulo else d.nombre, titulo(30.sp), lineas = 1)
                Texto(if (b.estado == EstadoBanda.Lista) b.detalle else "", texto(14.sp, color = ColoresAjustes.Detalle), lineas = 1)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (b.estado == EstadoBanda.Lista) {
                        val suena = b.suena != null && b.sonando
                        BotonPanel("tocarBanda", if (suena) "Pausar" else if (b.suena != null) "Seguir" else "Reproducir", if (suena) AioIconos.Pausa else AioIconos.Reproducir, principal = true) { acciones.alReproducirPista(b.suena ?: 0) }
                        BotonPanel("descargarBanda", "Descargar", AioIconos.Descargar) { acciones.alDescargarBanda() }
                    }
                    if (b.estado == EstadoBanda.NoEncontrada || b.estado == EstadoBanda.SinRed) BotonPanel("buscarBanda", "Buscar otra vez", AioIconos.Recargar, principal = true) { acciones.alBuscarBanda() }
                    BotonPanel("volverAlJuego", "Volver al juego", AioIconos.FlechaIzquierda, alElegir = volver)
                }
            }
        }
        when (b.estado) {
            EstadoBanda.Buscando -> MensajePanel(AioIconos.Buscar, "Buscando la banda sonora…", "En YouTube Music.")
            EstadoBanda.NoEncontrada -> MensajePanel(AioIconos.Musica, "No se encontró la banda sonora", "YouTube Music no tiene un álbum ni una lista con la música de ${d.nombre}.")
            EstadoBanda.SinRed -> MensajePanel(AioIconos.Wifi, "No se pudo buscar", "No hubo respuesta de YouTube Music. Revisa tu internet y busca otra vez.")
            EstadoBanda.SinMusica -> MensajePanel(AioIconos.Musica, "Música no está disponible", "La banda sonora se toca con la sección Música, y esta compilación no la trae.")
            EstadoBanda.Lista -> Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                b.pistas.forEachIndexed { i, p -> FilaPista(i, p, b.suena == i, b.sonando) { acciones.alReproducirPista(i) } }
            }
        }
    }
    EnfocarAlAbrir(b.estado) { it == "tocarBanda" || it == "buscarBanda" }
}

@Composable
private fun FilaPista(i: Int, p: PistaBanda, puesta: Boolean, sonando: Boolean, alElegir: () -> Unit) {
    val clave = "pista:$i"
    val si = enfocada(clave)
    val forma = RoundedCornerShape(12.dp)
    Row(
        Modifier.medida("caja", "pista").fillMaxWidth().heightIn(min = 50.dp).accionFicha(clave, 12.dp, alElegir = alElegir).clip(forma)
            .background(if (si) ColoresAjustes.foco else Color.Transparent).let { if (si) it.border(1.5.dp, ColoresAjustes.acento, forma) else it }.padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(24.dp), contentAlignment = Alignment.CenterEnd) {
            if (puesta) AioIcono(if (sonando) AioIconos.Volumen else AioIconos.Pausa, AioColores.Verde, 17.dp)
            else Texto("${i + 1}", texto(14.sp, color = ColoresAjustes.Tenue), sinCorte = true)
        }
        Texto(p.titulo, texto(16.sp, if (puesta) FontWeight.Bold else FontWeight.Normal, if (puesta) AioColores.Verde else AioColores.Texto), Modifier.weight(1f), lineas = 1)
        Texto(p.duracion, texto(13.sp, color = ColoresAjustes.Tenue), sinCorte = true)
    }
}

// ───────────── El aviso y la animación de inicio

/** «Abriendo la carpeta del juego»: aviso abajo al centro que se va a los 2.8 s. */
@Composable
internal fun AvisoCarpeta(d: FichaDatos, estado: EstadoFicha) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { t.animateTo(1f, tween(250, easing = LinearOutSlowInEasing)) }
        delay(2800)
        estado.avisoCarpeta = false
    }
    Box(Modifier.fillMaxSize().padding(bottom = 20.dp), contentAlignment = Alignment.BottomCenter) {
        val forma = RoundedCornerShape(16.dp)
        Row(
            Modifier.graphicsLayer { alpha = t.value; translationY = (1f - t.value) * 20f * density }.clip(forma).background(ColoresAjustes.Panel).border(1.dp, Color(0xFF2E3650), forma)
                .padding(vertical = 12.dp, horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            AioIcono(AioIconos.Carpeta, AioColores.Naranja, 20.dp)
            Column {
                Texto("Abriendo la carpeta del juego", texto(14.sp, FontWeight.Bold), sinCorte = true)
                Texto(d.carpeta, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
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
        Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp)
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
                    alpha = clavesCss(v, curvaPortada, 0f to 1f, 0.85f to 1f, 1f to 0f).coerceIn(0f, 1f)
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
                        d.portada?.let { ImagenPortada(it, Modifier.fillMaxSize()) }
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

