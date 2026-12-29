@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.aio.app

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.cine.EstadoCine
import com.aio.datos.MotorMusicaMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.NivelEntrada
import com.aio.entrada.TipoEvento
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.ImagenCandidata
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.ProveedorArte
import com.aio.juegos.TipoImagen
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.MediaType
import com.aio.musica.EstadoMusica
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import com.aio.sistema.VentanasNativas
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Nada deja a AIO sin salida: desde «Cambiar imagen» (o cualquier capa) el menú se abre y se llega a Música, Cine, Juegos y al Inicio.
 * Antes, al elegir otra sección con la página de un juego abierta, la página se quedaba encima y con los botones.
 */
class SalidaDeSeguridadTest {
    private class P(val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val juegos: EstadoJuegos, val motores: MotoresJuegos, val estadoMusica: EstadoMusica) {
        var t = 0L
        fun cuadros(n: Int = 5) = repeat(n) { t += 16_666_667L; e.render(t).close() }
        fun boton(b: Boton, a: Aparato = Aparato.Control) { d.enviar(EventoEntrada(b, TipoEvento.Pulsar, a)); d.enviar(EventoEntrada(b, TipoEvento.Soltar, a)); cuadros() }
        fun tecla(k: Key) { e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown)); e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp)); cuadros() }
        fun atender() {
            val cola = java.awt.Toolkit.getDefaultToolkit().systemEventQueue
            while (cola.peekEvent() != null) (cola.nextEvent as? java.awt.ActiveEvent)?.dispatch()
        }
        fun hasta(que: String, si: () -> Boolean) {
            val limite = System.currentTimeMillis() + 10_000
            while (!si()) { check(System.currentTimeMillis() < limite) { "no llegó: $que" }; atender(); Thread.sleep(5); cuadros(1) }
            cuadros(6)
        }
        val id get() = motores.biblioteca.juegos.first { it.title == "Hades" }.id
        fun cambiarPortada() {
            juegos.abrirFicha(id, listOf(id)); cuadros(8)
            repeat(3) { boton(Boton.Derecha) }; boton(Boton.A)
            // lo que se busca llega de otro hilo
            repeat(60) { atender(); Thread.sleep(5); cuadros(1) }
        }
        /** Del menú abierto (empieza en donde estás) a la entrada [n], contando desde Inicio. */
        fun elegirDelMenu(n: Int) { repeat(12) { boton(Boton.Arriba) }; repeat(n) { boton(Boton.Abajo) }; boton(Boton.A) }
    }

    private val carpeta: File = Files.createTempDirectory("aio-salida").toFile()
    private fun imagen(n: String) = File(carpeta, "$n.png").also { javax.imageio.ImageIO.write(BufferedImage(60, 90, BufferedImage.TYPE_INT_ARGB), "png", it) }.path

    private var falla = false
    @Volatile private var pedidas = 0
    private var espera: CountDownLatch? = null
    private val arte = object : ProveedorArte {
        override fun tanda(juego: Game, tipo: TipoImagen, clave: String, pagina: Int): List<ImagenCandidata> {
            pedidas++
            if (falla) throw IllegalStateException("una respuesta rara")
            return if (pagina > 0) emptyList() else (0 until 4).map { i -> imagen("$tipo$i").let { ImagenCandidata("$tipo$i", it, it, tipo, MediaType.IMAGE, 60, 90, "Steam", local = true) } }
        }
        override fun sirve(c: ImagenCandidata): Boolean { espera?.await(); return true }
    }

    private fun probar(cuerpo: P.() -> Unit): Unit = enHiloUi {
        val motores = MotoresJuegos.crear(false).apply { proveedorArte = arte; fichaEnLinea = true }
        val estado = EstadoAio(persistir = false).apply { motoresDePrueba = motores }
        val juegos = EstadoJuegos(); val d = Despachador(); val em = EstadoMusica()
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(cine = null, abrirEnlace = {}, estado = estado, juegos = juegos, estadoCine = EstadoCine(), musica = MotorMusicaMuestra(), estadoMusica = em, despachador = d)
        }
        try {
            P(e, d, estado, juegos, motores, em).run {
                cuadros()
                hasta("la biblioteca") { motores.biblioteca.cargado }
                for (n in listOf("Hades", "Otro")) motores.biblioteca.agregar(n, Path.of("/tmp/$n.exe"), esJuego = true)
                cuadros()
                cuerpo()
            }
            Unit
        } finally { VentanasNativas.dePrueba = null; e.close() }
    }

    @Test fun desdeCambiarPortadaSeLlegaATodasLasSecciones() = probar {
        for ((n, s) in listOf(2 to Seccion.Musica, 1 to Seccion.Juegos, 0 to Seccion.Inicio)) for (abrir in listOf(Boton.Menu, Boton.Guia)) {
            cambiarPortada()
            boton(abrir)
            assertTrue(estado.menuPrincipal, "$abrir abre el menú sobre «Cambiar imagen»")
            elegirDelMenu(n)
            assertEquals(s, estado.seccion)
            assertNull(juegos.ficha, "la página del juego no se queda encima de $s")
            assertFalse(estado.menuPrincipal)
        }
        // y en Música los botones ya son de Música: Y busca
        boton(Boton.Menu); elegirDelMenu(2)
        boton(Boton.Y)
        assertEquals(com.aio.musica.DestinoMusica.Buscar, estadoMusica.destino)
    }

    @Test fun conElTecladoYEscribiendoTambien() = probar {
        cambiarPortada()
        boton(Boton.Y) // escribe con qué nombre buscar: el teclado en pantalla está abierto
        boton(Boton.Menu)
        assertTrue(estado.menuPrincipal); assertFalse(estado.teclado!!.abierto)
        boton(Boton.B)
        assertFalse(estado.menuPrincipal); assertNotNull(juegos.ficha, "sin elegir nada, se sigue donde se estaba")
        tecla(Key.F10)
        assertTrue(estado.menuPrincipal, "F10")
        tecla(Key.Escape)
        assertFalse(estado.menuPrincipal)
        // Esc cierra un nivel cada vez: el panel, la página y (sin nada más) abre el menú
        tecla(Key.Escape); assertNotNull(juegos.ficha)
        tecla(Key.Escape); assertNull(juegos.ficha)
        tecla(Key.Escape); assertTrue(estado.menuPrincipal)
    }

    @Test fun unaImagenQueFallaNoTrabaLaInterfaz() = probar {
        falla = true
        cambiarPortada()
        assertTrue(pedidas > 0, "se pidieron (y fallaron)")
        cuadros(20)
        boton(Boton.Menu)
        assertTrue(estado.menuPrincipal)
        elegirDelMenu(2)
        assertEquals(Seccion.Musica, estado.seccion); assertNull(juegos.ficha)
    }

    @Test fun buscandoImagenesTambienSeSale() = probar {
        espera = CountDownLatch(1)
        try {
            cambiarPortada()
            boton(Boton.Menu); elegirDelMenu(2)
            assertEquals(Seccion.Musica, estado.seccion); assertNull(juegos.ficha)
        } finally { espera?.countDown() }
    }

    @Test fun laPortadaElegidaSeGuardaAunqueSeSalgaEnseguida() = probar {
        cambiarPortada()
        assertNull(motores.biblioteca.juego(id)?.artwork?.cover)
        // un solo cuadro: todavía se está copiando
        d.enviar(EventoEntrada(Boton.A, TipoEvento.Pulsar, Aparato.Control)); cuadros(1)
        boton(Boton.Menu); elegirDelMenu(2)
        hasta("la portada") { motores.biblioteca.juego(id)?.artwork?.cover != null }
    }

    @Test fun conUnaVentanaDeWindowsAbiertaSeSaleConBYConElMenu() = probar {
        var cerradas = 0
        class V : VentanasNativas.Ventana {
            private val l = CountDownLatch(1)
            override fun mostrar(): File? { l.await(); return null }
            override fun cerrar() { cerradas++; l.countDown() }
        }
        VentanasNativas.dePrueba = { V() }
        cambiarPortada()
        VentanasNativas.archivo("Elige", listOf("png")) {}
        cuadros()
        assertTrue(VentanasNativas.abierta)
        val antes = juegos.ficha
        boton(Boton.B)
        hasta("que se cierre") { !VentanasNativas.abierta }
        assertEquals(1, cerradas); assertEquals(antes, juegos.ficha, "B cerró la ventana, no la página")
        VentanasNativas.archivo("Elige", listOf("png")) {}
        cuadros()
        boton(Boton.Menu)
        assertTrue(estado.menuPrincipal)
        hasta("que se cierre") { !VentanasNativas.abierta }
        assertEquals(2, cerradas)
        elegirDelMenu(2)
        assertEquals(Seccion.Musica, estado.seccion)
    }

    @Test fun unaCapaQueSeComeTodoNoTapaElMenu() = probar {
        // una capa mal hecha: se queda con todos los botones
        d.agregar(NivelEntrada.Encima) { true }
        boton(Boton.Menu)
        assertTrue(estado.menuPrincipal)
        boton(Boton.Menu)
        assertFalse(estado.menuPrincipal)
    }

    @Test fun loQueCambiaDetrasNoLeQuitaLosBotonesAlMenu() = probar {
        boton(Boton.Menu)
        // una pantalla de atrás se registra después (cambió su contenido): el menú sigue recibiendo los botones
        d.agregar { true }
        elegirDelMenu(1)
        assertEquals(Seccion.Juegos, estado.seccion); assertFalse(estado.menuPrincipal)
    }

    @Test fun lasGuiasYLasNovedadesNoTapanElMenu() = probar {
        estado.guias.habilitadas = true
        estado.guias.anclas["x"] = androidx.compose.ui.geometry.Rect(0f, 0f, 50f, 50f)
        assertTrue(estado.guias.pedir(com.aio.guias.Guia("prueba", listOf(com.aio.guias.PasoGuia("x", "Uno", "Dos")))))
        cuadros()
        boton(Boton.Menu)
        assertTrue(estado.menuPrincipal); assertNull(estado.guias.actual)
        assertFalse(estado.guias.vista("prueba"), "abrir el menú no la da por vista")
    }

    @Test fun unJuegoQueYaNoEstaNoDejaLaPantallaSinBotones() = probar {
        estado.irASeccion(Seccion.Juegos, juegos); juegos.pestana = PestanaJuegos.Biblioteca
        juegos.ficha = "ya-no-esta"
        cuadros()
        assertNull(juegos.ficha)
    }

    @Test fun loEscritoEnEditarDatosSigueAhiAlRegresar() {
        val a = com.aio.datos.MuestraFicha.ficha.editables
        val x = a.copy(nombre = "Otro nombre")
        com.aio.juegos.BorradoresFicha.anotar(a, x)
        assertEquals(x, com.aio.juegos.BorradoresFicha.de(a))
        com.aio.juegos.BorradoresFicha.olvidar(a)
        assertEquals(a, com.aio.juegos.BorradoresFicha.de(a))
    }
}
