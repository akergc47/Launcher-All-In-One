package com.aio.musica

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Aparato
import com.aio.entrada.Boton as BotonEntrada
import com.aio.entrada.LocalDespachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.ManejarMapa
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.juegos.ChipPlano
import com.aio.juegos.GrupoPlano
import com.aio.juegos.PanelPlano
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AioLetras
import com.aio.ui.Texto
import com.aio.ui.cargarImagenEscalada
import com.aio.ui.contornoCss
import com.aio.ui.texto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections

/*
 * Lo que comparten los dos estilos de Música (Estilo Tarjetas y Estilo Barra): sus colores y letras, la portada, el fondo
 * desenfocado de la pantalla de reproducción, el deslizador que se ajusta con ←/→, el botón y el panel «Filtrar y
 * ordenar», el menú de opciones (RB o clic derecho), «Agregar a una playlist» y las pistas de abajo.
 */

/** Los colores, letras y formas de un estilo. */
@Immutable
data class PaletaMusica(
    val estilo: EstiloMusica,
    /** Lo de más atrás (entre paneles en Barra). */
    val fondo: Color,
    /** Los paneles (contenido y biblioteca en Barra; el contenido en Tarjetas). */
    val panel: Color,
    /** La barra lateral. */
    val lado: Color,
    /** Tarjetas, accesos y filas resaltadas. */
    val elevado: Color,
    /** El fondo de lo enfocado. */
    val foco: Color,
    val acento: Color,
    /** El texto o ícono sobre el acento. */
    val sobreAcento: Color,
    val texto: Color,
    val secundario: Color,
    val apagado: Color,
    val linea: Color,
    /** La letra de los títulos grandes. */
    val letraTitulos: FontFamily,
    val radioPortada: Dp,
    val radioPanel: Dp,
)

/** Estilo Barra: negro con paneles #121212, acento verde, títulos en letra geométrica y portadas casi cuadradas. */
val PaletaBarra = PaletaMusica(
    EstiloMusica.Barra,
    fondo = Color(0xFF000000), panel = Color(0xFF121212), lado = Color(0xFF121212), elevado = Color(0xFF1F1F1F), foco = Color(0xFF2A2A2A),
    acento = Color(0xFF1ED760), sobreAcento = Color(0xFF000000), texto = Color(0xFFFFFFFF), secundario = Color(0xFFB3B3B3),
    apagado = Color(0xFF7A7A7A), linea = Color(0xFF2A2A2A), letraTitulos = AioLetras.SpaceGrotesk, radioPortada = 6.dp, radioPanel = 8.dp,
)

/** Estilo Tarjetas: gris carbón, barra lateral translúcida, acento rojo, títulos grandes en Inter y portadas redondeadas. */
val PaletaTarjetas = PaletaMusica(
    EstiloMusica.Tarjetas,
    fondo = Color(0xFF1C1C1E), panel = Color(0xFF1C1C1E), lado = Color(0xFF262628), elevado = Color(0xFF2C2C2E), foco = Color(0xFF3A3A3C),
    acento = Color(0xFFFA2D48), sobreAcento = Color(0xFFFFFFFF), texto = Color(0xFFFFFFFF), secundario = Color(0xFFA1A1A6),
    apagado = Color(0xFF6E6E73), linea = Color(0xFF38383A), letraTitulos = AioLetras.Inter, radioPortada = 10.dp, radioPanel = 12.dp,
)

fun paletaDe(e: EstiloMusica): PaletaMusica = if (e == EstiloMusica.Barra) PaletaBarra else PaletaTarjetas

val LocalPaleta = staticCompositionLocalOf { PaletaTarjetas }

/** Texto de Música con la letra del cuerpo (Inter). */
internal fun tm(tam: Int, peso: FontWeight = FontWeight.Normal, color: Color = Color.White) = texto(tam.sp, peso, color)

/** Un título con la letra de títulos del estilo. */
internal fun tt(p: PaletaMusica, tam: Int, peso: FontWeight = FontWeight.Bold, color: Color = p.texto) =
    texto(tam.sp, peso, color, espaciado = if (tam >= 28) (-0.5).sp else androidx.compose.ui.unit.TextUnit.Unspecified, familia = p.letraTitulos)

// ───────────── Portada ─────────────

/** La portada de una canción, un álbum, una playlist o un artista: su imagen, o un recuadro de su color con una nota. */
@Composable
internal fun PortadaMusica(imagen: String?, id: String, color: Long?, tamano: Dp, radio: Dp, modifier: Modifier = Modifier, redonda: Boolean = false) {
    val forma = if (redonda) CircleShape else RoundedCornerShape(radio)
    val base = colorMusica(id, color)
    Box(
        modifier.size(tamano).clip(forma)
            .background(Brush.linearGradient(listOf(base, oscurecerMusica(base)), Offset.Zero, Offset(tamano.value * 2, tamano.value * 2))),
        contentAlignment = Alignment.Center,
    ) {
        if (imagen != null) com.aio.ui.ImagenPortada(imagen, Modifier.fillMaxSize())
        else AioIcono(if (redonda) AioIconos.Usuario else AioIconos.Musica, Color.White.copy(alpha = 0.35f), tamano * 0.32f)
    }
}

// ───────────── Fondo desenfocado ─────────────

/** Portadas ya desenfocadas (chicas: se agrandan al dibujar). Las últimas 24. */
private val cacheDesenfoque: MutableMap<String, ImageBitmap> = Collections.synchronizedMap(
    object : LinkedHashMap<String, ImageBitmap>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 24
    },
)

/** Lado de la portada desenfocada: se calcula una vez a este tamaño y se agranda al dibujarla (el agrandado suaviza aún más). */
internal const val LadoDesenfoque = 40

/**
 * La portada [ubicacion] reducida a [LadoDesenfoque] px y desenfocada una sola vez, fuera del hilo de la interfaz; null si no
 * se puede leer. Al dibujarla a pantalla completa no hay que desenfocar nada en cada cuadro.
 */
suspend fun portadaDesenfocada(ubicacion: String): ImageBitmap? {
    cacheDesenfoque[ubicacion]?.let { return it }
    val chica = cargarImagenEscalada(ubicacion, LadoDesenfoque, LadoDesenfoque) ?: return null
    return withContext(Dispatchers.Default) {
        runCatching {
            val lienzo = org.jetbrains.skia.Surface.makeRasterN32Premul(LadoDesenfoque, LadoDesenfoque)
            val pintura = org.jetbrains.skia.Paint().apply {
                imageFilter = org.jetbrains.skia.ImageFilter.makeBlur(3.2f, 3.2f, org.jetbrains.skia.FilterTileMode.CLAMP)
            }
            lienzo.canvas.drawImage(org.jetbrains.skia.Image.makeFromBitmap(chica.asSkiaBitmap()), 0f, 0f, pintura)
            lienzo.makeImageSnapshot().toComposeImageBitmap()
        }.getOrNull()
    }?.also { cacheDesenfoque[ubicacion] = it }
}

/**
 * El fondo de la pantalla de reproducción: la portada muy desenfocada y oscurecida (calculada una vez por portada; cambia
 * con un fundido al cambiar de canción). Sin portada, un degradado de [base]. [oscuro]: cuánto negro va encima (0..1).
 */
@Composable
internal fun FondoDesenfocado(portada: String?, base: Color, modifier: Modifier = Modifier, oscuro: Float = 0.45f) {
    Crossfade(portada to base, modifier.fillMaxSize(), animationSpec = tween(600), label = "fondo") { (img, color) ->
        val desenfocada by produceState<ImageBitmap?>(img?.let { cacheDesenfoque[it] }, img) { if (img != null && value == null) value = portadaDesenfocada(img) }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val d = desenfocada
            if (d != null) {
                Image(d, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.Low)
            } else {
                val oscuroBase = oscurecerMusica(oscurecerMusica(color))
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(color, oscuroBase, Color(0xFF0A0A0C)), Offset.Zero, Offset(2000f, 1400f))))
                Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(color.copy(alpha = 0.55f), Color.Transparent), Offset(1250f, 120f), 900f)))
            }
            // el oscurecido parejo y un poco más abajo, para que el texto y las letras se lean bien
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = oscuro)))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, 0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f))))
        }
    }
}

// ───────────── Enfoque ─────────────

/**
 * Lo primero que se enfoca en la pantalla de contenido (cuando se llega con el control o se pulsa una dirección sin nada
 * enfocado): la pantalla lo anota con [PrimerEnfoque].
 */
class PrimeroMusica { var clave: Any? = null }

internal val LocalPrimeroMusica = staticCompositionLocalOf<PrimeroMusica?> { null }

/** La pantalla anota [clave] como su primer control. */
@Composable
internal fun PrimerEnfoque(clave: Any) {
    val p = LocalPrimeroMusica.current ?: return
    SideEffect { p.clave = clave }
}

/** Anota el mapa de enfoque de una pantalla o ventana mientras está abierta (lo leen las pruebas). */
@Composable
internal fun AnotarMapa(estado: EstadoMusica, mapa: MapaEnfoque) {
    DisposableEffect(estado, mapa) {
        estado.mapas.add(mapa)
        onDispose { estado.mapas.remove(mapa) }
    }
}

/** Los deslizadores de la pantalla: su clave y lo que hace un paso de ←/→ (−1 o +1). */
internal val LocalPasosMusica = staticCompositionLocalOf<HashMap<String, (Int) -> Unit>?> { null }

/**
 * ←/→ con un deslizador en ajuste ([EstadoMusica.ajustando]): un paso; ↑/↓ no se mueven de él; true si se usó. Lo usan la
 * pantalla, la de reproducción y el mini reproductor.
 */
internal fun pasoDeslizador(b: BotonEntrada, estado: EstadoMusica, pasos: Map<String, (Int) -> Unit>): Boolean {
    val clave = estado.ajustando ?: return false
    when (b) {
        BotonEntrada.Izquierda -> pasos[clave]?.invoke(-1)
        BotonEntrada.Derecha -> pasos[clave]?.invoke(1)
        BotonEntrada.Arriba, BotonEntrada.Abajo -> Unit
        else -> return false
    }
    return true
}

/**
 * Un deslizador (volumen o avance) que se maneja con el control: enfocado, A entra a ajustarlo (se marca con el acento y
 * una perilla), ←/→ lo mueven con [alPaso], A o B salen. El mouse hace clic o lo arrastra ([alCambiar], 0..1).
 */
@Composable
internal fun DeslizadorEnfocable(
    clave: String,
    valor: Float,
    estado: EstadoMusica,
    alPaso: (Int) -> Unit,
    alCambiar: (Float) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    riel: Color = Color.White.copy(alpha = 0.25f),
    alSoltar: Boolean = false,
) {
    val p = LocalPaleta.current
    val mapa = LocalMapaEnfoque.current
    LocalPasosMusica.current?.put(clave, alPaso)
    val ajustando = estado.ajustando == clave
    val enfocado = mapa?.enfocado == clave
    Box(
        modifier.height(22.dp).accion(clave, 11.dp, separacion = 3.dp) { estado.ajustando = if (ajustando) null else clave },
        contentAlignment = Alignment.CenterStart,
    ) {
        DeslizadorMusica(
            valor, alCambiar, Modifier.fillMaxWidth(), alto = if (ajustando || enfocado) 6.dp else 4.dp, areaAlto = 22.dp,
            riel = riel, color = if (ajustando || enfocado) p.acento else color, alSoltar = alSoltar,
        )
        if (ajustando) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                Box(Modifier.offset(x = maxWidth * valor.coerceIn(0f, 1f) - 8.dp).size(16.dp).clip(CircleShape).background(Color.White))
            }
        }
    }
}

// ───────────── Filtrar y ordenar ─────────────

/** El botón «Filtrar y ordenar» de una lista: abre su panel. [activo]: hay algo distinto de lo de fábrica (un punto). */
@Composable
internal fun BotonFiltrar(claveBoton: String, panel: PanelFiltrar, activo: Boolean, estado: EstadoMusica, modifier: Modifier = Modifier, conTexto: Boolean = true) {
    val p = LocalPaleta.current
    val forma = if (p.estilo == EstiloMusica.Barra) RoundedCornerShape(999.dp) else RoundedCornerShape(8.dp)
    Row(
        modifier.accion(claveBoton, if (p.estilo == EstiloMusica.Barra) 999.dp else 8.dp) { estado.filtrar = panel }.clip(forma).background(if (p.estilo == EstiloMusica.Barra) Color.Transparent else p.elevado)
            
            .padding(horizontal = if (conTexto) 12.dp else 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (conTexto) Texto("Filtrar y ordenar", tm(13, FontWeight.SemiBold, p.secundario), sinCorte = true)
        Box {
            AioIcono(AioIconos.Ordenar, if (activo) p.acento else p.secundario, 18.dp)
            if (activo) Box(Modifier.align(Alignment.TopEnd).offset(3.dp, (-2).dp).size(7.dp).clip(CircleShape).background(p.acento))
        }
    }
}

/**
 * El panel «Filtrar y ordenar» (plano, como los de Juegos): orden y filtros de la lista abierta, a la derecha. A elige,
 * B o «Ver …» cierran. [total]: cuántas quedan con lo elegido.
 */
@Composable
internal fun PanelFiltrarMusica(estado: EstadoMusica, panel: PanelFiltrar, total: Int) {
    val mapa = remember(panel) { MapaEnfoque() }
    ManejarMapa(mapa) { e ->
        if (e.tipo == TipoEvento.Pulsar && (e.boton == BotonEntrada.B || e.boton == BotonEntrada.LB)) { estado.filtrar = null; true }
        else e.baja && e.boton != BotonEntrada.Guia && e.boton != BotonEntrada.Menu && e.boton != BotonEntrada.MenuRapido
    }
    AnotarMapa(estado, mapa)
    LaunchedEffect(mapa) { androidx.compose.runtime.withFrameNanos { }; if (mapa.enfocado == null) mapa.enfocado = "orden:" + if (panel.canciones) estado.filtroCanciones(panel.clave).orden.name else estado.filtroTarjetas(panel.clave).orden.name }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).clicSuelto { estado.filtrar = null }) {
            val unidad = if (panel.canciones) "canción" to "canciones" else "elemento" to "elementos"
            PanelPlano(
                "Filtrar y ordenar", total,
                alQuitar = { if (panel.canciones) estado.filtrosCanciones.remove(panel.clave) else estado.filtrosTarjetas.remove(panel.clave) },
                alCerrar = { estado.filtrar = null },
                modifier = Modifier.align(Alignment.CenterEnd).clicSuelto { },
                unidad = unidad,
            ) {
                if (panel.canciones) {
                    val f = estado.filtroCanciones(panel.clave)
                    fun poner(n: FiltroCanciones) { estado.filtrosCanciones[panel.clave] = n }
                    GrupoPlano("Ordenar por") {
                        OrdenCanciones.entries.forEach { o -> ChipPlano("orden:${o.name}", o.titulo, f.orden == o) { poner(f.copy(orden = o)) } }
                    }
                    GrupoPlano("Sentido") {
                        ChipPlano("sentido:asc", when (f.orden) { OrdenCanciones.Lista -> "Normal"; OrdenCanciones.Duracion -> "Más cortas primero"; else -> "A → Z" }, !f.descendente) { poner(f.copy(descendente = false)) }
                        ChipPlano("sentido:desc", when (f.orden) { OrdenCanciones.Lista -> "Al revés"; OrdenCanciones.Duracion -> "Más largas primero"; else -> "Z → A" }, f.descendente) { poner(f.copy(descendente = true)) }
                    }
                    GrupoPlano("Mostrar solo", nota = "se pueden juntar") {
                        SoloCanciones.entries.forEach { s ->
                            ChipPlano("solo:${s.name}", s.titulo, s in f.solo) { poner(f.copy(solo = if (s in f.solo) f.solo - s else f.solo + s)) }
                        }
                    }
                } else {
                    val f = estado.filtroTarjetas(panel.clave)
                    fun poner(n: FiltroTarjetas) { estado.filtrosTarjetas[panel.clave] = n }
                    GrupoPlano("Ordenar por") {
                        OrdenTarjetas.entries.forEach { o -> ChipPlano("orden:${o.name}", o.titulo, f.orden == o) { poner(f.copy(orden = o)) } }
                    }
                    GrupoPlano("Mostrar", nota = "nada elegido: todo") {
                        FiltroBiblioteca.entries.forEach { t ->
                            ChipPlano("tipo:${t.name}", t.titulo, t in f.tipos) { poner(f.copy(tipos = if (t in f.tipos) f.tipos - t else f.tipos + t)) }
                        }
                    }
                }
            }
        }
    }
}

// ───────────── Menú de opciones ─────────────

private fun iconoOpcion(op: OpcionMenuMusica): ImageVector = when (op) {
    OpcionMenuMusica.Reproducir -> AioIconos.Jugar
    OpcionMenuMusica.ReproducirDespues, OpcionMenuMusica.AgregarACola -> AioIconos.AgregarALista
    OpcionMenuMusica.DescargarLista, OpcionMenuMusica.Descargar, OpcionMenuMusica.QuitarDescarga -> AioIconos.Descargar
    OpcionMenuMusica.AgregarAOtraPlaylist, OpcionMenuMusica.AgregarAPlaylist -> AioIconos.Lista
    OpcionMenuMusica.IrAlArtista -> AioIconos.Usuario
    OpcionMenuMusica.IrAlAlbum -> AioIconos.Capas
    OpcionMenuMusica.Buscar -> AioIconos.Buscar
    OpcionMenuMusica.VerLetras -> AioIconos.Microfono
    OpcionMenuMusica.MeGusta, OpcionMenuMusica.QuitarMeGusta -> AioIconos.Corazon
    OpcionMenuMusica.CompartirEnlace -> AioIconos.Enlace
    OpcionMenuMusica.Renombrar -> AioIconos.Editar
    OpcionMenuMusica.QuitarDePlaylist, OpcionMenuMusica.BorrarPlaylist -> AioIconos.Basura
}

/**
 * El menú de opciones (RB o clic derecho): ↑↓ eligen, A hace, → o A en «Buscar» abre su submenú, ← lo cierra, B o RB
 * cierran. En Barra es una lista oscura y compacta; en Tarjetas, una tarjeta redondeada con separadores.
 */
@Composable
internal fun MenuOpcionesMusica(motor: MotorMusica, estado: EstadoMusica, m: MenuMusica) {
    val p = LocalPaleta.current
    val c = (m.objetivo as? ObjetivoMenu.Cancion)?.cancion
    val opciones = opcionesMenu(m.objetivo, c?.let { motor.esMeGusta(it.id) } ?: false)
    val sub = BusquedaRelacionada.entries
    ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada true
        val actual = estado.menu ?: return@ManejarEntrada true
        when (e.boton) {
            BotonEntrada.Arriba, BotonEntrada.Abajo -> {
                val d = if (e.boton == BotonEntrada.Arriba) -1 else 1
                estado.menu = if (actual.submenu) actual.copy(enfocadaSub = (actual.enfocadaSub + d).coerceIn(sub.indices))
                else actual.copy(enfocada = (actual.enfocada + d).coerceIn(opciones.indices))
                com.aio.ui.SonidosNavegacion.mover()
            }
            BotonEntrada.Derecha -> if (!actual.submenu && opciones.getOrNull(actual.enfocada) == OpcionMenuMusica.Buscar && c != null) estado.menu = actual.copy(submenu = true)
            BotonEntrada.Izquierda -> if (actual.submenu) estado.menu = actual.copy(submenu = false)
            BotonEntrada.A -> if (e.tipo == TipoEvento.Pulsar) {
                com.aio.ui.SonidosNavegacion.elegir()
                if (actual.submenu && c != null) { estado.menu = null; estado.abrirColeccion(motor.relacionadas(c, sub[actual.enfocadaSub.coerceIn(sub.indices)])) }
                else {
                    val op = opciones[actual.enfocada.coerceIn(opciones.indices)]
                    if (op == OpcionMenuMusica.Buscar && c != null) estado.menu = actual.copy(submenu = true) else ejecutarOpcion(op, actual.objetivo, motor, estado, p.estilo)
                }
            }
            BotonEntrada.B, BotonEntrada.RB -> if (e.tipo == TipoEvento.Pulsar) { com.aio.ui.SonidosNavegacion.atras(); estado.volver() }
            // el menú lateral y el rápido siguen abriéndose
            BotonEntrada.Guia, BotonEntrada.Menu, BotonEntrada.MenuRapido -> return@ManejarEntrada false
            else -> Unit
        }
        true
    }
    val barra = p.estilo == EstiloMusica.Barra
    val forma = RoundedCornerShape(if (barra) 6.dp else 14.dp)
    val fondo = if (barra) Color(0xFF282828) else Color(0xFF2C2C2E)
    @Composable
    fun Lista(ancho: Dp, contenido: @Composable () -> Unit) = Column(
        Modifier.width(ancho).clip(forma).background(fondo).border(1.dp, Color.White.copy(alpha = if (barra) 0.04f else 0.1f), forma).padding(if (barra) 4.dp else 6.dp),
    ) { contenido() }
    @Composable
    fun Fila(texto: String, icono: ImageVector?, elegida: Boolean, clave: String, flecha: Boolean, separador: Boolean, alElegir: () -> Unit) {
        Column {
            Row(
                Modifier.fillMaxWidth().accion(clave, 6.dp, anillo = false, alElegir = alElegir).clip(RoundedCornerShape(if (barra) 3.dp else 8.dp))
                    .background(if (elegida) (if (barra) Color(0xFF3E3E3E) else p.acento) else Color.Transparent)
                    
                    .padding(vertical = if (barra) 10.dp else 9.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                if (barra && icono != null) AioIcono(icono, if (elegida) Color.White else p.secundario, 17.dp)
                Texto(texto, tm(14, if (elegida && barra) FontWeight.SemiBold else FontWeight.Normal, Color.White), Modifier.weight(1f), lineas = 1)
                if (!barra && icono != null) AioIcono(icono, Color.White.copy(alpha = if (elegida) 1f else 0.75f), 16.dp)
                if (flecha) AioIcono(AioIconos.FlechaDerecha, Color.White, 14.dp)
            }
            if (separador) Box(Modifier.padding(horizontal = if (barra) 8.dp else 10.dp, vertical = 3.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.1f)))
        }
    }
    val titulo = c?.let { "${it.titulo} · ${it.artista}" } ?: (m.objetivo as? ObjetivoMenu.Lista)?.tarjeta?.titulo ?: ""
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (barra) 0.25f else 0.4f)).clicSuelto { estado.menu = null }) {
        val contenido: @Composable () -> Unit = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Lista(if (barra) 300.dp else 320.dp) {
                    Texto(titulo, tm(12, FontWeight.Bold, p.secundario), Modifier.padding(horizontal = 12.dp, vertical = 8.dp), lineas = 1)
                    opciones.forEachIndexed { i, op ->
                        // separadores entre grupos: reproducir/cola · listas · me gusta y descargas · ir a… · lo demás
                        val sep = when (op) {
                            OpcionMenuMusica.AgregarACola, OpcionMenuMusica.ReproducirDespues -> opciones.getOrNull(i + 1) !in setOf(OpcionMenuMusica.AgregarAPlaylist, OpcionMenuMusica.DescargarLista, OpcionMenuMusica.AgregarAOtraPlaylist)
                            OpcionMenuMusica.Descargar, OpcionMenuMusica.QuitarDescarga -> true
                            else -> false
                        }
                        Fila(op.titulo, iconoOpcion(op), !m.submenu && i == m.enfocada, "menu:${op.name}", op == OpcionMenuMusica.Buscar && c != null, sep && i < opciones.lastIndex) {
                            if (op == OpcionMenuMusica.Buscar && c != null) estado.menu = m.copy(enfocada = i, submenu = true) else ejecutarOpcion(op, m.objetivo, motor, estado, p.estilo)
                        }
                    }
                }
                if (m.submenu && c != null) Lista(260.dp) {
                    sub.forEachIndexed { i, b ->
                        Fila(b.titulo, null, i == m.enfocadaSub, "sub:${b.name}", false, false) { estado.menu = null; estado.abrirColeccion(motor.relacionadas(c, b)) }
                    }
                }
            }
        }
        val a = m.ancla
        if (a != null) Box(Modifier.offset(a.x.coerceAtMost(1440f - 620f).dp, a.y.coerceAtMost(810f - 460f).coerceAtLeast(20f).dp).clicSuelto { }) { contenido() }
        else Box(Modifier.align(Alignment.Center).clicSuelto { }) { contenido() }
    }
}

/** Lo que hace cada opción del menú. */
internal fun ejecutarOpcion(op: OpcionMenuMusica, o: ObjetivoMenu, motor: MotorMusica, estado: EstadoMusica, estilo: EstiloMusica) {
    val c = (o as? ObjetivoMenu.Cancion)?.cancion
    val t = (o as? ObjetivoMenu.Lista)?.tarjeta
    estado.menu = null
    when (op) {
        OpcionMenuMusica.Reproducir -> if (c != null) motor.reproducir(listOf(c)) else t?.let { motor.reproducirColeccion(it.ref) }
        OpcionMenuMusica.ReproducirDespues -> if (c != null) motor.agregarACola(listOf(c), siguiente = true) else t?.let { estado.aviso = "Se agrega «${it.titulo}» a la cola."; motor.agregarColeccionACola(it.ref, siguiente = true) }
        OpcionMenuMusica.AgregarACola -> c?.let { motor.agregarACola(listOf(it)); estado.aviso = "Se agregó a la cola." }
        OpcionMenuMusica.AgregarAPlaylist -> c?.let { estado.elegirPlaylist = ElegirPlaylist(listOf(it)) }
        OpcionMenuMusica.AgregarAOtraPlaylist -> t?.let { estado.elegirPlaylist = ElegirPlaylist(emptyList(), desde = it.ref) }
        OpcionMenuMusica.MeGusta, OpcionMenuMusica.QuitarMeGusta -> c?.let { motor.alternarMeGusta(it) }
        OpcionMenuMusica.Descargar -> c?.let { motor.descargar(listOf(it)); estado.aviso = "Se descarga «${it.titulo}»." }
        OpcionMenuMusica.DescargarLista -> t?.let { motor.descargarColeccion(it.ref); estado.aviso = "Se descarga «${it.titulo}»." }
        OpcionMenuMusica.QuitarDescarga -> c?.let { motor.quitarDescarga(it) }
        OpcionMenuMusica.IrAlArtista -> when {
            c != null -> c.artistas.firstOrNull()?.let { a -> if (a.id != null) estado.abrirArtista(a.id, a.nombre) else { estado.irA(DestinoMusica.Buscar); estado.busqueda = a.nombre } }
            t?.ref?.tipo == TipoColeccion.Artista -> estado.abrirArtista(t.ref.id, t.titulo)
            t != null -> { estado.irA(DestinoMusica.Buscar); estado.busqueda = artistaDeTarjeta(t) ?: t.titulo }
        }
        OpcionMenuMusica.IrAlAlbum -> c?.albumId?.let { estado.abrirColeccion(RefColeccion(TipoColeccion.Album, it, c.album ?: "Álbum")) }
        OpcionMenuMusica.Buscar -> if (c != null) estado.menu = MenuMusica(o, submenu = true) else t?.let { estado.irA(DestinoMusica.Buscar); estado.busqueda = it.titulo }
        OpcionMenuMusica.VerLetras -> { t?.let { motor.reproducirColeccion(it.ref) }; if (!estado.letras || estilo == EstiloMusica.Tarjetas && !estado.reproduciendo) estado.alternarLetras(estilo) }
        OpcionMenuMusica.CompartirEnlace -> c?.let { motor.enlace(it) }?.let { estado.aviso = if (copiar(it)) "Enlace copiado." else it }
        OpcionMenuMusica.QuitarDePlaylist -> (o as? ObjetivoMenu.Cancion)?.let { oc -> oc.enPlaylist?.let { motor.quitarDePlaylist(it, oc.cancion.id) } }
        OpcionMenuMusica.Renombrar -> t?.let { estado.nombrar = NombrarPlaylist(it.ref.id, it.titulo) }
        OpcionMenuMusica.BorrarPlaylist -> t?.let { motor.borrarPlaylist(it.ref.id); if ((estado.arriba as? PantallaMusica.Coleccion)?.ref?.id == it.ref.id) estado.volver() }
    }
}

private fun copiar(s: String) = runCatching {
    java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(s), null)
}.isSuccess

// ───────────── Agregar a una playlist ─────────────

/** «Agregar a una playlist»: «Nueva playlist» o una de las tuyas (↑↓, A, B). */
@Composable
internal fun ElegirPlaylistVentana(motor: MotorMusica, estado: EstadoMusica, e0: ElegirPlaylist) {
    val p = LocalPaleta.current
    val mias = remember(e0.desde, e0.canciones) { motor.misPlaylists() }.filter { it.ref.id != e0.desde?.id }
    val total = mias.size + 1
    fun hacer(i: Int) {
        val ep = estado.elegirPlaylist ?: return
        estado.elegirPlaylist = null
        motor.agregarAPlaylistDesde(ep, if (i == 0) null else mias[i - 1].ref.id)
        estado.aviso = if (i == 0) "Se creó una playlist nueva." else "Se agregó a «${mias[i - 1].titulo}»."
    }
    ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada true
        val a = estado.elegirPlaylist ?: return@ManejarEntrada true
        when (e.boton) {
            BotonEntrada.Arriba -> { estado.elegirPlaylist = a.copy(enfocada = (a.enfocada - 1).coerceAtLeast(0)); com.aio.ui.SonidosNavegacion.mover() }
            BotonEntrada.Abajo -> { estado.elegirPlaylist = a.copy(enfocada = (a.enfocada + 1).coerceAtMost(total - 1)); com.aio.ui.SonidosNavegacion.mover() }
            BotonEntrada.A -> if (e.tipo == TipoEvento.Pulsar) hacer(a.enfocada)
            BotonEntrada.B -> if (e.tipo == TipoEvento.Pulsar) estado.volver()
            BotonEntrada.Guia, BotonEntrada.Menu, BotonEntrada.MenuRapido -> return@ManejarEntrada false
            else -> Unit
        }
        true
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clicSuelto { estado.elegirPlaylist = null }, contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(400.dp).clip(RoundedCornerShape(p.radioPanel)).background(p.elevado).clicSuelto { }.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Texto("Agregar a una playlist", tt(p, 20), Modifier.padding(8.dp))
            @Composable
            fun Fila(t: String, i: Int, icono: ImageVector) {
                val el = e0.enfocada == i
                Row(
                    Modifier.fillMaxWidth().accion("elegir:$i", 8.dp, anillo = false) { hacer(i) }.clip(RoundedCornerShape(8.dp)).background(if (el) p.foco else Color.Transparent)
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    AioIcono(icono, if (el) p.acento else p.secundario, 18.dp)
                    Texto(t, tm(15, if (el) FontWeight.Bold else FontWeight.Normal), lineas = 1)
                }
            }
            Fila("Nueva playlist", 0, AioIconos.Mas)
            mias.forEachIndexed { i, pl -> Fila(pl.titulo, i + 1, AioIconos.Lista) }
        }
    }
}

/** Agrega las canciones elegidas (o las de la lista [ElegirPlaylist.desde]) a [playlistId] o a una nueva. */
internal fun MotorMusica.agregarAPlaylistDesde(e: ElegirPlaylist, playlistId: String?) {
    if (e.desde != null) { agregarColeccionAPlaylist(e.desde, playlistId); return }
    if (playlistId == null) crearPlaylist("Mi playlist ${misPlaylists().size + 1}", e.canciones) else agregarAPlaylist(playlistId, e.canciones)
}

/** Ventana del sistema para elegir un archivo (null si se cancela o no hay pantalla). */
internal fun elegirArchivo(titulo: String): String? = runCatching {
    if (java.awt.GraphicsEnvironment.isHeadless()) return null
    val d = java.awt.FileDialog(null as java.awt.Frame?, titulo, java.awt.FileDialog.LOAD)
    d.isVisible = true
    d.file?.let { java.io.File(d.directory, it).absolutePath }
}.getOrNull()

/** Ventana del sistema para elegir una carpeta (null si se cancela o no hay pantalla). */
internal fun elegirCarpeta(): String? = runCatching {
    if (java.awt.GraphicsEnvironment.isHeadless()) return null
    val c = javax.swing.JFileChooser().apply { fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY; dialogTitle = "Elige una carpeta" }
    if (c.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) c.selectedFile.absolutePath else null
}.getOrNull()

// ───────────── Pistas ─────────────

/** El mapa de botones de Música, en el orden en que se muestra abajo. Con el teclado dice las teclas. */
internal fun pistasMusica(estado: EstadoMusica, teclado: Boolean, enReproduccion: Boolean): List<Pista> {
    if (estado.ajustando != null) {
        val que = if (estado.ajustando!!.endsWith("volumen")) "Volumen" else "Adelantar / atrasar"
        return if (teclado) listOf(Pista("← →", que), Pista("Enter", "Listo"), Pista("Esc", "Listo"))
        else listOf(Pista("← →", que), Pista("A", "Listo"), Pista("B", "Listo"))
    }
    return if (teclado) buildList {
        add(Pista("Enter", "Elegir")); add(Pista("Esc", if (enReproduccion) "Cerrar" else "Atrás"))
        add(Pista("F", if (enReproduccion) "Letras" else "Buscar")); add(Pista("X", "Me gusta")); add(Pista("E", "Opciones"))
        add(Pista("Q", if (enReproduccion) "Cola" else "Reproduciendo")); add(Pista("RePág · AvPág", "Canción")); add(Pista("Mantener M", "Mini reproductor"))
    } else buildList {
        add(Pista("A", "Elegir")); add(Pista("B", if (enReproduccion) "Cerrar" else "Atrás"))
        add(Pista("Y", if (enReproduccion) "Letras" else "Buscar")); add(Pista("X", "Me gusta")); add(Pista("RB", "Opciones"))
        add(Pista("LB", if (enReproduccion) "Cola" else "Reproduciendo")); add(Pista("LT · RT", "Canción")); add(Pista("Vista", "Pausa"))
        add(Pista("Mantener L3", "Mini reproductor"))
    }
}

/** La fila de pistas de Música. */
@Composable
internal fun PistasMusica(estado: EstadoMusica, enReproduccion: Boolean, modifier: Modifier = Modifier) {
    val teclado = LocalDespachador.current?.aparato == Aparato.Teclado
    val p = LocalPaleta.current
    FilaPistas(pistasMusica(estado, teclado, enReproduccion), modifier, color = p.secundario, relleno = PaddingValues(vertical = 8.dp, horizontal = 32.dp))
}

// ───────────── Piezas pequeñas ─────────────

/** Un botón de ícono de Música (cuadrado o redondo), enfocable. */
@Composable
internal fun IconoMusica(
    icono: ImageVector,
    clave: String,
    color: Color = LocalPaleta.current.secundario,
    tamano: Dp = 36.dp,
    tamanoIcono: Dp = 18.dp,
    fondo: Color = Color.Transparent,
    modifier: Modifier = Modifier,
    relleno: Boolean = false,
    alElegir: () -> Unit,
) {
    Box(
        modifier.size(tamano).accion(clave, tamano / 2, alElegir = alElegir).clip(CircleShape).background(fondo),
        contentAlignment = Alignment.Center,
    ) { AioIcono(if (relleno) com.aio.ui.rellenar(icono) else icono, color, tamanoIcono) }
}

/** El botón redondo de reproducir/pausa con el acento (o blanco) y el ícono oscuro. */
@Composable
internal fun BotonReproducir(clave: String, sonando: Boolean, tamano: Dp, fondo: Color, color: Color, modifier: Modifier = Modifier, alElegir: () -> Unit) {
    Box(
        modifier.size(tamano).accion(clave, tamano / 2, alElegir = alElegir).clip(CircleShape).background(fondo),
        contentAlignment = Alignment.Center,
    ) { AioIcono(com.aio.ui.rellenar(if (sonando) AioIconos.Pausa else AioIconos.Jugar), color, tamano * 0.42f) }
}

/** Un botón de texto del estilo (relleno con el acento o gris). */
@Composable
internal fun BotonTextoMusica(texto: String, clave: String, icono: ImageVector? = null, principal: Boolean = false, modifier: Modifier = Modifier, alElegir: () -> Unit) {
    val p = LocalPaleta.current
    val barra = p.estilo == EstiloMusica.Barra
    val forma = RoundedCornerShape(if (barra) 999.dp else 8.dp)
    Row(
        modifier.accion(clave, if (barra) 999.dp else 8.dp, alElegir = alElegir).clip(forma)
            .background(if (principal) p.acento else if (barra) Color.Transparent else p.elevado)
            .let { if (barra && !principal) it.border(1.dp, p.apagado, forma) else it }
            
            .padding(horizontal = if (barra) 16.dp else 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        val col = if (principal) p.sobreAcento else if (barra) Color.White else p.acento
        if (icono != null) AioIcono(icono, col, 16.dp)
        Texto(texto, tm(14, FontWeight.Bold, col), sinCorte = true)
    }
}

/** Un título de sección con su flecha opcional («Escuchado recientemente ›»). */
@Composable
internal fun TituloSeccion(texto: String, modifier: Modifier = Modifier, flecha: Boolean = false) {
    val p = LocalPaleta.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Texto(texto, tt(p, if (p.estilo == EstiloMusica.Barra) 24 else 22), sinCorte = true)
        if (flecha) AioIcono(AioIconos.FlechaDerecha, p.secundario, 18.dp)
    }
}

/**
 * Lo enfocado se trae a la vista con espacio de sobra: 90 arriba y 110 abajo (en Tarjetas el reproductor flotante tapa el
 * final de la pantalla y lo enfocado no debe quedar detrás).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private class TraerConMargen(private val arriba: Float, private val abajo: Float) : androidx.compose.foundation.gestures.BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val cabe = size + arriba + abajo <= containerSize
        val a = if (cabe) arriba else 0f
        val b = if (cabe) abajo else 0f
        return when {
            offset < a -> offset - a
            offset + size > containerSize - b -> if (size + b > containerSize) offset else offset + size - containerSize + b
            else -> 0f
        }
    }
}

/** Contenedor que se desplaza en vertical con el contenido de una pantalla. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun Desplazable(modifier: Modifier = Modifier, relleno: PaddingValues = PaddingValues(0.dp), separacion: Dp = 0.dp, contenido: @Composable () -> Unit) {
    val densidad = androidx.compose.ui.platform.LocalDensity.current
    val traer = remember(densidad) { with(densidad) { TraerConMargen(90.dp.toPx(), 110.dp.toPx()) } }
    CompositionLocalProvider(androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides traer) {
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(relleno), verticalArrangement = Arrangement.spacedBy(separacion)) { contenido() }
    }
}

/** Un mensaje centrado (vacío, cargando, error) con botones opcionales. */
@Composable
internal fun AvisoVacio(texto: String, modifier: Modifier = Modifier, botones: @Composable () -> Unit = {}) {
    val p = LocalPaleta.current
    Column(modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Texto(texto, tm(15, color = p.secundario).copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { botones() }
    }
}

/** El texto de detalle de una canción en una lista («Los Satélites · Ruta 57»). */
internal fun detalleCancion(c: CancionMusica, conAlbum: Boolean): String = listOfNotNull(c.artista.ifBlank { null }, if (conAlbum) c.album else null).joinToString(" · ")

/** Una etiqueta pequeña («Letra», «En mi PC»). */
@Composable
internal fun Etiqueta(texto: String, modifier: Modifier = Modifier) {
    val p = LocalPaleta.current
    Box(modifier.clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
        Texto(texto, tm(10, FontWeight.Bold, p.secundario), sinCorte = true)
    }
}

/** Un anillo de enfoque blanco alrededor de una portada o tarjeta que dibuja su propio enfoque. */
internal fun Modifier.anilloMusica(enfocado: Boolean, radio: Dp, grosor: Dp = 3.dp): Modifier =
    if (enfocado) this.contornoCss(grosor, Color.White, radio, 3.dp) else this

/** El estado de la descarga a la derecha de una canción. */
@Composable
internal fun DescargaDeCancion(c: CancionMusica) {
    val p = LocalPaleta.current
    when (c.descarga) {
        EstadoDescarga.Descargada -> AioIcono(AioIconos.Descargar, p.acento, 15.dp)
        EstadoDescarga.Bajando -> Texto("${c.progreso} %", tm(12, color = p.apagado), sinCorte = true)
        EstadoDescarga.EnCola -> Texto("En cola", tm(12, color = p.apagado), sinCorte = true)
        EstadoDescarga.Error -> Texto("Falló", tm(12, color = AioColores.Rojo), sinCorte = true)
        EstadoDescarga.No -> if (c.origen == OrigenCancion.MiPc) Etiqueta("En mi PC")
    }
}
