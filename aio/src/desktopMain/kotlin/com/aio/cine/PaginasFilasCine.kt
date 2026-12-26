package com.aio.cine

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aio.cine.calendario.FalloFuente
import com.aio.cine.calendario.MotivoFallo
import com.aio.entrada.Boton
import com.aio.entrada.TipoEvento
import com.aio.shell.Pista
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.ImagenAjustada
import com.aio.ui.ImagenPortadaEscalada
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto

/** Una persona: quién es (nacimiento, biografía, foto) y sus películas y series, con cuántas son. */
@Composable
internal fun PaginaPersona(c: ContextoCine, p: PersonaCine, foco: EnfoqueFilas) = PaginaFilas(c, c.motor.vistaPersona(p), foco, conCuenta = true)

/** Una productora o una cadena: su logo y lo más popular, lo mejor calificado y lo más nuevo. */
@Composable
internal fun PaginaCompania(c: ContextoCine, k: CompaniaCine, foco: EnfoqueFilas) = PaginaFilas(c, c.motor.vistaCompania(k), foco)

/** Una carpeta de una colección («Netflix»): una fila por cada uno de sus catálogos. */
@Composable
internal fun PaginaCarpeta(c: ContextoCine, k: PantallaCine.Carpeta, foco: EnfoqueFilas) = PaginaFilas(c, c.motor.vistaCarpeta(k.coleccion, k.carpeta), foco, alFinal = c.motor::masDeFila)

/** Lo que está por estrenarse según TMDB, para agregarlo al calendario (X lo agrega sin salir de aquí). */
@Composable
internal fun PaginaSugerencias(c: ContextoCine, foco: EnfoqueFilas) {
    var intento by remember { mutableStateOf(0) }
    val v by produceState(VistaPaginaCine(EstadoCarga.Cargando, titulo = "Por estrenarse"), intento) {
        value = try {
            val filas = c.calendario.sugerencias()
            VistaPaginaCine(if (filas.isEmpty()) EstadoCarga.Vacio else EstadoCarga.Listo, titulo = "Por estrenarse", linea = "Elige algo para ver su ficha, o agrégalo al calendario con X", filas = filas, mensaje = "TMDB no dio próximos estrenos.")
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            VistaPaginaCine(
                EstadoCarga.Error, titulo = "Por estrenarse",
                mensaje = when ((e as? FalloFuente)?.motivo) {
                    MotivoFallo.ClaveRechazada -> "Las sugerencias salen de TMDB: agrega tu clave en Configuración › Cuentas."
                    MotivoFallo.SinConexion -> "No hay conexión a internet."
                    else -> "TMDB no respondió."
                },
            )
        }
    }
    PaginaFilas(c, v, foco, enX = { t -> c.alternarCalendario(t) }, textoX = "Agregar o quitar del calendario", insignia = { t -> if (c.calendario.sigue(if (t.esSerie) "series" else "movie", t.id)) "En tu calendario" else null })
}

/**
 * Una página con encabezado y filas de pósteres (persona, productora, carpeta, sugerencias), como las de la app de Apple TV:
 * el fondo borroso detrás del encabezado, que se va al bajar a la segunda fila. A abre la ficha y X, más opciones.
 */
@Composable
internal fun PaginaFilas(
    c: ContextoCine, v: VistaPaginaCine, foco: EnfoqueFilas, conCuenta: Boolean = false,
    enX: ((TituloCine) -> Unit)? = null, textoX: String = "Más opciones", insignia: (TituloCine) -> String? = { null }, alFinal: (String) -> Unit = {},
) {
    val filas = remember(v.filas) { v.filas.filter { it.titulos.isNotEmpty() } }
    PonerFilas(foco, remember(filas) { filas.map { FilaFoco(it.clave, it.titulos.size) } })
    var menu by remember { mutableStateOf<OpcionesMenu?>(null) }
    var abajo by remember { mutableStateOf(false) }
    fun titulo(): TituloCine? = filas.firstOrNull { it.clave == foco.fila }?.titulos?.getOrNull(foco.indice(foco.fila ?: ""))
    fun elegir(f: String, i: Int) { filas.firstOrNull { it.clave == f }?.titulos?.getOrNull(i)?.let { c.estado.abrirFicha(it) } }
    ManejarFilas(foco, activa = menu == null, alElegir = ::elegir) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarFilas false
        when (e.boton) {
            Boton.X -> { titulo()?.let { t -> SonidosNavegacion.elegir(); if (enX != null) enX(t) else menu = menuDeTitulo(c, t) }; true }
            else -> false
        }
    }
    val sombra by animateFloatAsState(if (abajo) 1f else 0f, tween(350, easing = MovimientoCine.EaseInOut), label = "sombra")
    Box(Modifier.fillMaxSize().ruedaCine { if (menu == null && foco.mover(it)) SonidosNavegacion.mover() }) {
        FondoEncabezado(v)
        Box(Modifier.fillMaxSize().drawBehind { drawRect(FondoCine.copy(alpha = 0.78f * sombra)) })
        val secciones = buildList {
            add(SeccionPagina("arriba", 0.dp) { EncabezadoPagina(v) })
            filas.forEachIndexed { n, f ->
                add(SeccionPagina(f.clave, if (n == 0) 34.tv else 6.tv) {
                    val i = foco.indice(f.clave)
                    val enfocada = foco.fila == f.clave
                    val anchos = remember(f.titulos.size) { List(f.titulos.size) { MedidasCine.AnchoPoster } }
                    Column(Modifier.fillMaxWidth()) {
                        TituloFila(f.titulo + if (conCuenta) " • ${f.total}" else "", Modifier.padding(start = MargenFilas).offset(y = 8.tv), f.complemento)
                        TiraCine(
                            anchos, i, MedidasCine.AltoPoster, margen = MargenFilas, aire = 28.tv,
                            alTocar = { k -> if (foco.esta(f.clave, k)) { SonidosNavegacion.elegir(); elegir(f.clave, k) } else { foco.enfocar(f.clave, k); SonidosNavegacion.mover() } },
                            alPasar = { d -> foco.enfocar(f.clave, (i + d).coerceIn(0, f.titulos.lastIndex)); SonidosNavegacion.mover() },
                            alArrastrar = { k -> foco.llevar(f.clave, k) },
                            clave = { f.titulos[it].clave },
                        ) { k, _ -> TarjetaTitulo(f.titulos[k].copy(apaisado = false), enfocada && k == i, escala = 1.05f, insignia = insignia(f.titulos[k])) }
                    }
                    LaunchedEffect(i, enfocada, f.titulos.size) { if (enfocada && i >= f.titulos.size - 8) alFinal(f.clave) }
                })
            }
        }
        val segunda = foco.fila != null && foco.fila != filas.firstOrNull()?.clave
        PaginaSecciones(secciones, if (segunda) foco.fila else null, margen = 90.tv, abajo = 130.tv, alBajar = { abajo = it }, seguir = !foco.porRaton, alArrastrar = foco::soltarVista)
        if (filas.isEmpty()) {
            if (v.carga == EstadoCarga.Cargando) Cargando(Modifier.align(Alignment.Center), 60.tv)
            else AvisoVacio(v.mensaje ?: "No hay películas ni series que mostrar.")
        }
        PistasCine(listOfNotNull(Pista("A", "Abrir").takeIf { filas.isNotEmpty() }, Pista("X", textoX).takeIf { filas.isNotEmpty() }, Pista("B", "Atrás")))
        menu?.let { m -> MenuCine(m) { menu = null } }
    }
}

private val MargenFilas = 160.tv

/** El fondo del encabezado: el de su primer título, borroso y cada vez más oscuro hacia abajo. */
@Composable
private fun FondoEncabezado(v: VistaPaginaCine) {
    val arte = v.fondo?.takeIf { it.isNotBlank() }?.let { ArteFondo(it, Color(0xFF2A2F3A)) }
    Box(Modifier.fillMaxWidth().height(520.tv)) {
        if (arte != null) FondoPantalla(arte, desenfoque = { 1f }, conDesenfoque = true)
        Box(Modifier.fillMaxSize().veloIzquierdo().drawBehind {
            drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.35f to FondoCine.copy(alpha = 0.4f), 0.7f to FondoCine.copy(alpha = 0.85f), 1f to FondoCine))
        })
    }
}

@Composable
private fun EncabezadoPagina(v: VistaPaginaCine) {
    Box(Modifier.fillMaxWidth().padding(horizontal = MargenFilas).padding(top = 72.tv).height(320.tv)) {
        Column(Modifier.align(Alignment.BottomStart).padding(end = 260.tv).widthIn(max = 1120.tv), verticalArrangement = Arrangement.spacedBy(12.tv)) {
            v.antetitulo?.takeIf { it.isNotBlank() }?.let { Texto(it, letra(32, FontWeight.Medium, Color.White.copy(alpha = 0.76f)), lineas = 1) }
            if (v.logo != null && v.foto == null && v.antetitulo == null) LogoTitulo(v.logo, v.titulo, 520.tv, 136.tv, 64) else Texto(v.titulo, letra(64, FontWeight.Bold), lineas = 2)
            v.linea?.takeIf { it.isNotBlank() }?.let { Texto(it, letra(26, color = Color.White.copy(alpha = 0.72f)), lineas = 2) }
            v.texto?.takeIf { it.isNotBlank() }?.let { Texto(it, letra(20, color = Color.White.copy(alpha = 0.84f), interlineado = 29), Modifier.padding(top = 4.tv), lineas = 4) }
        }
        when {
            v.foto != null -> Box(Modifier.align(Alignment.BottomEnd).size(200.tv, 280.tv).marcoCine(false, 24.tv, sombra = false).background(Color.White.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
                AioIcono(AioIconos.Usuario, Color.White.copy(alpha = 0.35f), 80.tv)
                if (v.foto.isNotBlank()) ImagenPortadaEscalada(v.foto, 200.tv, 280.tv, Modifier.fillMaxSize())
            }
            // el logo de la productora o la cadena, sobre claro (casi todos son oscuros)
            v.logo != null && v.antetitulo != null -> Box(Modifier.align(Alignment.BottomEnd).size(360.tv, 180.tv).marcoCine(false, 24.tv, sombra = false).background(Color.White.copy(alpha = 0.92f)), contentAlignment = Alignment.Center) {
                ImagenAjustada(v.logo, Modifier.fillMaxSize().padding(30.tv), Alignment.Center)
            }
        }
    }
}
