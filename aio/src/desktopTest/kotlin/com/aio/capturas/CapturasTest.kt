package com.aio.capturas

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.datos.Muestra
import com.aio.inicio.InicioConsola
import com.aio.inicio.InicioEscritorio
import com.aio.inicio.InicioMosaico
import com.aio.inicio.InicioEscritorio
import com.aio.inicio.InicioMosaico
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/**
 * Captura cada pantalla de AIO al tamaño de su ilustración (densidad 1, como las referencias)
 * en build/aio-capturas/<Ilustración>.png, para compararla con diseno/referencias.
 */
class CapturasTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }

    private fun capturar(nombre: String, ancho: Int, alto: Int, contenido: @Composable () -> Unit) {
        val registro = RegistroMedidas()
        val escena = ImageComposeScene(ancho, alto, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) { ConEstiloBase(contenido) }
        }
        try {
            // Primer cuadro y luego 1 s después para que las animaciones de enfoque terminen.
            escena.render(0)
            val imagen = escena.render(1_000_000_000L)
            val png = imagen.encodeToData(EncodedImageFormat.PNG) ?: error("No se pudo codificar $nombre")
            File(salida, "$nombre.png").writeBytes(png.bytes)
            File(salida, "$nombre.medidas.json").writeText(registro.json())
        } finally {
            escena.close()
        }
    }

    @Test fun inicioConsola() = capturar("Main", 1440, 810) { InicioConsola(Muestra.inicio) }

    @Test fun inicioEscritorio() = capturar("InicioEscritorio", 1440, 810) { InicioEscritorio(Muestra.inicio) }

    @Test fun inicioMosaico() = capturar("InicioMosaico", 1440, 810) { InicioMosaico(Muestra.inicio) }
}
