package com.aio.menus

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.avisos.EstiloCapa
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.accion
import com.aio.entrada.enfocable
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.CapaFlotante
import com.aio.ui.ColumnaCss
import com.aio.ui.EfectoCapas
import com.aio.ui.FilaCss
import com.aio.ui.ImagenPortada
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.Vidrio
import com.aio.ui.contornoCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.absolutoCss
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.rellenar
import com.aio.ui.sombras
import com.aio.ui.texto
import com.aio.ui.medida

/*
 * Menú rápido (diseno/ilustraciones/MenuRapido.dc.html): un panel de vidrio de 440 a la derecha, encima del juego. Arriba
 * la hora, la fecha y las baterías; el juego abierto (Volver al juego, Cerrar juego) y la canción que suena; después
 * los accesos en filas de 4. Mantener A (o clic largo) pasa a la edición: se mueven, se quitan y se agregan accesos.
 */

/** Un acceso del menú rápido. [chip]: cómo se ve en «Agregar funciones». */
enum class FuncionMenu(val nombre: String, val icono: () -> ImageVector, val chip: String = "+ $nombre") {
    Volumen("Volumen", { AioIconos.Volumen }),
    SalidaAudio("Salida de audio", { AioIconos.Audifonos }),
    Brillo("Brillo", { AioIconos.Brillo }),
    Wifi("Wi‑Fi", { AioIconos.Wifi }),
    Bluetooth("Bluetooth", { AioIconos.Bluetooth }),
    Pantalla("Pantalla", { AioIconos.Monitor }),
    Proyectar("Proyectar", { AioIconos.Transmitir }),
    Rendimiento("Rendimiento", { AioIconos.Procesador }),
    Fps("FPS", { AioIconos.Velocimetro }),
    Captura("Captura", { AioIconos.Camara }),
    Teclado("Teclado", { AioIconos.Teclado }),
    BigPicture("Big Picture", { AioIconos.Tv }),
    ModoEscritorio("Modo escritorio", { AioIconos.Inicio }),
    Avisos("Avisos", { AioIconos.Campana }),
    Musica("Música", { AioIconos.Musica }),
    Energia("Energía", { AioIconos.Apagar }),
    Grabar("Grabar 30 s", { AioIconos.Video }),
    Lupa("Lupa", { AioIconos.Buscar }),
    Lossless("Suavizar 60 FPS", { AioIconos.Rayo }, chip = "+ Suavizar 60 FPS (LS)"),
}

/** Los accesos de fábrica (los de la ilustración, en su orden). */
val AccesosDeFabrica: List<FuncionMenu> = FuncionMenu.entries.take(16)

/** «Volumen,Brillo,…» → la lista (sin repetidos ni nombres que ya no existen). */
fun leerAccesos(texto: String?): List<FuncionMenu> {
    if (texto.isNullOrBlank()) return AccesosDeFabrica
    return texto.split(',').mapNotNull { n -> FuncionMenu.entries.find { it.name == n.trim() } }.distinct()
}

fun escribirAccesos(l: List<FuncionMenu>): String = l.joinToString(",") { it.name }

/** El juego abierto (tarjeta «Jugando ahora»). */
class JuegoMenu(val id: String, val titulo: String, val sesion: String, val color: Color, val portada: String? = null)

/** La canción que suena (o en pausa). */
class MusicaMenu(val titulo: String, val artista: String, val sonando: Boolean, val color: Color, val portada: String? = null)

/** Una fila del panel que se abre debajo de un acceso (salidas de audio, energía…). */
class OpcionPanel(
    val clave: String,
    val texto: String,
    val icono: ImageVector? = null,
    val elegida: Boolean = false,
    /** Texto gris (información, sin acción). */
    val apagada: Boolean = false,
    val accion: (() -> Unit)? = null,
)

/** Un deslizador (volumen, brillo): ←/→ de 5 en 5. */
class Deslizador(val valor: Int, val icono: ImageVector, val alCambiar: (Int) -> Unit)

/** Lo que se ve debajo del acceso abierto. [mas]: «+ 2 salidas más». */
class ContenidoPanel(val opciones: List<OpcionPanel>, val deslizador: Deslizador? = null, val mas: OpcionPanel? = null)

/** Lo de arriba del menú (la hora, las baterías, el juego, la canción). */
class CabeceraMenu(
    val hora: String,
    val fecha: String,
    /** «Batería 82 %» (null: la PC no tiene batería). */
    val bateria: String?,
    /** Hay un control conectado (la pastilla verde). */
    val control: Boolean,
    val juego: JuegoMenu?,
    val musica: MusicaMenu?,
)

/** El estado del menú mientras está abierto (lo que se ve y se elige). */
class EstadoMenuRapido(accesos: List<FuncionMenu> = AccesosDeFabrica) {
    var edicion by mutableStateOf(false)
    val accesos = mutableStateListOf<FuncionMenu>().apply { addAll(accesos) }
    /** El acceso con su panel abierto debajo. */
    var abierto by mutableStateOf<FuncionMenu?>(null)
    /** En la edición: el acceso que se está moviendo. */
    var levantado by mutableStateOf<FuncionMenu?>(null)
    /** Una acción que pide confirmación (se elige otra vez). */
    var confirmar by mutableStateOf<String?>(null)
    /** «Volumen 72 %»: lo que dice cada acceso ahora (null: su nombre). Lo pone quien abre el menú. */
    var etiquetaDe: (FuncionMenu) -> String? = { null }
    /** Encendido (Wi‑Fi, Bluetooth, Big Picture…): el acceso va con el color principal. */
    var activoDe: (FuncionMenu) -> Boolean = { false }
    val mapa = MapaEnfoque()

    /** Lo que se puede agregar en la edición. */
    val disponibles: List<FuncionMenu> get() = FuncionMenu.entries.filter { it !in accesos }

    fun etiqueta(f: FuncionMenu) = etiquetaDe(f) ?: f.nombre

    /** Mueve [f] [paso] lugares (±1 a los lados, ±4 arriba y abajo). */
    fun mover(f: FuncionMenu, paso: Int): Boolean {
        val i = accesos.indexOf(f)
        if (i < 0) return false
        val j = (i + paso).coerceIn(0, accesos.lastIndex)
        if (j == i) return false
        accesos.removeAt(i)
        accesos.add(j, f)
        return true
    }

    fun quitar(f: FuncionMenu) {
        val i = accesos.indexOf(f)
        if (i < 0) return
        accesos.removeAt(i)
        if (levantado == f) levantado = null
        if (abierto == f) abierto = null
        // el enfoque pasa al acceso que quedó en su lugar (o al anterior)
        val siguiente = accesos.getOrNull(i) ?: accesos.getOrNull(i - 1)
        mapa.enfocado = siguiente?.let { "f:${it.name}" } ?: "listo"
    }

    fun agregar(f: FuncionMenu) { if (f !in accesos) accesos.add(f) }
}

/** Lo que hace cada parte del menú (lo pone AIO; en las capturas no hace nada). */
class AccionesMenuRapido(
    /** Un acceso (fuera de la edición): abre su panel o hace lo suyo. */
    val alElegir: (FuncionMenu) -> Unit = {},
    val alVolverAlJuego: () -> Unit = {},
    val alCerrarJuego: () -> Unit = {},
    val alPausarMusica: () -> Unit = {},
    val alSiguienteCancion: () -> Unit = {},
    val alEditar: () -> Unit = {},
    /** «Listo» o B en la edición: se guardan los accesos. */
    val alTerminarEdicion: () -> Unit = {},
)

/** El fondo del panel: degradado de 135° rgba(40,46,62,.55) → rgba(14,17,24,.45) sobre el vidrio. */
private val FondoPanel = degradadoLinealCss(135f, 0f to Color(40, 46, 62).copy(alpha = 0.55f), 1f to Color(14, 17, 24).copy(alpha = 0.45f))

/**
 * El panel del menú rápido (440 de ancho, radio 30, relleno 16 20 0, separación 12). [panel]: lo que va debajo del
 * acceso abierto. Ocupa el alto que le den.
 */
@Composable
fun PanelMenuRapido(
    estado: EstadoMenuRapido,
    cabecera: CabeceraMenu,
    panel: ContenidoPanel?,
    estilo: EstiloCapa,
    modifier: Modifier = Modifier,
    acciones: AccionesMenuRapido = AccionesMenuRapido(),
) {
    val contenido: @Composable () -> Unit = {
        ColumnaCss(Modifier.width(438.dp).fillMaxHeight()) {
            ColumnaCss(
                Modifier.pesoCss().fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 16.dp, start = 20.dp, end = 20.dp, bottom = 12.dp),
                separacion = 12.dp,
            ) {
                Cabecera(cabecera)
                if (estado.edicion) {
                    FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                        Texto("Editando el menú", texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario), sinCorte = true)
                        Boton(
                            Modifier.accion("listo", 12.dp, alElegir = acciones.alTerminarEdicion),
                            fondo = LocalAioTema.current.acento,
                            relleno = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp, horizontal = 14.dp),
                        ) { Texto("Listo", texto(12.sp), sinCorte = true) }
                    }
                } else {
                    cabecera.juego?.let { TarjetaJuego(it, estado.confirmar == "cerrarJuego", acciones) }
                    cabecera.musica?.let { FilaMusica(it, acciones) }
                    FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                        Texto("Menú rápido", texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario), sinCorte = true)
                    }
                }
                Accesos(estado, panel, acciones)
                if (estado.edicion) AgregarFunciones(estado)
            }
            FilaPistas(
                if (estado.edicion) listOf(Pista("A", "Mover / soltar"), Pista("X", "Quitar"), Pista("B", "Listo"))
                else listOf(Pista("A", "Abrir"), Pista("A", "Mantener: editar"), Pista("B", "Cerrar")),
            )
        }
    }
    if (estilo.efecto == EfectoCapas.LiquidGlass) {
        Vidrio(modifier.width(440.dp), radio = 30.dp, nivel = estilo.nivel, fondoPropio = FondoPanel, contenido = contenido)
    } else {
        CapaFlotante(modifier.width(440.dp), estilo.efecto, estilo.nivel, estilo.tinte, radio = 30.dp, contenido = contenido)
    }
}

@Composable
private fun Cabecera(c: CabeceraMenu) {
    FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
        ColumnaCss {
            Texto(c.hora, texto(26.sp, FontWeight.ExtraBold), sinCorte = true)
            Texto(c.fecha, texto(12.sp, color = AioColores.TextoVidrio), sinCorte = true)
        }
        ColumnaCss(alinear = AlinearCss.Fin) {
            c.bateria?.let { Texto(it, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true) }
            if (c.control) FilaCss(
                Modifier.clip(RoundedCornerShape(999.dp)).background(AioColores.Verde.copy(alpha = 0.16f)).padding(vertical = 4.dp, horizontal = 9.dp),
                separacion = 5.dp,
            ) { AioIcono(AioIconos.Juegos, AioColores.Verde, 15.dp) }
        }
    }
}

/** «Jugando ahora»: portada de 44 × 62, nombre, sesión y los dos botones. */
@Composable
private fun TarjetaJuego(j: JuegoMenu, confirmando: Boolean, acciones: AccionesMenuRapido) {
    val acento = LocalAioTema.current.acento
    val forma = RoundedCornerShape(18.dp)
    ColumnaCss(
        Modifier.fillMaxWidth().clip(forma).background(Color.White.copy(alpha = 0.08f)).border(1.dp, Color.White.copy(alpha = 0.1f), forma).padding(13.dp),
        separacion = 10.dp,
    ) {
        FilaCss(separacion = 10.dp) {
            CajaCss(Modifier.size(44.dp, 62.dp).clip(RoundedCornerShape(6.dp)).background(j.color)) {
                j.portada?.let { ImagenPortada(it, Modifier.fillMaxSize()) }
            }
            ColumnaCss {
                Texto("Jugando ahora", texto(12.sp, FontWeight.Bold, AioColores.Verde), sinCorte = true)
                Texto(j.titulo, texto(14.sp, FontWeight.Bold), lineas = 1)
                Texto(j.sesion, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
        }
        FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp) {
            Boton(
                Modifier.pesoCss().accion("volver", 12.dp, alElegir = acciones.alVolverAlJuego),
                fondo = acento, relleno = androidx.compose.foundation.layout.PaddingValues(8.dp), justificar = Justificar.Centro,
            ) { Texto("Volver al juego", texto(14.sp, FontWeight.Bold), sinCorte = true) }
            Boton(
                Modifier.accion("cerrarJuego", 12.dp, alElegir = acciones.alCerrarJuego),
                fondo = if (confirmando) AioColores.Rojo else Color(0xFF3A1F24),
                relleno = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp, horizontal = 12.dp),
            ) { Texto(if (confirmando) "¿Cerrar? Otra vez" else "Cerrar juego", texto(14.sp), sinCorte = true) }
        }
    }
}

/** La canción: portada de 36, título y artista, pausar y siguiente (32 × 32, ícono de 16). */
@Composable
private fun FilaMusica(m: MusicaMenu, acciones: AccionesMenuRapido) {
    FilaCss(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.08f)).padding(vertical = 8.dp, horizontal = 10.dp),
        separacion = 10.dp,
    ) {
        CajaCss(Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)).background(m.color)) {
            m.portada?.let { ImagenPortada(it, Modifier.fillMaxSize()) }
        }
        ColumnaCss(Modifier.pesoCss()) {
            Texto(m.titulo, texto(12.sp, FontWeight.Bold), lineas = 1)
            Texto(m.artista, texto(12.sp, color = AioColores.TextoVidrio), lineas = 1)
        }
        BotonChico(if (m.sonando) AioIconos.Pausa else AioIconos.Reproducir, "pausa", acciones.alPausarMusica)
        BotonChico(AioIconos.Siguiente, "siguiente", acciones.alSiguienteCancion)
    }
}

@Composable
private fun BotonChico(icono: ImageVector, clave: String, alElegir: () -> Unit) {
    CajaCss(
        Modifier.medida("caja", "ib").size(32.dp).accion(clave, 12.dp, alElegir = alElegir).clip(RoundedCornerShape(12.dp)),
        alineacion = Alignment.Center,
    ) { AioIcono(rellenar(icono), AioColores.TextoSecundario, 16.dp) }
}

/**
 * Los accesos en filas de 4 (separación 9) y, debajo de la fila del abierto, su panel. Van todos en un mismo flex que
 * envuelve (cada acceso con su propia identidad): al moverlos en la edición no pierden el enfoque.
 */
@Composable
private fun Accesos(estado: EstadoMenuRapido, panel: ContenidoPanel?, acciones: AccionesMenuRapido) {
    val lista = estado.accesos.toList()
    val abierto = estado.abierto
    val i = if (!estado.edicion && abierto != null && panel != null) lista.indexOf(abierto) else -1
    val finFila = if (i < 0) -1 else minOf(lista.lastIndex, (i / 4) * 4 + 3)
    FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre, envolver = true, separacionFilas = 9.dp) {
        lista.forEachIndexed { n, f ->
            androidx.compose.runtime.key(f) { Acceso(estado, f, n, acciones) }
            if (n == finFila && panel != null) androidx.compose.runtime.key("panel") {
                // flex-basis 100 %: ocupa su propia línea
                PanelAbierto(panel, Modifier.flexCss(base = 398.dp).fillMaxWidth())
            }
        }
    }
}

/** «jig»: en la edición los accesos se mecen ±2.2° (0.26 s de ida y vuelta, cada uno con su retraso). */
private val RetrasosMeneo = listOf(0, 53, 106, 159, 212, 5, 58, 111, 164, 217, 10, 63, 116, 169, 222, 15)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Acceso(estado: EstadoMenuRapido, f: FuncionMenu, indice: Int, acciones: AccionesMenuRapido) {
    val acento = LocalAioTema.current.acento
    val clave = "f:${f.name}"
    val levantado = estado.edicion && estado.levantado == f
    val enfocado = estado.mapa.enfocado == clave
    val activo = estado.activoDe(f) || (!estado.edicion && estado.abierto == f)
    val meneo = if (estado.edicion && !levantado) {
        val t = rememberInfiniteTransition()
        t.animateFloat(
            -2.2f, 2.2f,
            infiniteRepeatable(tween(260, easing = com.aio.ui.EaseInOutCss), RepeatMode.Reverse, StartOffset(RetrasosMeneo[indice % RetrasosMeneo.size])),
        ).value
    } else 0f
    fun elegir() {
        if (!estado.edicion) { acciones.alElegir(f); return }
        // edición: A levanta el acceso y A lo suelta
        estado.levantado = if (estado.levantado == f) null else f
    }
    ColumnaCss(
        Modifier.width(86.dp).graphicsLayer { rotationZ = meneo },
        separacion = 6.dp, alinear = AlinearCss.Centro,
    ) {
        val forma = RoundedCornerShape(16.dp)
        // el botón y su insignia de quitar crecen juntos al levantarlo (transform: scale(1.15))
        CajaCss(Modifier.size(56.dp).graphicsLayer { if (levantado) { scaleX = 1.15f; scaleY = 1.15f } }) {
            Box(
                Modifier
                    .enfocable(estado.mapa, clave, 16.dp, 3.dp, anillo = !estado.edicion) { elegir() }
                    .combinedClickable(
                        remember { MutableInteractionSource() }, null,
                        onLongClick = { if (!estado.edicion) acciones.alEditar() },
                        onClick = { estado.mapa.enfocado = clave; elegir() },
                    )
                    .let { if (levantado) it.sombras(16f, Sombra(Color.Black.copy(alpha = 0.6f), y = 12f, desenfoque = 26f)) else it }
                    .let { if (estado.edicion && (levantado || enfocado)) it.contornoCss(2.dp, acento, 16.dp) else it }
                    .size(56.dp)
                    .clip(forma)
                    .background(if (activo) acento else Color.White.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                AioIcono(f.icono(), Color.White, 25.dp)
            }
            if (estado.edicion) {
                // la insignia roja de quitar: 20 × 20, 7 hacia afuera arriba a la izquierda
                Box(
                    Modifier.absolutoCss(arriba = (-7).dp, izquierda = (-7).dp, ancho = 20.dp, alto = 20.dp).clip(CircleShape).background(AioColores.Rojo)
                        .clickable(remember { MutableInteractionSource() }, null) { estado.quitar(f) },
                    contentAlignment = Alignment.Center,
                ) {
                    AioIcono(com.aio.ui.conGrosor(AioIconos.i101, 3f), Color.White, 14.dp)
                }
            }
        }
        Texto(
            estado.etiqueta(f), texto(11.sp, color = AioColores.TextoSecundario, interlineado = 13.2.sp).copy(textAlign = TextAlign.Center),
        )
    }
}

/** El panel de un acceso abierto: relleno 8, separación 2, radio 16, negro al 28 %. */
@Composable
private fun PanelAbierto(p: ContenidoPanel, modifier: Modifier) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(
        modifier.clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.28f)).padding(8.dp),
        separacion = 2.dp,
    ) {
        p.deslizador?.let { d ->
            FilaCss(
                Modifier.fillMaxWidth().accion("deslizador", 10.dp) { }.padding(vertical = 8.dp, horizontal = 10.dp),
                separacion = 10.dp,
            ) {
                AioIcono(d.icono, AioColores.Texto, 16.dp)
                Box(Modifier.pesoCss().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.16f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(d.valor / 100f).clip(RoundedCornerShape(3.dp)).background(acento))
                }
                Texto("${d.valor} %", texto(12.sp), sinCorte = true)
            }
        }
        for (o in p.opciones) {
            FilaCss(
                Modifier.fillMaxWidth()
                    .let { m -> if (o.accion != null) m.accion("p:${o.clave}", 10.dp, alElegir = o.accion) else m }
                    .clip(RoundedCornerShape(10.dp)).background(if (o.elegida) AioColores.BordeTarjeta else Color.Transparent)
                    .padding(vertical = 8.dp, horizontal = 10.dp),
                separacion = 10.dp,
            ) {
                o.icono?.let { AioIcono(it, if (o.apagada) AioColores.Apagado else AioColores.Texto, 16.dp) }
                Texto(o.texto, texto(12.sp, color = if (o.apagada) AioColores.Apagado else AioColores.Texto), Modifier.pesoCss())
                if (o.elegida) AioIcono(AioIconos.Palomita, AioColores.Texto, 16.dp)
            }
        }
        p.mas?.let { m ->
            Texto(
                m.texto, texto(12.sp, color = AioColores.Apagado),
                Modifier.let { x -> if (m.accion != null) x.accion("p:${m.clave}", 8.dp, alElegir = m.accion) else x }.padding(vertical = 4.dp, horizontal = 10.dp),
                sinCorte = true,
            )
        }
    }
}

/** «Agregar funciones»: lo que no está en el menú, como chips (relleno 5 × 10, 12 px). */
@Composable
private fun AgregarFunciones(estado: EstadoMenuRapido) {
    val disponibles = estado.disponibles
    if (disponibles.isEmpty()) return
    ColumnaCss(separacion = 6.dp) {
        Texto("Agregar funciones", texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario), sinCorte = true)
        FilaCss(Modifier.fillMaxWidth(), separacion = 6.dp, envolver = true) {
            for (f in disponibles) {
                Boton(
                    Modifier.accion("chip:${f.name}", 999.dp) { estado.agregar(f); estado.mapa.enfocado = "f:${f.name}" },
                    forma = RoundedCornerShape(999.dp),
                    relleno = androidx.compose.foundation.layout.PaddingValues(vertical = 5.dp, horizontal = 10.dp),
                    clase = "chip",
                ) { Texto(f.chip, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true) }
            }
        }
    }
}

/**
 * Los botones mientras el menú está abierto (todos se quedan aquí: lo de atrás no se mueve). Fuera de la edición: la
 * cruceta mueve, A (al soltarla) elige y mantener A 0.6 s en un acceso pasa a la edición; ←/→ en un deslizador lo
 * cambian; B cierra el panel abierto o el menú. En la edición: A levanta o suelta, la cruceta mueve lo levantado,
 * X quita y B termina. Vista + Menú (o Alt + Q) cierra.
 */
@Composable
fun ManejarMenuRapido(
    estado: EstadoMenuRapido,
    panel: ContenidoPanel?,
    acciones: AccionesMenuRapido,
    alCerrar: () -> Unit,
) {
    val alcance = androidx.compose.runtime.rememberCoroutineScope()
    val pulsada = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    val usada = remember { booleanArrayOf(false) }
    com.aio.entrada.ManejarEntrada { e ->
        val pulsar = e.tipo == com.aio.entrada.TipoEvento.Pulsar
        val b = e.boton
        val mapa = estado.mapa
        when (b) {
            com.aio.entrada.Boton.Arriba, com.aio.entrada.Boton.Abajo, com.aio.entrada.Boton.Izquierda, com.aio.entrada.Boton.Derecha -> {
                if (!e.baja) return@ManejarEntrada true
                val lev = estado.levantado
                val horizontal = b == com.aio.entrada.Boton.Izquierda || b == com.aio.entrada.Boton.Derecha
                val signo = if (b == com.aio.entrada.Boton.Izquierda || b == com.aio.entrada.Boton.Arriba) -1 else 1
                when {
                    estado.edicion && lev != null -> if (estado.mover(lev, signo * (if (horizontal) 1 else 4))) com.aio.ui.SonidosNavegacion.mover()
                    !estado.edicion && horizontal && mapa.enfocado == "deslizador" && panel?.deslizador != null -> {
                        val d = panel.deslizador
                        d.alCambiar((d.valor + 5 * signo).coerceIn(0, 100))
                    }
                    mapa.mover(b) -> com.aio.ui.SonidosNavegacion.mover()
                }
            }
            com.aio.entrada.Boton.A -> {
                if (estado.edicion) {
                    if (pulsar && mapa.elegir()) com.aio.ui.SonidosNavegacion.elegir()
                } else when (e.tipo) {
                    com.aio.entrada.TipoEvento.Pulsar -> {
                        usada[0] = false
                        pulsada[0]?.cancel()
                        val enAcceso = (mapa.enfocado as? String)?.startsWith("f:") == true
                        pulsada[0] = if (!enAcceso) null else alcance.launch {
                            kotlinx.coroutines.delay(600)
                            usada[0] = true
                            acciones.alEditar()
                        }
                    }
                    com.aio.entrada.TipoEvento.Soltar -> {
                        pulsada[0]?.cancel()
                        pulsada[0] = null
                        if (!usada[0] && mapa.elegir()) com.aio.ui.SonidosNavegacion.elegir()
                        usada[0] = false
                    }
                    else -> {}
                }
            }
            com.aio.entrada.Boton.X -> if (pulsar && estado.edicion) {
                val f = (mapa.enfocado as? String)?.removePrefix("f:")?.let { n -> FuncionMenu.entries.find { it.name == n } }
                if (f != null) estado.quitar(f)
            }
            com.aio.entrada.Boton.B -> if (pulsar) {
                com.aio.ui.SonidosNavegacion.atras()
                when {
                    estado.edicion && estado.levantado != null -> estado.levantado = null
                    estado.edicion -> acciones.alTerminarEdicion()
                    estado.confirmar != null -> estado.confirmar = null
                    estado.abierto != null -> {
                        mapa.enfocado = "f:${estado.abierto!!.name}"
                        estado.abierto = null
                    }
                    else -> alCerrar()
                }
            }
            com.aio.entrada.Boton.MenuRapido -> if (pulsar) {
                if (estado.edicion) acciones.alTerminarEdicion()
                alCerrar()
            }
            else -> {}
        }
        true
    }
}
