package com.aio.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Solo para revisar contra las ilustraciones: anota dónde quedó cada texto, ícono o caja marcada
 * (en píxeles de la ventana) para compararlo con diseno/medidas. En la app no hay registro y no hace nada.
 */
class RegistroMedidas {
    data class Medida(
        val tipo: String, val valor: String, val x: Float, val y: Float, val ancho: Float, val alto: Float,
        /** Para textos: la línea base que se ve (en la ventana). */
        val base: Float? = null,
    )

    private val medidas = LinkedHashMap<Any, Medida>()

    fun anotar(clave: Any, medida: Medida) {
        medidas[clave] = medida
    }

    fun quitar(clave: Any) { medidas.remove(clave) }

    fun todas(): List<Medida> = medidas.values.toList()

    fun json(): String = todas().joinToString(",\n", "[\n", "\n]") { m ->
        val valor = m.valor.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t")
        val base = m.base?.let { ""","b":$it""" } ?: ""
        """{"tipo":"${m.tipo}","valor":"$valor","x":${m.x},"y":${m.y},"w":${m.ancho},"h":${m.alto}$base}"""
    }
}

val LocalRegistroMedidas = staticCompositionLocalOf<RegistroMedidas?> { null }

/** Marca un elemento para la revisión. Sin registro (la app normal) devuelve el mismo Modifier. */
@Composable
fun Modifier.medida(tipo: String, valor: String, base: (() -> Float)? = null): Modifier {
    val registro = LocalRegistroMedidas.current ?: return this
    val clave = remember { Any() }
    // lo que se quita de la pantalla deja de contar
    androidx.compose.runtime.DisposableEffect(registro) { onDispose { registro.quitar(clave) } }
    return this.onGloballyPositioned { c ->
        // sin recortar (como getBoundingClientRect): lo que queda fuera de un contenedor que recorta también cuenta
        // con giro, la caja que envuelve las cuatro esquinas (como getBoundingClientRect)
        val w = c.size.width.toFloat()
        val h = c.size.height.toFloat()
        val esquinas = listOf(0f to 0f, w to 0f, 0f to h, w to h).map { (x, y) -> c.localToRoot(androidx.compose.ui.geometry.Offset(x, y)) }
        val x0 = esquinas.minOf { it.x }
        val y0 = esquinas.minOf { it.y }
        // la línea base también pasa por la escala de lo que esté escalado
        val b = base?.let { c.localToRoot(androidx.compose.ui.geometry.Offset(0f, it())).y }
        registro.anotar(clave, RegistroMedidas.Medida(tipo, valor, x0, y0, esquinas.maxOf { it.x } - x0, esquinas.maxOf { it.y } - y0, b))
    }
}
