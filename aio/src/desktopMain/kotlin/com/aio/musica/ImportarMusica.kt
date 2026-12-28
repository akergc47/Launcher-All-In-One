package com.aio.musica

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton as BotonEntrada
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarMapa
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.juegos.CampoTexto
import com.aio.juegos.ChipJuegos
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.pesoCss
import com.aio.ui.sombras
import com.aio.ui.texto
import com.aio.ui.BarraProgreso

/*
 * La ventana «Importar playlist» (MusicaBuscar__importar): pega un enlace o elige un archivo; AIO busca cada canción
 * y arma tu playlist. Se ve el avance y lo que quedó por revisar.
 */
@Composable
internal fun ImportarMusica(motor: MotorMusica, estado: EstadoMusica, enlace: String, focoRaiz: FocusRequester?) {
    val imp = motor.vistaImportacion()
    val mapa = remember { MapaEnfoque() }
    AnotarMapa(estado, mapa)
    val pedir = remember { FocusRequester() }
    val acento = LocalPaleta.current.acento
    fun cerrar() { motor.cerrarImportacion(); estado.importar = null; estado.revisando = false }
    fun empezar() { if (enlace.isNotBlank()) motor.importar(enlace.trim()) }
    ManejarMapa(mapa) { e ->
        if (e.boton == BotonEntrada.Guia || e.boton == BotonEntrada.Menu) return@ManejarMapa false
        if (e.tipo != TipoEvento.Pulsar) return@ManejarMapa true
        if (e.boton == BotonEntrada.B) {
            if (mapa.enfocado == ClaveCampoMusica) { runCatching { focoRaiz?.requestFocus() }; mapa.enfocado = null } else cerrar()
        }
        true
    }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        CajaCss(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)), alineacion = androidx.compose.ui.Alignment.Center) {
            ColumnaCss(
                Modifier.width(400.dp)
                    .sombras(12f, Sombra(Color.Black.copy(alpha = 0.6f), y = 20f, desenfoque = 50f))
                    .clip(RoundedCornerShape(LocalPaleta.current.radioPanel)).background(LocalPaleta.current.elevado).border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(LocalPaleta.current.radioPanel))
                    .padding(1.dp).padding(16.dp),
                separacion = 12.dp,
            ) {
                FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                    Texto("Importar playlist", texto(16.sp, FontWeight.Bold), sinCorte = true)
                    IbMusica(AioIconos.Cerrar, Modifier.accion("imp:cerrar", 12.dp) { cerrar() }, tamano = 30.dp, tamanoIcono = 16.dp)
                }
                Texto(
                    "Pega el enlace de una playlist pública o elige un archivo. AIO busca cada canción y arma tu playlist.",
                    texto(12.sp, color = AioColores.Apagado, interlineado = 17.4.sp),
                )
                FilaCss(
                    Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF242424))
                        .accion(ClaveCampoMusica, 10.dp) { runCatching { pedir.requestFocus() } }.padding(horizontal = 12.dp),
                    separacion = 8.dp,
                ) {
                    AioIcono(AioIconos.i095, AioColores.Texto, 16.dp)
                    CampoTexto(
                        enlace, enlace.ifEmpty { "Pega un enlace…" }, texto(12.sp, color = if (enlace.isEmpty()) AioColores.Apagado else AioColores.Texto),
                        alCambiar = { estado.importar = it }, modifier = Modifier.pesoCss(1f), pedir = pedir, alEnter = { empezar() },
                    )
                }
                FilaCss(Modifier.fillMaxWidth(), separacion = 6.dp, envolver = true) {
                    ServiciosImportar.forEach { s ->
                        if (s == ServiciosImportar.last()) {
                            ChipJuegos(s, false, Modifier.accion("imp:archivo", 999.dp) {
                                com.aio.sistema.VentanasNativas.archivo("Playlist (.m3u, .m3u8, .csv)", listOf("m3u", "m3u8", "csv")) { estado.importar = it.absolutePath; motor.importar(it.absolutePath) }
                            }, tamano = 12.sp)
                        } else ChipJuegos(s, false, Modifier, tamano = 12.sp)
                    }
                }
                if (enlace.isNotBlank()) Boton(
                    Modifier.fillMaxWidth().accion("imp:importar", 12.dp) { empezar() }, fondo = acento, justificar = Justificar.Centro,
                ) { Texto("Importar", texto(14.sp, FontWeight.Bold), sinCorte = true) }
                Boton(
                    Modifier.fillMaxWidth().accion("imp:carpeta", 12.dp) { elegirCarpeta { motor.agregarCarpetaPc(it); estado.aviso = "Se agregó la carpeta." } },
                    fondo = Color.White.copy(alpha = 0.08f),
                ) {
                    AioIcono(AioIconos.Carpeta, AioColores.Texto, 16.dp)
                    CajaCss(Modifier.pesoCss(1f), alineacion = androidx.compose.ui.Alignment.Center) {
                        Texto("Agregar carpeta de mi PC", texto(14.sp), sinCorte = true)
                    }
                }
                if (imp != null) ColumnaCss(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF1E1E1E)).padding(12.dp), separacion = 8.dp) {
                    if (imp.error != null) Texto(imp.error, texto(12.sp, color = AioColores.Rojo)) else {
                        Texto("Importando «${imp.nombre}»", texto(12.sp, FontWeight.Bold), lineas = 1)
                        BarraProgreso(if (imp.total > 0) imp.revisadas.toFloat() / imp.total else 0f, Modifier.fillMaxWidth(), alto = 6.dp, riel = Color(0xFF333333), color = acento)
                        Texto(
                            "${imp.encontradas} de ${imp.total} encontradas · ${imp.porRevisar.size} por revisar" + if (imp.terminada) "" else "…",
                            texto(12.sp, color = AioColores.Apagado),
                        )
                        FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, envolver = true) {
                            if (imp.porRevisar.isNotEmpty()) ChipJuegos(
                                if (estado.revisando) "Ocultar" else "Revisar las ${imp.porRevisar.size}", false,
                                Modifier.accion("imp:revisar", 999.dp) { estado.revisando = !estado.revisando }, tamano = 12.sp,
                            )
                            if (imp.terminada && imp.playlistId != null) ChipJuegos("Abrir la playlist", false, Modifier.accion("imp:abrir", 999.dp) {
                                val id = imp.playlistId
                                cerrar()
                                estado.irAColeccion(RefColeccion(TipoColeccion.Playlist, id, imp.nombre))
                            }, tamano = 12.sp)
                        }
                        if (estado.revisando) imp.porRevisar.take(8).forEachIndexed { i, r ->
                            ColumnaCss(Modifier.fillMaxWidth(), separacion = 4.dp) {
                                Texto(r.original, texto(12.sp, FontWeight.SemiBold), lineas = 1)
                                Texto(r.propuesta?.let { "¿${it.titulo} · ${it.artista}?" } ?: "No se halló", texto(11.sp, color = AioColores.Apagado), lineas = 1)
                                FilaCss(separacion = 6.dp) {
                                    if (r.propuesta != null) ChipJuegos("Agregar", false, Modifier.accion("rev:si:$i", 999.dp) { motor.resolverRevision(i) }, tamano = 12.sp)
                                    ChipJuegos("Quitar", false, Modifier.accion("rev:no:$i", 999.dp) { motor.resolverRevision(i, descartar = true) }, tamano = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
