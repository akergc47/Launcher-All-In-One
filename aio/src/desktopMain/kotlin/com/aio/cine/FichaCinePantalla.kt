package com.aio.cine

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.alinearCss
import com.aio.ui.conGrosor
import com.aio.ui.degradadoLinealCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/** Pestañas de la ficha (LT/RT). */
internal enum class PestanaFicha(val titulo: String) {
    Episodios("Episodios"), Reparto("Reparto"), MasComoEsto("Más como esto"), Detalles("Detalles"), Trailers("Tráilers"), Comentarios("Comentarios")
}

/** Fila de episodios en el mapa de enfoque. */
internal const val FilaEpisodios = "ep"

/**
 * La ficha de un título (CineFicha.dc.html): el fondo desde arriba de la ventana, la ruta, el nombre, la línea con
 * las calificaciones, la descripción y los botones; abajo las pestañas de la ficha (LT/RT) con los episodios de la
 * temporada (LB/RB) y el reparto, más como esto, detalles, tráilers y comentarios (si conectas Trakt).
 */
@Composable
internal fun FichaTituloCine(motor: MotorCine, estado: EstadoCine, p: PantallaCine.Ficha, mapa: MapaEnfoque) {
    val v = motor.vistaFicha(p.tipo, p.id)
    val f = v.ficha
    val arriba = LocalArribaContenidoCine.current
    if (f == null) {
        CajaCss(Modifier.fillMaxSize()) {
            MensajeCine(if (v.carga == EstadoCarga.Cargando) "Cargando ${p.nombre ?: "la ficha"}…" else v.mensaje ?: "No se pudo cargar la ficha.")
            CapasCine(listOf(Pista("B", "Atrás")), listOfNotNull("Cine", p.nombre))
        }
        return
    }
    val t = f.titulo
    val clave = "${p.tipo}:${p.id}"
    val acento = LocalAioTema.current.acento
    val pestanas = PestanaFicha.entries.filter {
        when (it) {
            PestanaFicha.Episodios -> f.episodios.isNotEmpty()
            PestanaFicha.Reparto -> f.reparto.isNotEmpty()
            PestanaFicha.MasComoEsto -> f.masComoEsto.isNotEmpty()
            PestanaFicha.Trailers -> f.trailers.isNotEmpty()
            // Configuración › Cine › Pantalla meta puede quitarlas
            PestanaFicha.Detalles -> f.conDetalles
            PestanaFicha.Comentarios -> f.conComentarios
        }
    }.ifEmpty { listOf(PestanaFicha.Detalles) }
    var pestana by remember(clave) { mutableStateOf(pestanas.first()) }
    var menu by remember { mutableStateOf(false) }
    // la temporada elegida (LB/RB); de entrada la de «Reanudar» o la primera
    val temporada = estado.temporadas[clave]?.let { i -> f.temporadas.getOrNull(i.coerceAtMost(f.temporadas.lastIndex)) }
        ?: f.reanudar?.temporada ?: f.temporadas.firstOrNull()
    LaunchedEffect(clave, f.temporadas) {
        if (estado.temporadas[clave] == null && f.temporadas.isNotEmpty()) estado.temporadas[clave] = f.temporadas.indexOf(temporada).coerceAtLeast(0)
    }
    val episodios = f.episodios.filter { it.temporada == temporada }
    val totalTemporada = temporada?.let { f.episodiosEnTemporada[it] } ?: episodios.size
    val enfocado = mapa.enfocado
    val epEnfocado = (enfocado as? EnFila)?.takeIf { it.fila == FilaEpisodios }?.let { episodios.getOrNull(it.i) }
    fun reproducir(ep: EpisodioCine?, reanudarMs: Long? = null, elegir: Boolean = false, deCero: Boolean = false) {
        estado.abrir(PantallaCine.Fuentes(motor.pedirFuentes(PedidoReproduccion(t, ep, reanudarMs, desdeElPrincipio = deCero, elegirFuente = elegir))))
    }
    fun reproducirEpisodio(ep: EpisodioCine) {
        val r = f.reanudar?.takeIf { it.videoId == ep.videoId }
        reproducir(ep, r?.posicionMs?.takeIf { it > 0 })
    }
    ManejarEntrada(!menu) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada false
        when (e.boton) {
            Boton.LT, Boton.RT -> {
                val i = pestanas.indexOf(pestana)
                pestana = pestanas[(i + (if (e.boton == Boton.LT) -1 else 1) + pestanas.size) % pestanas.size]
                mapa.enfocado = "fichaTab:${pestana.name}"
                true
            }
            Boton.X -> { motor.alternarVisto(t, epEnfocado); true }
            Boton.Y -> f.trailers.firstOrNull()?.let { motor.reproducirTrailer(it); true } ?: false
            else -> false
        }
    }
    CajaCss(Modifier.fillMaxSize()) {
        // el fondo va desde arriba de la ventana (detrás de la barra y las pestañas)
        Box(Modifier.absolutoCss(arriba = -arriba, izquierda = 0.dp, derecha = 0.dp, abajo = 0.dp)) {
            if (t.fondo == null) Box(Modifier.fillMaxSize().drawBehind {
                drawRect(degradadoLinealCss(120f, 0f to Color(0xFF1E2A1E), 0.4f to Color(0xFF3A4A2E), 0.7f to Color(0xFF5A4A2E), 1f to Color(0xFF2E3A2E)))
            }) else com.aio.ui.ImagenPortada(t.fondo, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().drawBehind {
                drawRect(degradadoLinealCss(180f, 0.4f to AioColores.Fondo.copy(alpha = 0f), 0.78f to AioColores.Fondo))
                drawRect(degradadoLinealCss(90f, 0.3f to AioColores.Fondo, 0.62f to AioColores.Fondo.copy(alpha = 0.55f), 1f to AioColores.Fondo.copy(alpha = 0.2f)))
            })
        }
        ColumnaCss(Modifier.fillMaxSize()) {
            ColumnaCss(Modifier.alinearCss(AlinearCss.Inicio).width(720.dp).padding(start = 32.dp, end = 32.dp, top = 14.dp), separacion = 10.dp) {
                Texto(
                    buildAnnotatedString {
                        append("Cine › " + (p.desde?.let { "$it › " } ?: ""))
                        withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) { append(t.nombre) }
                    },
                    texto(12.sp, color = AioColores.Apagado), sinCorte = true,
                )
                Texto(t.nombre, titulo(44.sp, FontWeight.Normal).copy(lineHeight = 44.sp), sinCorte = true)
                FilaCss(separacion = 8.dp, envolver = true) {
                    if (f.linea.isNotBlank()) Texto(f.linea, texto(12.sp, color = AioColores.TextoVidrio), sinCorte = true)
                    f.calificaciones.forEach { (fuente, valor) ->
                        val (fondo, color) = coloresCalificacion(fuente)
                        EtiquetaCine("${fuente.uppercase().let { if (it == "IMDB") "IMDb" else it }} $valor", fondo, color)
                    }
                    f.fuenteCalificaciones?.let { Texto("calificaciones vía $it", texto(12.sp, color = AioColores.Apagado), sinCorte = true) }
                }
                t.descripcion?.let { Texto(it, texto(12.sp, color = AioColores.TextoSecundario, interlineado = 18.sp), lineas = 3) }
                // como en la ilustración, la fila de botones puede salirse del ancho del encabezado (no se aprietan)
                FilaCss(Modifier.wrapContentWidth(Alignment.Start, unbounded = true).padding(top = 12.dp, bottom = 6.dp), separacion = 10.dp) {
                    val r = f.reanudar
                    val principal = PaddingValues(vertical = 12.dp, horizontal = 18.dp)
                    when {
                        r != null -> BotonCine("Reanudar ${r.detalle}", "ficha:reproducir", icono = AioIconos.Reproducir, fondo = AioColores.Texto, color = AioColores.Fondo, peso = FontWeight.ExtraBold, relleno = principal) {
                            reproducir(f.episodios.firstOrNull { it.videoId == r.videoId } ?: r.temporada?.let { EpisodioCine(r.videoId, it, r.episodio ?: 0, r.tituloEpisodio ?: "") }, r.posicionMs)
                        }
                        t.esSerie && f.episodios.isNotEmpty() -> {
                            val sig = f.episodios.firstOrNull { !it.visto } ?: f.episodios.first()
                            BotonCine("Ver T${sig.temporada} E${sig.episodio}", "ficha:reproducir", icono = AioIconos.Reproducir, fondo = AioColores.Texto, color = AioColores.Fondo, peso = FontWeight.ExtraBold, relleno = principal) { reproducirEpisodio(sig) }
                        }
                        else -> BotonCine("Reproducir", "ficha:reproducir", icono = AioIconos.Reproducir, fondo = AioColores.Texto, color = AioColores.Fondo, peso = FontWeight.ExtraBold, relleno = principal) { reproducir(null) }
                    }
                    if (f.trailers.isNotEmpty()) BotonCine("Tráiler", "ficha:trailer", icono = AioIconos.Cine) { motor.reproducirTrailer(f.trailers.first()) }
                    if (f.enBiblioteca) BotonCine("En tu biblioteca", "ficha:biblioteca", icono = AioIconos.Palomita, fondo = Color(63, 207, 142).copy(alpha = 0.18f), color = AioColores.Verde) { motor.alternarBiblioteca(t) }
                    else BotonCine("Biblioteca", "ficha:biblioteca", icono = AioIconos.Mas) { motor.alternarBiblioteca(t) }
                    BotonCine(if (f.visto) "Visto" else "Marcar visto", "ficha:visto", icono = AioIconos.Ojo) { motor.alternarVisto(t) }
                    BotonCine("Más acciones", "ficha:mas", icono = AioIconos.Lista) { menu = true }
                }
            }
            ColumnaCss(Modifier.fillMaxWidth().pesoCss(1f).verticalScroll(rememberScrollState()).padding(start = 32.dp, end = 32.dp, top = 10.dp), separacion = 6.dp) {
                FilaCss(separacion = 6.dp) {
                    pestanas.forEach { pe ->
                        val texto = if (pe == PestanaFicha.Comentarios) buildAnnotatedString {
                            append("Comentarios ")
                            withStyle(SpanStyle(color = AioColores.Apagado, fontWeight = FontWeight.Normal)) { append("(si conectas Trakt)") }
                        } else AnnotatedString(pe.titulo)
                        ChipCine(texto, pe == pestana, "fichaTab:${pe.name}") { pestana = pe }
                    }
                }
                when (pestana) {
                    PestanaFicha.Episodios -> {
                        FilaCss(Modifier.fillMaxWidth().padding(top = 6.dp), separacion = 6.dp, justificar = Justificar.Entre) {
                            FilaCss(separacion = 6.dp) {
                                f.temporadas.forEachIndexed { i, s ->
                                    ChipCine(AnnotatedString(if (s == 0) "Especiales" else "Temporada $s"), s == temporada, "temporada:$s", fondoElegido = acento, colorElegido = Color.White) {
                                        estado.temporadas[clave] = i
                                    }
                                }
                            }
                            val n = (epEnfocado?.let { episodios.indexOf(it) + 1 }) ?: f.reanudar?.takeIf { it.temporada == temporada }?.episodio
                            val tem = if (temporada == 0) "Especiales" else "Temporada $temporada"
                            if (n != null) Texto(
                                buildAnnotatedString {
                                    append("Episodio $n ")
                                    withStyle(SpanStyle(color = AioColores.Apagado, fontWeight = FontWeight.Medium)) { append("de $totalTemporada · $tem") }
                                },
                                texto(12.sp, FontWeight.Bold), sinCorte = true,
                            ) else Texto("$totalTemporada episodios · $tem", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                        }
                        FilaDesplazable {
                            episodios.forEachIndexed { i, ep ->
                                val k = EnFila(FilaEpisodios, i)
                                val falta = ep.progreso?.let { pr -> ep.duracion?.let { d -> " · faltan ${duracionTexto(kotlin.math.round(d * (1f - pr)).toInt())}" } } ?: ""
                                PortadaConAvance(
                                    "${ep.episodio}. ${ep.titulo}", ep.duracion?.let { duracionTexto(it) + falta }, colorDe(ep.videoId, ep.color),
                                    k, enfocado == k, 236.dp, 134.dp, ep.progreso, ep.miniatura,
                                    insignia = if (ep.visto) ({ InsigniaVisto() }) else null,
                                    desenfocada = ep.desenfocar,
                                ) { reproducirEpisodio(ep) }
                            }
                        }
                        if (f.reparto.isNotEmpty()) {
                            EncabezadoFila(
                                "Reparto", AnnotatedString("Fila 4 · ${f.totalReparto} persona${if (f.totalReparto == 1) "" else "s"}"),
                                Modifier.padding(top = 4.dp),
                            )
                            FilaReparto(f.reparto.take(7), mapa)
                        }
                    }
                    PestanaFicha.Reparto -> {
                        FilaCss(Modifier.padding(top = 6.dp), separacion = 22.dp, envolver = true, separacionFilas = 16.dp) {
                            f.reparto.forEachIndexed { i, pr -> PersonaCirculo(pr, EnPersona(i)) { estado.pestana = PestanaCine.Buscar; estado.busqueda = pr.nombre; estado.irA(PestanaCine.Buscar) } }
                        }
                    }
                    PestanaFicha.MasComoEsto -> FilaDesplazable {
                        f.masComoEsto.forEachIndexed { i, o -> PortadaTitulo(o, EnFila("mas", i), mapa) { estado.abrirFicha(o, t.nombre) } }
                    }
                    PestanaFicha.Detalles -> ColumnaCss(Modifier.padding(top = 10.dp).widthIn(max = 760.dp), separacion = 10.dp) {
                        t.descripcion?.let { Texto(it, texto(14.sp, color = AioColores.TextoSecundario, interlineado = 21.sp)) }
                        (f.detalles.ifEmpty { listOfNotNull(t.anio?.let { "Año" to it }, t.duracion?.let { "Duración" to it }, t.generos.takeIf { it.isNotEmpty() }?.let { "Géneros" to it.joinToString(", ") }) })
                            .forEach { (k, valor) ->
                                FilaCss(separacion = 12.dp, alinear = AlinearCss.Inicio) {
                                    Texto(k, texto(13.sp, FontWeight.Bold, AioColores.Apagado), Modifier.width(120.dp))
                                    Texto(valor, texto(13.sp), Modifier.pesoCss(1f))
                                }
                            }
                    }
                    PestanaFicha.Trailers -> ColumnaCss(Modifier.padding(top = 10.dp), separacion = 8.dp) {
                        f.trailers.forEachIndexed { i, tr ->
                            BotonCine("${tr.tipo} · ${tr.nombre}", "trailer:$i", icono = AioIconos.Reproducir) { motor.reproducirTrailer(tr) }
                        }
                    }
                    PestanaFicha.Comentarios -> {
                        val c = motor.comentarios(p.tipo, p.id)
                        ColumnaCss(Modifier.padding(top = 10.dp).widthIn(max = 900.dp), separacion = 10.dp) {
                            when {
                                c == null -> MensajeCine("Los comentarios vienen de Trakt: conéctalo en Configuración › Cine para verlos.")
                                c.isEmpty() -> MensajeCine("Aún no hay comentarios de este título en Trakt.")
                                else -> c.forEach { com ->
                                    ColumnaCss(Modifier.fillMaxWidth().tarjetaCine().padding(13.dp), separacion = 4.dp) {
                                        Texto(com.autor + (com.calificacion?.let { " · $it/10" } ?: "") + if (com.meGusta > 0) " · ${com.meGusta} me gusta" else "", texto(12.sp, FontWeight.Bold, AioColores.Apagado))
                                        Texto(if (com.spoiler) "Tiene spoilers (se ocultan)." else com.texto, texto(13.sp, color = if (com.spoiler) AioColores.Apagado else AioColores.Texto), lineas = 6)
                                    }
                                }
                            }
                        }
                    }
                }
                Box(Modifier.height(60.dp))
            }
        }
        val filaActual = when {
            enfocado is EnFila && enfocado.fila == FilaEpisodios -> 3
            enfocado is EnPersona -> 4
            enfocado is String && (enfocado.startsWith("fichaTab:") || enfocado.startsWith("temporada:")) -> 2
            else -> 1
        }
        val conReparto = pestana == PestanaFicha.Episodios && f.reparto.isNotEmpty()
        val ubicacion = buildList {
            add("Cine"); add(t.nombre)
            if (epEnfocado != null && temporada != null) { add("${pestana.titulo} · T$temporada"); add("${episodios.indexOf(epEnfocado) + 1} de $totalTemporada") }
            else add(pestana.titulo)
        }
        CapasCine(
            listOfNotNull(
                Pista("A", if (pestana == PestanaFicha.Episodios) "Reproducir episodio" else "Elegir"),
                Pista("X", "Marcar visto"),
                if (f.trailers.isNotEmpty()) Pista("Y", "Tráiler") else null,
                Pista("LT", "/ RT Pestañas de la ficha"),
                if (f.temporadas.size > 1) Pista("LB", "/ RB Temporada") else null,
                Pista("B", "Atrás"),
            ),
            ubicacion,
            riel = filaActual to if (conReparto) 4 else 3,
            rielArriba = 300.dp,
        )
        if (menu) MenuFicha(t, f, motor, estado, alCerrar = { menu = false }) { ep, elegir, deCero -> reproducir(ep, null, elegir, deCero) }
    }
}

/** Visto: insignia verde con la palomita (12, trazo 3). */
@Composable
private fun InsigniaVisto() {
    CajaCss(
        Modifier.medida("caja", "bdg").defaultMinSize(minWidth = 22.dp).height(20.dp).clip(RoundedCornerShape(6.dp)).background(AioColores.Verde).padding(horizontal = 5.dp),
        alineacion = Alignment.Center,
    ) { AioIcono(conGrosor(AioIconos.Palomita, 3f), AioColores.Fondo, 12.dp) }
}

/** El reparto en una fila (separación 22, relleno 10 arriba y abajo). */
@Composable
private fun FilaReparto(personas: List<PersonaCine>, mapa: MapaEnfoque) {
    FilaCss(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), separacion = 22.dp) {
        personas.forEachIndexed { i, pr -> PersonaCirculo(pr, EnPersona(i)) {} }
    }
}

/** «Más acciones» de la ficha: elegir la fuente, ver desde el principio. */
@Composable
private fun MenuFicha(
    t: TituloCine,
    f: FichaCine,
    motor: MotorCine,
    estado: EstadoCine,
    alCerrar: () -> Unit,
    reproducir: (EpisodioCine?, Boolean, Boolean) -> Unit,
) {
    val r = f.reanudar
    val ep = r?.let { x -> f.episodios.firstOrNull { it.videoId == x.videoId } } ?: f.episodios.firstOrNull { !it.visto }
    DialogoCine(t.nombre, "mf:fuente", alCerrar) {
        BotonCine("Elegir fuente", "mf:fuente", Modifier.fillMaxWidth(), icono = AioIconos.Enlace) { alCerrar(); reproducir(ep, true, false) }
        if (r != null) BotonCine("Ver desde el principio", "mf:cero", Modifier.fillMaxWidth(), icono = AioIconos.Reiniciar) { alCerrar(); reproducir(ep, false, true) }
        f.trailers.drop(1).take(3).forEachIndexed { i, tr ->
            BotonCine(tr.nombre, "mf:trailer:$i", Modifier.fillMaxWidth(), icono = AioIconos.Cine) { alCerrar(); motor.reproducirTrailer(tr) }
        }
        BotonCine("Cerrar", "mf:cerrar", Modifier.fillMaxWidth()) { alCerrar() }
    }
}
