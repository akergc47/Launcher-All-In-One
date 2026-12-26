@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.capturas

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.cine.EstadoCine
import com.aio.cine.ImagenesMuestra
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MuestraCine
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Cuánto tarda en dibujarse un cuadro (sin tarjeta de video, a 1920 × 1080) con cada pantalla quieta. Queda en build/aio-medidas/costo-cuadro.txt. */
class CostoCuadroTest {
    @Test fun costoDeUnCuadro() {
        val imagenes = ImagenesMuestra(File(System.getProperty("aio.capturas") ?: "build/aio-capturas").resolve("muestra"))
        val renglones = mutableListOf<String>()
        fun medir(nombre: String, juegos: com.aio.juegos.EstadoJuegos = com.aio.juegos.EstadoJuegos(), preparar: (EstadoAio, EstadoCine) -> Unit) = enHiloUi {
            val estado = EstadoAio(persistir = false); val cine = EstadoCine()
            val e = ImageComposeScene(1920, 1080, Density(1f)) { AppAio(cine = MotorCineMuestra(imagenes), musica = com.aio.datos.MotorMusicaMuestra(), abrirEnlace = {}, estado = estado, juegos = juegos, estadoCine = cine) }
            try {
                preparar(estado, cine)
                var t = 0L
                repeat(60) { t += 16_666_667L; e.render(t); Thread.sleep(5) }
                val tiempos = (1..50).map { t += 16_666_667L; val a = System.nanoTime(); e.render(t); (System.nanoTime() - a) / 1e6 }.sorted()
                renglones += "%-22s mediana %.1f ms, el 90 %% en menos de %.1f ms".format(java.util.Locale.US, nombre, tiempos[25], tiempos[45])
            } finally { e.close() }
        }
        medir("Inicio") { _, _ -> }
        medir("Cine, inicio") { e, _ -> e.seccion = Seccion.Cine }
        medir("Cine, una serie") { e, c -> e.seccion = Seccion.Cine; c.abrirFicha(MuestraCine.inicio.seguirViendo.first { it.titulo.esSerie }.titulo) }
        medir("Biblioteca") { e, _ -> e.seccion = Seccion.Juegos }
        medir("Descubrir", com.aio.juegos.EstadoJuegos().apply { pestana = com.aio.juegos.PestanaJuegos.Descubrir }) { e, _ -> e.seccion = Seccion.Juegos }
        medir("Música") { e, _ -> e.seccion = Seccion.Musica }
        medir("Calendario") { e, c -> e.seccion = Seccion.Cine; c.pestana = com.aio.cine.PestanaCine.Calendario }
        medir("Configuración") { e, _ -> e.abrirConfiguracion(com.aio.configuracion.PaginaAjustes.Aspecto) }
        File("build/aio-medidas").apply { mkdirs() }.resolve("costo-cuadro.txt").writeText(renglones.joinToString("\n", postfix = "\n"))
        println(renglones.joinToString("\n"))
        assertTrue(renglones.size == 8)
    }
}
