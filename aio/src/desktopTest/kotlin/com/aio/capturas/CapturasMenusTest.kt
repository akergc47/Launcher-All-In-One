package com.aio.capturas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import com.aio.avisos.IconoAviso
import com.aio.datos.Tienda
import com.aio.menus.AccionEnergia
import com.aio.menus.EntradaPrincipal
import com.aio.menus.EstadoMenuPrincipal
import com.aio.menus.MenuPrincipal
import com.aio.menus.PerfilMenu
import com.aio.prueba.enHiloUi
import com.aio.menus.EstadoSistema
import com.aio.shell.Seccion
import com.aio.ui.AioIconos
import com.aio.ui.CajaCss
import com.aio.ui.ConEstiloBase
import com.aio.ui.FilaCss
import com.aio.ui.Insignia
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import com.aio.ui.absolutoCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.degradadoRadialElipse
import com.aio.ui.fondoMovilCss
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/**
 * El menú principal con los datos de su
 * ilustración (solo aquí) para medir.py y comparar.py. Lo de atrás (el juego, AIO) es un fondo parecido al de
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
                EntradaPrincipal("juegos", "Juegos", { AioIconos.Biblioteca }, sub = emptyList()),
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
            val estado = EstadoMenuPrincipal().apply { foco = 8; abierto = 8; subFoco = 0 }
            MenuPrincipal(PerfilMenu("Jugador", "En línea", true), entradas, estado, sistema = EstadoSistema(82, "7:24 p. m."), actual = "inicio")
        }
    }

    /** Las notificaciones desplegadas en el menú lateral, con lo de verdad, y vacías. */
    @Test fun notificaciones() {
        for ((nombre, vacias) in listOf("App_Notificaciones" to false, "App_NotificacionesVacias" to true)) enHiloUi {
            var hora = 10_000_000L
            val avisos = com.aio.avisos.ServicioAvisos(reloj = { hora })
            if (!vacias) {
                avisos.mandar("No se pudo bajar Celeste", "Revisa la conexión o la fuente", IconoAviso.Error, alerta = true); hora += 40 * 60_000
                avisos.mandar("Balatro está listo", "Descarga completa", IconoAviso.Descarga); hora += 12 * 60_000
                avisos.mandar("Hay una actualización de AIO", "Está lista: reinicia AIO para ponerla.", IconoAviso.Descarga); hora += 8 * 60_000
                avisos.mandar("Control conectado", "Xbox o compatible", IconoAviso.Control)
            }
            val estado = com.aio.app.EstadoAio(persistir = false)
            val d = com.aio.entrada.Despachador()
            val e = ImageComposeScene(1920, 1200, Density(1f)) { com.aio.app.AppAio(cine = com.aio.datos.MotorCineMuestra(), musica = com.aio.datos.MotorMusicaMuestra(), abrirEnlace = {}, estado = estado, despachador = d, avisos = avisos) }
            fun boton(b: com.aio.entrada.Boton) { for (t in listOf(com.aio.entrada.TipoEvento.Pulsar, com.aio.entrada.TipoEvento.Soltar)) d.enviar(com.aio.entrada.EventoEntrada(b, t, com.aio.entrada.Aparato.Control)); repeat(3) { e.render(0) } }
            try {
                repeat(3) { e.render(0) }
                boton(com.aio.entrada.Boton.Menu); repeat(5) { boton(com.aio.entrada.Boton.Abajo) }; boton(com.aio.entrada.Boton.A)
                File(salida, "$nombre.png").writeBytes(e.render(900_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
            } finally { e.close() }
        }
    }
}
