package com.aio.cine

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.Encima
import com.aio.app.EstadoAio
import com.aio.datos.MotorCineMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.prueba.enHiloUi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Configuración › Cine con el control: los 60 FPS, las filas del motor y sus paneles. */
class AjustesCineTest {
    private class Prueba(val motor: MotorCineMuestra, val estado: EstadoAio, val motores: com.aio.app.MotoresJuegos, val d: Despachador, val escena: ImageComposeScene, val registro: com.aio.ui.RegistroMedidas) {
        val p get() = motores.preferencias
        fun pintar() { escena.render(0); escena.render(0) }

        fun boton(b: Boton) {
            d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control))
            d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control))
            pintar()
        }

        /** Enfoca [clave] en [pagina] y pulsa A. */
        fun elegir(pagina: PaginaCine, clave: String) {
            estado.ajustes.abrirCine(pagina, clave)
            pintar()
            assertEquals(clave, estado.ajustes.claveEnfocada.clave)
            boton(Boton.A)
        }
    }

    private fun probar(cuerpo: Prueba.() -> Unit) = enHiloUi {
        val motor = MotorCineMuestra()
        val motores = com.aio.app.MotoresJuegos.crear(false)
        val estado = EstadoAio(persistir = false).apply { motoresDePrueba = motores; abrirConfiguracionCine() }
        val d = Despachador()
        val registro = com.aio.ui.RegistroMedidas()
        val escena = ImageComposeScene(1440, 810, Density(1f)) {
            androidx.compose.runtime.CompositionLocalProvider(com.aio.ui.LocalRegistroMedidas provides registro) { AppAio(cine = motor, abrirEnlace = {}, estado = estado, despachador = d) }
        }
        try {
            Prueba(motor, estado, motores, d, escena, registro).run { repeat(30) { escena.render(0) }; cuerpo() }
        } finally { escena.close() }
    }

    @Test fun elMenuDeCineEsElDeLaIlustracion() {
        assertEquals(listOf("Multimedia", "Servicios", "Personalización", "Sistema"), PaginaCine.entries.mapNotNull { it.grupo })
        assertEquals(10, PaginaCine.Reproduccion.hijas.size)
        assertEquals(PaginaCine.Reproductor, PaginaCine.Reproduccion.hijas.first())
        assertEquals(PaginaCine.VistaPrevia, PaginaCine.Diseno.hijas.last())
    }

    @Test fun losSesentaFpsSeGuardan() = probar {
        elegir(PaginaCine.SesentaFps, "ls:auto")
        assertTrue(p.losslessCineAlEmpezar)
        estado.ajustes.abrirCine(PaginaCine.SesentaFps, "ls:destino"); pintar()
        boton(Boton.Derecha)
        assertTrue(p.losslessCineTriple)
        boton(Boton.Izquierda)
        assertFalse(p.losslessCineTriple)
        elegir(PaginaCine.SesentaFps, "ls:probar")
        assertTrue("videoDePrueba" in motor.pedidos)
        assertEquals(Encima.Nada, estado.encima, "el video de prueba se ve en Cine")
    }

    @Test fun laTipografiaSeEligeDeLaLista() = probar {
        elegir(PaginaCine.Subtitulos, "fuente")
        // el panel tiene su propio enfoque: empieza en la elegida
        boton(Boton.Abajo)
        boton(Boton.A)
        assertEquals(1, motor.tipografia)
        assertTrue(estado.ajustes.paneles.isEmpty(), "al elegir se cierra")
        // y sin abrirla, con ← →
        boton(Boton.Derecha)
        assertEquals(2, motor.tipografia)
        // la cruceta vuelve a la lista
        boton(Boton.Abajo)
        boton(Boton.A)
        assertTrue(motor.negrita)
    }

    @Test fun bCierraElPanelSinSalirDeConfiguracion() = probar {
        elegir(PaginaCine.Subtitulos, "borrar")
        boton(Boton.B)
        assertEquals(Encima.Configuracion, estado.encima)
        assertTrue("restablecer" !in motor.pedidos)
        boton(Boton.B)
        assertEquals(Encima.Nada, estado.encima, "sin panel, B sale")
    }

    @Test fun confirmarRestablecer() = probar {
        elegir(PaginaCine.Subtitulos, "borrar")
        boton(Boton.Abajo) // de «Cancelar» a «Restablecer»
        boton(Boton.A)
        assertTrue("restablecer" in motor.pedidos, "${motor.pedidos}")
    }

    @Test fun aSobreUnCatalogoLoEnciendeSinMenu() = probar {
        val primero = motor.ordenCatalogos.first()
        elegir(PaginaCine.Catalogos, "cat:$primero")
        assertTrue(estado.ajustes.paneles.isEmpty(), "no se despliega nada")
        assertFalse(primero in motor.catalogosActivos)
        boton(Boton.A)
        assertTrue(primero in motor.catalogosActivos)
        // las demás opciones, en X
        boton(Boton.X)
        assertEquals(1, estado.ajustes.paneles.size)
        assertEquals(listOf("bajar", "nombre"), estado.ajustes.gruposDelPanel().flatMap { it.filas }.map { it.clave })
        boton(Boton.A)
        assertEquals(primero, motor.ordenCatalogos[1])
        boton(Boton.B)
        assertEquals("cat:$primero", estado.ajustes.claveEnfocada.clave, "el enfoque sigue al catálogo que se movió")
    }

    private fun Prueba.evento(b: Boton, t: TipoEvento, a: Aparato = Aparato.Control, alt: Boolean = false) { d.enviar(EventoEntrada(b, t, a, alt)); pintar() }
    private fun Prueba.titulos() = estado.ajustes.filas.filter { it.pagina == estado.ajustes.claveEnfocada.pagina && it.fila is FilaElemento }.map { it.fila.titulo }

    @Test fun aSostenidaLevantaUnComplementoYLaCrucetaLoLleva() = probar {
        val urls = motor.urls()
        estado.ajustes.abrirCine(PaginaCine.Complementos, "inst:${urls[0]}"); pintar()
        evento(Boton.A, TipoEvento.Pulsar)
        evento(Boton.Abajo, TipoEvento.Pulsar); evento(Boton.Abajo, TipoEvento.Soltar)
        evento(Boton.Abajo, TipoEvento.Pulsar); evento(Boton.Abajo, TipoEvento.Repetir); evento(Boton.Abajo, TipoEvento.Soltar)
        assertEquals("Cinemeta", titulos()[3], "se ve en su lugar nuevo antes de soltar")
        assertEquals(urls, motor.urls(), "pero aún no se guarda")
        evento(Boton.A, TipoEvento.Soltar)
        assertTrue("mover:0:3" in motor.pedidos, "${motor.pedidos}")
        assertEquals(urls[0], motor.urls()[3])
        assertTrue(motor.pedidos.none { it.startsWith("activar") }, "soltar A no lo enciende ni lo apaga")
        assertEquals("inst:${urls[0]}", estado.ajustes.claveEnfocada.clave)
        // B lo regresa, y soltar A después no hace nada
        evento(Boton.A, TipoEvento.Pulsar); evento(Boton.Arriba, TipoEvento.Pulsar); evento(Boton.B, TipoEvento.Pulsar)
        assertEquals(null, estado.ajustes.llevando)
        evento(Boton.B, TipoEvento.Soltar); evento(Boton.A, TipoEvento.Soltar)
        assertEquals(urls[0], motor.urls()[3])
        assertEquals(Encima.Configuracion, estado.encima)
        assertTrue(motor.pedidos.none { it.startsWith("activar") })
        // un toque sí alterna
        boton(Boton.A)
        assertTrue("activar:${urls[0]}:false" in motor.pedidos)
    }

    @Test fun aSostenidaSinMoverTambienLevanta() = probar {
        estado.ajustes.abrirCine(PaginaCine.Complementos, "inst:${motor.urls()[1]}"); pintar()
        evento(Boton.A, TipoEvento.Pulsar)
        Thread.sleep(com.aio.entrada.SostenerA.Levantar + 30)
        estado.ajustes.levantarSiSigue()
        assertTrue(estado.ajustes.llevando != null)
        evento(Boton.A, TipoEvento.Soltar)
        assertTrue(motor.pedidos.none { it.startsWith("mover") || it.startsWith("activar") })
    }

    @Test fun conElTecladoAltYFlechas() = probar {
        val urls = motor.urls()
        estado.ajustes.abrirCine(PaginaCine.Complementos, "inst:${urls[1]}"); pintar()
        evento(Boton.Arriba, TipoEvento.Pulsar, Aparato.Teclado, alt = true)
        assertEquals(listOf(urls[1], urls[0]), motor.urls().take(2))
        evento(Boton.Abajo, TipoEvento.Pulsar, Aparato.Teclado, alt = true)
        assertEquals(urls, motor.urls())
    }

    @Test fun seArrastranConElMouse() = probar {
        val urls = motor.urls()
        estado.ajustes.abrirCine(PaginaCine.Complementos, "inst:${urls[0]}"); pintar(); pintar()
        // las filas miden 58.5: se toma la primera y se lleva dos lugares abajo
        val y = filaEnPantalla("Cinemeta")
        raton(androidx.compose.ui.input.pointer.PointerEventType.Press, y, true)
        for (k in 1..12) raton(androidx.compose.ui.input.pointer.PointerEventType.Move, y + k * 10f, true)
        assertEquals(true, estado.ajustes.llevando?.mouse)
        assertEquals("Cinemeta", titulos()[2], "se abre el hueco donde caería")
        raton(androidx.compose.ui.input.pointer.PointerEventType.Release, y + 120f, false)
        assertEquals(urls[0], motor.urls()[2])
        assertTrue(motor.pedidos.none { it.startsWith("activar") }, "arrastrar no es un clic")
        // y un clic sin moverse sí lo alterna
        raton(androidx.compose.ui.input.pointer.PointerEventType.Press, y, true); raton(androidx.compose.ui.input.pointer.PointerEventType.Release, y, false)
        assertEquals(1, motor.pedidos.count { it.startsWith("activar") }, "${motor.pedidos}")
    }

    private fun Prueba.raton(t: androidx.compose.ui.input.pointer.PointerEventType, y: Float, abajo: Boolean) {
        escena.sendPointerEvent(t, androidx.compose.ui.geometry.Offset(500f, y), buttons = androidx.compose.ui.input.pointer.PointerButtons(isPrimaryPressed = abajo), button = androidx.compose.ui.input.pointer.PointerButton.Primary)
        pintar()
    }

    /** El centro de la fila [titulo] en la lista (no en la ayuda de la derecha), medido en lo dibujado. */
    private fun Prueba.filaEnPantalla(titulo: String): Float = registro.todas().filter { it.valor == titulo && it.x < 700f && it.y > 100f }.minOf { it.y + it.alto / 2 }

    @Test fun carpetasTodosYActivasArriba() = probar {
        val clave = "https://plataformas.example/manifest.json/Netflix"
        // la carpeta empieza cerrada: → la abre y ← la cierra
        estado.ajustes.abrirCine(PaginaCine.Catalogos, "carp:$clave"); pintar()
        assertFalse("Populares · Películas" in titulos())
        boton(Boton.Derecha)
        assertTrue("Populares · Películas" in titulos(), "${titulos()}")
        val netflix = estado.ajustes.enfocada!!.fila as FilaElemento
        assertTrue(netflix.parcial); assertEquals("2 de 4", netflix.valor)
        boton(Boton.A)
        assertEquals(6, motor.catalogosActivos.size, "la carpeta entera se enciende")
        boton(Boton.A)
        assertEquals(2, motor.catalogosActivos.size, "y se apaga")
        // con la carpeta levantada, lo de adentro va con ella
        evento(Boton.A, TipoEvento.Pulsar); evento(Boton.Abajo, TipoEvento.Pulsar); evento(Boton.A, TipoEvento.Soltar)
        assertEquals(listOf("dnp", "dnp", "dnp", "dnp", "nfx"), motor.ordenCatalogos.drop(2).take(5).map { it.substringBefore('.') })
        elegir(PaginaCine.Catalogos, "todos:si")
        assertEquals(motor.ordenCatalogos.size, motor.catalogosActivos.size)
        elegir(PaginaCine.Catalogos, "todos:no")
        assertEquals(0, motor.catalogosActivos.size)
        val dos = listOf(motor.ordenCatalogos[9], motor.ordenCatalogos[4])
        val demas = motor.ordenCatalogos - dos.toSet()
        dos.forEach { c -> estado.ajustes.contenido(PaginaCine.Catalogos); motor.estadoCatalogos.porComplemento = false; pintar(); elegir(PaginaCine.Catalogos, "cat:$c") }
        elegir(PaginaCine.Catalogos, "arriba")
        assertEquals(dos.reversed() + demas, motor.ordenCatalogos, "las activas primero, sin cambiar el orden entre ellas")
    }

    @Test fun losComplementosSinNadaDicenPorQue() = probar {
        estado.ajustes.abrirCine(PaginaCine.Catalogos); pintar()
        val f = estado.ajustes.filas.first { it.clave.clave == "sin:https://anime-kitsu.strem.fun/manifest.json" }.fila
        assertTrue("desactivado" in f.explicacion)
    }

    @Test fun unTextoSeEscribeYSeGuarda() = probar {
        elegir(PaginaCine.Subtitulos, "nombre")
        val panel = estado.ajustes.paneles.last()
        assertEquals("campo", estado.ajustes.focoDelPanel()?.clave)
        panel.borrador = "Mi catálogo"; pintar()
        boton(Boton.Abajo); boton(Boton.A)
        assertEquals("Mi catálogo", motor.nombreCatalogo)
        assertTrue(estado.ajustes.paneles.isEmpty())
    }
}
