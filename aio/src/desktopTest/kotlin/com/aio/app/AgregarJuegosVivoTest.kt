@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.aio.app

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import com.aio.cine.EstadoCine
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.ImagenCandidata
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.ProveedorArte
import com.aio.juegos.ProveedorArteReal
import com.aio.juegos.TipoImagen
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.MediaType
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import org.jetbrains.skia.EncodedImageFormat
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** «Agregar juegos» de principio a fin: elegir el ejecutable, corregir el nombre, escoger las imágenes y agregarlo. */
class AgregarJuegosVivoTest {
    private val carpeta: File = Files.createTempDirectory("aio-agregar-vivo").toFile()

    private fun imagen(nombre: String, w: Int, h: Int, matiz: Float): String = File(carpeta, "$nombre.png").also { f ->
        if (f.isFile) return@also
        val b = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB); val g = b.createGraphics()
        g.paint = java.awt.GradientPaint(0f, 0f, Color.getHSBColor(matiz, 0.7f, 0.8f), w.toFloat(), h.toFloat(), Color.getHSBColor(matiz + 0.15f, 0.8f, 0.3f)); g.fillRect(0, 0, w, h)
        g.paint = Color(255, 255, 255, 60); repeat(9) { i -> g.fillOval(w * i / 9, h * ((i * 5) % 9) / 9, w / 5, w / 5) }; g.dispose()
        javax.imageio.ImageIO.write(b, "png", f)
    }.path

    /** 14 imágenes de cada tipo para «Celeste»; de lo demás, nada. [tardaMs]: cada una. */
    private inner class Tiendas(val tardaMs: Long = 0) : ProveedorArte {
        val nombres = java.util.Collections.synchronizedList(mutableListOf<String>())
        override fun tanda(juego: Game, tipo: TipoImagen, clave: String, pagina: Int): List<ImagenCandidata> {
            nombres += juego.title
            if (pagina > 0 || juego.title != "Celeste") return emptyList()
            val (w, h) = when (tipo) { TipoImagen.Portada -> 600 to 900; TipoImagen.Fondo -> 1920 to 620; TipoImagen.Logo -> 640 to 240 }
            return (0 until 14).map { i -> imagen("$tipo$i", w, h, i / 14f).let { u -> ImagenCandidata("$tipo$i", u, u, tipo, MediaType.IMAGE, w, h, listOf("Steam", "GOG", "Epic", "Xbox")[i % 4], local = true) } }
        }
        override fun sirve(c: ImagenCandidata): Boolean { if (tardaMs > 0) Thread.sleep(tardaMs); return true }
    }

    private class Prueba(val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val juegos: EstadoJuegos, val motores: MotoresJuegos) {
        var t = 0L; var conTeclado = false
        fun cuadros(n: Int = 5) = repeat(n) { t += 16_666_667L; e.render(t).close() }
        fun atender() { val c = java.awt.Toolkit.getDefaultToolkit().systemEventQueue; while (c.peekEvent() != null) (c.nextEvent as? java.awt.ActiveEvent)?.dispatch() }
        fun hasta(que: String, ms: Long = 15_000, si: () -> Boolean) {
            val f = System.currentTimeMillis() + ms
            while (!si()) { check(System.currentTimeMillis() < f) { "no llegó: $que" }; atender(); Thread.sleep(5); cuadros(1) }
            cuadros(6)
        }
        fun esperar(ms: Long) { val f = System.currentTimeMillis() + ms; while (System.currentTimeMillis() < f) { atender(); Thread.sleep(6); cuadros(1) } }
        fun boton(b: Boton) {
            if (conTeclado) { val k = Teclas.getValue(b); e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown)); e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp)); cuadros(); return }
            for (x in listOf(TipoEvento.Pulsar, TipoEvento.Soltar)) d.enviar(EventoEntrada(b, x, Aparato.Control)); cuadros()
        }
        fun tocar(x: Float, y: Float, tipo: PointerType) {
            val p = Offset(x, y); val b = PointerButton.Primary.takeIf { tipo == PointerType.Mouse }; val ms = t / 1_000_000
            if (tipo == PointerType.Mouse) e.sendPointerEvent(PointerEventType.Move, p, timeMillis = ms, type = tipo)
            e.sendPointerEvent(PointerEventType.Press, p, timeMillis = ms, type = tipo, buttons = PointerButtons(isPrimaryPressed = true), button = b); cuadros(2)
            e.sendPointerEvent(PointerEventType.Release, p, timeMillis = t / 1_000_000, type = tipo, buttons = PointerButtons(), button = b); cuadros()
        }
        fun captura(nombre: String) {
            repeat(8) { t += 60_000_000L; e.render(t).close(); atender() }
            File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }.resolve("$nombre.png").writeBytes(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        }
        val ag get() = juegos.agregar!!
        companion object {
            val Teclas = mapOf(
                Boton.Arriba to Key.DirectionUp, Boton.Abajo to Key.DirectionDown, Boton.Izquierda to Key.DirectionLeft, Boton.Derecha to Key.DirectionRight, Boton.A to Key.Enter, Boton.B to Key.Escape,
                Boton.X to Key.X, Boton.Y to Key.F, Boton.LB to Key.Q, Boton.RB to Key.E, Boton.RT to Key.PageDown,
            )
        }
    }

    private fun probar(tiendas: ProveedorArte = Tiendas(), cuerpo: Prueba.() -> Unit): Unit = enHiloUi {
        val motores = MotoresJuegos.crear(false).apply { proveedorArte = tiendas; fichaEnLinea = true }
        val estado = EstadoAio(persistir = false).apply { motoresDePrueba = motores }; val juegos = EstadoJuegos(); val d = Despachador()
        val e = ImageComposeScene(1440, 810, Density(1f)) { AppAio(cine = null, abrirEnlace = {}, estado = estado, juegos = juegos, estadoCine = EstadoCine(), despachador = d) }
        try { Prueba(e, d, estado, juegos, motores).run {
            cuadros(); hasta("la biblioteca") { motores.biblioteca.cargado }
            estado.seccion = Seccion.Juegos; cuadros()
            cuerpo()
        } } finally { e.close(); System.gc() }
    }

    /** Una carpeta con dos juegos y un instalador. */
    private val disco = File(carpeta, "Juegos").apply {
        for (n in listOf("Celeste/Celeste.exe", "Raro/raro.exe")) File(this, n).apply { parentFile.mkdirs(); writeBytes(ByteArray(2_000_000)) }
    }

    private fun Prueba.elegirCeleste() {
        abrirAgregar(motores, juegos); ag.ultimaCarpeta = disco.toPath(); cuadros(10)
        boton(Boton.A); assertNotNull(ag.explorador, "A en «Elegir ejecutable» abre el explorador de AIO")
        hasta("la carpeta") { ag.explorador?.entradas != null }
        assertEquals(listOf("Celeste", "Raro"), ag.explorador!!.entradas!!.map { it.nombre })
        captura("App_AgregarExplorador")
        // B sube y, de regreso, el enfoque queda en la que se dejó
        boton(Boton.B); hasta("la de arriba") { ag.explorador?.entradas != null }; assertEquals("Juegos", ag.explorador!!.entradas!![ag.explorador!!.indice].nombre)
        boton(Boton.A); hasta("otra vez") { ag.explorador?.entradas != null }
        boton(Boton.A); hasta("Celeste.exe") { ag.explorador?.entradas?.singleOrNull()?.nombre == "Celeste.exe" }
        boton(Boton.A)
        assertNull(ag.explorador); assertEquals("Celeste", ag.actual?.nombre)
    }

    private fun Prueba.recorrido() {
        elegirCeleste()
        hasta("las portadas") { !ag.arte().buscando && ag.arte().opciones.size == 10 }
        captura("App_AgregarJuegos")
        // → lleva a las imágenes: la primera es la que se usaría; se escoge la segunda
        boton(Boton.Abajo); boton(Boton.Derecha); boton(Boton.Derecha); boton(Boton.A)
        val portada = ag.elegidas.values.single().getValue(TipoImagen.Portada).id
        assertTrue(ag.arte().opciones.single { it.enUso }.id == portada)
        // X: otras 10; RB: el fondo y el logo
        boton(Boton.X); hasta("otras") { !ag.arte().buscando }; assertTrue(ag.arte().opciones.any { it.id == "Portada12" })
        boton(Boton.RT); hasta("los fondos") { !ag.arte().buscando && ag.arte().opciones.size == 10 }; captura("App_AgregarFondo")
        boton(Boton.RT); hasta("los logos") { !ag.arte().buscando && ag.arte().opciones.size == 10 }; captura("App_AgregarLogo")
        // el enfoque quedó en la primera; hasta la última de la fila, y arriba «Agregar a la Biblioteca»
        repeat(4) { boton(Boton.Derecha) }; boton(Boton.A); assertEquals("Logo4", ag.arte().opciones.single { it.enUso }.id)
        boton(Boton.Arriba); boton(Boton.Arriba); boton(Boton.A)
        assertNull(juegos.agregar, "se llega a «Agregar a la Biblioteca» sin ratón")
        hasta("el juego con sus imágenes") { motores.biblioteca.juegos.singleOrNull()?.artwork?.let { it.cover != null && it.hero != null && it.logo != null } == true }
        val g = motores.biblioteca.juegos.single()
        assertEquals("Celeste", g.title); assertTrue(g.exePath!!.endsWith("Celeste.exe"))
        assertTrue(listOf(g.artwork.cover, g.artwork.hero, g.artwork.logo).all { File(it!!.location).isFile }, "guardadas en la PC")
        assertEquals(PestanaJuegos.Biblioteca, juegos.pestana); hasta("el aviso") { juegos.aviso?.startsWith("Listo: agregamos 1 juego") == true }
    }

    @Test fun conElControl() = probar { recorrido() }
    @Test fun conElTeclado() = probar { conTeclado = true; recorrido() }

    /** Con el ratón y con el dedo: los mismos toques en los mismos lugares. */
    private fun Prueba.tocando(tipo: PointerType) {
        abrirAgregar(motores, juegos); ag.ultimaCarpeta = disco.toPath(); cuadros(10)
        tocar(120f, 150f, tipo); assertNotNull(ag.explorador, "«Elegir ejecutable»")
        hasta("la carpeta") { ag.explorador?.entradas != null }
        val fila0 = (810f - 640f) / 2 + 22f + 34f + 8f + 36f + 12f + 22f
        tocar(600f, fila0, tipo); hasta("el .exe") { ag.explorador?.entradas?.singleOrNull()?.nombre == "Celeste.exe" }
        tocar(600f, fila0, tipo); assertNull(ag.explorador)
        hasta("las portadas") { !ag.arte().buscando && ag.arte().opciones.size == 10 }
        // la tercera de arriba
        val x = 32f + 350f + 18f + 16f + 6f + 2 * (150f + 28f) + 75f
        tocar(x, 300f, tipo); assertEquals("Portada2", ag.arte().opciones.single { it.enUso }.id)
        tocar(1290f, 80f, tipo); assertNull(juegos.agregar, "«Agregar a la Biblioteca»")
        hasta("el juego") { motores.biblioteca.juegos.singleOrNull()?.artwork?.cover != null }
    }
    @Test fun conElRaton() = probar { tocando(PointerType.Mouse) }
    @Test fun conElDedo() = probar { tocando(PointerType.Touch) }

    @Test fun sinResultadosLoDiceYConOtroNombreSeBuscaOtraVez() = probar(Tiendas(tardaMs = 60)) {
        abrirAgregar(motores, juegos); cuadros(6); captura("App_AgregarVacio")
        ag.agregarEjecutable(File(disco, "Raro/raro.exe").toPath())
        hasta("la respuesta") { ag.arte().mensaje != null }
        assertTrue("No se encontraron portadas" in ag.arte().mensaje!!); captura("App_AgregarSinResultados")
        // Y va al nombre; al dejar de escribir se busca solo
        boton(Boton.Y); assertTrue(d.escribiendo)
        ag.cambiarNombre("Celeste")
        hasta("las primeras") { ag.arte().opciones.isNotEmpty() }
        if (ag.arte().buscando) captura("App_AgregarLlegando")
        hasta("todas") { !ag.arte().buscando }; assertEquals(10, ag.arte().opciones.size)
        // B regresa a la Biblioteca y la edición sigue abierta
        boton(Boton.B); if (d.escribiendo || juegos.pestana == PestanaJuegos.Agregar) boton(Boton.B)
        assertEquals(PestanaJuegos.Biblioteca, juegos.pestana); assertEquals("Celeste", juegos.agregar!!.actual!!.nombre)
    }

    /** Con internet de verdad (solo «-Paio.red=true»). */
    @Test fun conInternet() {
        if (System.getProperty("aio.red") != "true") return
        probar(ProveedorArteReal) {
            abrirAgregar(motores, juegos)
            for (n in listOf("EldenRing", "Gwent", "Minecraft", "Alan Wake 2")) {
                ag.agregarEjecutable(File(disco, "$n/$n.exe").toPath()); cuadros()
                for (t in TipoImagen.entries) {
                    ag.ui.tipo = t; cuadros(); val antes = System.currentTimeMillis()
                    hasta("$n $t", 40_000) { !ag.arte().buscando && (ag.arte().opciones.isNotEmpty() || ag.arte().mensaje != null) }
                    println("RED agregar $n · $t: ${ag.arte().opciones.size} ${ag.arte().opciones.map { it.fuente }.distinct()} en ${System.currentTimeMillis() - antes} ms · ${ag.arte().mensaje.orEmpty()}")
                    if (n == "Gwent") { esperar(3_000); captura("Red_Agregar$t") }
                }
                ag.ui.tipo = TipoImagen.Portada
            }
            assertFalse(ag.arte().opciones.isEmpty())
        }
    }
}
