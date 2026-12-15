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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.EventoEntrada
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.ManejarMapa
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.juegos.CampoTexto
import com.aio.juegos.ChipJuegos
import com.aio.shell.BarraSuperior
import com.aio.shell.FilaPistas
import com.aio.shell.Pista
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.BarraProgreso
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Portada
import com.aio.ui.Texto
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * La sección Música, MÍNIMA pero funcional con control, teclado y ratón (como Cine antes de su diseño). El diseño de
 * cada pantalla sigue su ilustración (MusicaInicio, MusicaAlbum, MusicaBuscar, MusicaLetras, MusicaBigPicture,
 * MiniReproductor) y lo pone quien las dibuje, sin cambiar el contrato ([MotorMusica], [EstadoMusica]).
 *
 * Botones (los de MusicaBigPicture): A elegir, B atrás (sin nada abierto, al Inicio de AIO), Y letras, X descargar lo
 * enfocado, LT/RT canción anterior/siguiente, Menú opciones de lo enfocado (si no hay nada enfocado, Configuración),
 * Vista pausa o sigue. LB/RB siguen cambiando de sección de AIO. Teclado: flechas, Enter, Esc, X, F (Y), RePág/AvPág
 * (LT/RT) y F10 (Menú).
 */

/** La caja de texto de Buscar e Importar: B la deja. */
internal const val ClaveCampoMusica = "campoMusica"

@Composable
fun SeccionMusica(
    motor: MotorMusica,
    estado: EstadoMusica,
    modifier: Modifier = Modifier,
    alSalir: () -> Unit = {},
    /** Configuración › Música. */
    alAbrirAjustes: () -> Unit = {},
    /** Lo enfocado al abrir (las capturas de revisión lo ponen como en la ilustración). */
    enfoqueInicial: Any? = null,
) {
    val arriba = estado.arriba
    val escritorio = com.aio.shell.LocalModoEscritorio.current
    // un mapa de enfoque por pantalla (al volver, cada una empieza sin nada marcado, como Juegos y Cine)
    val mapa = remember(arriba, estado.pestana, escritorio) { MapaEnfoque().apply { enfocado = enfoqueInicial } }
    val objetivos = remember(mapa) { HashMap<Any, ObjetivoMenu>() }
    val focoRaiz = com.aio.app.LocalFocoRaiz.current
    val hayVentana = estado.menu != null || estado.elegirPlaylist != null || estado.importar != null || estado.nombrar != null || estado.menuCrear
    ManejarMapa(mapa, activa = !hayVentana) { e -> manejarMusica(e, motor, estado, mapa, objetivos, alSalir, focoRaiz) }
    val barra = com.aio.shell.LocalAccionesBarra.current
    val accionesBarra = remember(barra, estado) {
        com.aio.shell.AccionesBarra(barra.alElegirSeccion, barra.alAbrirConfiguracion, { estado.irA(PestanaMusica.Buscar) }, barra.alAbrirNotificaciones)
    }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa, LocalObjetivos provides objetivos, com.aio.shell.LocalAccionesBarra provides accionesBarra) {
        Box(modifier.fillMaxSize()) {
            val enLetras = escritorio && arriba == null && estado.pestana == PestanaMusica.Letras
            ColumnaCss(
                Modifier.fillMaxSize().let { m ->
                    if (enLetras) m.fondoLetras(motor.ajustes.estiloLetras) else if (escritorio) m.background(Color.Black) else m.fondoBigPicture()
                }.clipToBounds(),
            ) {
                BarraSuperior(activa = Seccion.Musica)
                if (enLetras) {
                    LetrasMusica(motor, estado, Modifier.pesoCss(1f).fillMaxWidth())
                    BarraReproduccionMusica(motor, estado, alMini = { estado.miniPedido = true; alSalir() })
                } else if (escritorio) {
                    FilaCss(Modifier.pesoCss(1f).fillMaxWidth().padding(horizontal = 8.dp), separacion = 8.dp, alinear = com.aio.ui.AlinearCss.Estirar) {
                        val abierta = (arriba as? PantallaMusica.Coleccion)?.ref
                        BibliotecaMusica(motor, estado, abierta)
                        val centro = Modifier.pesoCss(1f).fillMaxHeight()
                        if (arriba == null && estado.pestana == PestanaMusica.Inicio) {
                            CentroInicioMusica(motor, estado, centro)
                            PanelAhoraMusica(motor, estado)
                        } else Box(centro.clip(RoundedCornerShape(10.dp)).background(FondoPanelMusica)) {
                            if (arriba == null && estado.pestana == PestanaMusica.Buscar) BuscarMusica(motor, estado)
                            else if (arriba is PantallaMusica.Coleccion) AlbumMusica(motor, estado, arriba.ref)
                            else if (arriba == null && estado.pestana == PestanaMusica.Descargas) AlbumMusica(motor, estado, RefColeccion.Descargas)
                            else CentroMinimo(motor, estado, arriba)
                        }
                    }
                    BarraReproduccionMusica(motor, estado, alMini = { estado.miniPedido = true; alSalir() })
                } else ContenidoBigPicture(motor, estado, arriba, alAbrirAjustes)
            }
            if (estado.menuCrear) MenuCrearMusica(motor, estado)
            estado.menu?.let { if (escritorio) MenuEscritorioMusica(motor, estado, it) else MenuVidrioMusica(motor, estado, it) }
            estado.elegirPlaylist?.let { ElegirPlaylistMinima(motor, estado, it) }
            estado.nombrar?.let { NombrarPlaylistVentana(motor, estado, it) }
            estado.importar?.let { ImportarMusica(motor, estado, it, focoRaiz) }
            estado.aviso?.let { com.aio.cine.AvisoCine(it) { estado.aviso = null } }
        }
    }
}

@Composable
internal fun CentroMinimo(motor: MotorMusica, estado: EstadoMusica, arriba: PantallaMusica?) {
                    run {
                    when (arriba) {
                        is PantallaMusica.Coleccion -> ColeccionMinima(motor, estado, arriba.ref)
                        is PantallaMusica.Artista -> ArtistaMinimo(motor, estado, arriba)
                        PantallaMusica.Cola -> ColaMinima(motor)
                        null -> when (estado.pestana) {
                            PestanaMusica.Inicio -> InicioMusicaMinimo(motor, estado)
                            PestanaMusica.Buscar -> BuscarMusicaMinimo(motor, estado)
                            PestanaMusica.Biblioteca -> BibliotecaMusicaMinima(motor, estado)
                            PestanaMusica.Descargas -> ColeccionMinima(motor, estado, RefColeccion.Descargas)
                            PestanaMusica.Descubrir -> DescubrirMinimo(motor, estado)
                            PestanaMusica.Letras -> LetrasMinimas(motor, estado)
                        }
                    }
                }
}

private fun manejarMusica(
    e: EventoEntrada,
    motor: MotorMusica,
    estado: EstadoMusica,
    mapa: MapaEnfoque,
    objetivos: Map<Any, ObjetivoMenu>,
    alSalir: () -> Unit,
    focoRaiz: FocusRequester?,
): Boolean {
    if (e.tipo != TipoEvento.Pulsar) return false
    // en la barra de abajo, X y Menú son para la canción que suena
    val objetivo = mapa.enfocado?.let { objetivos[it] }
        ?: (mapa.enfocado as? String)?.takeIf { it.startsWith("rep:") }?.let { motor.ahora.actual?.let { c -> ObjetivoMenu.Cancion(c) } }
    return when (e.boton) {
        Boton.B -> {
            if (mapa.enfocado == ClaveCampoMusica) { runCatching { focoRaiz?.requestFocus() }; mapa.enfocado = null; return true }
            if (!estado.volver()) alSalir()
            true
        }
        Boton.Y -> { if (estado.pestana == PestanaMusica.Letras && estado.arriba == null) estado.volver() else estado.irA(PestanaMusica.Letras); true }
        Boton.X -> {
            when (objetivo) {
                is ObjetivoMenu.Cancion -> if (objetivo.cancion.descarga == EstadoDescarga.Descargada) motor.quitarDescarga(objetivo.cancion) else motor.descargar(listOf(objetivo.cancion))
                is ObjetivoMenu.Lista -> motor.descargarColeccion(objetivo.tarjeta.ref)
                null -> return false
            }
            true
        }
        Boton.Menu -> {
            objetivo ?: return false
            estado.menu = MenuMusica(objetivo)
            true
        }
        Boton.LT -> { motor.anterior(); true }
        Boton.RT -> { motor.siguiente(); true }
        Boton.Vista -> { motor.alternarPausa(); true }
        else -> false
    }
}

// ───────────── Piezas comunes ─────────────

@Composable
private fun PestanasMusica(estado: EstadoMusica, alAbrirAjustes: () -> Unit) {
    FilaCss(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, bottom = 10.dp), separacion = 8.dp) {
        PestanaMusica.entries.forEach { p ->
            ChipJuegos(p.titulo, p == estado.pestana && estado.arriba == null, Modifier.accion("pestana:${p.name}", 999.dp) { estado.irA(p) })
        }
        ChipJuegos("Ajustes", false, Modifier.accion("pestana:ajustes", 999.dp) { alAbrirAjustes() })
        Box(Modifier.pesoCss(1f))
        ChipJuegos("Cola", estado.arriba == PantallaMusica.Cola, Modifier.accion("cola", 999.dp) { estado.abrir(PantallaMusica.Cola) })
    }
}

@Composable
internal fun BotonMusica(texto: String, clave: String, principal: Boolean = false, icono: ImageVector? = null, alElegir: () -> Unit) {
    val acento = LocalAioTema.current.acento
    com.aio.ui.Boton(Modifier.accion(clave, 12.dp, alElegir = alElegir), fondo = if (principal) acento else AioColores.Boton) {
        if (icono != null) AioIcono(icono, Color.White, 18.dp)
        Texto(texto, texto(14.sp, if (principal) FontWeight.Bold else FontWeight.Normal), sinCorte = true)
    }
}

/** Una tarjeta (lista, álbum, artista, mix): A la abre. */
@Composable
internal fun TarjetaMinima(t: TarjetaMusica, clave: String, estado: EstadoMusica) {
    val mapa = LocalMapaEnfoque.current
    LocalObjetivos.current?.put(clave, ObjetivoMenu.Lista(t))
    Portada(
        nombre = t.titulo, detalle = t.detalle.ifBlank { null }, color = colorMusica(t.ref.id, t.color),
        insignia = if (t.descargada) "↓" else null, colorInsignia = AioColores.Verde.copy(alpha = 0.85f),
        enfocada = mapa?.enfocado == clave,
        modifier = Modifier.accion(clave, if (t.redonda) 999.dp else 12.dp, anillo = false) { abrirTarjeta(t, estado) },
        ancho = 150.dp, alto = 150.dp, radio = if (t.redonda) 75.dp else 12.dp, imagen = t.portada,
    )
}

@Composable
internal fun FilaTarjetas(titulo: String, tarjetas: List<TarjetaMusica>, prefijo: String, estado: EstadoMusica) {
    if (tarjetas.isEmpty()) return
    ColumnaCss(Modifier.fillMaxWidth(), separacion = 8.dp) {
        Texto(titulo, titulo(20.sp, FontWeight.Medium), Modifier.padding(horizontal = 32.dp), sinCorte = true)
        FilaCss(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 10.dp), separacion = 14.dp) {
            tarjetas.forEachIndexed { i, t -> TarjetaMinima(t, "$prefijo:$i:${t.ref.id}", estado) }
        }
    }
}

/**
 * Un renglón de canción: número, título y artista, etiquetas (Letra, En mi PC, descarga) y duración. A la reproduce
 * con [alElegir]; X la descarga; Menú abre sus opciones.
 */
@Composable
internal fun FilaCancionMinima(
    c: CancionMusica,
    clave: String,
    numero: Int?,
    motor: MotorMusica,
    sonando: Boolean,
    enPlaylist: String? = null,
    conLetra: Boolean = c.letraGuardada,
    extra: String? = null,
    alElegir: () -> Unit,
) {
    val acento = LocalAioTema.current.acento
    LocalObjetivos.current?.put(clave, ObjetivoMenu.Cancion(c, enPlaylist))
    FilaCss(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).accion(clave, 8.dp, alElegir = alElegir)
            .padding(vertical = 7.dp, horizontal = 12.dp),
        separacion = 14.dp,
    ) {
        if (numero != null) CajaCss(Modifier.width(22.dp), alineacion = Alignment.CenterEnd) {
            Texto("$numero", texto(14.sp, color = AioColores.Apagado), sinCorte = true)
        }
        ColumnaCss(Modifier.pesoCss(1f)) {
            Texto(c.titulo, texto(15.sp, FontWeight.SemiBold, if (sonando) acento else AioColores.Texto), lineas = 1)
            Texto(listOfNotNull(c.artista, extra).joinToString(" · "), texto(12.sp, color = AioColores.Apagado), lineas = 1)
        }
        if (conLetra) Texto("Letra", texto(11.sp, FontWeight.Bold, AioColores.TextoSecundario), sinCorte = true)
        if (c.origen == OrigenCancion.MiPc) Texto("En mi PC", texto(11.sp, FontWeight.Bold, AioColores.TextoSecundario), sinCorte = true)
        when (c.descarga) {
            EstadoDescarga.Descargada -> AioIcono(AioIconos.Descargar, AioColores.Verde, 16.dp)
            EstadoDescarga.Bajando, EstadoDescarga.EnCola -> Texto("Bajando…", texto(11.sp, color = AioColores.Apagado), sinCorte = true)
            EstadoDescarga.Error -> Texto("Falló", texto(11.sp, color = AioColores.Rojo), sinCorte = true)
            EstadoDescarga.No -> Unit
        }
        if (motor.esMeGusta(c.id)) AioIcono(AioIconos.Corazon, AioColores.Verde, 16.dp)
        Texto(if (c.duracionSeg > 0) c.duracion else "", texto(12.sp, color = AioColores.Apagado), Modifier.width(44.dp), sinCorte = true)
    }
}

// ───────────── Pestañas ─────────────

@Composable
private fun InicioMusicaMinimo(motor: MotorMusica, estado: EstadoMusica) {
    val v = motor.vistaInicio()
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), separacion = 16.dp) {
        Texto(v.saludo, titulo(28.sp), Modifier.padding(horizontal = 32.dp, vertical = 4.dp), sinCorte = true)
        if (v.vacio) MensajeMusica("Aún no escuchas nada aquí. Busca una canción (pestaña Buscar) o agrega tus carpetas en Configuración › Música.")
        FilaTarjetas("Accesos", v.accesos, "acceso", estado)
        FilaTarjetas("Hecho para ti", v.hechoParaTi, "parati", estado)
        FilaTarjetas("Escuchado recientemente", v.recientes, "reciente", estado)
        FilaTarjetas("Tus artistas", v.tusArtistas, "artista", estado)
    }
}

@Composable
private fun DescubrirMinimo(motor: MotorMusica, estado: EstadoMusica) {
    val v = motor.vistaInicio()
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), separacion = 16.dp) {
        FilaTarjetas("Hecho para ti", v.hechoParaTi, "parati", estado)
        FilaTarjetas("Sigue escuchando", v.sigueEscuchando, "sigue", estado)
        FilaTarjetas("Tus artistas", v.tusArtistas, "artista", estado)
        if (v.hechoParaTi.isEmpty() && v.tusArtistas.isEmpty()) MensajeMusica("Escucha algo y aquí salen mixes de tus artistas.")
    }
}

@Composable
private fun BibliotecaMusicaMinima(motor: MotorMusica, estado: EstadoMusica) {
    val v = motor.vistaBiblioteca(estado.filtroBiblioteca)
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp), separacion = 12.dp) {
        FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, envolver = true) {
            Texto("Tu biblioteca", titulo(22.sp), sinCorte = true)
            FiltroBiblioteca.entries.forEach { f ->
                ChipJuegos(f.titulo, estado.filtroBiblioteca == f, Modifier.accion("filtroBib:${f.name}", 999.dp) {
                    estado.filtroBiblioteca = if (estado.filtroBiblioteca == f) null else f
                })
            }
            Box(Modifier.pesoCss(1f))
            BotonMusica("Crear o importar playlist", "crearPlaylist", icono = AioIconos.Mas) { estado.importar = "" }
        }
        val mapa = LocalMapaEnfoque.current
        v.tarjetas.forEachIndexed { i, t ->
            val clave = "bib:$i:${t.ref.id}"
            LocalObjetivos.current?.put(clave, ObjetivoMenu.Lista(t))
            FilaCss(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).accion(clave, 10.dp) { abrirTarjeta(t, estado) }.padding(8.dp),
                separacion = 14.dp,
            ) {
                Portada(t.titulo.take(1), null, colorMusica(t.ref.id, t.color), null, Color.Transparent, mapa?.enfocado == clave,
                    ancho = 56.dp, alto = 56.dp, radio = if (t.redonda) 28.dp else 8.dp, imagen = t.portada)
                ColumnaCss(Modifier.pesoCss(1f)) {
                    Texto(t.titulo, texto(15.sp, FontWeight.SemiBold), lineas = 1)
                    Texto(t.detalle, texto(12.sp, color = AioColores.Apagado), lineas = 1)
                }
                if (t.descargada) AioIcono(AioIconos.Descargar, AioColores.Verde, 16.dp)
            }
        }
        if (v.tarjetas.isEmpty()) MensajeMusica("No hay nada aquí todavía.")
    }
}

@Composable
private fun BuscarMusicaMinimo(motor: MotorMusica, estado: EstadoMusica) {
    // se busca al dejar de escribir
    var texto by remember { mutableStateOf(estado.busqueda) }
    LaunchedEffect(estado.busqueda) { kotlinx.coroutines.delay(400); texto = estado.busqueda }
    val v = motor.vistaBuscar(texto, estado.filtroBuscar)
    val pedir = remember { FocusRequester() }
    val sonando = idSonando(motor)
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp), separacion = 12.dp) {
        CajaCss(
            Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta)
                .accion(ClaveCampoMusica, 12.dp) { runCatching { pedir.requestFocus() } }.padding(horizontal = 14.dp),
            alineacion = Alignment.CenterStart,
        ) {
            CampoTexto(
                estado.busqueda, estado.busqueda.ifEmpty { "Busca canciones, artistas, álbumes o un pedazo de la letra" },
                texto(15.sp, color = if (estado.busqueda.isEmpty()) AioColores.Apagado else AioColores.Texto),
                alCambiar = { estado.busqueda = it }, modifier = Modifier.fillMaxWidth(), pedir = pedir,
            )
        }
        FilaCss(separacion = 8.dp, envolver = true) {
            FiltroBuscarMusica.entries.forEach { f -> ChipJuegos(f.titulo, f == estado.filtroBuscar, Modifier.accion("filtroBus:${f.name}", 999.dp) { estado.filtroBuscar = f }) }
            if (estado.busqueda.isBlank()) v.recientes.forEach { r -> ChipJuegos(r, false, Modifier.accion("reciente:$r", 999.dp) { estado.busqueda = r }) }
        }
        if (texto.isBlank()) { MensajeMusica("Escribe lo que buscas (también sirve un pedazo de la letra)."); return@ColumnaCss }
        v.principal?.let { p ->
            Texto("Resultado principal" + if (v.principalPorLetra) " · coincide con la letra" else "", texto(13.sp, FontWeight.Bold, AioColores.TextoSecundario))
            FilaCancionMinima(p, "principal:${p.id}", null, motor, p.id == sonando, conLetra = p.id in v.conLetra) {
                motor.guardarBusqueda(texto); motor.reproducir(listOf(p) + v.canciones.filter { it.id != p.id })
            }
        }
        if (v.canciones.isNotEmpty()) Texto("Canciones", titulo(18.sp, FontWeight.Medium))
        v.canciones.forEachIndexed { i, c ->
            FilaCancionMinima(c, "res:$i:${c.id}", null, motor, c.id == sonando, conLetra = c.id in v.conLetra) {
                motor.guardarBusqueda(texto); motor.reproducir(v.canciones, i)
            }
        }
        if (v.porLetra.isNotEmpty()) Texto("Encontrado en la letra", titulo(18.sp, FontWeight.Medium))
        v.porLetra.forEachIndexed { i, l ->
            FilaCancionMinima(l.cancion, "letra:$i:${l.cancion.id}", null, motor, l.cancion.id == sonando, conLetra = true, extra = l.fragmento) {
                motor.guardarBusqueda(texto); motor.reproducir(v.porLetra.map { it.cancion }, i)
            }
        }
        FilaTarjetas("Álbumes", v.albumes, "alb", estado)
        FilaTarjetas("Artistas", v.artistas, "art", estado)
        if (v.playlists.isNotEmpty()) {
            Texto("Playlists en internet · busca por nombre, no hace falta el enlace", titulo(18.sp, FontWeight.Medium))
            v.playlists.forEachIndexed { i, p ->
                FilaCss(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).accion("pl:$i", 8.dp) {
                        if (p.ref != null) estado.abrirColeccion(p.ref) else { estado.importar = p.enlace; motor.importar(p.enlace) }
                    }.padding(vertical = 7.dp, horizontal = 12.dp),
                    separacion = 12.dp,
                ) {
                    ColumnaCss(Modifier.pesoCss(1f)) {
                        Texto(p.titulo, texto(15.sp, FontWeight.SemiBold), lineas = 1)
                        Texto(listOfNotNull(p.servicio, p.canciones?.let { "$it canciones" }, if (p.coincideNombre) "Coincide con tu nombre" else null).joinToString(" · "),
                            texto(12.sp, color = AioColores.Apagado), lineas = 1)
                    }
                    Texto(if (p.ref != null) "Abrir" else "Importar", texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario), sinCorte = true)
                }
            }
        }
        when {
            v.carga == CargaMusica.Cargando -> MensajeMusica("Buscando «$texto»…")
            v.carga == CargaMusica.Error -> MensajeMusica(v.mensaje ?: "No se pudo buscar.")
            v.principal == null && v.canciones.isEmpty() && v.porLetra.isEmpty() && v.albumes.isEmpty() && v.artistas.isEmpty() -> MensajeMusica("No se encontró «$texto».")
        }
    }
}

/** Un álbum, una playlist, Me gusta, Descargas, En mi PC o «Buscar ›». */
@Composable
private fun ColeccionMinima(motor: MotorMusica, estado: EstadoMusica, ref: RefColeccion) {
    val v = motor.vistaColeccion(ref)
    val sonando = idSonando(motor)
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp), separacion = 10.dp) {
        FilaCss(separacion = 18.dp) {
            Portada(v.titulo.take(1), null, colorMusica(ref.id, v.color), null, Color.Transparent, false, ancho = 120.dp, alto = 120.dp, imagen = v.portada)
            ColumnaCss(separacion = 4.dp) {
                Texto(v.tipo, texto(12.sp, FontWeight.SemiBold), sinCorte = true)
                Texto(v.titulo, titulo(34.sp), lineas = 1)
                Texto(v.detalle, texto(12.sp, color = AioColores.TextoSecundario), lineas = 2)
            }
        }
        FilaCss(separacion = 10.dp, envolver = true) {
            BotonMusica("Reproducir", "col:reproducir", principal = true, icono = AioIconos.Reproducir) { motor.reproducir(v.canciones, 0, false, ref) }
            BotonMusica("Aleatorio", "col:aleatorio", icono = AioIconos.Aleatorio) { motor.reproducir(v.canciones, v.canciones.indices.randomOrNull() ?: 0, true, ref) }
            if (ref.tipo != TipoColeccion.EnMiPc) BotonMusica(
                when { v.descargada -> "Descargado"; v.bajando > 0 -> "Bajando ${v.bajando}…"; else -> "Descargar" }, "col:descargar", icono = AioIconos.Descargar,
            ) { motor.descargarColeccion(ref) }
            if (ref.tipo in setOf(TipoColeccion.Album, TipoColeccion.PlaylistInternet)) BotonMusica(if (v.guardada) "Guardado" else "Guardar", "col:guardar", icono = AioIconos.Corazon) { motor.alternarGuardado(ref) }
            if (v.editable) BotonMusica("Borrar playlist", "col:borrar", icono = AioIconos.Basura) { motor.borrarPlaylist(ref.id); estado.volver() }
            v.artistas.firstOrNull()?.let { a -> if (a.id != null) BotonMusica(a.nombre, "col:artista", icono = AioIconos.Usuario) { estado.abrirArtista(a.id, a.nombre) } }
        }
        if (v.canciones.isNotEmpty()) Texto("Con letras y portada para escuchar sin conexión", texto(12.sp, color = AioColores.Apagado))
        v.canciones.forEachIndexed { i, c ->
            FilaCancionMinima(c, "c:${ref.id}:$i", i + 1, motor, c.id == sonando, enPlaylist = if (v.editable) ref.id else null) {
                motor.reproducir(v.canciones, i, false, ref)
            }
        }
        when {
            v.carga == CargaMusica.Cargando -> MensajeMusica("Cargando «${v.titulo}»…")
            v.carga == CargaMusica.Error -> MensajeMusica(v.mensaje ?: "No se pudo cargar.")
            v.canciones.isEmpty() -> MensajeMusica(v.mensaje ?: "No hay canciones.")
        }
    }
}

@Composable
private fun ArtistaMinimo(motor: MotorMusica, estado: EstadoMusica, p: PantallaMusica.Artista) {
    val v = motor.vistaArtista(p.id, p.nombre)
    val sonando = idSonando(motor)
    val ref = RefColeccion(TipoColeccion.Artista, p.id, v.nombre)
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), separacion = 12.dp) {
        FilaCss(Modifier.padding(horizontal = 32.dp), separacion = 18.dp) {
            Portada(v.nombre.take(1), null, colorMusica(p.id), null, Color.Transparent, false, ancho = 120.dp, alto = 120.dp, radio = 60.dp, imagen = v.portada)
            ColumnaCss(separacion = 6.dp) {
                Texto("Artista", texto(12.sp, FontWeight.SemiBold), sinCorte = true)
                Texto(v.nombre, titulo(34.sp), lineas = 1)
                FilaCss(separacion = 10.dp) {
                    BotonMusica("Reproducir", "art:reproducir", principal = true, icono = AioIconos.Reproducir) { motor.reproducir(v.populares, 0, false, ref) }
                    BotonMusica(if (v.guardado) "Siguiendo" else "Seguir", "art:guardar", icono = AioIconos.Corazon) { motor.alternarGuardado(ref) }
                }
            }
        }
        ColumnaCss(Modifier.padding(horizontal = 32.dp)) {
            if (v.populares.isNotEmpty()) Texto("Populares", titulo(18.sp, FontWeight.Medium))
            v.populares.forEachIndexed { i, c -> FilaCancionMinima(c, "pop:$i", i + 1, motor, c.id == sonando) { motor.reproducir(v.populares, i, false, ref) } }
        }
        FilaTarjetas("Álbumes", v.albumes, "artalb", estado)
        FilaTarjetas("Sencillos", v.sencillos, "artsen", estado)
        if (v.carga == CargaMusica.Cargando) MensajeMusica("Cargando a ${v.nombre.ifBlank { "este artista" }}…")
        if (v.carga == CargaMusica.Error) MensajeMusica(v.mensaje ?: "No se pudo cargar el artista.")
    }
}

@Composable
private fun ColaMinima(motor: MotorMusica) {
    val r by remember(motor) { androidx.compose.runtime.derivedStateOf(androidx.compose.runtime.structuralEqualityPolicy()) { motor.ahora.let { it.copy(posicionMs = 0, lineaLetra = null, estado = EstadoSonido.Detenido) } } }
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp), separacion = 6.dp) {
        FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp) {
            Texto("Cola", titulo(22.sp), sinCorte = true)
            Box(Modifier.pesoCss(1f))
            BotonMusica("Quitar lo que sigue", "cola:limpiar", icono = AioIconos.Basura) { motor.limpiarCola() }
        }
        r.cola.forEachIndexed { i, c ->
            FilaCancionMinima(c, "cola:$i:${c.id}", i + 1, motor, i == r.indice, extra = if (i == r.indice) "Sonando" else null) { motor.reproducirDeCola(i) }
        }
        if (r.cola.isEmpty()) MensajeMusica("La cola está vacía.")
    }
}

@Composable
private fun LetrasMinimas(motor: MotorMusica, estado: EstadoMusica) {
    val v = motor.vistaLetras()
    val ajustes = motor.vistaAjustes().ajustes
    val acento = LocalAioTema.current.acento
    ColumnaCss(Modifier.fillMaxSize().padding(horizontal = 32.dp), separacion = 10.dp) {
        FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, envolver = true) {
            v.cancion?.let { c -> Texto("${c.titulo} · ${c.artista}${c.album?.let { " · $it" } ?: ""}", texto(15.sp, FontWeight.Bold), lineas = 1) }
            v.letra?.let { l ->
                Texto(l.fuente.titulo + if (l.sincronizada) " · Sincronizada" else "", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
        }
        FilaCss(separacion = 8.dp, envolver = true) {
            Texto("Estilo de letras", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            EstiloLetras.entries.forEach { s ->
                ChipJuegos(s.titulo, ajustes.estiloLetras == s, Modifier.accion("estilo:${s.name}", 999.dp) { motor.cambiarAjustes { it.copy(estiloLetras = s) } })
            }
            ChipJuegos("−0.5 s", false, Modifier.accion("sinc:-", 999.dp) { motor.ajustarSincronia(-500) })
            Texto("%.1f s".format(java.util.Locale.US, (v.letra?.desfaseMs ?: 0) / 1000.0), texto(12.sp), sinCorte = true)
            ChipJuegos("+0.5 s", false, Modifier.accion("sinc:+", 999.dp) { motor.ajustarSincronia(500) })
            ChipJuegos("A−", false, Modifier.accion("tam:-", 999.dp) { motor.cambiarAjustes { it.copy(tamanoLetras = (it.tamanoLetras - 1).coerceAtLeast(-2)) } })
            ChipJuegos("A+", false, Modifier.accion("tam:+", 999.dp) { motor.cambiarAjustes { it.copy(tamanoLetras = (it.tamanoLetras + 1).coerceAtMost(4)) } })
            ChipJuegos("Traducción debajo", ajustes.traduccion, Modifier.accion("traduccion", 999.dp) { motor.cambiarAjustes { it.copy(traduccion = !it.traduccion) } })
            ChipJuegos("Buscar otra vez", false, Modifier.accion("letraOtraVez", 999.dp) { motor.buscarLetraOtraVez() })
        }
        Texto(ajustes.estiloLetras.descripcion, texto(12.sp, color = AioColores.TextoSecundario))
        val l = v.letra
        if (l == null) {
            MensajeMusica(when { v.cancion == null -> "No suena nada."; v.carga == CargaMusica.Cargando -> "Buscando la letra…"; else -> v.mensaje ?: "Sin letra." })
            return@ColumnaCss
        }
        val tam = (24 + ajustes.tamanoLetras * 3).sp
        val desde = if (ajustes.estiloLetras == EstiloLetras.Minimal || ajustes.estiloLetras == EstiloLetras.Karaoke) (v.lineaActual - 1).coerceAtLeast(0) else 0
        val lineas = if (ajustes.estiloLetras == EstiloLetras.Minimal) l.lineas.drop(desde).take(5) else l.lineas.drop(desde)
        ColumnaCss(Modifier.fillMaxWidth().pesoCss(1f).verticalScroll(rememberScrollState()), separacion = 10.dp) {
            lineas.forEachIndexed { n, ln ->
                val i = n + desde
                val actual = i == v.lineaActual
                val color = when {
                    actual -> if (ajustes.estiloLetras == EstiloLetras.Brillo) Color.White else acento
                    !l.sincronizada -> AioColores.Texto
                    i < v.lineaActual -> AioColores.Texto.copy(alpha = 0.55f)
                    else -> AioColores.Texto.copy(alpha = 0.35f)
                }
                Texto(ln.texto.ifBlank { "♪" }, titulo(if (actual) tam * 1.1f else tam, FontWeight.ExtraBold, color = color))
                ln.traduccion?.let { Texto(it, texto(14.sp, color = AioColores.TextoSecundario)) }
            }
        }
    }
}

// ───────────── Barra de abajo ─────────────

@Composable
private fun BarraReproduccionMinima(motor: MotorMusica, estado: EstadoMusica) {
    val r = motor.vistaReproduccion()
    val acento = LocalAioTema.current.acento
    val c = r.actual
    FilaCss(Modifier.fillMaxWidth().height(84.dp).background(Color.Black).padding(horizontal = 18.dp, vertical = 10.dp), separacion = 18.dp) {
        FilaCss(Modifier.width(320.dp), separacion = 12.dp) {
            Portada("", null, colorMusica(c?.id ?: "", c?.color), null, Color.Transparent, false, ancho = 56.dp, alto = 56.dp, radio = 4.dp, imagen = c?.portada)
            ColumnaCss(Modifier.pesoCss(1f)) {
                Texto(c?.titulo ?: "Nada sonando", texto(14.sp, FontWeight.SemiBold), lineas = 1)
                Texto(c?.artista ?: "", texto(12.sp, color = AioColores.Apagado), lineas = 1)
            }
            if (c != null) BotonIconoMusica(AioIconos.Corazon, "rep:megusta", if (motor.esMeGusta(c.id)) AioColores.Verde else AioColores.TextoSecundario) { motor.alternarMeGusta(c) }
        }
        ColumnaCss(Modifier.pesoCss(1f), separacion = 4.dp) {
            FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp, justificar = Justificar.Centro) {
                BotonIconoMusica(AioIconos.Aleatorio, "rep:aleatorio", if (r.aleatorio) acento else AioColores.TextoSecundario) { motor.alternarAleatorio() }
                BotonIconoMusica(AioIconos.Anterior, "rep:anterior") { motor.anterior() }
                BotonIconoMusica(if (r.sonando) AioIconos.Pausa else AioIconos.Reproducir, "rep:pausa", Color.White) { motor.alternarPausa() }
                BotonIconoMusica(AioIconos.Siguiente, "rep:siguiente") { motor.siguiente() }
                BotonIconoMusica(AioIconos.Repetir, "rep:repetir", if (r.repetir != Repetir.No) acento else AioColores.TextoSecundario) { motor.cambiarRepetir() }
                if (r.repetir == Repetir.Una) Texto("1", texto(11.sp, FontWeight.Bold, acento), sinCorte = true)
            }
            FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp) {
                Texto(formatoTiempo(r.posicionMs), texto(11.sp, color = AioColores.Apagado), sinCorte = true)
                BarraProgreso(r.progreso, Modifier.pesoCss(1f), color = Color.White)
                Texto(formatoTiempo(r.duracionMs), texto(11.sp, color = AioColores.Apagado), sinCorte = true)
            }
            (r.error ?: r.lineaLetra)?.let { Texto(it, texto(11.sp, color = if (r.error != null) AioColores.Rojo else AioColores.TextoSecundario), lineas = 1) }
        }
        FilaCss(Modifier.width(320.dp), separacion = 2.dp, justificar = Justificar.Fin) {
            BotonIconoMusica(AioIconos.Microfono, "rep:letras", if (estado.pestana == PestanaMusica.Letras) acento else AioColores.TextoSecundario) { estado.irA(PestanaMusica.Letras) }
            BotonIconoMusica(AioIconos.Lista, "rep:cola") { estado.abrir(PantallaMusica.Cola) }
            BotonIconoMusica(if (r.silencio) AioIconos.VolumenBajo else AioIconos.Volumen, "rep:silencio") { motor.alternarSilencio() }
            BotonIconoMusica(AioIconos.Menos, "rep:bajar") { motor.cambiarVolumen(r.volumen - 10) }
            Texto("${r.volumen}", texto(12.sp, color = AioColores.TextoSecundario), Modifier.width(28.dp), sinCorte = true)
            BotonIconoMusica(AioIconos.Mas, "rep:subir") { motor.cambiarVolumen(r.volumen + 10) }
        }
    }
}

@Composable
internal fun BotonIconoMusica(icono: ImageVector, clave: String, color: Color = AioColores.TextoSecundario, alElegir: () -> Unit) {
    com.aio.ui.BotonIcono(icono, Modifier.accion(clave, 12.dp, alElegir = alElegir), color = color, tamanoIcono = 18.dp)
}

// ───────────── Ventanas ─────────────

private fun copiar(s: String) = runCatching {
    java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(s), null)
}.isSuccess

/** Lo que hace cada opción del menú. */
internal fun ejecutarOpcion(op: OpcionMenuMusica, o: ObjetivoMenu, motor: MotorMusica, estado: EstadoMusica) {
    val c = (o as? ObjetivoMenu.Cancion)?.cancion
    val t = (o as? ObjetivoMenu.Lista)?.tarjeta
    estado.menu = null
    when (op) {
        OpcionMenuMusica.Reproducir -> if (c != null) motor.reproducir(listOf(c)) else t?.let { motor.reproducirColeccion(it.ref) }
        OpcionMenuMusica.ReproducirDespues -> if (c != null) motor.agregarACola(listOf(c), siguiente = true) else t?.let { estado.aviso = "Se agrega «${it.titulo}» a la cola."; motor.reproducirColeccionDespues(it.ref) }
        OpcionMenuMusica.AgregarACola -> c?.let { motor.agregarACola(listOf(it)); estado.aviso = "Se agregó a la cola." }
        OpcionMenuMusica.AgregarAPlaylist -> c?.let { estado.elegirPlaylist = ElegirPlaylist(listOf(it)) }
        OpcionMenuMusica.AgregarAOtraPlaylist -> t?.let { estado.elegirPlaylist = ElegirPlaylist(emptyList(), desde = it.ref) }
        OpcionMenuMusica.MeGusta, OpcionMenuMusica.QuitarMeGusta -> c?.let { motor.alternarMeGusta(it) }
        OpcionMenuMusica.Descargar -> c?.let { motor.descargar(listOf(it)) }
        OpcionMenuMusica.DescargarLista -> t?.let { motor.descargarColeccion(it.ref) }
        OpcionMenuMusica.QuitarDescarga -> c?.let { motor.quitarDescarga(it) }
        OpcionMenuMusica.IrAlArtista -> when {
            c != null -> c.artistas.firstOrNull()?.let { a -> if (a.id != null) estado.abrirArtista(a.id, a.nombre) else { estado.busqueda = a.nombre; estado.irA(PestanaMusica.Buscar) } }
            t?.ref?.tipo == TipoColeccion.Artista -> estado.abrirArtista(t.ref.id, t.titulo)
            t != null -> { estado.busqueda = t.detalle.substringAfter("·", t.titulo).trim(); estado.irA(PestanaMusica.Buscar) }
        }
        OpcionMenuMusica.IrAlAlbum -> c?.albumId?.let { estado.abrirColeccion(RefColeccion(TipoColeccion.Album, it, c.album ?: "Álbum")) }
        OpcionMenuMusica.Buscar -> if (c != null) estado.menu = MenuMusica(o, submenu = true) else t?.let { estado.busqueda = it.titulo; estado.irA(PestanaMusica.Buscar) }
        OpcionMenuMusica.VerLetras -> { t?.let { motor.reproducirColeccion(it.ref) }; estado.irA(PestanaMusica.Letras) }
        OpcionMenuMusica.CompartirEnlace -> c?.let { motor.enlace(it) }?.let { estado.aviso = if (copiar(it)) "Enlace copiado." else it }
        OpcionMenuMusica.QuitarDePlaylist -> (o as? ObjetivoMenu.Cancion)?.let { oc -> oc.enPlaylist?.let { motor.quitarDePlaylist(it, oc.cancion.id) } }
        OpcionMenuMusica.Renombrar -> t?.let { estado.nombrar = NombrarPlaylist(it.ref.id, it.titulo) }
        OpcionMenuMusica.BorrarPlaylist -> t?.let { motor.borrarPlaylist(it.ref.id) }
    }
}

/** El menú de clic derecho (Menú): ↑↓ eligen, A hace, → o A en «Buscar» abre el submenú, ← o B lo cierran. */
@Composable
private fun MenuMusicaMinimo(motor: MotorMusica, estado: EstadoMusica, m: MenuMusica) {
    val c = (m.objetivo as? ObjetivoMenu.Cancion)?.cancion
    val opciones = opcionesMenu(m.objetivo, c?.let { motor.esMeGusta(it.id) } ?: false)
    val sub = BusquedaRelacionada.entries
    fun elegir() {
        if (m.submenu) {
            c ?: return
            val ref = motor.relacionadas(c, sub[m.enfocadaSub.coerceIn(sub.indices)])
            estado.menu = null
            estado.abrirColeccion(ref)
        } else ejecutarOpcion(opciones[m.enfocada.coerceIn(opciones.indices)], m.objetivo, motor, estado)
    }
    ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada true
        val actual = estado.menu ?: return@ManejarEntrada true
        when (e.boton) {
            Boton.Arriba, Boton.Abajo -> {
                val d = if (e.boton == Boton.Arriba) -1 else 1
                estado.menu = if (actual.submenu) actual.copy(enfocadaSub = (actual.enfocadaSub + d).coerceIn(sub.indices))
                else actual.copy(enfocada = (actual.enfocada + d).coerceIn(opciones.indices))
            }
            Boton.Derecha -> if (!actual.submenu && opciones.getOrNull(actual.enfocada) == OpcionMenuMusica.Buscar && c != null) estado.menu = actual.copy(submenu = true)
            Boton.Izquierda -> if (actual.submenu) estado.menu = actual.copy(submenu = false)
            Boton.A -> if (e.tipo == TipoEvento.Pulsar) elegir()
            Boton.B, Boton.Menu -> if (e.tipo == TipoEvento.Pulsar) estado.volver()
            else -> Unit
        }
        true
    }
    CajaCss(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), alineacion = Alignment.Center) {
        FilaCss(separacion = 8.dp) {
            ColumnaCss(Modifier.width(280.dp).clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta).padding(6.dp)) {
                opciones.forEachIndexed { i, op ->
                    FilaMenu(op.titulo + if (op == OpcionMenuMusica.Buscar && c != null) "  ›" else "", !m.submenu && i == m.enfocada) {
                        estado.menu = m.copy(enfocada = i)
                        if (op == OpcionMenuMusica.Buscar && c != null) estado.menu = m.copy(enfocada = i, submenu = true) else ejecutarOpcion(op, m.objetivo, motor, estado)
                    }
                }
            }
            if (m.submenu) ColumnaCss(Modifier.width(250.dp).clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta).padding(6.dp)) {
                sub.forEachIndexed { i, b ->
                    FilaMenu(b.titulo, i == m.enfocadaSub) { estado.menu = m.copy(enfocadaSub = i); c?.let { estado.menu = null; estado.abrirColeccion(motor.relacionadas(it, b)) } }
                }
            }
        }
    }
}

@Composable
private fun FilaMenu(t: String, enfocada: Boolean, alElegir: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (enfocada) Color.White.copy(alpha = 0.14f) else Color.Transparent)
            .then(Modifier.accion("menu:$t", 8.dp, anillo = false, alElegir = alElegir)).padding(vertical = 9.dp, horizontal = 12.dp),
    ) { Texto(t, texto(14.sp, if (enfocada) FontWeight.Bold else FontWeight.Normal)) }
}

/** «Agregar a una playlist»: «Nueva playlist» o una de las tuyas (↑↓, A, B). */
@Composable
private fun ElegirPlaylistMinima(motor: MotorMusica, estado: EstadoMusica, e0: ElegirPlaylist) {
    val mias = remember(e0) { motor.misPlaylists() }.filter { it.ref.id != e0.desde?.id }
    val total = mias.size + 1
    fun hacer(i: Int) {
        val ep = estado.elegirPlaylist ?: return
        estado.elegirPlaylist = null
        motor.agregarAPlaylistDesde(ep, if (i == 0) null else mias[i - 1].ref.id)
        estado.aviso = if (i == 0) "Se creó una playlist nueva." else "Se agregó a «${mias[i - 1].titulo}»."
    }
    ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada true
        val a = estado.elegirPlaylist ?: return@ManejarEntrada true
        when (e.boton) {
            Boton.Arriba -> estado.elegirPlaylist = a.copy(enfocada = (a.enfocada - 1).coerceAtLeast(0))
            Boton.Abajo -> estado.elegirPlaylist = a.copy(enfocada = (a.enfocada + 1).coerceAtMost(total - 1))
            Boton.A -> if (e.tipo == TipoEvento.Pulsar) hacer(a.enfocada)
            Boton.B -> if (e.tipo == TipoEvento.Pulsar) estado.volver()
            else -> Unit
        }
        true
    }
    CajaCss(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), alineacion = Alignment.Center) {
        ColumnaCss(Modifier.width(380.dp).clip(RoundedCornerShape(14.dp)).background(AioColores.Tarjeta).padding(10.dp), separacion = 2.dp) {
            Texto("Agregar a una playlist", titulo(18.sp), Modifier.padding(8.dp))
            FilaMenu("+ Nueva playlist", e0.enfocada == 0) { hacer(0) }
            mias.forEachIndexed { i, p -> FilaMenu(p.titulo, e0.enfocada == i + 1) { hacer(i + 1) } }
        }
    }
}

/** «Importar playlist»: pega un enlace o elige un archivo; se ve el avance y lo que hay que revisar. */
@Composable
private fun ImportarMinimo(motor: MotorMusica, estado: EstadoMusica, enlace: String, focoRaiz: FocusRequester?) {
    val imp = motor.vistaImportacion()
    val mapa = remember { MapaEnfoque() }
    val pedir = remember { FocusRequester() }
    ManejarMapa(mapa) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarMapa true
        when (e.boton) {
            Boton.B -> {
                if (mapa.enfocado == ClaveCampoMusica) { runCatching { focoRaiz?.requestFocus() }; mapa.enfocado = null }
                else { motor.cerrarImportacion(); estado.importar = null }
            }
            else -> Unit
        }
        true
    }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        CajaCss(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)), alineacion = Alignment.Center) {
            ColumnaCss(Modifier.width(620.dp).clip(RoundedCornerShape(16.dp)).background(AioColores.Tarjeta).padding(20.dp), separacion = 12.dp) {
                FilaCss(Modifier.fillMaxWidth()) {
                    Texto("Importar playlist", titulo(22.sp), Modifier.pesoCss(1f))
                    BotonIconoMusica(AioIconos.Cerrar, "imp:cerrar") { motor.cerrarImportacion(); estado.importar = null }
                }
                Texto("Pega el enlace de una playlist pública o elige un archivo. AIO busca cada canción y arma tu playlist.", texto(13.sp, color = AioColores.TextoSecundario))
                CajaCss(
                    Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp)).background(AioColores.Fondo)
                        .accion(ClaveCampoMusica, 10.dp) { runCatching { pedir.requestFocus() } }.padding(horizontal = 12.dp),
                    alineacion = Alignment.CenterStart,
                ) {
                    CampoTexto(enlace, enlace.ifEmpty { "Pega un enlace…" }, texto(14.sp, color = if (enlace.isEmpty()) AioColores.Apagado else AioColores.Texto),
                        alCambiar = { estado.importar = it }, modifier = Modifier.fillMaxWidth(), pedir = pedir)
                }
                Texto(ServiciosImportar.joinToString("  "), texto(12.sp, color = AioColores.Apagado))
                FilaCss(separacion = 10.dp, envolver = true) {
                    BotonMusica("Pegar", "imp:pegar", icono = AioIconos.Portapapeles) {
                        runCatching { java.awt.Toolkit.getDefaultToolkit().systemClipboard.getData(java.awt.datatransfer.DataFlavor.stringFlavor) as String }
                            .getOrNull()?.let { estado.importar = it.trim() }
                    }
                    BotonMusica("Elegir archivo", "imp:archivo", icono = AioIconos.Archivo) {
                        elegirArchivo("Playlist (.m3u, .m3u8, .csv)")?.let { estado.importar = it; motor.importar(it) }
                    }
                    BotonMusica("Agregar carpeta de mi PC", "imp:carpeta", icono = AioIconos.Carpeta) { elegirCarpeta()?.let { motor.agregarCarpetaPc(it); estado.aviso = "Se agregó la carpeta." } }
                    Box(Modifier.pesoCss(1f))
                    BotonMusica("Importar", "imp:importar", principal = true) { if (enlace.isNotBlank()) motor.importar(enlace) }
                }
                if (imp != null) {
                    if (imp.error != null) Texto(imp.error, texto(13.sp, color = AioColores.Rojo))
                    else {
                        Texto("Importando «${imp.nombre}»", texto(14.sp, FontWeight.Bold))
                        Texto("${imp.encontradas} de ${imp.total} encontradas · ${imp.porRevisar.size} por revisar" + if (imp.terminada) "" else "…", texto(12.sp, color = AioColores.TextoSecundario))
                        BarraProgreso(if (imp.total > 0) imp.revisadas.toFloat() / imp.total else 0f, Modifier.fillMaxWidth(), color = LocalAioTema.current.acento)
                        imp.porRevisar.take(6).forEachIndexed { i, r ->
                            FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp) {
                                ColumnaCss(Modifier.pesoCss(1f)) {
                                    Texto(r.original, texto(13.sp, FontWeight.SemiBold), lineas = 1)
                                    Texto(r.propuesta?.let { "¿${it.titulo} · ${it.artista}?" } ?: "No se halló", texto(11.sp, color = AioColores.Apagado), lineas = 1)
                                }
                                if (r.propuesta != null) BotonMusica("Agregar", "rev:si:$i") { motor.resolverRevision(i) }
                                BotonMusica("Quitar", "rev:no:$i") { motor.resolverRevision(i, descartar = true) }
                            }
                        }
                        if (imp.terminada && imp.playlistId != null) BotonMusica("Abrir la playlist", "imp:abrir") {
                            val id = imp.playlistId
                            motor.cerrarImportacion(); estado.importar = null
                            estado.irA(PestanaMusica.Biblioteca)
                            estado.abrirColeccion(RefColeccion(TipoColeccion.Playlist, id, imp.nombre))
                        }
                    }
                }
            }
        }
    }
}

/** Ventana del sistema para elegir un archivo (null si se cancela o no hay pantalla). */
internal fun elegirArchivo(titulo: String): String? = runCatching {
    if (java.awt.GraphicsEnvironment.isHeadless()) return null
    val d = java.awt.FileDialog(null as java.awt.Frame?, titulo, java.awt.FileDialog.LOAD)
    d.isVisible = true
    d.file?.let { java.io.File(d.directory, it).absolutePath }
}.getOrNull()

/** Ventana del sistema para elegir una carpeta (null si se cancela o no hay pantalla). */
internal fun elegirCarpeta(): String? = runCatching {
    if (java.awt.GraphicsEnvironment.isHeadless()) return null
    val c = javax.swing.JFileChooser().apply { fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY; dialogTitle = "Elige una carpeta" }
    if (c.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) c.selectedFile.absolutePath else null
}.getOrNull()

// ───────────── Ayudas sobre el contrato ─────────────

/** «Reproducir después» de una lista entera. */
internal fun MotorMusica.reproducirColeccionDespues(ref: RefColeccion) = agregarColeccionACola(ref, siguiente = true)

/** Agrega las canciones elegidas (o las de la lista [ElegirPlaylist.desde]) a [playlistId] o a una nueva. */
internal fun MotorMusica.agregarAPlaylistDesde(e: ElegirPlaylist, playlistId: String?) {
    if (e.desde != null) { agregarColeccionAPlaylist(e.desde, playlistId); return }
    if (playlistId == null) crearPlaylist("Mi playlist ${misPlaylists().size + 1}", e.canciones) else agregarAPlaylist(playlistId, e.canciones)
}
