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

        /** Los puntos encendidos del margen naranja: dónde están (sin contar las letras de adentro). [desde] y [alto]: la tarjeta. */
        fun encendidos(desde: Int = 545, alto: Int = 174): List<Pair<Int, Int>> {
            cuadros(1)
            val px = e.render(t).toComposeImageBitmap().toPixelMap(startX = 46, startY = desde, width = 612, height = alto)
            return buildList {
                for (y in 0 until px.height) for (x in 0 until px.width) if (x < 8 || x > px.width - 9 || y < 7 || y > px.height - 8) { val c = px[x, y]; if (c.red > 0.8f && c.green in 0.45f..0.95f && c.blue < 0.8f && c.red - c.blue > 0.15f) add(x to y) }
            }
        }
        fun naranja() = encendidos().size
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
        assertEquals(ZonaCarrusel.Juegos, estado.carrusel.zona, "y arriba de la primera también")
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
            boton(Boton.Arriba); assertEquals(0, estado.carrusel.aviso)
            boton(Boton.Abajo); assertEquals(1, estado.carrusel.aviso)
            boton(Boton.Abajo); assertEquals(VerMasAvisos, estado.carrusel.aviso)
            boton(Boton.Arriba); assertEquals(1, estado.carrusel.aviso)
            boton(Boton.Abajo, Boton.A)
            assertEquals(Seccion.Cine to PestanaCine.Calendario, estado.seccion to cine.pestana)
            assertNull(cine.arriba, "el Calendario, sin ninguna ficha encima")
        }
        // con dos caben todas: sin «Ver más», ↑ sale por la primera
        probar(variasSeries(2)) {
            boton(Boton.Abajo, Boton.Izquierda, Boton.Izquierda, Boton.Arriba, Boton.Arriba)
            assertEquals(ZonaCarrusel.Juegos, estado.carrusel.zona)
            // ↓ en la última se queda ahí, como en los botones
            boton(Boton.Abajo, Boton.Izquierda, Boton.Izquierda, Boton.Abajo)
            assertEquals(Seccion.Inicio, estado.seccion); assertEquals(1, estado.carrusel.aviso)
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
        clic(200f, 580f)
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

    @Test fun elMargenNaranjaSeVeAlEntrarYSuHazDaLaVueltaSinDetenerse() {
        val c = conEpisodio("2026-12-22", "2026-12-21T18:00:00Z")
        probar(c) {
            cuadros(40)
            // sin tocar nada: el haz pasa por los cuatro lados
            val vuelta = (0 until 24).map { cuadros(6); encendidos() }
            assertTrue(vuelta.all { it.size > 250 }, "siempre se ve: ${vuelta.map { it.size }}")
            // hacia dónde está lo más encendido en cada momento
            val centros = vuelta.map { p -> p.map { it.first }.average() to p.map { it.second }.average() }
            assertTrue(centros.minOf { it.first } < 230 && centros.maxOf { it.first } > 380, "va de un lado al otro: $centros")
            assertTrue(centros.minOf { it.second } < 70 && centros.maxOf { it.second } > 100, "y de arriba abajo: $centros")
            // otro momento, otro lugar: no se queda quieto ni da saltos de medio marco
            assertTrue(centros.zipWithNext().all { (x, y) -> x != y })
        }
    }

    @Test fun conLasAnimacionesReducidasElMargenSeQuedaQuieto() = enHiloUi {
        val l = com.aio.cine.calendario.avisosDeEstreno(conEpisodio("2026-12-22", "2026-12-21T18:00:00Z").datos.estrenos, java.time.Instant.parse("2026-12-21T18:00:00Z"))
        val e = ImageComposeScene(700, 260, Density(1f)) {
            androidx.compose.runtime.CompositionLocalProvider(com.aio.ui.LocalAnimacionesVivas provides false) { com.aio.ui.ConEstiloBase { AvisosEstreno(AvisoInicio(l), 0) } }
        }
        try {
            var t = 0L
            repeat(60) { t += 16_666_667L; e.render(t) }
            fun foto() = e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes
            val antes = foto(); t += 700_000_000L
            assertTrue(antes.contentEquals(foto()), "nada se mueve")
            assertFalse(e.hasInvalidations(), "ni pide cuadros")
        } finally { e.close() }
    }

    @Test fun lasTarjetasMidenLoDelDisenoYNoTapanLosBotones() = enHiloUi {
        // 810 × 230 de una pantalla de 1920, en cualquier tamaño de ventana
        for ((ancho, alto) in listOf(1920 to 1080, 2560 to 1600, 1280 to 720)) {
            val registro = com.aio.ui.RegistroMedidas()
            val e = ImageComposeScene(ancho, alto, Density(1f)) {
                androidx.compose.runtime.CompositionLocalProvider(com.aio.ui.LocalRegistroMedidas provides registro) {
                    AppAio(cine = MotorCineMuestra(), abrirEnlace = {}, estado = EstadoAio(persistir = false), calendario = variasSeries(3))
                }
            }
            try {
                var t = 0L; repeat(40) { t += 16_666_667L; e.render(t) }
                val f = ancho / 1920f
                val avisos = registro.todas().filter { it.valor == "aviso" }
                assertEquals(2, avisos.size, "dos a lo más")
                for (a in avisos) { assertEquals(810f * f, a.ancho, 3f); assertEquals(230f * f, a.alto, 3f) }
                val orilla = avisos.maxOf { it.x + it.ancho }
                val jugar = registro.todas().first { it.valor == "Jugar" }
                assertTrue(jugar.x > orilla, "$ancho: los botones quedan a la derecha ($orilla, ${jugar.x})")
                assertTrue(registro.todas().any { it.valor == "Ver más · calendario" })
            } finally { e.close() }
        }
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
            sacar("Enfocado", "2026-12-23T18:00:00Z") { boton(Boton.Abajo, Boton.Izquierda, Boton.Izquierda); cuadros(60) }
            sacar("DosDias", "2026-12-22T18:00:00Z") { cuadros(20) }
        }
    }
}
