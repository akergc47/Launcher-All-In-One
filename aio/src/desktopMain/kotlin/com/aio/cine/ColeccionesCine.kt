package com.aio.cine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import com.aio.entrada.marcarCampoDeTexto
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.pesoCss
import com.aio.ui.absolutoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo

/** Una colección de la lista en el mapa de enfoque. */
internal data class EnColeccion(val i: Int)

/** Lo que se escribe al crear una colección (luego se cambia en la ventana antes de importarla). */
private const val PlantillaColeccion = """[
  { "id": "nueva", "title": "Nueva colección",
    "folders": [ { "id": "carpeta", "title": "Carpeta", "coverEmoji": "🎬", "sources": [ ] } ] }
]"""

/**
 * Colecciones de Cine (CineColecciones.dc.html): tus colecciones a la izquierda y, abierta, la ventana «Importar
 * colecciones» (de un archivo, del portapapeles o escribiendo el JSON), que revisa el JSON antes de importarlo.
 */
@Composable
internal fun ColeccionesCine(motor: MotorCine, estado: EstadoCine, mapa: MapaEnfoque) {
    val v = motor.vistaColecciones()
    val acento = LocalAioTema.current.acento
    val portapapeles = androidx.compose.ui.platform.LocalClipboardManager.current
    var seleccionada by remember { mutableStateOf(0) }
    var opciones by remember { mutableStateOf<ColeccionCine?>(null) }
    val enfocada = (mapa.enfocado as? EnColeccion)?.i
    if (enfocada != null) seleccionada = enfocada
    val json = estado.importarColecciones
    fun abrirVentana(texto: String) {
        estado.importarColecciones = texto
        mapa.enfocado = "col:archivo"
    }
    ManejarEntrada { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada false
        when (e.boton) {
            // B cierra la ventana (antes que salir de Colecciones)
            Boton.B -> if (json != null && mapa.enfocado != ClaveCampo) { estado.importarColecciones = null; mapa.enfocado = null; true } else false
            Boton.Y -> if (json == null) { abrirVentana(""); true } else false
            else -> false
        }
    }
    CajaCss(Modifier.fillMaxSize()) {
        FilaCss(Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, top = 6.dp), separacion = 24.dp, alinear = AlinearCss.Inicio) {
            ColumnaCss(Modifier.width(520.dp), separacion = 10.dp) {
                FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                    Texto("Tus colecciones", titulo(20.sp, FontWeight.Normal), sinCorte = true)
                    val resto = "de ${v.colecciones.size} · ${v.carpetas} carpeta${if (v.carpetas == 1) "" else "s"}"
                    if (v.colecciones.isNotEmpty()) Texto(posicionDe(seleccionada.coerceAtMost(v.colecciones.lastIndex) + 1, v.colecciones.size, resto), texto(12.sp, FontWeight.Bold), sinCorte = true)
                }
                FilaCss(separacion = 8.dp) {
                    BotonCine("Crear colección", "col:crear", icono = AioIconos.Mas, fondo = acento, peso = FontWeight.Bold) { abrirVentana(PlantillaColeccion) }
                    BotonCine("Importar colecciones", "col:importar", icono = AioIconos.Archivo) { abrirVentana("") }
                    BotonCine("Copiar JSON", "col:copiar", icono = AioIconos.i069) {
                        portapapeles.setText(androidx.compose.ui.text.AnnotatedString(motor.exportarColecciones()))
                        estado.aviso = "Se copió el JSON de tus colecciones."
                    }
                }
                ColumnaCss(Modifier.fillMaxWidth().padding(4.dp), separacion = 8.dp) {
                    v.colecciones.forEachIndexed { i, c ->
                        FilaColeccion(c, i, i == seleccionada, mapa.enfocado == EnColeccion(i)) { seleccionada = i; opciones = c }
                    }
                    if (v.colecciones.isEmpty()) MensajeCine("No tienes colecciones. Crea una o impórtala de un JSON.")
                }
                Texto(
                    "Una colección puede fijarse sobre los catálogos de Inicio, mostrarse en filas o pestañas y usar fuentes de tus complementos o de TMDB.",
                    texto(12.sp, color = AioColores.Apagado),
                )
            }
            if (json != null) VentanaImportar(motor, estado, mapa, json, acento)
        }
        val enVentana = json != null
        val botonVentana = when (mapa.enfocado) {
            "col:archivo" -> "Elegir archivo .json"; "col:pegar" -> "Pegar del portapapeles"; "col:teclado", ClaveCampo -> "Escribir con el teclado"
            "col:cancelar" -> "Cancelar"; "col:aceptar" -> "Importar"; else -> null
        }
        CapasCine(
            if (enVentana) listOf(Pista("A", "Elegir"), Pista("←→", "Moverse entre botones"), Pista("B", "Cerrar ventana"))
            else listOf(Pista("A", "Opciones"), Pista("Y", "Importar"), Pista("LT", "/ RT Pestañas de Cine"), Pista("B", "Atrás")),
            if (enVentana) listOfNotNull("Cine", "Colecciones", "Importar", botonVentana)
            else listOfNotNull("Cine", "Colecciones", enfocada?.let { "${it + 1} de ${v.colecciones.size}" }),
        )
        opciones?.let { c -> OpcionesColeccion(c, motor, alCerrar = { opciones = null }) }
    }
}

@Composable
private fun FilaColeccion(c: ColeccionCine, i: Int, seleccionada: Boolean, enfocada: Boolean, alElegir: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    FilaCss(
        Modifier.fillMaxWidth().accion(EnColeccion(i), 14.dp, anillo = false, alElegir = alElegir).filaEnfocada(enfocada, 14.dp)
            .clip(forma).background(if (seleccionada || enfocada) AioColores.Boton else AioColores.Tarjeta).border(1.dp, AioColores.BordeTarjeta, forma)
            .padding(13.dp),
        separacion = 14.dp,
    ) {
        CajaCss(Modifier.size(84.dp, 50.dp).clip(RoundedCornerShape(10.dp)).background(colorDe(c.id, c.color)), alineacion = Alignment.Center) {
            c.imagen?.let { com.aio.ui.ImagenPortada(it, Modifier.fillMaxSize()) }
            c.emoji?.let { Texto(it, texto(24.sp), sinCorte = true) }
        }
        ColumnaCss(Modifier.pesoCss(1f), separacion = 3.dp) {
            Texto(c.titulo, texto(14.sp, FontWeight.Bold), sinCorte = true)
            val cuantas = c.detalle ?: "${c.carpetas} carpeta${if (c.carpetas == 1) "" else "s"}"
            Texto(listOf(cuantas, c.forma).filter { it.isNotBlank() }.joinToString(" · "), texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
        AioIcono(AioIconos.i070, AioColores.TextoSecundario, 18.dp)
    }
}

/** «Importar colecciones»: la tarjeta con borde del color principal, los tres modos, el JSON, la revisión y los botones. */
@Composable
private fun VentanaImportar(motor: MotorCine, estado: EstadoCine, mapa: MapaEnfoque, json: String, acento: Color) {
    val portapapeles = androidx.compose.ui.platform.LocalClipboardManager.current
    val pedir = remember { FocusRequester() }
    val r = remember(json) { if (json.isBlank()) null else motor.revisarColecciones(json) }
    val forma = RoundedCornerShape(16.dp)
    ColumnaCss(
        Modifier.pesoCss(1f).tarjeta().border(1.dp, acento, forma).padding(18.dp),
        separacion = 12.dp,
    ) {
        FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
            Texto("Importar colecciones", titulo(20.sp, FontWeight.Normal), sinCorte = true)
            Texto("Ventana abierta", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
        Texto(
            "Pega abajo el JSON de tus colecciones, o tráelo de un archivo. Con el control, «Elegir archivo .json» es lo más rápido.",
            texto(12.sp, color = AioColores.TextoSecundario),
        )
        FilaCss(separacion = 8.dp, envolver = true) {
            BotonCine("Elegir archivo .json", "col:archivo", icono = AioIconos.Archivo, fondo = AioColores.Texto, color = AioColores.Fondo, peso = FontWeight.Bold, enfoqueGrande = true) {
                elegirArchivoJson()?.let { estado.importarColecciones = it }
            }
            BotonCine("Pegar del portapapeles", "col:pegar", icono = AioIconos.i069, enfoqueGrande = true) {
                portapapeles.getText()?.text?.let { estado.importarColecciones = it }
            }
            BotonCine("Escribir con el teclado", "col:teclado", icono = AioIconos.Teclado, enfoqueGrande = true) {
                mapa.enfocado = ClaveCampo
                runCatching { pedir.requestFocus() }
            }
        }
        // el JSON (12 px monoespaciada, interlineado 1.55): se escribe con un teclado físico
        val estilo = texto(12.sp, color = AioColores.Apagado, familia = FontFamily.Monospace, interlineado = 18.6.sp)
        CajaCss(
            Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF0F131A))
                .border(1.dp, AioColores.Circulo, RoundedCornerShape(12.dp)).padding(start = 15.dp, end = 15.dp, top = 13.dp, bottom = 13.dp),
        ) {
            if (json.isEmpty()) Texto("[ { \"id\": …, \"title\": …, \"folders\": [ … ] } ]", estilo.copy(color = AioColores.Circulo))
            else Texto(json, estilo, lineas = 9)
            BasicTextField(
                value = json,
                onValueChange = { estado.importarColecciones = it },
                textStyle = estilo.copy(color = Color.Transparent),
                cursorBrush = SolidColor(AioColores.Texto),
                modifier = Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 0.dp, abajo = 0.dp).marcarCampoDeTexto().focusRequester(pedir),
            )
        }
        if (r?.valido == true) Aviso(
            AioIconos.Palomita, AioColores.Verde, Color(63, 207, 142).copy(alpha = 0.12f), AioColores.TextoVidrio,
            "JSON válido · ${r.colecciones} colección(es), ${r.carpetas} carpeta(s). Las que ya existen con el mismo id se reemplazan.",
        )
        r?.error?.let { Aviso(AioIconos.Info, AioColores.Rojo, Color(229, 72, 77).copy(alpha = 0.12f), Color(0xFFF2D0D1), it) }
        FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, justificar = Justificar.Fin) {
            BotonCine("Cancelar", "col:cancelar") { estado.importarColecciones = null; mapa.enfocado = null }
            BotonCine("Importar", "col:aceptar", fondo = acento, peso = FontWeight.Bold) {
                val error = motor.importarColecciones(json)
                if (error == null) {
                    estado.importarColecciones = null
                    mapa.enfocado = null
                    estado.aviso = r?.let { "Se importaron ${it.colecciones} colección(es) y ${it.carpetas} carpeta(s)." } ?: "Se importaron tus colecciones."
                } else estado.aviso = error
            }
        }
    }
}

/** Renglón de aviso (verde: válido; rojo: qué corregir). */
@Composable
private fun Aviso(icono: androidx.compose.ui.graphics.vector.ImageVector, colorIcono: Color, fondo: Color, colorTexto: Color, t: String) {
    FilaCss(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(fondo).padding(vertical = 10.dp, horizontal = 12.dp), separacion = 10.dp) {
        AioIcono(icono, colorIcono, 16.dp)
        Texto(t, texto(12.sp, color = colorTexto), Modifier.pesoCss(1f))
    }
}

/** Abre el selector de archivos del sistema para un .json; null si se cancela. */
private fun elegirArchivoJson(): String? = runCatching {
    val d = java.awt.FileDialog(null as java.awt.Frame?, "Elegir archivo .json", java.awt.FileDialog.LOAD)
    d.setFilenameFilter { _, n -> n.lowercase().endsWith(".json") }
    d.file = "*.json"
    d.isVisible = true
    val f = d.file ?: return null
    java.io.File(d.directory, f).readText()
}.getOrNull()

/** A en una colección: quitarla o cerrar (sus carpetas se editan en el JSON). */
@Composable
private fun OpcionesColeccion(c: ColeccionCine, motor: MotorCine, alCerrar: () -> Unit) {
    val mapa = remember(c) { MapaEnfoque().apply { enfocado = "opc:cerrar" } }
    com.aio.entrada.ManejarMapa(mapa) { e ->
        if (e.tipo == TipoEvento.Pulsar && e.boton == Boton.B) alCerrar()
        true
    }
    androidx.compose.runtime.CompositionLocalProvider(com.aio.entrada.LocalMapaEnfoque provides mapa) {
        CajaCss(
            Modifier.matchParentSizeCss().background(AioColores.Fondo.copy(alpha = 0.6f)),
            alineacion = Alignment.Center,
        ) {
            ColumnaCss(Modifier.width(360.dp).tarjetaCine().padding(18.dp), separacion = 8.dp) {
                Texto(c.titulo, titulo(20.sp, FontWeight.Normal), lineas = 2)
                Texto("${c.carpetas} carpeta${if (c.carpetas == 1) "" else "s"}" + (c.forma.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), texto(12.sp, color = AioColores.Apagado))
                Box(Modifier.height(4.dp))
                BotonCine("Quitar colección", "opc:quitar", Modifier.fillMaxWidth(), icono = AioIconos.i073) { motor.quitarColeccion(c.id); alCerrar() }
                BotonCine("Cerrar", "opc:cerrar", Modifier.fillMaxWidth()) { alCerrar() }
            }
        }
    }
}

private fun Modifier.matchParentSizeCss(): Modifier = this.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 0.dp, abajo = 0.dp)
