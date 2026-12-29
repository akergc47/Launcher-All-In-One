@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.salvapantallas

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.Encima
import com.aio.app.EstadoAio
import com.aio.app.MotoresJuegos
import com.aio.cine.EstadoCine
import com.aio.cine.ImagenesMuestra
import com.aio.cine.PantallaCine
import com.aio.configuracion.PaginaAjustes
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MotorMusicaMuestra
import com.aio.descargas.trabajo
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.motor.ArtworkRef
import com.aio.musica.EstadoMusica
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** El salvapantallas en AIO entera: sale solo, cualquier cosa lo cierra sin pasar a la pantalla de atrás, y lo que lo impide. */
class SalvapantallasEnLaAppTest {
    private class Prueba(val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val motores: MotoresJuegos, val cine: EstadoCine, val musica: MotorMusicaMuestra, val m: EstadoMusica, val reloj: LongArray) {
        val s get() = estado.salvapantallas
        var t = 0L
        fun cuadros(n: Int = 3) = repeat(n) { t += 40_000_000L; e.render(t).close() }
        fun hasta(que: String, ms: Long = 8_000, c: () -> Boolean) { val fin = System.currentTimeMillis() + ms; while (!c()) { assertTrue(System.currentTimeMillis() < fin, "no pasó: $que"); atender(); cuadros(1); Thread.sleep(8) } }
        /** Lo que otro hilo manda a la interfaz corre aquí (la prueba tiene ocupado ese hilo). */
        private fun atender() { val cola = java.awt.Toolkit.getDefaultToolkit().systemEventQueue; while (cola.peekEvent() != null) (cola.nextEvent as? java.awt.ActiveEvent)?.dispatch() }
        fun boton(b: Boton) { for (x in listOf(TipoEvento.Pulsar, TipoEvento.Soltar)) { d.enviar(EventoEntrada(b, x, Aparato.Control)); cuadros() } }
        fun sale() { s.probar(); hasta("sale") { s.activo && s.tapaTodo } }
        fun raton(tipo: PointerEventType, x: Float, y: Float, de: PointerType = PointerType.Mouse) { e.sendPointerEvent(tipo, Offset(x, y), type = de, button = if (tipo == PointerEventType.Move || de == PointerType.Touch) null else PointerButton.Primary); cuadros(2) }
        fun foto(n: String) { cuadros(2); File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }.resolve("$n.png").writeBytes(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes) }
        /** Todo lo que no debe cambiar. */
        fun donde() = listOf(estado.seccion, estado.encima, estado.menuPrincipal, estado.enfocadoInicio, estado.ajustes.claveEnfocada, estado.carrusel.zona, cine.pila.toList(), cine.pestana)
    }

    private fun probar(espera: Long? = null, juegos: Int = 0, cuerpo: Prueba.() -> Unit): Unit = enHiloUi {
        val muestra = ImagenesMuestra(Files.createTempDirectory("aio-salva-app").toFile())
        val motores = MotoresJuegos.crear(false); val reloj = longArrayOf(0L)
        val estado = EstadoAio(persistir = false).apply { motoresDePrueba = motores; esperaSalvaDePrueba = espera; if (espera == null) salvapantallas = EstadoSalvapantallas { reloj[0] } }
        val cine = EstadoCine(); val musica = MotorMusicaMuestra(); musica.pausar(); val m = EstadoMusica(); val d = Despachador()
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(cine = androidx.compose.runtime.remember { MotorCineMuestra(muestra) }, abrirEnlace = {}, estado = estado, juegos = androidx.compose.runtime.remember { EstadoJuegos() }, estadoCine = cine, musica = musica, estadoMusica = m, despachador = d)
        }
        try {
            Prueba(e, d, estado, motores, cine, musica, m, reloj).run {
                cuadros(); hasta("la biblioteca") { motores.biblioteca.cargado }
                for (i in 0 until juegos) motores.biblioteca.agregar("Juego $i", Path.of("/tmp/j$i.exe"), esJuego = true).let { g -> motores.biblioteca.actualizar(g.copy(artwork = g.artwork.copy(hero = ArtworkRef(muestra.fondo("h$i", 0xFF2E6B5A.toInt() + i * 0x201040))))) }
                cuadros(6); cuerpo()
            }
        } finally { e.close(); System.gc() }
    }

    @Test fun saleSoloYVaCambiandoSinSoltarElControl() = probar(espera = 1_200, juegos = 3) {
        estado.seccion = Seccion.Cine; cuadros()
        repeat(2) { hasta("sale solo") { s.activo && s.tapaTodo }; boton(Boton.B); assertFalse(s.activo); assertEquals(Seccion.Cine, estado.seccion); assertFalse(estado.menuPrincipal) }
        // con 5 segundos por cada uno, la imagen cambia sola
        estado.generales.salvaSegundos = 5; hasta("otra vez") { s.activo && s.tapaTodo }; cuadros(10)
        fun huella() = e.render(t).let { i -> org.jetbrains.skia.Bitmap.makeFromImage(i).let { b -> List(24) { k -> b.getColor(120 + k * 50, 300) } } }
        val antes = huella(); val desde = System.currentTimeMillis(); var cambio = 0L
        while (System.currentTimeMillis() - desde < 9_000) { cuadros(1); if (cambio == 0L && huella().zip(antes).count { (x, y) -> x != y && kotlin.math.abs((x shr 16 and 255) - (y shr 16 and 255)) > 30 } > 8) cambio = System.currentTimeMillis() - desde; Thread.sleep(15) }
        assertTrue(s.activo); assertTrue(cambio in 3_000..8_500, "cambió a los $cambio ms")
        // apagado en Configuración, ya no
        s.cerrar(); estado.generales.salvaActivo = false; val fin = System.currentTimeMillis() + 2_000; while (System.currentTimeMillis() < fin) { cuadros(1); Thread.sleep(10) }
        assertFalse(s.activo)
    }

    @Test fun conUnaCategoriaSinNadaSaleElFondoDeAio() = probar {
        estado.generales.apply { salvaPeliculas = false; salvaSeries = false; salvaMusica = false }
        sale(); cuadros(30); foto("Salvapantallas_App_SinNada")
        boton(Boton.B); assertFalse(s.activo)
    }

    @Test fun losBotonesYLasTeclasSoloLoCierran() = probar(juegos = 4) {
        boton(Boton.Derecha); assertEquals(1, estado.enfocadoInicio)
        val antes = donde()
        for (b in Boton.entries) { sale(); boton(b); assertFalse(s.activo, "$b lo cierra"); assertEquals(antes, donde(), "$b no hace nada más") }
        for (k in listOf(Key.Enter, Key.DirectionRight, Key.Escape, Key.MoveHome, Key.J, Key.ShiftLeft, Key.F5, Key.Plus)) {
            sale(); e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown)); cuadros(); assertFalse(s.activo, "$k lo cierra")
            e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown)); e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp)); cuadros(); assertEquals(antes, donde(), "$k no hace nada más")
        }
        boton(Boton.Derecha); assertEquals(2, estado.enfocadoInicio, "el siguiente ya es de la app, con el enfoque donde estaba")
        e.sendKeyEvent(KeyEvent(Key.DirectionRight, KeyEventType.KeyDown)); e.sendKeyEvent(KeyEvent(Key.DirectionRight, KeyEventType.KeyUp)); cuadros(); assertEquals(3, estado.enfocadoInicio)
    }

    @Test fun elRatonDeVerdadYElDedoLoCierranYUnTemblorNo() = probar(juegos = 4) {
        raton(PointerEventType.Move, 700f, 400f); boton(Boton.Derecha); val antes = donde()
        sale()
        raton(PointerEventType.Move, 703f, 402f); raton(PointerEventType.Move, 699f, 398f); assertTrue(s.activo, "un ratón apoyado tiembla")
        raton(PointerEventType.Move, 720f, 400f); assertFalse(s.activo); cuadros(12); assertEquals(antes, donde())
        for ((x, y) in listOf(700f to 390f, 60f to 780f, 1100f to 390f)) {
            sale(); raton(PointerEventType.Press, x, y); assertFalse(s.activo, "un clic"); raton(PointerEventType.Release, x, y); cuadros(12); assertEquals(antes, donde(), "el clic en $x,$y no llega a lo de atrás")
            sale(); raton(PointerEventType.Press, x, y, PointerType.Touch); assertFalse(s.activo, "un toque"); raton(PointerEventType.Release, x, y, PointerType.Touch); cuadros(12); assertEquals(antes, donde(), "ni el toque")
        }
        sale(); e.sendPointerEvent(PointerEventType.Scroll, Offset(700f, 390f), scrollDelta = Offset(0f, 1f)); e.sendPointerEvent(PointerEventType.Scroll, Offset(700f, 390f), scrollDelta = Offset(0f, 1f)); cuadros(12)
        assertFalse(s.activo); assertEquals(antes, donde(), "la rueda tampoco")
    }

    /** Con la espera real corriendo: mientras algo lo impide no sale, y al terminar sí. */
    @Test fun loQueLoImpide() = probar(espera = 500, juegos = 2) {
        val casos: List<Triple<String, () -> Unit, () -> Unit>> = listOf(
            Triple("música sonando", { musica.reanudar() }, { musica.pausar() }),
            Triple("en Música", { estado.seccion = Seccion.Musica }, { estado.seccion = Seccion.Inicio }),
            Triple("una película", { cine.abrir(PantallaCine.Reproductor(7)) }, { cine.volver() }),
            Triple("el mini reproductor", { m.abrirMini(true) }, { m.cerrarMini() }),
            Triple("un panel de Configuración", { estado.abrirConfiguracion(PaginaAjustes.Aspecto, ajuste = "formatoHora"); cuadros(8); boton(Boton.A); assertTrue(estado.ajustes.paneles.isNotEmpty()) }, { boton(Boton.B); boton(Boton.B) }),
            Triple("una ventana", { d.ventanasAbiertas++ }, { d.ventanasAbiertas-- }),
            Triple("el asistente", { estado.asistente = true }, { estado.asistente = false }),
        )
        for ((que, poner, quitar) in casos) {
            poner(); if (s.fase != FaseSalva.Quieto) boton(Boton.L3)
            val fin = System.currentTimeMillis() + 1_100; while (System.currentTimeMillis() < fin) { cuadros(1); assertFalse(s.activo, que); Thread.sleep(8) }
            quitar(); hasta("sale al terminar: $que") { s.activo }
            // y si empieza con él a la vista, se quita
            if (que == "música sonando") { poner(); cuadros(); assertFalse(s.activo); quitar(); hasta("otra vez") { s.activo } }
            s.cerrar(); cuadros()
        }
    }

    @Test fun conexionesRapidasLoImpideYElMenuSoloNo() = probar(espera = 1_500, juegos = 2) {
        estado.abrirMenuLateral(); hasta("con el menú lateral sí sale") { s.activo }; boton(Boton.B); assertTrue(estado.menuPrincipal, "y sigue abierto")
        assertEquals(0, d.ventanasAbiertas)
        // Inicio, Juegos, Música, Cine, Buscar, Notificaciones, Conexiones rápidas: se prueba bajando uno más cada vez
        for (i in 1..9) {
            if (d.ventanasAbiertas > 0) break
            estado.menuPrincipal = false; estado.encima = Encima.Nada; estado.seccion = Seccion.Inicio; cuadros(6); estado.abrirMenuLateral(); cuadros(6)
            repeat(i) { boton(Boton.Abajo) }; boton(Boton.A); cuadros(6)
        }
        assertEquals(1, d.ventanasAbiertas, "Conexiones rápidas se anota")
        val fin = System.currentTimeMillis() + 3_000; while (System.currentTimeMillis() < fin) { cuadros(1); assertFalse(s.activo); Thread.sleep(8) }
    }

    @Test fun conUnaDescargaSeSigueViendo() = probar(juegos = 5) {
        motores.descargas.trabajos = listOf(trabajo("a", avance = 0.62f, totalGb = 26.0, mbs = 24, creado = System.currentTimeMillis(), titulo = "Hades II · Mi fuente"))
        hasta("la notificación") { estado.descargas.hay }
        estado.generales.apply { salvaPeliculas = false; salvaSeries = false; salvaMusica = false }
        sale(); cuadros(30); foto("Salvapantallas_ConDescarga")
        assertTrue(s.activo)
    }

    @Test fun desdeConfiguracionSeEligeTodoConElControl() = probar(juegos = 5) {
        val g = estado.generales
        fun ir(clave: String) { estado.abrirConfiguracion(PaginaAjustes.Salvapantallas, ajuste = clave); cuadros(8) }
        fun filas() = estado.ajustes.filas.filter { it.pagina == PaginaAjustes.Salvapantallas }.map { it.clave.clave }
        ir("salvaProbar"); cuadros(40); estado.ajustes.resaltado = null
        foto("Configuracion_Salvapantallas")
        val antes = donde()
        repeat(2) { boton(Boton.A); hasta("se ve") { s.activo && s.tapaTodo }; cuadros(50); boton(Boton.A); assertFalse(s.activo); cuadros(10); assertEquals(antes, donde()) }
        assertEquals(listOf("salvaActivo", "salvaMinutos", "salvaSegundos", "salvaQue", "salvaProbar", "salvaInteresJuegos", "salvaInteresCine", "salvaInteresMusica"), filas())
        ir("salvaMinutos"); boton(Boton.Derecha); assertEquals(2, g.salvaMinutos)
        ir("salvaSegundos"); boton(Boton.Derecha); assertEquals(15, g.salvaSegundos); boton(Boton.Derecha); assertEquals(20, g.salvaSegundos)
        ir("salvaInteresJuegos"); boton(Boton.A); assertTrue(g.salvaInteresJuegos)
        // «Qué se muestra»: se quitan de una en una y, al quitar la última, vuelven todas con un aviso
        ir("salvaQue"); boton(Boton.A); assertTrue(estado.ajustes.paneles.isNotEmpty()); foto("Configuracion_Salvapantallas_Que")
        boton(Boton.A); assertEquals(CategoriaSalva.entries.toSet() - CategoriaSalva.Peliculas, g.categoriasSalva)
        boton(Boton.Abajo); boton(Boton.A); boton(Boton.Abajo); boton(Boton.A)
        assertEquals(setOf(CategoriaSalva.Musica), g.categoriasSalva, "solo música")
        assertEquals(null, cine.aviso)
        boton(Boton.Abajo); boton(Boton.A)
        assertEquals(CategoriaSalva.entries.toSet(), g.categoriasSalva); assertTrue(cine.aviso?.contains("otra vez sale todo") == true)
        boton(Boton.B)
        // las de «Además de lo tuyo» solo salen si su categoría está encendida
        g.salvaMusica = false; cuadros(4); assertFalse("salvaInteresMusica" in filas()); g.salvaMusica = true
        ir("salvaActivo"); boton(Boton.A)
        assertFalse(g.salvaActivo); assertEquals(listOf("salvaActivo", "salvaProbar"), filas())
    }
}
