package com.aio.capturas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.avisos.Aviso
import com.aio.avisos.CategoriaAviso
import com.aio.avisos.CentroNotificaciones
import com.aio.avisos.EstiloCapa
import com.aio.avisos.IconoAviso
import com.aio.avisos.PilaAvisos
import com.aio.datos.Tienda
import com.aio.menus.AccionEnergia
import com.aio.menus.CabeceraMenu
import com.aio.menus.ContenidoPanel
import com.aio.menus.EntradaPrincipal
import com.aio.menus.EstadoMenuPrincipal
import com.aio.menus.EstadoMenuRapido
import com.aio.menus.FuncionMenu
import com.aio.menus.JuegoMenu
import com.aio.menus.MenuPrincipal
import com.aio.menus.MusicaMenu
import com.aio.menus.OpcionPanel
import com.aio.menus.PanelMenuRapido
import com.aio.menus.PerfilMenu
import com.aio.prueba.enHiloUi
import com.aio.menus.EstadoSistema
import com.aio.shell.Seccion
import com.aio.ui.AioIconos
import com.aio.ui.CajaCss
import com.aio.ui.ConEstiloBase
import com.aio.ui.FilaCss
import com.aio.ui.FondoCompartido
import com.aio.ui.Insignia
import com.aio.ui.LocalFondoCompartido
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.degradadoRadialElipse
import com.aio.ui.fondoMovilCss
import com.aio.ui.texto
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/**
 * El menú rápido (normal y edición), el menú principal y los avisos con el centro de notificaciones, con los datos de
 * sus ilustraciones (solo aquí) para medir.py y comparar.py. Lo de atrás (el juego, AIO) es un fondo parecido al de
 * la ilustración: no es parte de lo que se revisa.
 */
class CapturasMenusTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }

    private fun capturar(nombre: String, ancho: Int = 1440, alto: Int = 810, contenido: @Composable () -> Unit) = enHiloUi {
        val registro = RegistroMedidas()
        val escena = ImageComposeScene(ancho, alto, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) { ConEstiloBase(contenido) }
        }
        try {
            escena.render(0)
            escena.render(1_000_000L)
            val imagen = escena.render(741_000_000L)
            File(salida, "$nombre.png").writeBytes(imagen.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            File(salida, "$nombre.medidas.json").writeText(registro.json())
        } finally {
            escena.close()
        }
    }

    /** El «juego» de atrás de la ilustración del menú rápido. */
    @Composable
    private fun FondoJuego() {
        Box(
            Modifier.fillMaxSize()
                .fondoMovilCss(120f, 0f to Color(0xFF33402F), 0.35f to Color(0xFF6B5A2E), 0.7f to Color(0xFF2E4A7A), 1f to Color(0xFF1E2A1E))
                ,
        )
        Box(
            Modifier.fillMaxSize().drawBehind {
                degradadoRadialElipse(0.5f, 0.6f, 0.3f, 0.5f, Color(255, 200, 120).copy(alpha = 0.25f), 0.6f)
                drawRect(Color.Black.copy(alpha = 0.2f))
            },
        )
    }

    @Test fun menuRapido() = capturar("MenuRapido", 1600, 900) {
        val fondo = FondoCompartido(DpSize(1600.dp, 900.dp)) { Box(Modifier.size(1600.dp, 900.dp)) { FondoJuego() } }
        CompositionLocalProvider(LocalFondoCompartido provides fondo) {
            CajaCss(Modifier.fillMaxSize()) {
                FondoJuego()
                Texto(
                    "El juego sigue detrás · Vista + Menú (o Alt + Q) abre y cierra el menú", texto(14.sp, color = Color.White.copy(alpha = 0.7f)),
                    Modifier.absolutoCss(izquierda = 40.dp, arriba = 40.dp),
                )
                val cabecera = CabeceraMenu(
                    "7:24", "domingo 6 de diciembre", "Batería 82 %", true,
                    JuegoMenu("hd2", "HELLDIVERS 2", "Sesión: 1 h 12 min", Color(0xFF2E4A7A)),
                    MusicaMenu("Luces de neón", "Los Satélites", true, Color(0xFF3D2E7A)),
                )
                fun etiquetas(e: EstadoMenuRapido) {
                    e.etiquetaDe = { if (it == FuncionMenu.Volumen) "Volumen 72 %" else null }
                    e.activoDe = { it == FuncionMenu.Wifi || it == FuncionMenu.Bluetooth }
                }
                val edicion = EstadoMenuRapido().apply { edicion = true; levantado = FuncionMenu.Captura; etiquetas(this) }
                // en la edición de la ilustración no están Grabar, Lupa ni Suavizar: salen en «Agregar funciones»
                PanelMenuRapido(
                    edicion, cabecera, null, EstiloCapa(),
                    Modifier.absolutoCss(izquierda = 696.dp, arriba = 12.dp, abajo = 12.dp),
                )
                val normal = EstadoMenuRapido().apply { abierto = FuncionMenu.SalidaAudio; etiquetas(this) }
                normal.mapa.enfocado = "f:${FuncionMenu.SalidaAudio.name}"
                val panel = ContenidoPanel(
                    listOf(
                        OpcionPanel("a", "Altavoces (Realtek)", AioIconos.Audifonos, elegida = true) {},
                        OpcionPanel("b", "Auriculares", AioIconos.Audifonos) {},
                        OpcionPanel("c", "Monitor HDMI", AioIconos.Audifonos) {},
                    ),
                    mas = OpcionPanel("mas", "+ 2 salidas más") {},
                )
                PanelMenuRapido(
                    normal, cabecera, panel, EstiloCapa(),
                    Modifier.absolutoCss(izquierda = 1148.dp, arriba = 12.dp, abajo = 12.dp),
                )
            }
        }
    }

    @Test fun menuPrincipal() = capturar("MenuPrincipal") {
        CajaCss(Modifier.fillMaxSize().background(com.aio.ui.AioColores.Fondo)) {
            // AIO detrás (portadas al 55 %)
            FilaCss(Modifier.absolutoCss(izquierda = 420.dp, arriba = 120.dp).graphicsLayer { alpha = 0.55f }, separacion = 16.dp) {
                listOf(
                    Triple("HELLDIVERS 2", Tienda.Steam, 0xFF7A2E2E), Triple("Red Dead Redemption 2", Tienda.Steam, 0xFF2E4A7A),
                    Triple("Forza Horizon 5", Tienda.Xbox, 0xFF3D2E7A), Triple("The Witcher 3", Tienda.Gog, 0xFF2E6B5A),
                    Triple("Fortnite", Tienda.Epic, 0xFF7A5A2E), Triple("Diablo IV", Tienda.BattleNet, 0xFF4A4F5C),
                ).forEach { (t, tienda, c) -> com.aio.ui.Portada(t, null, Color(c), tienda.insignia, tienda.color, false, ancho = 150.dp, alto = 212.dp) }
            }
            val nada = {}
            val entradas = listOf(
                EntradaPrincipal("inicio", "Inicio", { AioIconos.Inicio }, accion = nada),
                EntradaPrincipal("biblioteca", "Biblioteca", { AioIconos.Biblioteca }, accion = nada),
                EntradaPrincipal("descubrir", "Descubrir", { AioIconos.Destello }, accion = nada),
                EntradaPrincipal("descargas", "Descargas", { AioIconos.Descargar }, accion = nada),
                EntradaPrincipal("musica", "Música", { AioIconos.Musica }, accion = nada),
                EntradaPrincipal("cine", "Cine", { AioIconos.Cine }, accion = nada),
                EntradaPrincipal("buscar", "Buscar", { AioIconos.Buscar }, sub = emptyList()),
                EntradaPrincipal("notificaciones", "Notificaciones", { AioIconos.Campana }, insignia = 2, accion = nada),
                EntradaPrincipal("configuracion", "Configuración", { AioIconos.Engrane }, sub = emptyList()),
                EntradaPrincipal("controles", "Controles", { AioIconos.Juegos }, accion = nada),
                EntradaPrincipal(
                    "energia", "Energía", { AioIconos.Apagar },
                    sub = AccionEnergia.entries.filter { it != AccionEnergia.CerrarSesion }.map { EntradaPrincipal(it.name, it.nombre, it.icono) } +
                        EntradaPrincipal("salir", "Cerrar AIO", { AioIconos.Cerrar }),
                ),
            )
            // como en la ilustración: Energía enfocada con su menú abierto; se está en el Inicio
            val estado = EstadoMenuPrincipal().apply { foco = 10; abierto = 10; subFoco = 0 }
            MenuPrincipal(PerfilMenu("Jugador", "En línea", true), entradas, estado, sistema = EstadoSistema(82, "7:24 p. m."), actual = "inicio")
        }
    }

    @Test fun notificaciones() = capturar("Notificaciones") {
        CajaCss(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize()
                    .fondoMovilCss(125f, 0f to Color(0xFF7A2E2E), 0.35f to Color(0xFF7A5A2E), 0.65f to Color(0xFF2E4A7A), 1f to Color(0xFF3D2E7A))
                    .drawBehind {
                        degradadoRadialElipse(0.6f, 0.6f, 0.3f, 0.4f, Color.White.copy(alpha = 0.12f), 0.6f)
                    }
                    .background(degradadoLinealCss(180f, 0f to Color(11, 13, 18).copy(alpha = 0.1f), 1f to Color(11, 13, 18).copy(alpha = 0.75f))),
            )
            FilaCss(Modifier.absolutoCss(izquierda = 32.dp, arriba = 100.dp), separacion = 14.dp) {
                listOf(
                    Triple("Red Dead Redemption 2", Tienda.Steam, 0xFF7A2E2E), Triple("HELLDIVERS 2", Tienda.Steam, 0xFF2E4A7A),
                    Triple("Bodycam", Tienda.Steam, 0xFF3D2E7A), Triple("Forza Horizon 5", Tienda.Xbox, 0xFF2E6B5A),
                    Triple("Hades II", Tienda.Steam, 0xFF7A5A2E),
                ).forEachIndexed { i, (t, tienda, c) -> com.aio.ui.Portada(t, null, Color(c), tienda.insignia, tienda.color, i == 0, ancho = 112.dp, alto = 158.dp) }
            }
            val ahora = 10_000_000L
            fun a(id: Long, cat: CategoriaAviso, t: String, d: String, i: IconoAviso, hace: Long, alerta: Boolean = false) =
                Aviso(id, cat, t, d, i, ahora - hace * 60_000, alerta)
            PilaAvisos(
                listOf(
                    a(1, CategoriaAviso.Dispositivos, "DualSense conectado", "USB-C · batería 70 %", IconoAviso.Control, 0),
                    a(2, CategoriaAviso.Dispositivos, "Control Xbox conectado", "Bluetooth · batería 40 %", IconoAviso.Control, 0),
                    a(8, CategoriaAviso.Dispositivos, "Joy-Con emparejados", "(I) y (D) funcionan como un solo control", IconoAviso.Control, 0),
                    a(9, CategoriaAviso.Dispositivos, "Legion Go", "Controles acoplados", IconoAviso.Control, 0),
                ),
                EstiloCapa(),
            )
            val avisos = listOf(
                a(3, CategoriaAviso.Dispositivos, "DualSense conectado", "USB-C · 70 %", IconoAviso.Control, 0),
                a(4, CategoriaAviso.Dispositivos, "Batería baja del control Xbox", "15 % · conéctalo pronto", IconoAviso.Control, 12, alerta = true),
                a(5, CategoriaAviso.Descargas, "Bodycam está listo", "Se agregó a tu biblioteca", IconoAviso.Descarga, 20),
                a(6, CategoriaAviso.Descargas, "Portadas animadas", "Se descargaron 34 portadas (61 MB)", IconoAviso.Info, 60),
                a(7, CategoriaAviso.Juegos, "No se pudo bajar Bodycam", "Revisa la conexión o la fuente", IconoAviso.Info, 120, alerta = true),
            )
            CentroNotificaciones(avisos, { com.aio.avisos.textoHace(ahora - it.momento) }, EstiloCapa())
        }
    }
}
