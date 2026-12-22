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
import com.aio.ui.degradadoLinealCss
import com.aio.ui.texto
import com.aio.entrada.accion

/** Capas a las que se les aplica el efecto («Se aplica a»). */
enum class CapaConEfecto(val nombre: String) {
    Notificaciones("Notificaciones"),
    // (las capas guardadas en un aio.properties viejo que ya no existen se ignoran al leerlo)
}

/** Pantalla y sonido › Efecto de vidrio. De fábrica: Liquid Glass, intensidad media, tinte neutro. */
@Immutable
data class AjustesApariencia(
    val efecto: EfectoCapas = EfectoCapas.LiquidGlass,
    val nivel: NivelVidrio = NivelVidrio.Normal,
    val tinte: TinteCapas = TinteCapas.Neutro,
    val aplicaA: Set<CapaConEfecto> = CapaConEfecto.entries.toSet(),
)

private val NombresNivel = listOf("Baja", "Media", "Alta")

/** Efecto de vidrio: qué efecto llevan las capas flotantes, su intensidad, su tinte y a cuáles se les pone. */
fun apartadoEfecto(ajustes: AjustesApariencia, alCambiar: (AjustesApariencia) -> Unit = {}): ContenidoPagina {
    val conVidrio = ajustes.efecto != EfectoCapas.Solido
    return ContenidoPagina(
        listOf(
            grupo(
                "Efecto de vidrio",
                uno("efecto", "Efecto de vidrio", "Cómo se ven las capas que flotan sobre lo demás, como los avisos.", EfectoCapas.entries, ajustes.efecto, { it.nombre }, detalle = { it.descripcion }) { alCambiar(ajustes.copy(efecto = it)) },
                uno("intensidad", "Intensidad del efecto", "Cuánto se desenfoca y se aclara lo de atrás.", NivelVidrio.entries, ajustes.nivel, { NombresNivel[it.ordinal] }, conVidrio) { alCambiar(ajustes.copy(nivel = it)) },
                uno("tinte", "Tinte del efecto", "El color que toma el vidrio.", TinteCapas.entries, ajustes.tinte, { it.nombre }, conVidrio) { alCambiar(ajustes.copy(tinte = it)) },
                *CapaConEfecto.entries.map { c ->
                    si("aplica:${c.name}", "Efecto en ${c.nombre.lowercase()}", "Apagado, esa capa va en color sólido.", c in ajustes.aplicaA) { on -> alCambiar(ajustes.copy(aplicaA = if (on) ajustes.aplicaA + c else ajustes.aplicaA - c)) }
                }.toTypedArray(),
            ),
        ),
        vistas = mapOf(
            "efecto" to { i -> VistaCapas(i?.let { ajustes.copy(efecto = EfectoCapas.entries[it]) } ?: ajustes) },
            "intensidad" to { i -> VistaCapas(i?.let { ajustes.copy(nivel = NivelVidrio.entries[it]) } ?: ajustes) },
            "tinte" to { i -> VistaCapas(i?.let { ajustes.copy(tinte = TinteCapas.entries[it]) } ?: ajustes) },
            "aplica:Notificaciones" to { _ -> VistaCapas(ajustes) },
        ),
    )
}

/** El fondo de la vista previa: degradado de 125° y cinco portadas. */
@Composable
private fun FondoVistaCapas(modifier: Modifier) {
    CajaCss(
        modifier.background(degradadoLinealCss(
            125f,
            0f to Color(0xFFE5484D), 0.25f to Color(0xFFF5A524), 0.55f to Color(0xFF2F7BFF), 0.8f to Color(0xFF7C5CFF), 1f to Color(0xFF3FCF8E),
        )),
    ) {
        FilaCss(Modifier.absolutoCss(izquierda = 18.dp, arriba = 10.dp), separacion = 10.dp) {
            for (c in listOf(Color(0xFF7A2E2E), Color(0xFF2E4A7A), Color(0xFF3D2E7A), Color(0xFF2E6B5A), Color(0xFF7A5A2E))) {
                Box(Modifier.size(58.dp, 82.dp).clip(RoundedCornerShape(12.dp)).background(c))
            }
        }
    }
}

/** La vista previa: un aviso sobre un fondo de colores (quieto y chico: solo se ve en la ayuda). */
@Composable
private fun VistaCapas(a: AjustesApariencia) {
    val densidad = LocalDensity.current
    var posicion by remember { mutableStateOf(DpOffset.Zero) }
    var tamano by remember { mutableStateOf(DpSize.Zero) }
    val forma = RoundedCornerShape(20.n)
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
            Modifier.fillMaxSize().onGloballyPositioned { c ->
                with(densidad) {
                    c.positionInRoot().let { posicion = DpOffset(it.x.toDp(), it.y.toDp()) }
                    tamano = DpSize(c.size.width.toDp(), c.size.height.toDp())
                }
            }.clip(forma),
        ) {
            FondoVistaCapas(Modifier.absolutoCss(arriba = 0.dp, derecha = 0.dp, abajo = 0.dp, izquierda = 0.dp))
            CapaFlotante(Modifier.absolutoCss(izquierda = 24.dp, derecha = 24.dp, arriba = 44.dp), a.efecto, a.nivel, a.tinte) {
                FilaCss(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 14.dp), separacion = 12.dp) {
                    AioIcono(AioIconos.Juegos, AioColores.Texto, 24.dp)
                    ColumnaCss {
                        Texto("DualSense conectado", texto(14.sp, FontWeight.ExtraBold), sinCorte = true)
                        Texto("USB-C · batería 70 %", texto(12.sp, color = AioColores.Texto.copy(alpha = 0.85f)), sinCorte = true)
                    }
                }
            }
        }
    }
}
