package com.aio.capturas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.app.FormatoHora
import com.aio.asistente.DatosCarpetaPrincipal
import com.aio.asistente.DatosControl
import com.aio.asistente.DatosMusica
import com.aio.asistente.DatosTiendas
import com.aio.asistente.FilaResumen
import com.aio.asistente.ModoUso
import com.aio.asistente.PortadaVistaPrevia
import com.aio.asistente.PrimerInicioBienvenida
import com.aio.asistente.PrimerInicioCarpetas
import com.aio.asistente.PrimerInicioColor
import com.aio.asistente.PrimerInicioControl
import com.aio.asistente.PrimerInicioListo
import com.aio.asistente.PrimerInicioMusica
import com.aio.asistente.PrimerInicioTiendas
import com.aio.configuracion.DatosRendimiento
import com.aio.configuracion.DatosRespaldo
import com.aio.configuracion.DatosVideoInicio
import com.aio.configuracion.InfoTienda
import com.aio.configuracion.MarcoConfiguracion
import com.aio.configuracion.PaginaActualizacionesRespaldo
import com.aio.configuracion.PaginaIdiomaRegion
import com.aio.configuracion.PaginaInicioConWindows
import com.aio.configuracion.PaginaRendimientoAhorro
import com.aio.configuracion.PaginaVideoInicio
import com.aio.configuracion.SeccionAjustes
import com.aio.datos.Tienda
import com.aio.prueba.enHiloUi
import com.aio.sistema.InicioConWindows
import com.aio.temas.IdTema
import com.aio.ui.AioColores
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalAioTema
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import com.aio.ui.Texto
import com.aio.ui.texto
import com.aio.video.MensajeVideo
import com.aio.video.PantallaVideoInicio
import com.aio.video.VistaVideo
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/**
 * El asistente de primer inicio (8 pasos), el video de inicio y las páginas de Configuración › General, con lo de sus
 * ilustraciones (datos de muestra solo aquí) para medir.py y comparar.py (build/aio-capturas/PrimerInicio*.png…).
 * Las páginas sin ilustración (App_*) se revisan a ojo.
 */
class CapturasAsistenteTest {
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

    @Test fun bienvenida() = capturar("PrimerInicioBienvenida") { PrimerInicioBienvenida(ModoUso.Ambos) }

    @Test fun carpetas() = capturar("PrimerInicioCarpetas") {
        PrimerInicioCarpetas(DatosCarpetaPrincipal("D:\\AIO", "Libre: 312 GB de 931 GB", "AIO"))
    }

    @Test fun color() = capturar("PrimerInicioColor") {
        PrimerInicioColor(
            negroPuro = false, tema = null, sonidos = true, animaciones = true, textoGrande = false,
            portadas = listOf(
                PortadaVistaPrevia("Bosque Eterno", Tienda.Steam, Color(0xFF2E7D5B)),
                PortadaVistaPrevia("Rally X", Tienda.Xbox, Color(0xFFB5532A)),
                PortadaVistaPrevia("Abismo", Tienda.Gog, Color(0xFF3B4C9E)),
            ),
        )
    }

    @Test fun tiendas() = capturar("PrimerInicioTiendas") {
        fun t(origen: String, tienda: Tienda, nombre: String, expl: String, n: Int, ins: Boolean = n > 0) = InfoTienda(origen, tienda, nombre, expl, n, ins)
        PrimerInicioTiendas(
            DatosTiendas(
                listOf(
                    t("STEAM", Tienda.Steam, "Steam", "Horas desde tu PC, sin iniciar sesión", 84),
                    t("EPIC", Tienda.Epic, "Epic Games", "AIO cuenta las horas que juegues desde aquí", 23),
                    t("XBOX", Tienda.Xbox, "Xbox (PC)", "Horas no disponibles; AIO cuenta las suyas", 11),
                    t("GOG", Tienda.Gog, "GOG Galaxy", "Horas desde GOG Galaxy", 7),
                    t("EA", Tienda.Ea, "EA app", "", 4),
                    t("UBISOFT", Tienda.Ubisoft, "Ubisoft Connect", "Se agregará cuando lo instales", 0),
                    t("AMAZON", Tienda.Amazon, "Amazon Games", "", 2),
                    t("BATTLENET", Tienda.BattleNet, "Battle.net", "Se agregará cuando lo instales", 0),
                ),
                setOf("UBISOFT", "BATTLENET"), null, true, true, false, "Combinar",
            ),
        )
    }

    @Test fun musica() = capturar("PrimerInicioMusicaTV") {
        PrimerInicioMusica(DatosMusica("Alta (recomendada)", "Opus ~130 kbps · ~3.4 MB · sin recomprimir", 0, true))
    }

    @Test fun control() = capturar("PrimerInicioControl") {
        PrimerInicioControl(DatosControl(true, false, "Al conectar un control", "Ctrl+Alt+S", false))
    }

    @Test fun listo() = capturar("PrimerInicioListo") {
        PrimerInicioListo(
            listOf(
                FilaResumen("Carpeta principal", "D:\\AIO"),
                FilaResumen("Inicio", "A · Consola"),
                FilaResumen("Color y tema", "Morado · Fondo oscuro"),
                FilaResumen("Juegos encontrados", "131 en 6 tiendas"),
                FilaResumen("Portadas animadas", "Apagadas"),
                FilaResumen("Música", "YouTube Music · 0 carpetas de tu PC"),
                FilaResumen("Control", "Conectado"),
            ),
            trabajando = "Buscando tus juegos… Puedes entrar: sigue en segundo plano.", avance = 0.35f,
        )
    }

    /** La pantalla del video, con el degradado y el logo de la ilustración donde irá tu video. */
    @Composable private fun VideoDeMuestra(mensaje: Boolean, progreso: Float) {
        val acento = LocalAioTema.current.acento
        PantallaVideoInicio(
            fotograma = null,
            mensaje = if (mensaje) MensajeVideo("¡Buenas noches, jugador!", "HELLDIVERS 2 te espera donde lo dejaste · 2 descargas listas", noche = true) else null,
            progreso = progreso, negro = 0.42f,
            muestra = {
                Box(
                    Modifier.fillMaxSize().drawBehind {
                        drawRect(Brush.radialGradient(listOf(Color(0xFF3D2E7A), Color(0xFF150F33), Color.Black), Offset(size.width / 2, size.height * 0.55f), size.width * 0.6f))
                    },
                )
                ColumnaCss(Modifier.fillMaxSize(), alinear = com.aio.ui.AlinearCss.Centro, justificar = com.aio.ui.Justificar.Centro, separacion = 18.dp) {
                    CajaCss(Modifier.size(150.dp).clip(RoundedCornerShape(44.dp)).background(acento), alineacion = Alignment.Center) {
                        Texto("AIO", com.aio.ui.titulo(54.sp, FontWeight.ExtraBold), sinCorte = true)
                    }
                    Texto("TU VIDEO DE INICIO", com.aio.ui.titulo(20.sp, FontWeight.Medium, espaciado = 6.sp, color = Color(0xFFE6E2FF)), sinCorte = true)
                }
            },
        )
    }

    @Test fun videoInicio() = capturar("VideoInicio") { VideoDeMuestra(mensaje = true, progreso = 0f) }

    @Test fun videoInicioMantener() = capturar("VideoInicio__mantener") { VideoDeMuestra(mensaje = true, progreso = 0.6f) }

    @Test fun ajustesVideoInicio() = capturar("AjustesVideoInicio", 1440, 1000) {
        MarcoConfiguracion(SeccionAjustes.General, 3) {
            fun v(n: String, ms: Long) = VistaVideo(File("Videos/$n.mp4"), ms, null)
            PaginaVideoInicio(
                DatosVideoInicio(
                    activo = false, aleatorio = false, volumen = 60, mensaje = true, carpeta = "D:\\AIO\\Juegos\\Videos de inicio",
                    videos = listOf(v("Atardecer retro", 5000), v("Cubo morado", 6000), v("Neón en la lluvia", 7000)), elegido = "Cubo morado.mp4",
                ),
            )
        }
    }

    // ── Páginas sin ilustración: se revisan a ojo
    @Test fun idiomaRegion() = capturar("App_General_IdiomaRegion", 1440, 810) {
        MarcoConfiguracion(SeccionAjustes.General, 1) { PaginaIdiomaRegion(FormatoHora.Sistema, "7:24 p. m.", "Apagada") }
    }

    @Test fun inicioConWindows() = capturar("App_General_InicioConWindows", 1440, 810) {
        MarcoConfiguracion(SeccionAjustes.General, 2) { PaginaInicioConWindows(InicioConWindows.Estado.Apagado, "C:\\Program Files\\AIO\\AIO.exe") }
    }

    @Test fun inicioConWindowsNoDisponible() = capturar("App_General_InicioConWindows__noDisponible", 1440, 810) {
        MarcoConfiguracion(SeccionAjustes.General, 2) { PaginaInicioConWindows(InicioConWindows.Estado.NoDisponible, null) }
    }

    @Test fun rendimientoAhorro() = capturar("App_General_Rendimiento", 1440, 810) {
        MarcoConfiguracion(SeccionAjustes.General, 9) {
            PaginaRendimientoAhorro(DatosRendimiento(true, true, false, "Completas", true, true, false))
        }
    }

    @Test fun respaldo() = capturar("App_General_Respaldo", 1440, 810) {
        MarcoConfiguracion(SeccionAjustes.General, 10) {
            PaginaActualizacionesRespaldo(DatosRespaldo("0.1.0", "Listo: AIO-respaldo-2026-12-15.zip · 142 archivos · 3.2 MB", false, "https://github.com/akergc47/Launcher-All-In-One"))
        }
    }
}
