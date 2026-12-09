package com.aio.juegos

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.ImagenAjustada
import com.aio.ui.ImagenPortada
import com.aio.ui.Insignia
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.cajaCss
import com.aio.ui.contornoCss
import com.aio.ui.flexCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo

/** Un programa encontrado al escanear una carpeta o elegido a mano. */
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
    /** «Lista» (ya tiene sus imágenes), «Pendiente» (le toca después) o nada. */
    val estado: EstadoPrograma? = null,
)

enum class EstadoPrograma { Lista, Pendiente }

/** Qué imagen se elige: la portada vertical, el fondo o el logo. */
enum class TipoImagen(val titulo: String) { Portada("Portada"), Fondo("Fondo"), Logo("Logo") }

/** Cómo se ven las opciones (Y las cambia). */
enum class VistaImagenes(val titulo: String) { Lista("Lista"), Cuadricula("Cuadrícula"), Mosaico("Mosaico") }

/** Buena: cada imagen se guarda del tamaño en que se usa. Alta: se guarda la original. */
enum class CalidadImagen(val titulo: String) { Buena("Buena"), Alta("Alta") }

/** Una imagen para elegir: su insignia («Auto», «SGDB», «GIF», «HD»), lo que dice abajo y su miniatura. */
data class OpcionImagen(
    val id: String,
    val insignia: String,
    val colorInsignia: Color,
    /** «600×900 · Se adapta bien», «GIF · Recortado a 2:3 automáticamente». */
    val detalle: String,
    /** Color mientras la miniatura se baja (o si no hay). */
    val color: Color,
    val miniatura: String? = null,
)

/** Lo que dibuja Agregar (lo arma quien conoce los programas y las imágenes). */
data class DatosAgregar(
    val programas: List<ProgramaAgregar>,
    /** La carpeta escaneada («D:\Juegos\Emuladores»); null si los programas se eligieron a mano. */
    val carpeta: String?,
    /** «Mi emulador · 1 de 2 en cola»; null antes de buscar portadas. */
    val enCola: String?,
    /** Todas las opciones del tipo elegido (se ven por lotes). */
    val opciones: List<OpcionImagen>,
    /** «48 MB de 200 MB». */
    val cache: String,
    /** Mientras no hay opciones: «Buscando imágenes…» o por qué no hay. */
    val aviso: String? = null,
    /** Hay un programa en curso: se ven «Omitir» y «Guardar y siguiente». */
    val siguiente: Boolean = true,
)

/** Lo que se elige en Agregar mientras está abierto. */
class EstadoAgregar {
    /** El programa cuyo nombre y argumentos se editan. */
    var actual by mutableIntStateOf(0)
    var tipo by mutableStateOf(TipoImagen.Portada)
    var vista by mutableStateOf(VistaImagenes.Cuadricula)
    var calidad by mutableStateOf(CalidadImagen.Buena)
    var lote by mutableIntStateOf(0)
    /** La opción elegida de cada tipo (sin elegir: la primera, «Auto»). */
    var elegidas by mutableStateOf(mapOf<TipoImagen, String>())
    var portadaAnimada by mutableStateOf(true)
    var fondoAnimado by mutableStateOf(false)

    /** Cuántas se ven a la vez: 4 (8 en Mosaico). */
    val porLote: Int get() = if (vista == VistaImagenes.Mosaico) 8 else 4

    fun lotes(total: Int): Int = ((total + porLote - 1) / porLote).coerceAtLeast(1)

    fun elegida(opciones: List<OpcionImagen>): String? = elegidas[tipo]?.takeIf { id -> opciones.any { it.id == id } } ?: opciones.firstOrNull()?.id

    /** Y: Lista → Cuadrícula → Mosaico (el lote vuelve al primero). */
    fun moverVista() {
        vista = VistaImagenes.entries[(vista.ordinal + 1) % VistaImagenes.entries.size]
        lote = 0
    }

    fun moverLote(d: Int, total: Int) {
        val n = lotes(total)
        lote = (lote + d + n) % n
    }

    /** Al pasar al siguiente programa: lo elegido se borra (cada uno tiene sus imágenes). */
    fun reiniciarImagenes() {
        elegidas = emptyMap()
        lote = 0
        tipo = TipoImagen.Portada
    }
}

class AccionesAgregar(
    val alCancelar: () -> Unit = {},
    val alGuardar: () -> Unit = {},
    val alEscanear: () -> Unit = {},
    val alElegirEjecutable: () -> Unit = {},
    val alMarcar: (Int) -> Unit = {},
    val alCambiarNombre: (String) -> Unit = {},
    val alCambiarArgumentos: (String) -> Unit = {},
    val alBuscarPortadas: () -> Unit = {},
    val alSubirImagen: () -> Unit = {},
    val alLiberarEspacio: () -> Unit = {},
    val alLossless: () -> Unit = {},
    val alOmitir: () -> Unit = {},
    val alGuardarYSiguiente: () -> Unit = {},
    /** Cambió algo que decide qué opciones hay (tipo, animadas). */
    val alCambiarOpciones: () -> Unit = {},
)

private val AvisoFondo = Color(0xFFF5A524).copy(alpha = 0.14f)
private val AvisoTexto = Color(0xFFF5E3C2)
private val RojoBoton = Color(0xFF3A1F24)
private val Campo = Color(0xFF0F131A)
private val BordeCampo = Color(0xFF2A3142)
private val VerdeSuave = Color(0xFF3FCF8E).copy(alpha = 0.12f)
private val TextoClaro = Color(0xFFE6E9F0)

/**
 * Agregar apps y elegir imágenes (ilustración JuegosAgregarEditar): el aviso de edición en curso con Cancelar y
 * Guardar; a la izquierda los programas (escanear una carpeta o elegir un ejecutable), su nombre y sus argumentos;
 * a la derecha las imágenes de cada uno, por lotes, en lista, cuadrícula o mosaico; abajo las pistas.
 */
@Composable
fun AgregarJuegos(d: DatosAgregar, estado: EstadoAgregar, modifier: Modifier = Modifier, acciones: AccionesAgregar = AccionesAgregar()) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(modifier) {
        // el aviso: la edición sigue abierta aunque cambies de pestaña
        FilaCss(
            Modifier.padding(start = 32.dp, end = 32.dp, bottom = 10.dp).fillMaxWidth()
                .clip(RoundedCornerShape(12.dp)).background(AvisoFondo).padding(vertical = 8.dp, horizontal = 14.dp),
            separacion = 10.dp,
        ) {
            Texto(
                "Edición en curso: se mantiene abierta al cambiar de pestaña, hasta que elijas Guardar o Cancelar.",
                texto(12.sp, color = AvisoTexto), Modifier.flexCss(encoger = 1f, minimo = 0.dp),
            )
            Spacer(Modifier.pesoCss(1f))
            ChipJuegos("Cancelar", false, Modifier.accion("cancelarTodo", 999.dp, alElegir = acciones.alCancelar), fondo = RojoBoton, color = AioColores.Texto)
            ChipJuegos("Guardar", true, Modifier.accion("guardarTodo", 999.dp, alElegir = acciones.alGuardar))
        }
        FilaCss(Modifier.pesoCss(1f).fillMaxWidth().padding(horizontal = 32.dp), separacion = 18.dp, alinear = AlinearCss.Estirar) {
            ColumnaProgramas(d, estado, acciones, acento)
            ColumnaImagenes(d, estado, acciones, acento)
        }
        FilaPistas(
            listOf(Pista("A", "Elegir"), Pista("X", "Omitir"), Pista("Y", "Ver modo"), Pista("B", "Atrás")),
            separacion = 10.dp,
        )
    }
}

/** La tarjeta de 380 de la izquierda: Agregar apps. */
@Composable
private fun ColumnaProgramas(d: DatosAgregar, estado: EstadoAgregar, acciones: AccionesAgregar, acento: Color) {
    ColumnaCss(Modifier.flexCss(encoger = 0f).width(380.dp).tarjeta().padding(18.dp), separacion = 12.dp) {
        FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
            Texto("Agregar apps", titulo(20.sp), sinCorte = true)
            Texto("Paso 1 de 3", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
        FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp) {
            Boton(Modifier.pesoCss(1f).accion("escanear", 12.dp, alElegir = acciones.alEscanear), fondo = acento, justificar = Justificar.Centro) {
                Texto("Escanear carpeta…", texto(14.sp, FontWeight.Bold), sinCorte = true)
            }
            Boton(Modifier.pesoCss(1f).accion("elegirExe", 12.dp, alElegir = acciones.alElegirEjecutable), justificar = Justificar.Centro) {
                Texto("Elegir ejecutable", texto(14.sp), sinCorte = true)
            }
        }
        Texto(resumenProgramas(d), texto(12.sp, color = AioColores.Apagado))
        ColumnaCss(separacion = 6.dp) {
            d.programas.forEachIndexed { i, p -> FilaPrograma(p, i, estado, acciones, acento) }
        }
        val p = d.programas.getOrNull(estado.actual)
        ColumnaCss(Modifier.fillMaxWidth().lineaArriba().padding(top = 8.dp), separacion = 8.dp) {
            Texto("Nombre", texto(12.sp, FontWeight.SemiBold, AioColores.TextoSecundario), sinCorte = true)
            CampoAgregar("nombre", p?.nombre.orEmpty(), "Nombre del programa", acciones.alCambiarNombre)
            Texto("Argumentos (opcional)", texto(12.sp, FontWeight.SemiBold, AioColores.TextoSecundario), sinCorte = true)
            CampoAgregar("argumentos", p?.argumentos.orEmpty(), "", acciones.alCambiarArgumentos)
        }
        Spacer(Modifier.pesoCss(1f))
        Boton(
            Modifier.fillMaxWidth().accion("buscarPortadas", 12.dp, alElegir = acciones.alBuscarPortadas),
            fondo = acento, justificar = Justificar.Centro, relleno = PaddingValues(12.dp),
        ) {
            Texto("Buscar portadas automáticamente", texto(14.sp, FontWeight.Bold), sinCorte = true)
        }
    }
}

/** «Encontramos 3 programas en D:\Juegos\Emuladores» (la carpeta en blanco). */
private fun resumenProgramas(d: DatosAgregar): AnnotatedString = buildAnnotatedString {
    val n = d.programas.size
    when {
        n == 0 && d.carpeta != null -> {
            append("No encontramos programas en ")
            withStyle(SpanStyle(color = AioColores.Texto)) { append(d.carpeta) }
        }
        n == 0 -> append("Escanea una carpeta o elige un ejecutable.")
        d.carpeta != null -> {
            append("Encontramos $n ${if (n == 1) "programa" else "programas"} en ")
            withStyle(SpanStyle(color = AioColores.Texto)) { append(d.carpeta) }
        }
        else -> append("Elegiste $n ${if (n == 1) "programa" else "programas"}")
    }
}

/** Un programa: casilla, nombre y archivo, y si ya está «Lista» o «Pendiente». Los marcados llevan fondo. */
@Composable
private fun FilaPrograma(p: ProgramaAgregar, i: Int, estado: EstadoAgregar, acciones: AccionesAgregar, acento: Color) {
    FilaCss(
        Modifier.fillMaxWidth()
            .accion("programa:$i", 12.dp) { estado.actual = i; acciones.alMarcar(i) }
            .clip(RoundedCornerShape(12.dp)).background(if (p.marcado) Color.White.copy(alpha = 0.06f) else Color.Transparent)
            .padding(vertical = 8.dp, horizontal = 10.dp),
        separacion = 10.dp,
    ) {
        Casilla(p.marcado, acento)
        ColumnaCss(Modifier.pesoCss(1f)) {
            Texto(p.nombre, texto(14.sp, FontWeight.SemiBold), lineas = 1)
            Texto(if (p.noEsJuego) "${p.archivo} · no es un juego" else p.archivo, texto(12.sp, color = AioColores.Apagado), lineas = 1)
        }
        when (p.estado) {
            EstadoPrograma.Lista -> Texto("Lista", texto(12.sp, color = AioColores.Verde), sinCorte = true)
            EstadoPrograma.Pendiente -> Texto("Pendiente", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            null -> {}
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
private fun CampoAgregar(clave: String, valor: String, indicacion: String, alCambiar: (String) -> Unit) {
    val pedir = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    FilaCss(
        Modifier.fillMaxWidth().accion(clave, 10.dp) { runCatching { pedir.requestFocus() } }
            .height(40.dp).cajaCss(fondo = Campo, radio = 10.dp, borde = 1.dp, colorBorde = BordeCampo).padding(horizontal = 12.dp),
    ) {
        val estilo = texto(13.sp, color = if (valor.isEmpty()) AioColores.Apagado else AioColores.Texto)
        CampoTexto(valor, valor.ifEmpty { indicacion }, estilo, alCambiar, Modifier.pesoCss(1f), pedir)
    }
}

/** La tarjeta de la derecha: Elegir imágenes. */
@Composable
private fun ColumnaImagenes(d: DatosAgregar, estado: EstadoAgregar, acciones: AccionesAgregar, acento: Color) {
    ColumnaCss(Modifier.pesoCss(1f).tarjeta().padding(18.dp), separacion = 14.dp) {
        FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
            ColumnaCss(separacion = 2.dp) {
                Texto("Elegir imágenes", titulo(20.sp), sinCorte = true)
                Texto(d.enCola ?: "Marca tus programas y elige «Buscar portadas automáticamente».", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
            if (d.enCola != null) {
                FilaCss(separacion = 6.dp) {
                    TipoImagen.entries.forEach { t ->
                        ChipJuegos(t.titulo, estado.tipo == t, Modifier.accion("tipo:${t.name}", 999.dp) {
                            if (estado.tipo != t) { estado.tipo = t; estado.lote = 0; acciones.alCambiarOpciones() }
                        })
                    }
                }
            }
        }
        if (d.enCola != null) {
            Controles(d, estado, acciones, acento)
            Opciones(d, estado, acento)
            Animadas(estado, acciones, acento)
        }
        Spacer(Modifier.pesoCss(1f))
        FilaCss(Modifier.fillMaxWidth().lineaArriba().padding(top = 10.dp), justificar = Justificar.Entre) {
            Texto(
                buildAnnotatedString {
                    append("Caché de portadas: ${d.cache} · ")
                    withStyle(SpanStyle(color = AioColores.TextoSecundario, textDecoration = TextDecoration.Underline)) { append("Liberar espacio en Configuración") }
                },
                texto(12.sp, color = AioColores.Apagado),
                Modifier.pesoCss(1f).accion("liberar", 6.dp, alElegir = acciones.alLiberarEspacio),
            )
            FilaCss(separacion = 8.dp) {
                Boton(Modifier.accion("cancelarEdicion", 12.dp, alElegir = acciones.alCancelar), fondo = RojoBoton) {
                    Texto("Cancelar edición", texto(14.sp), sinCorte = true)
                }
                Boton(Modifier.accion("lossless", 12.dp, alElegir = acciones.alLossless)) {
                    Texto("Lossless Scaling para este juego →", texto(14.sp), sinCorte = true)
                }
                if (d.enCola != null && d.siguiente) {
                    Boton(Modifier.accion("omitir", 12.dp, alElegir = acciones.alOmitir)) { Texto("Omitir", texto(14.sp), sinCorte = true) }
                    Boton(Modifier.accion("guardarSiguiente", 12.dp, alElegir = acciones.alGuardarYSiguiente), fondo = acento) {
                        Texto("Guardar y siguiente →", texto(14.sp, FontWeight.Bold), sinCorte = true)
                    }
                }
            }
        }
    }
}

/** Vista (Lista, Cuadrícula, Mosaico), Calidad, «+ Subir GIF», el lote y el aviso del recorte. */
@Composable
private fun Controles(d: DatosAgregar, estado: EstadoAgregar, acciones: AccionesAgregar, acento: Color) {
    FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp, justificar = Justificar.Entre, envolver = true) {
        FilaCss(Modifier.clip(RoundedCornerShape(12.dp)).background(Campo).padding(4.dp), separacion = 4.dp) {
            VistaImagenes.entries.forEach { v ->
                val elegida = estado.vista == v
                ChipJuegos(
                    v.titulo, elegida,
                    Modifier.accion("vista:${v.name}", 999.dp) { estado.vista = v; estado.lote = 0 },
                    fondo = if (elegida) null else Color.Transparent,
                )
            }
        }
        FilaCss(separacion = 10.dp) {
            FilaCss(separacion = 8.dp) {
                Texto("Calidad", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                CalidadImagen.entries.forEach { c ->
                    ChipJuegos(c.titulo, estado.calidad == c, Modifier.accion("calidad:${c.name}", 999.dp) { estado.calidad = c })
                }
            }
            ChipJuegos(
                "+ Subir GIF", false, Modifier.accion("subir", 999.dp, alElegir = acciones.alSubirImagen),
                fondo = acento, color = Color.White, peso = FontWeight.Bold,
            )
        }
    }
    val total = d.opciones.size
    val lotes = estado.lotes(total)
    val desde = estado.lote * estado.porLote
    val viendo = (total - desde).coerceIn(0, estado.porLote)
    FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp, justificar = Justificar.Entre) {
        Texto(
            if (total == 0) "Sin opciones todavía" else "Mostrando $viendo de $total · Lote ${estado.lote + 1} de $lotes",
            texto(12.sp, color = AioColores.Apagado), sinCorte = true,
        )
        FilaCss(separacion = 6.dp) {
            ChipJuegos("‹ Anterior", false, Modifier.accion("anterior", 999.dp) { estado.moverLote(-1, total) })
            Boton(
                Modifier.accion("otras", 12.dp) { estado.moverLote(1, total) },
                fondo = acento, relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp),
            ) {
                Texto("Ver otras ${estado.porLote} ↻", texto(13.sp, FontWeight.Bold), sinCorte = true)
            }
        }
    }
    FilaCss(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(VerdeSuave).padding(vertical = 8.dp, horizontal = 12.dp), separacion = 8.dp) {
        AioIcono(AioIconos.i039, AioColores.Verde, 16.dp)
        Texto("Adaptamos cada imagen a la pantalla donde se usa: recorte inteligente, sin configurar nada.", texto(12.sp, color = TextoClaro))
    }
}

/** Tamaño de cada miniatura según la vista y el tipo de imagen. */
private fun tamanoMiniatura(vista: VistaImagenes, tipo: TipoImagen): Pair<Dp, Dp> = when (vista) {
    VistaImagenes.Cuadricula -> when (tipo) {
        TipoImagen.Portada -> 150.dp to 210.dp
        TipoImagen.Fondo -> 220.dp to 71.dp
        TipoImagen.Logo -> 220.dp to 124.dp
    }
    VistaImagenes.Mosaico -> when (tipo) {
        TipoImagen.Portada -> 100.dp to 140.dp
        TipoImagen.Fondo -> 160.dp to 52.dp
        TipoImagen.Logo -> 160.dp to 90.dp
    }
    VistaImagenes.Lista -> when (tipo) {
        TipoImagen.Portada -> 48.dp to 67.dp
        TipoImagen.Fondo -> 120.dp to 39.dp
        TipoImagen.Logo -> 96.dp to 54.dp
    }
}

/** El lote de opciones: «.thumb» con su insignia, «Opción N» y lo que dice de su tamaño; la elegida con anillo. */
@Composable
private fun Opciones(d: DatosAgregar, estado: EstadoAgregar, acento: Color) {
    if (d.opciones.isEmpty()) {
        Texto(d.aviso ?: "Buscando imágenes…", texto(13.sp, color = AioColores.Apagado))
        return
    }
    val desde = (estado.lote * estado.porLote).coerceAtMost(((d.opciones.size - 1) / estado.porLote) * estado.porLote)
    val lote = d.opciones.drop(desde).take(estado.porLote)
    val elegida = estado.elegida(d.opciones)
    val (w, h) = tamanoMiniatura(estado.vista, estado.tipo)
    val enLista = estado.vista == VistaImagenes.Lista
    val conTextos = estado.vista != VistaImagenes.Mosaico
    @Composable
    fun Miniatura(o: OpcionImagen) {
        CajaCss(
            Modifier.size(w, h)
                .let { if (o.id == elegida) it.contornoCss(3.dp, acento, 10.dp, 2.dp) else it }
                .clip(RoundedCornerShape(10.dp)).background(o.color),
        ) {
            if (o.miniatura != null) {
                if (estado.tipo == TipoImagen.Logo) ImagenAjustada(o.miniatura, Modifier.fillMaxSize().padding(8.dp), Alignment.Center)
                else ImagenPortada(o.miniatura, Modifier.fillMaxSize())
            }
            Insignia(o.insignia, o.colorInsignia, Modifier.absolutoCss(arriba = 6.dp, derecha = 6.dp), espaciado = 0.sp, interlineado = TextUnit.Unspecified)
        }
    }
    if (enLista) {
        ColumnaCss(Modifier.fillMaxWidth(), separacion = 8.dp) {
            lote.forEachIndexed { k, o ->
                FilaCss(
                    Modifier.fillMaxWidth().accion("opcion:${o.id}", 12.dp) { estado.elegidas = estado.elegidas + (estado.tipo to o.id) },
                    separacion = 12.dp,
                ) {
                    Miniatura(o)
                    ColumnaCss(separacion = 4.dp) {
                        Texto("Opción ${desde + k + 1}", texto(12.sp, FontWeight.SemiBold), sinCorte = true)
                        Texto(o.detalle, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                    }
                }
            }
        }
    } else {
        FilaCss(Modifier.fillMaxWidth(), separacion = 12.dp, envolver = true) {
            lote.forEachIndexed { k, o ->
                ColumnaCss(
                    Modifier.accion("opcion:${o.id}", 12.dp) { estado.elegidas = estado.elegidas + (estado.tipo to o.id) },
                    separacion = 6.dp,
                ) {
                    Miniatura(o)
                    if (conTextos) {
                        Texto("Opción ${desde + k + 1}", texto(12.sp, FontWeight.SemiBold), sinCorte = true)
                        Texto(o.detalle, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                    }
                }
            }
        }
    }
}

/** Portada animada y fondo animado (GIF): «.tog» de 40 × 22. */
@Composable
private fun Animadas(estado: EstadoAgregar, acciones: AccionesAgregar, acento: Color) {
    FilaCss(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Campo).padding(vertical = 10.dp, horizontal = 12.dp),
        separacion = 10.dp, justificar = Justificar.Entre,
    ) {
        FilaCss(Modifier.accion("portadaAnimada", 12.dp) { estado.portadaAnimada = !estado.portadaAnimada; acciones.alCambiarOpciones() }, separacion = 10.dp) {
            Tog(estado.portadaAnimada, acento)
            ColumnaCss {
                Texto("Portada animada (GIF)", texto(13.sp, FontWeight.SemiBold), sinCorte = true)
                Texto("GIF en bucle · se comprime para ahorrar espacio", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
        }
        FilaCss(Modifier.accion("fondoAnimado", 12.dp) { estado.fondoAnimado = !estado.fondoAnimado; acciones.alCambiarOpciones() }, separacion = 10.dp) {
            Texto("Fondo animado (GIF)", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            Tog(estado.fondoAnimado, acento)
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
