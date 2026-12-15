package com.aio.musica

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.juegos.CampoTexto
import com.aio.juegos.ChipJuegos
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.RejillaCss
import com.aio.ui.Texto
import com.aio.ui.contornoCss
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * MusicaBuscar.dc.html: el campo de búsqueda, los chips, «Resultado principal», «Canciones», «Playlists en internet»
 * y «Encontrado en la letra». La ventana Importar está en ImportarMusica.kt.
 */

private val FondoTarjetaBusqueda = Color(0xFF1E1E1E)
private val FondoCampo = Color(0xFF242424)

/** La etiqueta de 11 px («Letra», «En mi PC», «Coincide con la letra»). */
@Composable
internal fun EtiquetaMusica(texto: String, fondo: Color = AioColores.Boton, color: Color = AioColores.TextoSecundario, modifier: Modifier = Modifier) {
    Boton(modifier, fondo = fondo, forma = RoundedCornerShape(999.dp), relleno = PaddingValues(vertical = 3.dp, horizontal = 8.dp), clase = "chip") {
        Texto(texto, texto(11.sp, color = color), sinCorte = true)
    }
}

/** Una canción de la lista de resultados (42 de portada, etiquetas y duración). */
@Composable
private fun FilaResultado(c: CancionMusica, clave: String, conLetra: Boolean, estado: EstadoMusica, motor: MotorMusica, sonando: Boolean, alElegir: () -> Unit) {
    val acento = LocalAioTema.current.acento
    val objetivo = ObjetivoMenu.Cancion(c)
    LocalObjetivos.current?.put(clave, objetivo)
    FilaCss(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).accion(clave, 6.dp, alElegir = alElegir)
            .clicDerecho { p -> estado.menu = MenuMusica(objetivo, ancla = p) }
            .padding(vertical = 7.dp, horizontal = 10.dp),
        separacion = 12.dp,
    ) {
        PortadaCaja(colorMusica(c.id, c.color), c.portada, 42.dp, 4.dp)
        ColumnaCss(Modifier.pesoCss(1f)) {
            Texto(c.titulo, texto(14.sp, FontWeight.SemiBold, if (sonando) acento else AioColores.Texto), lineas = 1)
            Texto(c.artista, texto(12.sp, color = AioColores.Apagado), lineas = 1)
        }
        if (conLetra) EtiquetaMusica("Letra")
        if (c.origen == OrigenCancion.MiPc) EtiquetaMusica("En mi PC")
        when (c.descarga) {
            EstadoDescarga.Bajando -> Texto("${c.progreso} %", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            EstadoDescarga.EnCola -> Texto("En cola", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            else -> Unit
        }
        CajaCss(Modifier.width(40.dp), alineacion = Alignment.CenterEnd) {
            Texto(if (c.duracionSeg > 0) c.duracion else "", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
    }
}

/** El campo de búsqueda de 50 de alto, redondo, con el contorno blanco de 2 y la ayuda a la derecha. */
@Composable
private fun CampoBuscar(estado: EstadoMusica) {
    val pedir = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (estado.busqueda.isEmpty()) runCatching { pedir.requestFocus() } }
    FilaCss(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)).background(FondoCampo)
            .contornoCss(2.dp, Color.White, 999.dp)
            .accion(ClaveCampoMusica, 25.dp, anillo = false) { runCatching { pedir.requestFocus() } }
            .padding(horizontal = 16.dp),
        separacion = 12.dp,
    ) {
        AioIcono(AioIconos.Buscar, AioColores.Texto, 20.dp)
        CampoTexto(
            estado.busqueda, estado.busqueda.ifEmpty { "Busca canciones, artistas, álbumes o un pedazo de la letra" },
            texto(16.sp, color = if (estado.busqueda.isEmpty()) AioColores.Apagado else AioColores.Texto),
            alCambiar = { estado.busqueda = it }, modifier = Modifier.pesoCss(1f), pedir = pedir,
        )
        if (estado.busqueda.isNotEmpty()) {
            Texto("Busca canciones, artistas, álbumes o un pedazo de la letra", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            Box0(Modifier.accion("buscar:borrar", 9.dp) { estado.busqueda = "" }) { AioIcono(AioIconos.Cerrar, AioColores.TextoSecundario, 18.dp) }
        }
    }
}

@Composable
private fun Box0(modifier: Modifier, contenido: @Composable () -> Unit) = androidx.compose.foundation.layout.Box(modifier) { contenido() }

/** El fragmento de la letra con lo buscado marcado con el color principal. */
@Composable
private fun FragmentoLetra(fragmento: String, buscado: String) {
    val acento = LocalAioTema.current.acento
    val texto = remember(fragmento, buscado) {
        buildAnnotatedString {
            val b = buscado.trim()
            var desde = 0
            val bajo = fragmento.lowercase()
            val q = b.lowercase()
            while (q.isNotEmpty()) {
                val i = bajo.indexOf(q, desde)
                if (i < 0) break
                append(fragmento.substring(desde, i))
                withStyle(SpanStyle(background = acento, color = Color.White)) { append(fragmento.substring(i, i + q.length)) }
                desde = i + q.length
            }
            append(fragmento.substring(desde))
        }
    }
    Texto(texto, texto(14.sp, color = AioColores.TextoSecundario, interlineado = 21.sp))
}

/** La búsqueda (pestaña Buscar de escritorio). */
@Composable
internal fun BuscarMusica(motor: MotorMusica, estado: EstadoMusica, modifier: Modifier = Modifier) {
    // se busca al dejar de escribir
    var texto by remember { mutableStateOf(estado.busqueda) }
    LaunchedEffect(estado.busqueda) { if (texto != estado.busqueda) kotlinx.coroutines.delay(400); texto = estado.busqueda }
    val f = estado.filtroBuscar
    val v = motor.vistaBuscar(texto, f)
    val sonando = idSonando(motor)
    val acento = LocalAioTema.current.acento
    val canciones = v.canciones.filter {
        when (f) {
            FiltroBuscarMusica.EnMiPc -> it.origen == OrigenCancion.MiPc
            FiltroBuscarMusica.Descargado -> it.descargada
            else -> true
        }
    }
    val muestraCanciones = f in setOf(FiltroBuscarMusica.Todo, FiltroBuscarMusica.Canciones, FiltroBuscarMusica.EnMiPc, FiltroBuscarMusica.Descargado)
    val muestraPrincipal = f == FiltroBuscarMusica.Todo || f == FiltroBuscarMusica.Letras
    fun reproducirDe(lista: List<CancionMusica>, i: Int) { motor.guardarBusqueda(texto); motor.reproducir(lista, i) }
    ColumnaCss(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 18.dp, horizontal = 22.dp), separacion = 14.dp) {
        CampoBuscar(estado)
        FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, envolver = true) {
            FiltroBuscarMusica.entries.forEach { fi ->
                val el = fi == f
                ChipJuegos(fi.titulo, el, Modifier.accion("filtroBus:${fi.name}", 999.dp) { estado.filtroBuscar = fi },
                    fondo = if (el) Color.White else null, color = if (el) Color.Black else null)
            }
        }
        if (texto.isBlank()) {
            if (v.recientes.isNotEmpty()) {
                Texto("Búsquedas recientes", titulo(20.sp), sinCorte = true)
                FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, envolver = true) {
                    v.recientes.forEach { r -> ChipJuegos(r, false, Modifier.accion("reciente:$r", 999.dp) { estado.busqueda = r }) }
                }
            }
            MensajeMusica("Escribe lo que buscas; también sirve un pedazo de la letra.")
            return@ColumnaCss
        }
        val principal = v.principal?.takeIf { muestraPrincipal }
        if (principal != null || (muestraCanciones && canciones.isNotEmpty())) {
            FilaCss(Modifier.fillMaxWidth(), separacion = 18.dp, alinear = AlinearCss.Estirar) {
                if (principal != null) ColumnaCss(Modifier.width(330.dp), separacion = 10.dp) {
                    Texto("Resultado principal", titulo(20.sp), sinCorte = true)
                    val clave = "principal:${principal.id}"
                    LocalObjetivos.current?.put(clave, ObjetivoMenu.Cancion(principal))
                    ColumnaCss(
                        Modifier.pesoCss(1f).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(FondoTarjetaBusqueda)
                            .accion(clave, 10.dp) { reproducirDe(listOf(principal) + canciones.filter { it.id != principal.id }, 0) }
                            .clicDerecho { p -> estado.menu = MenuMusica(ObjetivoMenu.Cancion(principal), ancla = p) }
                            .padding(18.dp),
                        separacion = 12.dp,
                    ) {
                        PortadaCaja(colorMusica(principal.id, principal.color), principal.portada, 92.dp, 6.dp)
                        Texto(principal.titulo, texto(28.sp, FontWeight.ExtraBold), lineas = 1)
                        FilaCss(separacion = 8.dp) {
                            Texto("Canción · ${principal.artista}", texto(12.sp, color = AioColores.Apagado), lineas = 1)
                            if (v.principalPorLetra) EtiquetaMusica("Coincide con la letra", acento, Color.White)
                        }
                    }
                }
                if (muestraCanciones && canciones.isNotEmpty()) ColumnaCss(Modifier.pesoCss(1f), separacion = 6.dp) {
                    Texto("Canciones", titulo(20.sp), Modifier.padding(bottom = 4.dp), sinCorte = true)
                    canciones.forEachIndexed { i, c ->
                        FilaResultado(c, "res:$i:${c.id}", c.id in v.conLetra, estado, motor, c.id == sonando) { reproducirDe(canciones, i) }
                    }
                }
            }
        }
        if (v.playlists.isNotEmpty() && (f == FiltroBuscarMusica.Todo || f == FiltroBuscarMusica.Playlists)) ColumnaCss(Modifier.fillMaxWidth(), separacion = 10.dp) {
            FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
                Texto("Playlists en internet", titulo(20.sp), sinCorte = true)
                Texto("Busca por nombre, no hace falta el enlace", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
            RejillaCss(3, Modifier.fillMaxWidth(), separacion = 12.dp, estirar = true) {
                v.playlists.forEachIndexed { i, p ->
                    ColumnaCss(Modifier.tarjeta(16.dp, FondoTarjetaBusqueda).padding(14.dp), separacion = 8.dp) {
                        FilaCss(separacion = 10.dp) {
                            PortadaCaja(colorMusica(p.enlace), p.portada, 46.dp, 6.dp)
                            ColumnaCss {
                                Texto(p.titulo, texto(14.sp, FontWeight.Bold), lineas = 1)
                                Texto(listOfNotNull(p.servicio, p.canciones?.let { "$it canciones" }).joinToString(" · "), texto(12.sp, color = AioColores.Apagado), lineas = 1)
                            }
                        }
                        if (p.coincideNombre) FilaCss { EtiquetaMusica("Coincide con tu nombre", acento, Color.White) }
                        FilaCss(separacion = 8.dp, envolver = true) {
                            Boton(
                                Modifier.accion("pl:$i", 12.dp) {
                                    if (p.ref != null) estado.abrirColeccion(p.ref) else { estado.importar = p.enlace; motor.importar(p.enlace) }
                                },
                                relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp),
                            ) { Texto(if (p.ref != null) "Abrir playlist" else "Importar a mis playlists", texto(12.sp), sinCorte = true) }
                        }
                    }
                }
            }
        }
        if (v.porLetra.isNotEmpty() && (f == FiltroBuscarMusica.Todo || f == FiltroBuscarMusica.Letras)) ColumnaCss(Modifier.fillMaxWidth(), separacion = 10.dp) {
            Texto("Encontrado en la letra", titulo(20.sp), sinCorte = true)
            RejillaCss(3, Modifier.fillMaxWidth(), separacion = 12.dp, estirar = true) {
                v.porLetra.forEachIndexed { i, l ->
                    val objetivo = ObjetivoMenu.Cancion(l.cancion)
                    ColumnaCss(
                        Modifier.tarjeta(16.dp, FondoTarjetaBusqueda).accion("letra:$i", 16.dp) { reproducirDe(v.porLetra.map { it.cancion }, i) }
                            .clicDerecho { p -> estado.menu = MenuMusica(objetivo, ancla = p) }.padding(14.dp),
                        separacion = 8.dp,
                    ) {
                        FilaCss(separacion = 10.dp) {
                            PortadaCaja(colorMusica(l.cancion.id, l.cancion.color), l.cancion.portada, 40.dp, 4.dp)
                            ColumnaCss {
                                Texto(l.cancion.titulo, texto(14.sp, FontWeight.Bold), lineas = 1)
                                Texto(l.cancion.artista, texto(12.sp, color = AioColores.Apagado), lineas = 1)
                            }
                        }
                        FragmentoLetra(l.fragmento, texto)
                    }
                }
            }
        }
        if (f == FiltroBuscarMusica.Todo || f == FiltroBuscarMusica.Albumes) SeccionTarjetas("Álbumes", v.albumes, "alb", estado)
        if (f == FiltroBuscarMusica.Todo || f == FiltroBuscarMusica.Artistas) SeccionTarjetas("Artistas", v.artistas, "art", estado)
        val nada = (principal == null && canciones.isEmpty() && v.porLetra.isEmpty() && v.albumes.isEmpty() && v.artistas.isEmpty() && v.playlists.isEmpty())
        when {
            v.carga == CargaMusica.Cargando -> MensajeMusica("Buscando «$texto»…")
            v.carga == CargaMusica.Error -> MensajeMusica(v.mensaje ?: "No se pudo buscar.")
            nada -> MensajeMusica("No se encontró «$texto».")
        }
    }
}
