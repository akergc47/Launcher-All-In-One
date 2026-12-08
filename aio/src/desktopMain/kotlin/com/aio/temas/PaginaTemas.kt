package com.aio.temas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.ui.AioColores
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.RejillaCss
import com.aio.ui.Texto
import com.aio.ui.contornoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo

/**
 * «Temas de AIO» (diseno/ilustraciones/TemasJuegos.dc.html, 1440 × 1700): los 6 temas principales y la tarjeta
 * «Ajustes de cada tema», que muestra los ajustes del tema [activo].
 *
 * [alto]: el de la ilustración para compararla (lo que pasa de ahí se recorta, como en ella); null = lo que mida.
 */
@Composable
fun TemasJuegos(
    ajustes: AjustesDeTema,
    modifier: Modifier = Modifier,
    enfocado: IdTema? = null,
    alto: Dp? = 1700.dp,
    alElegir: (IdTema) -> Unit = {},
    alCambiarAjustes: (AjustesDeTema) -> Unit = {},
) {
    PaginaDeTemas(
        "Temas de AIO",
        "Cada tema cambia el Inicio general y el inicio de Juegos: la forma de navegar, el tamaño y la forma de las portadas, el fondo y los sonidos; luego puedes ajustar cada parte.",
        IdTema.Principales, enfocado, alto, alElegir, modifier,
    ) { TarjetaAjustesDeTema(ajustes, alCambiarAjustes) }
}

/** «Más temas» (diseno/ilustraciones/TemasMas.dc.html, 1440 × 2050): los 7 temas con el acomodo de otros launchers. */
@Composable
fun TemasMas(
    modifier: Modifier = Modifier,
    enfocado: IdTema? = null,
    alto: Dp? = 2050.dp,
    alElegir: (IdTema) -> Unit = {},
) {
    PaginaDeTemas(
        "Más temas",
        "Mismo acomodo y sensación que cada consola o launcher, con íconos, letras y sonidos propios (sin logos de las marcas). Todos se pueden editar y también cambian el Inicio general.",
        IdTema.Mas, enfocado, alto, alElegir, modifier,
    )
}

/**
 * La página de temas de la app: «Temas de AIO» y, debajo, «Más temas», con desplazamiento. Elegir una tarjeta
 * aplica ese tema; la tarjeta de ajustes muestra los del tema activo.
 */
@Composable
fun PaginaTemas(
    ajustes: AjustesDeTema,
    modifier: Modifier = Modifier,
    enfocado: IdTema? = null,
    alElegir: (IdTema) -> Unit = {},
    alCambiarAjustes: (AjustesDeTema) -> Unit = {},
) {
    ColumnaCss(modifier.background(AioColores.Fondo).verticalScroll(rememberScrollState())) {
        TemasJuegos(ajustes, enfocado = enfocado, alto = null, alElegir = alElegir, alCambiarAjustes = alCambiarAjustes)
        TemasMas(enfocado = enfocado, alto = null, alElegir = alElegir)
    }
}

/** «.r» con padding 36 40, columna con gap 24: título, descripción, rejilla de tarjetas y lo que venga [despues]. */
@Composable
private fun PaginaDeTemas(
    titulo: String,
    descripcion: String,
    temas: List<IdTema>,
    enfocado: IdTema?,
    alto: Dp?,
    alElegir: (IdTema) -> Unit,
    modifier: Modifier,
    despues: @Composable () -> Unit = {},
) {
    // Con alto fijo, como en CSS: lo de adentro no se aprieta; lo que pasa del alto se recorta al pintar.
    val m = modifier.fillMaxWidth().background(AioColores.Fondo)
        .let { if (alto != null) it.height(alto).clipToBounds().wrapContentHeight(Alignment.Top, unbounded = true) else it }
    ColumnaCss(m.padding(vertical = 36.dp, horizontal = 40.dp), separacion = 24.dp) {
        ColumnaCss(separacion = 8.dp) {
            Texto(titulo, titulo(36.sp))
            Texto(descripcion, texto(14.sp, color = AioColores.Apagado))
        }
        // repeat(2, minmax(0, 1fr)) con gap 34 40 y justify-items:start: cada tarjeta mide 664 y se sale 4 px de su celda
        RejillaCss(2, separacion = 40.dp, separacionFilas = 34.dp, desbordar = true) {
            for (id in temas) TarjetaTema(id, id == enfocado) { alElegir(id) }
        }
        despues()
    }
}

/** Una tarjeta de tema: la miniatura, el nombre con «Inspirado en…» y sus cuatro etiquetas. */
@Composable
private fun TarjetaTema(id: IdTema, enfocada: Boolean, alElegir: () -> Unit) {
    ColumnaCss(Modifier.width(AnchoMini.dp)) {
        MiniTema(
            id,
            Modifier
                .let { if (enfocada) it.contornoCss(3.dp, Color.White, 14.dp, 3.dp) else it }
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = alElegir),
        )
        ColumnaCss(Modifier.padding(top = 12.dp), separacion = 8.dp) {
            FilaCss(separacion = 10.dp) {
                Texto(id.nombre, titulo(20.sp), sinCorte = true)
                Texto(id.inspirado, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
            FilaCss(separacion = 6.dp, envolver = true) {
                for (e in id.etiquetas) {
                    CajaCss(Modifier.clip(RoundedCornerShape(999.dp)).background(AioColores.Boton).padding(vertical = 3.dp, horizontal = 9.dp)) {
                        Texto(e, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                    }
                }
            }
        }
    }
}

/**
 * «Ajustes de cada tema · se guardan por tema»: cinco grupos de opciones en una rejilla de 1.25fr 1fr .8fr 1.4fr 1fr.
 * Lo elegido va con el color principal; lo que está como lo trae el tema no se marca.
 */
@Composable
fun TarjetaAjustesDeTema(ajustes: AjustesDeTema, alCambiar: (AjustesDeTema) -> Unit) {
    ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(vertical = 18.dp, horizontal = 20.dp), separacion = 14.dp) {
        Texto(
            buildAnnotatedString {
                append("Ajustes de cada tema ")
                withStyle(SpanStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = AioColores.Apagado)) { append("· se guardan por tema") }
            },
            texto(14.sp, FontWeight.Bold),
        )
        RejillaCss(5, separacion = 20.dp, fracciones = listOf(1.25f, 1f, 0.8f, 1.4f, 1f)) {
            GrupoOpciones("Se aplica en", AplicaEn.entries, ajustes.aplicaEn, { it.etiqueta }) { alCambiar(ajustes.copy(aplicaEn = it)) }
            GrupoOpciones("Portadas", FormaPortadas.entries, ajustes.portadas, { it.etiqueta }) {
                alCambiar(ajustes.copy(portadas = if (ajustes.portadas == it) null else it))
            }
            GrupoOpciones("Esquinas", Esquinas.entries, ajustes.esquinas, { it.etiqueta }) {
                alCambiar(ajustes.copy(esquinas = if (ajustes.esquinas == it) null else it))
            }
            GrupoOpciones("Fondo", FondoTema.entries, ajustes.fondo, { it.etiqueta }) {
                alCambiar(ajustes.copy(fondo = if (ajustes.fondo == it) null else it))
            }
            GrupoOpciones("Sonidos", SonidosTema.entries, ajustes.sonidos, { it.etiqueta }) {
                alCambiar(ajustes.copy(sonidos = if (ajustes.sonidos == it) null else it))
            }
        }
    }
}

/** Un grupo: el nombre (12 px, negritas, #C9D0DD) y sus «.chip» en una fila que se parte. */
@Composable
private fun <T> GrupoOpciones(nombre: String, opciones: List<T>, elegida: T?, etiqueta: (T) -> String, alElegir: (T) -> Unit) {
    ColumnaCss(separacion = 6.dp) {
        Texto(nombre, texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario))
        FilaCss(separacion = 6.dp, envolver = true) {
            for (o in opciones) {
                val activa = o == elegida
                Boton(
                    Modifier.clickable(remember { MutableInteractionSource() }, indication = null) { alElegir(o) },
                    fondo = if (activa) LocalAioTema.current.acento else AioColores.Boton,
                    forma = RoundedCornerShape(999.dp),
                    relleno = PaddingValues(vertical = 7.dp, horizontal = 13.dp),
                    clase = "chip",
                ) {
                    Texto(
                        etiqueta(o),
                        texto(13.sp, if (activa) FontWeight.Bold else FontWeight.Normal, if (activa) Color.White else AioColores.TextoSecundario),
                        sinCorte = true,
                    )
                }
            }
        }
    }
}
