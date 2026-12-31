package com.aio.musica

import com.aio.shell.Seguir
import com.aio.shell.lugarDe
import com.aio.shell.tintar
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.aio.entrada.horizontalConDedo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.aio.entrada.verticalConDedo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.accion
import com.aio.juegos.CampoTexto
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.Texto

/*
 * Estilo Barra: fondo negro con paneles oscuros redondeados. A la izquierda Inicio y Buscar arriba y «Tu biblioteca»
 * debajo (la lista de tus playlists, álbumes, artistas, descargas y En mi PC, con su «Filtrar y ordenar»); en el centro
 * el contenido (Inicio con accesos y estantes, búsqueda, álbum o playlist en tabla, artista con populares); a la derecha la
 * cola si se abre; abajo, el reproductor fijo a lo ancho. Acento verde y títulos en letra geométrica. Las letras ocupan
 * el contenido sobre el color de la portada.
 */

private val AnchoLadoB = 300.dp
private val MargenB = 24.dp

@Composable
internal fun MarcoBarra(motor: MotorMusica, estado: EstadoMusica, alAbrirAjustes: () -> Unit) {
    val p = LocalPaleta.current
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LadoBarra(motor, estado, alAbrirAjustes)
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(p.radioPanel)).background(p.panel)) {
                if (estado.letras) LetrasBarra(motor, estado)
                else when (val a = estado.arriba) {
                    is PantallaMusica.Coleccion -> ColeccionBarra(motor, estado, a)
                    is PantallaMusica.BuscandoAlbum -> BuscandoAlbumMusica(motor, estado, a)
                    is PantallaMusica.Artista -> ArtistaBarra(motor, estado, a)
                    null -> when (estado.destino) {
                        DestinoMusica.Inicio -> InicioBarra(motor, estado)
                        DestinoMusica.Buscar -> BuscarBarra(motor, estado)
                        DestinoMusica.Descubrir -> {
                            val v = motor.vistaInicio()
                            PaginaRejillaB(estado, "Hecho para ti", "t:descubrir", v.hechoParaTi + v.recientes)
                        }
                        DestinoMusica.Recientes -> {
                            val v = motor.vistaInicio()
                            PaginaRejillaB(estado, "Escuchado recientemente", "t:recientes", (v.sigueEscuchando + v.recientes).distinctBy { it.ref })
                        }
                        DestinoMusica.Artistas -> PaginaRejillaB(estado, "Tus artistas", "t:artistas", (motor.vistaBiblioteca(FiltroBiblioteca.Artistas).tarjetas + motor.vistaInicio().tusArtistas).distinctBy { it.ref })
                        DestinoMusica.Albumes -> PaginaRejillaB(estado, "Álbumes", "t:albumes", motor.vistaBiblioteca(FiltroBiblioteca.Albumes).tarjetas)
                        DestinoMusica.Playlists -> PaginaRejillaB(estado, "Playlists", "t:playlists", motor.vistaBiblioteca(FiltroBiblioteca.Playlists).tarjetas)
                    }
                }
            }
            if (estado.cola) PanelColaBarra(motor, estado, Modifier.width(330.dp))
        }
        BarraReproduccionB(motor, estado)
    }
}

// ───────────── Barra lateral: Inicio, Buscar y Tu biblioteca ─────────────

@Composable
private fun LadoBarra(motor: MotorMusica, estado: EstadoMusica, alAbrirAjustes: () -> Unit) {
    val p = LocalPaleta.current
    val sinPila = estado.pila.isEmpty() && !estado.letras
    val resaltado = remember { com.aio.shell.IndicadorPestanas() }
    resaltado.Seguir(if (sinPila) "lado:${estado.destino.name}" else null)
    Column(Modifier.width(AnchoLadoB).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(p.radioPanel)).background(p.panel).padding(8.dp)) {
            NavB(resaltado, "Inicio", AioIconos.Inicio, "lado:Inicio", sinPila && estado.destino == DestinoMusica.Inicio) { estado.irA(DestinoMusica.Inicio) }
            NavB(resaltado, "Buscar", AioIconos.Buscar, "lado:Buscar", sinPila && estado.destino == DestinoMusica.Buscar) { estado.buscar() }
        }
        BibliotecaB(motor, estado, alAbrirAjustes, Modifier.weight(1f))
    }
}

@Composable
private fun NavB(resaltado: com.aio.shell.IndicadorPestanas, texto: String, icono: ImageVector, clave: String, elegido: Boolean, alElegir: () -> Unit) {
    val p = LocalPaleta.current
    Row(
        Modifier.fillMaxWidth().height(44.dp).lugarDe(resaltado, clave).accion(clave, 6.dp, alElegir = alElegir).clip(RoundedCornerShape(6.dp)).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        // el color se funde al cambiar (este estilo no lleva fondo en la elegida)
        val color = { androidx.compose.ui.graphics.lerp(p.secundario, p.texto, resaltado.brillo(clave, clave.takeIf { elegido })) }
        AioIcono(if (elegido) com.aio.ui.rellenar(icono) else icono, p.texto, 24.dp, Modifier.tintar(color))
        Texto(texto, tt(p, 16, FontWeight.Bold, p.texto), Modifier.tintar(color), sinCorte = true)
    }
}

/** «Tu biblioteca»: crear o importar, «Filtrar y ordenar» y la lista. */
@Composable
private fun BibliotecaB(motor: MotorMusica, estado: EstadoMusica, alAbrirAjustes: () -> Unit, modifier: Modifier) {
    val p = LocalPaleta.current
    val clave = "t:biblioteca"
    val todas = motor.vistaBiblioteca(null).tarjetas
    val visibles = tarjetasVisibles(estado, clave, todas)
    val f = estado.filtroTarjetas(clave)
    val abierta = (estado.arriba as? PantallaMusica.Coleccion)?.ref?.takeIf { estado.pila.size == 1 && !estado.letras }
    val artistaAbierto = (estado.arriba as? PantallaMusica.Artista)?.id?.takeIf { estado.pila.size == 1 && !estado.letras }
    val desde = reproduccionQuieta(motor).desde
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(p.radioPanel)).background(p.panel)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            AioIcono(AioIconos.Biblioteca, p.secundario, 22.dp)
            Texto("Tu biblioteca", tt(p, 16, FontWeight.Bold, p.secundario), Modifier.padding(start = 12.dp).weight(1f), sinCorte = true)
            IconoMusica(AioIconos.Mas, "lado:crear", p.secundario, tamano = 32.dp) { estado.menuCrear = true }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            BotonFiltrar("lado:filtrar", PanelFiltrar(clave, canciones = false), f.activo, estado, Modifier.weight(1f))
            Texto(
                (if (f.tipos.isEmpty()) "" else f.tipos.joinToString(", ") { it.titulo } + " · ") + f.orden.titulo,
                tm(12, color = p.apagado), Modifier.padding(end = 8.dp), lineas = 1,
            )
        }
        Column(Modifier.weight(1f).verticalConDedo(rememberScrollState()).padding(horizontal = 8.dp)) {
            visibles.forEach { t ->
                val k = "lado:col:${t.ref.tipo}:${t.ref.id}"
                val abiertaAhora = if (t.ref.tipo == TipoColeccion.Artista) artistaAbierto == t.ref.id else abierta?.tipo == t.ref.tipo && abierta.id == t.ref.id
                FilaBibliotecaB(t, k, estado, abiertaAhora, desde?.tipo == t.ref.tipo && desde.id == t.ref.id)
            }
            if (visibles.isEmpty()) Texto(
                if (todas.isEmpty()) "Aún no hay nada: crea o importa una playlist con «+»." else "Nada coincide con «Filtrar y ordenar».",
                tm(13, color = p.secundario), Modifier.padding(12.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp).height(40.dp).accion("lado:ajustes", 6.dp) { alAbrirAjustes() }.clip(RoundedCornerShape(6.dp)).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                AioIcono(AioIconos.Deslizadores, p.apagado, 18.dp)
                Texto("Ajustes de Música", tm(13, FontWeight.SemiBold, p.apagado), sinCorte = true)
            }
        }
    }
}

@Composable
private fun FilaBibliotecaB(t: TarjetaMusica, clave: String, estado: EstadoMusica, abierta: Boolean, sonandoDesde: Boolean) {
    val p = LocalPaleta.current
    val mapa = LocalMapaEnfoque.current
    val objetivo = ObjetivoMenu.Lista(t, conEnlace = t.ref.tipo in setOf(TipoColeccion.Album, TipoColeccion.PlaylistInternet))
    LocalObjetivos.current?.put(clave, objetivo)
    val enfocado = mapa?.enfocado == clave
    Row(
        Modifier.fillMaxWidth().height(64.dp).accion(clave, 6.dp) { if (t.ref.tipo == TipoColeccion.Artista) { estado.irA(estado.destino); estado.abrirArtista(t.ref.id, t.titulo) } else estado.irAColeccion(t.ref.copy(titulo = t.titulo)) }.clip(RoundedCornerShape(6.dp))
            .background(if (enfocado) p.foco else if (abierta) Color(0xFF232323) else Color.Transparent)
            
            .clicDerecho { pt -> estado.menu = MenuMusica(objetivo, ancla = pt) }
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        PortadaMusica(t.portada, t.ref.id, t.color, 48.dp, 4.dp, redonda = t.redonda)
        Column(Modifier.weight(1f)) {
            Texto(t.titulo, tm(15, FontWeight.Medium, if (sonandoDesde) p.acento else p.texto), lineas = 1)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (t.descargada) AioIcono(AioIconos.Descargar, p.acento, 12.dp)
                Texto(t.detalle, tm(13, color = p.secundario), lineas = 1)
            }
        }
        if (sonandoDesde) AioIcono(com.aio.ui.rellenar(AioIconos.Volumen), p.acento, 16.dp)
    }
}

// ───────────── Tarjetas y estantes ─────────────

/** Una tarjeta: portada, título y detalle sobre un fondo que se aclara al enfocarla, con el botón verde de reproducir. */
@Composable
private fun TarjetaB(t: TarjetaMusica, clave: String, estado: EstadoMusica, ancho: Dp = 186.dp, cancion: CancionMusica? = null, alElegir: () -> Unit = { abrirTarjeta(t, estado) }) {
    val p = LocalPaleta.current
    val mapa = LocalMapaEnfoque.current
    val objetivo = if (cancion != null) ObjetivoMenu.Cancion(cancion) else ObjetivoMenu.Lista(t, conEnlace = t.ref.tipo in setOf(TipoColeccion.Album, TipoColeccion.PlaylistInternet))
    LocalObjetivos.current?.put(clave, objetivo)
    val enfocado = mapa?.enfocado == clave
    val subida by animateFloatAsState(if (enfocado) 0f else 8f, label = "play")
    val portada = ancho - 24.dp
    Column(
        Modifier.width(ancho).accion(clave, 8.dp, alElegir = alElegir).clip(RoundedCornerShape(8.dp)).background(if (enfocado) Color(0xFF282828) else Color.Transparent)
            
            .clicDerecho { pt -> estado.menu = MenuMusica(objetivo, ancla = pt) }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box {
            PortadaMusica(t.portada, t.ref.id, t.color, portada, p.radioPortada, Modifier.shadow(8.dp, if (t.redonda) CircleShape else RoundedCornerShape(p.radioPortada)), redonda = t.redonda)
            if (enfocado && t.ref.tipo != TipoColeccion.Artista) Box(
                Modifier.align(Alignment.BottomEnd).offset(x = (-8).dp, y = (-8).dp + subida.dp).size(48.dp).shadow(8.dp, CircleShape).clip(CircleShape).background(p.acento),
                contentAlignment = Alignment.Center,
            ) { AioIcono(com.aio.ui.rellenar(AioIconos.Jugar), Color.Black, 20.dp) }
        }
        Spacer(Modifier.height(6.dp))
        Texto(t.titulo, tm(15, FontWeight.Bold, p.texto), lineas = 1)
        Texto(t.detalle.ifBlank { if (t.redonda) "Artista" else " " }, tm(13, color = p.secundario), lineas = 2)
    }
}

@Composable
private fun EstanteB(titulo: String, tarjetas: List<TarjetaMusica>, prefijo: String, estado: EstadoMusica, alTodo: (() -> Unit)? = null) {
    if (tarjetas.isEmpty()) return
    val p = LocalPaleta.current
    Column(Modifier.fillMaxWidth().padding(top = 22.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = MargenB), verticalAlignment = Alignment.CenterVertically) {
            TituloSeccion(titulo, Modifier.weight(1f))
            if (alTodo != null) Box(Modifier.accion("$prefijo:todo", 4.dp, alElegir = alTodo).clip(RoundedCornerShape(4.dp)).padding(4.dp)) {
                Texto("Mostrar todo", tm(13, FontWeight.Bold, p.secundario), sinCorte = true)
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalConDedo(rememberScrollState()).padding(horizontal = MargenB - 12.dp, vertical = 7.dp),
        ) { tarjetas.forEachIndexed { i, t -> TarjetaB(t, "$prefijo:$i:${t.ref.id}", estado) } }
    }
}

/** Una fila de recomendaciones: cada tarjeta es una canción y A la pone (y siguen las demás de su fila). */
@Composable
private fun RecomendacionesB(motor: MotorMusica, estado: EstadoMusica, e: EstanteMusica) {
    val p = LocalPaleta.current
    Column(Modifier.fillMaxWidth().padding(top = 20.dp)) {
        TituloSeccion(e.titulo, Modifier.padding(horizontal = MargenB))
        if (e.detalle.isNotBlank()) Texto(e.detalle, tm(13, color = p.secundario), Modifier.padding(horizontal = MargenB).padding(top = 3.dp), lineas = 1)
        Row(Modifier.fillMaxWidth().horizontalConDedo(rememberScrollState()).padding(horizontal = MargenB - 12.dp, vertical = 7.dp)) {
            e.canciones.forEachIndexed { i, c -> TarjetaB(tarjetaDeCancion(c), claveRecomendada(e, i), estado, cancion = c) { motor.reproducir(e.canciones, i) } }
        }
    }
}

@Composable
private fun RejillaB(tarjetas: List<TarjetaMusica>, prefijo: String, estado: EstadoMusica) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = MargenB - 12.dp)) {
        val columnas = (maxWidth / 186.dp).toInt().coerceAtLeast(2)
        val ancho = maxWidth / columnas
        Column {
            tarjetas.chunked(columnas).forEachIndexed { f, fila ->
                Row { fila.forEachIndexed { c, t -> TarjetaB(t, "$prefijo:${f * columnas + c}:${t.ref.id}", estado, ancho) } }
            }
        }
    }
}

/** Una página de tarjetas con «Filtrar y ordenar». */
@Composable
private fun PaginaRejillaB(estado: EstadoMusica, titulo: String, clave: String, tarjetas: List<TarjetaMusica>) {
    val p = LocalPaleta.current
    val visibles = tarjetasVisibles(estado, clave, tarjetas)
    visibles.firstOrNull()?.let { PrimerEnfoque("$clave:0:${it.ref.id}") } ?: PrimerEnfoque("$clave:filtrar")
    Desplazable(relleno = PaddingValues(top = 20.dp, bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = MargenB), verticalAlignment = Alignment.CenterVertically) {
            Texto(titulo, tt(p, 32), Modifier.weight(1f), lineas = 1)
            BotonFiltrar("$clave:filtrar", PanelFiltrar(clave, canciones = false), estado.filtroTarjetas(clave).activo, estado)
        }
        Spacer(Modifier.height(12.dp))
        if (visibles.isEmpty()) AvisoVacio(if (tarjetas.isEmpty()) "No hay nada aquí todavía." else "Nada coincide con «Filtrar y ordenar».")
        else RejillaB(visibles, clave, estado)
    }
}

// ───────────── Inicio ─────────────

@Composable
private fun InicioBarra(motor: MotorMusica, estado: EstadoMusica) {
    val p = LocalPaleta.current
    val v = motor.vistaInicio()
    val tono = colorMusica(v.accesos.firstOrNull()?.ref?.id ?: "inicio", v.accesos.firstOrNull()?.color)
    v.estantes.firstOrNull()?.let { PrimerEnfoque(claveRecomendada(it, 0)) } ?: v.accesos.firstOrNull()?.let { PrimerEnfoque("acceso:0:${it.ref.id}") } ?: v.hechoParaTi.firstOrNull()?.let { PrimerEnfoque("parati:0:${it.ref.id}") }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(320.dp).background(Brush.verticalGradient(listOf(tono.copy(alpha = 0.45f), Color.Transparent))))
        Desplazable(relleno = PaddingValues(top = 22.dp, bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = MargenB), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Texto(v.saludo, tt(p, 32), sinCorte = true)
                EstadoRecomendaciones(v)
            }
            v.estantes.forEach { RecomendacionesB(motor, estado, it) }
            if (v.vacio && v.estantes.isEmpty() && !v.actualizando) AvisoVacio("Aún no escuchas nada aquí. Busca algo, importa una playlist o agrega tus carpetas en Ajustes de Música.") {
                BotonTextoMusica("Buscar", "vacio:buscar", AioIconos.Buscar, principal = true) { estado.buscar() }
                BotonTextoMusica("Importar playlist", "vacio:importar", AioIconos.Enlace) { estado.importar = "" }
            }
            if (v.accesos.isNotEmpty()) BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = MargenB).padding(top = 18.dp)) {
                val columnas = 4
                val ancho = (maxWidth - 10.dp * (columnas - 1)) / columnas
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    v.accesos.take(8).chunked(columnas).forEachIndexed { f, fila ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            fila.forEachIndexed { c, t -> AccesoB(t, "acceso:${f * columnas + c}:${t.ref.id}", estado, ancho) }
                        }
                    }
                }
            }
            EstanteB("Mezclas según lo que escuchas", v.hechoParaTi, "parati", estado) { estado.irA(DestinoMusica.Descubrir) }
            EstanteB("Escuchado recientemente", v.recientes, "reciente", estado) { estado.irA(DestinoMusica.Recientes) }
            EstanteB("Tus artistas", v.tusArtistas, "artista", estado) { estado.irA(DestinoMusica.Artistas) }
            EstanteB("Sigue escuchando", v.sigueEscuchando, "sigue", estado)
        }
    }
}

/** Un acceso rápido del Inicio: portada a la izquierda, título; enfocado se aclara y sale el botón verde. */
@Composable
private fun AccesoB(t: TarjetaMusica, clave: String, estado: EstadoMusica, ancho: Dp) {
    val p = LocalPaleta.current
    val mapa = LocalMapaEnfoque.current
    val objetivo = ObjetivoMenu.Lista(t)
    LocalObjetivos.current?.put(clave, objetivo)
    val enfocado = mapa?.enfocado == clave
    Row(
        Modifier.width(ancho).height(60.dp).accion(clave, 4.dp) { abrirTarjeta(t, estado) }.clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = if (enfocado) 0.2f else 0.08f))
            
            .clicDerecho { pt -> estado.menu = MenuMusica(objetivo, ancla = pt) },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PortadaMusica(t.portada, t.ref.id, t.color, 60.dp, 0.dp, Modifier.shadow(6.dp))
        Texto(t.titulo, tm(14, FontWeight.Bold, p.texto), Modifier.weight(1f), lineas = 2)
        if (enfocado) Box(Modifier.padding(end = 10.dp).size(36.dp).clip(CircleShape).background(p.acento), contentAlignment = Alignment.Center) {
            AioIcono(com.aio.ui.rellenar(AioIconos.Jugar), Color.Black, 16.dp)
        }
    }
}

// ───────────── Buscar ─────────────

@Composable
private fun BuscarBarra(motor: MotorMusica, estado: EstadoMusica) {
    val p = LocalPaleta.current
    val texto = textoBuscado(estado)
    val v = motor.vistaBuscar(texto, estado.filtroBuscar)
    val r = ResultadosBusqueda(v, estado.filtroBuscar)
    val sonando = idSonando(motor)
    val pedir = remember { FocusRequester() }
    PedirBusqueda(estado, pedir)
    PrimerEnfoque(ClaveCampoMusica)
    fun reproducirDe(lista: List<CancionMusica>, i: Int) { motor.guardarBusqueda(texto); motor.reproducir(lista, i) }
    Desplazable(relleno = PaddingValues(top = 18.dp, bottom = 24.dp)) {
        // la caja de búsqueda: una pastilla con su contorno blanco mientras se escribe
        val mapa = LocalMapaEnfoque.current
        val activa = mapa?.enfocado == ClaveCampoMusica
        Row(
            Modifier.padding(horizontal = MargenB).widthIn(max = 480.dp).fillMaxWidth().height(40.dp).accion(ClaveCampoMusica, 8.dp, anillo = false) { runCatching { pedir.requestFocus() } }.clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.05f)).border(if (activa) 2.dp else 1.dp, if (activa) Color.White else com.aio.shell.BordePlano, RoundedCornerShape(8.dp))
                .padding(start = 14.dp, end = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            AioIcono(AioIconos.Buscar, p.secundario, 20.dp)
            CampoTexto(
                estado.busqueda, estado.busqueda.ifEmpty { "¿Qué quieres escuchar?" }, tm(15, color = if (estado.busqueda.isEmpty()) p.secundario else p.texto),
                alCambiar = { estado.busqueda = it }, modifier = Modifier.weight(1f), pedir = pedir, etiquetaListo = "Buscar",
            )
            if (estado.busqueda.isNotEmpty()) IconoMusica(AioIconos.Cerrar, "buscar:borrar", p.secundario, tamano = 30.dp, tamanoIcono = 16.dp) { estado.busqueda = "" }
            com.aio.shell.GlifoBoton("Y", lado = 20.dp)
        }
        TiposDeResultado(estado, Modifier.padding(horizontal = MargenB).padding(top = 8.dp))
        if (texto.isBlank()) {
            if (v.recientes.isNotEmpty()) Column(Modifier.padding(horizontal = MargenB).padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TituloSeccion("Búsquedas recientes")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    v.recientes.forEachIndexed { i, b ->
                        Row(
                            Modifier.accion("reciente:$i", 8.dp) { estado.busqueda = b }.clip(RoundedCornerShape(8.dp)).background(Color(0xFF181818)).padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AioIcono(AioIconos.Reloj, p.secundario, 16.dp)
                            Texto(b, tm(14, FontWeight.SemiBold, p.texto), sinCorte = true)
                        }
                    }
                }
            }
            val inicio = motor.vistaInicio()
            val mosaicos = (inicio.hechoParaTi + inicio.tusArtistas).take(12)
            if (mosaicos.isNotEmpty()) Column(Modifier.padding(horizontal = MargenB).padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TituloSeccion("Explorar lo tuyo")
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columnas = 4
                    val ancho = (maxWidth - 16.dp * (columnas - 1)) / columnas
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        mosaicos.chunked(columnas).forEachIndexed { f, fila ->
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                fila.forEachIndexed { c, t -> MosaicoB(t, "explorar:${f * columnas + c}:${t.ref.id}", estado, ancho) }
                            }
                        }
                    }
                }
            }
            return@Desplazable
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = MargenB).padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            r.principal?.let { c ->
                Column(Modifier.weight(0.42f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TituloSeccion("Resultado principal")
                    PrincipalB(c, v.principalPorLetra, estado) { reproducirDe(listOf(c) + r.canciones.filter { it.id != c.id }, 0) }
                }
            }
            if (r.conCanciones && r.canciones.isNotEmpty()) Column(Modifier.weight(0.58f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TituloSeccion("Canciones")
                val n = if (estado.filtroBuscar == FiltroBuscarMusica.Todo) 4 else r.canciones.size
                r.canciones.take(n).forEachIndexed { i, c ->
                    FilaCancionB(c, "res:$i:${c.id}", null, motor, estado, c.id == sonando, conPortada = true) { reproducirDe(r.canciones, i) }
                }
            }
        }
        EstanteB("Artistas", r.artistas, "art", estado)
        EstanteB("Álbumes", r.albumes, "alb", estado)
        if (r.playlists.isNotEmpty()) Column(Modifier.padding(horizontal = MargenB).padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TituloSeccion("Playlists en internet")
            r.playlists.forEachIndexed { i, pl ->
                Row(
                    Modifier.fillMaxWidth().height(56.dp).accion("pl:$i", 4.dp) { abrirPlaylistInternet(pl, motor, estado) }.clip(RoundedCornerShape(4.dp)).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    PortadaMusica(pl.portada, pl.enlace, null, 40.dp, 4.dp)
                    Column(Modifier.weight(1f)) {
                        Texto(pl.titulo, tm(15, FontWeight.Medium, p.texto), lineas = 1)
                        Texto(listOfNotNull("Playlist", pl.servicio, pl.canciones?.let { "$it canciones" }).joinToString(" · "), tm(13, color = p.secundario), lineas = 1)
                    }
                    if (pl.coincideNombre) Etiqueta("Coincide")
                    Texto(if (pl.ref != null) "Abrir" else "Importar", tm(13, FontWeight.Bold, p.texto), sinCorte = true)
                }
            }
        }
        if (r.porLetra.isNotEmpty()) Column(Modifier.padding(horizontal = MargenB).padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TituloSeccion("En la letra")
            r.porLetra.forEachIndexed { i, l ->
                FilaCancionB(l.cancion, "letra:$i:${l.cancion.id}", null, motor, estado, l.cancion.id == sonando, conPortada = true, extra = l.fragmento) {
                    reproducirDe(r.porLetra.map { it.cancion }, i)
                }
            }
        }
        when {
            v.carga == CargaMusica.Cargando -> AvisoVacio("Buscando «$texto»…")
            v.carga == CargaMusica.Error -> AvisoVacio(v.mensaje ?: "No se pudo buscar.")
            r.nada -> AvisoVacio("No se encontró «$texto». Revisa cómo se escribe o busca con menos palabras.")
        }
    }
}

/** Un mosaico de color con el título arriba y la portada inclinada abajo a la derecha (Buscar sin texto). */
@Composable
private fun MosaicoB(t: TarjetaMusica, clave: String, estado: EstadoMusica, ancho: Dp) {
    val mapa = LocalMapaEnfoque.current
    val objetivo = ObjetivoMenu.Lista(t)
    LocalObjetivos.current?.put(clave, objetivo)
    val enfocado = mapa?.enfocado == clave
    val base = colorMusica(t.ref.id, t.color)
    Box(
        Modifier.width(ancho).height(ancho * 0.56f).accion(clave, 8.dp) { abrirTarjeta(t, estado) }.clip(RoundedCornerShape(8.dp)).background(base)
            .clicDerecho { pt -> estado.menu = MenuMusica(objetivo, ancla = pt) },
    ) {
        Texto(t.titulo, tm(20, FontWeight.Bold, Color.White), Modifier.padding(14.dp).width(ancho * 0.62f), lineas = 2)
        PortadaMusica(
            t.portada, t.ref.id, t.color, ancho * 0.34f, 4.dp,
            Modifier.align(Alignment.BottomEnd).offset(x = 12.dp, y = 6.dp).rotate(25f).shadow(8.dp, RoundedCornerShape(4.dp)), redonda = t.redonda,
        )
        if (enfocado) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.08f)))
    }
}

/** El resultado principal: portada, título grande, «Canción» y el artista; enfocado sale el botón verde. */
@Composable
private fun PrincipalB(c: CancionMusica, porLetra: Boolean, estado: EstadoMusica, alElegir: () -> Unit) {
    val p = LocalPaleta.current
    val mapa = LocalMapaEnfoque.current
    LocalObjetivos.current?.put("principal", ObjetivoMenu.Cancion(c))
    val enfocado = mapa?.enfocado == "principal"
    Box(
        Modifier.fillMaxWidth().height(232.dp).accion("principal", 8.dp, alElegir = alElegir).clip(RoundedCornerShape(8.dp)).background(if (enfocado) Color(0xFF282828) else Color(0xFF181818))
            .clicDerecho { pt -> estado.menu = MenuMusica(ObjetivoMenu.Cancion(c), ancla = pt) }
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PortadaMusica(c.portada, c.id, c.color, 92.dp, 4.dp, Modifier.shadow(8.dp, RoundedCornerShape(4.dp)))
            Texto(c.titulo, tt(p, 30), lineas = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(RoundedCornerShape(999.dp)).background(Color.Black.copy(alpha = 0.4f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Texto(if (porLetra) "Por la letra" else "Canción", tm(12, FontWeight.Bold, p.texto), sinCorte = true)
                }
                Texto(c.artista, tm(14, FontWeight.SemiBold, p.secundario), lineas = 1)
            }
        }
        if (enfocado) Box(Modifier.align(Alignment.BottomEnd).size(52.dp).shadow(8.dp, CircleShape).clip(CircleShape).background(p.acento), contentAlignment = Alignment.Center) {
            AioIcono(com.aio.ui.rellenar(AioIconos.Jugar), Color.Black, 22.dp)
        }
    }
}

// ───────────── Filas de canciones (tabla) ─────────────

/** El encabezado de la tabla: #, Título, Álbum y el reloj. */
@Composable
private fun EncabezadoTablaB(conAlbum: Boolean) {
    val p = LocalPaleta.current
    Column(Modifier.padding(horizontal = MargenB)) {
        Row(Modifier.fillMaxWidth().height(36.dp).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(24.dp), contentAlignment = Alignment.CenterEnd) { Texto("#", tm(14, color = p.secundario), sinCorte = true) }
            Texto("Título", tm(14, color = p.secundario), Modifier.weight(1f), sinCorte = true)
            if (conAlbum) Texto("Álbum", tm(14, color = p.secundario), Modifier.weight(0.7f), sinCorte = true)
            Box(Modifier.width(110.dp), contentAlignment = Alignment.CenterEnd) { AioIcono(AioIconos.Reloj, p.secundario, 16.dp) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.1f)))
        Spacer(Modifier.height(8.dp))
    }
}

/** Una canción de la tabla: número (o ▶ enfocada, o la bocina si suena), portada, título y artista, álbum, Me gusta, descarga y duración. */
@Composable
private fun FilaCancionB(
    c: CancionMusica, clave: String, numero: Int?, motor: MotorMusica, estado: EstadoMusica, sonando: Boolean,
    conPortada: Boolean = false, conAlbum: Boolean = false, enPlaylist: String? = null, extra: String? = null, enAlbum: Boolean = false, senalada: Boolean = false, alElegir: () -> Unit,
) {
    val p = LocalPaleta.current
    val mapa = LocalMapaEnfoque.current
    val objetivo = ObjetivoMenu.Cancion(c, enPlaylist, enAlbum)
    LocalObjetivos.current?.put(clave, objetivo)
    val enfocado = mapa?.enfocado == clave
    val menuAbierto = (estado.menu?.objetivo as? ObjetivoMenu.Cancion)?.cancion?.id == c.id
    Row(
        Modifier.fillMaxWidth().height(56.dp).accion(clave, 4.dp, alElegir = alElegir).clip(RoundedCornerShape(4.dp))
            .background(if (enfocado || menuAbierto || senalada) Color.White.copy(alpha = 0.1f) else Color.Transparent)
            
            .clicDerecho { pt -> estado.menu = MenuMusica(objetivo, ancla = pt) }
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (numero != null) Box(Modifier.width(24.dp), contentAlignment = Alignment.CenterEnd) {
            when {
                enfocado -> AioIcono(com.aio.ui.rellenar(if (sonando && motor.ahora.sonando) AioIconos.Pausa else AioIconos.Jugar), p.texto, 14.dp)
                sonando -> AioIcono(com.aio.ui.rellenar(AioIconos.Volumen), p.acento, 15.dp)
                else -> Texto("$numero", tm(15, color = p.secundario), sinCorte = true)
            }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (conPortada) PortadaMusica(c.portada, c.id, c.color, 40.dp, 4.dp)
            Column(Modifier.weight(1f)) {
                Texto(c.titulo, tm(15, FontWeight.Medium, if (sonando) p.acento else p.texto), lineas = 1)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (c.letraGuardada) Etiqueta("LETRA")
                    if (c.descarga == EstadoDescarga.Descargada) AioIcono(AioIconos.Descargar, p.acento, 12.dp)
                    val d = listOfNotNull(c.artista.ifBlank { null }, extra).joinToString(" · ")
                    Texto(d, tm(13, color = if (enfocado) p.texto else p.secundario), lineas = 1)
                }
            }
        }
        if (conAlbum) Texto(c.album ?: "", tm(13, color = p.secundario), Modifier.weight(0.7f), lineas = 1)
        Row(Modifier.width(110.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            if (motor.esMeGusta(c.id)) AioIcono(com.aio.ui.rellenar(AioIconos.Corazon), p.acento, 15.dp)
            if (c.descarga != EstadoDescarga.Descargada) DescargaDeCancion(c)
            Texto(if (c.duracionSeg > 0) c.duracion else "", tm(13, color = p.secundario), sinCorte = true)
        }
    }
}

// ───────────── Álbum y playlist ─────────────

@Composable
private fun ColeccionBarra(motor: MotorMusica, estado: EstadoMusica, pantalla: PantallaMusica.Coleccion) {
    val p = LocalPaleta.current
    val ref = pantalla.ref
    val v = motor.vistaColeccion(ref)
    val sonando = idSonando(motor)
    val clave = "c:${ref.tipo}:${ref.id}"
    val visibles = cancionesVisibles(estado, motor, clave, v.canciones)
    val base = colorMusica(ref.id, v.color)
    val tono = colorDePortada(v.portada, base)
    val objetivoLista = ObjetivoMenu.Lista(TarjetaMusica(ref, v.titulo, v.tipo, v.portada, v.descargada, color = v.color), editable = v.editable, conEnlace = v.enlace != null)
    LocalObjetivos.current?.put("col:mas", objetivoLista)
    PrimerEnfoque("col:reproducir")
    LlegarALaCancion(estado, visibles) { "c:${ref.id}:$it" }
    val senalada = remember(visibles, pantalla.cancion) { pantalla.cancion?.let { lugarDeCancion(visibles, it) } ?: -1 }
    Desplazable(relleno = PaddingValues(bottom = 24.dp)) {
        Row(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(tono, oscurecerMusica(tono)))).padding(start = MargenB, end = MargenB, top = 56.dp, bottom = MargenB),
            horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.Bottom,
        ) {
            PortadaMusica(v.portada, ref.id, v.color, 220.dp, 4.dp, Modifier.shadow(30.dp, RoundedCornerShape(4.dp)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Texto(v.tipo, tm(14, FontWeight.Medium, Color.White), sinCorte = true)
                Texto(v.titulo, tt(p, if (v.titulo.length > 18) 52 else 76, FontWeight.ExtraBold, Color.White), lineas = 1)
                val i = v.detalle.indexOf(" · ")
                Texto(
                    buildAnnotatedString {
                        if (i < 0) append(v.detalle) else {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) { append(v.detalle.substring(0, i)) }
                            append(v.detalle.substring(i))
                        }
                    },
                    tm(14, color = Color.White.copy(alpha = 0.8f)), lineas = 2,
                )
            }
        }
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(oscurecerMusica(tono).copy(alpha = 0.45f), Color.Transparent))).padding(MargenB)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                val suenaEsta = motor.ahora.desde?.let { it.tipo == ref.tipo && it.id == ref.id } == true && motor.ahora.sonando
                BotonReproducir("col:reproducir", suenaEsta, 56.dp, p.acento, Color.Black) {
                    if (suenaEsta) motor.alternarPausa() else motor.reproducir(visibles, 0, false, ref)
                }
                IconoMusica(AioIconos.Aleatorio, "col:aleatorio", p.secundario, tamano = 40.dp, tamanoIcono = 26.dp) {
                    motor.reproducir(visibles, visibles.indices.randomOrNull() ?: 0, true, ref)
                }
                if (ref.tipo != TipoColeccion.EnMiPc) Box(
                    Modifier.size(34.dp).accion("col:descargar", 17.dp) { if (!v.descargada) { motor.descargarColeccion(ref); estado.aviso = "Se descarga «${v.titulo}»." } }.clip(CircleShape).border(2.dp, if (v.descargada || v.bajando > 0) p.acento else p.secundario, CircleShape)
                        ,
                    contentAlignment = Alignment.Center,
                ) { AioIcono(AioIconos.Descargar, if (v.descargada || v.bajando > 0) p.acento else p.secundario, 16.dp) }
                if (ref.tipo in setOf(TipoColeccion.Album, TipoColeccion.PlaylistInternet)) {
                    IconoMusica(AioIconos.Corazon, "col:guardar", if (v.guardada) p.acento else p.secundario, tamano = 40.dp, tamanoIcono = 26.dp, relleno = v.guardada) { motor.alternarGuardado(ref) }
                }
                IconoMusica(AioIconos.MasOpciones, "col:mas", p.secundario, tamano = 40.dp, tamanoIcono = 26.dp) { estado.menu = MenuMusica(objetivoLista) }
                if (v.bajando > 0) Texto("Bajando ${v.bajando} · ${v.progreso} %", tm(13, color = p.secundario), sinCorte = true)
                Spacer(Modifier.weight(1f))
                BotonFiltrar("col:filtrar", PanelFiltrar(clave, canciones = true), estado.filtroCanciones(clave).activo, estado)
            }
        }
        val conAlbum = ref.tipo != TipoColeccion.Album
        EncabezadoTablaB(conAlbum)
        Column(Modifier.padding(horizontal = MargenB)) {
            visibles.forEachIndexed { i, c ->
                FilaCancionB(c, "c:${ref.id}:$i", i + 1, motor, estado, c.id == sonando, conPortada = conAlbum, conAlbum = conAlbum, enPlaylist = if (v.editable) ref.id else null, enAlbum = ref.tipo == TipoColeccion.Album, senalada = i == senalada) {
                    motor.reproducir(visibles, i, false, ref)
                }
            }
        }
        when {
            v.carga == CargaMusica.Cargando -> AvisoVacio("Cargando «${v.titulo}»…")
            v.carga == CargaMusica.Error -> AvisoVacio(v.mensaje ?: "No se pudo cargar.")
            v.canciones.isEmpty() -> AvisoVacio(v.mensaje ?: "No hay canciones.")
            visibles.isEmpty() -> AvisoVacio("Ninguna canción coincide con «Filtrar y ordenar».")
            else -> Texto(resumenCanciones(visibles), tm(13, color = p.secundario), Modifier.padding(horizontal = MargenB + 16.dp, vertical = 16.dp))
        }
    }
}

// ───────────── Artista ─────────────

@Composable
private fun ArtistaBarra(motor: MotorMusica, estado: EstadoMusica, a: PantallaMusica.Artista) {
    val p = LocalPaleta.current
    val v = motor.vistaArtista(a.id, a.nombre)
    val sonando = idSonando(motor)
    val ref = RefColeccion(TipoColeccion.Artista, a.id, v.nombre)
    val objetivo = ObjetivoMenu.Lista(TarjetaMusica(ref, v.nombre, "Artista", v.portada, redonda = true), conEnlace = v.enlace != null)
    LocalObjetivos.current?.put("art:mas", objetivo)
    PrimerEnfoque("art:reproducir")
    val base = colorMusica(a.id)
    Desplazable(relleno = PaddingValues(bottom = 24.dp)) {
        Box(Modifier.fillMaxWidth().height(300.dp)) {
            if (v.portada != null) com.aio.ui.ImagenPortada(v.portada, Modifier.fillMaxSize().graphicsLayer { alpha = 0.9f })
            else Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(base, oscurecerMusica(base)))))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))))
            Column(Modifier.align(Alignment.BottomStart).padding(MargenB)) {
                Texto("Artista", tm(14, FontWeight.Medium, Color.White), sinCorte = true)
                Texto(v.nombre.ifBlank { a.nombre }, tt(p, 88, FontWeight.ExtraBold, Color.White), lineas = 1)
            }
        }
        Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(oscurecerMusica(base).copy(alpha = 0.5f), Color.Transparent))).padding(MargenB),
            horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
            BotonReproducir("art:reproducir", false, 56.dp, p.acento, Color.Black) { motor.reproducir(v.populares, 0, false, ref) }
            BotonTextoMusica(if (v.guardado) "Siguiendo" else "Seguir", "art:seguir") { motor.alternarGuardado(ref) }
            IconoMusica(AioIconos.MasOpciones, "art:mas", p.secundario, tamano = 40.dp, tamanoIcono = 26.dp) { estado.menu = MenuMusica(objetivo) }
        }
        if (v.populares.isNotEmpty()) Column(Modifier.padding(horizontal = MargenB)) {
            TituloSeccion("Populares", Modifier.padding(bottom = 10.dp))
            v.populares.forEachIndexed { i, c ->
                FilaCancionB(c, "pop:$i", i + 1, motor, estado, c.id == sonando, conPortada = true) { motor.reproducir(v.populares, i, false, ref) }
            }
        }
        EstanteB("Álbumes", v.albumes, "artalb", estado)
        EstanteB("Sencillos y EP", v.sencillos, "artsen", estado)
        if (v.colaboraciones.isNotEmpty()) RecomendacionesB(motor, estado, EstanteMusica("artcol", "Canciones en las que participa", "", v.colaboraciones))
        EstanteB("Aparece en", v.apareceEn, "artapa", estado)
        EstanteB("Playlists donde sale", v.playlists, "artpl", estado)
        EstanteB("A sus fans también les gusta", v.relacionados, "artrel", estado)
        if (v.carga == CargaMusica.Lista && v.buscandoMas) AvisoVacio("Buscando canciones y discos donde participa…")
        if (v.carga == CargaMusica.Cargando) AvisoVacio("Cargando a ${v.nombre.ifBlank { "este artista" }}…")
        if (v.carga == CargaMusica.Error) AvisoVacio(v.mensaje ?: "No se pudo cargar el artista.")
    }
}

// ───────────── Reproductor de abajo ─────────────

/**
 * El reproductor fijo de abajo, a lo ancho: a la izquierda la canción (abre la pantalla de reproducción) y Me gusta; al
 * centro aleatorio, anterior, pausa, siguiente, repetir y el avance (A y ←/→ adelantan o atrasan 10 s); a la derecha
 * letras, cola, silencio, volumen (A y ←/→) y pantalla completa.
 */
@Composable
private fun BarraReproduccionB(motor: MotorMusica, estado: EstadoMusica) {
    val p = LocalPaleta.current
    val r = motor.vistaReproduccion()
    val c = r.actual
    Row(Modifier.fillMaxWidth().height(84.dp).background(p.fondo).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(0.3f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f, fill = false).accion("rep:abrir", 6.dp) { if (c != null) estado.abrirReproduciendo() }.clip(RoundedCornerShape(6.dp))
                    .clicDerecho { pt -> if (c != null) estado.menu = MenuMusica(ObjetivoMenu.Cancion(c), ancla = pt) }.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                PortadaMusica(c?.portada, c?.id ?: "", c?.color, 56.dp, 4.dp)
                Column {
                    Texto(c?.titulo ?: "No suena nada", tm(14, FontWeight.Medium, p.texto), lineas = 1)
                    Texto(c?.artista ?: "Elige algo para escuchar", tm(12, color = p.secundario), lineas = 1)
                }
            }
            if (c != null) {
                val gusta = motor.esMeGusta(c.id)
                IconoMusica(AioIconos.Corazon, "rep:megusta", if (gusta) p.acento else p.secundario, tamano = 32.dp, tamanoIcono = 17.dp, relleno = gusta) { motor.alternarMeGusta(c) }
            }
        }
        Column(Modifier.weight(0.4f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    IconoMusica(AioIconos.Aleatorio, "rep:aleatorio", if (r.aleatorio) p.acento else p.secundario, tamano = 32.dp) { motor.alternarAleatorio() }
                    if (r.aleatorio) Box(Modifier.align(Alignment.BottomCenter).size(4.dp).clip(CircleShape).background(p.acento))
                }
                IconoMusica(AioIconos.Anterior, "rep:anterior", p.secundario, tamano = 32.dp, relleno = true) { motor.anterior() }
                BotonReproducir("rep:pausa", r.sonando, 34.dp, Color.White, Color.Black) { motor.alternarPausa() }
                IconoMusica(AioIconos.Siguiente, "rep:siguiente", p.secundario, tamano = 32.dp, relleno = true) { motor.siguiente() }
                Box {
                    IconoMusica(AioIconos.Repetir, "rep:repetir", if (r.repetir != Repetir.No) p.acento else p.secundario, tamano = 32.dp) { motor.cambiarRepetir() }
                    if (r.repetir == Repetir.Una) Texto("1", tm(9, FontWeight.Bold, p.acento), Modifier.align(Alignment.TopEnd), sinCorte = true)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Texto(formatoTiempo(r.posicionMs), tm(11, color = p.secundario), sinCorte = true)
                DeslizadorEnfocable(
                    "rep:avance", r.progreso, estado, alPaso = { d -> motor.adelantar(10 * d) }, alCambiar = { f -> motor.irA((f * r.duracionMs).toLong()) },
                    modifier = Modifier.weight(1f), riel = Color(0xFF4D4D4D), alSoltar = true,
                )
                Texto(formatoTiempo(r.duracionMs), tm(11, color = p.secundario), sinCorte = true)
            }
        }
        Row(Modifier.weight(0.3f), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            IconoMusica(AioIconos.Microfono, "rep:letras", if (estado.letras) p.acento else p.secundario, tamano = 32.dp, tamanoIcono = 17.dp) { estado.alternarLetras(EstiloMusica.Barra) }
            IconoMusica(AioIconos.Lista, "rep:cola", if (estado.cola) p.acento else p.secundario, tamano = 32.dp, tamanoIcono = 17.dp) { estado.alternarCola(EstiloMusica.Barra) }
            IconoMusica(if (r.silencio || r.volumen == 0) AioIconos.VolumenBajo else AioIconos.Volumen, "rep:silencio", if (r.silencio) p.acento else p.secundario, tamano = 32.dp, tamanoIcono = 17.dp) { motor.alternarSilencio() }
            DeslizadorEnfocable(
                "rep:volumen", r.volumen / 100f, estado, alPaso = { d -> motor.cambiarVolumen(motor.ahora.volumen + 5 * d) },
                alCambiar = { f -> motor.cambiarVolumen(Math.round(f * 100)) }, modifier = Modifier.width(100.dp), riel = Color(0xFF4D4D4D),
            )
            IconoMusica(AioIconos.PantallaCompleta, "rep:pantalla", p.secundario, tamano = 32.dp, tamanoIcono = 17.dp) { if (c != null) estado.abrirReproduciendo() }
        }
    }
}
