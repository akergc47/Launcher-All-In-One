package com.aio.cine

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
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
import com.aio.ui.Kbd
import com.aio.ui.LocalAioTema
import com.aio.ui.Portada
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlinx.coroutines.launch

/**
 * La densidad de la ventana (sin la escala de 1440 de AIO): la usa el motor para lo que dibuja Nuvio (el
 * reproductor y sus diálogos). La pone AppAio.
 */
val LocalDensidadVentana = staticCompositionLocalOf<Density?> { null }

/**
 * La sección Cine: la barra de arriba, las pestañas (LT/RT) y lo de la pestaña o, encima, la ficha, las fuentes o el
 * reproductor (B regresa). Las pantallas son mínimas pero funcionales: el diseño de cada una sigue su ilustración
 * (Cine*.dc.html) y lo pone quien las dibuje, sin cambiar el contrato ([MotorCine]).
 *
 * [alSalir]: B sin nada abierto (la app regresa al Inicio de AIO).
 */
@Composable
fun SeccionCine(motor: MotorCine, estado: EstadoCine, modifier: Modifier = Modifier, alSalir: () -> Unit = {}) {
    val arriba = estado.arriba
    if (arriba is PantallaCine.Reproductor) {
        ReproductorCine(motor, estado, arriba)
        return
    }
    // un mapa de enfoque por pantalla (al volver, cada una empieza sin nada marcado, como Juegos)
    val mapa = remember(arriba, estado.pestana) { MapaEnfoque() }
    val focoRaiz = com.aio.app.LocalFocoRaiz.current
    ManejarMapa(mapa) { e -> manejarCine(e, motor, estado, mapa, alSalir, focoRaiz) }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
      Box(modifier.fillMaxSize()) {
        ColumnaCss(Modifier.fillMaxSize().background(AioColores.Fondo).clipToBounds()) {
            BarraSuperior(activa = Seccion.Cine)
            PestanasCine(estado.pestana, motor.perfil(), alElegir = { estado.irA(it) })
            Box(Modifier.pesoCss(1f).fillMaxWidth()) {
                when (arriba) {
                    is PantallaCine.Ficha -> FichaCineMinima(motor, estado, arriba)
                    is PantallaCine.Fuentes -> motor.Fuentes(arriba.clave, estado.navegacion(arriba)) { v, a -> FuentesCineMinima(v, a, mapa) }
                    else -> when (estado.pestana) {
                        PestanaCine.Inicio -> InicioCineMinimo(motor, estado, mapa)
                        PestanaCine.Buscar -> BuscarCineMinimo(motor, estado, mapa)
                        PestanaCine.Biblioteca -> BibliotecaCineMinima(motor, estado, mapa)
                        PestanaCine.Colecciones -> ColeccionesCineMinima(motor)
                        PestanaCine.Descargas -> DescargasCineMinima(motor, estado)
                        PestanaCine.Complementos -> ComplementosCineMinimo(motor)
                    }
                }
            }
            FilaPistas(pistasDe(estado))
        }
        estado.aviso?.let { AvisoCine(it) { estado.aviso = null } }
      }
    }
}

/** Los botones de Cine (fuera del reproductor): LT/RT pestañas, B atrás, Y buscar, LB/RB temporada en la ficha. */
private fun manejarCine(
    e: EventoEntrada,
    motor: MotorCine,
    estado: EstadoCine,
    mapa: MapaEnfoque,
    alSalir: () -> Unit,
    focoRaiz: FocusRequester?,
): Boolean {
    if (e.tipo != TipoEvento.Pulsar) return false
    val arriba = estado.arriba
    return when (e.boton) {
        Boton.LT, Boton.RT -> {
            if (arriba == null) estado.moverPestana(if (e.boton == Boton.LT) -1 else 1)
            true
        }
        Boton.B -> {
            // primero sale de la caja de texto (Buscar, Complementos)
            if (mapa.enfocado == ClaveCampo) { runCatching { focoRaiz?.requestFocus() }; mapa.enfocado = null; return true }
            if (!estado.volver()) alSalir()
            true
        }
        Boton.Y -> {
            if (arriba == null && estado.pestana != PestanaCine.Buscar) { estado.pestana = PestanaCine.Buscar; true } else false
        }
        Boton.LB, Boton.RB -> {
            // en la ficha: temporada anterior o siguiente (no cambia de sección de AIO)
            val f = arriba as? PantallaCine.Ficha ?: return false
            val clave = "${f.tipo}:${f.id}"
            val actual = estado.temporadas[clave] ?: return true
            estado.temporadas[clave] = (actual + if (e.boton == Boton.LB) -1 else 1).coerceAtLeast(0)
            true
        }
        else -> false
    }
}

/** El campo de texto (Buscar, Complementos): B lo deja. */
internal const val ClaveCampo = "campoCine"

/** Las pestañas: LT, Inicio … Complementos, RT; a la derecha el perfil local («Perfil: Sala · sin cuenta»). */
@Composable
fun PestanasCine(activa: PestanaCine, perfil: String, modifier: Modifier = Modifier, alElegir: (PestanaCine) -> Unit = {}) {
    FilaCss(modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, bottom = 10.dp), separacion = 8.dp) {
        Kbd("LT")
        PestanaCine.entries.forEach { p ->
            ChipJuegos(p.titulo, p == activa, Modifier.accion("pestana:${p.name}", 999.dp) { alElegir(p) })
        }
        Kbd("RT")
        Box(Modifier.pesoCss(1f))
        FilaCss(
            Modifier.clip(RoundedCornerShape(999.dp)).background(AioColores.Tarjeta).padding(vertical = 6.dp, horizontal = 12.dp),
            separacion = 8.dp,
        ) {
            CajaCss(Modifier.size(22.dp).clip(CircleShape).background(AioColores.Rojo), alineacion = Alignment.Center) {
                Texto(perfil.take(1).uppercase(), texto(11.sp, FontWeight.Bold, Color.White), sinCorte = true)
            }
            Texto("Perfil: $perfil · sin cuenta", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
        }
    }
}

private fun pistasDe(estado: EstadoCine): List<Pista> = when (estado.arriba) {
    is PantallaCine.Ficha -> listOf(Pista("A", "Elegir"), Pista("LB / RB", "Temporada"), Pista("B", "Atrás"))
    is PantallaCine.Fuentes -> listOf(Pista("A", "Reproducir"), Pista("X", "Copiar enlace"), Pista("Y", "Reproductor externo"), Pista("LT / RT", "Filtrar"), Pista("B", "Atrás"))
    else -> listOf(Pista("A", "Abrir"), Pista("Y", "Buscar"), Pista("LT / RT", "Pestañas de Cine"), Pista("LB / RB", "Secciones de AIO"), Pista("B", "Atrás"))
}

// ───────────── Piezas comunes ─────────────

/** Una portada de título (póster 2:3 o apaisada) que abre su ficha. */
@Composable
internal fun PortadaTitulo(t: TituloCine, clave: String, mapa: MapaEnfoque?, ancho: Dp = 116.dp, alAbrir: () -> Unit) {
    val alto = if (t.apaisado) ancho * 9f / 16f else ancho * 3f / 2f
    Portada(
        nombre = t.nombre,
        detalle = t.anio,
        color = colorDe(t.id),
        insignia = t.calificacion?.let { "IMDb $it" },
        colorInsignia = Color.Black.copy(alpha = 0.72f),
        enfocada = mapa?.enfocado == clave,
        modifier = Modifier.accion(clave, 12.dp, anillo = false, alElegir = alAbrir),
        ancho = ancho,
        alto = alto,
        imagen = if (t.apaisado) t.fondo ?: t.poster else t.poster,
    )
}

/** Un color estable por título para cuando no hay imagen. */
internal fun colorDe(id: String): Color {
    val colores = listOf(0xFF7A2E2E, 0xFF2E4A7A, 0xFF3D2E7A, 0xFF2E6A4E, 0xFF7A5A2E, 0xFF4A4F5A, 0xFF2E5A7A, 0xFF5A2E6A)
    return Color(colores[(id.hashCode() and 0x7fffffff) % colores.size])
}

/** Una fila con título y sus portadas desplazables. */
@Composable
internal fun FilaTitulos(fila: FilaCine, mapa: MapaEnfoque?, alAbrir: (TituloCine) -> Unit) {
    ColumnaCss(Modifier.fillMaxWidth(), separacion = 10.dp) {
        FilaCss(Modifier.fillMaxWidth().padding(horizontal = 32.dp), justificar = Justificar.Entre) {
            FilaCss(separacion = 6.dp) {
                Texto(fila.titulo, titulo(20.sp, FontWeight.Medium), sinCorte = true)
                if (fila.complemento.isNotBlank()) Texto("de ${fila.complemento}", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            }
            Texto("${fila.total} títulos", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
        FilaCss(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 12.dp), separacion = 14.dp) {
            fila.titulos.forEach { t -> PortadaTitulo(t, "t:${fila.clave}:${t.clave}", mapa) { alAbrir(t) } }
        }
    }
}

@Composable
internal fun BotonCine(texto: String, clave: String, modifier: Modifier = Modifier, principal: Boolean = false, icono: androidx.compose.ui.graphics.vector.ImageVector? = null, alElegir: () -> Unit) {
    val acento = LocalAioTema.current.acento
    com.aio.ui.Boton(
        modifier.accion(clave, 12.dp, alElegir = alElegir),
        fondo = if (principal) acento else AioColores.Boton,
    ) {
        if (icono != null) AioIcono(icono, Color.White, 18.dp)
        Texto(texto, texto(14.sp, if (principal) FontWeight.Bold else FontWeight.Normal), sinCorte = true)
    }
}

/** Lo que se dice cuando aún no hay nada (sin simular contenido). */
@Composable
internal fun MensajeCine(texto: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        Texto(texto, texto(15.sp, color = AioColores.Apagado))
    }
}

@Composable
private fun AvisoCine(texto: String, alCerrar: () -> Unit) {
    LaunchedEffect(texto) { kotlinx.coroutines.delay(5000); alCerrar() }
    CajaCss(Modifier.fillMaxSize().padding(bottom = 58.dp), alineacion = Alignment.BottomCenter) {
        com.aio.ui.Vidrio(radio = 18.dp) {
            FilaCss(Modifier.padding(vertical = 12.dp, horizontal = 18.dp), separacion = 12.dp) {
                AioIcono(AioIconos.Info, AioColores.Naranja, 20.dp)
                Texto(texto, texto(14.sp, FontWeight.Bold))
            }
        }
    }
}

// ───────────── Pestañas ─────────────

@Composable
private fun InicioCineMinimo(motor: MotorCine, estado: EstadoCine, mapa: MapaEnfoque) {
    val v = motor.vistaInicio()
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), separacion = 18.dp) {
        if (v.ofrecerCinemeta) {
            ColumnaCss(Modifier.padding(horizontal = 32.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(AioColores.Tarjeta).padding(20.dp), separacion = 10.dp) {
                Texto("Aún no tienes complementos", titulo(22.sp))
                Texto("Cine muestra lo que traen tus complementos de Stremio. Cinemeta (oficial) da los catálogos de películas y series.", texto(14.sp, color = AioColores.TextoSecundario))
                FilaCss(separacion = 10.dp) {
                    BotonCine("Instalar Cinemeta", "cinemeta", principal = true) { motor.instalarCinemeta() }
                    BotonCine("Ir a Complementos", "irComplementos") { estado.pestana = PestanaCine.Complementos }
                }
            }
        }
        v.destacados.firstOrNull()?.let { d -> Destacado(d, motor, estado) }
        if (v.seguirViendo.isNotEmpty()) SeguirViendo(v.seguirViendo, mapa) { s ->
            motor.pedirFuentes(PedidoReproduccion(s.titulo, s.temporada?.let { t -> EpisodioCine(s.videoId, t, s.episodio ?: 0, s.tituloEpisodio ?: "") }, s.posicionMs))
                .let { estado.abrir(PantallaCine.Fuentes(it)) }
        }
        v.filas.forEach { f -> FilaTitulos(f, mapa) { estado.abrirFicha(it) } }
        if (v.filas.isEmpty() && v.destacados.isEmpty() && !v.ofrecerCinemeta) {
            MensajeCine(if (v.carga == EstadoCarga.Cargando) "Cargando los catálogos de tus complementos…" else v.mensaje ?: "Tus complementos no tienen catálogos para el Inicio.")
        }
    }
}

@Composable
private fun Destacado(d: TituloCine, motor: MotorCine, estado: EstadoCine) {
    ColumnaCss(Modifier.padding(horizontal = 32.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colorDe(d.id)).padding(28.dp), separacion = 10.dp) {
        Texto("DESTACADO", texto(12.sp, FontWeight.Bold, AioColores.Naranja, espaciado = 0.6.sp))
        Texto(d.nombre, titulo(36.sp, FontWeight.Medium))
        Texto(listOfNotNull(d.anio, d.duracion, d.generos.firstOrNull(), d.calificacion?.let { "IMDb $it" }).joinToString(" · "), texto(13.sp))
        d.descripcion?.let { Texto(it, texto(13.sp, color = AioColores.TextoVidrio), Modifier.width(520.dp), lineas = 3) }
        FilaCss(separacion = 10.dp) {
            BotonCine("Reproducir", "dest:reproducir", principal = true, icono = AioIconos.Reproducir) {
                estado.abrir(PantallaCine.Fuentes(motor.pedirFuentes(PedidoReproduccion(d))))
            }
            BotonCine("Ver detalles", "dest:ficha") { estado.abrirFicha(d) }
            BotonCine("Biblioteca", "dest:biblioteca", icono = AioIconos.Mas) { motor.alternarBiblioteca(d) }
        }
    }
}

@Composable
private fun SeguirViendo(lista: List<SeguirViendoCine>, mapa: MapaEnfoque, alElegir: (SeguirViendoCine) -> Unit) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(Modifier.fillMaxWidth(), separacion = 10.dp) {
        FilaCss(Modifier.fillMaxWidth().padding(horizontal = 32.dp), justificar = Justificar.Entre) {
            Texto("Seguir viendo", titulo(20.sp, FontWeight.Medium), sinCorte = true)
            Texto("${lista.size} títulos", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
        FilaCss(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 8.dp), separacion = 14.dp) {
            lista.forEach { s ->
                val clave = "seguir:${s.titulo.clave}:${s.videoId}"
                com.aio.ui.PortadaBase(
                    colorDe(s.titulo.id), mapa.enfocado == clave,
                    Modifier.accion(clave, 12.dp, anillo = false) { alElegir(s) },
                    ancho = 212.dp, alto = 120.dp, imagen = s.imagen,
                ) {
                    CajaCss(Modifier.fillMaxSize().padding(10.dp), alineacion = Alignment.BottomStart) {
                        ColumnaCss(separacion = 4.dp) {
                            Texto(s.titulo.nombre, texto(13.sp, FontWeight.Bold, Color.White))
                            Texto(s.detalle, texto(11.sp, color = Color.White))
                            BarraProgreso(s.progreso, color = acento)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BuscarCineMinimo(motor: MotorCine, estado: EstadoCine, mapa: MapaEnfoque) {
    var filtro by remember { mutableStateOf(FiltroBuscarCine.Todo) }
    // se busca al dejar de escribir
    var texto by remember { mutableStateOf(estado.busqueda) }
    LaunchedEffect(estado.busqueda) { kotlinx.coroutines.delay(350); texto = estado.busqueda }
    val v = motor.vistaBuscar(texto)
    val pedir = remember { FocusRequester() }
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), separacion = 16.dp) {
        FilaCss(Modifier.padding(horizontal = 32.dp).fillMaxWidth(), separacion = 10.dp) {
            CajaCss(
                Modifier.pesoCss(1f).height(46.dp).clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta)
                    .accion(ClaveCampo, 12.dp) { runCatching { pedir.requestFocus() } }.padding(horizontal = 14.dp),
                alineacion = Alignment.CenterStart,
            ) {
                CampoTexto(
                    estado.busqueda, estado.busqueda.ifEmpty { "Busca películas y series" },
                    texto(15.sp, color = if (estado.busqueda.isEmpty()) AioColores.Apagado else AioColores.Texto),
                    alCambiar = { estado.busqueda = it }, modifier = Modifier.fillMaxWidth(), pedir = pedir,
                )
            }
        }
        if (estado.busqueda.isBlank() && v.recientes.isNotEmpty()) {
            FilaCss(Modifier.padding(horizontal = 32.dp), separacion = 8.dp, envolver = true) {
                Texto("Búsquedas recientes", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                v.recientes.forEach { r -> ChipJuegos(r, false, Modifier.accion("reciente:$r", 999.dp) { estado.busqueda = r }) }
            }
        }
        FilaCss(Modifier.padding(horizontal = 32.dp), separacion = 8.dp) {
            FiltroBuscarCine.entries.forEach { f -> ChipJuegos(f.titulo, f == filtro, Modifier.accion("filtro:${f.name}", 999.dp) { filtro = f }) }
        }
        val filas = v.filas.filter { f ->
            when (filtro) {
                FiltroBuscarCine.Todo -> true
                FiltroBuscarCine.Peliculas -> f.titulos.any { !it.esSerie }
                FiltroBuscarCine.Series -> f.titulos.any { it.esSerie }
            }
        }
        filas.forEach { f -> FilaTitulos(f, mapa) { estado.abrirFicha(it) } }
        when {
            texto.isBlank() -> MensajeCine("Escribe lo que buscas (Y lleva a esta caja; también sirve un teclado físico).")
            v.carga == EstadoCarga.Cargando && filas.isEmpty() -> MensajeCine("Buscando «$texto»…")
            filas.isEmpty() -> MensajeCine(v.mensaje ?: "No se encontró «$texto».")
        }
    }
}

@Composable
private fun BibliotecaCineMinima(motor: MotorCine, estado: EstadoCine, mapa: MapaEnfoque) {
    val v = motor.vistaBiblioteca()
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), separacion = 16.dp) {
        FilaCss(Modifier.padding(horizontal = 32.dp), separacion = 8.dp) {
            OrigenBiblioteca.entries.forEach { o ->
                val t = if (o == OrigenBiblioteca.Trakt && !v.traktConectado) "${o.titulo} · opcional" else o.titulo
                ChipJuegos(t, v.origen == o, Modifier.accion("origen:${o.name}", 999.dp) { motor.cambiarOrigenBiblioteca(o) })
            }
        }
        Texto(
            "${v.total} títulos" + if (v.origen == OrigenBiblioteca.Local) " · guardados en este equipo, sin cuenta" else "",
            texto(12.sp, color = AioColores.Apagado), Modifier.padding(horizontal = 32.dp),
        )
        v.secciones.forEach { s -> FilaTitulos(s, mapa) { estado.abrirFicha(it) } }
        if (v.secciones.all { it.titulos.isEmpty() }) {
            MensajeCine(
                when {
                    v.carga == EstadoCarga.Cargando -> "Cargando tu biblioteca…"
                    v.origen == OrigenBiblioteca.Trakt && !v.traktConectado -> "Conecta Trakt en Configuración › Cine para ver sus listas."
                    else -> v.mensaje ?: "Tu biblioteca está vacía. Agrega títulos desde su ficha."
                },
            )
        }
    }
}

@Composable
private fun ColeccionesCineMinima(motor: MotorCine) {
    val v = motor.vistaColecciones()
    val portapapeles = androidx.compose.ui.platform.LocalClipboardManager.current
    var aviso by remember { mutableStateOf<String?>(null) }
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp), separacion = 14.dp) {
        FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp) {
            Texto("Tus colecciones", titulo(22.sp), sinCorte = true)
            Texto("${v.colecciones.size} · ${v.carpetas} carpetas", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            Box(Modifier.pesoCss(1f))
            BotonCine("Importar del portapapeles", "importar") {
                val json = portapapeles.getText()?.text.orEmpty()
                val r = motor.revisarColecciones(json)
                aviso = if (!r.valido) r.error ?: "El JSON no es válido." else motor.importarColecciones(json)
                    ?: "Se importaron ${r.colecciones} colección(es) y ${r.carpetas} carpeta(s)."
            }
            BotonCine("Copiar JSON", "copiar") {
                portapapeles.setText(androidx.compose.ui.text.AnnotatedString(motor.exportarColecciones()))
                aviso = "Se copió el JSON de tus colecciones."
            }
        }
        aviso?.let { Texto(it, texto(13.sp, color = AioColores.TextoSecundario)) }
        v.colecciones.forEach { c ->
            FilaCss(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AioColores.Tarjeta).padding(14.dp), separacion = 12.dp) {
                Texto(c.emoji ?: "🎬", texto(22.sp), sinCorte = true)
                ColumnaCss(Modifier.pesoCss(1f)) {
                    Texto(c.titulo, texto(15.sp, FontWeight.Bold))
                    Texto("${c.carpetas} carpeta${if (c.carpetas == 1) "" else "s"}" + if (c.forma.isNotBlank()) " · ${c.forma}" else "", texto(12.sp, color = AioColores.Apagado))
                }
                BotonCine("Quitar", "quitar:${c.id}") { motor.quitarColeccion(c.id) }
            }
        }
        if (v.colecciones.isEmpty()) MensajeCine("No tienes colecciones. Copia su JSON y elige «Importar del portapapeles».")
    }
}

@Composable
private fun DescargasCineMinima(motor: MotorCine, estado: EstadoCine) {
    val v = motor.vistaDescargas()
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp), separacion = 12.dp) {
        FilaCss(separacion = 10.dp) {
            Texto("Descargas", titulo(22.sp), sinCorte = true)
            Texto("${v.descargas.size} · ${v.activas} activa${if (v.activas == 1) "" else "s"}", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
        v.descargas.forEach { d ->
            ColumnaCss(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AioColores.Tarjeta).padding(14.dp), separacion = 8.dp) {
                FilaCss(Modifier.fillMaxWidth(), separacion = 12.dp) {
                    ColumnaCss(Modifier.pesoCss(1f)) {
                        Texto(d.titulo, texto(15.sp, FontWeight.Bold))
                        Texto(d.error ?: d.detalle, texto(12.sp, color = if (d.error != null) AioColores.Naranja else AioColores.Apagado))
                    }
                    when (d.estado) {
                        EstadoDescargaCine.Completa -> BotonCine("Ver", "ver:${d.id}", principal = true) {
                            motor.reproducirDescarga(d.id)?.let { estado.abrir(PantallaCine.Reproductor(it)) }
                        }
                        EstadoDescargaCine.Bajando -> BotonCine("Pausar", "pausar:${d.id}") { motor.pausarDescarga(d.id) }
                        else -> BotonCine("Reanudar", "reanudar:${d.id}") { motor.reanudarDescarga(d.id) }
                    }
                    BotonCine("Ficha", "ficha:${d.id}") { estado.abrir(PantallaCine.Ficha(d.tipo, d.idPadre)) }
                    BotonCine("Eliminar", "eliminar:${d.id}") { motor.eliminarDescarga(d.id) }
                }
                if (d.estado != EstadoDescargaCine.Completa) BarraProgreso(d.progreso)
            }
        }
        if (v.descargas.isEmpty()) MensajeCine("No hay descargas. En Fuentes, elige una y descárgala para verla sin internet.")
        v.carpeta?.let { Texto("Carpeta: $it", texto(12.sp, color = AioColores.Apagado)) }
    }
}

@Composable
private fun ComplementosCineMinimo(motor: MotorCine) {
    val v = motor.vistaComplementos()
    var url by remember { mutableStateOf("") }
    var mensaje by remember { mutableStateOf<String?>(null) }
    val alcance = rememberCoroutineScope()
    val pedir = remember { FocusRequester() }
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp), separacion = 12.dp) {
        FilaCss(separacion = 18.dp) {
            Contador(v.complementos.size, "Complementos")
            Contador(v.activos, "Activos")
            Contador(v.catalogos, "Catálogos")
            Contador(v.repositorios.size, "Repositorios de plugins")
            Contador(v.proveedores, "Proveedores")
        }
        FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp) {
            CajaCss(
                Modifier.pesoCss(1f).height(44.dp).clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta)
                    .accion(ClaveCampo, 12.dp) { runCatching { pedir.requestFocus() } }.padding(horizontal = 14.dp),
                alineacion = Alignment.CenterStart,
            ) {
                CampoTexto(url, url.ifEmpty { "https://…/manifest.json" }, texto(14.sp, color = if (url.isEmpty()) AioColores.Apagado else AioColores.Texto), { url = it }, Modifier.fillMaxWidth(), pedir)
            }
            BotonCine("Instalar complemento", "instalar", principal = true) {
                val u = url.trim()
                if (u.isNotEmpty()) alcance.launch {
                    mensaje = "Instalando…"
                    mensaje = motor.instalarComplemento(u) ?: "Se instaló el complemento.".also { url = "" }
                }
            }
        }
        mensaje?.let { Texto(it, texto(13.sp, color = AioColores.TextoSecundario)) }
        Texto("Complementos instalados · el orden define la prioridad", texto(13.sp, FontWeight.Bold, AioColores.TextoSecundario))
        v.complementos.forEachIndexed { i, c ->
            FilaCss(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AioColores.Tarjeta).padding(12.dp), separacion = 10.dp) {
                ColumnaCss(Modifier.pesoCss(1f)) {
                    Texto(c.nombre, texto(15.sp, FontWeight.Bold))
                    Texto(
                        listOfNotNull(c.version?.let { "Versión $it" }, if (c.activo) "Activo" else "Desactivado", c.catalogos.takeIf { it > 0 }?.let { "$it catálogos" })
                            .plus(c.recursos).joinToString(" · "),
                        texto(12.sp, color = AioColores.Apagado),
                    )
                    c.error?.let { Texto(it, texto(12.sp, color = AioColores.Naranja)) }
                }
                BotonCine(if (c.activo) "Desactivar" else "Activar", "activar:${c.url}") { motor.activarComplemento(c.url, !c.activo) }
                if (i > 0) BotonCine("Subir", "subir:${c.url}") { motor.moverComplemento(i, i - 1) }
                if (c.configurable) BotonCine("Configurar", "configurar:${c.url}") { motor.paginaConfiguracion(c.url) }
                BotonCine("Actualizar", "actualizar:${c.url}") { motor.actualizarComplemento(c.url) }
                BotonCine("Eliminar", "eliminar:${c.url}") { motor.quitarComplemento(c.url) }
            }
        }
        if (v.complementos.isEmpty()) MensajeCine("No tienes complementos. Pega arriba la dirección de un manifest.json.")
        Texto("Plugins", texto(13.sp, FontWeight.Bold, AioColores.TextoSecundario))
        FilaCss(separacion = 10.dp) {
            ChipJuegos(if (v.pluginsActivos) "Proveedores de plugins: sí" else "Proveedores de plugins: no", v.pluginsActivos, Modifier.accion("plugins", 999.dp) { motor.activarPlugins(!v.pluginsActivos) })
        }
        v.repositorios.forEach { r ->
            FilaCss(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AioColores.Tarjeta).padding(12.dp), separacion = 10.dp) {
                ColumnaCss(Modifier.pesoCss(1f)) {
                    Texto(r.nombre, texto(15.sp, FontWeight.Bold))
                    Texto(r.error ?: "${r.proveedores} proveedores", texto(12.sp, color = AioColores.Apagado))
                }
                BotonCine("Eliminar", "repo:${r.url}") { motor.quitarRepositorioPlugins(r.url) }
            }
        }
    }
}

@Composable
private fun Contador(n: Int, que: String) {
    FilaCss(separacion = 6.dp) {
        Texto("$n", titulo(20.sp), sinCorte = true)
        Texto(que, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
    }
}

// ───────────── Ficha, fuentes y reproductor ─────────────

@Composable
private fun FichaCineMinima(motor: MotorCine, estado: EstadoCine, p: PantallaCine.Ficha) {
    val v = motor.vistaFicha(p.tipo, p.id)
    val mapa = LocalMapaEnfoque.current
    val f = v.ficha
    if (f == null) {
        MensajeCine(if (v.carga == EstadoCarga.Cargando) "Cargando ${p.nombre ?: "la ficha"}…" else v.mensaje ?: "No se pudo cargar la ficha.")
        return
    }
    val t = f.titulo
    val clave = "${p.tipo}:${p.id}"
    // la temporada elegida (LB/RB); de entrada la de «Reanudar» o la primera
    val temporada = estado.temporadas[clave]?.let { i -> f.temporadas.getOrNull(i.coerceAtMost(f.temporadas.lastIndex)) }
        ?: f.reanudar?.temporada ?: f.temporadas.firstOrNull()
    LaunchedEffect(clave, f.temporadas) {
        if (estado.temporadas[clave] == null && f.temporadas.isNotEmpty()) estado.temporadas[clave] = f.temporadas.indexOf(temporada).coerceAtLeast(0)
    }
    fun reproducir(ep: EpisodioCine?, reanudarMs: Long? = null) {
        estado.abrir(PantallaCine.Fuentes(motor.pedirFuentes(PedidoReproduccion(t, ep, reanudarMs))))
    }
    ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp), separacion = 14.dp) {
        Texto(t.nombre, titulo(34.sp, FontWeight.Medium))
        if (f.linea.isNotBlank()) Texto(f.linea, texto(13.sp, color = AioColores.TextoSecundario))
        if (f.calificaciones.isNotEmpty()) Texto(f.calificaciones.joinToString("   ") { (a, b) -> "$a $b" }, texto(13.sp, FontWeight.Bold))
        t.descripcion?.let { Texto(it, texto(14.sp, color = AioColores.TextoVidrio), Modifier.width(760.dp)) }
        FilaCss(separacion = 10.dp, envolver = true) {
            val r = f.reanudar
            if (r != null) BotonCine("Reanudar · ${r.detalle}", "reanudar", principal = true, icono = AioIconos.Reproducir) {
                reproducir(f.episodios.firstOrNull { it.videoId == r.videoId } ?: r.temporada?.let { EpisodioCine(r.videoId, it, r.episodio ?: 0, r.tituloEpisodio ?: "") }, r.posicionMs)
            } else if (!t.esSerie || f.episodios.isEmpty()) BotonCine("Reproducir", "reproducir", principal = true, icono = AioIconos.Reproducir) { reproducir(null) }
            BotonCine(if (f.enBiblioteca) "En tu biblioteca" else "Biblioteca", "biblioteca", icono = if (f.enBiblioteca) AioIconos.Palomita else AioIconos.Mas) { motor.alternarBiblioteca(t) }
            if (!t.esSerie) BotonCine(if (f.visto) "Visto" else "Marcar visto", "visto", icono = AioIconos.Ojo) { motor.alternarVisto(t) }
            BotonCine("Elegir fuente", "elegirFuente", icono = AioIconos.Enlace) {
                estado.abrir(PantallaCine.Fuentes(motor.pedirFuentes(PedidoReproduccion(t, elegirFuente = true))))
            }
        }
        if (f.temporadas.isNotEmpty()) {
            FilaCss(separacion = 8.dp, envolver = true) {
                Kbd("LB")
                f.temporadas.forEachIndexed { i, s ->
                    ChipJuegos(if (s == 0) "Especiales" else "Temporada $s", s == temporada, Modifier.accion("temporada:$s", 999.dp) { estado.temporadas[clave] = i })
                }
                Kbd("RB")
            }
            f.episodios.filter { it.temporada == temporada }.forEach { ep ->
                val k = "ep:${ep.videoId}"
                FilaCss(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta).accion(k, 12.dp) { reproducir(ep) }.padding(12.dp),
                    separacion = 12.dp,
                ) {
                    Texto("${ep.episodio}. ${ep.titulo}", texto(14.sp, FontWeight.Bold), Modifier.pesoCss(1f))
                    ep.duracion?.let { Texto(duracionTexto(it), texto(12.sp, color = AioColores.Apagado), sinCorte = true) }
                    if (ep.visto) AioIcono(AioIconos.Palomita, AioColores.Verde, 18.dp)
                    ep.progreso?.let { pr -> Box(Modifier.width(80.dp)) { BarraProgreso(pr) } }
                }
            }
        }
        if (f.reparto.isNotEmpty()) {
            Texto("Reparto", titulo(20.sp, FontWeight.Medium))
            FilaCss(Modifier.horizontalScroll(rememberScrollState()), separacion = 16.dp) {
                f.reparto.forEach { pr ->
                    ColumnaCss(Modifier.width(96.dp), alinear = com.aio.ui.AlinearCss.Centro, separacion = 4.dp) {
                        Box(Modifier.size(64.dp).clip(CircleShape).background(AioColores.Circulo)) {
                            pr.foto?.let { com.aio.ui.ImagenPortada(it, Modifier.fillMaxSize()) }
                        }
                        Texto(pr.nombre, texto(12.sp, FontWeight.Bold))
                        pr.papel?.let { Texto(it, texto(11.sp, color = AioColores.Apagado)) }
                    }
                }
            }
        }
        if (f.masComoEsto.isNotEmpty()) {
            FilaTitulos(FilaCine("mas:${t.clave}", "Más como esto", titulos = f.masComoEsto), mapa) { estado.abrirFicha(it) }
        }
        Box(Modifier.height(24.dp))
    }
}

/** «52 min», «1 h 3 min». */
internal fun duracionTexto(min: Int): String = if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min"

@Composable
private fun FuentesCineMinima(v: VistaFuentesCine, a: AccionesFuentesCine, mapa: MapaEnfoque) {
    // LT/RT filtran por complemento, X copia el enlace, Y abre en el reproductor externo, Vista actualiza
    ManejarEntrada { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada false
        val enfocada = (mapa.enfocado as? String)?.removePrefix("fuente:")?.toIntOrNull()?.let { id -> v.fuentes.firstOrNull { it.id == id } }
        when (e.boton) {
            Boton.LT, Boton.RT -> {
                val ids = listOf<String?>(null) + v.grupos.map { it.id }
                val i = ids.indexOf(v.filtro).coerceAtLeast(0)
                a.alFiltrar(ids[(i + (if (e.boton == Boton.LT) -1 else 1) + ids.size) % ids.size])
                true
            }
            Boton.X -> { enfocada?.let(a.alCopiarEnlace); enfocada != null }
            Boton.Y -> { enfocada?.let(a.alAbrirExterno); enfocada != null }
            Boton.Vista -> { a.alRecargar(); true }
            else -> false
        }
    }
    CajaCss(Modifier.fillMaxSize()) {
        ColumnaCss(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp), separacion = 12.dp) {
            Texto(v.titulo, titulo(28.sp, FontWeight.Medium))
            Texto(listOfNotNull(v.episodio, v.reanudar).joinToString(" · "), texto(13.sp, color = AioColores.TextoSecundario))
            FilaCss(separacion = 8.dp, envolver = true) {
                Kbd("LT")
                ChipJuegos("Todas · ${v.grupos.sumOf { it.cantidad }}", v.filtro == null, Modifier.accion("grupo:todas", 999.dp) { a.alFiltrar(null) })
                v.grupos.forEach { g ->
                    ChipJuegos("${g.nombre} · ${if (g.cargando) "…" else g.cantidad}", v.filtro == g.id, Modifier.accion("grupo:${g.id}", 999.dp) { a.alFiltrar(g.id) })
                }
                Kbd("RT")
            }
            v.fuentes.forEach { s ->
                val k = "fuente:${s.id}"
                ColumnaCss(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta).accion(k, 12.dp) { a.alElegir(s) }.padding(12.dp),
                    separacion = 4.dp,
                ) {
                    FilaCss(separacion = 8.dp) {
                        Texto(s.origen, texto(12.sp, FontWeight.Bold, AioColores.Apagado), sinCorte = true)
                        Texto(s.nombre, texto(14.sp, FontWeight.Bold))
                    }
                    s.descripcion?.let { Texto(it, texto(12.sp, color = AioColores.TextoSecundario), lineas = 4) }
                    if (s.etiquetas.isNotEmpty()) Texto(s.etiquetas.joinToString(" · "), texto(11.sp, FontWeight.Bold, AioColores.TextoVidrio))
                }
            }
            if (v.fuentes.isEmpty()) MensajeCine(
                if (v.carga == EstadoCarga.Cargando) "Buscando fuentes en tus complementos…" else v.mensaje ?: "No se encontraron fuentes.",
            )
        }
        if (v.preparando) {
            CajaCss(Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 0.dp, abajo = 0.dp).background(AioColores.Fondo.copy(alpha = 0.92f)), alineacion = Alignment.Center) {
                ColumnaCss(alinear = com.aio.ui.AlinearCss.Centro, separacion = 10.dp) {
                    Texto(v.titulo, titulo(26.sp))
                    Texto(v.mensajePreparando ?: "Preparando la reproducción…", texto(14.sp, color = AioColores.TextoSecundario))
                }
            }
        }
    }
}

/**
 * El reproductor a pantalla completa (sin barra de arriba). Con el control: A pausa, ←→ 10 s, ↑↓ volumen, X audio,
 * Y subtítulos, Menú episodios, Vista fuentes, B salir y Vista + Menú (Alt + Q) el menú rápido; con el menú abierto
 * la cruceta, A y B lo recorren. Todo botón se queda aquí (LB/RB no cambian de sección mientras se ve algo).
 */
@Composable
private fun ReproductorCine(motor: MotorCine, estado: EstadoCine, p: PantallaCine.Reproductor) {
    ManejarEntrada { e ->
        if (!e.baja) return@ManejarEntrada true
        val pulsar = e.tipo == TipoEvento.Pulsar
        val orden: OrdenReproductor? = if (motor.menuRapidoAbierto) when (e.boton) {
            Boton.Arriba -> OrdenReproductor.MenuArriba
            Boton.Abajo -> OrdenReproductor.MenuAbajo
            Boton.Izquierda -> OrdenReproductor.MenuIzquierda
            Boton.Derecha -> OrdenReproductor.MenuDerecha
            Boton.A -> if (pulsar) OrdenReproductor.MenuElegir else null
            Boton.B, Boton.MenuRapido -> if (pulsar) OrdenReproductor.MenuCerrar else null
            else -> null
        } else when (e.boton) {
            Boton.A -> if (pulsar) OrdenReproductor.Pausa else null
            Boton.Izquierda, Boton.LB, Boton.LT -> OrdenReproductor.Retroceder
            Boton.Derecha, Boton.RB, Boton.RT -> OrdenReproductor.Adelantar
            Boton.Arriba -> OrdenReproductor.SubirVolumen
            Boton.Abajo -> OrdenReproductor.BajarVolumen
            Boton.X -> if (pulsar) OrdenReproductor.Audio else null
            Boton.Y -> if (pulsar) OrdenReproductor.Subtitulos else null
            Boton.Menu -> if (pulsar) OrdenReproductor.Episodios else null
            Boton.Vista -> if (pulsar) OrdenReproductor.Fuentes else null
            Boton.MenuRapido -> if (pulsar) OrdenReproductor.MenuRapido else null
            Boton.B -> if (pulsar) OrdenReproductor.Salir else null
            else -> null
        }
        if (orden != null && !motor.ordenReproductor(orden) && orden == OrdenReproductor.Salir) estado.volver()
        true
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        motor.Reproductor(p.clave, estado.navegacion(p))
    }
}

/** Relleno de las pantallas de Cine (para quien las dibuje). */
internal val RellenoCine = PaddingValues(horizontal = 32.dp)
