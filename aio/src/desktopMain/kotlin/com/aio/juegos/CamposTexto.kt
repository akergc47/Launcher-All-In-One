package com.aio.juegos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.entrada.marcarCampoDeTexto
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.CajaCss
import com.aio.ui.FilaCss
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.pesoCss
import com.aio.ui.texto

/**
 * Caja de búsqueda (alto 42, radio 12, fondo #141821, relleno 0 14, lupa de 18 y separación 8). Lo que se ve es un
 * Texto (en la línea base del navegador); el campo para escribir va encima, sin color, y solo pone el cursor.
 * Con la cruceta y A se empieza a escribir.
 */
@Composable
fun CampoBusqueda(
    valor: String,
    indicacion: String,
    alCambiar: (String) -> Unit,
    modifier: Modifier = Modifier,
    alto: Dp = 42.dp,
) {
    val pedir = remember { FocusRequester() }
    FilaCss(
        modifier.accion("buscar", 12.dp) { runCatching { pedir.requestFocus() } }
            .height(alto).clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta).padding(horizontal = 14.dp),
        separacion = 8.dp,
    ) {
        AioIcono(AioIconos.Buscar, AioColores.Apagado, 18.dp)
        val estilo = texto(14.sp, color = if (valor.isEmpty()) AioColores.Apagado else AioColores.Texto)
        CampoTexto(valor, valor.ifEmpty { indicacion }, estilo, alCambiar, Modifier.pesoCss(1f), pedir, etiquetaListo = "Buscar")
    }
}

/**
 * Caja para escribir: lo que se ve es un Texto colocado como en el navegador ([visible]: el valor o la indicación);
 * el campo de verdad va encima, del mismo tamaño y sin color, y solo pone el cursor y recibe el teclado.
 */
@Composable
fun CampoTexto(
    valor: String,
    visible: String,
    estilo: androidx.compose.ui.text.TextStyle,
    alCambiar: (String) -> Unit,
    modifier: Modifier = Modifier,
    pedir: FocusRequester? = null,
    /** Enter en el campo (null: nada). */
    alEnter: (() -> Unit)? = null,
    /** Lo que dice la tecla de confirmar del teclado en pantalla («Buscar» en una búsqueda). */
    etiquetaListo: String = "Listo",
    /** false: la pantalla ya trae su propio teclado (los de Cine) y este no se abre solo. */
    tecladoEnPantalla: Boolean = true,
    /** Una clave o contraseña: el teclado en pantalla tampoco la enseña. */
    oculto: Boolean = false,
) {
    // el teclado en pantalla escribe aquí cuando el campo recibe el foco con el control (el teclado físico no cambia)
    val teclado = com.aio.teclado.rememberCampoTeclado(valor, alCambiar, etiquetaListo, oculto = oculto, alListo = alEnter)
    CajaCss(modifier) {
        Texto(visible, estilo, sinCorte = true)
        BasicTextField(
            value = teclado.valorCampo,
            onValueChange = teclado::alCambiarCampo,
            singleLine = true,
            textStyle = estilo.copy(color = Color.Transparent),
            cursorBrush = SolidColor(AioColores.Texto),
            modifier = Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 0.dp, abajo = 0.dp)
                .marcarCampoDeTexto()
                .let { if (tecladoEnPantalla) it.then(teclado.modificador) else it }
                .let { if (pedir != null) it.focusRequester(pedir) else it }
                .let { m ->
                    if (alEnter == null) m else m.onPreviewKeyEvent { ev ->
                        if (ev.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && ev.key == androidx.compose.ui.input.key.Key.Enter) { alEnter(); true } else false
                    }
                },
        )
    }
}
