package com.aio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.aio.avisos.DestinoAviso
import com.aio.conexiones.pistas
import com.aio.avisos.IconoAviso
import com.aio.avisos.ServicioAvisos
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
 * El menú lateral (Guía) con lo de verdad y las notificaciones, que se leen en él.
 */

private val LocaleMx = Locale.forLanguageTag("es-MX")

/** Dónde estás, como la clave de su entrada del menú lateral (lleva la marca del color principal). */
internal fun entradaActual(estado: EstadoAio, juegos: EstadoJuegos): String = when {
    estado.encima == Encima.Novedades -> "novedades"
    estado.encima == Encima.Configuracion || estado.encima == Encima.AnimacionInicio -> "configuracion"
    else -> when (estado.seccion) {
        Seccion.Inicio -> "inicio"
        Seccion.Juegos -> "juegos"
        Seccion.Musica -> "musica"
        Seccion.Cine -> "cine"
    }
}

/**
 * El menú lateral (Guía, Menú, la tecla Inicio o el acceso de abajo a la izquierda) con lo de verdad: las secciones,
 * Buscar (en tu biblioteca, en Descubrir, en Música o en Cine), Notificaciones, Configuración (ahí están los controles) y Energía,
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
    /** Bluetooth, Wi-Fi, pantallas, sonido y brillo, sin salir del menú. */
    conexiones: com.aio.conexiones.EstadoConexiones,
) {
    fun cerrar() { estado.menuPrincipal = false }
    fun ir(s: Seccion, pestana: PestanaJuegos? = null) {
        estado.seccion = s
        estado.encima = Encima.Nada
        if (pestana != null) { juegos.ficha = null; juegos.descarga = null; juegos.fuentesDe = null; juegos.pestana = pestana }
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
                add(EntradaPrincipal("b:descubrir", "Juegos de fuentes externas", { AioIconos.Destello }) {
                    ir(Seccion.Juegos, PestanaJuegos.Descubrir); juegos.pedirBusqueda = true
                })
                if (alBuscarMusica != null) add(EntradaPrincipal("b:musica", "En Música", { AioIconos.Musica }) { ir(Seccion.Musica); alBuscarMusica() })
                if (alBuscarCine != null) add(EntradaPrincipal("b:cine", "Serie o Película", { AioIconos.Cine }) { ir(Seccion.Cine); alBuscarCine() })
            },
        ))
        add(entradaNotificaciones(avisos) { d ->
            when (d) {
                DestinoAviso.DescargasJuegos -> ir(Seccion.Juegos, PestanaJuegos.Descargas)
                DestinoAviso.Juegos -> ir(Seccion.Juegos)
                DestinoAviso.Actualizaciones -> { estado.abrirConfiguracion(com.aio.configuracion.PaginaAjustes.Actualizaciones); cerrar() }
            }
        })
        add(EntradaPrincipal(
            "conexiones", "Conexiones rápidas", { AioIconos.Deslizadores }, sub = emptyList(),
            panel = com.aio.menus.PanelMenu(com.aio.conexiones.AnchoPanelConexiones, { conexiones.pistas() }) { alCerrar -> com.aio.conexiones.PanelConexiones(conexiones, siempre = !estado.persistir, alCerrar) },
        ))
        add(EntradaPrincipal(
            "configuracion", "Configuración", { AioIconos.Engrane },
            sub = gruposVisibles(hayMusica, hayCine).map { g ->
                EntradaPrincipal("cfg:${g.name}", g.nombre, g.icono) {
                    estado.abrirConfiguracion(g)
                    cerrar()
                }
            },
        ))
        val novedades = estado.novedades
        fun verNovedades() { estado.abrirNovedades(); cerrar() }
        add(EntradaPrincipal(
            "novedades", "Novedades", { com.aio.ui.IconosAyuda.Novedades }, aviso = novedades.sinLeer.takeIf { it > 0 }?.let { "NUEVO · $it" },
            sub = listOf(EntradaPrincipal("nov:todas", "Ver todas las novedades", { com.aio.ui.IconosAyuda.Novedades }) { verNovedades() }),
            tarjeta = { com.aio.novedades.ResumenNovedades(novedades.pendientes().firstOrNull() ?: novedades.todas.firstOrNull(), ::verNovedades) },
        ))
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
    // al desplegarlas quedan leídas (también las que lleguen mientras se ven)
    val leyendo = menu.abierto?.let { entradas.getOrNull(it)?.clave } == "notificaciones"
    LaunchedEffect(leyendo, avisos.sinLeer) { if (leyendo && avisos.sinLeer > 0) avisos.marcarLeidos() }
    // y las novedades, al cerrar su desplegable (mientras se leen, la insignia sigue)
    val viendoNovedades = menu.abierto?.let { entradas.getOrNull(it)?.clave } == "novedades"
    if (viendoNovedades) androidx.compose.runtime.DisposableEffect(Unit) { onDispose { estado.novedades.marcarLeidas() } }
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

/** «Notificaciones» del menú lateral: su lista se despliega ahí mismo; A lleva a donde pasó y X (o «Vaciar») las borra. */
private fun entradaNotificaciones(avisos: ServicioAvisos, ir: (DestinoAviso) -> Unit) = EntradaPrincipal(
    "notificaciones", "Notificaciones", { AioIconos.Campana }, insignia = avisos.sinLeer,
    sub = if (avisos.historial.isEmpty()) listOf(EntradaPrincipal("n:nada", "No hay notificaciones", { AioIconos.Campana }, detalle = "Aquí salen las de esta sesión."))
    else avisos.historial.map { a ->
        EntradaPrincipal("n:${a.id}", a.titulo, a.icono.imagen, detalle = a.detalle, derecha = avisos.hace(a), colorIcono = a.color) { a.abrir?.let(ir) }
    } + EntradaPrincipal("n:vaciar", "Vaciar", { AioIconos.Basura }, enX = true) { avisos.vaciar() },
)

/**
 * Lo que pasa en AIO, como notificaciones: un control que se conecta o se suelta, las descargas de juegos que terminan o
 * fallan y lo que falla al abrir un juego. Música y Cine no mandan: lo suyo se ve dentro de su propia pantalla.
 */
@Composable
internal fun AvisosDeAio(
    avisos: ServicioAvisos,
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
        if (hayControl) avisos.mandar("Control conectado", "Xbox o compatible", IconoAviso.Control)
        else avisos.mandar("Control desconectado", "AIO sigue con teclado y ratón", IconoAviso.Control, alerta = true)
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
                DownloadState.DONE -> avisos.mandar("$nombre está listo", "Descarga completa", IconoAviso.Descarga, abrir = DestinoAviso.DescargasJuegos)
                DownloadState.FAILED -> avisos.mandar("No se pudo bajar $nombre", j.message.orEmpty(), IconoAviso.Error, alerta = true, abrir = DestinoAviso.DescargasJuegos)
                DownloadState.HANDED_OFF -> avisos.mandar("$nombre se envió", j.route.label, IconoAviso.Descarga, abrir = DestinoAviso.DescargasJuegos)
                else -> {}
            }
        }
    }
    // lo que falla al abrir un juego (Juegos lo muestra en su pantalla)
    val error = motores.biblioteca.error
    LaunchedEffect(error) {
        if (error != null) avisos.mandar("Algo falló en Juegos", error, IconoAviso.Error, alerta = true, abrir = DestinoAviso.Juegos)
    }
}
