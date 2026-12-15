package com.aio.asistente

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import com.aio.ui.medida
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.configuracion.InfoTienda
import com.aio.configuracion.Interruptor
import com.aio.configuracion.lineaAbajo
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.DibujoControl
import com.aio.ui.FilaCss
import com.aio.ui.Kbd
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.Vidrio
import com.aio.ui.degradadoLinealCss
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto

/** Lo que dice el paso 5 de lo que encontró AIO. */
class DatosTiendas(
    val tiendas: List<InfoTienda>,
    val apagadas: Set<String>,
    /** «Buscando en Steam…» mientras busca; null: ya terminó. */
    val buscando: String?,
    val buscarAlIniciar: Boolean,
    val calificaciones: Boolean,
    val appsComoJuegos: Boolean,
    /** De dónde salen las horas (Configuración › Juegos › Biblioteca y portadas › Horas jugadas). */
    val horas: String,
)

class AccionesTiendas(
    val alCambiarTienda: (origen: String, encendida: Boolean) -> Unit = { _, _ -> },
    val alCambiarBuscar: (Boolean) -> Unit = {},
    val alCambiarCalificaciones: (Boolean) -> Unit = {},
    val alCambiarApps: (Boolean) -> Unit = {},
    val alCambiarHoras: () -> Unit = {},
)

/** Paso 5: «Encontramos tus juegos» (PrimerInicioTiendas). */
@Composable
fun PrimerInicioTiendas(
    datos: DatosTiendas,
    modifier: Modifier = Modifier,
    acciones: AccionesTiendas = AccionesTiendas(),
    nav: NavegacionPaso = NavegacionPaso(),
) {
    val encontrados = datos.tiendas.filter { it.origen !in datos.apagadas }
    val juegos = encontrados.sumOf { it.juegos }
    val tiendasConJuegos = encontrados.count { it.juegos > 0 }
    val subtitulo = when {
        datos.buscando != null && juegos == 0 -> "Buscando tus juegos… Elige cuáles mostrar y de dónde tomar las horas jugadas."
        juegos == 0 -> "No encontramos juegos instalados todavía. Elige cuáles mostrar y de dónde tomar las horas jugadas."
        else -> "$juegos ${if (juegos == 1) "juego" else "juegos"} en $tiendasConJuegos ${if (tiendasConJuegos == 1) "tienda" else "tiendas"}. Elige cuáles mostrar y de dónde tomar las horas jugadas."
    }
    MarcoPaso(4, if (juegos == 0 && datos.buscando != null) "Buscando tus juegos" else "Encontramos tus juegos", subtitulo, nav, modifier) {
        ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(4.dp)) {
            datos.tiendas.forEach { t ->
                val encendida = t.origen !in datos.apagadas
                FilaCss(
                    Modifier.fillMaxWidth().accion("tienda:${t.origen}", 12.dp) { acciones.alCambiarTienda(t.origen, !encendida) }
                        .clip(RoundedCornerShape(12.dp)).lineaAbajo().padding(vertical = 11.dp, horizontal = 14.dp),
                    separacion = 14.dp,
                ) {
                    CajaCss(Modifier.flexCss(encoger = 0f).size(38.dp).clip(RoundedCornerShape(10.dp)).background(t.tienda.color), alineacion = Alignment.Center) {
                        Texto(t.tienda.insignia, texto(11.sp, FontWeight.ExtraBold), sinCorte = true)
                    }
                    ColumnaCss(Modifier.pesoCss(), separacion = 2.dp) {
                        Texto(t.nombre, texto(14.sp, FontWeight.Bold))
                        if (t.explicacion.isNotEmpty()) Texto(t.explicacion, texto(12.sp, color = AioColores.Apagado))
                    }
                    if (t.instalada || t.juegos > 0) {
                        Texto("${t.juegos} ${if (t.juegos == 1) "juego" else "juegos"}", texto(12.sp, FontWeight.SemiBold, AioColores.Verde), sinCorte = true)
                    } else {
                        Texto("No instalado", texto(12.sp, FontWeight.SemiBold, AioColores.Apagado), sinCorte = true)
                    }
                    Interruptor(encendida)
                }
            }
        }
        FilaCss(separacion = 16.dp, envolver = true) {
            InterruptorConTexto("Buscar juegos nuevos al iniciar", datos.buscarAlIniciar, "buscarAlIniciar", acciones.alCambiarBuscar)
            InterruptorConTexto("Traer calificaciones de la comunidad", datos.calificaciones, "calificaciones", acciones.alCambiarCalificaciones)
            InterruptorConTexto("Agregar mis apps como juegos", datos.appsComoJuegos, "appsComoJuegos", acciones.alCambiarApps)
            // de dónde salen las horas de cada juego (lo mismo que Configuración › Juegos › Biblioteca y portadas › Horas jugadas)
            Boton(
                Modifier.accion("horas", 999.dp, alElegir = acciones.alCambiarHoras),
                forma = RoundedCornerShape(999.dp), relleno = PaddingValues(vertical = 4.dp, horizontal = 13.dp), clase = "chip",
            ) { Texto("Horas: ${datos.horas}", texto(13.sp, color = AioColores.TextoSecundario), sinCorte = true) }
        }
    }
}

/** Lo que dice el paso 6 de Música. */
class DatosMusica(
    val calidad: String,
    val detalleCalidad: String,
    val carpetasPc: Int,
    val musicaDeFondo: Boolean,
)

class AccionesMusica(
    val alAgregarCarpeta: () -> Unit = {},
    val alCambiarCalidad: () -> Unit = {},
    val alCambiarFondo: (Boolean) -> Unit = {},
)

/**
 * Paso 6: «Música» (PrimerInicioMusicaTV sin TV en vivo, que está quitada de la app por ahora: la tarjeta de Música
 * queda sola y ocupa el ancho, como en la ilustración cuando la otra tarjeta se quita; sin «Iniciar sesión»: Música no
 * tiene cuenta).
 */
@Composable
fun PrimerInicioMusica(
    datos: DatosMusica,
    modifier: Modifier = Modifier,
    acciones: AccionesMusica = AccionesMusica(),
    nav: NavegacionPaso = NavegacionPaso(),
) {
    MarcoPaso(5, "Música", "Todo es opcional; puedes saltar este paso.", nav, modifier) {
        FilaCss(separacion = 18.dp, alinear = AlinearCss.Inicio, envolver = true) {
            ColumnaCss(Modifier.flexCss(crecer = 1f, base = 420.dp).tarjeta().padding(start = 6.dp, top = 6.dp, end = 6.dp, bottom = 10.dp)) {
                FilaCss(Modifier.padding(start = 14.dp, top = 10.dp, end = 14.dp, bottom = 4.dp), separacion = 10.dp) {
                    AioIcono(AioIconos.Musica, AioColores.Texto, 20.dp)
                    Texto("Música", com.aio.ui.titulo(18.sp, FontWeight.Normal), sinCorte = true)
                }
                FilaPlana("YouTube Music", "Buscar y escuchar, sin cuenta") {
                    Texto("Incluido", texto(12.sp, FontWeight.Bold, AioColores.Verde), sinCorte = true)
                }
                FilaPlana(
                    "Música de mi PC",
                    if (datos.carpetasPc == 0) "Agrega carpetas con tus archivos" else "${datos.carpetasPc} ${if (datos.carpetasPc == 1) "carpeta agregada" else "carpetas agregadas"} · agrega más",
                ) { BotonFila("Agregar carpeta", "agregarCarpetaPc", acciones.alAgregarCarpeta) }
                FilaPlana(
                    "Calidad al descargar", datos.detalleCalidad,
                    Modifier.accion("calidad", 12.dp, alElegir = acciones.alCambiarCalidad),
                ) { Texto(datos.calidad, texto(12.sp, FontWeight.Bold), sinCorte = true) }
                FilaPlana(
                    "Música de fondo en cada juego", "Se pausa sola si escuchas música o ves Cine",
                    Modifier.accion("musicaFondo", 12.dp) { acciones.alCambiarFondo(!datos.musicaDeFondo) },
                ) { Interruptor(datos.musicaDeFondo) }
            }
        }
    }
}

/** Lo que dice el paso 7 del control. */
class DatosControl(
    /** Hay un control conectado (XInput: Xbox y Legion Go; HID: DualSense y Joy-Con). */
    val conectado: Boolean,
    /** Ya se probó con A en este paso. */
    val probado: Boolean,
    val modoBigPicture: String,
    val atajoLossless: String,
    val capturandoAtajo: Boolean,
    /** El control activo («DualSense», «Control Xbox o compatible»). null: el texto de siempre. */
    val nombre: String? = null,
    /** Cómo está conectado y su batería («USB · batería 70 %»). */
    val detalle: String? = null,
    /** El dibujo: null es el de la ilustración (DualSense); si no, el de la marca, con los botones presionados. */
    val familia: com.aio.entrada.FamiliaControl? = null,
    val presionados: Set<com.aio.entrada.Boton> = emptySet(),
    /** «Íconos de botones»: Automático, Xbox, PlayStation o Nintendo. */
    val iconos: String = "Automático",
    /** «Teclado en pantalla»: se abre solo al escribir con el control. */
    val tecladoSolo: Boolean = true,
    /** «Vibración al navegar»: el nivel (Apagada, Suave, Media, Fuerte). */
    val vibracion: String = "Suave",
    /** El control activo vibra con AIO (los Joy-Con no). */
    val vibra: Boolean = true,
    /** El botón A del control activo («A», «✕», «B»). */
    val botonA: String = "A",
    /** Vista + Menú del control activo («Vista + Menú», «Crear + Opciones», «− y +»). */
    val menuRapido: String = "Vista + Menú",
)

class AccionesControl(
    val alCambiarModo: () -> Unit = {},
    val alCambiarAtajo: () -> Unit = {},
    val alCambiarIconos: () -> Unit = {},
    val alCambiarTeclado: (Boolean) -> Unit = {},
    val alCambiarVibracion: (Boolean) -> Unit = {},
)

/**
 * Paso 7: «Tu control» (PrimerInicioControl). AIO lee controles XInput (Xbox, Legion Go) y HID (DualSense, Joy-Con); el
 * dibujo es el de la marca del control activo y la prueba es con A. Las filas son solo lo que ya hace algo.
 */
@Composable
fun PrimerInicioControl(
    datos: DatosControl,
    modifier: Modifier = Modifier,
    acciones: AccionesControl = AccionesControl(),
    nav: NavegacionPaso = NavegacionPaso(),
) {
    MarcoPaso(6, "Tu control", "AIO reconoce tu control y ajusta los botones solo.", nav, modifier) {
        FilaCss(separacion = 22.dp, alinear = AlinearCss.Inicio, envolver = true) {
            ColumnaCss(Modifier.flexCss(encoger = 0f, base = 400.dp).tarjeta().padding(16.dp), separacion = 10.dp, alinear = AlinearCss.Centro) {
                FilaCss(Modifier.fillMaxWidth(), separacion = 6.dp, justificar = com.aio.ui.Justificar.Entre) {
                    Texto(
                        if (!datos.conectado) "No hay un control conectado" else if (datos.nombre != null) "${datos.nombre} detectado" else "Control conectado",
                        texto(16.sp, FontWeight.Bold), sinCorte = true,
                    )
                    if (datos.conectado && datos.detalle != null) Texto(datos.detalle, texto(12.sp, FontWeight.Bold, AioColores.Verde), sinCorte = true)
                }
                if (datos.familia == null) DibujoControl(Modifier, 330.dp, 209.dp)
                else com.aio.ui.DibujoMando(datos.familia, datos.presionados, Modifier, 330.dp, 209.dp)
                val ok = datos.conectado && datos.probado
                FilaCss(
                    Modifier.clip(RoundedCornerShape(12.dp)).background(if (ok) Color(0xFF13261C) else AioColores.Boton).padding(vertical = 10.dp, horizontal = 14.dp),
                    separacion = 10.dp,
                ) {
                    val color = if (ok) AioColores.Verde else AioColores.Apagado
                    if (ok) AioIcono(AioIconos.Palomita, color, 18.dp)
                    Texto(
                        when {
                            !datos.conectado -> "Conecta un control para probarlo"
                            ok -> "Presiona ${datos.botonA} para probar · ¡funciona!"
                            else -> "Presiona ${datos.botonA} para probar"
                        },
                        texto(14.sp, FontWeight.Bold, color), sinCorte = true,
                    )
                }
            }
            ColumnaCss(Modifier.flexCss(crecer = 1f, base = 380.dp)) {
                ColumnaCss(Modifier.tarjeta().padding(vertical = 4.dp, horizontal = 6.dp)) {
                    FilaPlana("Abrir el menú rápido", "Funciona también dentro de los juegos") { KbdFila(datos.menuRapido) }
                    FilaPlana(
                        "Íconos de botones", "Cambian solos según tu control",
                        Modifier.accion("iconos", 12.dp, alElegir = acciones.alCambiarIconos),
                    ) { Texto(datos.iconos, texto(12.sp, FontWeight.Bold), sinCorte = true) }
                    FilaPlana(
                        "Teclado en pantalla", "Se abre al escribir con el control",
                        Modifier.accion("tecladoSolo", 12.dp) { acciones.alCambiarTeclado(!datos.tecladoSolo) },
                    ) { Interruptor(datos.tecladoSolo) }
                    if (datos.conectado && !datos.vibra) FilaPlana("Vibración al navegar", "Este control no vibra con AIO") {}
                    else FilaPlana(
                        "Vibración al navegar", datos.vibracion,
                        Modifier.accion("vibracion", 12.dp) { acciones.alCambiarVibracion(datos.vibracion == "Apagada") },
                    ) { Interruptor(datos.vibracion != "Apagada") }
                    FilaPlana("Atajo con teclado", "Abrir el menú rápido") { KbdFila("Alt + Q") }
                    FilaPlana(
                        "Modo Big Picture", "Cuándo AIO se maneja solo con control (se cambia también en Configuración › Juegos)",
                        Modifier.accion("modoBigPicture", 12.dp, alElegir = acciones.alCambiarModo),
                    ) { Texto(datos.modoBigPicture, texto(12.sp, FontWeight.Bold), sinCorte = true) }
                    FilaPlana(
                        "Atajo de Lossless Scaling", if (datos.capturandoAtajo) "Presiona la combinación · Esc cancela" else "El mismo que tienes en Lossless Scaling",
                        Modifier.accion("atajoLossless", 12.dp, alElegir = acciones.alCambiarAtajo),
                    ) { Kbd(if (datos.capturandoAtajo) "Presiona…" else datos.atajoLossless) }
                }
            }
        }
    }
}

/** «.kbd» de las filas del paso 7: 28 de alto y relleno 0 10. */
@Composable
private fun KbdFila(etiqueta: String) {
    val borde = com.aio.ui.bordeCss(1.5.dp)
    CajaCss(
        Modifier.medida("caja", "kbd").height(28.dp)
            .border(borde, AioColores.TextoSecundario, RoundedCornerShape(999.dp)).padding(horizontal = 10.dp + borde),
        alineacion = androidx.compose.ui.Alignment.Center,
    ) { Texto(etiqueta, texto(11.sp, FontWeight.Bold), sinCorte = true) }
}

/** Una fila del resumen de «¡Todo listo!». */
class FilaResumen(val titulo: String, val valor: String)

/**
 * Paso 8: «¡Todo listo!» (PrimerInicioListo): lo que se configuró, el aviso de lo que AIO sigue haciendo
 * ([trabajando], solo mientras busca juegos o baja portadas) y «Entrar a AIO». Sin «recorrido rápido»: no existe.
 */
@Composable
fun PrimerInicioListo(
    resumen: List<FilaResumen>,
    trabajando: String?,
    modifier: Modifier = Modifier,
    avance: Float? = null,
    alAtras: () -> Unit = {},
    alEntrar: () -> Unit = {},
) {
    val acento = LocalAioTema.current.acento
    MarcoPasoFinal(7, "¡Todo listo!", "Esto es lo que configuraste. Todo se puede cambiar después.", alAtras, modifier) {
        FilaCss(separacion = 24.dp, alinear = AlinearCss.Inicio, envolver = true) {
            ColumnaCss(Modifier.flexCss(crecer = 1f, base = 520.dp).tarjeta().padding(vertical = 4.dp, horizontal = 6.dp)) {
                for (f in resumen) {
                    FilaCss(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).lineaAbajo().padding(vertical = 12.dp, horizontal = 14.dp), separacion = 12.dp) {
                        CajaCss(Modifier.size(28.dp).clip(CircleShape).background(Color(0xFF13261C)), alineacion = Alignment.Center) {
                            AioIcono(AioIconos.Palomita, AioColores.Verde, 16.dp)
                        }
                        Texto(f.titulo, texto(14.sp, FontWeight.SemiBold), Modifier.pesoCss(), sinCorte = true)
                        Texto(f.valor, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                    }
                }
            }
            ColumnaCss(Modifier.flexCss(encoger = 1f, base = 340.dp), separacion = 12.dp) {
                if (trabajando != null) {
                    Vidrio(
                        Modifier.fillMaxWidth(), radio = 22.dp,
                        fondoPropio = degradadoLinealCss(135f, 0f to Color(0xFF7C5CFF).copy(alpha = 0.35f), 1f to Color(0xFF2F7BFF).copy(alpha = 0.2f)),
                    ) {
                        ColumnaCss(Modifier.fillMaxWidth().padding(18.dp), separacion = 8.dp) {
                            Texto("Mientras entras…", texto(16.sp, FontWeight.ExtraBold))
                            Texto(trabajando, texto(12.sp, color = AioColores.TextoVidrio, interlineado = 18.sp))
                            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.2f))) {
                                if (avance != null) Box(Modifier.fillMaxWidth(avance.coerceIn(0f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White))
                                else {
                                    // sin un avance que medir: un tramo que va y viene (sigue trabajando, no se sabe cuánto falta)
                                    val t = androidx.compose.animation.core.rememberInfiniteTransition()
                                    val x by t.animateFloat(
                                        0f, 1f,
                                        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1400, easing = androidx.compose.animation.core.LinearEasing)),
                                    )
                                    Box(Modifier.fillMaxWidth(0.35f).height(6.dp).graphicsLayer { translationX = x * (size.width / 0.35f * 0.65f) }.clip(RoundedCornerShape(3.dp)).background(Color.White))
                                }
                            }
                        }
                    }
                }
                Boton(
                    Modifier.fillMaxWidth().accion("entrar", 12.dp, alElegir = alEntrar),
                    fondo = acento, relleno = PaddingValues(16.dp), justificar = com.aio.ui.Justificar.Centro,
                ) {
                    AioIcono(AioIconos.Jugar, Color.White, 18.dp)
                    Texto("Entrar a AIO", texto(16.sp, FontWeight.ExtraBold), sinCorte = true)
                }
            }
        }
    }
}
