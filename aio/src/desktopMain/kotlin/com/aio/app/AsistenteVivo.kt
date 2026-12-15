package com.aio.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.aio.asistente.AccionesColor
import com.aio.asistente.AccionesControl
import com.aio.asistente.AccionesMusica
import com.aio.asistente.AccionesTiendas
import com.aio.asistente.DatosCarpetaPrincipal
import com.aio.asistente.DatosControl
import com.aio.asistente.DatosMusica
import com.aio.asistente.DatosTiendas
import com.aio.asistente.FilaResumen
import com.aio.asistente.ModoUso
import com.aio.asistente.NavegacionPaso
import com.aio.asistente.PortadaVistaPrevia
import com.aio.asistente.PrimerInicioBienvenida
import com.aio.asistente.PrimerInicioCarpetas
import com.aio.asistente.PrimerInicioColor
import com.aio.asistente.PrimerInicioControl
import com.aio.asistente.PrimerInicioListo
import com.aio.asistente.PrimerInicioMusica
import com.aio.asistente.PrimerInicioTiendas
import com.aio.asistente.nombreDeColor
import com.aio.configuracion.siguiente
import com.aio.datos.Respaldo
import com.aio.datos.Rutas
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.LocalDespachador
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.rememberMapaEnfoque
import com.aio.inicio.PrimerInicioInicio
import com.aio.juegos.HorasJugadas
import com.aio.juegos.ModoBigPicture
import com.aio.juegos.Transiciones
import com.aio.juegos.colorDe
import com.aio.juegos.motor.WinEnv
import com.aio.juegos.tiendaDe
import com.aio.juegos.tiendaVisible
import com.aio.musica.CalidadMusica
import com.aio.musica.MotorMusica
import com.aio.temas.PaginaTemas
import kotlinx.coroutines.launch
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/** La carpeta principal que propone el asistente: «Documentos\AIO». */
internal fun carpetaPrincipalPropuesta(): Path = WinEnv.documents.resolve("AIO")

/** «Libre: 412 GB de 931 GB» del disco donde está (o estaría) [ruta]. */
internal fun espacioLibre(ruta: Path): String {
    var r: Path? = ruta.toAbsolutePath()
    while (r != null && !Files.exists(r)) r = r.parent
    val almacen = runCatching { Files.getFileStore(r ?: return "") }.getOrNull() ?: return ""
    fun gb(b: Long) = "${Math.round(b / 1_073_741_824.0)} GB"
    return "Libre: ${gb(almacen.usableSpace)} de ${gb(almacen.totalSpace)}"
}

/**
 * Pone [principal] como la carpeta principal: crea dentro Juegos (donde AIO baja los juegos), Juegos\Videos de inicio,
 * Música y Respaldos, y manda las descargas de juegos a Juegos. La música se muda aparte (mover archivos tarda).
 * Los ajustes y la biblioteca se quedan en la carpeta de datos de AIO. Devuelve la carpeta de Música.
 */
internal fun aplicarCarpetaPrincipal(principal: Path, motores: MotoresJuegos, estado: EstadoAio): Path {
    val juegos = principal.resolve("Juegos")
    val musica = principal.resolve("Música")
    runCatching {
        Files.createDirectories(juegos.resolve("Videos de inicio"))
        Files.createDirectories(musica)
        Files.createDirectories(principal.resolve("Respaldos"))
    }
    motores.descargas.ajustes.folder = juegos.toString()
    estado.generales.carpetaPrincipal = principal.toString()
    estado.guardar()
    return musica
}

private fun modoDe(m: ModoBigPicture) = when (m) {
    ModoBigPicture.Siempre -> ModoUso.Control
    ModoBigPicture.Nunca -> ModoUso.TecladoMouse
    ModoBigPicture.Automatico -> ModoUso.Ambos
}

/**
 * El asistente de primer inicio (los 8 pasos de diseno/ilustraciones/PrimerInicio*.dc.html) con lo de verdad: cada
 * paso aplica lo que eliges al momento (carpeta, estilo del Inicio, color y tema, tiendas, música, control). Con B
 * se vuelve al paso de antes. «Entrar a AIO» deja guardado que ya se hizo; si se cierra AIO antes, vuelve a salir.
 * [alTerminar] se llama al entrar.
 */
@Composable
internal fun AsistenteVivo(
    estado: EstadoAio,
    motores: MotoresJuegos,
    musica: MotorMusica?,
    /** El mapa de enfoque y el paso con el que empieza: solo las pruebas los dan. */
    mapa: com.aio.entrada.MapaEnfoque = rememberMapaEnfoque(),
    pasoInicial: Int = 0,
    alCambiarPaso: (Int) -> Unit = {},
    alTerminar: () -> Unit,
) {
    val g = estado.generales
    val p = motores.preferencias
    val b = motores.biblioteca
    val alcance = rememberCoroutineScope()
    val despachador = LocalDespachador.current
    var paso by remember { mutableIntStateOf(pasoInicial) }
    androidx.compose.runtime.LaunchedEffect(paso) { alCambiarPaso(paso) }
    var verTemas by remember { mutableStateOf(false) }
    var modo by remember { mutableStateOf(modoDe(p.modoBigPicture)) }
    var avisoRespaldo by remember { mutableStateOf<String?>(null) }
    var carpeta by remember { mutableStateOf(g.carpetaPrincipal?.let { Paths.get(it) } ?: carpetaPrincipalPropuesta()) }
    var probado by remember { mutableStateOf(false) }
    val (capturando, capturarAtajo) = capturaDeAtajo(motores)

    fun siguiente() { paso = (paso + 1).let { if (it == 5 && musica == null) 6 else it }.coerceAtMost(7) }
    fun atras() { paso = (paso - 1).let { if (it == 5 && musica == null) 4 else it }.coerceAtLeast(0) }
    fun nav(omitible: Boolean = true, alSiguiente: () -> Unit = { siguiente() }) =
        NavegacionPaso(alAtras = { atras() }, alOmitir = if (omitible) ({ siguiente() }) else null, alSiguiente = alSiguiente)

    // el control probado en el paso 7: A con el control (no con el teclado)
    ManejarEntrada(activo = paso == 6) { e ->
        if (e.boton == Boton.A && e.tipo == TipoEvento.Pulsar && e.aparato == Aparato.Control) probado = true
        false
    }
    ManejarMapa(mapa) { e ->
        if (e.tipo != TipoEvento.Pulsar || e.boton != Boton.B) return@ManejarMapa false
        if (verTemas) verTemas = false else if (paso > 0) atras()
        true
    }

    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        if (verTemas) {
            PaginaTemas(
                estado.ajustesDe(estado.temaElegido), Modifier.fillMaxSize(),
                alElegir = { estado.elegirTema(it) },
                alCambiarAjustes = { estado.cambiarAjustesTema(estado.temaElegido, it) },
            )
            return@CompositionLocalProvider
        }
        key(paso) {
            when (paso) {
                0 -> PrimerInicioBienvenida(
                    modo, avisoRespaldo = avisoRespaldo,
                    alElegirModo = { m ->
                        modo = m
                        p.modoBigPicture = when (m) {
                            ModoUso.Control -> ModoBigPicture.Siempre
                            ModoUso.TecladoMouse, ModoUso.Tactil -> ModoBigPicture.Nunca
                            ModoUso.Ambos -> ModoBigPicture.Automatico
                        }
                    },
                    alTraerAjustes = {
                        val f = elegirArchivo("Respaldo de AIO", listOf("zip"))?.toFile()
                        if (f != null) avisoRespaldo = when {
                            !Respaldo.esRespaldo(f) -> "Ese archivo no es un respaldo de AIO."
                            !Respaldo.programarImportacion(Rutas.datos, f) -> "No se pudo preparar el respaldo."
                            else -> "Listo: tus ajustes se ponen la próxima vez que abras AIO."
                        }
                    },
                    nav = NavegacionPaso(alAtras = null, alOmitir = { siguiente() }, alSiguiente = { siguiente() }),
                )
                1 -> PrimerInicioCarpetas(
                    DatosCarpetaPrincipal(carpeta.toString(), espacioLibre(carpeta), carpeta.fileName?.toString() ?: carpeta.toString()),
                    alCambiar = { elegirCarpeta("Carpeta principal de AIO", carpeta.toString())?.let { carpeta = it } },
                    nav = nav(alSiguiente = {
                        val musicaNueva = aplicarCarpetaPrincipal(carpeta, motores, estado)
                        musica?.let { m -> alcance.launch { m.moverCarpeta(musicaNueva.toString()) } }
                        siguiente()
                    }),
                )
                2 -> PrimerInicioInicio(
                    elegido = if (estado.temaInicio == null) estado.estiloInicio else null, enfocado = null,
                    alElegir = { estado.elegirEstilo(it) },
                    alAtras = { atras() }, alOmitir = { siguiente() }, alSiguiente = { siguiente() },
                )
                3 -> PrimerInicioColor(
                    negroPuro = g.negroPuro, tema = estado.temaInicio,
                    sonidos = p.sonidosVolumen > 0, animaciones = p.transiciones == Transiciones.Completas, textoGrande = g.textoGrande,
                    portadas = remember(b.juegos) {
                        b.juegos.filter { !it.hidden }.take(3).map { PortadaVistaPrevia(it.title, tiendaDe(it.source), colorDe(it.id)) }
                    },
                    acciones = AccionesColor(
                        alElegirColor = { estado.acento = it; estado.guardar() },
                        alElegirColorPropio = {
                            val a = estado.acento
                            val elegido = runCatching {
                                javax.swing.JColorChooser.showDialog(null, "Color principal", java.awt.Color(a.toArgb()))
                            }.getOrNull()
                            if (elegido != null) { estado.acento = Color(elegido.red, elegido.green, elegido.blue); estado.guardar() }
                        },
                        alElegirFondo = { g.negroPuro = it; estado.guardar() },
                        alElegirTema = { estado.elegirTema(it) },
                        alVerTemas = { verTemas = true },
                        alCambiarSonidos = { p.sonidosVolumen = if (it) 45 else 0 },
                        alCambiarAnimaciones = { p.transiciones = if (it) Transiciones.Completas else Transiciones.Sencillas },
                        alCambiarTextoGrande = { g.textoGrande = it; estado.guardar() },
                    ),
                    nav = nav(),
                )
                4 -> {
                    val tiendas = remember(b.juegos, b.tiendasEncontradas) { infoTiendas(b) }
                    PrimerInicioTiendas(
                        DatosTiendas(
                            tiendas, p.tiendasApagadas, b.estadoBusqueda ?: if (b.buscando) "Buscando…" else null,
                            p.buscarAlIniciar, p.calificacionesComunidad, p.appsComoJuegos, p.horas.titulo,
                        ),
                        acciones = AccionesTiendas(
                            alCambiarTienda = { origen, encendida -> p.tiendasApagadas = if (encendida) p.tiendasApagadas - origen else p.tiendasApagadas + origen },
                            alCambiarBuscar = { p.buscarAlIniciar = it },
                            alCambiarCalificaciones = { p.calificacionesComunidad = it },
                            alCambiarApps = { p.appsComoJuegos = it },
                            alCambiarHoras = { p.horas = siguiente(p.horas, HorasJugadas.entries) },
                        ),
                        nav = nav(),
                    )
                }
                5 -> if (musica != null) {
                    val a = musica.ajustes
                    PrimerInicioMusica(
                        DatosMusica(a.calidad.titulo, a.calidad.detalle, a.carpetasPc.size, p.musicaFondo),
                        acciones = AccionesMusica(
                            alAgregarCarpeta = { elegirCarpeta("Agregar carpeta de música", null)?.let { musica.agregarCarpetaPc(it.toString()) } },
                            alCambiarCalidad = { musica.cambiarAjustes { x -> x.copy(calidad = CalidadMusica.entries[(x.calidad.ordinal + 1) % CalidadMusica.entries.size]) } },
                            alCambiarFondo = { p.musicaFondo = it },
                        ),
                        nav = nav(),
                    )
                }
                6 -> {
                    val controles = com.aio.entrada.LocalControlesAio.current
                    val aj = estado.controles
                    val activo = controles?.activo
                    val familia = controles?.familiaDeBotones() ?: com.aio.entrada.FamiliaControl.Xbox
                    PrimerInicioControl(
                        DatosControl(
                            conectado = despachador?.hayControl == true, probado = probado, modoBigPicture = p.modoBigPicture.titulo,
                            atajoLossless = textoAtajo(p.atajoLossless), capturandoAtajo = capturando,
                            nombre = activo?.nombre,
                            detalle = activo?.detalle?.takeIf { it.isNotEmpty() },
                            familia = familia,
                            presionados = controles?.presionadosDe(activo?.id).orEmpty(),
                            iconos = aj.estiloBotones.titulo,
                            tecladoSolo = aj.tecladoAbrirSolo,
                            vibracion = aj.vibracion.titulo,
                            vibra = activo?.vibra != false,
                            botonA = com.aio.ui.GlifosBotones.etiqueta("A", familia),
                            menuRapido = com.aio.ui.GlifosBotones.etiqueta("Vista + Menú", familia),
                        ),
                        acciones = AccionesControl(
                            alCambiarModo = { p.modoBigPicture = siguiente(p.modoBigPicture, ModoBigPicture.entries); modo = modoDe(p.modoBigPicture) },
                            alCambiarAtajo = capturarAtajo,
                            alCambiarIconos = { aj.estiloBotones = siguiente(aj.estiloBotones, com.aio.entrada.EstiloBotones.entries); estado.guardar() },
                            alCambiarTeclado = { aj.tecladoAbrirSolo = it; estado.guardar() },
                            alCambiarVibracion = {
                                aj.vibracion = if (it) com.aio.entrada.NivelVibracion.Suave else com.aio.entrada.NivelVibracion.Apagada
                                estado.guardar()
                                if (it) controles?.pulsoDeNavegar()
                            },
                        ),
                        nav = nav(),
                    )
                }
                else -> {
                    val visibles = b.juegos.filter { !it.hidden && p.tiendaVisible(it) }
                    val tiendasConJuegos = visibles.map { it.source }.distinct().size
                    val musicaAjustes = musica?.ajustes
                    PrimerInicioListo(
                        resumen = buildList {
                            add(FilaResumen("Carpeta principal", g.carpetaPrincipal ?: "Las carpetas de siempre de AIO"))
                            add(FilaResumen("Inicio", estado.temaInicio?.nombre ?: "${estado.estiloInicio.letra} · ${estado.estiloInicio.nombre}"))
                            add(FilaResumen("Color y tema", "${nombreDeColor(estado.acento)} · ${if (g.negroPuro) "Negro puro" else "Fondo oscuro"}"))
                            add(FilaResumen("Juegos encontrados", if (visibles.isEmpty()) "Ninguno todavía" else "${visibles.size} en $tiendasConJuegos ${if (tiendasConJuegos == 1) "tienda" else "tiendas"}"))
                            add(FilaResumen("Portadas animadas", if (p.portadasAnimadas) "Activadas" else "Apagadas"))
                            if (musicaAjustes != null) add(FilaResumen("Música", "YouTube Music · ${musicaAjustes.carpetasPc.size} ${if (musicaAjustes.carpetasPc.size == 1) "carpeta" else "carpetas"} de tu PC"))
                            add(FilaResumen("Control", if (despachador?.hayControl == true) (if (probado) "Conectado · probado" else "Conectado") else "Sin control · ${p.modoBigPicture.titulo}"))
                        },
                        trabajando = if (b.buscando) (b.estadoBusqueda ?: "Buscando tus juegos…") + " Puedes entrar: sigue en segundo plano." else null,
                        alAtras = { atras() },
                        alEntrar = { g.primerInicioHecho = true; estado.guardar(); alTerminar() },
                    )
                }
            }
        }
    }
}
