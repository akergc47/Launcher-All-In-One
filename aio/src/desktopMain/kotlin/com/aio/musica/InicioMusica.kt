package com.aio.musica

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.juegos.ChipJuegos
import com.aio.ui.AioColores
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.RejillaCss
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * MusicaInicio.dc.html: «Tu biblioteca» a la izquierda, el Inicio en el centro (accesos rápidos, «Hecho para ti» y
 * «Escuchado recientemente») y a la derecha lo que suena con un pedazo de la letra.
 */

/** Los chips de arriba del Inicio: Todo (blanco), Música, Descargado, En mi PC. */
@Composable
private fun ChipsInicio(estado: EstadoMusica) {
    FilaCss(separacion = 8.dp) {
        FiltroInicio.entries.forEach { f ->
            val elegido = estado.filtroInicio == f
            ChipJuegos(
                f.titulo, elegido, Modifier.accion("filtroInicio:${f.name}", 999.dp) { estado.filtroInicio = f },
                fondo = if (elegido) Color.White else null, color = if (elegido) Color.Black else null,
            )
        }
    }
}

/** Lo que deja pasar cada chip del Inicio. */
private fun pasa(f: FiltroInicio, t: TarjetaMusica) = when (f) {
    FiltroInicio.Todo -> true
    FiltroInicio.Musica -> t.ref.tipo != TipoColeccion.EnMiPc
    FiltroInicio.Descargado -> t.descargada || t.ref.tipo == TipoColeccion.Descargas
    FiltroInicio.EnMiPc -> t.ref.tipo == TipoColeccion.EnMiPc
}

/** Un acceso rápido: portada de 48 y el nombre (13 en negritas) en un recuadro de 48 de alto. */
@Composable
private fun AccesoRapido(t: TarjetaMusica, clave: String, estado: EstadoMusica) {
    val objetivo = ObjetivoMenu.Lista(t, conEnlace = t.ref.tipo in setOf(TipoColeccion.Album, TipoColeccion.PlaylistInternet))
    LocalObjetivos.current?.put(clave, objetivo)
    FilaCss(
        Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(6.dp)).background(FondoGrisMusica)
            .accion(clave, 6.dp) { abrirTarjeta(t, estado) }
            .clicDerecho { p -> estado.menu = MenuMusica(objetivo, ancla = p) },
        separacion = 12.dp,
    ) {
        PortadaCaja(colorMusica(t.ref.id, t.color), t.portada, 48.dp, 0.dp)
        Texto(t.titulo, texto(13.sp, FontWeight.Bold, Color.White), Modifier.pesoCss(1f).padding(end = 10.dp), lineas = 2)
    }
}

/** Una tarjeta de una fila (148 de ancho, relleno 10, portada de 128, título 14 y detalle 12). */
@Composable
internal fun TarjetaFila(t: TarjetaMusica, clave: String, estado: EstadoMusica, modifier: Modifier = Modifier) {
    val objetivo = ObjetivoMenu.Lista(t, conEnlace = t.ref.tipo in setOf(TipoColeccion.Album, TipoColeccion.PlaylistInternet))
    LocalObjetivos.current?.put(clave, objetivo)
    ColumnaCss(
        modifier.width(148.dp).clip(RoundedCornerShape(8.dp))
            .accion(clave, 8.dp) { abrirTarjeta(t, estado) }
            .clicDerecho { p -> estado.menu = MenuMusica(objetivo, ancla = p) }
            .padding(10.dp),
        separacion = 6.dp,
        alinear = AlinearCss.Estirar,
    ) {
        PortadaCaja(colorMusica(t.ref.id, t.color), t.portada, 128.dp, if (t.redonda) 64.dp else 6.dp)
        Texto(t.titulo, texto(14.sp, FontWeight.Bold, Color.White), lineas = 1)
        if (t.detalle.isNotBlank()) Texto(t.detalle, texto(12.sp, color = AioColores.Apagado, interlineado = 15.6.sp), lineas = 2)
    }
}

/** Un título de sección (h2 de 20) y su fila de tarjetas (con margen izquierdo de −10 para alinear las portadas). */
@Composable
internal fun SeccionTarjetas(titulo: String, tarjetas: List<TarjetaMusica>, prefijo: String, estado: EstadoMusica, modifier: Modifier = Modifier) {
    if (tarjetas.isEmpty()) return
    ColumnaCss(modifier.fillMaxWidth(), separacion = 2.dp) {
        Texto(titulo, titulo(20.sp), sinCorte = true)
        Box(
            Modifier.fillMaxWidth().clipToBounds().layout { m, c ->
                val d = 10.dp.roundToPx()
                val p = m.measure(c.copy(minWidth = c.maxWidth + d, maxWidth = c.maxWidth + d))
                layout(c.maxWidth, p.height) { p.place(-d, 0) }
            },
        ) {
            FilaCss(
                Modifier.horizontalScroll(rememberScrollState()).padding(start = 0.dp),
                separacion = 4.dp, alinear = AlinearCss.Inicio,
            ) {
                tarjetas.forEachIndexed { i, t -> TarjetaFila(t, "$prefijo:$i:${t.ref.id}", estado) }
            }
        }
    }
}

/** El centro del Inicio. */
@Composable
internal fun CentroInicioMusica(motor: MotorMusica, estado: EstadoMusica, modifier: Modifier = Modifier) {
    val v = motor.vistaInicio()
    val f = estado.filtroInicio
    val accesos = v.accesos.filter { pasa(f, it) }
    val parati = v.hechoParaTi.filter { pasa(f, it) }
    val recientes = v.recientes.filter { pasa(f, it) }
    CajaCss(modifier.clip(RoundedCornerShape(10.dp)).background(FondoPanelMusica)) {
        ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 18.dp, horizontal = 22.dp), separacion = 14.dp) {
            ChipsInicio(estado)
            Texto(v.saludo, titulo(28.sp), sinCorte = true)
            if (accesos.isNotEmpty()) RejillaCss(4, Modifier.fillMaxWidth(), separacion = 10.dp, estirar = true) {
                accesos.forEachIndexed { i, t -> AccesoRapido(t, "acceso:$i:${t.ref.id}", estado) }
            }
            // las filas empiezan 10 a la izquierda para que sus portadas queden alineadas con el resto
            SeccionTarjetas("Hecho para ti", parati, "parati", estado)
            SeccionTarjetas("Escuchado recientemente", recientes, "reciente", estado)
            if (v.vacio && f == FiltroInicio.Todo) {
                MensajeMusica("Aún no escuchas nada aquí. Busca una canción con la lupa de arriba o agrega tus carpetas en Configuración › Música › Música de mi PC.")
            } else if (accesos.isEmpty() && parati.isEmpty() && recientes.isEmpty()) {
                MensajeMusica("No hay nada que mostrar con este filtro.")
            }
        }
        // el degradado de abajo que apaga lo que se desplaza
        Box(
            Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, abajo = 0.dp, alto = 90.dp)
                .background(degradadoLinealCss(180f, 0f to FondoPanelMusica.copy(alpha = 0f), 1f to FondoPanelMusica)),
        )
    }
}

// ───────────── Lo que suena (la columna de la derecha) ─────────────

/** «Letra»: tres renglones de la canción que suena (el de antes, el de ahora y el que sigue) y «Ver la letra completa». */
@Composable
private fun TarjetaLetraInicio(motor: MotorMusica, estado: EstadoMusica, fondo: Color) {
    val l = motor.vistaLetras()
    val letra = l.letra ?: return
    if (letra.lineas.isEmpty()) return
    val i = l.lineaActual.coerceAtLeast(0)
    val primera = (i - 1).coerceAtLeast(0).coerceAtMost((letra.lineas.size - 3).coerceAtLeast(0))
    val lineas = letra.lineas.drop(primera).take(3)
    ColumnaCss(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(fondo).padding(14.dp), separacion = 8.dp) {
        Texto("Letra", texto(12.sp, FontWeight.Bold), sinCorte = true)
        lineas.forEachIndexed { n, ln ->
            val actual = primera + n == l.lineaActual || (!letra.sincronizada)
            Texto(
                ln.texto.ifBlank { "♪" }, texto(15.sp, FontWeight.Bold),
                Modifier.graphicsLayer { alpha = if (actual) 1f else 0.55f },
            )
        }
        FilaCss(Modifier.padding(top = 4.dp)) {
            ChipJuegos(
                "Ver la letra completa", false, Modifier.accion("inicio:letra", 999.dp) { estado.irA(PestanaMusica.Letras) },
                fondo = Color.Black.copy(alpha = 0.3f), color = Color.White,
            )
        }
    }
}

/** La columna de la derecha del Inicio: lo que suena, su portada grande y la letra. */
@Composable
internal fun PanelAhoraMusica(motor: MotorMusica, estado: EstadoMusica, modifier: Modifier = Modifier) {
    val c by remember(motor) { derivedStateOf(structuralEqualityPolicy()) { motor.ahora.actual } }
    val desde by remember(motor) { derivedStateOf(structuralEqualityPolicy()) { motor.ahora.desde } }
    val cancion = c ?: return
    val color = colorMusica(cancion.id, cancion.color)
    val fondoLetra = colorDePortada(cancion.portada, color)
    ColumnaCss(
        modifier.width(300.dp).fillMaxHeight().clip(RoundedCornerShape(10.dp)).background(FondoPanelMusica).padding(16.dp),
        separacion = 12.dp,
    ) {
        Texto(desde?.titulo?.ifBlank { null } ?: cancion.titulo, texto(14.sp, FontWeight.Bold), lineas = 1)
        PortadaCaja(color, cancion.portada, 268.dp, 8.dp)
        ColumnaCss {
            Texto(cancion.titulo, texto(20.sp, FontWeight.ExtraBold), lineas = 1)
            Texto(cancion.artista, texto(14.sp, color = AioColores.Apagado), lineas = 1)
        }
        TarjetaLetraInicio(motor, estado, fondoLetra)
    }
}
