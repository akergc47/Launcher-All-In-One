package com.aio.musica

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.accion
import com.aio.shell.LocalModoEscritorio
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.Kbd
import com.aio.ui.Texto
import com.aio.ui.Vidrio
import com.aio.ui.absolutoCss
import com.aio.ui.bordeArribaCss
import com.aio.ui.contornoCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * MusicaBigPicture.dc.html (con control): las pestañas de arriba, «Sigue escuchando» y «Tus artistas» con tarjetas
 * grandes, la barra de abajo con las pistas del control y el menú de vidrio de Menú.
 */

/** El fondo `radial-gradient(90% 70% at 20% 0%, #2A2050, #0B0D12 60%)` de Big Picture. */
internal fun Modifier.fondoBigPicture(): Modifier = this.background(Color(0xFF0B0D12)).drawBehind {
    // elipse de 90% × 70% centrada en (20%, 0); el degradado termina al 60 %
    val rx = size.width * 0.9f
    val ry = size.height * 0.7f
    val c = Offset(size.width * 0.2f, 0f)
    withTransform({ translate(c.x, c.y); scale(1f, ry / rx, Offset.Zero) }) {
        drawCircle(Brush.radialGradient(0f to Color(0xFF2A2050), 0.6f to Color(0xFF0B0D12), 1f to Color(0xFF0B0D12), center = Offset.Zero, radius = rx), radius = rx * 1.2f, center = Offset.Zero)
    }
}

/** Una pestaña de arriba: píldora de 15 px con su ícono. */
@Composable
private fun PestanaBP(texto: String, icono: ImageVector, elegida: Boolean, clave: String, alElegir: () -> Unit) {
    Boton(
        Modifier.accion(clave, 999.dp, alElegir = alElegir),
        fondo = if (elegida) AioColores.Texto else Color.White.copy(alpha = 0.08f), forma = RoundedCornerShape(999.dp), clase = "btn",
        relleno = PaddingValues(vertical = 10.dp, horizontal = 18.dp),
    ) {
        AioIcono(icono, if (elegida) AioColores.Fondo else AioColores.Texto, 17.dp)
        Texto(texto, texto(15.sp, if (elegida) FontWeight.ExtraBold else FontWeight.Normal, if (elegida) AioColores.Fondo else AioColores.Texto), sinCorte = true)
    }
}

@Composable
private fun PestanasBP(estado: EstadoMusica, alAbrirAjustes: () -> Unit) {
    val iconos = mapOf(
        PestanaMusica.Inicio to AioIconos.i000, PestanaMusica.Buscar to AioIconos.Buscar, PestanaMusica.Biblioteca to AioIconos.Lista,
        PestanaMusica.Descargas to AioIconos.Descargar, PestanaMusica.Descubrir to AioIconos.i052, PestanaMusica.Letras to AioIconos.Microfono,
    )
    FilaCss(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 2.dp, bottom = 18.dp), separacion = 10.dp) {
        PestanaMusica.entries.forEach { p ->
            PestanaBP(p.titulo, iconos.getValue(p), p == estado.pestana && estado.arriba == null, "pestana:${p.name}") { estado.irA(p) }
        }
        PestanaBP("Ajustes", AioIconos.i014, false, "pestana:ajustes") { alAbrirAjustes() }
        Box(Modifier.pesoCss(1f))
        FilaCss(
            Modifier.clip(RoundedCornerShape(999.dp)).background(Color.White.copy(alpha = 0.08f)).padding(vertical = 6.dp, horizontal = 12.dp),
            separacion = 8.dp,
        ) {
            AioIcono(AioIconos.Juegos, AioColores.TextoSecundario, 15.dp)
            Texto("Modo Big Picture · cambia solo", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
        }
    }
}

/** Una tarjeta grande: portada de 190, título de 16 y detalle. Enfocada: anillo blanco de 4 y crece a 1.06. */
@Composable
private fun TarjetaBP(t: TarjetaMusica, clave: String, estado: EstadoMusica, redonda: Boolean = false) {
    val mapa = LocalMapaEnfoque.current
    val enfocada = mapa?.enfocado == clave
    val objetivo = ObjetivoMenu.Lista(t, conEnlace = t.ref.tipo in setOf(TipoColeccion.Album, TipoColeccion.PlaylistInternet))
    LocalObjetivos.current?.put(clave, objetivo)
    val lado = if (redonda) 130.dp else 190.dp
    ColumnaCss(
        Modifier.width(if (redonda) 130.dp else 218.dp).let { if (redonda) it else it.padding(start = 14.dp, end = 14.dp, top = 14.dp) }
            .accion(clave, if (redonda) 65.dp else 14.dp, anillo = false) { abrirTarjeta(t, estado) }
            .zIndex(if (enfocada) 2f else 0f),
        separacion = 8.dp, alinear = AlinearCss.Estirar,
    ) {
        Box(Modifier.graphicsLayer { val e = if (enfocada) 1.06f else 1f; scaleX = e; scaleY = e }.let { if (enfocada) it.contornoCss(4.dp, Color.White, if (redonda) 65.dp else 14.dp, 4.dp) else it }) {
            PortadaCaja(colorMusica(t.ref.id, t.color), t.portada, lado, if (redonda) 65.dp else 14.dp)
        }
        Texto(t.titulo, texto(16.sp, FontWeight.ExtraBold), Modifier.padding(top = if (redonda) 0.dp else 8.dp), lineas = 1)
        Texto(t.detalle.ifBlank { if (redonda) "Artista" else "" }, texto(12.sp, color = AioColores.TextoSecundario), lineas = 1)
    }
}

@Composable
private fun FilaBP(titulo: String, tarjetas: List<TarjetaMusica>, prefijo: String, estado: EstadoMusica, redondas: Boolean = false, arriba: Boolean = false) {
    if (tarjetas.isEmpty()) return
    ColumnaCss(Modifier.fillMaxWidth().padding(top = if (arriba) 16.dp else 0.dp), separacion = 12.dp) {
        Texto(titulo, titulo(24.sp), Modifier.padding(horizontal = 32.dp), sinCorte = true)
        FilaCss(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 32.dp), separacion = if (redondas) 22.dp else 0.dp, alinear = AlinearCss.Inicio) {
            tarjetas.forEachIndexed { i, t -> TarjetaBP(t, "$prefijo:$i:${t.ref.id}", estado, redondas) }
        }
    }
}

@Composable
private fun InicioBP(motor: MotorMusica, estado: EstadoMusica) {
    val v = motor.vistaInicio()
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        FilaBP("Sigue escuchando", v.sigueEscuchando, "sigue", estado)
        FilaBP("Tus artistas", v.tusArtistas, "artista", estado, redondas = true, arriba = true)
        if (v.vacio) MensajeMusica("Aún no escuchas nada aquí. Busca una canción en la pestaña Buscar o agrega tus carpetas en Configuración › Música › Música de mi PC.")
    }
}

@Composable
private fun BibliotecaBP(motor: MotorMusica, estado: EstadoMusica) {
    val v = motor.vistaBiblioteca(estado.filtroBiblioteca)
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), separacion = 8.dp) {
        FilaCss(Modifier.padding(horizontal = 32.dp), separacion = 8.dp, envolver = true) {
            FiltroBiblioteca.entries.forEach { f ->
                com.aio.juegos.ChipJuegos(f.titulo, estado.filtroBiblioteca == f, Modifier.accion("filtroBib:${f.name}", 999.dp) {
                    estado.filtroBiblioteca = if (estado.filtroBiblioteca == f) null else f
                })
            }
            com.aio.juegos.ChipJuegos("Crear o importar", false, Modifier.accion("bib:crear", 999.dp) { estado.menuCrear = true })
        }
        com.aio.ui.RejillaCss(6, Modifier.fillMaxWidth().padding(horizontal = 18.dp), separacion = 0.dp) {
            v.tarjetas.forEachIndexed { i, t -> TarjetaBP(t, "bib:$i:${t.ref.id}", estado, t.redonda && false) }
        }
        if (v.tarjetas.isEmpty()) MensajeMusica("No hay nada aquí todavía.")
    }
}

@Composable
private fun DescubrirBP(motor: MotorMusica, estado: EstadoMusica) {
    val v = motor.vistaInicio()
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        FilaBP("Hecho para ti", v.hechoParaTi, "parati", estado)
        FilaBP("Escuchado recientemente", v.recientes, "reciente", estado, arriba = true)
        if (v.hechoParaTi.isEmpty() && v.recientes.isEmpty()) MensajeMusica("Escucha algo y aquí salen mixes de tus artistas.")
    }
}

/** El menú de Menú en Big Picture: vidrio de 320 con filas grandes (la elegida, blanca). */
@Composable
internal fun MenuVidrioMusica(motor: MotorMusica, estado: EstadoMusica, m: MenuMusica) {
    val c = (m.objetivo as? ObjetivoMenu.Cancion)?.cancion
    val opciones = opcionesMenu(m.objetivo, c?.let { motor.esMeGusta(it.id) } ?: false)
    val sub = BusquedaRelacionada.entries
    val x = m.ancla?.x ?: 470f
    val y = m.ancla?.y ?: 260f
    @Composable
    fun Fila(texto: String, icono: ImageVector?, elegida: Boolean, clave: String, flecha: Boolean = false, alElegir: () -> Unit) {
        FilaCss(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (elegida) Color.White.copy(alpha = 0.9f) else Color.Transparent)
                .accion(clave, 14.dp, anillo = false, alElegir = alElegir).padding(vertical = 12.dp, horizontal = 14.dp),
            separacion = 12.dp,
        ) {
            val col = if (elegida) AioColores.Fondo else AioColores.Texto
            if (icono != null) AioIcono(icono, col, 18.dp)
            Texto(texto, texto(15.sp, if (elegida) FontWeight.ExtraBold else FontWeight.Normal, col), Modifier.pesoCss(1f), lineas = 1)
            if (flecha) AioIcono(AioIconos.FlechaDerecha, col, 16.dp)
        }
    }
    com.aio.entrada.ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada true
        val actual = estado.menu ?: return@ManejarEntrada true
        when (e.boton) {
            com.aio.entrada.Boton.Arriba, com.aio.entrada.Boton.Abajo -> {
                val d = if (e.boton == com.aio.entrada.Boton.Arriba) -1 else 1
                estado.menu = if (actual.submenu) actual.copy(enfocadaSub = (actual.enfocadaSub + d).coerceIn(sub.indices))
                else actual.copy(enfocada = (actual.enfocada + d).coerceIn(opciones.indices))
            }
            com.aio.entrada.Boton.Derecha -> if (!actual.submenu && opciones.getOrNull(actual.enfocada) == OpcionMenuMusica.Buscar && c != null) estado.menu = actual.copy(submenu = true)
            com.aio.entrada.Boton.Izquierda -> if (actual.submenu) estado.menu = actual.copy(submenu = false)
            com.aio.entrada.Boton.A -> if (e.tipo == com.aio.entrada.TipoEvento.Pulsar) {
                if (actual.submenu && c != null) { estado.menu = null; estado.abrirColeccion(motor.relacionadas(c, sub[actual.enfocadaSub.coerceIn(sub.indices)])) }
                else {
                    val op = opciones[actual.enfocada.coerceIn(opciones.indices)]
                    if (op == OpcionMenuMusica.Buscar && c != null) estado.menu = actual.copy(submenu = true) else ejecutarOpcion(op, actual.objetivo, motor, estado)
                }
            }
            com.aio.entrada.Boton.B, com.aio.entrada.Boton.Menu -> if (e.tipo == com.aio.entrada.TipoEvento.Pulsar) estado.volver()
            else -> Unit
        }
        true
    }
    CajaCss(Modifier.fillMaxSize().clicSuelto { estado.menu = null }) {
        Vidrio(Modifier.absolutoCss(izquierda = x.dp, arriba = y.dp).width(320.dp), radio = 22.dp) {
            ColumnaCss(Modifier.fillMaxWidth().padding(8.dp)) {
                opciones.forEachIndexed { i, op ->
                    Fila(op.titulo, iconoOpcionBP(op), !m.submenu && i == m.enfocada, "menu:${op.name}", flecha = op == OpcionMenuMusica.Buscar && c != null) {
                        if (op == OpcionMenuMusica.Buscar && c != null) estado.menu = m.copy(enfocada = i, submenu = true) else ejecutarOpcion(op, m.objetivo, motor, estado)
                    }
                }
            }
        }
        if (m.submenu && c != null) Vidrio(Modifier.absolutoCss(izquierda = (x + 330f).dp, arriba = y.dp).width(300.dp), radio = 22.dp) {
            ColumnaCss(Modifier.fillMaxWidth().padding(8.dp)) {
                sub.forEachIndexed { i, b ->
                    Fila(b.titulo, null, i == m.enfocadaSub, "sub:${b.name}") { estado.menu = null; estado.abrirColeccion(motor.relacionadas(c, b)) }
                }
            }
        }
    }
}

private fun iconoOpcionBP(op: OpcionMenuMusica) = when (op) {
    OpcionMenuMusica.Reproducir -> AioIconos.Jugar
    OpcionMenuMusica.ReproducirDespues, OpcionMenuMusica.AgregarACola -> AioIconos.i026
    OpcionMenuMusica.DescargarLista, OpcionMenuMusica.Descargar, OpcionMenuMusica.QuitarDescarga -> AioIconos.Descargar
    OpcionMenuMusica.AgregarAOtraPlaylist, OpcionMenuMusica.AgregarAPlaylist -> AioIconos.Lista
    OpcionMenuMusica.IrAlArtista -> AioIconos.Usuario
    OpcionMenuMusica.IrAlAlbum -> AioIconos.Musica
    OpcionMenuMusica.Buscar -> AioIconos.Buscar
    OpcionMenuMusica.VerLetras -> AioIconos.Microfono
    OpcionMenuMusica.MeGusta, OpcionMenuMusica.QuitarMeGusta -> AioIconos.Corazon
    OpcionMenuMusica.CompartirEnlace -> AioIconos.i095
    OpcionMenuMusica.Renombrar -> AioIconos.Lista
    OpcionMenuMusica.QuitarDePlaylist, OpcionMenuMusica.BorrarPlaylist -> AioIconos.Cerrar
}

/** La barra de abajo de Big Picture. */
@Composable
internal fun BarraBP(motor: MotorMusica, estado: EstadoMusica) {
    val r = motor.vistaReproduccion()
    val c = r.actual
    FilaCss(
        Modifier.fillMaxWidth().background(Color(0xFF141821).copy(alpha = 0.92f)).bordeArribaCss(1.dp, AioColores.BordeTarjeta)
            .padding(vertical = 14.dp, horizontal = 32.dp),
        separacion = 16.dp,
    ) {
        if (c != null) {
            PortadaCaja(colorMusica(c.id, c.color), c.portada, 64.dp, 10.dp)
            ColumnaCss(Modifier.width(220.dp)) {
                Texto(c.titulo, texto(17.sp, FontWeight.ExtraBold), lineas = 1)
                Texto(c.artista, texto(14.sp, color = AioColores.TextoSecundario), lineas = 1)
            }
        } else Texto("Nada sonando", texto(15.sp, color = AioColores.Apagado), Modifier.width(284.dp), sinCorte = true)
        ColumnaCss(Modifier.pesoCss(1f), separacion = 8.dp, alinear = AlinearCss.Estirar) {
            FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp, justificar = Justificar.Centro) {
                Box(Modifier.accion("rep:anterior", 12.dp) { motor.anterior() }) { AioIcono(AioIconos.Anterior, AioColores.Texto, 22.dp) }
                Box(
                    Modifier.size(46.dp).clip(CircleShape).background(Color.White).accion("rep:pausa", 23.dp) { motor.alternarPausa() },
                    contentAlignment = Alignment.Center,
                ) { AioIcono(if (r.sonando) AioIconos.Pausa else AioIconos.Jugar, Color.Black, 20.dp) }
                Box(Modifier.accion("rep:siguiente", 12.dp) { motor.siguiente() }) { AioIcono(AioIconos.Siguiente, AioColores.Texto, 22.dp) }
            }
            DeslizadorMusica(r.progreso, { f -> motor.irA((f * r.duracionMs).toLong()) }, Modifier.fillMaxWidth(), alto = 5.dp, areaAlto = 5.dp, alSoltar = true)
        }
        FilaCss(separacion = 14.dp, alinear = AlinearCss.Centro) {
            listOf("Y" to "Letras", "X" to "Descargar", "LT · RT" to "Canción", "Menú" to "Opciones").forEach { (b, t) ->
                FilaCss(separacion = 6.dp) { Kbd(b); Texto(t, texto(13.sp, color = AioColores.TextoSecundario), sinCorte = true) }
            }
        }
    }
}

/** Todo Big Picture: la barra de arriba, las pestañas, la pestaña (o lo abierto) y la barra de abajo. */
@Composable
internal fun ContenidoBigPicture(motor: MotorMusica, estado: EstadoMusica, arriba: PantallaMusica?, alAbrirAjustes: () -> Unit) {
    PestanasBP(estado, alAbrirAjustes)
    Box(Modifier.pesoCss(1f).fillMaxWidth().clip(androidx.compose.ui.graphics.RectangleShape)) {
        when {
            arriba is PantallaMusica.Coleccion -> AlbumMusica(motor, estado, arriba.ref)
            arriba != null -> CentroMinimo(motor, estado, arriba)
            else -> when (estado.pestana) {
                PestanaMusica.Inicio -> InicioBP(motor, estado)
                PestanaMusica.Buscar -> BuscarMusica(motor, estado)
                PestanaMusica.Biblioteca -> BibliotecaBP(motor, estado)
                PestanaMusica.Descargas -> AlbumMusica(motor, estado, RefColeccion.Descargas)
                PestanaMusica.Descubrir -> DescubrirBP(motor, estado)
                PestanaMusica.Letras -> LetrasMusica(motor, estado)
            }
        }
        // el degradado que apaga lo que se desplaza detrás de la barra de abajo
        Box(Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, abajo = 0.dp, alto = 42.dp).background(degradadoLinealCss(180f, 0f to Color(0xFF0B0D12).copy(alpha = 0f), 1f to Color(0xFF0B0D12).copy(alpha = 0.9f))))
    }
    BarraBP(motor, estado)
}
