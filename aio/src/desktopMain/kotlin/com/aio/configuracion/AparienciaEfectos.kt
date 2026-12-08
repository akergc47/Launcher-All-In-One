package com.aio.configuracion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.aio.ui.FondoCompartido
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.LocalFondoCompartido
import com.aio.ui.NivelVidrio
import com.aio.ui.RejillaCss
import com.aio.ui.Texto
import com.aio.ui.TinteCapas
import com.aio.ui.absolutoCss
import com.aio.ui.fondoMovilCss
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto

/** Capas a las que se les aplica el efecto («Se aplica a»). */
enum class CapaConEfecto(val nombre: String) {
    Notificaciones("Notificaciones"), MiniReproductor("Mini reproductor"), MenuRapido("Menú rápido"),
    MenusYTeclado("Menús y teclado"), BarraSuperior("Barra superior"),
}

/** Configuración › General › Apariencia y efectos. De fábrica: Liquid Glass, intensidad media, tinte neutro. */
@Immutable
data class AjustesApariencia(
    val efecto: EfectoCapas = EfectoCapas.LiquidGlass,
    val nivel: NivelVidrio = NivelVidrio.Normal,
    val tinte: TinteCapas = TinteCapas.Neutro,
    val aplicaA: Set<CapaConEfecto> = CapaConEfecto.entries.toSet(),
    val solidoSinCargador: Boolean = true,
    val pausarEnJuego: Boolean = true,
)

private val NombresNivel = listOf("Baja", "Media", "Alta")

/**
 * La página «Apariencia y efectos» (diseno/ilustraciones/AjustesApariencia.dc.html): los cuatro efectos, la
 * intensidad y el tinte, una vista previa con tres capas flotantes sobre un fondo que se mueve, a qué capas se
 * aplica y las opciones de ahorro.
 */
@Composable
fun PaginaApariencia(ajustes: AjustesApariencia, alCambiar: (AjustesApariencia) -> Unit = {}) {
    val acento = LocalAioTema.current.acento
    EtiquetaGrupo("Capas flotantes")
    RejillaCss(4, separacion = 10.dp, estirar = true) {
        for (e in EfectoCapas.entries) {
            val elegido = e == ajustes.efecto
            val forma = RoundedCornerShape(14.dp)
            ColumnaCss(
                Modifier.clickable(remember { MutableInteractionSource() }, null) { alCambiar(ajustes.copy(efecto = e)) }
                    .clip(forma).background(if (elegido) AioColores.Boton else AioColores.Tarjeta)
                    .border(2.dp, if (elegido) acento else AioColores.BordeTarjeta, forma).padding(2.dp).padding(12.dp),
                separacion = 6.dp,
            ) {
                Texto(e.nombre, texto(14.sp, FontWeight.ExtraBold))
                Texto(e.descripcion, texto(12.sp, color = AioColores.Apagado))
            }
        }
    }
    FilaCss(separacion = 18.dp, envolver = true) {
        GrupoChipsAjuste("Intensidad", NombresNivel, ajustes.nivel.ordinal) { alCambiar(ajustes.copy(nivel = NivelVidrio.entries[it])) }
        GrupoChipsAjuste("Tinte", TinteCapas.entries.map { it.nombre }, ajustes.tinte.ordinal) { alCambiar(ajustes.copy(tinte = TinteCapas.entries[it])) }
    }
    VistaCapas(ajustes)
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Se aplica a")
        FilaCss(separacion = 8.dp, envolver = true) {
            for (c in CapaConEfecto.entries) {
                val activa = c in ajustes.aplicaA
                FilaCss(
                    Modifier.clickable(remember { MutableInteractionSource() }, null) {
                        alCambiar(ajustes.copy(aplicaA = if (activa) ajustes.aplicaA - c else ajustes.aplicaA + c))
                    }.clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta).padding(vertical = 8.dp, horizontal = 12.dp),
                    separacion = 8.dp,
                ) {
                    Interruptor(activa)
                    Texto(c.nombre, texto(12.sp), sinCorte = true)
                }
            }
        }
    }
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Ahorro")
        ColumnaCss(Modifier.tarjeta().padding(4.dp)) {
            FilaAjuste(
                AioIconos.Rayo, "Usar «Sólido» cuando la PC esté sin cargador", "Ahorra batería y gráfica", linea = true,
                Modifier.clickable(remember { MutableInteractionSource() }, null) { alCambiar(ajustes.copy(solidoSinCargador = !ajustes.solidoSinCargador)) },
            ) { Interruptor(ajustes.solidoSinCargador) }
            FilaAjuste(
                AioIconos.Procesador, "Pausar el efecto mientras juegas", "No gasta nada dentro de los juegos", linea = true,
                Modifier.clickable(remember { MutableInteractionSource() }, null) { alCambiar(ajustes.copy(pausarEnJuego = !ajustes.pausarEnJuego)) },
            ) { Interruptor(ajustes.pausarEnJuego) }
        }
    }
}

/** Grupo con su título en mayúsculas y chips (elegido en blanco con letra 800). */
@Composable
private fun GrupoChipsAjuste(nombre: String, opciones: List<String>, elegida: Int, alElegir: (Int) -> Unit) {
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo(nombre)
        FilaCss(separacion = 6.dp, envolver = true) {
            opciones.forEachIndexed { i, o ->
                val activa = i == elegida
                Boton(
                    Modifier.clickable(remember { MutableInteractionSource() }, null) { alElegir(i) },
                    fondo = if (activa) Color(0xFFF2F4F8) else AioColores.Boton,
                    forma = RoundedCornerShape(999.dp),
                    relleno = PaddingValues(vertical = 7.dp, horizontal = 13.dp),
                    clase = "chip",
                ) {
                    Texto(o, texto(13.sp, if (activa) FontWeight.ExtraBold else FontWeight.Medium, if (activa) Color(0xFF0B0D12) else AioColores.TextoSecundario), sinCorte = true)
                }
            }
        }
    }
}

/** El fondo de la vista previa: degradado de 125° que se mueve (como «.anim-cov») y cinco portadas. */
@Composable
private fun FondoVistaCapas(modifier: Modifier) {
    CajaCss(
        modifier.fondoMovilCss(
            125f,
            0f to Color(0xFFE5484D), 0.25f to Color(0xFFF5A524), 0.55f to Color(0xFF2F7BFF), 0.8f to Color(0xFF7C5CFF), 1f to Color(0xFF3FCF8E),
        ),
    ) {
        FilaCss(Modifier.absolutoCss(izquierda = 24.dp, arriba = 24.dp), separacion = 12.dp) {
            for (c in listOf(Color(0xFF7A2E2E), Color(0xFF2E4A7A), Color(0xFF3D2E7A), Color(0xFF2E6B5A), Color(0xFF7A5A2E))) {
                Box(Modifier.size(92.dp, 130.dp).clip(RoundedCornerShape(12.dp)).background(c))
            }
        }
    }
}

/** La vista previa de 430 de alto (radio 22) con un aviso, el mini reproductor y el menú rápido. */
@Composable
private fun VistaCapas(a: AjustesApariencia) {
    val densidad = LocalDensity.current
    var posicion by remember { mutableStateOf(DpOffset.Zero) }
    var tamano by remember { mutableStateOf(DpSize.Zero) }
    val forma = RoundedCornerShape(22.dp)
    // lo que las capas desenfocan detrás de sí: el mismo fondo, en coordenadas de la ventana
    val fondo = remember(posicion, tamano) {
        FondoCompartido(DpSize(posicion.x + tamano.width, posicion.y + tamano.height)) {
            Box(Modifier.fillMaxSize()) {
                FondoVistaCapas(Modifier.offset(posicion.x, posicion.y).size(tamano.width, tamano.height).clip(forma))
            }
        }
    }
    CompositionLocalProvider(LocalFondoCompartido provides fondo) {
        CajaCss(
            Modifier.fillMaxWidth().height(430.dp).onGloballyPositioned { c ->
                with(densidad) {
                    c.positionInRoot().let { posicion = DpOffset(it.x.toDp(), it.y.toDp()) }
                    tamano = DpSize(c.size.width.toDp(), c.size.height.toDp())
                }
            }.clip(forma),
        ) {
            FondoVistaCapas(Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp))
            // aviso de control conectado (arriba a la derecha)
            CapaFlotante(Modifier.absolutoCss(derecha = 22.dp, arriba = 22.dp, ancho = 340.dp), a.efecto, a.nivel, a.tinte) {
                FilaCss(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 14.dp), separacion = 12.dp) {
                    AioIcono(AioIconos.Juegos, AioColores.Texto, 24.dp)
                    ColumnaCss {
                        Texto("DualSense conectado", texto(14.sp, FontWeight.ExtraBold), sinCorte = true)
                        Texto("USB-C · batería 70 %", texto(12.sp, color = AioColores.Texto.copy(alpha = 0.85f)), sinCorte = true)
                    }
                }
            }
            // mini reproductor (abajo a la derecha)
            CapaFlotante(Modifier.absolutoCss(derecha = 22.dp, abajo = 22.dp, ancho = 340.dp), a.efecto, a.nivel, a.tinte) {
                ColumnaCss(Modifier.fillMaxWidth().padding(14.dp), separacion = 10.dp) {
                    FilaCss(separacion = 12.dp) {
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF2E4A7A)))
                        ColumnaCss(Modifier.pesoCss()) {
                            Texto("Luces de neón", texto(14.sp, FontWeight.ExtraBold), sinCorte = true)
                            Texto("Los Satélites", texto(12.sp, color = AioColores.Texto.copy(alpha = 0.85f)), sinCorte = true)
                        }
                        AioIcono(AioIconos.Cerrar, AioColores.Texto, 16.dp)
                    }
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.25f))) {
                        Box(Modifier.fillMaxWidth(0.43f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White))
                    }
                    FilaCss(Modifier.fillMaxWidth(), separacion = 18.dp, justificar = Justificar.Centro) {
                        AioIcono(AioIconos.Anterior, AioColores.Texto, 18.dp)
                        AioIcono(AioIconos.Pausa, AioColores.Texto, 20.dp)
                        AioIcono(AioIconos.Siguiente, AioColores.Texto, 18.dp)
                    }
                }
            }
            // menú rápido (abajo a la izquierda)
            CapaFlotante(Modifier.absolutoCss(izquierda = 22.dp, abajo = 22.dp, ancho = 300.dp), a.efecto, a.nivel, a.tinte) {
                ColumnaCss(Modifier.fillMaxWidth().padding(8.dp), separacion = 2.dp) {
                    listOf(AioIconos.Brillo to "Brillo", AioIconos.Wifi to "Wi-Fi", AioIconos.Bluetooth to "Bluetooth", AioIconos.Volumen to "Salida de audio")
                        .forEachIndexed { i, (icono, t) ->
                            val activo = i == 0
                            val color = if (activo) Color(0xFF0B0D12) else AioColores.Texto
                            FilaCss(
                                Modifier.clip(RoundedCornerShape(14.dp)).background(if (activo) Color.White.copy(alpha = 0.85f) else Color.Transparent)
                                    .padding(vertical = 10.dp, horizontal = 12.dp),
                                separacion = 10.dp,
                            ) {
                                AioIcono(icono, color, 17.dp)
                                Texto(t, texto(14.sp, if (activo) FontWeight.ExtraBold else FontWeight.Normal, color), sinCorte = true)
                            }
                        }
                }
            }
        }
    }
}
