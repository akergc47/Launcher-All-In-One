package com.aio.configuracion

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Aparato
import com.aio.entrada.LocalDespachador
import com.aio.entrada.marcarCampoDeTexto
import com.aio.teclado.LocalTeclado
import com.aio.teclado.rememberCampoTeclado
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.contornoCss
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto

/**
 * El buscador de Configuración: la caja para escribir (con el control se abre el teclado en pantalla, aunque «Abrir al
 * escribir con el control» esté apagado) y los resultados (nombre del ajuste y dónde vive). A o un clic llevan ahí.
 * Enter, ↓ o «Buscar» del teclado en pantalla pasan a los resultados. [soltarFoco]: quita el cursor de la caja (para que
 * la cruceta y las flechas vuelvan a mover la lista).
 */
@Composable
fun PanelBusqueda(nav: NavegacionAjustes, resultados: List<ResultadoBusqueda>, soltarFoco: () -> Unit = {}) {
    val acento = LocalAioTema.current.acento
    val teclado = LocalTeclado.current
    val despachador = LocalDespachador.current
    val pedir = remember { FocusRequester() }
    val lista by rememberUpdatedState(resultados)
    fun aResultados() {
        soltarFoco()
        if (lista.isNotEmpty()) nav.resultado = 0
    }
    val campo = rememberCampoTeclado(nav.consulta, { nav.consulta = it; nav.resultado = -1 }, "Buscar", alListo = ::aResultados)
    LaunchedEffect(nav.pedirEscribir) {
        nav.resultado = -1
        runCatching { pedir.requestFocus() }
        if (despachador?.aparato == Aparato.Control) teclado?.abrir(campo)
    }
    ColumnaCss(Modifier.fillMaxSize().padding(bottom = 8.dp), separacion = 14.dp) {
        // la caja
        val forma = RoundedCornerShape(14.dp)
        val enCaja = nav.resultado < 0
        FilaCss(
            Modifier.fillMaxWidth().height(52.dp).let { if (enCaja) it.contornoCss(3.dp, Color.White, 14.dp, 2.dp) else it }
                .clip(forma).background(AioColores.Tarjeta).border(2.dp, acento, forma)
                .clickable(remember { MutableInteractionSource() }, null) { nav.resultado = -1; runCatching { pedir.requestFocus() } }
                .padding(horizontal = 18.dp),
            separacion = 12.dp, alinear = AlinearCss.Centro,
        ) {
            AioIcono(AioIconos.Buscar, AioColores.Texto, 20.dp)
            CajaCss(Modifier.pesoCss()) {
                Texto(nav.consulta.ifEmpty { "Escribe el nombre de un ajuste o una palabra" }, texto(16.sp, color = if (nav.consulta.isEmpty()) AioColores.Apagado else AioColores.Texto), lineas = 1, sinCorte = true)
                BasicTextField(
                    value = campo.valorCampo,
                    onValueChange = campo::alCambiarCampo,
                    singleLine = true,
                    textStyle = texto(16.sp, color = Color.Transparent),
                    cursorBrush = SolidColor(AioColores.Texto),
                    modifier = Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 0.dp, abajo = 0.dp)
                        .marcarCampoDeTexto(escSigue = true).then(campo.modificador).focusRequester(pedir)
                        .onPreviewKeyEvent { ev ->
                            if (ev.type != KeyEventType.KeyDown) false
                            else when (ev.key) {
                                Key.Enter, Key.NumPadEnter, Key.DirectionDown -> { aResultados(); true }
                                else -> false
                            }
                        },
                )
            }
        }
        when {
            nav.consulta.isBlank() -> Texto(
                "Por ejemplo: «color», «vibración», «hora», «Lossless», «respaldo». También encuentra páginas, como «Notificaciones».",
                texto(13.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp),
            )
            resultados.isEmpty() -> Texto("No hay ningún ajuste con «${nav.consulta.trim()}».", texto(13.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp))
            else -> {
                Texto(
                    "${resultados.size} ${if (resultados.size == 1) "resultado" else "resultados"}".uppercase(),
                    texto(12.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.6.sp), Modifier.padding(start = 4.dp), sinCorte = true,
                )
                // la lista ocupa lo que queda (y se desplaza); la tarjeta mide lo que sus filas
                CajaCss(Modifier.fillMaxWidth().pesoCss()) {
                    ColumnaCss(Modifier.fillMaxWidth().tarjeta().verticalScroll(rememberScrollState()).padding(4.dp)) {
                        resultados.forEachIndexed { i, r -> FilaResultado(r, i == nav.resultado, i < resultados.lastIndex) { nav.ir(r) } }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilaResultado(r: ResultadoBusqueda, enfocado: Boolean, linea: Boolean, alElegir: () -> Unit) {
    val traer = remember { BringIntoViewRequester() }
    LaunchedEffect(enfocado) { if (enfocado) runCatching { traer.bringIntoView() } }
    val icono = r.ajuste.pagina?.icono?.invoke() ?: r.ajuste.cine?.let { iconoDe(it) } ?: r.ajuste.grupo.icono()
    FilaCss(
        Modifier.fillMaxWidth().bringIntoViewRequester(traer).let { if (enfocado) it.contornoCss(3.dp, Color.White, 12.dp, 2.dp) else it }
            .clickable(remember { MutableInteractionSource() }, null, onClick = alElegir)
            .clip(RoundedCornerShape(12.dp)).background(if (enfocado) AioColores.Boton else Color.Transparent)
            .let { if (linea) it.lineaAbajo() else it }.padding(vertical = 11.dp, horizontal = 16.dp),
        separacion = 14.dp,
    ) {
        IconoFila(icono)
        ColumnaCss(Modifier.pesoCss(), separacion = 2.dp) {
            Texto(r.titulo, texto(14.sp, FontWeight.SemiBold))
            Texto(r.donde, texto(12.sp, color = AioColores.Apagado))
        }
        AioIcono(AioIconos.FlechaDerecha, AioColores.Apagado, 18.dp)
    }
}
