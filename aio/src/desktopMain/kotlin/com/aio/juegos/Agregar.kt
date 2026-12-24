package com.aio.juegos

import com.aio.shell.BarraBotones
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.shell.GlifoBoton
import com.aio.shell.Pista
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.cajaCss
import com.aio.ui.flexCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo

/** Un ejecutable encontrado al escanear una carpeta o elegido a mano. */
data class ProgramaAgregar(
    /** El ejecutable completo (también es su identificador). */
    val ruta: String,
    val nombre: String,
    /** «emu.exe». */
    val archivo: String,
    val argumentos: String = "",
    val marcado: Boolean = true,
    /** Instaladores, desinstaladores y similares: salen sin marcar con «· no es un juego». */
    val noEsJuego: Boolean = false,
)

/** Qué imagen se elige: la portada vertical, el fondo o el logo. */
enum class TipoImagen(val titulo: String) { Portada("Portada"), Fondo("Fondo"), Logo("Logo") }

/** Buena: cada imagen se guarda del tamaño en que se usa. Alta: se guarda la original. */
enum class CalidadImagen(val titulo: String) { Buena("Buena"), Alta("Alta") }

/** Lo que dibuja «Agregar juegos». */
data class DatosAgregar(
    val programas: List<ProgramaAgregar> = emptyList(),
    /** La carpeta escaneada («D:\\Juegos\\Emuladores»); null si se eligieron a mano. */
    val carpeta: String? = null,
    val escaneando: Boolean = false,
    /** Las imágenes del juego que se ve, del tipo elegido. */
    val arte: VistaArte = VistaArte(),
    val conLossless: Boolean = false,
)

/** Lo que se elige en «Agregar juegos» mientras está abierto. */
class EstadoAgregar {
    /** El juego que se ve: su nombre, sus argumentos y sus imágenes. */
    var actual by mutableIntStateOf(0)
    var tipo by mutableStateOf(TipoImagen.Portada)

    /** LB / RB: Portada, Fondo o Logo. */
    fun moverTipo(d: Int) { val l = TipoImagen.entries; tipo = l[(tipo.ordinal + d + l.size) % l.size] }
}

class AccionesAgregar(
    val alCancelar: () -> Unit = {},
    val alGuardar: () -> Unit = {},
    val alEscanear: () -> Unit = {},
    val alElegirEjecutable: () -> Unit = {},
    /** A en un juego de la lista. */
    val alElegirPrograma: (Int) -> Unit = {},
    /** Un clic en su casilla. */
    val alMarcar: (Int) -> Unit = {},
    val alCambiarNombre: (String) -> Unit = {},
    val alCambiarArgumentos: (String) -> Unit = {},
    val alElegirImagen: (String) -> Unit = {},
    val alOtrasImagenes: () -> Unit = {},
    val alSubirImagen: () -> Unit = {},
    val alPonerClave: () -> Unit = {},
    val alLossless: () -> Unit = {},
)

private val RojoBoton = Color(0xFF3A1F24)
private val Campo = Color(0xFF0F131A)
private val BordeCampo = Color(0xFF2A3142)

/** El tamaño de cada opción aquí: dos filas de cinco junto a la lista. */
private fun tamanoAqui(t: TipoImagen): Pair<Dp, Dp> = if (t == TipoImagen.Portada) 150.dp to 225.dp else 180.dp to 101.dp

/**
 * «Agregar juegos»: a la izquierda los ejecutables (elegir uno o escanear una carpeta), su nombre y sus argumentos; a la derecha
 * las imágenes del juego que se ve, las mismas de «Cambiar imagen»: se buscan solas por su nombre y salen conforme llegan. La que
 * no se elige es la primera. [pedirNombre]: para llevar el cursor al nombre con Y.
 */
@Composable
fun AgregarJuegos(
    d: DatosAgregar, estado: EstadoAgregar, modifier: Modifier = Modifier, acciones: AccionesAgregar = AccionesAgregar(),
    pedirNombre: androidx.compose.ui.focus.FocusRequester = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() },
) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(modifier) {
        FilaCss(Modifier.padding(start = 32.dp, end = 32.dp, bottom = 12.dp).fillMaxWidth(), separacion = 12.dp) {
            Texto("Agregar juegos", titulo(24.sp), sinCorte = true)
            Texto("Elige el ejecutable, revisa el nombre y escoge sus imágenes.", texto(13.sp, color = AioColores.Apagado), Modifier.flexCss(encoger = 1f, minimo = 0.dp), lineas = 1)
            Spacer(Modifier.pesoCss(1f))
            Boton(Modifier.accion("cancelarTodo", 12.dp, alElegir = acciones.alCancelar), fondo = RojoBoton) { Texto("Cancelar", texto(14.sp), sinCorte = true) }
            val n = d.programas.count { it.marcado }
            Boton(Modifier.accion("guardarTodo", 12.dp, alElegir = acciones.alGuardar), fondo = if (n > 0) acento else AioColores.Boton) {
                Texto(if (n > 1) "Agregar $n juegos a la Biblioteca" else "Agregar a la Biblioteca", texto(14.sp, FontWeight.Bold, if (n > 0) Color.White else AioColores.Apagado), sinCorte = true)
            }
        }
        FilaCss(Modifier.pesoCss(1f).fillMaxWidth().padding(horizontal = 32.dp), separacion = 18.dp, alinear = AlinearCss.Estirar) {
            ColumnaProgramas(d, estado, acciones, acento, pedirNombre)
            ColumnaImagenes(d, estado, acciones, acento)
        }
        BarraBotones(
            listOfNotNull(
                Pista("↑ ↓ ← →", "Moverse"), Pista("A", "Elegir"), Pista("X", "Otras ${SelectorArte.Cuantas} imágenes").takeIf { d.programas.isNotEmpty() }, Pista("Y", "Escribir el nombre").takeIf { d.programas.isNotEmpty() },
                Pista("LB · RB", "Portada / Fondo / Logo").takeIf { d.programas.isNotEmpty() }, Pista("LT · RT", "Pestañas"), Pista("B", "Atrás"),
            ),
        )
    }
}

/** La tarjeta de la izquierda: de dónde salen, la lista y los datos del que se ve. */
@Composable
private fun ColumnaProgramas(d: DatosAgregar, estado: EstadoAgregar, acciones: AccionesAgregar, acento: Color, pedirNombre: androidx.compose.ui.focus.FocusRequester) {
    ColumnaCss(Modifier.flexCss(encoger = 0f).width(350.dp).tarjeta().padding(16.dp), separacion = 12.dp) {
        FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp) {
            Boton(Modifier.pesoCss(1f).accion("elegirExe", 12.dp, alElegir = acciones.alElegirEjecutable), fondo = if (d.programas.isEmpty()) acento else AioColores.Boton, justificar = Justificar.Centro) {
                Texto("Elegir ejecutable", texto(14.sp, FontWeight.Bold), sinCorte = true)
            }
            Boton(Modifier.pesoCss(1f).accion("escanear", 12.dp, alElegir = acciones.alEscanear), justificar = Justificar.Centro) {
                Texto("Escanear carpeta", texto(14.sp), sinCorte = true)
            }
        }
        Texto(resumenProgramas(d), texto(12.sp, color = AioColores.Apagado))
        Box(Modifier.pesoCss(1f).fillMaxWidth()) {
            androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(5.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
                d.programas.forEachIndexed { i, p -> FilaPrograma(p, i, i == estado.actual, acciones, acento) }
            }
        }
        val p = d.programas.getOrNull(estado.actual)
        if (p != null) ColumnaCss(Modifier.fillMaxWidth().lineaArriba().padding(top = 8.dp), separacion = 8.dp) {
            Texto("Nombre (con él se buscan las imágenes)", texto(12.sp, FontWeight.SemiBold, AioColores.TextoSecundario), sinCorte = true)
            CampoAgregar("nombre", p.nombre, "Nombre del juego", acciones.alCambiarNombre, pedirNombre)
            Texto("Argumentos (opcional)", texto(12.sp, FontWeight.SemiBold, AioColores.TextoSecundario), sinCorte = true)
            CampoAgregar("argumentos", p.argumentos, "", acciones.alCambiarArgumentos)
            Boton(Modifier.fillMaxWidth().accion("lossless", 12.dp, alElegir = acciones.alLossless), justificar = Justificar.Centro) {
                Texto("Lossless Scaling: ${if (d.conLossless) "encendido" else "apagado"} →", texto(13.sp), sinCorte = true)
            }
        }
    }
}

/** «Encontramos 3 juegos en D:\Juegos\Emuladores» (la carpeta en blanco). */
private fun resumenProgramas(d: DatosAgregar): AnnotatedString = buildAnnotatedString {
    val n = d.programas.size
    when {
        d.escaneando -> append("Buscando juegos en la carpeta…")
        n == 0 && d.carpeta != null -> {
            append("No encontramos juegos en ")
            withStyle(SpanStyle(color = AioColores.Texto)) { append(d.carpeta) }
        }
        n == 0 -> append("Elige el .exe de un juego o una carpeta con varios.")
        d.carpeta != null -> {
            append("Encontramos $n ${if (n == 1) "juego" else "juegos"} en ")
            withStyle(SpanStyle(color = AioColores.Texto)) { append(d.carpeta) }
        }
        else -> append("Elegiste $n ${if (n == 1) "juego" else "juegos"}")
    }
}

/** Un juego: su casilla (se agrega o no), nombre y archivo. El que se ve lleva fondo y una raya del color principal. */
@Composable
private fun FilaPrograma(p: ProgramaAgregar, i: Int, seVe: Boolean, acciones: AccionesAgregar, acento: Color) {
    FilaCss(
        Modifier.fillMaxWidth().accion("programa:$i", 12.dp) { acciones.alElegirPrograma(i) }
            .clip(RoundedCornerShape(12.dp)).background(if (seVe) Color.White.copy(alpha = 0.1f) else Color.Transparent)
            .drawBehind { if (seVe) drawRect(acento, Offset(0f, size.height * 0.22f), Size(3.dp.toPx(), size.height * 0.56f)) }
            .padding(vertical = 8.dp, horizontal = 12.dp),
        separacion = 10.dp,
    ) {
        Box(Modifier.clicFicha { acciones.alMarcar(i) }) { Casilla(p.marcado, acento) }
        ColumnaCss(Modifier.pesoCss(1f)) {
            Texto(p.nombre.ifBlank { "Sin nombre" }, texto(14.sp, FontWeight.SemiBold, if (p.marcado) AioColores.Texto else AioColores.Apagado), lineas = 1)
            Texto(if (p.noEsJuego) "${p.archivo} · no parece un juego" else p.archivo, texto(12.sp, color = AioColores.Apagado), lineas = 1)
        }
    }
}

/** «.chk»: casilla de 18 (radio 5, borde 1.5); marcada, con el color principal y la palomita blanca de 12. */
@Composable
private fun Casilla(marcada: Boolean, acento: Color) {
    val forma = RoundedCornerShape(5.dp)
    CajaCss(
        Modifier.flexCss(encoger = 0f).size(18.dp)
            .cajaCss(fondo = if (marcada) acento else Color.Transparent, forma = forma, borde = 1.5.dp, colorBorde = if (marcada) acento else AioColores.EstrellaVacia),
        alineacion = Alignment.Center,
    ) {
        if (marcada) {
            Canvas(Modifier.size(12.dp).medida("icon", "icono-039")) {
                val k = size.width / 24f
                val trazo = Path().apply { moveTo(20f * k, 6f * k); lineTo(9f * k, 17f * k); lineTo(4f * k, 12f * k) }
                drawPath(trazo, Color.White, style = Stroke(width = 3f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** «.field»: 40 de alto, radio 10, fondo #0F131A, borde 1 #2A3142, relleno 0 12, letra de 13. */
@Composable
private fun CampoAgregar(clave: String, valor: String, indicacion: String, alCambiar: (String) -> Unit, pedir: androidx.compose.ui.focus.FocusRequester = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }) {
    FilaCss(
        Modifier.fillMaxWidth().accion(clave, 10.dp) { runCatching { pedir.requestFocus() } }
            .height(40.dp).cajaCss(fondo = Campo, radio = 10.dp, borde = 1.dp, colorBorde = BordeCampo).padding(horizontal = 12.dp),
    ) {
        val estilo = texto(13.sp, color = if (valor.isEmpty()) AioColores.Apagado else AioColores.Texto)
        CampoTexto(valor, valor.ifEmpty { indicacion }, estilo, alCambiar, Modifier.pesoCss(1f), pedir)
    }
}

/** La tarjeta de la derecha: portada, fondo y logo del juego que se ve. */
@Composable
private fun ColumnaImagenes(d: DatosAgregar, estado: EstadoAgregar, acciones: AccionesAgregar, acento: Color) {
    val p = d.programas.getOrNull(estado.actual)
    val v = d.arte
    val t = estado.tipo
    ColumnaCss(Modifier.pesoCss(1f).tarjeta().padding(16.dp), separacion = 12.dp) {
        if (p == null) {
            Box(Modifier.pesoCss(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                ColumnaCss(separacion = 10.dp, alinear = AlinearCss.Centro) {
                    AioIcono(AioIconos.Imagen, AioColores.Apagado, 44.dp)
                    Texto("Aquí salen las imágenes de tu juego", titulo(20.sp), sinCorte = true)
                    Texto("Elige su ejecutable y AIO busca su portada, su fondo y su logo en las tiendas, en RetroArch (juegos de consola), en Wikipedia y en SteamGridDB.", texto(13.sp, color = AioColores.Apagado), sinCorte = true)
                }
            }
            return@ColumnaCss
        }
        FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
            Texto(p.nombre.ifBlank { "Sin nombre" }, titulo(20.sp), Modifier.flexCss(encoger = 1f, minimo = 0.dp), lineas = 1)
            FilaCss(separacion = 6.dp) {
                GlifoBoton("LB")
                TipoImagen.entries.forEach { x -> ChipJuegos(x.titulo, t == x, Modifier.accion("tipo:${x.name}", 999.dp) { estado.tipo = x }) }
                GlifoBoton("RB")
            }
        }
        // al pedir otras (o cambiar de tipo) la enfocada se va: el enfoque se queda en las imágenes, no salta a otra parte
        val mapa = com.aio.entrada.LocalMapaEnfoque.current
        androidx.compose.runtime.LaunchedEffect(p.ruta, t, v.buscando, v.opciones.firstOrNull()?.id) {
            if (mapa == null || (v.buscando && v.opciones.isEmpty())) return@LaunchedEffect
            repeat(3) { androidx.compose.runtime.withFrameNanos { } }
            if (mapa.enfocado == null && !mapa.enfocarPrimero { it is String && it.startsWith("arte:") }) mapa.enfocado = "otras"
        }
        val (ancho, alto) = tamanoAqui(t)
        Box(Modifier.pesoCss(1f).fillMaxWidth()) {
            if (v.opciones.isEmpty() && !v.buscando) ColumnaCss(Modifier.padding(top = 40.dp).fillMaxWidth(), separacion = 8.dp, alinear = AlinearCss.Centro) {
                Texto(if (p.nombre.isBlank()) "Falta el nombre" else "No hay ${pluralDe(t)} para elegir", titulo(20.sp), sinCorte = true)
                Texto(v.mensaje ?: "Busca otra vez o usa una imagen tuya.", texto(14.sp, color = AioColores.Apagado), sinCorte = true)
                if (p.nombre.isNotBlank()) Texto("Prueba con el nombre completo del juego, o usa una imagen tuya.", texto(13.sp, color = AioColores.Apagado), sinCorte = true)
            } else RejillaArte(v, t, ancho, alto, if (t == TipoImagen.Portada) 28.dp else 14.dp, if (t == TipoImagen.Portada) 8.dp else 16.dp, Modifier.padding(start = 6.dp, top = 6.dp), marca = "Se usará", alElegir = acciones.alElegirImagen)
        }
        FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp) {
            Boton(Modifier.accion("otras", 12.dp, alElegir = acciones.alOtrasImagenes), fondo = if (v.buscando) AioColores.Boton else acento) {
                GlifoBoton("X")
                Texto(if (v.opciones.isEmpty() && !v.buscando) "Buscar otra vez" else "Buscar otras ${SelectorArte.Cuantas}", texto(14.sp, FontWeight.Bold), sinCorte = true)
            }
            Boton(Modifier.accion("subir", 12.dp, alElegir = acciones.alSubirImagen)) { Texto("Usar una imagen mía", texto(14.sp), sinCorte = true) }
            if (v.faltaClave) Boton(Modifier.accion("ponerClave", 12.dp, alElegir = acciones.alPonerClave)) { Texto("Poner mi clave de SteamGridDB", texto(14.sp), sinCorte = true) }
            val aviso = if (v.buscando) "Buscando ${pluralDe(t)}…" else v.mensaje.takeIf { v.opciones.isNotEmpty() }
            if (aviso != null) Texto(aviso, texto(12.sp, color = AioColores.Apagado), Modifier.pesoCss(1f), lineas = 2)
        }
    }
}

/** «.tog»: 40 × 22, apagado #2A3142 con la bolita de 16 #C9D0DD a la izquierda; encendido, el color principal y blanca. */
@Composable
internal fun Tog(encendido: Boolean, acento: Color) {
    CajaCss(Modifier.flexCss(encoger = 0f).size(40.dp, 22.dp).clip(RoundedCornerShape(999.dp)).background(if (encendido) acento else BordeCampo)) {
        Box(
            Modifier.absolutoCss(arriba = 3.dp, izquierda = if (encendido) 21.dp else 3.dp, ancho = 16.dp, alto = 16.dp)
                .clip(CircleShape).background(if (encendido) Color.White else AioColores.TextoSecundario),
        )
    }
}

/** border-top: 1px #232A39 (el relleno de arriba va aparte). */
private fun Modifier.lineaArriba(): Modifier =
    this.drawBehind { drawRect(AioColores.BordeTarjeta, Offset.Zero, Size(size.width, 1.dp.toPx())) }.padding(top = 1.dp)
