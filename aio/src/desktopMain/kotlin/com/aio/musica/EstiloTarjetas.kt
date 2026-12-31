package com.aio.musica

import com.aio.shell.Seguir
import com.aio.shell.lugarDe
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.aio.entrada.horizontalConDedo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.aio.entrada.verticalConDedo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.accion
import com.aio.juegos.CampoTexto
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.Texto

/*
 * Estilo Tarjetas: una barra lateral translúcida por secciones (la búsqueda arriba; Escuchar ahora y Explorar; tu
 * Biblioteca: escuchado recientemente, artistas, álbumes, canciones que te gustan, descargas y En mi PC; y tus
 * Playlists), títulos grandes, tarjetas grandes con portadas redondeadas que crecen al enfocarlas, filas de canciones con
 * la seleccionada en rojo, un reproductor flotante abajo y la pantalla de reproducción con las letras o la cola junto a la
 * portada (Reproduciendo.kt).
 */

private val AnchoLado = 250.dp
/** Lo que se deja libre abajo del contenido para que el reproductor flotante no tape lo último. */
private val HuecoFlotante = 104.dp
private val MargenT = 40.dp

@Composable
internal fun MarcoTarjetas(motor: MotorMusica, estado: EstadoMusica, alAbrirAjustes: () -> Unit) {
    val p = LocalPaleta.current
    Row(Modifier.fillMaxSize()) {
        LadoTarjetas(motor, estado, alAbrirAjustes)
        Box(Modifier.weight(1f).fillMaxHeight().background(p.panel)) {
            when (val a = estado.arriba) {
                is PantallaMusica.Coleccion -> ColeccionTarjetas(motor, estado, a)
                is PantallaMusica.BuscandoAlbum -> BuscandoAlbumMusica(motor, estado, a)
                is PantallaMusica.Artista -> ArtistaTarjetas(motor, estado, a)
                null -> when (estado.destino) {
                    DestinoMusica.Inicio -> EscucharAhora(motor, estado)
                    DestinoMusica.Descubrir -> Explorar(motor, estado)
                    DestinoMusica.Buscar -> BuscarTarjetas(motor, estado)
                    DestinoMusica.Recientes -> {
                        val v = motor.vistaInicio()
                        PaginaRejillaT(estado, "Escuchado recientemente", "t:recientes", (v.sigueEscuchando + v.recientes).distinctBy { it.ref })
                    }
                    DestinoMusica.Artistas -> {
                        val v = motor.vistaInicio()
                        val guardados = motor.vistaBiblioteca(FiltroBiblioteca.Artistas).tarjetas
                        PaginaRejillaT(estado, "Artistas", "t:artistas", (guardados + v.tusArtistas).distinctBy { it.ref }, redondas = true)
                    }
                    DestinoMusica.Albumes -> PaginaRejillaT(estado, "Álbumes", "t:albumes", motor.vistaBiblioteca(FiltroBiblioteca.Albumes).tarjetas)
                    DestinoMusica.Playlists -> PaginaRejillaT(estado, "Todas las playlists", "t:playlists", motor.vistaBiblioteca(FiltroBiblioteca.Playlists).tarjetas)
                }
            }
            BarraFlotante(motor, estado, Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp))
        }
    }
}

// ───────────── Barra lateral ─────────────

@Composable
private fun LadoTarjetas(motor: MotorMusica, estado: EstadoMusica, alAbrirAjustes: () -> Unit) {
    val p = LocalPaleta.current
    val biblioteca = motor.vistaBiblioteca(null).tarjetas
    val abierta = (estado.arriba as? PantallaMusica.Coleccion)?.ref?.takeIf { estado.pila.size == 1 }
    val sinPila = estado.pila.isEmpty()
    // lo que se ve lleva un resaltado que se desliza de una entrada a otra
    val resaltado = remember { com.aio.shell.IndicadorPestanas() }
    val elegida = if (sinPila) "lado:${estado.destino.name}" else abierta?.let { "lado:col:${it.tipo}:${it.id}" }
    resaltado.Seguir(elegida)
    CompositionLocalProvider(LocalResaltadoLado provides resaltado) { Column(
        Modifier.width(AnchoLado).fillMaxHeight().background(p.lado)
            .border(width = 0.5.dp, color = Color.White.copy(alpha = 0.06f))
            .verticalConDedo(rememberScrollState()).padding(start = 12.dp, end = 12.dp, top = 26.dp, bottom = 12.dp)
            .drawBehind {
                resaltado.barra(elegida)?.let {
                    drawRoundRect(Color.White.copy(alpha = 0.1f * resaltado.alfa(elegida)), Offset(0f, it.centro - it.ancho / 2), Size(size.width, it.ancho), CornerRadius(8.dp.toPx()))
                }
            },
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        CampoBuscarLado(estado)
        Spacer(Modifier.height(12.dp))
        ItemLado("Escuchar ahora", AioIconos.Jugar, "lado:Inicio", sinPila && estado.destino == DestinoMusica.Inicio) { estado.irA(DestinoMusica.Inicio) }
        ItemLado("Explorar", AioIconos.Cuadricula, "lado:Descubrir", sinPila && estado.destino == DestinoMusica.Descubrir) { estado.irA(DestinoMusica.Descubrir) }
        EncabezadoLado("Biblioteca")
        ItemLado("Escuchado recientemente", AioIconos.Reloj, "lado:Recientes", sinPila && estado.destino == DestinoMusica.Recientes) { estado.irA(DestinoMusica.Recientes) }
        ItemLado("Artistas", AioIconos.Usuario, "lado:Artistas", sinPila && estado.destino == DestinoMusica.Artistas) { estado.irA(DestinoMusica.Artistas) }
        ItemLado("Álbumes", AioIconos.Capas, "lado:Albumes", sinPila && estado.destino == DestinoMusica.Albumes) { estado.irA(DestinoMusica.Albumes) }
        listOf(
            Triple(RefColeccion.MeGusta, "Canciones que te gustan", AioIconos.Corazon),
            Triple(RefColeccion.Descargas, "Descargas", AioIconos.Descargar),
            Triple(RefColeccion.EnMiPc, "En mi PC", AioIconos.Carpeta),
        ).forEach { (ref, titulo, icono) ->
            ItemLado(titulo, icono, "lado:col:${ref.tipo}:${ref.id}", abierta?.tipo == ref.tipo && abierta.id == ref.id) { estado.irAColeccion(ref) }
        }
        EncabezadoLado("Playlists")
        ItemLado("Todas las playlists", AioIconos.Lista, "lado:Playlists", sinPila && estado.destino == DestinoMusica.Playlists) { estado.irA(DestinoMusica.Playlists) }
        biblioteca.filter { it.ref.tipo == TipoColeccion.Playlist || it.ref.tipo == TipoColeccion.PlaylistInternet }.forEach { t ->
            ItemLado(t.titulo, AioIconos.Musica, "lado:col:${t.ref.tipo}:${t.ref.id}", abierta?.id == t.ref.id && abierta.tipo == t.ref.tipo, estado, ObjetivoMenu.Lista(t)) {
                estado.irAColeccion(t.ref.copy(titulo = t.titulo))
            }
        }
        ItemLado("Nueva playlist o importar", AioIconos.Mas, "lado:crear", false) { estado.menuCrear = true }
        Spacer(Modifier.height(10.dp))
        ItemLado("Ajustes de Música", AioIconos.Deslizadores, "lado:ajustes", false) { alAbrirAjustes() }
    } }
}

/** El resaltado que comparten las entradas de la lista de la izquierda. */
private val LocalResaltadoLado = androidx.compose.runtime.staticCompositionLocalOf { com.aio.shell.IndicadorPestanas() }

@Composable
private fun EncabezadoLado(texto: String) {
    val p = LocalPaleta.current
    Texto(texto, tm(11, FontWeight.Bold, p.apagado), Modifier.padding(start = 10.dp, top = 18.dp, bottom = 4.dp), sinCorte = true)
}

@Composable
private fun ItemLado(texto: String, icono: ImageVector, clave: String, elegido: Boolean, estado: EstadoMusica? = null, objetivo: ObjetivoMenu? = null, alElegir: () -> Unit) {
    val p = LocalPaleta.current
    val mapa = LocalMapaEnfoque.current
    val resaltado = LocalResaltadoLado.current
    if (objetivo != null) LocalObjetivos.current?.put(clave, objetivo)
    val enfocado = mapa?.enfocado == clave
    Row(
        Modifier.fillMaxWidth().height(34.dp).lugarDe(resaltado, clave).accion(clave, 8.dp, alElegir = alElegir).clip(RoundedCornerShape(8.dp))
            // sobre el resaltado de la elegida (0.1), lo que falta para quedar igual que las demás enfocadas (0.2)
            .background(if (enfocado) Color.White.copy(alpha = if (elegido) 0.111f else 0.2f) else Color.Transparent)
            
            .let { m -> if (objetivo != null && estado != null) m.clicDerecho { pt -> estado.menu = MenuMusica(objetivo, ancla = pt) } else m }
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        AioIcono(icono, p.acento, 17.dp)
        com.aio.shell.TextoFundido(texto, elegido, tm(14, FontWeight.SemiBold, p.texto), tm(14, FontWeight.Normal, p.texto), { resaltado.brillo(clave, clave.takeIf { elegido }) }, lineas = 1)
    }
}

/** La búsqueda de arriba de la barra lateral: al escribir, el contenido muestra los resultados. */
@Composable
private fun CampoBuscarLado(estado: EstadoMusica) {
    val p = LocalPaleta.current
    val pedir = remember { FocusRequester() }
    PedirBusqueda(estado, pedir)
    LaunchedEffect(estado.busqueda) { if (estado.busqueda.isNotEmpty() && estado.destino != DestinoMusica.Buscar) { val b = estado.busqueda; estado.irA(DestinoMusica.Buscar); estado.busqueda = b } }
    Row(
        Modifier.fillMaxWidth().height(34.dp).accion(ClaveCampoMusica, 8.dp) { if (estado.destino != DestinoMusica.Buscar) estado.irA(DestinoMusica.Buscar); runCatching { pedir.requestFocus() } }.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, com.aio.shell.BordePlano, RoundedCornerShape(8.dp)).padding(start = 10.dp, end = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        AioIcono(AioIconos.Buscar, p.secundario, 15.dp)
        CampoTexto(
            estado.busqueda, estado.busqueda.ifEmpty { "Buscar" }, tm(14, color = if (estado.busqueda.isEmpty()) p.secundario else p.texto),
            alCambiar = { estado.busqueda = it }, modifier = Modifier.weight(1f), pedir = pedir, etiquetaListo = "Buscar",
        )
        com.aio.shell.GlifoBoton("Y", lado = 20.dp)
    }
}

// ───────────── Tarjetas, estantes y filas ─────────────

/**
 * Una tarjeta: portada grande redondeada (o redonda para un artista), título y detalle. Enfocada crece un poco, con sombra
 * y anillo blanco. [etiqueta]: la línea pequeña de arriba («HECHO PARA TI»).
 */
@Composable
private fun TarjetaT(t: TarjetaMusica, clave: String, estado: EstadoMusica, ancho: Dp, redonda: Boolean = t.redonda, etiqueta: String? = null, cancion: CancionMusica? = null, alElegir: () -> Unit = { abrirTarjeta(t, estado) }) {
    val p = LocalPaleta.current
    val mapa = LocalMapaEnfoque.current
    val objetivo = if (cancion != null) ObjetivoMenu.Cancion(cancion) else ObjetivoMenu.Lista(t, conEnlace = t.ref.tipo in setOf(TipoColeccion.Album, TipoColeccion.PlaylistInternet))
    LocalObjetivos.current?.put(clave, objetivo)
    val enfocado = mapa?.enfocado == clave
    val escala by animateFloatAsState(if (enfocado) 1.04f else 1f, label = "tarjeta")
    val radio = if (redonda) ancho / 2 else p.radioPortada
    Column(
        Modifier.width(ancho).zIndex(if (enfocado) 2f else 0f)
            .accion(clave, radio, anillo = false, alElegir = alElegir)
            .clicDerecho { pt -> estado.menu = MenuMusica(objetivo, ancla = pt) },
        horizontalAlignment = if (redonda) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        if (etiqueta != null) Texto(etiqueta.uppercase(), tm(11, FontWeight.SemiBold, p.secundario), Modifier.padding(bottom = 14.dp), lineas = 1)
        Box(
            Modifier.graphicsLayer { scaleX = escala; scaleY = escala }.anilloMusica(enfocado, radio)
                .shadow(if (enfocado) 18.dp else 4.dp, if (redonda) CircleShape else RoundedCornerShape(radio)),
        ) { PortadaMusica(t.portada, t.ref.id, t.color, ancho, radio, redonda = redonda) }
        Texto(
            t.titulo, tm(13, FontWeight.Medium, p.texto).copy(textAlign = if (redonda) TextAlign.Center else TextAlign.Start),
            Modifier.padding(top = 13.dp), lineas = 1,
        )
        if (t.detalle.isNotBlank()) Texto(t.detalle, tm(13, color = p.secundario), lineas = 1)
    }
}

/** Una fila de tarjetas con su título (que lleva a la página entera con [alTitulo]). */
@Composable
private fun EstanteT(
    titulo: String, tarjetas: List<TarjetaMusica>, prefijo: String, estado: EstadoMusica,
    ancho: Dp = 170.dp, redondas: Boolean = false, etiqueta: String? = null, alTitulo: (() -> Unit)? = null,
) {
    if (tarjetas.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = 26.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.padding(horizontal = MargenT), verticalAlignment = Alignment.CenterVertically) {
            if (alTitulo != null) Box(Modifier.accion("$prefijo:titulo", 6.dp, alElegir = alTitulo).clip(RoundedCornerShape(6.dp))) { TituloSeccion(titulo, flecha = true) }
            else TituloSeccion(titulo)
        }
        Row(
            Modifier.fillMaxWidth().horizontalConDedo(rememberScrollState()).padding(horizontal = MargenT, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(if (redondas) 26.dp else 20.dp),
        ) {
            tarjetas.forEachIndexed { i, t -> TarjetaT(t, "$prefijo:$i:${t.ref.id}", estado, ancho, redondas || t.redonda, etiqueta) }
        }
    }
}

/** Una fila de recomendaciones: cada tarjeta es una canción y A la pone (y siguen las demás de su fila). */
@Composable
private fun RecomendacionesT(motor: MotorMusica, estado: EstadoMusica, e: EstanteMusica) {
    val p = LocalPaleta.current
    Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
        TituloSeccion(e.titulo, Modifier.padding(horizontal = MargenT))
        if (e.detalle.isNotBlank()) Texto(e.detalle, tm(13, color = p.secundario), Modifier.padding(horizontal = MargenT).padding(top = 3.dp), lineas = 1)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp).horizontalConDedo(rememberScrollState()).padding(horizontal = MargenT, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            e.canciones.forEachIndexed { i, c -> TarjetaT(tarjetaDeCancion(c), claveRecomendada(e, i), estado, 170.dp, cancion = c) { motor.reproducir(e.canciones, i) } }
        }
    }
}

/** Las tarjetas en una rejilla de [columnas] (páginas de Artistas, Álbumes, Playlists, Recientes). */
@Composable
private fun RejillaT(tarjetas: List<TarjetaMusica>, prefijo: String, estado: EstadoMusica, columnas: Int, redondas: Boolean) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = MargenT)) {
        val sep = 22.dp
        val ancho = (maxWidth - sep * (columnas - 1)) / columnas
        Column(verticalArrangement = Arrangement.spacedBy(26.dp)) {
            tarjetas.chunked(columnas).forEachIndexed { f, fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(sep)) {
                    fila.forEachIndexed { c, t -> TarjetaT(t, "$prefijo:${f * columnas + c}:${t.ref.id}", estado, ancho, redondas || t.redonda) }
                }
            }
        }
    }
}

/** El título grande de una página («Escuchar ahora») con su raya debajo y lo de la derecha ([derecha]). */
@Composable
private fun TituloPaginaT(texto: String, derecha: @Composable () -> Unit = {}) {
    val p = LocalPaleta.current
    Column(Modifier.fillMaxWidth().padding(start = MargenT, end = MargenT, top = 40.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Texto(texto, tt(p, 34, FontWeight.Bold), Modifier.weight(1f), lineas = 1)
            derecha()
        }
        Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(1.dp).background(p.linea))
    }
}

/**
 * Una canción en una lista: número (o el ícono de que suena), portada si [conPortada], título y artista, álbum si
 * [conAlbum], Me gusta, descarga y duración. La enfocada se pinta con el acento.
 */
@Composable
private fun FilaCancionT(
    c: CancionMusica, clave: String, numero: Int?, motor: MotorMusica, estado: EstadoMusica, sonando: Boolean,
    conPortada: Boolean = false, conAlbum: Boolean = false, enPlaylist: String? = null, extra: String? = null, enAlbum: Boolean = false, senalada: Boolean = false, alElegir: () -> Unit,
) {
    val p = LocalPaleta.current
    val mapa = LocalMapaEnfoque.current
    val objetivo = ObjetivoMenu.Cancion(c, enPlaylist, enAlbum)
    LocalObjetivos.current?.put(clave, objetivo)
    val enfocado = mapa?.enfocado == clave
    val menuAbierto = (estado.menu?.objetivo as? ObjetivoMenu.Cancion)?.cancion?.id == c.id
    val texto = if (enfocado) Color.White else p.texto
    val secundario = if (enfocado) Color.White.copy(alpha = 0.85f) else p.secundario
    Column {
        Row(
            Modifier.fillMaxWidth().height(if (conPortada) 52.dp else 44.dp).accion(clave, 6.dp, anillo = false, alElegir = alElegir).clip(RoundedCornerShape(6.dp))
                .background(if (enfocado) p.acento else if (menuAbierto || senalada) p.foco else Color.Transparent)
                
                .clicDerecho { pt -> estado.menu = MenuMusica(objetivo, ancla = pt) }
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (numero != null) Box(Modifier.width(22.dp), contentAlignment = Alignment.CenterEnd) {
                if (sonando) AioIcono(com.aio.ui.rellenar(AioIconos.Volumen), if (enfocado) Color.White else p.acento, 15.dp)
                else Texto("$numero", tm(13, color = secundario), sinCorte = true)
            }
            if (conPortada) PortadaMusica(c.portada, c.id, c.color, 38.dp, 5.dp)
            Column(Modifier.weight(1f)) {
                Texto(c.titulo, tm(14, FontWeight.Medium, if (sonando && !enfocado) p.acento else texto), lineas = 1)
                val d = listOfNotNull(detalleCancion(c, false).ifBlank { null }, extra).joinToString(" · ")
                if (d.isNotBlank()) Texto(d, tm(12, color = secundario), lineas = 1)
            }
            if (conAlbum) Texto(c.album ?: "", tm(13, color = secundario), Modifier.weight(0.6f), lineas = 1)
            if (c.letraGuardada) Etiqueta("Letra")
            if (motor.esMeGusta(c.id)) AioIcono(com.aio.ui.rellenar(AioIconos.Corazon), if (enfocado) Color.White else p.acento, 14.dp)
            DescargaDeCancion(c)
            Box(Modifier.width(44.dp), contentAlignment = Alignment.CenterEnd) {
                Texto(if (c.duracionSeg > 0) c.duracion else "", tm(13, color = secundario), sinCorte = true)
            }
        }
        Box(Modifier.padding(start = if (conPortada) 94.dp else 44.dp).fillMaxWidth().height(0.5.dp).background(p.linea))
    }
}

// ───────────── Páginas ─────────────

@Composable
private fun EscucharAhora(motor: MotorMusica, estado: EstadoMusica) {
    val v = motor.vistaInicio()
    v.estantes.firstOrNull()?.let { PrimerEnfoque(claveRecomendada(it, 0)) } ?: v.hechoParaTi.firstOrNull()?.let { PrimerEnfoque("hecho:0:${it.ref.id}") } ?: v.sigueEscuchando.firstOrNull()?.let { PrimerEnfoque("sigue:0:${it.ref.id}") }
    Desplazable(relleno = PaddingValues(bottom = HuecoFlotante)) {
        TituloPaginaT("Escuchar ahora") { EstadoRecomendaciones(v) }
        v.estantes.forEach { RecomendacionesT(motor, estado, it) }
        if (v.vacio && v.estantes.isEmpty() && !v.actualizando) AvisoVacio("Aún no escuchas nada aquí. Busca una canción o artista, importa una playlist o agrega tus carpetas en Ajustes de Música.") {
            BotonTextoMusica("Buscar", "vacio:buscar", AioIconos.Buscar, principal = true) { estado.buscar() }
            BotonTextoMusica("Importar playlist", "vacio:importar", AioIconos.Enlace) { estado.importar = "" }
        }
        EstanteT("Mezclas según lo que escuchas", v.hechoParaTi, "hecho", estado, ancho = 236.dp, etiqueta = "Hecho para ti") { estado.irA(DestinoMusica.Descubrir) }
        EstanteT("Escuchado recientemente", v.sigueEscuchando, "sigue", estado) { estado.irA(DestinoMusica.Recientes) }
        EstanteT("Tus artistas", v.tusArtistas, "artista", estado, ancho = 150.dp, redondas = true) { estado.irA(DestinoMusica.Artistas) }
    }
}

/** Un mosaico ancho de color con el título encima (Explorar). */
@Composable
private fun MosaicoT(t: TarjetaMusica, clave: String, estado: EstadoMusica, ancho: Dp, alto: Dp) {
    val mapa = LocalMapaEnfoque.current
    val p = LocalPaleta.current
    val objetivo = ObjetivoMenu.Lista(t, conEnlace = t.ref.tipo == TipoColeccion.PlaylistInternet)
    LocalObjetivos.current?.put(clave, objetivo)
    val enfocado = mapa?.enfocado == clave
    val escala by animateFloatAsState(if (enfocado) 1.04f else 1f, label = "mosaico")
    val base = colorMusica(t.ref.id, t.color)
    Box(
        Modifier.size(ancho, alto).zIndex(if (enfocado) 2f else 0f).graphicsLayer { scaleX = escala; scaleY = escala }
            .anilloMusica(enfocado, p.radioPanel).shadow(if (enfocado) 18.dp else 3.dp, RoundedCornerShape(p.radioPanel))
            .accion(clave, p.radioPanel, anillo = false) { abrirTarjeta(t, estado) }.clip(RoundedCornerShape(p.radioPanel))
            .background(Brush.linearGradient(listOf(base, oscurecerMusica(oscurecerMusica(base)))))
            
            .clicDerecho { pt -> estado.menu = MenuMusica(objetivo, ancla = pt) },
    ) {
        PortadaMusica(t.portada, t.ref.id, t.color, alto * 0.78f, p.radioPortada, Modifier.align(Alignment.CenterEnd).padding(end = 18.dp).shadow(10.dp, RoundedCornerShape(p.radioPortada)))
        Column(Modifier.align(Alignment.BottomStart).padding(18.dp).width(ancho * 0.5f)) {
            Texto(t.titulo, tm(22, FontWeight.Bold, Color.White), lineas = 2)
            if (t.detalle.isNotBlank()) Texto(t.detalle, tm(13, color = Color.White.copy(alpha = 0.8f)), lineas = 2)
        }
    }
}

@Composable
private fun Explorar(motor: MotorMusica, estado: EstadoMusica) {
    val v = motor.vistaInicio()
    v.hechoParaTi.firstOrNull()?.let { PrimerEnfoque("mosaico:0:${it.ref.id}") }
    Desplazable(relleno = PaddingValues(bottom = HuecoFlotante)) {
        TituloPaginaT("Explorar")
        if (v.hechoParaTi.isNotEmpty()) {
            Column(Modifier.padding(top = 26.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TituloSeccion("Hecho para ti", Modifier.padding(horizontal = MargenT))
                Row(
                    Modifier.fillMaxWidth().horizontalConDedo(rememberScrollState()).padding(horizontal = MargenT, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) { v.hechoParaTi.forEachIndexed { i, t -> MosaicoT(t, "mosaico:$i:${t.ref.id}", estado, 420.dp, 210.dp) } }
            }
        }
        EstanteT("Vuelve a escuchar", v.recientes, "reciente", estado)
        EstanteT("De tu biblioteca", v.accesos, "acceso", estado, ancho = 150.dp)
        if (v.hechoParaTi.isEmpty() && v.recientes.isEmpty()) AvisoVacio("Escucha algo y aquí salen mixes de tus artistas.")
    }
}

/** Una página de tarjetas con «Filtrar y ordenar» (Recientes, Artistas, Álbumes, Todas las playlists). */
@Composable
private fun PaginaRejillaT(estado: EstadoMusica, titulo: String, clave: String, tarjetas: List<TarjetaMusica>, redondas: Boolean = false) {
    val visibles = tarjetasVisibles(estado, clave, tarjetas)
    visibles.firstOrNull()?.let { PrimerEnfoque("$clave:0:${it.ref.id}") } ?: PrimerEnfoque("$clave:filtrar")
    Desplazable(relleno = PaddingValues(bottom = HuecoFlotante)) {
        TituloPaginaT(titulo) {
            BotonFiltrar("$clave:filtrar", PanelFiltrar(clave, canciones = false), estado.filtroTarjetas(clave).activo, estado)
        }
        Spacer(Modifier.height(24.dp))
        if (visibles.isEmpty()) AvisoVacio(if (tarjetas.isEmpty()) "No hay nada aquí todavía." else "Nada coincide con lo elegido en «Filtrar y ordenar».")
        else RejillaT(visibles, clave, estado, if (redondas) 6 else 5, redondas)
    }
}

@Composable
private fun BuscarTarjetas(motor: MotorMusica, estado: EstadoMusica) {
    val p = LocalPaleta.current
    val texto = textoBuscado(estado)
    val v = motor.vistaBuscar(texto, estado.filtroBuscar)
    val r = ResultadosBusqueda(v, estado.filtroBuscar)
    val sonando = idSonando(motor)
    fun reproducirDe(lista: List<CancionMusica>, i: Int) { motor.guardarBusqueda(texto); motor.reproducir(lista, i) }
    PrimerEnfoque(if (texto.isBlank()) "filtroBus:Todo" else r.principal?.let { "principal" } ?: "filtroBus:Todo")
    Desplazable(relleno = PaddingValues(bottom = HuecoFlotante)) {
        TituloPaginaT(if (texto.isBlank()) "Buscar" else "Resultados de «$texto»")
        TiposDeResultado(estado, Modifier.padding(start = MargenT, top = 8.dp))
        if (texto.isBlank()) {
            if (v.recientes.isNotEmpty()) Column(Modifier.padding(horizontal = MargenT).padding(top = 26.dp)) {
                TituloSeccion("Búsquedas recientes")
                Spacer(Modifier.height(8.dp))
                v.recientes.forEachIndexed { i, b ->
                    Row(
                        Modifier.fillMaxWidth().height(40.dp).accion("reciente:$i", 6.dp) { estado.busqueda = b }.clip(RoundedCornerShape(6.dp)).padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AioIcono(AioIconos.Reloj, p.secundario, 16.dp)
                        Texto(b, tm(14, color = p.texto), lineas = 1)
                    }
                }
            }
            EstanteT("Tus artistas", motor.vistaInicio().tusArtistas, "artista", estado, ancho = 140.dp, redondas = true)
            AvisoVacio("Escribe arriba a la izquierda: canciones, artistas, álbumes, playlists o un pedazo de la letra. Con el control, Y abre el teclado.")
            return@Desplazable
        }
        // el resultado principal y las primeras canciones, lado a lado
        Row(Modifier.fillMaxWidth().padding(horizontal = MargenT).padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            r.principal?.let { c ->
                Column(Modifier.width(360.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TituloSeccion(if (v.principalPorLetra) "Resultado principal · por la letra" else "Resultado principal")
                    TarjetaPrincipalT(c, motor, estado) { reproducirDe(listOf(c) + r.canciones.filter { it.id != c.id }, 0) }
                }
            }
            if (r.conCanciones && r.canciones.isNotEmpty()) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TituloSeccion("Canciones")
                val n = if (estado.filtroBuscar == FiltroBuscarMusica.Todo) 4 else r.canciones.size
                r.canciones.take(n).forEachIndexed { i, c ->
                    FilaCancionT(c, "res:$i:${c.id}", null, motor, estado, c.id == sonando, conPortada = true) { reproducirDe(r.canciones, i) }
                }
            }
        }
        EstanteT("Artistas", r.artistas, "art", estado, ancho = 140.dp, redondas = true)
        EstanteT("Álbumes", r.albumes, "alb", estado)
        if (r.playlists.isNotEmpty()) Column(Modifier.padding(horizontal = MargenT).padding(top = 26.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TituloSeccion("Playlists en internet")
            r.playlists.forEachIndexed { i, pl ->
                Row(
                    Modifier.fillMaxWidth().height(52.dp).accion("pl:$i", 6.dp) { abrirPlaylistInternet(pl, motor, estado) }.clip(RoundedCornerShape(6.dp)).padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    PortadaMusica(pl.portada, pl.enlace, null, 38.dp, 5.dp)
                    Column(Modifier.weight(1f)) {
                        Texto(pl.titulo, tm(14, FontWeight.Medium, p.texto), lineas = 1)
                        Texto(listOfNotNull(pl.servicio, pl.canciones?.let { "$it canciones" }, if (pl.coincideNombre) "Coincide con tu búsqueda" else null).joinToString(" · "), tm(12, color = p.secundario), lineas = 1)
                    }
                    Texto(if (pl.ref != null) "Abrir" else "Importar", tm(13, FontWeight.SemiBold, p.acento), sinCorte = true)
                }
            }
        }
        if (r.porLetra.isNotEmpty()) Column(Modifier.padding(horizontal = MargenT).padding(top = 26.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TituloSeccion("Encontrado en la letra")
            r.porLetra.forEachIndexed { i, l ->
                FilaCancionT(l.cancion, "letra:$i:${l.cancion.id}", null, motor, estado, l.cancion.id == sonando, conPortada = true, extra = l.fragmento) {
                    reproducirDe(r.porLetra.map { it.cancion }, i)
                }
            }
        }
        when {
            v.carga == CargaMusica.Cargando -> AvisoVacio("Buscando «$texto»…")
            v.carga == CargaMusica.Error -> AvisoVacio(v.mensaje ?: "No se pudo buscar.")
            r.nada -> AvisoVacio("No se encontró «$texto».")
        }
    }
}

/** El resultado principal: una tarjeta grande con portada, título, «Canción · artista» y reproducir. */
@Composable
private fun TarjetaPrincipalT(c: CancionMusica, motor: MotorMusica, estado: EstadoMusica, alElegir: () -> Unit) {
    val p = LocalPaleta.current
    val mapa = LocalMapaEnfoque.current
    LocalObjetivos.current?.put("principal", ObjetivoMenu.Cancion(c))
    val enfocado = mapa?.enfocado == "principal"
    Column(
        Modifier.fillMaxWidth().anilloMusica(enfocado, p.radioPanel).accion("principal", p.radioPanel, anillo = false, alElegir = alElegir).clip(RoundedCornerShape(p.radioPanel)).background(if (enfocado) p.foco else p.elevado)
            .clicDerecho { pt -> estado.menu = MenuMusica(ObjetivoMenu.Cancion(c), ancla = pt) }
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PortadaMusica(c.portada, c.id, c.color, 110.dp, p.radioPortada, Modifier.shadow(8.dp, RoundedCornerShape(p.radioPortada)))
        Texto(c.titulo, tm(26, FontWeight.Bold, p.texto), lineas = 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("Canción · ${c.artista}", tm(14, color = p.secundario), Modifier.weight(1f), lineas = 1)
            if (motor.esMeGusta(c.id)) AioIcono(com.aio.ui.rellenar(AioIconos.Corazon), p.acento, 16.dp)
            Box(Modifier.size(40.dp).clip(CircleShape).background(p.acento), contentAlignment = Alignment.Center) {
                AioIcono(com.aio.ui.rellenar(AioIconos.Jugar), Color.White, 18.dp)
            }
        }
    }
}

@Composable
private fun ColeccionTarjetas(motor: MotorMusica, estado: EstadoMusica, pantalla: PantallaMusica.Coleccion) {
    val p = LocalPaleta.current
    val ref = pantalla.ref
    val v = motor.vistaColeccion(ref)
    val sonando = idSonando(motor)
    val clave = "c:${ref.tipo}:${ref.id}"
    val visibles = cancionesVisibles(estado, motor, clave, v.canciones)
    val objetivoLista = ObjetivoMenu.Lista(TarjetaMusica(ref, v.titulo, v.tipo, v.portada, v.descargada, color = v.color), editable = v.editable, conEnlace = v.enlace != null)
    LocalObjetivos.current?.put("col:mas", objetivoLista)
    PrimerEnfoque("col:reproducir")
    LlegarALaCancion(estado, visibles) { "c:${ref.id}:$it" }
    val senalada = remember(visibles, pantalla.cancion) { pantalla.cancion?.let { lugarDeCancion(visibles, it) } ?: -1 }
    Desplazable(relleno = PaddingValues(start = MargenT, end = MargenT, top = 46.dp, bottom = HuecoFlotante)) {
        Row(horizontalArrangement = Arrangement.spacedBy(30.dp), verticalAlignment = Alignment.Bottom) {
            PortadaMusica(v.portada, ref.id, v.color, 250.dp, p.radioPortada, Modifier.shadow(18.dp, RoundedCornerShape(p.radioPortada)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Texto(v.titulo, tt(p, 30, FontWeight.Bold), lineas = 2)
                val artista = v.artistas.firstOrNull()
                if (artista != null) Box(
                    Modifier.accion("col:artista", 6.dp) {
                        if (artista.id != null) estado.abrirArtista(artista.id, artista.nombre) else { estado.irA(DestinoMusica.Buscar); estado.busqueda = artista.nombre }
                    }.clip(RoundedCornerShape(6.dp)),
                ) { Texto(artista.nombre, tm(22, FontWeight.Medium, p.acento), lineas = 1) }
                val meta = (if (ref.tipo == TipoColeccion.Album) listOfNotNull(v.tipo, v.canciones.firstOrNull()?.genero, v.canciones.firstOrNull()?.anio) else listOf(v.tipo, v.detalle)).joinToString(" · ").uppercase()
                Texto(meta, tm(12, FontWeight.SemiBold, p.secundario), Modifier.padding(top = 2.dp), lineas = 1)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    BotonTextoMusica("Reproducir", "col:reproducir", AioIconos.Jugar, principal = true) { motor.reproducir(visibles, 0, false, ref) }
                    BotonTextoMusica("Aleatorio", "col:aleatorio", AioIconos.Aleatorio, principal = true) {
                        motor.reproducir(visibles, visibles.indices.randomOrNull() ?: 0, true, ref)
                    }
                    Spacer(Modifier.weight(1f))
                    if (ref.tipo in setOf(TipoColeccion.Album, TipoColeccion.PlaylistInternet)) {
                        IconoMusica(AioIconos.Corazon, "col:guardar", if (v.guardada) p.acento else p.secundario, relleno = v.guardada, fondo = p.elevado) { motor.alternarGuardado(ref) }
                    }
                    if (ref.tipo != TipoColeccion.EnMiPc) IconoMusica(
                        AioIconos.Descargar, "col:descargar", if (v.descargada || v.bajando > 0) p.acento else p.secundario, fondo = p.elevado,
                    ) { if (!v.descargada) { motor.descargarColeccion(ref); estado.aviso = "Se descarga «${v.titulo}»." } }
                    IconoMusica(AioIconos.MasOpciones, "col:mas", fondo = p.elevado) { estado.menu = MenuMusica(objetivoLista) }
                    BotonFiltrar("col:filtrar", PanelFiltrar(clave, canciones = true), estado.filtroCanciones(clave).activo, estado)
                }
            }
        }
        Spacer(Modifier.height(26.dp))
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(p.linea))
        val conPortada = ref.tipo != TipoColeccion.Album
        visibles.forEachIndexed { i, c ->
            FilaCancionT(
                c, "c:${ref.id}:$i", if (ref.tipo == TipoColeccion.Album && !estado.filtroCanciones(clave).activo) i + 1 else null, motor, estado, c.id == sonando,
                conPortada = conPortada, conAlbum = conPortada, enPlaylist = if (v.editable) ref.id else null, enAlbum = ref.tipo == TipoColeccion.Album, senalada = i == senalada,
            ) { motor.reproducir(visibles, i, false, ref) }
        }
        when {
            v.carga == CargaMusica.Cargando -> AvisoVacio("Cargando «${v.titulo}»…")
            v.carga == CargaMusica.Error -> AvisoVacio(v.mensaje ?: "No se pudo cargar.")
            v.canciones.isEmpty() -> AvisoVacio(v.mensaje ?: "No hay canciones.")
            visibles.isEmpty() -> AvisoVacio("Ninguna canción coincide con lo elegido en «Filtrar y ordenar».")
            else -> Texto(
                listOfNotNull(resumenCanciones(visibles), if (v.bajando > 0) "bajando ${v.bajando} · ${v.progreso} %" else null,
                    if (v.bytesDescargados > 0) "descargado (${tamanoLegible(v.bytesDescargados)})" else null).joinToString(" · "),
                tm(13, color = p.secundario), Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Composable
private fun ArtistaTarjetas(motor: MotorMusica, estado: EstadoMusica, a: PantallaMusica.Artista) {
    val p = LocalPaleta.current
    val v = motor.vistaArtista(a.id, a.nombre)
    val sonando = idSonando(motor)
    val ref = RefColeccion(TipoColeccion.Artista, a.id, v.nombre)
    LocalObjetivos.current?.put("art:mas", ObjetivoMenu.Lista(TarjetaMusica(ref, v.nombre, "Artista", v.portada, redonda = true), conEnlace = v.enlace != null))
    PrimerEnfoque("art:reproducir")
    Desplazable(relleno = PaddingValues(bottom = HuecoFlotante)) {
        Box(Modifier.fillMaxWidth().height(330.dp)) {
            val base = colorMusica(a.id)
            if (v.portada != null) com.aio.ui.ImagenPortada(v.portada, Modifier.fillMaxSize())
            else Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(base, oscurecerMusica(oscurecerMusica(base))))))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color.Transparent, 1f to p.panel)))
            Row(
                Modifier.align(Alignment.BottomStart).padding(horizontal = MargenT, vertical = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                BotonReproducir("art:reproducir", false, 54.dp, p.acento, Color.White) { motor.reproducir(v.populares, 0, false, ref) }
                Texto(v.nombre.ifBlank { a.nombre }, tt(p, 52, FontWeight.Bold, Color.White), lineas = 1)
                BotonTextoMusica(if (v.guardado) "Siguiendo" else "Seguir", "art:seguir", if (v.guardado) AioIconos.Palomita else AioIconos.Mas) { motor.alternarGuardado(ref) }
                IconoMusica(AioIconos.MasOpciones, "art:mas", Color.White, fondo = Color.Black.copy(alpha = 0.3f)) {
                    estado.menu = MenuMusica(ObjetivoMenu.Lista(TarjetaMusica(ref, v.nombre, "Artista", v.portada, redonda = true), conEnlace = v.enlace != null))
                }
            }
        }
        if (v.populares.isNotEmpty()) Column(Modifier.padding(horizontal = MargenT).padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TituloSeccion("Canciones principales")
            // en tres columnas, la más escuchada primero: de izquierda a derecha y de arriba abajo
            Column {
                v.populares.chunked(3).forEachIndexed { f, fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        fila.forEachIndexed { k, c ->
                            val i = f * 3 + k
                            Box(Modifier.weight(1f)) {
                                FilaCancionT(c, "pop:$i", i + 1, motor, estado, c.id == sonando, conPortada = true) { motor.reproducir(v.populares, i, false, ref) }
                            }
                        }
                        repeat(3 - fila.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        EstanteT("Álbumes", v.albumes, "artalb", estado, ancho = 180.dp)
        EstanteT("Sencillos y EP", v.sencillos, "artsen", estado, ancho = 160.dp)
        if (v.colaboraciones.isNotEmpty()) RecomendacionesT(motor, estado, EstanteMusica("artcol", "Canciones en las que participa", "", v.colaboraciones))
        EstanteT("Aparece en", v.apareceEn, "artapa", estado, ancho = 160.dp)
        EstanteT("Playlists donde sale", v.playlists, "artpl", estado, ancho = 160.dp)
        EstanteT("A sus fans también les gusta", v.relacionados, "artrel", estado, ancho = 140.dp, redondas = true)
        if (v.carga == CargaMusica.Lista && v.buscandoMas) AvisoVacio("Buscando canciones y discos donde participa…")
        if (v.carga == CargaMusica.Cargando) AvisoVacio("Cargando a ${v.nombre.ifBlank { "este artista" }}…")
        if (v.carga == CargaMusica.Error) AvisoVacio(v.mensaje ?: "No se pudo cargar el artista.")
    }
}

// ───────────── Reproductor flotante ─────────────

/**
 * El reproductor flotante de abajo: portada y canción (abren la pantalla de reproducción), aleatorio, anterior, pausa,
 * siguiente, repetir, volumen (A y ←/→), letras y cola. Una raya fina abajo dice cuánto lleva.
 */
@Composable
private fun BarraFlotante(motor: MotorMusica, estado: EstadoMusica, modifier: Modifier = Modifier) {
    val p = LocalPaleta.current
    val r = motor.vistaReproduccion()
    val c = r.actual
    val forma = RoundedCornerShape(16.dp)
    Box(
        modifier.width(820.dp).height(66.dp).shadow(24.dp, forma).clip(forma)
            .background(Color(0xFF2C2C2E).copy(alpha = 0.96f)).border(1.dp, Color.White.copy(alpha = 0.1f), forma),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.width(260.dp).accion("rep:abrir", 10.dp) { if (c != null) estado.abrirReproduciendo() }.clip(RoundedCornerShape(10.dp))
                    .clicDerecho { pt -> if (c != null) estado.menu = MenuMusica(ObjetivoMenu.Cancion(c), ancla = pt) }.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                PortadaMusica(c?.portada, c?.id ?: "", c?.color, 44.dp, 6.dp)
                Column(Modifier.weight(1f)) {
                    Texto(c?.titulo ?: "No suena nada", tm(13, FontWeight.SemiBold, p.texto), lineas = 1)
                    Texto(c?.artista ?: "Elige una canción para empezar", tm(12, color = p.secundario), lineas = 1)
                }
            }
            Spacer(Modifier.weight(1f))
            IconoMusica(AioIconos.Aleatorio, "rep:aleatorio", if (r.aleatorio) p.acento else p.secundario) { motor.alternarAleatorio() }
            IconoMusica(AioIconos.Anterior, "rep:anterior", p.texto, relleno = true) { motor.anterior() }
            IconoMusica(if (r.sonando) AioIconos.Pausa else AioIconos.Jugar, "rep:pausa", p.texto, tamano = 42.dp, tamanoIcono = 24.dp, relleno = true) { motor.alternarPausa() }
            IconoMusica(AioIconos.Siguiente, "rep:siguiente", p.texto, relleno = true) { motor.siguiente() }
            Box {
                IconoMusica(AioIconos.Repetir, "rep:repetir", if (r.repetir != Repetir.No) p.acento else p.secundario) { motor.cambiarRepetir() }
                if (r.repetir == Repetir.Una) Texto("1", tm(9, FontWeight.Bold, p.acento), Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp), sinCorte = true)
            }
            Spacer(Modifier.weight(1f))
            IconoMusica(if (r.silencio || r.volumen == 0) AioIconos.VolumenBajo else AioIconos.Volumen, "rep:silencio", if (r.silencio) p.acento else p.secundario) { motor.alternarSilencio() }
            DeslizadorEnfocable(
                "rep:volumen", r.volumen / 100f, estado, alPaso = { d -> motor.cambiarVolumen(motor.ahora.volumen + 5 * d) },
                alCambiar = { f -> motor.cambiarVolumen(Math.round(f * 100)) }, modifier = Modifier.width(92.dp), color = Color.White.copy(alpha = 0.85f),
            )
            Spacer(Modifier.width(6.dp))
            IconoMusica(AioIconos.Microfono, "rep:letras", if (estado.letras) p.acento else p.secundario) { estado.alternarLetras(EstiloMusica.Tarjetas) }
            IconoMusica(AioIconos.Lista, "rep:cola", if (estado.cola && estado.reproduciendo) p.acento else p.secundario) { estado.alternarCola(EstiloMusica.Tarjetas) }
        }
        // cuánto lleva: una raya fina abajo
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.08f)))
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(r.progreso).height(2.dp).background(p.acento))
    }
}
