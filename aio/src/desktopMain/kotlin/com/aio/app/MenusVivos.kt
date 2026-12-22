package com.aio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.aio.avisos.CategoriaAviso
import com.aio.avisos.CentroNotificaciones
import com.aio.avisos.DestinoAviso
import com.aio.avisos.EstiloCapa
import com.aio.avisos.IconoAviso
import com.aio.avisos.PilaAvisos
import com.aio.avisos.ServicioAvisos
import com.aio.configuracion.AjustesApariencia
import com.aio.configuracion.CapaConEfecto
import com.aio.entrada.Boton
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.ManejarMapa
import com.aio.entrada.TipoEvento
import com.aio.entrada.rememberMapaEnfoque
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.motor.DownloadState
import com.aio.menus.AccionEnergia
import com.aio.menus.EntradaPrincipal
import com.aio.menus.EstadoMenuPrincipal
import com.aio.menus.ManejarMenuPrincipal
import com.aio.menus.MenuPrincipal
import com.aio.menus.PerfilMenu
import com.aio.menus.SistemaMenu
import com.aio.shell.Seccion
import com.aio.ui.AioIconos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/*
 * Los menús y los avisos con lo de verdad: el menú lateral (Guía), el centro de notificaciones y los avisos que mandan
 * Juegos, Música y Cine.
 */

/** El efecto de una capa según Efecto de vidrio («Se aplica a»: si no, sólida). */
internal fun estiloCapa(a: AjustesApariencia, capa: CapaConEfecto): EstiloCapa =
    if (capa in a.aplicaA) EstiloCapa(a.efecto, a.nivel, a.tinte) else EstiloCapa(com.aio.ui.EfectoCapas.Solido)

private val LocaleMx = Locale.forLanguageTag("es-MX")

/** Dónde estás, como la clave de su entrada del menú lateral (lleva la marca del color principal). */
internal fun entradaActual(estado: EstadoAio, juegos: EstadoJuegos): String = when {
    estado.encima == Encima.Configuracion || estado.encima == Encima.AnimacionInicio -> "configuracion"
    estado.centroAvisos -> "notificaciones"
    else -> when (estado.seccion) {
        Seccion.Inicio -> "inicio"
        Seccion.Juegos -> "juegos"
        Seccion.Musica -> "musica"
        Seccion.Cine -> "cine"
    }
}

/**
 * El menú lateral (Guía, Menú, la tecla Inicio o el acceso de abajo a la izquierda) con lo de verdad: las secciones,
 * Buscar (en tu biblioteca, en Descubrir, en Música o en Cine), Notificaciones, Configuración, Controles y Energía,
 * con la hora y la batería abajo. Abre con el enfoque en donde estás.
 */
@Composable
internal fun MenuPrincipalVivo(
    estado: EstadoAio,
    motores: MotoresJuegos,
    juegos: EstadoJuegos,
    avisos: ServicioAvisos,
    hayMusica: Boolean,
    hayCine: Boolean,
    sistema: SistemaMenu,
    estadoSistema: com.aio.menus.EstadoSistema,
    /** Música › Buscar y Cine › Buscar (null: esa sección no está). */
    alBuscarMusica: (() -> Unit)?,
    alBuscarCine: (() -> Unit)?,
    alCerrarAio: (() -> Unit)?,
) {
    fun cerrar() { estado.menuPrincipal = false }
    fun ir(s: Seccion, pestana: PestanaJuegos? = null) {
        estado.seccion = s
        estado.encima = Encima.Nada
        estado.centroAvisos = false
        if (pestana != null) { juegos.ficha = null; juegos.descarga = null; juegos.pestana = pestana }
        cerrar()
    }
    val actual = remember { entradaActual(estado, juegos) }
    val entradas = buildList {
        add(EntradaPrincipal("inicio", "Inicio", { AioIconos.Inicio }) { ir(Seccion.Inicio) })
        val deJuegos = listOf(
            Triple(PestanaJuegos.Biblioteca, "Biblioteca", { AioIconos.Biblioteca }),
            Triple(PestanaJuegos.Descubrir, "Descubrir", { AioIconos.Destello }),
            Triple(PestanaJuegos.Descargas, "Descargas", { AioIconos.Descargar }),
        )
        add(EntradaPrincipal(
            "juegos", "Juegos", { AioIconos.Biblioteca },
            sub = deJuegos.map { (p, nombre, icono) -> EntradaPrincipal("j:${p.name}", nombre, icono) { ir(Seccion.Juegos, p) } },
            subInicial = if (estado.seccion == Seccion.Juegos) deJuegos.indexOfFirst { it.first == juegos.pestana }.coerceAtLeast(0) else 0,
        ))
        if (hayMusica) add(EntradaPrincipal("musica", "Música", { AioIconos.Musica }) { ir(Seccion.Musica) })
        if (hayCine) add(EntradaPrincipal("cine", "Cine", { AioIconos.Cine }) { ir(Seccion.Cine) })
        add(EntradaPrincipal(
            "buscar", "Buscar", { AioIconos.Buscar },
            sub = buildList {
                add(EntradaPrincipal("b:biblioteca", "En tu biblioteca de juegos", { AioIconos.Biblioteca }) {
                    ir(Seccion.Juegos, PestanaJuegos.Biblioteca); juegos.pedirBusqueda = true
                })
                add(EntradaPrincipal("b:descubrir", "Juegos ilícitos ;)", { AioIconos.Destello }) {
                    ir(Seccion.Juegos, PestanaJuegos.Descubrir); juegos.pedirBusqueda = true
                })
                if (alBuscarMusica != null) add(EntradaPrincipal("b:musica", "En Música", { AioIconos.Musica }) { ir(Seccion.Musica); alBuscarMusica() })
                if (alBuscarCine != null) add(EntradaPrincipal("b:cine", "Serie o Película", { AioIconos.Cine }) { ir(Seccion.Cine); alBuscarCine() })
            },
        ))
        add(EntradaPrincipal("notificaciones", "Notificaciones", { AioIconos.Campana }, insignia = avisos.sinLeer) {
            estado.centroAvisos = true
            cerrar()
        })
        add(EntradaPrincipal(
            "configuracion", "Configuración", { AioIconos.Engrane },
            sub = gruposVisibles(hayMusica, hayCine).map { g ->
                EntradaPrincipal("cfg:${g.name}", g.nombre, g.icono) {
                    estado.abrirConfiguracion(g)
                    cerrar()
                }
            },
        ))
        add(EntradaPrincipal("controles", "Controles", { AioIconos.Juegos }) {
            estado.abrirConfiguracion(com.aio.configuracion.PaginaAjustes.Control)
            cerrar()
        })
        add(EntradaPrincipal(
            "energia", "Energía", { AioIconos.Apagar },
            sub = buildList {
                for (a in AccionEnergia.entries) add(EntradaPrincipal("e:${a.name}", a.nombre, a.icono, confirmar = a.confirmar) {
                    cerrar()
                    Thread { sistema.energia(a) }.apply { isDaemon = true }.start()
                })
                if (alCerrarAio != null) add(EntradaPrincipal("salir", "Cerrar AIO", { AioIconos.Cerrar }, confirmar = "¿Cerrar AIO?") { alCerrarAio() })
            },
        ))
    }
    val menu = remember { EstadoMenuPrincipal().apply { foco = entradas.indexOfFirst { it.clave == actual }.coerceAtLeast(0) } }
    val perfil by produceState(PerfilMenu(nombreUsuario(), "", false)) {
        val red = withContext(Dispatchers.IO) { hayRed() }
        value = PerfilMenu(nombreUsuario(), if (red) "En línea" else "Sin conexión", red)
    }
    ManejarMenuPrincipal(entradas, menu, ::cerrar)
    MenuPrincipal(perfil, entradas, menu, sistema = estadoSistema, actual = actual, animar = estado.persistir, alCerrar = ::cerrar)
}

/** El nombre de la cuenta de Windows («jugador» → «Jugador»). */
private fun nombreUsuario(): String =
    System.getProperty("user.name").orEmpty().ifBlank { "Jugador" }.replaceFirstChar { it.titlecase(LocaleMx) }

/** Hay una red conectada (una interfaz activa que no es la de la propia PC). */
private fun hayRed(): Boolean = runCatching {
    java.net.NetworkInterface.getNetworkInterfaces().toList().any { i -> i.isUp && !i.isLoopback && !i.isVirtual && i.inetAddresses.hasMoreElements() }
}.getOrDefault(false)

/** El centro de notificaciones con lo de verdad: B cierra, X vacía, A en un aviso lleva a donde pasó. */
@Composable
internal fun CentroAvisosVivo(estado: EstadoAio, juegos: EstadoJuegos, avisos: ServicioAvisos) {
    val mapa = rememberMapaEnfoque()
    fun cerrar() { estado.centroAvisos = false }
    LaunchedEffect(Unit) { avisos.marcarLeidos() }
    LaunchedEffect(avisos.sinLeer) { if (avisos.sinLeer > 0) avisos.marcarLeidos() }
    ManejarMapa(mapa) { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarMapa true
        when (e.boton) {
            Boton.B -> { cerrar(); true }
            Boton.X -> { avisos.vaciar(); true }
            // el menú lateral (Guía, Menú): se cierra el centro y se abre él
            Boton.Guia, Boton.Menu -> { cerrar(); false }
            else -> true
        }
    }
    CompositionLocalProvider(LocalMapaEnfoque provides mapa) {
        CentroNotificaciones(
            avisos.historial.toList(), avisos::hace, estiloCapa(estado.apariencia, CapaConEfecto.Notificaciones),
            alVaciar = { avisos.vaciar() },
            alElegir = { a ->
                when (a.abrir) {
                    DestinoAviso.DescargasJuegos -> { estado.seccion = Seccion.Juegos; juegos.ficha = null; juegos.descarga = null; juegos.pestana = PestanaJuegos.Descargas }
                    DestinoAviso.Juegos -> estado.seccion = Seccion.Juegos
                    null -> return@CentroNotificaciones
                }
                estado.encima = Encima.Nada
                cerrar()
            },
            alAbrirApariencia = {
                estado.abrirConfiguracion(com.aio.configuracion.PaginaAjustes.Efecto)
                cerrar()
            },
        )
    }
}

/** Los avisos que salen abajo a la izquierda (un clic abre el centro). */
@Composable
internal fun PilaAvisosViva(estado: EstadoAio, avisos: ServicioAvisos) {
    PilaAvisos(
        avisos.enPantalla.toList(), estiloCapa(estado.apariencia, CapaConEfecto.Notificaciones),
        duracion = avisos.ajustes.duracion,
        alTerminar = { avisos.quitarDePantalla(it) },
        alElegir = { estado.centroAvisos = true },
    )
}

/**
 * Lo que ya pasa en AIO, como avisos: un control que se conecta o se suelta, las descargas de juegos que terminan o
 * fallan y lo que falla al abrir un juego. Lo que la pantalla de donde viene ya muestra no sale abajo, solo queda en el
 * centro. Música y Cine no mandan avisos: lo suyo se ve dentro de su propia pantalla.
 */
@Composable
internal fun AvisosDeAio(
    avisos: ServicioAvisos,
    estado: EstadoAio,
    motores: MotoresJuegos,
    hayControl: Boolean,
) {
    // controles (XInput): solo los cambios después de abrir AIO
    val inicio = remember { System.currentTimeMillis() }
    val controlAntes = remember { arrayOf<Boolean?>(null) }
    LaunchedEffect(hayControl) {
        val antes = controlAntes[0]
        controlAntes[0] = hayControl
        if (antes == null || antes == hayControl || System.currentTimeMillis() - inicio < 4_000) return@LaunchedEffect
        if (hayControl) avisos.mandar(CategoriaAviso.Dispositivos, "Control conectado", "Xbox o compatible", IconoAviso.Control)
        else avisos.mandar(CategoriaAviso.Dispositivos, "Control desconectado", "AIO sigue con teclado y ratón", IconoAviso.Control, alerta = true)
    }
    // descargas de juegos
    val dl = motores.descargas
    val estados = remember { HashMap<String, DownloadState>() }
    LaunchedEffect(dl.trabajos) {
        for (j in dl.trabajos) {
            val antes = estados.put(j.id, j.state)
            if (antes == null || antes == j.state) continue
            val nombre = dl.nombreJuego(j.title)
            when (j.state) {
                DownloadState.DONE -> avisos.mandar(CategoriaAviso.Descargas, "$nombre está listo", "Descarga completa", IconoAviso.Descarga, abrir = DestinoAviso.DescargasJuegos)
                DownloadState.FAILED -> avisos.mandar(CategoriaAviso.Descargas, "No se pudo bajar $nombre", j.message.orEmpty(), IconoAviso.Error, alerta = true, abrir = DestinoAviso.DescargasJuegos)
                DownloadState.HANDED_OFF -> avisos.mandar(CategoriaAviso.Descargas, "$nombre se envió", j.route.label, IconoAviso.Descarga, abrir = DestinoAviso.DescargasJuegos)
                else -> {}
            }
        }
    }
    // lo que falla al abrir un juego (Juegos lo muestra en su pantalla)
    val error = motores.biblioteca.error
    LaunchedEffect(error) {
        if (error != null) avisos.mandar(
            CategoriaAviso.Juegos, "Algo falló en Juegos", error, IconoAviso.Error, alerta = true, abrir = DestinoAviso.Juegos,
            emergente = estado.seccion != Seccion.Juegos || estado.encima != Encima.Nada,
        )
    }
}

/** Configuración › Pantalla y sonido › Notificaciones con lo de verdad (se guarda en aio.properties). */
@Composable
internal fun PaginaNotificacionesViva(estado: EstadoAio) {
    val avisos = com.aio.avisos.LocalAvisos.current
    com.aio.configuracion.PaginaNotificaciones(estado.avisos, alCambiar = { estado.guardar() })
}
