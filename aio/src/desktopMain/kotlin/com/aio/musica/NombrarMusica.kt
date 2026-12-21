package com.aio.musica

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton as BotonEntrada
import com.aio.entrada.LocalDespachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarMapa
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.juegos.CampoTexto
import com.aio.ui.AioColores
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.Texto
import com.aio.ui.texto
import com.aio.ui.titulo

/** La ventana para ponerle nombre a una playlist nueva o cambiarle el nombre a una tuya. */
@Composable
internal fun NombrarPlaylistVentana(motor: MotorMusica, estado: EstadoMusica, n: NombrarPlaylist, focoRaiz: FocusRequester?) {
    val pedir = remember { FocusRequester() }
    // su propio enfoque: la caja (A abre el teclado), Cancelar y Crear; B suelta la caja o cierra
    val mapa = remember { MapaEnfoque().apply { enfocado = "nombrar:campo" } }
    AnotarMapa(estado, mapa)
    val despachador = LocalDespachador.current
    ManejarMapa(mapa) { e ->
        if (e.tipo == TipoEvento.Pulsar && e.boton == BotonEntrada.B) {
            if (despachador?.escribiendo == true) runCatching { focoRaiz?.requestFocus() } else estado.nombrar = null
            true
        } else e.boton != BotonEntrada.Guia && e.boton != BotonEntrada.Menu && e.boton != BotonEntrada.MenuRapido
    }
    fun aceptar() {
        val nombre = n.nombre.trim()
        if (nombre.isEmpty()) return
        estado.nombrar = null
        if (n.id != null) {
            motor.renombrarPlaylist(n.id, nombre)
            estado.aviso = "Se renombró la playlist."
        } else {
            val id = if (n.desde != null) { motor.agregarColeccionAPlaylist(n.desde, null); null } else motor.crearPlaylist(nombre, n.canciones)
            estado.aviso = "Se creó «$nombre»."
            if (id != null && n.canciones.isEmpty()) estado.abrirColeccion(RefColeccion(TipoColeccion.Playlist, id, nombre))
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
    CajaCss(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)), alineacion = Alignment.Center) {
        ColumnaCss(Modifier.width(420.dp).clip(RoundedCornerShape(LocalPaleta.current.radioPanel)).background(LocalPaleta.current.elevado).padding(20.dp), separacion = 14.dp) {
            Texto(if (n.id != null) "Renombrar playlist" else "Nueva playlist", titulo(20.sp), sinCorte = true)
            CajaCss(
                Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF242424))
                    .accion("nombrar:campo", 10.dp) { runCatching { pedir.requestFocus() } }.padding(horizontal = 14.dp),
                alineacion = Alignment.CenterStart,
            ) {
                CampoTexto(n.nombre, n.nombre.ifEmpty { "Nombre de la playlist" }, texto(14.sp, color = if (n.nombre.isEmpty()) AioColores.Apagado else AioColores.Texto),
                    alCambiar = { estado.nombrar = n.copy(nombre = it) }, modifier = Modifier.fillMaxWidth(), pedir = pedir, alEnter = { aceptar() })
            }
            FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp, justificar = Justificar.Fin) {
                BotonTextoMusica("Cancelar", "nombrar:cancelar") { estado.nombrar = null }
                BotonTextoMusica(if (n.id != null) "Guardar" else "Crear", "nombrar:ok", principal = true) { aceptar() }
            }
        }
    }
    }
}
