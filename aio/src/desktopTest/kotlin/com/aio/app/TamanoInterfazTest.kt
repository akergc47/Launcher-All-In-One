@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.cine.EstadoCine
import com.aio.cine.ImagenesMuestra
import com.aio.cine.PestanaCine
import com.aio.configuracion.PaginaAjustes
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MotorMusicaMuestra
import com.aio.datos.MuestraCine
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** «Tamaño de la interfaz» en la app: cambia al momento, en todas las pantallas, y las de prueba siguen en Normal. */
class TamanoInterfazTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }
    private val imagenes = ImagenesMuestra(salida.resolve("muestra"))

    private class Prueba(val e: ImageComposeScene, val estado: EstadoAio, val cine: EstadoCine, val d: Despachador, val registro: RegistroMedidas) {
        var t = 0L
        fun cuadros(n: Int = 5) = repeat(n) { t += 16_666_667L; e.render(t) }
        /** Deja pasar [ms] de verdad (imágenes y animaciones). */
        fun esperar(ms: Long) { val fin = System.nanoTime() + ms * 1_000_000; while (System.nanoTime() < fin) { cuadros(1); Thread.sleep(6) } }
        fun boton(b: Boton) { for (x in listOf(TipoEvento.Pulsar, TipoEvento.Soltar)) d.enviar(EventoEntrada(b, x, Aparato.Control)); cuadros() }
        fun texto(t: String) = registro.todas().lastOrNull { it.tipo == "txt" && it.valor == t } ?: error("no está «$t»")
    }

    private fun probar(ancho: Int = 1920, alto: Int = 1080, preparar: EstadoAio.() -> Unit = {}, prepararCine: EstadoCine.() -> Unit = {}, cuerpo: Prueba.() -> Unit) = enHiloUi {
        val estado = EstadoAio(persistir = false).apply(preparar); val cine = EstadoCine().apply(prepararCine)
        val d = Despachador(); val registro = RegistroMedidas()
        val e = ImageComposeScene(ancho, alto, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) {
                AppAio(cine = MotorCineMuestra(imagenes), musica = MotorMusicaMuestra(), abrirEnlace = {}, estado = estado, estadoCine = cine, despachador = d)
            }
        }
        try { Prueba(e, estado, cine, d, registro).apply { cuadros() }.cuerpo() } finally { e.close(); System.gc() }
    }

    private fun Prueba.guardar(n: String) = File(salida, "$n.png").writeBytes(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes)

    @Test fun seCambiaEnConfiguracionYSeVeAlMomento() = probar(preparar = { escaladoDePrueba = 2f; abrirConfiguracion(PaginaAjustes.Aspecto, ajuste = "tamanoInterfaz") }) {
        cuadros(20)
        val normal = texto("Tamaño de la interfaz").alto
        val g = estado.generales
        boton(Boton.Derecha); assertEquals(TamanoInterfaz.Normal, g.tamanoInterfaz)
        assertEquals(normal, texto("Tamaño de la interfaz").alto, 0.5f, "con Windows al 200 %, Automático es Normal")
        boton(Boton.Derecha); assertEquals(TamanoInterfaz.Compacto, g.tamanoInterfaz); cuadros(20)
        assertEquals(0.85f, texto("Tamaño de la interfaz").alto / normal, 0.05f)
        boton(Boton.Derecha); assertEquals(TamanoInterfaz.MuyCompacto, g.tamanoInterfaz); cuadros(20)
        val chico = texto("Tamaño de la interfaz").alto
        assertEquals(0.72f, chico / normal, 0.05f)
        guardar("Tamano_Configuracion")
        // «Texto grande» sigue haciendo lo suyo encima
        g.textoGrande = true; cuadros(20)
        assertEquals(1.15f, texto("Tamaño de la interfaz").alto / chico, 0.06f)
    }

    /** La ficha de una serie en un monitor de 1920 × 1080 con Windows al 100 %: como era (Normal) y como queda (Automático). */
    @Test fun laFichaDeCineEnUnMonitorAlCien() {
        val altos = listOf("Normal" to 2f, "Automatico100" to 1f).map { (nombre, escalado) ->
            var alto = 0f
            probar(preparar = { seccion = Seccion.Cine; escaladoDePrueba = escalado }, prepararCine = { abrirFicha(MuestraCine.tlou) }) {
                esperar(1500); guardar("CineFicha_$nombre")
                alto = texto("4K Latino").alto
            }
            alto
        }
        assertEquals(0.82f, altos[1] / altos[0], 0.05f)
    }

    /** Todas las pantallas con el lienzo más grande (Muy compacto, 2000 × 1125 dp) y en 21:9: se dibujan y llenan la ventana. */
    @Test fun lasPantallasEnMuyCompacto() {
        fun ver(n: String, preparar: EstadoAio.() -> Unit = {}, cine: EstadoCine.() -> Unit = {}, ancho: Int = 1920, alto: Int = 1080, antes: Prueba.() -> Unit = {}) =
            probar(ancho, alto, { generales.tamanoInterfaz = TamanoInterfaz.MuyCompacto; preparar() }, cine) {
                antes(); esperar(700); guardar("Tamano_$n")
                val abajo = registro.todas().filter { it.tipo == "txt" }.maxOf { it.y + it.alto }
                assertTrue(abajo > alto * 0.9f, "$n: las indicaciones siguen abajo ($abajo de $alto)")
            }
        ver("Orbita", { generales.temaInicio = com.aio.inicio.TemaInicio.Orbita })
        ver("Brasa", { generales.temaInicio = com.aio.inicio.TemaInicio.Brasa })
        ver("Menu") { boton(Boton.Guia) }
        for (p in PestanaCine.entries) ver("Cine_${p.name}", { seccion = Seccion.Cine }, { pestana = p; if (p == PestanaCine.Buscar) busqueda = "dune" })
        ver("Cine_Ficha_219", { seccion = Seccion.Cine }, { abrirFicha(MuestraCine.tlou) }, 2560, 1080)
        ver("Juegos", { seccion = Seccion.Juegos })
        ver("Musica", { seccion = Seccion.Musica })
    }
}
