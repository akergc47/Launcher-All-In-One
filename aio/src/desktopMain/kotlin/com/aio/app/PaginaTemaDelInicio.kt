package com.aio.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.configuracion.EtiquetaGrupo
import com.aio.entrada.accion
import com.aio.inicio.AvisoTemaDeConsola
import com.aio.inicio.RejillaEstilosInicio
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.Boton
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.texto
import com.aio.ui.titulo

/**
 * Configuración › Juegos › Tema del inicio: las tarjetas de «Elige tu inicio» (las del paso 3 del primer inicio, en
 * 3 columnas porque en 900 px no caben 4 con sus miniaturas de 232), lo que está puesto y los botones para ver los
 * 13 temas y para editar el tema.
 */
@Composable
fun PaginaTemaDelInicio(estado: EstadoAio, alVerTemas: () -> Unit, alEditar: () -> Unit) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(separacion = 4.dp) {
        Texto("Tema del inicio", titulo(22.sp, FontWeight.Normal), sinCorte = true)
        val inicio = estado.temaInicio?.let { "tema ${it.nombre}" } ?: "${estado.estiloInicio.letra} · ${estado.estiloInicio.nombre}"
        Texto("En el Inicio: $inicio. En Juegos: tema ${estado.temaJuegos.nombre}.", texto(12.sp, color = AioColores.Apagado))
    }
    EtiquetaGrupo("Elige tu inicio")
    RejillaEstilosInicio(
        elegido = if (estado.temaInicio == null) estado.estiloInicio else null,
        enfocado = null,
        alElegir = { estado.elegirEstilo(it) },
        columnas = 3,
    )
    AvisoTemaDeConsola("Aurora, Verde, Toque y los demás temas también cambian el Inicio y el de Juegos.")
    FilaCss(separacion = 10.dp) {
        Boton(Modifier.accion("verTemas", 12.dp, alElegir = alVerTemas), fondo = acento) {
            AioIcono(AioIconos.Capas, androidx.compose.ui.graphics.Color.White, 17.dp)
            Texto("Ver los 13 temas", texto(14.sp, FontWeight.Bold), sinCorte = true)
        }
        Boton(Modifier.accion("editarTema", 12.dp, alElegir = alEditar)) {
            AioIcono(AioIconos.Editar, AioColores.Texto, 17.dp)
            Texto("Editar el tema ${estado.temaElegido.nombre}", texto(14.sp), sinCorte = true)
        }
    }
}
