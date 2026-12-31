package com.aio.musica

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.cine.EnTecla
import com.aio.cine.TecladoAio
import com.aio.cine.escribirEn
import com.aio.entrada.Boton as BotonEntrada
import com.aio.entrada.LocalDespachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarMapa
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.entrada.verticalConDedo
import com.aio.juegos.CampoTexto
import com.aio.ui.AioColores
import com.aio.ui.Texto
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlinx.coroutines.delay

/** Buscar la letra a mano: [conMando] abre el teclado de AIO (se escribe con el control); si no, una caja para el teclado. */
data class BuscarLetraMusica(val conMando: Boolean)

private const val ClaveCampoLetra = "bletra:campo"
private fun claveResultado(i: Int) = "bletra:r:$i"

/**
 * La ventana para buscar la letra de la canción que suena escribiendo su nombre (por si está mal escrito y la búsqueda
 * automática no la encuentra). Se llena con el título de la canción y busca al dejar de escribir; la lista muestra al
 * menos 5 renglones. Al elegir una, queda ligada a la canción ([MotorMusica.elegirLetra]).
 */
@Composable
internal fun BuscarLetraVentana(motor: MotorMusica, estado: EstadoMusica, b: BuscarLetraMusica, focoRaiz: FocusRequester?) {
    val p = LocalPaleta.current
    val cancion = motor.ahora.actual
    val inicial = remember { cancion?.titulo?.let(::tituloParaBuscar).orEmpty() }
    var escrito by remember { mutableStateOf(inicial) }
    var resultados by remember { mutableStateOf<List<LetraEncontrada>>(emptyList()) }
    var buscando by remember { mutableStateOf(false) }
    var buscado by remember { mutableStateOf<String?>(null) }
    // cambia para buscar ya (Buscar o Enter) sin esperar
    var ahora by remember { mutableIntStateOf(0) }
    val pedir = remember { FocusRequester() }
    val mapa = remember { MapaEnfoque().apply { enfocado = if (b.conMando) EnTecla("q") else null } }
    AnotarMapa(estado, mapa)
    val despachador = LocalDespachador.current
    fun cerrar() { estado.buscarLetra = null }
    ManejarMapa(mapa) { e ->
        if (e.tipo == TipoEvento.Pulsar && e.boton == BotonEntrada.B) {
            if (despachador?.escribiendo == true) runCatching { focoRaiz?.requestFocus() } else cerrar()
            true
        } else if (e.tipo == TipoEvento.Pulsar && e.boton == BotonEntrada.X && b.conMando) {
            // X borra una letra, como la tecla Borrar
            escrito = escribirEn(escrito, "Borrar"); true
        } else e.boton != BotonEntrada.Guia && e.boton != BotonEntrada.Menu
    }
    // con el ratón se escribe enseguida en la caja
    LaunchedEffect(Unit) { if (!b.conMando) { delay(50); runCatching { pedir.requestFocus() } } }
    // busca al dejar de escribir (al abrir, con el título de la canción)
    LaunchedEffect(escrito, ahora) {
        val q = escrito.trim()
        if (q.length < 2) { resultados = emptyList(); buscado = null; buscando = false; return@LaunchedEffect }
        if (q == buscado && ahora == 0) return@LaunchedEffect
        // al abrir (con el título) y con Buscar o Enter, enseguida; al escribir, cuando se deja de escribir
        if (ahora == 0 && !(buscado == null && q == inicial)) delay(650L)
        buscando = true
        val r = try { motor.buscarLetras(q) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { emptyList() }
        resultados = r
        buscado = q
        buscando = false
        ahora = 0
    }
    fun elegir(l: LetraEncontrada) {
        motor.elegirLetra(l)
        cerrar()
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
            Column(
                Modifier.width(if (b.conMando) 470.dp else 540.dp).clip(RoundedCornerShape(p.radioPanel)).background(p.elevado).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Texto("Buscar letra", titulo(20.sp), sinCorte = true)
                        cancion?.let { Texto("Para «${it.titulo}» · ${it.artista}", tm(12, color = p.secundario), lineas = 1) }
                    }
                    IconoMusica(com.aio.ui.AioIconos.Cerrar, "bletra:cerrar", Color.White, fondo = Color.White.copy(alpha = 0.08f)) { cerrar() }
                }
                // la caja: con el ratón se escribe en ella; con el control solo enseña lo escrito con el teclado de AIO
                Box(
                    Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF242424))
                        .let { if (b.conMando) it else it.accion(ClaveCampoLetra, 10.dp) { runCatching { pedir.requestFocus() } } }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    val estilo = texto(14.sp, color = if (escrito.isEmpty()) AioColores.Apagado else AioColores.Texto)
                    if (b.conMando) Texto(escrito.ifEmpty { "Nombre de la canción" } + if (escrito.isNotEmpty()) "▏" else "", estilo, lineas = 1)
                    else CampoTexto(
                        escrito, escrito.ifEmpty { "Escribe el nombre de la canción" }, estilo, alCambiar = { escrito = it },
                        modifier = Modifier.fillMaxWidth(), pedir = pedir, alEnter = { ahora++ }, etiquetaListo = "Buscar", tecladoEnPantalla = false,
                    )
                }
                if (b.conMando) TecladoAio(alEscribir = { t -> escrito = escribirEn(escrito, t) }, alListo = { ahora++ }, claveListo = "bletra:buscar")
                // la lista: deja ver al menos 5 renglones y se desplaza si hay más
                val alto = 5 * 56 + 4 * 4
                Box(Modifier.fillMaxWidth().heightIn(min = alto.dp, max = (alto + 60).dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.2f))) {
                    when {
                        buscando && resultados.isEmpty() -> AvisoBuscarLetra("Buscando letras…")
                        resultados.isEmpty() -> AvisoBuscarLetra(
                            when {
                                escrito.trim().length < 2 -> "Escribe el nombre de la canción."
                                buscado != null -> "No hay letras con ese nombre. Revisa cómo está escrito."
                                else -> "Buscando letras…"
                            },
                        )
                        else -> Column(Modifier.fillMaxWidth().verticalConDedo(rememberScrollState()).padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            resultados.forEachIndexed { i, l -> FilaLetraEncontrada(l, claveResultado(i), mapa.enfocado == claveResultado(i)) { elegir(l) } }
                        }
                    }
                }
                Texto(
                    if (buscando && resultados.isNotEmpty()) "Buscando…"
                    else if (cancion?.descarga == EstadoDescarga.Descargada) "La que elijas se guarda con la canción."
                    else "La que elijas queda ligada a esta canción cada vez que suene.",
                    tm(12, color = p.secundario), lineas = 2,
                )
            }
        }
    }
}

@Composable
private fun AvisoBuscarLetra(t: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 16.dp), contentAlignment = Alignment.Center) {
        Texto(t, tm(13, color = Color.White.copy(alpha = 0.7f)), lineas = 2)
    }
}

/** Un renglón de la lista: título, artista (y álbum), si es sincronizada y su primer verso. */
@Composable
private fun FilaLetraEncontrada(l: LetraEncontrada, clave: String, enfocada: Boolean, alElegir: () -> Unit) {
    val p = LocalPaleta.current
    Row(
        Modifier.fillMaxWidth().height(56.dp).accion(clave, 8.dp, alElegir = alElegir).clip(RoundedCornerShape(8.dp))
            .background(if (enfocada) Color.White.copy(alpha = 0.14f) else Color.Transparent).padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Texto(l.titulo, tm(14, FontWeight.SemiBold), lineas = 1)
            Texto(listOfNotNull(l.artista, l.album).joinToString(" · ") + if (l.muestra.isNotEmpty()) " — «${l.muestra}»" else "", tm(12, color = p.secundario), lineas = 1)
        }
        if (l.sincronizada) Texto("Sincronizada", tm(11, FontWeight.SemiBold, p.acento), sinCorte = true)
        if (l.duracionSeg > 0) Texto("%d:%02d".format(l.duracionSeg / 60, l.duracionSeg % 60), tm(12, color = p.secundario), sinCorte = true)
    }
}

/** «Luces de neón (Remastered 2011) [Official Video]» → «Luces de neón»: lo que se escribe al abrir. */
internal fun tituloParaBuscar(t: String): String =
    t.replace(Regex("""\s*[(\[][^)\]]*[)\]]"""), "").replace(Regex("""\s+-\s+.*$"""), "").trim().ifEmpty { t.trim() }
