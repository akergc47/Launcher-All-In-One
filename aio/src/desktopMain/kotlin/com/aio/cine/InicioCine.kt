package com.aio.cine

import com.aio.entrada.arrastrable
import com.aio.entrada.Arrastre
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aio.entrada.Boton
import com.aio.entrada.TipoEvento
import com.aio.shell.Pista
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import com.aio.ui.cargarImagenEscalada
import kotlin.math.roundToInt

/** Clave de la fila «Continuar viendo». */
internal const val FilaSeguir = "seguir"
/** La fila de los mapas de sagas (franquicias). */
internal const val FilaSagas = "sagas"
/** Los botones de la primera vez, sin complementos. */
private const val FilaPrimeraVez = "primera"

/** Lo que enseña el encabezado del Inicio: el título en el que te quedaste un momento, o una carpeta. */
@Stable
internal sealed interface Heroe {
    data class Titulo(val titulo: TituloCine, val seguir: SeguirViendoCine? = null) : Heroe
    data class Carpeta(val carpeta: CarpetaCine) : Heroe
    data class Saga(val saga: com.aio.cine.franquicias.HeroeSagaDatos) : Heroe
}

private val Heroe.arte: ArteFondo get() = when (this) {
    is Heroe.Titulo -> titulo.arteFondo()
    is Heroe.Carpeta -> ArteFondo((carpeta.fondo ?: carpeta.portada)?.takeIf { it.isNotBlank() }, colorDe(carpeta.id, carpeta.color))
    is Heroe.Saga -> ArteFondo(saga.fondo, Color(saga.pack.accent).copy(alpha = 0.35f))
}

/**
 * Inicio de Cine: el fondo del título enfocado a pantalla completa, sus datos arriba a la izquierda y, debajo, las filas:
 * Continuar viendo, tus colecciones y los catálogos de tus complementos. Lo enfocado siempre queda en el mismo lugar (son las
 * filas las que se mueven), el fondo y los datos cambian 0.3 s después de quedarte en un título y a los 3 s su póster se abre
 * en su fondo.
 */
@Composable
internal fun InicioCine(c: ContextoCine, foco: EnfoqueFilas) {
    val v = c.motor.vistaInicio()
    // los mapas de sagas: el acomodo es de AIO; las fuentes, de tus complementos
    val estadoSagas = com.aio.cine.franquicias.rememberEstadoSagas(c.motor)
    val sagas = remember(estadoSagas) { estadoSagas?.portadas().orEmpty() }
    val hayFilas = v.seguirViendo.isNotEmpty() || v.filas.any { it.titulos.isNotEmpty() || it.carpetas.isNotEmpty() }
    val filas = remember(v.seguirViendo, v.filas, sagas.isNotEmpty() && hayFilas) {
        buildList {
            if (v.seguirViendo.isNotEmpty()) add(FilaCine(FilaSeguir, "Continuar viendo", titulos = v.seguirViendo.map { it.titulo }))
            if (sagas.isNotEmpty() && hayFilas) add(FilaCine(FilaSagas, "Mapas de sagas"))
            v.filas.filter { it.titulos.isNotEmpty() || it.carpetas.isNotEmpty() }.forEach { add(it) }
        }
    }
    val primeraVez = filas.isEmpty() && v.ofrecerCinemeta
    PonerFilas(
        foco, remember(filas, c.estado.pestana, primeraVez, sagas.size) { listOf(filaPestanas(c.estado), FilaFoco(FilaPrimeraVez, if (primeraVez) 2 else 0)) + filas.map { FilaFoco(it.clave, if (it.clave == FilaSagas) sagas.size else it.carpetas.size + it.titulos.size) } },
        inicial = if (primeraVez) FilaPrimeraVez else filas.firstOrNull()?.clave,
    )
    var menu by remember { mutableStateOf<OpcionesMenu?>(null) }
    fun elemento(fila: String, i: Int): Any? = filas.firstOrNull { it.clave == fila }?.let { f -> f.carpetas.getOrNull(i) ?: f.titulos.getOrNull(i) }
    fun abrir(fila: String, i: Int) {
        if (fila == FilaPestanas) { elegirPestana(c, foco, i); return }
        if (fila == FilaPrimeraVez) { if (i == 0) c.motor.instalarCinemeta() else c.estado.abrir(PantallaCine.Complementos); return }
        if (fila == FilaSeguir) { v.seguirViendo.getOrNull(i)?.let(c::reanudar); return }
        if (fila == FilaSagas) { sagas.getOrNull(i)?.let { c.estado.abrir(PantallaCine.Franquicia(it.pack.id)) }; return }
        when (val x = elemento(fila, i)) {
            is TituloCine -> c.estado.abrirFicha(x)
            is CarpetaCine -> c.estado.abrir(PantallaCine.Carpeta(x.coleccion, x.id))
        }
    }
    val grande = LocalTrailerGrande.current
    val sonido = LocalSonidoTrailer.current
    var verEnGrande by remember { mutableStateOf<(() -> Boolean)?>(null) }
    ManejarFilas(foco, activa = menu == null, alElegir = ::abrir) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarFilas false
        when (e.boton) {
            // Vista: el tráiler de la tarjeta abierta, a pantalla completa
            Boton.Vista -> verEnGrande?.invoke() ?: false
            Boton.L3 -> c.estado.alTocarL3?.let { it(); true } ?: false
            Boton.X -> {
                val f = foco.fila ?: return@ManejarFilas false
                val i = foco.indice(f)
                val t = elemento(f, i) as? TituloCine ?: return@ManejarFilas false
                menu = menuDeTitulo(c, t, v.seguirViendo.getOrNull(i).takeIf { f == FilaSeguir })
                SonidosNavegacion.elegir()
                true
            }
            // B: de una fila de abajo, a la primera; en la primera, el menú lateral
            Boton.B -> if (foco.fila != FilaPestanas && !foco.enPrimera(FilaPestanas)) { filas.firstOrNull()?.let { foco.enfocar(it.clave, foco.indice(it.clave)) }; true } else false
            else -> false
        }
    }
    val heroe = heroeAsentado(v, filas, foco, sagas)
    val (abiertaFila, abiertaEn) = posterAbierto(v, filas, foco, menu == null && LocalVistaPreviaCine.current)
    val enfocado = foco.fila?.takeIf { menu == null && LocalVistaPreviaCine.current }?.let { f -> elemento(f, foco.indice(f)) as? TituloCine }?.takeIf { !it.apaisado }
    val abierta = abiertaFila != null && abiertaFila == foco.fila && abiertaEn == foco.indice(abiertaFila)
    val trailer = rememberTrailerTarjeta(c.motor, enfocado, abierta)
    val conTrailer = abierta && grande != null && enfocado != null && !trailer.detenido && trailer.sinTrailer != enfocado.clave
    val conBotonSonido = abierta && enfocado != null && !trailer.detenido && trailer.sinTrailer != enfocado.clave
    // L3 (o M) sin mantener: el sonido del tráiler. Mantenido sigue siendo el mini reproductor
    androidx.compose.runtime.DisposableEffect(conBotonSonido) {
        if (conBotonSonido) c.estado.alTocarL3 = { trailer.alCambiarSonido(); SonidosNavegacion.elegir() }
        onDispose { c.estado.alTocarL3 = null }
    }
    androidx.compose.runtime.SideEffect {
        trailer.alAgrandar = { t -> grande?.abrir(t.clave, t.nombre, t.fondo, comoCine = true, corriendo = trailer.video.takeIf { trailer.clave == t.clave }, callado = sonido.elegido == false, alCallar = { sonido.poner(!it) }); SonidosNavegacion.elegir() }
        verEnGrande = if (!conTrailer) null else ({ trailer.alAgrandar(enfocado!!); true })
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalTrailerTarjeta provides trailer) { val vertical = remember { Arrastre(Orientation.Vertical) }
    BoxWithConstraints(Modifier.fillMaxSize().ruedaCine { if (menu == null && foco.mover(it)) SonidosNavegacion.mover() }.arrastrable(vertical)) {
        // en 16:10 sobra alto: la mitad para el encabezado y la mitad para que se vea más de la fila de abajo
        val altoHeroe = if (v.conEncabezado) 500.tv + ((maxHeight - 810.dp).coerceAtLeast(0.dp) / 2) else 170.tv
        FondoPantalla(heroe?.arte, alinear = Alignment.Center)
        Box(Modifier.fillMaxSize().veloIzquierdo().veloAbajo())
        if (v.conEncabezado) heroe?.let { Encabezado(c, it, Modifier.height(altoHeroe)) }
        if (filas.isEmpty()) EstadoDelInicio(v, foco, ::abrir)
        else FilasInicio(c, v, filas, foco, abiertaFila, abiertaEn, altoHeroe, vertical, ::abrir, sagas)
        PistasCine(
            if (foco.fila == FilaPrimeraVez) listOf(Pista("A", "Elegir"), Pista("LT", "/ RT Pestañas"), Pista("B", "Menú"))
            else if (foco.fila == FilaPestanas) listOf(Pista("A", "Entrar"), Pista("LT", "/ RT Pestañas"), Pista("B", "Menú"))
            else listOfNotNull(
                Pista("A", if (foco.fila == FilaSeguir) "Seguir viendo" else if (foco.fila == FilaSagas) "Ver el mapa" else "Abrir"), Pista("X", "Más opciones").takeIf { foco.fila != FilaSagas }, Pista("Vista", "Tráiler en pantalla completa").takeIf { conTrailer },
                Pista("L3", if (trailer.suena) "Quitar sonido" else "Activar sonido").takeIf { conBotonSonido }, Pista("Y", "Buscar"), Pista("LT", "/ RT Pestañas"), Pista("B", "Atrás"),
            ),
        )
        menu?.let { m -> MenuCine(m) { menu = null } }
    } }
}

/** El título (o la carpeta) del encabezado: cambia cuando el enfoque se queda 0.3 s; al pasar rápido, se queda el de antes. */
@Composable
private fun heroeAsentado(v: VistaInicioCine, filas: List<FilaCine>, foco: EnfoqueFilas, sagas: List<com.aio.cine.franquicias.PortadaSaga>): Heroe? {
    var h by remember { mutableStateOf<Heroe?>(null) }
    val fila = foco.fila.takeIf { it != FilaPestanas } ?: h?.let { return it } ?: filas.firstOrNull()?.clave
    val i = fila?.let { foco.indice(it) } ?: 0
    val nuevo: Heroe? = remember(filas, v.seguirViendo, fila, i, sagas) {
        val f = filas.firstOrNull { it.clave == fila } ?: filas.firstOrNull()
        when {
            f == null -> null
            f.clave == FilaSeguir -> v.seguirViendo.getOrNull(i)?.let { Heroe.Titulo(it.titulo, it) }
            f.clave == FilaSagas -> sagas.getOrNull(i)?.let { Heroe.Saga(com.aio.cine.franquicias.heroeDe(it)) }
            f.carpetas.isNotEmpty() -> f.carpetas.getOrNull(i)?.let { Heroe.Carpeta(it) }
            else -> f.titulos.getOrNull(i)?.let { Heroe.Titulo(it) }
        }
    }
    LaunchedEffect(nuevo) {
        if (h != null && nuevo != null) kotlinx.coroutines.delay(MovimientoCine.AsentarMs)
        if (nuevo != null) h = nuevo
    }
    return h ?: nuevo
}

/** Qué póster está abierto en su fondo: el enfocado, tras 3 s quieto y con su fondo ya leído (si «Vista previa al enfocar» está activa). */
@Composable
private fun posterAbierto(v: VistaInicioCine, filas: List<FilaCine>, foco: EnfoqueFilas, activo: Boolean): Pair<String?, Int> {
    var abierto by remember { mutableStateOf<Pair<String?, Int>>(null to -1) }
    val fila = foco.fila
    val i = fila?.let { foco.indice(it) } ?: 0
    val d = LocalDensity.current
    LaunchedEffect(fila, i, activo) {
        abierto = null to -1
        if (!activo || fila == null) return@LaunchedEffect
        val t = filas.firstOrNull { it.clave == fila }?.takeIf { it.carpetas.isEmpty() }?.titulos?.getOrNull(i)?.takeIf { !it.apaisado } ?: return@LaunchedEffect
        kotlinx.coroutines.delay(350)
        val s = v.seguirViendo.getOrNull(i).takeIf { fila == FilaSeguir }
        val imagen = s?.imagen?.takeIf { s.temporada != null } ?: t.fondo ?: s?.imagen
        if (!imagen.isNullOrBlank()) with(d) { cargarImagenEscalada(imagen, MedidasCine.AnchoFondo.roundToPx(), MedidasCine.AltoPoster.roundToPx()) }
        kotlinx.coroutines.delay(MovimientoCine.ExpandirMs - 350)
        abierto = fila to i
    }
    return abierto
}

/** Los datos del título enfocado: logo, línea de datos, calificaciones, lo que falta y la descripción. */
@Composable
private fun Encabezado(c: ContextoCine, h: Heroe, modifier: Modifier) {
    Box(modifier.padding(start = MargenCine, bottom = 20.tv), contentAlignment = Alignment.BottomStart) {
        when (h) {
            is Heroe.Titulo -> EncabezadoTitulo(c.motor.detalle(h.titulo), h.seguir)
            is Heroe.Saga -> EncabezadoSaga(h.saga)
            is Heroe.Carpeta -> {
                val k = h.carpeta
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.tv)) {
                    if (k.logo == null) k.emoji?.let { Texto(it, letra(52), sinCorte = true) }
                    LogoTitulo(k.logo, k.titulo, 520.tv, 136.tv, 48)
                }
            }
        }
    }
}

/** Con una saga enfocada: su logo, cuántos títulos y rutas, y con qué empieza (o sigue). */
@Composable
private fun EncabezadoSaga(s: com.aio.cine.franquicias.HeroeSagaDatos) {
    Column(verticalArrangement = Arrangement.spacedBy(14.tv)) {
        LogoTitulo(com.aio.cine.franquicias.logoDe(s.pack), s.nombre, 520.tv, 136.tv, 54)
        Texto(s.meta, letra(22, FontWeight.SemiBold, Color.White.copy(alpha = 0.72f)), Modifier.widthIn(max = 900.tv), lineas = 1)
        Texto(s.linea, letra(24, color = Color.White.copy(alpha = 0.9f)), Modifier.widthIn(max = 900.tv), lineas = 1)
    }
}

@Composable
private fun EncabezadoTitulo(t: TituloCine, seguir: SeguirViendoCine?) {
    Column(verticalArrangement = Arrangement.spacedBy(14.tv)) {
        LogoTitulo(t.logo, t.nombre, 520.tv, 136.tv, 54)
        val linea = lineaDeDatos(t, seguir)
        if (linea.isNotEmpty()) Texto(linea, letra(22, FontWeight.SemiBold, Color.White.copy(alpha = 0.72f)), Modifier.widthIn(max = 900.tv), lineas = 1)
        val estado = insigniaEstado(t.estado)
        val cal = t.calificaciones.ifEmpty { t.calificacion?.takeIf { it.isNotBlank() }?.let { listOf("IMDb" to it) } ?: emptyList() }
        if (estado != null || cal.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(14.tv), verticalAlignment = Alignment.CenterVertically) {
            estado?.let { RecuadroDato(it) }
            Calificaciones(cal.take(5))
        }
        seguir?.let { s -> Texto((quedaTexto(s) ?: if (s.progreso <= 0f) "Siguiente" else s.detalle).uppercase(), letra(22, FontWeight.SemiBold, Color.White.copy(alpha = 0.72f)), lineas = 1) }
        t.descripcion?.takeIf { it.isNotBlank() }?.let {
            Texto(it, letra(24, interlineado = 33), Modifier.widthIn(max = 620.tv), lineas = if (seguir != null) 3 else 4)
        }
    }
}

/** «Película • Ciencia ficción • 2h 45m • 2026», o en Continuar viendo «T1 E3 · El camino • Drama • 2023-». */
internal fun lineaDeDatos(t: TituloCine, seguir: SeguirViendoCine?): String {
    val ep = seguir?.temporada?.let { "T$it E${seguir.episodio ?: 0}" + (seguir.tituloEpisodio?.takeIf { x -> x.isNotBlank() }?.let { x -> " · $x" } ?: "") }
    return listOfNotNull(
        ep ?: if (t.esSerie) "Serie" else "Película",
        t.generos.firstOrNull(),
        if (ep == null) duracionCorta(t.duracion) else null,
        t.anio?.takeIf { it.isNotBlank() },
    ).joinToString("  •  ")
}

/** Las filas del Inicio, una debajo de otra; la enfocada siempre queda debajo del encabezado. */
@Composable
private fun FilasInicio(
    c: ContextoCine, v: VistaInicioCine, filas: List<FilaCine>, foco: EnfoqueFilas, abiertaFila: String?, abiertaEn: Int, altoHeroe: Dp, vertical: Arrastre, abrir: (String, Int) -> Unit,
    sagas: List<com.aio.cine.franquicias.PortadaSaga> = emptyList(),
) {
    val alto = 36.tv + 10.tv + MedidasCine.AltoPoster + MedidasCine.AireFila * 2
    val paso = alto + 28.tv
    val densidad = LocalDensity.current.density
    // con el enfoque en las pestañas, las filas se quedan donde estaban
    var ultima by remember { mutableStateOf(filas.firstOrNull()?.clave) }
    val clave = foco.fila?.takeIf { f -> filas.any { it.clave == f } } ?: ultima
    androidx.compose.runtime.SideEffect { if (clave != ultima) ultima = clave }
    val n = filas.indexOfFirst { it.clave == clave }.coerceAtLeast(0)
    val corrida = remember { Animatable(n.toFloat()) }
    val suelta = ArrastrarFilas(vertical, corrida, n, filas.lastIndex, paso) { k -> filas.getOrNull(k)?.let { foco.enfocar(it.clave, foco.indice(it.clave)) } }
    val desde = (suelta - 1).coerceAtLeast(0)
    val hasta = (suelta + 2).coerceAtMost(filas.lastIndex)
    val abrirAhora by rememberUpdatedState(abrir)
    Layout(
        content = {
            for (k in desde..hasta) key(filas[k].clave) {
                val f = filas[k]
                FilaInicio(
                    f, v, foco.indice(f.clave), enfocada = foco.fila == f.clave, abierta = if (abiertaFila == f.clave) abiertaEn else -1, sagas = sagas,
                    alTocar = remember(f.clave) { { i -> if (foco.esta(f.clave, i)) abrirAhora(f.clave, i) else { foco.enfocar(f.clave, i); SonidosNavegacion.mover() } } },
                    alArrastrar = remember(f.clave) { { i -> foco.llevar(f.clave, i) } },
                    alPasar = remember(f.clave) { { d ->
                        val j = foco.indice(f.clave) + d
                        if (j in 0 until (foco.filas.firstOrNull { it.clave == f.clave }?.cantidad ?: 0)) { foco.enfocar(f.clave, j); SonidosNavegacion.mover() }
                    } },
                )
                // cerca del final, otra página del catálogo
                LaunchedEffect(f.clave, f.titulos.size, foco.indice(f.clave)) {
                    if (f.clave != FilaSeguir && f.titulos.isNotEmpty() && foco.fila == f.clave && foco.indice(f.clave) >= f.titulos.size - 8) c.motor.masDeFila(f.clave)
                }
            }
        },
        modifier = Modifier.fillMaxSize().padding(top = altoHeroe).clipToBounds(),
    ) { medibles, r ->
        val h = (alto.value * densidad).roundToInt()
        val colocadas = medibles.map { it.measure(Constraints.fixed(r.maxWidth, h)) }
        layout(r.maxWidth, r.maxHeight) {
            val p = corrida.value
            colocadas.forEachIndexed { k, pl ->
                val y = ((4.tv.value + (desde + k - p) * paso.value) * densidad).roundToInt()
                if (y < r.maxHeight && y + h > 0) pl.place(0, y)
            }
        }
    }
}

@Composable
private fun FilaInicio(
    f: FilaCine, v: VistaInicioCine, indice: Int, enfocada: Boolean, abierta: Int, alTocar: (Int) -> Unit, alPasar: (Int) -> Unit, alArrastrar: (Int) -> Unit,
    sagas: List<com.aio.cine.franquicias.PortadaSaga> = emptyList(),
) {
    if (f.clave == FilaSagas) {
        val anchos = remember(sagas.size) { List(sagas.size) { MedidasCine.AnchoPoster } }
        // un clic izquierdo abre el mapa al momento, como A (enfoca y elige); con el dedo, como en las demás filas
        val tocarSaga: (Int) -> Unit = { i ->
            if (!com.aio.entrada.Toque.reciente() && (!enfocada || i != indice)) alTocar(i)
            alTocar(i)
        }
        Column(Modifier.fillMaxWidth()) {
            TituloFila(f.titulo, Modifier.padding(start = MargenCine).offset(y = 8.tv))
            TiraCine(
                anchos, indice, MedidasCine.AltoPoster, Modifier.padding(top = 10.tv), alTocar = tocarSaga, alPasar = alPasar, alArrastrar = alArrastrar,
                clave = { i -> sagas[i].pack.id },
            ) { i, _ -> com.aio.cine.franquicias.TarjetaSaga(sagas[i], enfocada && i == indice) }
        }
        return
    }
    val deCarpetas = f.carpetas.isNotEmpty()
    val anchos = remember(f) {
        if (deCarpetas) f.carpetas.map { it.anchoTarjeta } else f.titulos.map { if (it.apaisado) MedidasCine.AnchoFondo else MedidasCine.AnchoPoster }
    }
    Column(Modifier.fillMaxWidth()) {
        TituloFila(f.titulo, Modifier.padding(start = MargenCine).offset(y = 8.tv), f.complemento)
        TiraCine(
            anchos, indice, MedidasCine.AltoPoster, Modifier.padding(top = 10.tv), abierta = abierta, alTocar = alTocar, alPasar = alPasar, alArrastrar = alArrastrar,
            clave = { i -> if (deCarpetas) f.carpetas[i].id else f.titulos[i].clave },
        ) { i, progreso ->
            if (deCarpetas) TarjetaCarpeta(f.carpetas[i], enfocada && i == indice, f.carpetas[i].anchoTarjeta)
            else {
                val t = f.titulos[i]
                TarjetaTitulo(
                    t, enfocada && i == indice, progreso = progreso, seguir = if (f.clave == FilaSeguir) v.seguirViendo.getOrNull(i) else null,
                    visto = f.clave != FilaSeguir && t.clave in v.vistos,
                )
            }
        }
    }
}

internal val CarpetaCine.anchoTarjeta: Dp get() = when (forma) {
    FormaCarpeta.Poster -> MedidasCine.AnchoPoster
    FormaCarpeta.Apaisada -> MedidasCine.AnchoFondo
    FormaCarpeta.Cuadrada -> MedidasCine.AltoPoster
}

/** Sin filas todavía: cargando, sin complementos (se ofrece Cinemeta) o lo que pasó. */
@Composable
private fun EstadoDelInicio(v: VistaInicioCine, foco: EnfoqueFilas, alElegir: (String, Int) -> Unit) {
    Box(Modifier.fillMaxSize()) {
        when {
            v.ofrecerCinemeta -> Column(Modifier.align(Alignment.Center).widthIn(max = 900.tv), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.tv)) {
                Texto("Aún no tienes complementos", letra(46, FontWeight.Bold), sinCorte = true)
                Texto(
                    "Cine muestra lo que traen tus complementos de Stremio. Cinemeta (oficial) da los catálogos de películas y series; las fuentes para verlas las agregas tú en Complementos.",
                    letra(24, color = Color.White.copy(alpha = 0.7f), interlineado = 34).copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                )
                Row(Modifier.padding(top = 8.tv), horizontalArrangement = Arrangement.spacedBy(20.tv)) {
                    listOf("Instalar Cinemeta", "Ir a Complementos").forEachIndexed { i, t ->
                        ChipVidrio(t, foco.esta(FilaPrimeraVez, i), Modifier.controlRaton(foco, FilaPrimeraVez, i) { alElegir(FilaPrimeraVez, i) }, llenaConFoco = true)
                    }
                }
            }
            v.carga == EstadoCarga.Cargando -> Cargando(Modifier.align(Alignment.Center), 60.tv)
            else -> AvisoVacio("No hay nada que mostrar", v.mensaje ?: "Tus complementos no tienen catálogos para el Inicio.")
        }
    }
}
