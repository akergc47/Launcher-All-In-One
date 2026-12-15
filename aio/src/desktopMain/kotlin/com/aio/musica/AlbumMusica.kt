package com.aio.musica

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.Sombra
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.sombras
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * MusicaAlbum.dc.html: la página de un álbum o una playlist (cabecera con el color de la portada, acciones y la lista de
 * canciones) y el menú de clic derecho con su submenú «Buscar ›».
 */

/** Lo que dice la derecha de una canción según su descarga. */
@Composable
private fun EstadoDescargaFila(c: CancionMusica) {
    when (c.descarga) {
        EstadoDescarga.Descargada -> AioIcono(AioIconos.Descargar, AioColores.Verde, 15.dp, Modifier.medida("caja", "dl"))
        EstadoDescarga.Bajando -> Texto("${c.progreso} %", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        EstadoDescarga.EnCola -> Texto("En cola", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        EstadoDescarga.Error -> Texto("Falló", texto(12.sp, color = AioColores.Rojo), sinCorte = true)
        EstadoDescarga.No -> if (c.origen == OrigenCancion.MiPc) Texto("En mi PC", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
    }
}

/** Una canción de la lista (48 de alto): número, título y artista, su descarga y la duración. */
@Composable
internal fun FilaCancionMusica(
    c: CancionMusica,
    clave: String,
    numero: Int?,
    motor: MotorMusica,
    estado: EstadoMusica,
    sonando: Boolean,
    enPlaylist: String? = null,
    extra: String? = null,
    alElegir: () -> Unit,
) {
    val acento = LocalAioTema.current.acento
    val objetivo = ObjetivoMenu.Cancion(c, enPlaylist)
    LocalObjetivos.current?.put(clave, objetivo)
    val menuAbierto = (estado.menu?.objetivo as? ObjetivoMenu.Cancion)?.cancion?.id == c.id
    FilaCss(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(if (menuAbierto) FondoGrisMusica else Color.Transparent)
            .accion(clave, 6.dp, alElegir = alElegir)
            .clicDerecho { p -> estado.menu = MenuMusica(objetivo, ancla = p) }
            .padding(vertical = 8.dp, horizontal = 12.dp),
        separacion = 14.dp,
    ) {
        if (numero != null) CajaCss(Modifier.width(18.dp), alineacion = Alignment.CenterEnd) {
            Texto("$numero", texto(14.sp, color = AioColores.Apagado), sinCorte = true)
        }
        ColumnaCss(Modifier.pesoCss(1f)) {
            Texto(c.titulo, texto(14.sp, FontWeight.SemiBold, if (sonando) acento else AioColores.Texto), lineas = 1)
            Texto(listOfNotNull(c.artista, extra).joinToString(" · "), texto(12.sp, color = AioColores.Apagado), lineas = 1)
        }
        EstadoDescargaFila(c)
        CajaCss(Modifier.width(44.dp), alineacion = Alignment.CenterEnd) {
            Texto(if (c.duracionSeg > 0) c.duracion else "", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
    }
}

/** «Los Satélites · 2024 · …»: lo de antes del primer « · » va en negritas. */
private fun detalleConArtista(d: String): AnnotatedString = buildAnnotatedString {
    val i = d.indexOf(" · ")
    if (i < 0) append(d) else {
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(d.substring(0, i)) }
        append(d.substring(i))
    }
}

/** La cabecera: portada de 190 con sombra, «Álbum», el título de 52 y la línea con el artista. */
@Composable
private fun CabeceraColeccion(v: VistaColeccionMusica, fondo: Color, color: Color) {
    FilaCss(
        Modifier.fillMaxWidth().background(fondo).padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 18.dp),
        separacion = 22.dp, alinear = AlinearCss.Fin,
    ) {
        Box(Modifier.sombras(4f, Sombra(Color.Black.copy(alpha = 0.5f), y = 10f, desenfoque = 30f))) {
            PortadaCaja(color, v.portada, 190.dp, 4.dp)
        }
        ColumnaCss(separacion = 6.dp) {
            Texto(v.tipo, texto(12.sp, FontWeight.SemiBold), sinCorte = true)
            Texto(v.titulo, titulo(52.sp, espaciado = (-1).sp), lineas = 1)
            Texto(detalleConArtista(v.detalle), texto(12.sp), lineas = 2)
        }
    }
}

/** La fila de acciones: reproducir, aleatorio, descarga, guardar y más. */
@Composable
private fun AccionesColeccion(motor: MotorMusica, estado: EstadoMusica, v: VistaColeccionMusica, ref: RefColeccion) {
    val acento = LocalAioTema.current.acento
    val objetivo = ObjetivoMenu.Lista(
        TarjetaMusica(ref, v.titulo, v.tipo, v.portada, v.descargada, color = v.color),
        editable = v.editable, conEnlace = v.enlace != null,
    )
    FilaCss(Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 24.dp), separacion = 16.dp) {
        Box(
            Modifier.medida("caja", "playgrande").size(54.dp).clip(CircleShape).background(acento)
                .accion("col:reproducir", 27.dp) { motor.reproducir(v.canciones, 0, false, ref) },
            contentAlignment = Alignment.Center,
        ) { AioIcono(AioIconos.Jugar, Color.White, 22.dp) }
        IbMusica(AioIconos.Aleatorio, Modifier.accion("col:aleatorio", 12.dp) {
            motor.reproducir(v.canciones, v.canciones.indices.randomOrNull() ?: 0, true, ref)
        }, tamano = 40.dp, tamanoIcono = 22.dp)
        if (ref.tipo != TipoColeccion.EnMiPc) {
            val bajando = v.bajando > 0
            IbMusica(
                AioIconos.Descargar,
                Modifier.accion("col:descargar", 16.dp) { if (v.descargada) Unit else motor.descargarColeccion(ref) }
                    .let { if (v.descargada) it.border(2.dp, AioColores.Verde, CircleShape) else it },
                tamano = 32.dp, tamanoIcono = 16.dp, redondo = true,
                color = if (v.descargada || bajando) AioColores.Verde else AioColores.TextoSecundario,
            )
        }
        if (ref.tipo in setOf(TipoColeccion.Album, TipoColeccion.PlaylistInternet)) {
            IbMusica(
                if (v.guardada) com.aio.ui.rellenar(AioIconos.Corazon) else AioIconos.Corazon,
                Modifier.accion("col:guardar", 12.dp) { motor.alternarGuardado(ref) }, tamano = 40.dp, tamanoIcono = 22.dp,
                color = if (v.guardada) AioColores.Verde else AioColores.TextoSecundario,
            )
        }
        IbMusica(AioIconos.MasOpciones, Modifier.accion("col:mas", 12.dp) { estado.menu = MenuMusica(objetivo, ancla = Offset(616f, 392f)) }, tamano = 40.dp, tamanoIcono = 22.dp)
        val texto = when {
            v.bajando > 0 -> "Bajando ${v.bajando} · ${v.progreso} %"
            v.canciones.isNotEmpty() && ref.tipo != TipoColeccion.EnMiPc -> "Con letras y portada para escuchar sin conexión"
            else -> null
        }
        if (texto != null) Texto(texto, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
    }
}

/** Una playlist, un álbum, Me gusta, Descargas, En mi PC o lo de «Buscar ›». */
@Composable
internal fun AlbumMusica(motor: MotorMusica, estado: EstadoMusica, ref: RefColeccion, modifier: Modifier = Modifier) {
    val v = motor.vistaColeccion(ref)
    val sonando = idSonando(motor)
    val color = colorMusica(ref.id, v.color)
    val dePortada = colorDePortada(v.portada, color)
    ColumnaCss(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        CabeceraColeccion(v, oscurecerMusica(dePortada), color)
        AccionesColeccion(motor, estado, v, ref)
        ColumnaCss(Modifier.fillMaxWidth().padding(horizontal = 12.dp), separacion = 2.dp) {
            v.canciones.forEachIndexed { i, c ->
                FilaCancionMusica(c, "c:${ref.id}:$i", i + 1, motor, estado, c.id == sonando, enPlaylist = if (v.editable) ref.id else null) {
                    motor.reproducir(v.canciones, i, false, ref)
                }
            }
        }
        when {
            v.carga == CargaMusica.Cargando -> MensajeMusica("Cargando «${v.titulo}»…")
            v.carga == CargaMusica.Error -> MensajeMusica(v.mensaje ?: "No se pudo cargar.")
            v.canciones.isEmpty() -> MensajeMusica(v.mensaje ?: "No hay canciones.")
        }
    }
}

// ───────────── El menú de clic derecho ─────────────

private fun iconoOpcion(op: OpcionMenuMusica) = when (op) {
    OpcionMenuMusica.AgregarACola, OpcionMenuMusica.ReproducirDespues -> AioIconos.Mas
    OpcionMenuMusica.AgregarAPlaylist, OpcionMenuMusica.AgregarAOtraPlaylist -> AioIconos.Lista
    OpcionMenuMusica.MeGusta, OpcionMenuMusica.QuitarMeGusta -> AioIconos.Corazon
    OpcionMenuMusica.Descargar, OpcionMenuMusica.DescargarLista, OpcionMenuMusica.QuitarDescarga -> AioIconos.Descargar
    OpcionMenuMusica.IrAlArtista -> AioIconos.Usuario
    OpcionMenuMusica.IrAlAlbum -> AioIconos.Musica
    OpcionMenuMusica.Buscar -> AioIconos.Buscar
    OpcionMenuMusica.CompartirEnlace -> AioIconos.i095
    OpcionMenuMusica.Reproducir -> AioIconos.Jugar
    OpcionMenuMusica.VerLetras -> AioIconos.Microfono
    OpcionMenuMusica.QuitarDePlaylist, OpcionMenuMusica.BorrarPlaylist -> AioIconos.Cerrar
    OpcionMenuMusica.Renombrar -> AioIconos.Lista
}

/**
 * El menú de clic derecho de escritorio (#282828, 270 de ancho) en el punto donde se hizo clic (o la esquina de lo
 * enfocado), y al lado el submenú de «Buscar ›» con sus cuatro búsquedas.
 */
@Composable
internal fun MenuEscritorioMusica(motor: MotorMusica, estado: EstadoMusica, m: MenuMusica) {
    val c = (m.objetivo as? ObjetivoMenu.Cancion)?.cancion
    val opciones = opcionesMenu(m.objetivo, c?.let { motor.esMeGusta(it.id) } ?: false)
    val sub = BusquedaRelacionada.entries
    val ancla = m.ancla ?: Offset(616f, 392f)
    val alto = 8f + opciones.size * 37f
    // que no se salga de la ventana (1440 × 810)
    val x = ancla.x.coerceIn(8f, 1440f - 270f - 8f)
    val y = ancla.y.coerceIn(8f, (810f - alto - 8f).coerceAtLeast(8f))
    val hayBuscar = c != null
    ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada true
        val actual = estado.menu ?: return@ManejarEntrada true
        when (e.boton) {
            Boton.Arriba, Boton.Abajo -> {
                val d = if (e.boton == Boton.Arriba) -1 else 1
                estado.menu = if (actual.submenu) actual.copy(enfocadaSub = (actual.enfocadaSub + d).coerceIn(sub.indices))
                else actual.copy(enfocada = (actual.enfocada + d).coerceIn(opciones.indices))
            }
            Boton.Derecha -> if (!actual.submenu && opciones.getOrNull(actual.enfocada) == OpcionMenuMusica.Buscar && hayBuscar) estado.menu = actual.copy(submenu = true)
            Boton.Izquierda -> if (actual.submenu) estado.menu = actual.copy(submenu = false)
            Boton.A -> if (e.tipo == TipoEvento.Pulsar) {
                if (actual.submenu && c != null) { estado.menu = null; estado.abrirColeccion(motor.relacionadas(c, sub[actual.enfocadaSub.coerceIn(sub.indices)])) }
                else {
                    val op = opciones[actual.enfocada.coerceIn(opciones.indices)]
                    if (op == OpcionMenuMusica.Buscar && hayBuscar) estado.menu = actual.copy(submenu = true) else ejecutarOpcion(op, actual.objetivo, motor, estado)
                }
            }
            Boton.B, Boton.Menu -> if (e.tipo == TipoEvento.Pulsar) estado.volver()
            else -> Unit
        }
        true
    }
    CajaCss(Modifier.fillMaxSize().clicSuelto { estado.menu = null }) {
        ColumnaCss(
            Modifier.absolutoCss(izquierda = x.dp, arriba = y.dp).width(270.dp)
                .sombras(6f, Sombra(Color.Black.copy(alpha = 0.6f), y = 16f, desenfoque = 30f))
                .clip(RoundedCornerShape(6.dp)).background(FondoMenuMusica).padding(4.dp),
        ) {
            opciones.forEachIndexed { i, op ->
                FilaMenuMusica(
                    op.titulo.let { if (op == OpcionMenuMusica.Buscar) "Buscar" else it }, iconoOpcion(op),
                    !m.submenu && i == m.enfocada || (m.submenu && op == OpcionMenuMusica.Buscar), "menu:${op.name}",
                    conFlecha = op == OpcionMenuMusica.Buscar && hayBuscar,
                ) {
                    if (op == OpcionMenuMusica.Buscar && hayBuscar) estado.menu = m.copy(enfocada = i, submenu = true)
                    else ejecutarOpcion(op, m.objetivo, motor, estado)
                }
            }
        }
        if (m.submenu && c != null) {
            val fila = opciones.indexOf(OpcionMenuMusica.Buscar).coerceAtLeast(0)
            val ySub = (y + 4f + fila * 37f - 50f).coerceIn(8f, 810f - 156f - 8f)
            val xSub = if (x + 270f + 4f + 250f > 1432f) x - 254f else x + 274f
            ColumnaCss(
                Modifier.absolutoCss(izquierda = xSub.dp, arriba = ySub.dp).width(250.dp)
                    .sombras(6f, Sombra(Color.Black.copy(alpha = 0.6f), y = 16f, desenfoque = 30f))
                    .clip(RoundedCornerShape(6.dp)).background(FondoMenuMusica).padding(4.dp),
            ) {
                sub.forEachIndexed { i, b ->
                    FilaMenuMusica(b.titulo, null, i == m.enfocadaSub, "sub:${b.name}") {
                        estado.menu = null
                        estado.abrirColeccion(motor.relacionadas(c, b))
                    }
                }
            }
        }
    }
}
