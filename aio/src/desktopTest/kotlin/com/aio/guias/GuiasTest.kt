@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.guias

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.cine.EstadoCine
import com.aio.cine.FilasFicha
import com.aio.cine.ImagenesMuestra
import com.aio.cine.PantallaCine
import com.aio.cine.reproductor.CalidadFuente
import com.aio.cine.reproductor.EleccionCine
import com.aio.configuracion.PaginaAjustes
import com.aio.datos.MotorCineMuestra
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
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Las guías de primera vez: el motor (pasos, anclas, lo ya visto) y la de Cine sobre los botones de verdad. */
class GuiasTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }

    // ───────────── El motor ─────────────

    private var vistas = emptySet<String>()
    private fun motor() = EstadoGuias({ vistas }) { vistas = it }
    private val guia = Guia("g", listOf(PasoGuia("a", "A", "a"), PasoGuia("b", "B", "b"), PasoGuia(null, "Fin", "fin")))
    private val aqui = Rect(10f, 10f, 50f, 30f)

    @Test fun recorreSusPasosYSaleUnaSolaVez() {
        val g = motor().apply { anclas["a"] = aqui; anclas["b"] = aqui }
        assertTrue(g.pedir(guia)); assertEquals("A", g.pasoActual?.titulo)
        assertFalse(g.pedir(Guia("otra", guia.pasos)), "una a la vez")
        g.siguiente(); g.siguiente(); assertEquals("Fin", g.pasoActual?.titulo); assertTrue(vistas.isEmpty())
        g.siguiente(); assertNull(g.actual); assertEquals(setOf("g"), vistas)
        assertFalse(g.pedir(guia), "ya se vio")
        g.reiniciar(); assertTrue(g.pedir(guia), "«Ver guía de nuevo»")
        g.cerrar(); assertEquals(setOf("g"), vistas, "omitirla también cuenta")
    }

    @Test fun sinLosBotonesNoEstorba() {
        val g = motor()
        assertFalse(g.pedir(guia), "nada que señalar"); assertTrue(vistas.isEmpty(), "y se intenta la próxima vez")
        g.ventana = Rect(0f, 0f, 100f, 100f)
        g.anclas["a"] = Rect(10f, 90f, 50f, 130f)
        assertFalse(g.pedir(guia), "se sale de la ventana")
        g.anclas["b"] = aqui
        assertTrue(g.pedir(guia)); assertEquals(listOf("B", "Fin"), g.actual!!.pasos.map { it.titulo }, "solo los pasos que se ven")
        g.retirar("g"); assertNull(g.actual); assertTrue(vistas.isEmpty(), "salir de la pantalla no la da por vista")
        g.habilitadas = false; assertFalse(g.pedir(guia))
    }

    @Test fun losTextosDicenLoQueHayConfigurado() {
        fun plano(t: String) = conNegritas(t).text
        val g = Guias.fichaCine(EleccionCine(automatica = false).objetivos, automatica = false)
        assertEquals("Aquí puedes reproducir de manera rápida en 4K Latino y 1080p Latino, y en configuraciones puedes modificarlo.", plano(g.pasos[0].texto))
        assertEquals(listOf("4K Latino", "1080p Latino"), conNegritas(g.pasos[0].texto).let { a -> a.spanStyles.map { a.text.substring(it.start, it.end) } })
        assertEquals("Desde aquí puedes ver todas las fuentes disponibles y elegir la que prefieras.", plano(g.pasos[1].texto))
        assertTrue("Puedes volver a ver esta guía cuando quieras en Configuración › Ayuda" in plano(g.pasos[2].texto)); assertEquals("¡Listo!", g.pasos[2].titulo)
        val otra = Guias.fichaCine(EleccionCine(calidades = listOf(CalidadFuente.entries.first { it.nombre == "1080p" }, CalidadFuente.entries.first { it.nombre == "720p" }), audio = "en").objetivos, automatica = true)
        assertEquals("Aquí puedes reproducir de manera rápida en 1080p Inglés y 720p Inglés, y en configuraciones puedes modificarlo.", plano(otra.pasos[0].texto))
        assertTrue(plano(otra.pasos[1].texto).startsWith("Desde aquí puedes ver todas las fuentes disponibles y elegir la que prefieras."))
    }

    // ───────────── En Cine ─────────────

    private class Prueba(val e: ImageComposeScene, val estado: EstadoAio, val cine: EstadoCine, val motor: MotorCineMuestra, val d: Despachador, val registro: RegistroMedidas) {
        var t = 0L
        val g get() = estado.guias
        fun cuadros(n: Int) = repeat(n) { t += 16_666_667L; e.render(t) }
        fun boton(vararg b: Boton) = b.forEach { d.enviar(EventoEntrada(it, TipoEvento.Pulsar, Aparato.Control)); d.enviar(EventoEntrada(it, TipoEvento.Soltar, Aparato.Control)); cuadros(3) }
        fun clic(p: Offset) { e.sendPointerEvent(PointerEventType.Move, p); e.sendPointerEvent(PointerEventType.Press, p, button = PointerButton.Primary); e.sendPointerEvent(PointerEventType.Release, p, button = PointerButton.Primary); cuadros(3) }
        fun caja(n: String) = registro.todas().firstOrNull { it.valor == n }?.let { Rect(it.x, it.y, it.x + it.ancho, it.y + it.alto) }
        fun abrir(serie: Boolean = false) { cine.abrirFicha(if (serie) MuestraCine.inicio.seguirViendo.first { it.titulo.esSerie }.titulo else MuestraCine.inicio.filas.flatMap { it.titulos }.first { !it.esSerie }); cuadros(70) }
    }

    private fun probar(ancho: Int = 1440, alto: Int = 810, estado: EstadoAio = EstadoAio(persistir = false), imagenes: ImagenesMuestra? = null, cuerpo: Prueba.() -> Unit) = enHiloUi {
        estado.guias.habilitadas = true; estado.seccion = Seccion.Cine
        val cine = EstadoCine(); val d = Despachador(); val registro = RegistroMedidas()
        val motor = if (imagenes == null) MotorCineMuestra() else MotorCineMuestra(imagenes)
        val e = ImageComposeScene(ancho, alto, Density(1f)) { CompositionLocalProvider(LocalRegistroMedidas provides registro) { AppAio(cine = motor, abrirEnlace = {}, estado = estado, estadoCine = cine, despachador = d) } }
        try { Prueba(e, estado, cine, motor, d, registro).apply { cuadros(4) }.cuerpo() } finally { e.close() }
    }

    @Test fun saleLaPrimeraVezQueSeEntraAUnTituloYNoVuelveASalir() = probar {
        assertNull(g.actual, "en el Inicio de Cine, no")
        abrir()
        assertEquals("Reproducción rápida", g.pasoActual?.titulo)
        val antes = motor.pedidos.size
        boton(Boton.Abajo, Boton.X, Boton.Derecha, Boton.RT)
        assertEquals("Reproducción rápida", g.pasoActual?.titulo, "mientras tanto nada más se mueve"); assertFalse(estado.menuPrincipal)
        boton(Boton.A); assertEquals("Reproducir", g.pasoActual?.titulo)
        boton(Boton.A); assertEquals("¡Listo!", g.pasoActual?.titulo)
        boton(Boton.A); assertNull(g.actual)
        assertEquals(antes, motor.pedidos.size, "A en la guía no reproduce"); assertTrue(cine.arriba is PantallaCine.Ficha)
        assertEquals(setOf(Guias.FichaCine), estado.generales.guiasVistas)
        boton(Boton.B); abrir(serie = true); assertNull(g.actual, "una sola vez")
        // Configuración › Ayuda › «Ver guía de nuevo»
        boton(Boton.B)
        estado.abrirConfiguracion(PaginaAjustes.Ayuda, ajuste = "verGuia"); cuadros(30); boton(Boton.A)
        assertTrue(estado.generales.guiasVistas.isEmpty())
        boton(Boton.B); abrir(); assertEquals(Guias.FichaCine, g.actual?.id)
    }

    @Test fun laDelInicioSenalaLasPestanasYElFiltroEnLosDosTemas() {
        for (tema in com.aio.inicio.TemaInicio.entries) probar(estado = EstadoAio(persistir = false).apply { generales.temaInicio = tema }) {
            assertNull(g.actual)
            estado.seccion = Seccion.Inicio; cuadros(70)
            assertEquals(Guias.InicioJuegos, g.actual?.id, "$tema"); assertEquals("Muévete con LB y RB", g.pasoActual?.titulo)
            cuadros(35); File(salida, "Guia_Inicio_$tema.png").writeBytes(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes)
            boton(Boton.RB); assertEquals(Seccion.Inicio, estado.seccion, "mientras tanto nada más se mueve")
            boton(Boton.A); assertEquals("Solo los instalados", g.pasoActual?.titulo)
            assertTrue(g.anclas.getValue(Guias.AnclaFiltro).width > 60f, "el botón dice «Instalados»")
            boton(Boton.A); assertNull(g.actual); assertTrue(g.vista(Guias.InicioJuegos))
            boton(Boton.RB, Boton.LB); cuadros(70); assertNull(g.actual, "una sola vez")
        }
    }

    @Test fun laDeBuscarSenalaElTecladoYLosFiltros() = probar {
        cine.pestana = com.aio.cine.PestanaCine.Buscar; cuadros(70)
        assertEquals(Guias.AnclaTeclado, g.pasoActual?.ancla)
        cuadros(35); File(salida, "Guia_CineBuscar.png").writeBytes(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        boton(Boton.A); assertEquals(Guias.AnclaFiltrosCine, g.pasoActual?.ancla)
        boton(Boton.A); assertNull(g.actual); assertTrue(g.vista(Guias.BuscarCine))
        assertEquals("", cine.busqueda, "A en la guía no escribe")
    }

    @Test fun bLaOmiteYSoloCierraLaGuia() = probar {
        abrir(serie = true); boton(Boton.B)
        assertNull(g.actual); assertTrue(cine.arriba is PantallaCine.Ficha, "la ficha sigue abierta"); assertTrue(g.vista(Guias.FichaCine))
    }

    @Test fun conElRatonOElDedoSeTocaElControlOLaBurbuja() = probar {
        abrir()
        val antes = motor.pedidos.size
        clic(Offset(1300f, 300f)); assertEquals("Reproducción rápida", g.pasoActual?.titulo, "afuera no hace nada")
        clic(g.anclas.getValue(Guias.AnclaRapidos).center); assertEquals("Reproducir", g.pasoActual?.titulo)
        clic(caja("burbujaGuia")!!.center); assertEquals("¡Listo!", g.pasoActual?.titulo)
        clic(registro.todas().last { it.valor == "Entendido" && it.y < 600 }.let { Offset(it.x + 5, it.y + 5) }); assertNull(g.actual)
        assertEquals(antes, motor.pedidos.size, "ninguno llegó a los botones de la película")
    }

    @Test fun elRecorteYLaBurbujaCaenEnSuLugarEnCualquierVentana() {
        for ((w, h) in listOf(1920 to 1080, 2560 to 1600, 1280 to 720, 2560 to 1080, 1280 to 800)) for (grande in listOf(false, true)) probar(w, h, EstadoAio(persistir = false).apply { generales.textoGrande = grande }) {
            abrir(serie = w % 3 == 0)
            for (ancla in listOf(Guias.AnclaRapidos, Guias.AnclaReproducir)) {
                assertEquals(ancla, g.pasoActual?.ancla, "$w×$h")
                cuadros(30)
                val r = g.anclas.getValue(ancla)
                // de verdad es el botón
                val adentro = registro.todas().filter { r.contains(Offset(it.x + it.ancho / 2, it.y + it.alto / 2)) }.map { it.valor }
                assertTrue(if (ancla == Guias.AnclaRapidos) adentro.containsAll(listOf("4K Latino", "1080p Latino")) else adentro.any { it.startsWith("Reproducir") || it.startsWith("Reanudar") || it.startsWith("Siguiente") }, "$w×$h $ancla: $r tiene $adentro")
                val b = caja("burbujaGuia")!!
                assertTrue(b.left >= 0 && b.top >= 0 && b.right <= w && b.bottom <= h, "$w×$h: la burbuja cabe: $b")
                assertFalse(b.overlaps(r), "$w×$h: y no tapa lo que señala")
                boton(Boton.A)
            }
            val c = caja("cierreGuia")!!
            assertTrue(abs(c.center.x - w / 2f) < 2f && c.top >= 0 && c.bottom <= h, "$c")
        }
    }

    @Test fun loSenaladoQuedaClaroYLoDemasOscuro() = probar {
        abrir(); cuadros(20)
        val p = g.anclas.getValue(Guias.AnclaReproducir).let { Offset(it.left + it.width * 0.1f, it.center.y) }
        fun brillo(): Float = e.render(t).toComposeImageBitmap().toPixelMap()[p.x.toInt(), p.y.toInt()].let { it.red + it.green + it.blue }
        val tapado = brillo()
        boton(Boton.A); cuadros(30)
        val senalado = brillo()
        assertTrue(senalado > tapado * 3, "Reproducir pasa de $tapado a $senalado al señalarlo")
    }

    @Test fun capturas() {
        val imagenes = ImagenesMuestra(salida.resolve("muestra"))
        for ((alto, s) in listOf(810 to "", 900 to "-1610")) probar(alto = alto, imagenes = imagenes) {
            abrir(serie = alto == 900)
            repeat(20) { cuadros(1); Thread.sleep(10) }
            for (n in 1..3) { cuadros(35); File(salida, "Guia_Paso$n$s.png").writeBytes(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes); boton(Boton.A) }
        }
    }
}
