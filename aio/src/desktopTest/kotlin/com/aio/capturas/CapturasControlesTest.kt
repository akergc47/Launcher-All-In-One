package com.aio.capturas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.asistente.DatosControl
import com.aio.asistente.PrimerInicioControl
import com.aio.configuracion.DatosControles
import com.aio.configuracion.MarcoConfiguracion
import com.aio.configuracion.PaginaControles
import com.aio.configuracion.PaginaPunteroStick
import com.aio.configuracion.PaginaTecladoPantalla
import com.aio.configuracion.SeccionAjustes
import com.aio.entrada.AjustesControles
import com.aio.entrada.Boton
import com.aio.entrada.EstiloBotones
import com.aio.entrada.FamiliaControl
import com.aio.entrada.InfoControl
import com.aio.entrada.NivelVibracion
import com.aio.entrada.ZonaMuertaNav
import com.aio.entrada.rememberMapaEnfoque
import com.aio.prueba.enHiloUi
import com.aio.shell.BarraSuperior
import com.aio.shell.Seccion
import com.aio.teclado.EstadoTeclado
import com.aio.teclado.ObjetivoTexto
import com.aio.teclado.TecladoPantalla
import com.aio.ui.AioColores
import com.aio.ui.ConEstiloBase
import com.aio.ui.GlifosBotones
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import com.aio.ui.Texto
import com.aio.ui.texto
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/**
 * Configuración › General › Controles, Teclado en pantalla y Puntero con el stick, el teclado en pantalla y el paso 7 del
 * asistente, con los datos de sus ilustraciones (solo aquí) para medir.py y comparar.py. La búsqueda de atrás del teclado
 * es un fondo de muestra: no es parte de lo que se revisa.
 */
class CapturasControlesTest {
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

    private val dualSense = InfoControl("dualsense:1", "DualSense", FamiliaControl.PlayStation, "USB-C", "70 %", vibra = true)
    private val xbox = InfoControl("xinput:0", "Control Xbox", FamiliaControl.Xbox, "Bluetooth", "40 %", vibra = true)
    private val joyCon = InfoControl("nintendo:joycon", "Joy-Con (I) + (D)", FamiliaControl.Nintendo, "Bluetooth", "85 % y 80 %", vibra = false)
    private val legion = InfoControl("xinput:1", "Legion Go", FamiliaControl.Xbox, "Integrado", "de la PC", vibra = true)

    private fun datos(activo: InfoControl, estilo: EstiloBotones = EstiloBotones.Automatico, presionados: Set<Boton> = emptySet()) = DatosControles(
        lista = listOf(dualSense, xbox, joyCon, legion), activo = activo, familia = estilo.familia ?: activo.familia, estilo = estilo,
        vibracion = NivelVibracion.Suave, zonaMuerta = ZonaMuertaNav.Media, remapeo = emptyMap(), presionados = presionados,
    )

    @Test fun controles() = capturar("Controles", 1440, 900) {
        MarcoConfiguracion(SeccionAjustes.General, 5) { PaginaControles(datos(dualSense, presionados = setOf(Boton.A))) }
    }

    @Test fun controlesOtrosControles() {
        capturar("Controles__control1", 1440, 900) { MarcoConfiguracion(SeccionAjustes.General, 5) { PaginaControles(datos(xbox)) } }
        capturar("Controles__control2", 1440, 900) { MarcoConfiguracion(SeccionAjustes.General, 5) { PaginaControles(datos(joyCon)) } }
        capturar("Controles__control3", 1440, 900) { MarcoConfiguracion(SeccionAjustes.General, 5) { PaginaControles(datos(legion)) } }
    }

    @Test fun controlesSinControl() = capturar("App_ControlesVacia", 1440, 900) {
        MarcoConfiguracion(SeccionAjustes.General, 5) {
            PaginaControles(DatosControles(emptyList(), null, FamiliaControl.Xbox, EstiloBotones.Automatico, NivelVibracion.Suave, ZonaMuertaNav.Media, emptyMap()))
        }
    }

    @Test fun tecladoYPuntero() {
        capturar("App_AjustesTeclado", 1440, 810) { MarcoConfiguracion(SeccionAjustes.General, 6) { PaginaTecladoPantalla(AjustesControles()) } }
        capturar("App_AjustesPuntero", 1440, 810) { MarcoConfiguracion(SeccionAjustes.General, 7) { PaginaPunteroStick(AjustesControles()) } }
    }

    private class CampoMuestra(var t: String) : ObjetivoTexto {
        override val texto get() = t
        override val cursor get() = t.length
        override fun poner(texto: String, cursor: Int) { t = texto }
        override val etiquetaListo = "Buscar"
        override val oculto = false
        override fun alListo() {}
        override val zona: Rect? = Rect(30f, 75f, 1410f, 131f)
    }

    @Test fun tecladoEnPantalla() = capturar("Teclado", 1440, 810) {
        val t = EstadoTeclado().apply { abrir(CampoMuestra("red dea")) }
        val mapa = rememberMapaEnfoque().apply { enfocado = "t:d" }
        Box(Modifier.fillMaxSize().background(AioColores.Fondo)) {
            BarraSuperior(Seccion.Inicio)
            Texto("red dea", texto(20.sp, color = AioColores.TextoSecundario), Modifier.padding(start = 84.dp, top = 90.dp))
        }
        TecladoPantalla(t, mapa = mapa, sinAnimacion = true)
    }

    /** El mismo teclado con las teclas de símbolos, en mayúsculas y con una clave (puntos), arriba. */
    @Test fun tecladoVariantes() {
        capturar("App_TecladoSimbolos", 1440, 810) {
            val t = EstadoTeclado().apply { abrir(CampoMuestra("a@b.com")); simbolos = true }
            Box(Modifier.fillMaxSize().background(AioColores.Fondo)) {}
            TecladoPantalla(t, mapa = rememberMapaEnfoque().apply { enfocado = "t:#" }, sinAnimacion = true)
        }
        capturar("App_TecladoMayusculas", 1440, 810) {
            val t = EstadoTeclado().apply { abrir(CampoMuestra("Hola")); alternarMayusculas(); alternarMayusculas() }
            Box(Modifier.fillMaxSize().background(AioColores.Fondo)) {}
            TecladoPantalla(t, mapa = rememberMapaEnfoque().apply { enfocado = "mayus" }, sinAnimacion = true)
        }
    }

    @Test fun pasoSieteControl() {
        // el estado de la ilustración: DualSense por USB, ya probado con ✕
        capturar("PrimerInicioControl") {
            PrimerInicioControl(
                DatosControl(
                    true, true, "Al conectar un control", "Ctrl+Alt+S", false, nombre = "DualSense", detalle = "USB-C · 70 %",
                    botonA = "✕", menuRapido = "Crear + Opciones",
                ),
            )
        }
        capturar("App_PrimerInicioControlDualSense") {
            PrimerInicioControl(
                DatosControl(
                    true, false, "Al conectar un control", "Ctrl+Alt+S", false, nombre = "DualSense", detalle = "USB · batería 70 %", familia = FamiliaControl.PlayStation,
                    presionados = setOf(Boton.A), botonA = "✕", menuRapido = "Crear + Opciones",
                ),
            )
        }
        capturar("App_PrimerInicioControlJoyCon") {
            PrimerInicioControl(
                DatosControl(
                    true, false, "Al conectar un control", "Ctrl+Alt+S", false, nombre = "Joy-Con (I) + (D)", familia = FamiliaControl.Nintendo,
                    vibra = false, botonA = "B", menuRapido = "− y +",
                ),
            )
        }
        capturar("App_PrimerInicioControlSinControl") {
            PrimerInicioControl(DatosControl(false, false, "Al conectar un control", "Ctrl+Alt+S", false))
        }
    }
}
