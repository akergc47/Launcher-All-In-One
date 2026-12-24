@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.inicio

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.capturas.calendarioConImagenes
import com.aio.cine.EstadoCine
import com.aio.cine.ImagenesMuestra
import com.aio.cine.PantallaCine
import com.aio.cine.PestanaCine
import com.aio.cine.calendario.CalendarioCine
import com.aio.cine.calendario.FuentesFalsas
import com.aio.cine.calendario.FuentesFalsas.Ep
import com.aio.cine.calendarioDe
import com.aio.datos.MotorCineMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.time.LocalDate
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** El aviso de la serie que está por estrenarse en el Inicio: cuándo sale, cómo se llega con el control y la animación del día. */
class AvisoEstrenoTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }

    private class Prueba(val e: ImageComposeScene, val estado: EstadoAio, val cine: EstadoCine, val d: Despachador) {
        var t = 0L
        fun cuadros(n: Int) = repeat(n) { t += 16_666_667L; e.render(t) }
        fun boton(vararg b: Boton) = b.forEach {
            d.enviar(EventoEntrada(it, TipoEvento.Pulsar, Aparato.Control)); d.enviar(EventoEntrada(it, TipoEvento.Soltar, Aparato.Control)); cuadros(2)
        }

        /** Cuántos puntos naranja hay alrededor de las imágenes de los avisos (y en su «Hoy»). */
        fun naranja(): Int {
            cuadros(1)
            val px = e.render(t).toComposeImageBitmap().toPixelMap(startX = 10, startY = 560, width = 480, height = 200)
            var n = 0
            for (y in 0 until px.height) for (x in 0 until px.width) { val c = px[x, y]; if (c.red > 0.85f && c.green in 0.5f..0.78f && c.blue < 0.35f) n++ }
            return n
        }

        /** La altura del centro de los botones (y de las imágenes de los avisos). */
        fun centroImagenes() = 660f
    }

    private fun probar(calendario: CalendarioCine, estado: EstadoAio = EstadoAio(persistir = false), alto: Int = 810, cuerpo: Prueba.() -> Unit) = enHiloUi {
        val cine = EstadoCine(); val d = Despachador()
        val e = ImageComposeScene(1440, alto, Density(1f)) {
            AppAio(cine = MotorCineMuestra(), abrirEnlace = {}, estado = estado, estadoCine = cine, calendario = calendario, despachador = d)
        }
        try { Prueba(e, estado, cine, d).apply { cuadros(3) }.cuerpo() } finally { e.close() }
    }

    private fun conEpisodio(dia: String, ahora: String) = calendarioDe(FuentesFalsas().serie(1, "tt1", "Serie", Ep(1, 2, dia)), ahora)

    @Test fun conElControlSeLlegaAlAvisoYSeAbreSuFichaEnCine() = probar(conEpisodio("2026-12-22", "2026-12-21T18:00:00Z")) {
        assertEquals(ZonaCarrusel.Juegos, estado.carrusel.zona)
        boton(Boton.Arriba)
        assertEquals(ZonaCarrusel.Juegos, estado.carrusel.zona, "arriba ya no hay nada")
        // está a la izquierda de los botones: ↓ (Jugar), ← (filtro), ←
        boton(Boton.Abajo, Boton.Izquierda, Boton.Izquierda)
        assertEquals(ZonaCarrusel.Aviso, estado.carrusel.zona)
        boton(Boton.Izquierda)
        assertEquals(ZonaCarrusel.Aviso, estado.carrusel.zona, "es lo último de ese lado")
        boton(Boton.Derecha)
        assertEquals(ZonaCarrusel.Acciones to AccionCarrusel.Filtro, estado.carrusel.zona to estado.carrusel.accion, "y de regreso")
        boton(Boton.Izquierda, Boton.B)
        assertEquals(ZonaCarrusel.Juegos, estado.carrusel.zona, "B regresa a los juegos")
        assertFalse(estado.menuPrincipal)
        boton(Boton.Abajo, Boton.Izquierda, Boton.Izquierda, Boton.Arriba)
        assertEquals(ZonaCarrusel.Juegos, estado.carrusel.zona, "y arriba también")
        boton(Boton.Abajo, Boton.Izquierda, Boton.Izquierda, Boton.A)
        assertEquals(Seccion.Cine, estado.seccion)
        val f = cine.arriba as? PantallaCine.Ficha
        assertEquals("tt1" to 2, f?.id to f?.episodio)
        boton(Boton.B)
        assertNull(cine.arriba)
        assertEquals(PestanaCine.Calendario, cine.pestana, "al cerrar la ficha queda el Calendario")
    }

    private fun variasSeries(n: Int) = calendarioDe(
        (1..n).fold(FuentesFalsas()) { f, i -> f.serie(i, "tt$i", "Serie $i", Ep(1, 2, if (i == 1) "2026-12-21" else "2026-12-22")) }, "2026-12-21T18:00:00Z",
    )

    @Test fun conMasDeDosSeriesSalenDosYVerMasLlevaAlCalendario() {
        probar(variasSeries(4)) {
            boton(Boton.Abajo, Boton.Izquierda, Boton.Izquierda)
            assertEquals(1, estado.carrusel.aviso, "se llega a la más cercana a los botones")
            boton(Boton.Izquierda); assertEquals(0, estado.carrusel.aviso)
            boton(Boton.Arriba); assertEquals(VerMasAvisos, estado.carrusel.aviso)
            boton(Boton.Abajo); assertEquals(0, estado.carrusel.aviso)
            boton(Boton.Arriba, Boton.A)
            assertEquals(Seccion.Cine to PestanaCine.Calendario, estado.seccion to cine.pestana)
            assertNull(cine.arriba, "el Calendario, sin ninguna ficha encima")
        }
        // con dos caben todas: sin «Ver más», ↑ regresa a los juegos
        probar(variasSeries(2)) {
            boton(Boton.Abajo, Boton.Izquierda, Boton.Izquierda, Boton.Arriba)
            assertEquals(ZonaCarrusel.Juegos, estado.carrusel.zona)
        }
    }

    @Test fun conElRatonOElDedoTambienSeAbren() = probar(variasSeries(3)) {
        cuadros(30)
        fun clic(x: Float, y: Float) {
            val p = androidx.compose.ui.geometry.Offset(x, y)
            e.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Press, p); cuadros(1)
            e.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Release, p); cuadros(3)
        }
        // la segunda tarjeta
        clic(24f + 216f + 12f + 40f, centroImagenes())
        assertEquals("tt2", (cine.arriba as? PantallaCine.Ficha)?.id)
        assertEquals(Seccion.Cine, estado.seccion)
    }

    @Test fun sinSeriesCercaNoHayAvisoNiAdondeSubir() {
        for (c in listOf(conEpisodio("2026-12-24", "2026-12-21T18:00:00Z"), calendarioDe(FuentesFalsas(), "2026-12-21T18:00:00Z"))) probar(c) {
            boton(Boton.Abajo, Boton.Izquierda, Boton.Izquierda)
            assertEquals(ZonaCarrusel.Acciones, estado.carrusel.zona)
            assertEquals(0, naranja())
        }
    }

    @Test fun elDiaDelEstrenoLaLineaNaranjaDaLaVueltaSoloLaPrimeraVez() {
        val estado = EstadoAio(persistir = false)
        val c = conEpisodio("2026-12-21", "2026-12-21T18:00:00Z")
        probar(c, estado) {
            assertEquals(LocalDate.parse("2026-12-21"), estado.generales.estrenoAnimado, "el día se guarda en cuanto empieza")
            val puntos = (0 until 26).map { cuadros(9); naranja() }
            val completo = puntos.last()
            assertTrue(completo > 700, "termina con el borde completo: $puntos")
            val mitad = puntos[7]
            assertTrue(mitad in 100..(completo * 2 / 3), "a la mitad solo se ve la línea que avanza: $puntos")
        }
        // otra vez el mismo día: el borde completo desde el principio
        probar(c, estado) { cuadros(25); assertTrue(naranja() > 700, "sin animación") }
        // la víspera no hay borde
        probar(conEpisodio("2026-12-22", "2026-12-21T18:00:00Z")) { assertNull(this.estado.generales.estrenoAnimado); assertTrue(naranja() < 400) }
    }

    @Test fun elDiaDeLaAnimacionSeGuardaYUnArchivoViejoNoEstorba() {
        val g = com.aio.app.AjustesGenerales().apply { estrenoAnimado = LocalDate.parse("2026-12-21") }
        val p = Properties().also(g::escribir)
        assertEquals(LocalDate.parse("2026-12-21"), com.aio.app.AjustesGenerales().apply { leer(p) }.estrenoAnimado)
        assertNull(com.aio.app.AjustesGenerales().apply { leer(Properties()) }.estrenoAnimado)
        assertNull(com.aio.app.AjustesGenerales().apply { leer(Properties().apply { setProperty("cine.estrenoAnimado", "ayer") }) }.estrenoAnimado)
    }

    @Test fun conElAvisoApagadoEnConfiguracionElInicioNoLoMuestra() {
        val estado = EstadoAio(persistir = false).apply { generales.cineAvisoEstreno = false }
        probar(conEpisodio("2026-12-21", "2026-12-21T18:00:00Z"), estado) {
            assertEquals(0, naranja(), "sin aviso")
            boton(Boton.Abajo, Boton.Izquierda, Boton.Izquierda)
            assertEquals(ZonaCarrusel.Acciones, this.estado.carrusel.zona, "y no hay adónde ir")
        }
    }

    @Test fun losInterruptoresDeCineSeGuardanYPorDefectoEstanActivados() {
        val nuevo = com.aio.app.AjustesGenerales().apply { leer(Properties()) }
        assertTrue(nuevo.cineVistaPrevia && nuevo.cineAvisoEstreno, "activados de fábrica y con un archivo viejo")
        val g = com.aio.app.AjustesGenerales().apply { cineVistaPrevia = false; cineAvisoEstreno = false }
        val leido = com.aio.app.AjustesGenerales().apply { leer(Properties().also(g::escribir)) }
        assertFalse(leido.cineVistaPrevia || leido.cineAvisoEstreno)
    }

    @Test fun conElPanelDeFiltrosElAvisoNoEstorba() = probar(conEpisodio("2026-12-21", "2026-12-21T18:00:00Z")) {
        boton(Boton.Y)
        assertTrue(estado.carrusel.panelAbierto)
        assertEquals(0, naranja())
    }

    @Test fun capturas() {
        val imagenes = ImagenesMuestra(salida.resolve("muestra"))
        for ((alto, sufijo) in listOf(810 to "", 900 to "-1610")) {
            fun sacar(nombre: String, ahora: String, estado: EstadoAio = EstadoAio(persistir = false), antes: Prueba.() -> Unit) = probar(calendarioConImagenes(imagenes, ahora), estado, alto) {
                repeat(25) { cuadros(1); Thread.sleep(10) }
                antes()
                File(salida, "InicioAviso$nombre$sufijo.png").writeBytes(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes)
            }
            sacar("Hoy", "2026-12-21T18:00:00Z") { cuadros(260) }
            sacar("HoyVuelta", "2026-12-21T18:00:00Z") { cuadros(52) }
            sacar("Enfocado", "2026-12-23T18:00:00Z") { boton(Boton.Abajo, Boton.Izquierda, Boton.Izquierda); cuadros(20) }
            sacar("DosDias", "2026-12-22T18:00:00Z") { cuadros(20) }
        }
    }
}
