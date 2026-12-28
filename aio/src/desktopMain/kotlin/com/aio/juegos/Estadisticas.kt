package com.aio.juegos

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.aio.entrada.verticalConDedo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.BarraProgreso
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.rellenar
import com.aio.ui.tarjeta
import com.aio.ui.texto

/** Periodo de las estadísticas. */
enum class PeriodoStats(val titulo: String) { Todo("Todo el tiempo"), Anio("Este año"), Mes("30 días"), Semana("7 días") }

/** «Ordenar: …» (cómo se ordenan «Más jugados»). */
enum class OrdenStats(val titulo: String) { Horas("más horas"), Sesiones("más sesiones"), Reciente("más reciente") }

/** Lo que se elige en Estadísticas mientras AIO está abierto. */
class EstadoEstadisticas {
    var periodo by mutableStateOf(PeriodoStats.Todo)
    /** Tienda elegida (null: todas). */
    var tienda by mutableStateOf<String?>(null)
    var orden by mutableStateOf(OrdenStats.Horas)
    var sesiones by mutableStateOf(false)
    var menosJugados by mutableStateOf(false)
    var masFalta by mutableStateOf(false)
    /** 0 Steam, 1 GOG, 2 OpenCritic. */
    var comunidad by mutableIntStateOf(0)
    var peorTuyos by mutableStateOf(false)
    var porJuego by mutableStateOf(false)

    fun moverOrden() {
        orden = OrdenStats.entries[(orden.ordinal + 1) % OrdenStats.entries.size]
    }

    /** «Todas las tiendas» → cada tienda de tu biblioteca → «Todas las tiendas». */
    fun moverTienda(tiendas: List<String>) {
        val i = tiendas.indexOf(tienda)
        tienda = if (i + 1 < tiendas.size) tiendas[i + 1] else null
    }
}

/** Una cifra de arriba: «Tiempo total», «1 248 h», «de Steam, Xbox, Epic y AIO». */
data class CifraStats(val etiqueta: String, val valor: String, val detalle: String)

/** Una barra de «Horas por semana» (alto de 0 a 1; la más alta va con el color principal). */
data class BarraSemana(val etiqueta: String, val alto: Float)

/** Un renglón con barra: nombre, valor y avance (0 a 1). */
data class FilaStats(val nombre: String, val valor: String, val avance: Float)

data class FilaEstrellas(val nombre: String, val estrellas: Int)

/** Una parte del espacio (de 0 a 1). */
data class ParteEspacio(val nombre: String, val parte: Float)

/** Todo lo que dibuja Estadísticas. */
data class DatosEstadisticas(
    val cifras: List<CifraStats>,
    val semanas: List<BarraSemana>,
    val masJugados: List<FilaStats>,
    val falta: List<FilaStats>,
    val comunidad: List<FilaStats>,
    val tuyos: List<FilaEstrellas>,
    val espacio: List<ParteEspacio>,
    /** «1.4 TB» (en medio de la dona). */
    val espacioTotal: String,
)

/** Colores de la dona: las cuatro partes más grandes y «Otros». */
private val ColoresEspacio = listOf(Color(0xFF7C5CFF), Color(0xFF2F7BFF), Color(0xFF3FCF8E), Color(0xFFF5A524), Color(0xFF9AA3B5))

/**
 * Estadísticas (ilustración: JuegosEstadisticas.dc.html): periodo, tienda y orden; cinco cifras; horas por semana;
 * más jugados; lo que falta para terminar; mejor valorados por la comunidad y por ti; y el espacio por tienda.
 */
@Composable
fun EstadisticasJuegos(d: DatosEstadisticas, estado: EstadoEstadisticas, modifier: Modifier = Modifier, tiendas: List<String> = emptyList()) {
    ColumnaCss(
        modifier.clipToBounds().verticalConDedo(rememberScrollState()).padding(start = 32.dp, end = 32.dp, top = 6.dp, bottom = 24.dp),
        separacion = 14.dp,
    ) {
        FilaCss(separacion = 8.dp, envolver = true) {
            PeriodoStats.entries.forEach { p ->
                ChipJuegos(p.titulo, estado.periodo == p, Modifier.accion("periodo:${p.name}", 8.dp) { estado.periodo = p })
            }
            Box(Modifier.width(12.dp))
            ChipTienda(estado.tienda ?: "Todas las tiendas", Modifier.accion("tiendaStats", 8.dp) { estado.moverTienda(tiendas) })
            ChipJuegos("Ordenar: ${estado.orden.titulo}", false, Modifier.accion("ordenStats", 8.dp) { estado.moverOrden() })
        }
        FilaCss(Modifier.fillMaxWidth(), separacion = 12.dp, envolver = true) {
            d.cifras.forEach { c ->
                ColumnaCss(Modifier.flexCss(crecer = 1f, base = 170.dp, minimo = 0.dp).tarjeta().padding(16.dp), separacion = 4.dp) {
                    Texto(c.etiqueta, texto(12.sp, color = AioColores.Apagado))
                    Texto(c.valor, texto(26.sp, FontWeight.ExtraBold), sinCorte = true)
                    Texto(c.detalle, texto(12.sp, color = AioColores.Apagado))
                }
            }
        }
        FilaCss(Modifier.fillMaxWidth(), separacion = 12.dp, alinear = AlinearCss.Estirar, envolver = true) {
            Tarjeta(if (estado.sesiones) "Sesiones por semana" else "Horas por semana", listOf("Horas", "Sesiones"), if (estado.sesiones) 1 else 0, { estado.sesiones = it == 1 }, 420, clave = "semanas") {
                Semanas(d.semanas)
            }
            Tarjeta(if (estado.menosJugados) "Menos jugados" else "Más jugados", listOf("Más", "Menos"), if (estado.menosJugados) 1 else 0, { estado.menosJugados = it == 1 }, clave = "jugados") {
                if (d.masJugados.isEmpty()) Vacio("Todavía no hay horas jugadas en este periodo.")
                d.masJugados.forEach { FilaBarra(it, LocalAioTema.current.acento) }
            }
            Tarjeta("Te falta para terminar", listOf("Menos falta", "Más falta"), if (estado.masFalta) 1 else 0, { estado.masFalta = it == 1 }) {
                if (d.falta.isEmpty()) Vacio("Cuando juegues algo con duración conocida, aquí verás cuánto te falta.")
                d.falta.forEach { FilaBarra(it, AioColores.Verde) }
            }
        }
        FilaCss(Modifier.fillMaxWidth(), separacion = 12.dp, alinear = AlinearCss.Estirar, envolver = true) {
            Tarjeta("Mejor valorados por la comunidad", listOf("Steam", "GOG", "OpenCritic"), estado.comunidad, { estado.comunidad = it }) {
                if (d.comunidad.isEmpty()) Vacio("Todavía no hay calificaciones de la comunidad.")
                d.comunidad.forEach { FilaBarra(it, Color(0xFF2F7BFF)) }
            }
            Tarjeta(if (estado.peorTuyos) "Peor valorados por ti" else "Mejor valorados por ti", listOf("5 ★", "Peor"), if (estado.peorTuyos) 1 else 0, { estado.peorTuyos = it == 1 }, clave = "tuyos") {
                if (d.tuyos.isEmpty()) Vacio("Califica tus juegos en su página (X) y aparecen aquí.")
                d.tuyos.forEach { f ->
                    FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                        Texto(f.nombre, texto(12.sp), Modifier.pesoCss(1f), lineas = 1)
                        FilaCss(separacion = 1.dp) {
                            repeat(5) { i ->
                                if (i < f.estrellas) AioIcono(rellenar(AioIconos.i045), Color(0xFFF5C518), 14.dp)
                                else AioIcono(AioIconos.i045, AioColores.EstrellaVacia, 14.dp)
                            }
                        }
                    }
                }
            }
            Tarjeta(if (estado.porJuego) "Espacio por juego" else "Espacio por tienda", listOf("Tienda", "Juego"), if (estado.porJuego) 1 else 0, { estado.porJuego = it == 1 }, clave = "espacio") {
                if (d.espacio.isEmpty()) Vacio("Todavía no sabemos cuánto ocupan tus juegos instalados.")
                else Dona(d.espacio, d.espacioTotal)
            }
        }
    }
}

/** El chip de la tienda: ícono de 14 en línea con el texto (un svg seguido de un espacio). */
@Composable
private fun ChipTienda(t: String, modifier: Modifier) {
    Boton(modifier.border(1.dp, com.aio.shell.BordePlano, RoundedCornerShape(8.dp)), clase = "chip", fondo = Color.Transparent, forma = RoundedCornerShape(8.dp), relleno = PaddingValues(vertical = 7.dp, horizontal = 13.dp), separacion = 0.dp) {
        // el ícono se apoya en la línea base: su parte de arriba es el tope de la línea y el texto baja 1.4
        AioIcono(AioIconos.i059, AioColores.TextoSecundario, 14.dp, Modifier.padding(bottom = 3.15.dp))
        // el espacio entre el ícono y el texto es parte del texto (como en la ilustración: «<svg> Todas las tiendas»)
        Texto(" $t", texto(13.sp, color = AioColores.TextoSecundario), Modifier.padding(top = 1.41.dp), sinCorte = true)
    }
}

/** Tarjeta de 300 (o [base]) con su título, sus chips chicos y su contenido. */
@Composable
private fun Tarjeta(
    titulo: String,
    opciones: List<String>,
    elegida: Int,
    alElegir: (Int) -> Unit,
    base: Int = 300,
    clave: String = titulo,
    contenido: @Composable () -> Unit,
) {
    ColumnaCss(Modifier.flexCss(crecer = 1f, base = base.dp, minimo = 0.dp).tarjeta().padding(16.dp), separacion = 12.dp) {
        FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, justificar = Justificar.Entre, envolver = true) {
            Texto(titulo, texto(14.sp, FontWeight.Bold), sinCorte = true)
            FilaCss(separacion = 4.dp, envolver = true) {
                opciones.forEachIndexed { i, o ->
                    ChipJuegos(
                        o, i == elegida, Modifier.accion("$clave:$i", 8.dp) { alElegir(i) },
                        relleno = PaddingValues(vertical = 4.dp, horizontal = 10.dp), tamano = 12.sp,
                    )
                }
            }
        }
        contenido()
    }
}

@Composable
private fun Vacio(t: String) {
    Texto(t, texto(12.sp, color = AioColores.Apagado))
}

/** Nombre y valor arriba, barra de 7 abajo. */
@Composable
private fun FilaBarra(f: FilaStats, color: Color) {
    ColumnaCss(Modifier.fillMaxWidth(), separacion = 5.dp) {
        FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
            Texto(f.nombre, texto(12.sp), Modifier.pesoCss(1f), lineas = 1)
            Texto(f.valor, texto(12.sp, FontWeight.Bold), sinCorte = true)
        }
        BarraProgreso(f.avance, Modifier.fillMaxWidth(), alto = 7.dp, radio = 4.dp, riel = AioColores.BordeTarjeta, color = color)
    }
}

/**
 * Doce columnas de 150 de alto, con la barra (hasta 144, máximo 26 de ancho) y su etiqueta abajo. Como en la
 * ilustración (justify-content:flex-end), si barra, separación y etiqueta no caben en 150, la barra se encoge.
 */
@Composable
private fun Semanas(semanas: List<BarraSemana>) {
    val acento = LocalAioTema.current.acento
    val mayor = semanas.maxOfOrNull { it.alto } ?: 0f
    FilaCss(Modifier.fillMaxWidth(), separacion = 6.dp, alinear = AlinearCss.Fin) {
        semanas.forEach { s ->
            ColumnaCss(Modifier.pesoCss(1f).height(150.dp), separacion = 6.dp, alinear = AlinearCss.Centro, justificar = Justificar.Fin) {
                Box(
                    Modifier.flexCss(encoger = 1f, base = (s.alto * 144f).coerceAtLeast(2f).dp, minimo = 0.dp)
                        .widthIn(max = 26.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                        .background(if (s.alto > 0f && s.alto == mayor) acento else AioColores.BordeTenue),
                )
                Texto(s.etiqueta, texto(10.sp, color = AioColores.Apagado), sinCorte = true)
            }
        }
    }
}

/** Dona de 112 (hueco de 68 con el total) y la lista de partes a la derecha. */
@Composable
private fun Dona(partes: List<ParteEspacio>, total: String) {
    FilaCss(separacion = 16.dp) {
        CajaCss(Modifier.flexCss(encoger = 0f).size(112.dp), alineacion = Alignment.Center) {
            Canvas(Modifier.size(112.dp)) {
                // cada parte se pinta desde su inicio hasta el final de la vuelta y la siguiente la tapa: así no
                // quedan rayas del fondo entre dos partes (como en conic-gradient)
                var inicio = -90f
                partes.forEachIndexed { i, p ->
                    drawArc(ColoresEspacio[i.coerceAtMost(ColoresEspacio.lastIndex)], inicio, 270f - inicio, useCenter = true)
                    inicio += p.parte * 360f
                }
            }
            CajaCss(Modifier.size(68.dp).clip(CircleShape).background(AioColores.Tarjeta), alineacion = Alignment.Center) {
                Texto(total, texto(13.sp, FontWeight.ExtraBold), sinCorte = true)
            }
        }
        ColumnaCss(separacion = 5.dp) {
            partes.forEachIndexed { i, p ->
                val otros = i == partes.lastIndex && p.nombre == "Otros"
                Texto("${p.nombre} · ${Math.round(p.parte * 100)} %", texto(12.sp, color = if (otros) AioColores.Apagado else AioColores.Texto), sinCorte = true)
            }
        }
    }
}
