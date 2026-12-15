package com.aio.cine

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlinx.coroutines.launch

/** Clave de la fila «Seguir viendo» en el mapa de enfoque. */
internal const val FilaSeguir = "seguir"

/**
 * Inicio de Cine (CineInicio.dc.html): el destacado arriba (fijo) y, debajo, Seguir viendo y los catálogos de tus
 * complementos en filas que se desplazan. A abre la ficha (o reanuda en Seguir viendo), X más acciones.
 */
@Composable
internal fun InicioCine(motor: MotorCine, estado: EstadoCine, mapa: MapaEnfoque) {
    val v = motor.vistaInicio()
    val lista = rememberLazyListState()
    val alcance = rememberCoroutineScope()
    var menu by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<TituloCine?>(null) }
    // las filas: Seguir viendo y los catálogos (el destacado es la fila 1)
    val filas = buildList {
        if (v.seguirViendo.isNotEmpty()) add(FilaSeguir)
        v.filas.forEach { add(it.clave) }
    }
    val enfocada = mapa.enfocado as? EnFila
    val filaActual = enfocada?.let { filas.indexOf(it.fila) + 2 } ?: 1
    fun reanudar(s: SeguirViendoCine) {
        // Configuración › Cine › Seguir viendo › «Al elegir un título»
        if (s.abrirFicha) { estado.abrirFicha(s.titulo); return }
        val ep = s.temporada?.let { t -> EpisodioCine(s.videoId, t, s.episodio ?: 0, s.tituloEpisodio ?: "") }
        estado.abrir(PantallaCine.Fuentes(motor.pedirFuentes(PedidoReproduccion(s.titulo, ep, s.posicionMs.takeIf { it > 0 }))))
    }
    // X: más acciones del título enfocado; abajo/arriba sin nada más que enfocar: se desplaza y vuelve a intentar
    ManejarEntrada(menu == null) { e ->
        if (!e.baja) return@ManejarEntrada false
        when (e.boton) {
            Boton.X -> {
                if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada false
                val f = enfocada ?: return@ManejarEntrada false
                menu = if (f.fila == FilaSeguir) v.seguirViendo.getOrNull(f.i)?.titulo else v.filas.firstOrNull { it.clave == f.fila }?.titulos?.getOrNull(f.i)
                menu != null
            }
            Boton.Abajo, Boton.Arriba -> {
                if (mapa.mover(e.boton)) { com.aio.ui.SonidosNavegacion.mover(); return@ManejarEntrada true }
                if (enfocada == null) return@ManejarEntrada false
                alcance.launch {
                    lista.animateScrollBy(if (e.boton == Boton.Abajo) 300f else -300f)
                    androidx.compose.runtime.withFrameNanos { }
                    if (mapa.mover(e.boton)) com.aio.ui.SonidosNavegacion.mover()
                }
                true
            }
            else -> false
        }
    }
    CajaCss(Modifier.fillMaxSize()) {
        ColumnaCss(Modifier.fillMaxSize()) {
            when {
                v.ofrecerCinemeta -> OfrecerCinemeta(motor, estado)
                v.destacados.isNotEmpty() -> Destacado(v, motor, estado)
            }
            LazyColumn(
                Modifier.pesoCss(1f).fillMaxWidth(),
                state = lista,
                contentPadding = PaddingValues(start = 32.dp, end = 56.dp, top = 8.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp),
            ) {
                var n = 0
                if (v.seguirViendo.isNotEmpty()) {
                    val arriba = 6.dp
                    item(key = "h:$FilaSeguir") {
                        val pos = (mapa.enfocado as? EnFila)?.takeIf { it.fila == FilaSeguir }
                        EncabezadoFila(
                            "Seguir viendo",
                            pos?.let { posicionDe(it.i + 1, v.seguirViendo.size) } ?: AnnotatedString("${v.seguirViendo.size} títulos"),
                            Modifier.padding(top = arriba), derechaFuerte = pos != null,
                        )
                    }
                    item(key = "f:$FilaSeguir") {
                        FilaDesplazable {
                            v.seguirViendo.forEachIndexed { i, s ->
                                val clave = EnFila(FilaSeguir, i)
                                PortadaConAvance(
                                    s.titulo.nombre, s.detalle, s.titulo.colorFondo, clave, mapa.enfocado == clave,
                                    212.dp, 120.dp, s.progreso, s.imagen, desenfocada = s.desenfocar,
                                ) { reanudar(s) }
                            }
                        }
                    }
                    n++
                }
                v.filas.forEachIndexed { fi, f ->
                    val arriba = when (n + fi) { 0 -> 6.dp; 1 -> 2.dp; else -> 0.dp }
                    item(key = "h:${f.clave}") {
                        val pos = (mapa.enfocado as? EnFila)?.takeIf { it.fila == f.clave }
                        EncabezadoFila(
                            f.titulo,
                            pos?.let { posicionDe(it.i + 1, f.total) } ?: AnnotatedString("${f.total} títulos"),
                            Modifier.padding(top = arriba), complemento = f.complemento, derechaFuerte = pos != null,
                        )
                    }
                    item(key = "f:${f.clave}") {
                        FilaDesplazable {
                            f.titulos.forEachIndexed { i, t ->
                                PortadaTitulo(t, EnFila(f.clave, i), mapa) { estado.abrirFicha(t, "Inicio › ${nombreCorto(f.titulo)}") }
                            }
                        }
                    }
                }
                if (v.filas.isEmpty() && v.seguirViendo.isEmpty() && !v.ofrecerCinemeta) item(key = "mensaje") {
                    MensajeCine(if (v.carga == EstadoCarga.Cargando) "Cargando los catálogos de tus complementos…" else v.mensaje ?: "Tus complementos no tienen catálogos para el Inicio.")
                }
            }
        }
        val ubicacion = buildList {
            add("Cine"); add("Inicio")
            when {
                enfocada?.fila == FilaSeguir -> { add("Seguir viendo"); add("${enfocada.i + 1} de ${v.seguirViendo.size}") }
                enfocada != null -> v.filas.firstOrNull { it.clave == enfocada.fila }?.let { f -> add(nombreCorto(f.titulo)); add("${enfocada.i + 1} de ${f.total}") }
                v.destacados.isNotEmpty() -> add("Destacado")
            }
        }
        CapasCine(
            listOf(
                Pista("A", "Abrir"), Pista("X", "Más acciones"), Pista("Y", "Buscar"),
                Pista("LT", "/ RT Pestañas de Cine"), Pista("LB", "/ RB Secciones de AIO"), Pista("B", "Atrás"),
            ),
            ubicacion,
            riel = filaActual to filas.size + 1,
            rielArriba = 360.dp,
        )
        menu?.let { t -> MenuAccionesTitulo(t, motor, estado, alCerrar = { menu = null }) }
    }
}

/** «.rowx»: fila de portadas que se desplaza (relleno 18 14 12 dentro de un margen de −14 a los lados). */
@Composable
internal fun FilaDesplazable(separacion: androidx.compose.ui.unit.Dp = 14.dp, contenido: @Composable () -> Unit) {
    FilaCss(
        Modifier.fillMaxWidth().margenLateral(14.dp).horizontalScroll(rememberScrollState()).padding(start = 14.dp, end = 14.dp, top = 18.dp, bottom = 12.dp),
        separacion = separacion,
        alinear = AlinearCss.Inicio,
        contenido = contenido,
    )
}

/** margin: 0 −[m]: ocupa [m] más de cada lado. */
internal fun Modifier.margenLateral(m: androidx.compose.ui.unit.Dp): Modifier = this.then(
    Modifier.layout { medible, c ->
        val extra = m.roundToPx()
        val p = medible.measure(c.copy(minWidth = c.minWidth + 2 * extra, maxWidth = if (c.hasBoundedWidth) c.maxWidth + 2 * extra else c.maxWidth))
        layout(p.width - 2 * extra, p.height) { p.place(-extra, 0) }
    },
)

/** El destacado (236 de alto, a 32 de los lados, radio 20): imagen o degradado, el texto y los botones. */
@Composable
private fun Destacado(v: VistaInicioCine, motor: MotorCine, estado: EstadoCine) {
    var i by remember { mutableIntStateOf(0) }
    val lista = v.destacados.take(5)
    // pasa solo al siguiente cada 10 s
    LaunchedEffect(lista.size) { while (lista.size > 1) { kotlinx.coroutines.delay(10_000); i = (i + 1) % lista.size } }
    val d = lista[i.coerceAtMost(lista.lastIndex)]
    val enBiblioteca = d.id in v.bibliotecaIds
    CajaCss(
        Modifier.padding(horizontal = 32.dp).fillMaxWidth().height(236.dp).clip(RoundedCornerShape(20.dp))
            .drawBehind { if (d.fondo == null) drawRect(degradadoLinealCss(120f, 0f to Color(0xFF6B4A2E), 0.45f to Color(0xFFB07A3E), 1f to Color(0xFF3A2E1E))) },
    ) {
        d.fondo?.let { com.aio.ui.ImagenPortada(it, Modifier.fillMaxSize()) }
        Box(Modifier.fillMaxSize().drawBehind {
            drawRect(degradadoLinealCss(110f, 0.08f to AioColores.Fondo, 0.55f to AioColores.Fondo.copy(alpha = 0.35f), 1f to AioColores.Fondo.copy(alpha = 0.1f)))
        })
        ColumnaCss(Modifier.absolutoCss(izquierda = 28.dp, arriba = 24.dp).widthIn(max = 560.dp), separacion = 10.dp, alinear = AlinearCss.Inicio) {
            Texto(
                "DESTACADO" + (d.complemento?.let { " · ${it.uppercase()}" } ?: ""),
                texto(12.sp, FontWeight.Bold, Color(0xFFF5C27A), espaciado = 0.6.sp), sinCorte = true,
            )
            Texto(d.nombre, titulo(38.sp, FontWeight.Normal).copy(lineHeight = 38.sp), sinCorte = true)
            val linea = listOfNotNull(d.anio, d.duracion, d.generos.firstOrNull()).joinToString(" · ")
            RenglonConEtiquetas(if (d.calificacion != null && linea.isNotEmpty()) "$linea ·" else linea, texto(12.sp, color = AioColores.TextoVidrio)) {
                d.calificacion?.let { EtiquetaCine("IMDb $it", AioColores.Amarillo, Color.Black) }
            }
            d.descripcion?.let { Texto(it, texto(12.sp, color = AioColores.TextoSecundario), Modifier.widthIn(max = 520.dp)) }
            FilaCss(Modifier.padding(top = 4.dp), separacion = 10.dp) {
                BotonCine("Reproducir", "dest:reproducir", icono = AioIconos.Reproducir, fondo = AioColores.Texto, color = AioColores.Fondo, peso = FontWeight.Bold) {
                    estado.abrir(PantallaCine.Fuentes(motor.pedirFuentes(PedidoReproduccion(d))))
                }
                BotonCine("Ver detalles", "dest:ficha") { estado.abrirFicha(d, "Inicio › Destacado") }
                BotonCine(
                    if (enBiblioteca) "En tu biblioteca" else "Biblioteca", "dest:biblioteca",
                    icono = if (enBiblioteca) AioIconos.Palomita else AioIconos.Mas,
                ) { motor.alternarBiblioteca(d) }
            }
        }
        if (lista.size > 1) FilaCss(Modifier.absolutoCss(derecha = 20.dp, abajo = 16.dp), separacion = 6.dp) {
            lista.indices.forEach { k ->
                Box(Modifier.size(if (k == i) 22.dp else 5.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(if (k == i) Color.White else Color.White.copy(alpha = 0.4f)))
            }
        }
    }
}

/** Sin complementos: en el lugar del destacado, la oferta de instalar Cinemeta (la primera vez). */
@Composable
private fun OfrecerCinemeta(motor: MotorCine, estado: EstadoCine) {
    ColumnaCss(
        Modifier.padding(horizontal = 32.dp).fillMaxWidth().height(236.dp).clip(RoundedCornerShape(20.dp)).background(AioColores.Tarjeta).padding(horizontal = 28.dp, vertical = 24.dp),
        separacion = 10.dp, alinear = AlinearCss.Inicio,
    ) {
        Texto("PRIMEROS PASOS", texto(12.sp, FontWeight.Bold, Color(0xFFF5C27A), espaciado = 0.6.sp), sinCorte = true)
        Texto("Aún no tienes complementos", titulo(38.sp, FontWeight.Normal).copy(lineHeight = 38.sp), sinCorte = true)
        Texto(
            "Cine muestra lo que traen tus complementos de Stremio. Cinemeta (oficial) da los catálogos de películas y series; las fuentes para verlas las agregas tú en Complementos.",
            texto(12.sp, color = AioColores.TextoSecundario), Modifier.widthIn(max = 520.dp),
        )
        FilaCss(Modifier.padding(top = 4.dp), separacion = 10.dp) {
            BotonCine("Instalar Cinemeta", "cinemeta", fondo = AioColores.Texto, color = AioColores.Fondo, peso = FontWeight.Bold) { motor.instalarCinemeta() }
            BotonCine("Ir a Complementos", "irComplementos") { estado.pestana = PestanaCine.Complementos }
        }
    }
}
