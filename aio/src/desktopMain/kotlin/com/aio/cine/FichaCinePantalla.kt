package com.aio.cine

import com.aio.ui.velo
import com.aio.guias.anclaGuia
import com.aio.guias.Guias
import com.aio.entrada.arrastrarConDedo
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aio.cine.reproductor.ObjetivoFuente
import com.aio.entrada.Boton
import com.aio.entrada.TipoEvento
import com.aio.shell.Pista
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.ImagenAjustada
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import com.aio.ui.rellenar
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Las filas de la ficha en el enfoque. */
internal object FilasFicha {
    const val Acciones = "acciones"
    /** «4K Latino» y «1080p Latino», debajo de los botones. */
    const val Rapidos = "rapidos"
    const val Temporadas = "temporadas"
    const val Episodios = "episodios"
    /** Los mismos dos, para el episodio en el que estás. */
    const val RapidosEpisodio = "rapidosEpisodio"
    const val Guia = "guia"
    /** «Creador y elenco | Tráiler». */
    const val Encabezados = "encabezados"
    const val Reparto = "reparto"
    const val Trailers = "trailers"
    const val Mas = "mas"
    const val Saga = "saga"
    const val Cadenas = "cadenas"
    const val Productoras = "productoras"
    const val Comentarios = "comentarios"
}

/** El margen de la ficha (56 adentro de los 80 de los lados). */
private val MargenFicha = 136.tv
private val AnchoEpisodio = 660.tv
private val AltoEpisodio = 430.tv

/** Un botón de la ficha. */
internal class AccionFicha(val clave: String, val texto: String, val icono: ImageVector, val hacer: () -> Unit)

/** «13 de noviembre de 2022» de una fecha «2022-11-13…»; null si no la trae. */
internal fun fechaLarga(iso: String?): String? = iso?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    ?.format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale("es", "MX")))

internal fun nombreTemporada(t: Int) = if (t == 0) "Especiales" else "Temporada $t"

/**
 * La ficha de una película o serie, como en la app de Apple TV: el fondo a pantalla completa con el logo, los botones (el
 * enfocado se ensancha y dice qué hace), los datos y el póster; al bajar, el fondo se desenfoca y siguen los episodios por
 * temporada, la guía para padres, el reparto y los tráilers, «Más como esto», la saga, las cadenas y productoras y los
 * comentarios de Trakt.
 */
@Composable
internal fun FichaTituloCine(c: ContextoCine, p: PantallaCine.Ficha, foco: EnfoqueFilas) {
    val v = c.motor.vistaFicha(p.tipo, p.id)
    val f = v.ficha
    var abajo by remember { mutableStateOf(false) }
    val borroso by animateFloatAsState(if (abajo) 1f else 0f, tween(350, easing = MovimientoCine.EaseInOut), label = "borroso")
    Box(Modifier.fillMaxSize()) {
        FondoPantalla((f?.titulo ?: p.titulo)?.arteFondo(), desenfoque = { borroso }, conDesenfoque = true)
        Box(Modifier.fillMaxSize().veloIzquierdo().drawBehind {
            // al bajar se oscurece (0.45) y queda una sombra arriba
            if (borroso > 0f) {
                drawRect(Color.Black.copy(alpha = 0.45f * borroso))
                drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.34f * borroso), 1f to Color.Transparent, endY = 72.tv.toPx()), size = size.copy(height = 72.tv.toPx()))
            }
        })
        if (f != null) CuerpoFicha(c, p, f, foco) { abajo = it }
        else {
            if (v.carga == EstadoCarga.Cargando) {
                p.titulo?.let { LogoTitulo(it.logo, it.nombre, 560.tv, 162.tv, 58, Modifier.align(Alignment.CenterStart).padding(start = MargenFicha)) }
                Cargando(Modifier.align(Alignment.Center), 60.tv)
            } else AvisoVacio(p.titulo?.nombre ?: "No se pudo abrir la ficha", v.mensaje ?: "Ninguno de tus complementos tiene sus datos.")
            PistasCine(listOf(Pista("B", "Atrás")))
        }
    }
}

/** Qué se reproduce con el botón principal: el episodio (o la película) y desde dónde. */
internal class Siguiente(val texto: String, val episodio: EpisodioCine?, val desdeMs: Long?)

internal fun siguienteDe(f: FichaCine): Siguiente {
    val r = f.reanudar
    if (r != null) {
        val ep = f.episodios.firstOrNull { it.videoId == r.videoId } ?: r.temporada?.let { EpisodioCine(r.videoId, it, r.episodio ?: 0, r.tituloEpisodio ?: "") }
        return Siguiente(if (ep != null) "Reanudar T${ep.temporada} E${ep.episodio}" else "Reanudar", ep, r.posicionMs.takeIf { it > 0 })
    }
    if (!f.titulo.esSerie || f.episodios.isEmpty()) return Siguiente("Reproducir", null, null)
    val normales = f.episodios.filter { it.temporada > 0 }.ifEmpty { f.episodios }
    // el que sigue al último visto; si no se ha visto ninguno, el primero
    val ultimo = normales.indexOfLast { it.visto }
    val ep = normales.getOrNull(ultimo + 1) ?: normales.first()
    return Siguiente((if (ultimo >= 0 && ultimo < normales.lastIndex) "Siguiente " else "Reproducir ") + "T${ep.temporada} E${ep.episodio}", ep, null)
}

@Composable
private fun CuerpoFicha(c: ContextoCine, p: PantallaCine.Ficha, f: FichaCine, foco: EnfoqueFilas, alBajar: (Boolean) -> Unit) {
    val t = f.titulo
    val clave = "${p.tipo}:${p.id}"
    val siguiente = remember(f) { siguienteDe(f) }
    val temporada = c.estado.temporadas[clave] ?: p.temporada?.takeIf { it in f.temporadas } ?: siguiente.episodio?.temporada?.takeIf { it in f.temporadas } ?: f.temporadas.firstOrNull()
    val episodios = remember(f.episodios, temporada) { f.episodios.filter { it.temporada == temporada } }
    val guia = c.motor.guiaParaPadres(p.tipo, p.id)
    val comentarios = if (f.conComentarios) c.motor.comentarios(p.tipo, p.id).orEmpty() else emptyList()
    val tipoCal = if (t.esSerie) "series" else "movie"
    val enCalendario = c.calendario.sigue(tipoCal, t.id)
    var menu by remember { mutableStateOf<OpcionesMenu?>(null) }
    // las dos calidades y el idioma de Configuración › Cine
    val objetivos = c.motor.eleccion.objetivos
    // «Saga - Rambo»: una portada que abre el mapa de la saga con esta película marcada
    val saga = com.aio.cine.franquicias.rememberSagaDeFicha(c.motor, f)
    fun reproducir(ep: EpisodioCine?, desdeMs: Long? = null, elegir: Boolean = false, deCero: Boolean = false, objetivo: ObjetivoFuente? = null) =
        c.reproducir(PedidoReproduccion(t, ep, desdeMs, desdeElPrincipio = deCero, elegirFuente = elegir, objetivo = objetivo))
    fun verEpisodio(ep: EpisodioCine, objetivo: ObjetivoFuente? = null) = reproducir(ep, f.reanudar?.takeIf { it.videoId == ep.videoId }?.posicionMs?.takeIf { it > 0 }, objetivo = objetivo)
    val acciones = remember(f, enCalendario) {
        listOfNotNull(
            AccionFicha("ver", siguiente.texto, rellenar(AioIconos.Reproducir)) { reproducir(siguiente.episodio, siguiente.desdeMs) },
            AccionFicha("biblioteca", if (f.enBiblioteca) "En la biblioteca" else "Agregar a la biblioteca", if (f.enBiblioteca) AioIconos.Palomita else AioIconos.Mas) { c.motor.alternarBiblioteca(t) },
            AccionFicha("calendario", if (enCalendario) "En tu calendario" else if (t.esSerie) "Seguir en el calendario" else "Agregar al calendario", if (enCalendario) IconosCine.CalendarioListo else IconosCine.CalendarioMas) { c.alternarCalendario(t) },
            AccionFicha("visto", if (f.visto) "Marcar como no visto" else "Marcar como visto", if (f.visto) AioIconos.Ojo else IconosCine.SinVer) { c.motor.alternarVisto(t) },
            f.trailers.firstOrNull()?.let { tr -> AccionFicha("trailer", "Tráiler", IconosCine.Trailer) { c.motor.reproducirTrailer(tr) } },
        )
    }
    val conTrailers = f.trailers.isNotEmpty() && f.reparto.isNotEmpty()
    val enTrailers = f.trailers.isNotEmpty() && (f.reparto.isEmpty() || foco.indice(FilasFicha.Encabezados) == 1)
    val entradaEpisodio = remember(episodios) { episodios.indexOfFirst { it.videoId == siguiente.episodio?.videoId }.coerceAtLeast(0) }
    val filas = listOf(
        FilaFoco(FilasFicha.Acciones, acciones.size),
        FilaFoco(FilasFicha.Rapidos, objetivos.size),
        FilaFoco(FilasFicha.Temporadas, if (f.temporadas.size > 1) f.temporadas.size else 0, entrada = f.temporadas.indexOf(temporada).coerceAtLeast(0), siempreEntrada = true),
        FilaFoco(FilasFicha.Episodios, episodios.size, entrada = entradaEpisodio),
        FilaFoco(FilasFicha.RapidosEpisodio, if (episodios.isEmpty()) 0 else objetivos.size),
        FilaFoco(FilasFicha.Guia, guia.size),
        FilaFoco(FilasFicha.Encabezados, if (conTrailers) 2 else 0),
        FilaFoco(FilasFicha.Reparto, if (enTrailers) 0 else f.reparto.size),
        FilaFoco(FilasFicha.Trailers, if (enTrailers) f.trailers.size else 0),
        FilaFoco(FilasFicha.Mas, f.masComoEsto.size),
        FilaFoco(FilasFicha.Saga, if (saga != null) 1 else 0),
        FilaFoco(FilasFicha.Cadenas, f.cadenas.size),
        FilaFoco(FilasFicha.Productoras, f.productoras.size),
        FilaFoco(FilasFicha.Comentarios, comentarios.size),
    )
    PonerFilas(foco, filas, FilasFicha.Acciones)
    // abierta desde el Calendario: el enfoque empieza en ese episodio
    var enSuEpisodio by remember { mutableStateOf(p.episodio == null) }
    LaunchedEffect(episodios) {
        if (enSuEpisodio) return@LaunchedEffect
        val i = episodios.indexOfFirst { it.temporada == p.temporada && it.episodio == p.episodio }
        if (i >= 0) { enSuEpisodio = true; foco.enfocar(FilasFicha.Episodios, i) }
    }
    fun ponerTemporada(n: Int) {
        val s = f.temporadas.getOrNull(n) ?: return
        c.estado.temporadas[clave] = s
        foco.recordar(FilasFicha.Episodios, 0)
    }
    fun elegir(fila: String, i: Int) {
        when (fila) {
            FilasFicha.Acciones -> acciones.getOrNull(i)?.hacer?.invoke()
            FilasFicha.Rapidos -> objetivos.getOrNull(i)?.let { reproducir(siguiente.episodio, siguiente.desdeMs, objetivo = it) }
            FilasFicha.RapidosEpisodio -> objetivos.getOrNull(i)?.let { o -> episodios.getOrNull(foco.indice(FilasFicha.Episodios))?.let { verEpisodio(it, o) } }
            FilasFicha.Temporadas -> if (f.temporadas.getOrNull(i) == temporada) foco.mover(Boton.Abajo) else ponerTemporada(i)
            FilasFicha.Episodios -> episodios.getOrNull(i)?.let(::verEpisodio)
            FilasFicha.Encabezados -> foco.mover(Boton.Abajo)
            FilasFicha.Reparto -> f.reparto.getOrNull(i)?.let { c.estado.abrir(PantallaCine.Persona(it)) }
            FilasFicha.Trailers -> f.trailers.getOrNull(i)?.let(c.motor::reproducirTrailer)
            FilasFicha.Mas -> f.masComoEsto.getOrNull(i)?.let { c.estado.abrirFicha(it) }
            FilasFicha.Saga -> saga?.let { c.estado.abrir(PantallaCine.Franquicia(it.abrir(), it.aqui)) }
            FilasFicha.Cadenas -> f.cadenas.getOrNull(i)?.takeIf { it.id != null }?.let { c.estado.abrir(PantallaCine.Compania(it)) }
            FilasFicha.Productoras -> f.productoras.getOrNull(i)?.takeIf { it.id != null }?.let { c.estado.abrir(PantallaCine.Compania(it)) }
        }
    }
    fun opciones(): OpcionesMenu? {
        val i = foco.indice(foco.fila ?: return null)
        return when (foco.fila) {
            FilasFicha.Acciones, FilasFicha.Rapidos -> OpcionesMenu(
                t.nombre,
                listOfNotNull(
                    OpcionMenu("Elegir la fuente", AioIconos.Lista) { reproducir(siguiente.episodio, siguiente.desdeMs, elegir = true) },
                    if (siguiente.desdeMs != null) OpcionMenu("Ver desde el principio", AioIconos.Reiniciar) { reproducir(siguiente.episodio, deCero = true) } else null,
                ) + f.trailers.take(4).map { tr -> OpcionMenu(tr.nombre, IconosCine.Trailer) { c.motor.reproducirTrailer(tr) } },
            )
            FilasFicha.Episodios, FilasFicha.RapidosEpisodio -> episodios.getOrNull(foco.indice(FilasFicha.Episodios))?.let { ep -> menuDeEpisodio(c, t, ep, f, episodios, objetivos, { verEpisodio(ep, it) }) { e, ms, elegir, cero -> reproducir(e, ms, elegir, cero) } }
            FilasFicha.Mas -> f.masComoEsto.getOrNull(i)?.let { menuDeTitulo(c, it) }
            else -> null
        }
    }
    ManejarFilas(foco, activa = menu == null, alElegir = ::elegir) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarFilas false
        when (e.boton) {
            Boton.X -> { menu = opciones(); if (menu != null) SonidosNavegacion.elegir(); true }
            Boton.Y -> f.trailers.firstOrNull()?.let { c.motor.reproducirTrailer(it); true } ?: false
            Boton.LB, Boton.RB -> {
                // con los episodios enfocados: la temporada de antes o la que sigue
                if (foco.fila != FilasFicha.Episodios && foco.fila != FilasFicha.RapidosEpisodio && foco.fila != FilasFicha.Temporadas) return@ManejarFilas false
                val n = f.temporadas.indexOf(temporada) + if (e.boton == Boton.LB) -1 else 1
                if (n in f.temporadas.indices) { ponerTemporada(n); SonidosNavegacion.mover() }
                true
            }
            // más abajo, B regresa a los botones; ahí, cierra la ficha
            Boton.B -> if (foco.fila != FilasFicha.Acciones && foco.fila != FilasFicha.Rapidos && p.episodio == null) { foco.enfocar(FilasFicha.Acciones, 0); true } else false
            else -> false
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().ruedaCine { if (menu == null && foco.mover(it)) SonidosNavegacion.mover() }) {
        val altoPantalla = maxHeight
        val secciones = buildList {
            add(SeccionPagina("arriba", 0.dp) { EncabezadoFicha(f, acciones, objetivos, foco, altoPantalla, ::elegir) })
            if (episodios.isNotEmpty()) add(SeccionPagina("episodios", 0.dp) {
                SeccionEpisodios(f, temporada, episodios, objetivos, foco, ::elegir)
            })
            if (guia.isNotEmpty()) add(SeccionPagina("guia", 34.tv) { SeccionGuia(guia, foco) })
            if (f.reparto.isNotEmpty() || f.trailers.isNotEmpty()) add(SeccionPagina("reparto", 40.tv) {
                SeccionReparto(f, foco, conTrailers, enTrailers) { fila, i -> elegir(fila, i) }
            })
            if (f.masComoEsto.isNotEmpty()) add(SeccionPagina("mas", 40.tv) { SeccionTitulos("Más como esto", FilasFicha.Mas, f.masComoEsto, foco) { elegir(FilasFicha.Mas, it) } })
            saga?.let { s -> add(SeccionPagina("saga", 40.tv) { SeccionSaga(s, foco) { elegir(FilasFicha.Saga, 0) } }) }
            if (f.cadenas.isNotEmpty()) add(SeccionPagina("cadenas", 40.tv) { SeccionCompanias("Red", FilasFicha.Cadenas, f.cadenas, foco) { elegir(FilasFicha.Cadenas, it) } })
            if (f.productoras.isNotEmpty()) add(SeccionPagina("productoras", 40.tv) { SeccionCompanias("Producción", FilasFicha.Productoras, f.productoras, foco) { elegir(FilasFicha.Productoras, it) } })
            if (comentarios.isNotEmpty()) add(SeccionPagina("comentarios", 40.tv) { SeccionComentarios(comentarios, foco) })
        }
        PaginaSecciones(secciones, seccionDe(foco.fila), margen = 130.tv, alBajar = alBajar, seguir = !foco.porRaton, alArrastrar = foco::soltarVista)
        PistasCine(
            listOfNotNull(
                Pista("A", when (foco.fila) { FilasFicha.Episodios -> "Reproducir"; FilasFicha.Rapidos, FilasFicha.RapidosEpisodio -> "Reproducir ${objetivos.getOrNull(foco.indice(foco.fila!!))?.nombre.orEmpty()}"; FilasFicha.Temporadas -> "Ver esta temporada"; FilasFicha.Reparto, FilasFicha.Cadenas, FilasFicha.Productoras, FilasFicha.Mas, FilasFicha.Saga -> "Abrir"; else -> "Elegir" })
                    .takeIf { foco.fila != FilasFicha.Guia && foco.fila != FilasFicha.Comentarios },
                Pista("X", "Más opciones").takeIf { foco.fila in setOf(FilasFicha.Acciones, FilasFicha.Rapidos, FilasFicha.Episodios, FilasFicha.RapidosEpisodio, FilasFicha.Mas) },
                Pista("Y", "Tráiler").takeIf { f.trailers.isNotEmpty() },
                Pista("LB", "/ RB Temporada").takeIf { f.temporadas.size > 1 && foco.fila in setOf(FilasFicha.Episodios, FilasFicha.RapidosEpisodio, FilasFicha.Temporadas) },
                Pista("B", "Atrás"),
            ),
        )
        menu?.let { m -> MenuCine(m) { menu = null } }
    }
    // la primera vez que se entra a un título: qué hacen los botones (con las calidades y el idioma que tenga puestos)
    val automatica = c.motor.eleccion.automatica
    com.aio.guias.PedirGuia(remember(objetivos, automatica) { com.aio.guias.Guias.fichaCine(objetivos, automatica) }, lista = menu == null && seccionDe(foco.fila) == null)
}

/** La sección donde está cada fila del enfoque (null: arriba del todo). */
private fun seccionDe(fila: String?): String? = when (fila) {
    null, FilasFicha.Acciones, FilasFicha.Rapidos -> null
    FilasFicha.Temporadas, FilasFicha.Episodios, FilasFicha.RapidosEpisodio -> "episodios"
    FilasFicha.Encabezados, FilasFicha.Reparto, FilasFicha.Trailers -> "reparto"
    else -> fila
}

/** «Más opciones» de un episodio: la fuente, y marcarlo como visto a él, hasta él o a toda la temporada. */
private fun menuDeEpisodio(
    c: ContextoCine, t: TituloCine, ep: EpisodioCine, f: FichaCine, temporada: List<EpisodioCine>,
    objetivos: List<ObjetivoFuente>, rapido: (ObjetivoFuente) -> Unit, reproducir: (EpisodioCine?, Long?, Boolean, Boolean) -> Unit,
): OpcionesMenu {
    val toda = temporada.all { it.visto }
    val hasta = f.episodios.filter { it.temporada > 0 && (it.temporada < ep.temporada || (it.temporada == ep.temporada && it.episodio <= ep.episodio)) }
    return OpcionesMenu(
        "${ep.episodio}. ${ep.titulo}",
        objetivos.map { o -> OpcionMenu("Reproducir ${o.nombre}", rellenar(AioIconos.Reproducir)) { rapido(o) } } + listOf(
            OpcionMenu("Elegir la fuente", AioIconos.Lista) { reproducir(ep, f.reanudar?.takeIf { it.videoId == ep.videoId }?.posicionMs, true, false) },
            OpcionMenu("Ver desde el principio", AioIconos.Reiniciar) { reproducir(ep, null, false, true) },
            OpcionMenu(if (ep.visto) "Marcar como no visto" else "Marcar como visto", if (ep.visto) IconosCine.SinVer else AioIconos.Ojo) { c.motor.alternarVisto(t, ep) },
            OpcionMenu("Marcar como visto hasta aquí", AioIconos.Lista) { c.motor.marcarVistos(t, hasta, true) },
            OpcionMenu(if (toda) "Marcar la temporada como no vista" else "Marcar la temporada como vista", if (toda) IconosCine.SinVer else AioIconos.Ojo) { c.motor.marcarVistos(t, temporada, !toda) },
        ),
        detalle = nombreTemporada(ep.temporada),
    )
}

/** Lo de arriba: el logo, los botones, quién la hizo, la descripción y los datos; a la derecha, el póster. */
@Composable
private fun EncabezadoFicha(f: FichaCine, acciones: List<AccionFicha>, objetivos: List<ObjetivoFuente>, foco: EnfoqueFilas, alto: Dp, alElegir: (String, Int) -> Unit) {
    val t = f.titulo
    Box(Modifier.fillMaxWidth().height(alto)) {
        Column(Modifier.align(Alignment.BottomStart).padding(start = MargenFicha, bottom = 76.tv).widthIn(max = 1060.tv), verticalArrangement = Arrangement.spacedBy(30.tv)) {
            LogoTitulo(t.logo, t.nombre, 560.tv, 162.tv, 58)
            Row(horizontalArrangement = Arrangement.spacedBy(26.tv)) {
                val enFila = foco.fila == FilasFicha.Acciones
                acciones.forEachIndexed { i, a ->
                    BotonFicha(
                        a.texto, a.icono, enFila && foco.indice(FilasFicha.Acciones) == i,
                        (if (i == 0) Modifier.anclaGuia(Guias.AnclaReproducir) else Modifier).controlRaton(foco, FilasFicha.Acciones, i) { alElegir(FilasFicha.Acciones, i) }, principal = i == 0, siempreNombre = i == 0 && !enFila,
                    )
                }
            }
            BotonesRapidos(FilasFicha.Rapidos, objetivos, foco, alElegir, Modifier.anclaGuia(Guias.AnclaRapidos))
            DatosFicha(f)
        }
        val poster = t.poster
        if (!poster.isNullOrBlank()) Box(
            Modifier.align(Alignment.BottomEnd).padding(end = 76.tv, bottom = 76.tv).size(460.tv, 690.tv).marcoCine(false, sombra = false).background(t.colorFondo),
        ) { ImagenPortadaEscalada(poster, 460.tv, 690.tv, Modifier.fillMaxSize()) }
    }
}

/** «4K Latino» y «1080p Latino»: cada uno abre solo la mejor fuente en esa calidad y ese idioma. */
@Composable
private fun BotonesRapidos(fila: String, objetivos: List<ObjetivoFuente>, foco: EnfoqueFilas, alElegir: (String, Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(26.tv)) {
        objetivos.forEachIndexed { i, o ->
            BotonFicha(
                o.nombre, rellenar(AioIconos.Reproducir), foco.esta(fila, i), Modifier.controlRaton(foco, fila, i) { alElegir(fila, i) },
                principal = true, siempreNombre = true,
            )
        }
    }
}

@Composable
private fun DatosFicha(f: FichaCine) {
    val t = f.titulo
    Column(Modifier.widthIn(max = 960.tv)) {
        f.creditos?.let { Texto(it, letra(28, color = Color.White.copy(alpha = 0.72f)), Modifier.padding(bottom = 20.tv), lineas = 1) }
        val cal = t.calificaciones.ifEmpty { t.calificacion?.takeIf { it.isNotBlank() }?.let { listOf("IMDb" to it) } ?: emptyList() }
        if (cal.isNotEmpty()) Box(Modifier.padding(bottom = 22.tv)) { Calificaciones(cal.take(7), 28, 26.tv) }
        t.descripcion?.takeIf { it.isNotBlank() }?.let { Texto(it, letra(30, interlineado = 44), Modifier.padding(bottom = 20.tv), lineas = 4) }
        val uno = (t.generos.take(3) + listOfNotNull(f.fecha ?: t.anio?.takeIf { it.isNotBlank() })).joinToString("  •  ")
        if (uno.isNotEmpty()) Texto(uno, letra(27, FontWeight.Medium, Color.White.copy(alpha = 0.68f)), Modifier.padding(bottom = 14.tv), lineas = 1)
        val estado = insigniaEstado(t.estado)
        val dos = listOfNotNull(duracionCorta(t.duracion), f.pais, f.idioma)
        if (f.clasificacion != null || estado != null || dos.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(14.tv), verticalAlignment = Alignment.CenterVertically) {
            f.clasificacion?.let { RecuadroDato(it, 22, 14 to 6) }
            estado?.let { RecuadroDato(it, 22, 14 to 6) }
            if (dos.isNotEmpty()) Texto((if (f.clasificacion != null || estado != null) "•  " else "") + dos.joinToString("  •  "), letra(24, FontWeight.Medium, Color.White.copy(alpha = 0.88f)), sinCorte = true)
        }
    }
}

/** El título de una sección de la ficha. */
@Composable
private fun TituloSeccion(t: String, modifier: Modifier = Modifier) =
    Texto(t, letra(34, FontWeight.SemiBold, Color.White.copy(alpha = 0.92f)), modifier.padding(start = MargenFicha), sinCorte = true)

/** Cuántos episodios se han visto, las temporadas y los episodios de la elegida. */
@Composable
private fun SeccionEpisodios(f: FichaCine, temporada: Int?, episodios: List<EpisodioCine>, objetivos: List<ObjetivoFuente>, foco: EnfoqueFilas, alElegir: (String, Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        val contados = f.episodios.filter { it.temporada > 0 }
        if (contados.isNotEmpty()) Row(
            Modifier.padding(start = MargenFicha).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 34.tv, vertical = 14.tv),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.tv),
        ) {
            val vistos = contados.count { it.visto }
            Box(Modifier.size(26.tv).clip(CircleShape).background(Color.White.copy(alpha = 0.84f)), contentAlignment = Alignment.Center) { AioIcono(com.aio.ui.conGrosor(AioIconos.Palomita, 3.5f), Color(0xFF3A3F4A), 16.tv) }
            Texto("$vistos/${contados.size} episodios vistos", letra(24, FontWeight.SemiBold, Color.White.copy(alpha = 0.84f)), sinCorte = true)
            Box(Modifier.width(260.tv).height(8.tv).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(vistos.toFloat() / contados.size).clip(CircleShape).background(Color(0xFF1AAE57)))
            }
        }
        Spacer(Modifier.height(26.tv))
        if (f.temporadas.size > 1) {
            val i = if (foco.fila == FilasFicha.Temporadas) foco.indice(FilasFicha.Temporadas) else f.temporadas.indexOf(temporada).coerceAtLeast(0)
            // las pastillas miden lo que dice cada una; la fila solo se corre si no caben
            TiraPildoras(f.temporadas.map(::nombreTemporada), i) { k, t ->
                val aqui = foco.fila == FilasFicha.Temporadas && i == k
                PildoraTemporada(t, elegida = f.temporadas[k] == temporada, enfocada = aqui, Modifier.controlRaton(foco, FilasFicha.Temporadas, k) { alElegir(FilasFicha.Temporadas, k) })
            }
        } else Box(Modifier.padding(start = MargenFicha)) { PildoraTemporada(temporada?.let(::nombreTemporada) ?: "Episodios", elegida = true, enfocada = false, Modifier) }
        val enfocada = foco.fila == FilasFicha.Episodios
        val indice = foco.indice(FilasFicha.Episodios).coerceIn(0, (episodios.size - 1).coerceAtLeast(0))
        val anchos = remember(episodios.size) { List(episodios.size) { AnchoEpisodio } }
        TiraCine(
            anchos, indice, AltoEpisodio, Modifier.padding(top = 4.tv), separacion = 40.tv, margen = MargenFicha, aire = 28.tv,
            alTocar = { i -> if (foco.esta(FilasFicha.Episodios, i)) alElegir(FilasFicha.Episodios, i) else { foco.enfocar(FilasFicha.Episodios, i); SonidosNavegacion.mover() } },
            alPasar = { d -> foco.enfocar(FilasFicha.Episodios, (indice + d).coerceIn(0, episodios.lastIndex)); SonidosNavegacion.mover() },
            alArrastrar = { i -> foco.llevar(FilasFicha.Episodios, i) },
            clave = { episodios[it].videoId },
        ) { i, _ -> TarjetaEpisodio(episodios[i], f.titulo, enfocada && i == indice) }
        episodios.getOrNull(indice)?.let { ep ->
            Row(Modifier.padding(start = MargenFicha, top = 12.tv), horizontalArrangement = Arrangement.spacedBy(30.tv), verticalAlignment = Alignment.CenterVertically) {
                Texto("T${ep.temporada} E${ep.episodio}", letra(32, FontWeight.SemiBold, Color.White.copy(alpha = 0.8f)), sinCorte = true)
                BotonesRapidos(FilasFicha.RapidosEpisodio, objetivos, foco, alElegir)
            }
        }
    }
}

/** Las pastillas de las temporadas: si no caben todas, la fila se corre para que la enfocada se vea. */
@Composable
private fun TiraPildoras(textos: List<String>, indice: Int, pildora: @Composable (Int, String) -> Unit) {
    val lista = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(indice) {
        val v = lista.layoutInfo.visibleItemsInfo
        val fin = lista.layoutInfo.viewportEndOffset
        val it = v.firstOrNull { it.index == indice }
        if (it == null || it.offset < 0 || it.offset + it.size > fin) lista.animateScrollToItem(indice, -200)
    }
    androidx.compose.foundation.lazy.LazyRow(
        Modifier.fillMaxWidth().arrastrarConDedo(lista, Orientation.Horizontal, conRaton = true), state = lista, horizontalArrangement = Arrangement.spacedBy(22.tv), userScrollEnabled = false,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = MargenFicha, end = 96.tv, top = 8.tv, bottom = 8.tv),
    ) { items(textos.size) { pildora(it, textos[it]) } }
}

@Composable
private fun PildoraTemporada(t: String, elegida: Boolean, enfocada: Boolean, modifier: Modifier) {
    val a by animateFloatAsState(if (enfocada) 1f else 0f, MovimientoCine.foco(), label = "temporada")
    val llena = elegida || enfocada
    Box(
        modifier.graphicsLayer { val e = 1f + 0.06f * a; scaleX = e; scaleY = e }.height(70.tv).clip(CircleShape)
            .background(if (enfocada) Color.White else if (elegida) Color.White.copy(alpha = 0.82f) else Color.Black.copy(alpha = 0.25f)).background(Color.White.copy(alpha = if (llena) 0f else 0.14f)).padding(horizontal = 30.tv),
        contentAlignment = Alignment.Center,
    ) { Texto(t, letra(30, FontWeight.SemiBold, if (llena) Color.Black else Color.White.copy(alpha = 0.76f)), sinCorte = true) }
}

/** La tarjeta de un episodio: su cuadro con el número, el nombre, de qué trata, su calificación y su fecha encima. */
@Composable
private fun TarjetaEpisodio(ep: EpisodioCine, serie: TituloCine, enfocada: Boolean) {
    androidx.compose.runtime.SideEffect { MedidorCine.tarjetas++ }
    Box(Modifier.fillMaxSize().marcoCine(enfocada, 24.tv, 1.05f, borde = false).background(colorDe(ep.videoId, ep.color))) {
        val imagen = ep.miniatura?.takeIf { it.isNotBlank() } ?: serie.fondo
        if (!imagen.isNullOrBlank()) ImagenPortadaEscalada(imagen, AnchoEpisodio, AltoEpisodio, Modifier.fillMaxSize().sinAdelantos(ep.desenfocar))
        Box(Modifier.fillMaxSize().velo(0.12f to Color.Transparent, 0.46f to Color.Black.copy(alpha = 0.28f), 0.78f to Color.Black.copy(alpha = 0.78f), 1f to Color.Black.copy(alpha = 0.94f), vertical = true))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 24.tv, end = 24.tv, bottom = if (ep.progreso == null) 24.tv else 44.tv), verticalArrangement = Arrangement.spacedBy(12.tv)) {
            Box(Modifier.clip(CircleShape).background(Color.White.copy(alpha = if (enfocada) 0.24f else 0.16f)).padding(horizontal = 16.tv, vertical = 8.tv)) {
                Texto("EPISODIO ${ep.episodio}", letra(20, FontWeight.Bold), sinCorte = true)
            }
            Texto(ep.titulo.ifBlank { "Episodio ${ep.episodio}" }, letra(30, FontWeight.Bold), lineas = 1)
            ep.descripcion?.takeIf { it.isNotBlank() }?.let { Texto(it, letra(22, color = Color.White.copy(alpha = 0.82f), interlineado = 31), lineas = 3) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ep.calificacion?.let { Calificaciones(listOf("IMDb" to it), 20) } ?: ep.duracion?.let { Texto(duracionCorta(it), letra(20, FontWeight.Medium, Color.White.copy(alpha = 0.7f)), sinCorte = true) }
                Spacer(Modifier.weight(1f))
                Texto(fechaLarga(ep.estreno) ?: "Fecha por confirmar", letra(20, FontWeight.Medium, Color.White.copy(alpha = 0.72f)), sinCorte = true)
            }
        }
        ep.progreso?.let { BarraAvance(it, Modifier.align(Alignment.BottomStart).padding(start = 24.tv, end = 24.tv, bottom = 20.tv)) }
        if (ep.visto) MarcaVisto(Modifier.align(Alignment.TopEnd).padding(18.tv))
    }
}

/** La guía para padres: cada tema con su nivel y su punto de color. */
@Composable
private fun SeccionGuia(avisos: List<AvisoPadresCine>, foco: EnfoqueFilas) {
    Column(verticalArrangement = Arrangement.spacedBy(22.tv)) {
        TituloSeccion("Guía para padres")
        Row(Modifier.padding(start = MargenFicha), horizontalArrangement = Arrangement.spacedBy(14.tv)) {
            avisos.forEachIndexed { i, a ->
                val aqui = foco.esta(FilasFicha.Guia, i)
                val s by animateFloatAsState(if (aqui) 1f else 0f, MovimientoCine.foco(), label = "guia")
                Row(
                    Modifier.graphicsLayer { val e = 1f + 0.04f * s; scaleX = e; scaleY = e }.clip(CircleShape).background(Color.White.copy(alpha = if (aqui) 0.24f else 0.14f))
                        .anilloPildora(1f, 1.dp.takeIf { !aqui } ?: MedidasCine.Contorno).controlRaton(foco, FilasFicha.Guia, i) {}.padding(horizontal = 20.tv, vertical = 10.tv),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.tv),
                ) {
                    Box(Modifier.size(11.tv).clip(CircleShape).background(when (a.nivel) { NivelAviso.Severo -> Color(0xFFF04747); NivelAviso.Moderado -> Color(0xFFF79429); NivelAviso.Leve -> Color(0xFFF2CC38) }))
                    Texto(a.tema, letra(22, FontWeight.SemiBold), sinCorte = true)
                    Texto(a.nivel.titulo, letra(22, color = Color.White.copy(alpha = if (aqui) 0.86f else 0.68f)), sinCorte = true)
                }
            }
        }
    }
}

/** El reparto (con quien la creó o la dirigió primero) o los tráilers: el título de la sección los cambia. */
@Composable
private fun SeccionReparto(f: FichaCine, foco: EnfoqueFilas, conTrailers: Boolean, enTrailers: Boolean, alElegir: (String, Int) -> Unit) {
    val nombre = if (f.reparto.isEmpty()) "Tráilers" else if (f.titulo.esSerie) "Creador y elenco" else "Dirección y elenco"
    Column(verticalArrangement = Arrangement.spacedBy(14.tv)) {
        if (!conTrailers) TituloSeccion(nombre)
        else Row(Modifier.padding(start = MargenFicha), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.tv)) {
            listOf(nombre, if (f.trailers.size == 1) "Tráiler" else "Tráilers").forEachIndexed { i, t ->
                if (i == 1) Texto("|", letra(36, FontWeight.Medium, Color.White.copy(alpha = 0.38f)), sinCorte = true)
                val aqui = foco.esta(FilasFicha.Encabezados, i)
                val claro = aqui || (i == 1) == enTrailers
                Texto(
                    t, letra(36, FontWeight.SemiBold, Color.White.copy(alpha = if (claro) 1f else 0.5f)),
                    Modifier.controlRaton(foco, FilasFicha.Encabezados, i) { alElegir(FilasFicha.Encabezados, i) }.drawBehind { if (aqui) drawRoundRect(Color.White, androidx.compose.ui.geometry.Offset(0f, size.height + 4.tv.toPx()), androidx.compose.ui.geometry.Size(size.width, 4.tv.toPx()), androidx.compose.ui.geometry.CornerRadius(2.tv.toPx())) },
                    sinCorte = true,
                )
            }
        }
        if (enTrailers) {
            val i = foco.indice(FilasFicha.Trailers)
            TiraFicha(FilasFicha.Trailers, f.trailers.size, 480.tv, 270.tv, foco, { alElegir(FilasFicha.Trailers, it) }) { k -> TarjetaTrailer(f.trailers[k], f.titulo, foco.fila == FilasFicha.Trailers && k == i) }
        } else {
            val i = foco.indice(FilasFicha.Reparto)
            TiraFicha(FilasFicha.Reparto, f.reparto.size, 220.tv, 272.tv, foco, { alElegir(FilasFicha.Reparto, it) }, separacion = 58.tv, margen = MargenFicha - 16.tv) { k -> PersonaTarjeta(f.reparto[k], foco.fila == FilasFicha.Reparto && k == i) }
        }
    }
}

/** Una tira de la ficha con tarjetas iguales. */
@Composable
private fun TiraFicha(fila: String, cantidad: Int, ancho: Dp, alto: Dp, foco: EnfoqueFilas, alElegir: (Int) -> Unit, separacion: Dp = MedidasCine.Separacion, margen: Dp = MargenFicha, tarjeta: @Composable (Int) -> Unit) {
    val anchos = remember(cantidad, ancho) { List(cantidad) { ancho } }
    val i = foco.indice(fila)
    TiraCine(
        anchos, i, alto, separacion = separacion, margen = margen, aire = 28.tv,
        alTocar = { k -> if (foco.esta(fila, k)) { SonidosNavegacion.elegir(); alElegir(k) } else { foco.enfocar(fila, k); SonidosNavegacion.mover() } },
        alPasar = { d -> foco.enfocar(fila, (i + d).coerceIn(0, cantidad - 1)); SonidosNavegacion.mover() },
        alArrastrar = { k -> foco.llevar(fila, k) },
    ) { k, _ -> tarjeta(k) }
}

@Composable
private fun TarjetaTrailer(t: TrailerCine, titulo: TituloCine, enfocada: Boolean) {
    Box(Modifier.fillMaxSize().marcoCine(enfocada, escala = 1.05f).background(titulo.colorFondo)) {
        (t.miniatura ?: titulo.fondo)?.takeIf { it.isNotBlank() }?.let { ImagenPortadaEscalada(it, 480.tv, 270.tv, Modifier.fillMaxSize()) }
        Box(Modifier.fillMaxSize().velo(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f), vertical = true))
        Box(Modifier.align(Alignment.Center).size(70.tv).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) { AioIcono(rellenar(AioIconos.Reproducir), Color.White, 30.tv) }
        Column(Modifier.align(Alignment.BottomStart).padding(18.tv)) {
            Texto(t.nombre, letra(22, FontWeight.SemiBold), lineas = 1)
            Texto(t.tipo, letra(18, color = Color.White.copy(alpha = 0.7f)), lineas = 1)
        }
    }
}

@Composable
private fun SeccionTitulos(t: String, fila: String, titulos: List<TituloCine>, foco: EnfoqueFilas, alElegir: (Int) -> Unit) {
    val i = foco.indice(fila)
    Column(verticalArrangement = Arrangement.spacedBy(4.tv)) {
        TituloSeccion(t)
        TiraFicha(fila, titulos.size, MedidasCine.AnchoPoster, MedidasCine.AltoPoster, foco, alElegir) { k ->
            TarjetaTitulo(titulos[k].copy(apaisado = false), foco.fila == fila && k == i, escala = 1.05f)
        }
    }
}

/** La saga de la película: una sola portada, «Saga - Rambo», que abre su mapa. */
@Composable
private fun SeccionSaga(s: com.aio.cine.franquicias.SagaDeFicha, foco: EnfoqueFilas, alElegir: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.tv)) {
        TituloSeccion("La saga completa")
        TiraFicha(FilasFicha.Saga, 1, MedidasCine.AnchoFondo, MedidasCine.AltoPoster, foco, { alElegir() }) {
            Box(Modifier.fillMaxSize().marcoCine(foco.fila == FilasFicha.Saga, escala = 1.05f).background(Color(0xFF1A1A1D))) {
                s.fondo?.let { ImagenPortadaEscalada(it, MedidasCine.AnchoFondo, MedidasCine.AltoPoster, Modifier.fillMaxSize()) }
                Box(Modifier.fillMaxSize().velo(0.25f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.88f), vertical = true))
                Column(Modifier.align(Alignment.BottomStart).padding(24.tv), verticalArrangement = Arrangement.spacedBy(6.tv)) {
                    Texto("Saga - ${s.nombre}", letra(34, FontWeight.Bold), lineas = 2)
                    Texto(listOfNotNull(s.cuenta, s.anios).joinToString(" · "), letra(20, color = Color.White.copy(alpha = 0.75f)), lineas = 1)
                }
            }
        }
    }
}

/** Las cadenas o las productoras: su logo en una tarjeta clara y su nombre debajo. */
@Composable
private fun SeccionCompanias(t: String, fila: String, lista: List<CompaniaCine>, foco: EnfoqueFilas, alElegir: (Int) -> Unit) {
    val i = foco.indice(fila)
    Column(verticalArrangement = Arrangement.spacedBy(4.tv)) {
        TituloSeccion(t)
        TiraFicha(fila, lista.size, 200.tv, 166.tv, foco, alElegir, separacion = 22.tv) { k ->
            val x = lista[k]
            val aqui = foco.fila == fila && k == i
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.tv)) {
                Box(Modifier.size(200.tv, 100.tv).marcoCine(aqui, escala = 1.05f).background(Color.White.copy(alpha = 0.92f)), contentAlignment = Alignment.Center) {
                    if (x.logo.isNullOrBlank()) Texto(x.nombre, letra(20, FontWeight.SemiBold, Color.Black).copy(textAlign = TextAlign.Center), Modifier.padding(12.tv), lineas = 3)
                    else ImagenAjustada(x.logo, Modifier.fillMaxSize().padding(16.tv), Alignment.Center)
                }
                Texto(x.nombre, letra(20, FontWeight.Medium, Color.White.copy(alpha = if (aqui) 1f else 0.78f)).copy(textAlign = TextAlign.Center), Modifier.width(200.tv), lineas = 2)
            }
        }
    }
}

@Composable
private fun SeccionComentarios(lista: List<ComentarioCine>, foco: EnfoqueFilas) {
    val i = foco.indice(FilasFicha.Comentarios)
    Column(verticalArrangement = Arrangement.spacedBy(4.tv)) {
        TituloSeccion("Comentarios de Trakt")
        TiraFicha(FilasFicha.Comentarios, lista.size, 620.tv, 260.tv, foco, {}) { k ->
            val x = lista[k]
            Column(
                Modifier.fillMaxSize().marcoCine(foco.fila == FilasFicha.Comentarios && k == i, 20.tv).background(Color.White.copy(alpha = 0.12f)).padding(24.tv),
                verticalArrangement = Arrangement.spacedBy(10.tv),
            ) {
                Texto(x.autor + (x.calificacion?.let { "  ·  $it/10" } ?: ""), letra(22, FontWeight.Bold), lineas = 1)
                Texto(if (x.spoiler) "Tiene spoilers (se oculta)." else x.texto, letra(20, color = Color.White.copy(alpha = if (x.spoiler) 0.5f else 0.82f), interlineado = 28), lineas = 5)
                if (x.meGusta > 0) Texto("${x.meGusta} me gusta", letra(18, color = Color.White.copy(alpha = 0.55f)), lineas = 1)
            }
        }
    }
}
