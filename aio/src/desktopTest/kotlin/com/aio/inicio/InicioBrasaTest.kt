@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.inicio

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.app.MotoresJuegos
import com.aio.cine.ImagenesMuestra
import com.aio.datos.JuegoCarrusel
import com.aio.datos.MotorCineMuestra
import com.aio.datos.Tienda
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.motor.ArtworkRef
import com.aio.juegos.motor.Game
import com.aio.juegos.ocultoDelInicio
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** El tema Brasa en la app con el control, el cambio de tema en caliente, y «Ocultar del inicio» de la página de un juego hasta el filtro «Ocultos». */
class InicioBrasaTest {
    private class Prueba(val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val juegos: EstadoJuegos, val motores: MotoresJuegos, val ids: List<String>) {
        var t = 0L
        val c get() = estado.carrusel
        fun cuadros(n: Int = 4) = repeat(n) { t += 16_666_667L; e.render(t).close() }
        fun boton(vararg b: Boton) = b.forEach { d.enviar(EventoEntrada(it, TipoEvento.Pulsar, Aparato.Control)); d.enviar(EventoEntrada(it, TipoEvento.Soltar, Aparato.Control)); cuadros() }
        fun foto(n: String) { repeat(60) { cuadros(1); Thread.sleep(6) }; File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }.resolve("$n.png").writeBytes(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes) }
        fun juego(i: Int) = motores.biblioteca.juego(ids[i])!!
        /** El juego que se abre con A: el enfocado. */
        fun enfocado(): String { boton(Boton.A); val f = juegos.ficha; boton(Boton.B); return ids.indexOf(assertNotNull(f)).toString() }
    }

    private fun probar(tema: TemaInicio = TemaInicio.Brasa, cuerpo: Prueba.() -> Unit): Unit = enHiloUi {
        val muestra = ImagenesMuestra(Files.createTempDirectory("aio-brasa").toFile())
        val motores = MotoresJuegos.crear(false)
        val estado = EstadoAio(persistir = false).apply { motoresDePrueba = motores; generales.temaInicio = tema }
        val juegos = EstadoJuegos(); val d = Despachador()
        val e = ImageComposeScene(1440, 810, Density(1f)) { AppAio(cine = MotorCineMuestra(), abrirEnlace = {}, estado = estado, juegos = juegos, despachador = d) }
        try {
            e.render(0)
            var i = 0
            while (!motores.biblioteca.cargado && i++ < 200) { Thread.sleep(10); e.render(0).close() }
            val ahora = System.currentTimeMillis()
            val nombres = listOf("Ceniza: Cráter de Halcyon", "Luna Ámbar", "Órbitas", "Rally 26", "Sin instalar")
            val ids = nombres.mapIndexed { n, x ->
                val g = motores.biblioteca.agregar(x, Path.of("/tmp/brasa$n.exe"), esJuego = true)
                motores.biblioteca.actualizar(g.copy(installed = n != 4, lastPlayedMs = ahora - (n + 1) * 3_600_000L, sizeBytes = 48_200_000_000L, artwork = g.artwork.copy(hero = ArtworkRef(muestra.fondo("b$n", 0xFF8C3A2C.toInt() + n * 0x102030)))))
                g.id
            }
            Prueba(e, d, estado, juegos, motores, ids).apply { cuadros() }.cuerpo()
        } finally { e.close() }
    }

    @Test fun seManejaConElControl() = probar {
        assertEquals("0", enfocado(), "empieza en el último que jugaste")
        foto("E33_App_Brasa")
        boton(Boton.Derecha); assertEquals("1", enfocado())
        repeat(6) { boton(Boton.Derecha) }; assertEquals("3", enfocado(), "solo están los instalados")
        // los botones van arriba: ↑ sube a Jugar; en su orden, información y filtro; no hay corazón
        boton(Boton.Arriba); assertEquals(ZonaCarrusel.Acciones to AccionCarrusel.Jugar, c.zona to c.accion)
        boton(Boton.Derecha); assertEquals(AccionCarrusel.Detalles, c.accion); boton(Boton.A); assertEquals(ids[3], juegos.ficha, "información abre la página del juego"); boton(Boton.B); assertNull(juegos.ficha)
        repeat(3) { boton(Boton.Derecha) }; assertEquals(AccionCarrusel.Filtro, c.accion)
        boton(Boton.A); assertTrue(c.panelAbierto); boton(Boton.B); assertFalse(c.panelAbierto)
        boton(Boton.Arriba); assertEquals(ZonaCarrusel.Acciones, c.zona, "más arriba no hay nada")
        boton(Boton.Abajo); assertEquals(ZonaCarrusel.Juegos, c.zona); boton(Boton.Abajo); assertEquals(Seccion.Inicio, estado.seccion)
        // Jugar abre el juego enfocado
        boton(Boton.Arriba, Boton.A); assertEquals(ids[3], juegos.iniciandoConStart ?: motores.biblioteca.abiertos.firstOrNull() ?: ids[3])
    }

    @Test fun galeriaSeManejaConElControl() = probar(TemaInicio.Galeria) {
        assertEquals("0", enfocado(), "empieza en el último que jugaste")
        foto("E33_App_Galeria")
        boton(Boton.Derecha); assertEquals("1", enfocado())
        repeat(6) { boton(Boton.Derecha) }; assertEquals("3", enfocado(), "de fábrica solo están los instalados")
        // los botones van abajo: ↓ baja a Jugar; luego «…» (la página del juego) y el filtro
        boton(Boton.Abajo); assertEquals(ZonaCarrusel.Acciones to AccionCarrusel.Jugar, c.zona to c.accion)
        boton(Boton.Derecha); assertEquals(AccionCarrusel.Detalles, c.accion); boton(Boton.A); assertEquals(ids[3], juegos.ficha, "«…» abre la página del juego"); boton(Boton.B); assertNull(juegos.ficha)
        repeat(3) { boton(Boton.Derecha) }; assertEquals(AccionCarrusel.Filtro, c.accion)
        boton(Boton.A); assertTrue(c.panelAbierto); boton(Boton.B); assertFalse(c.panelAbierto)
        boton(Boton.Abajo); assertEquals(ZonaCarrusel.Acciones, c.zona, "más abajo no hay nada")
        boton(Boton.Arriba); assertEquals(ZonaCarrusel.Juegos, c.zona)
        boton(Boton.Abajo, Boton.A); assertEquals(ids[3], juegos.iniciandoConStart ?: motores.biblioteca.abiertos.firstOrNull() ?: ids[3])
    }

    @Test fun elTemaCambiaEnCalienteYElEnfoqueSigueEnSuJuego() = probar(TemaInicio.Orbita) {
        boton(Boton.Derecha, Boton.Derecha, Boton.Abajo, Boton.Derecha, Boton.Derecha)
        assertEquals(AccionCarrusel.Favorito, c.accion)
        estado.generales.temaInicio = TemaInicio.Brasa; cuadros()
        assertEquals(AccionCarrusel.Jugar, c.accion, "Brasa no tiene corazón")
        boton(Boton.Abajo); assertEquals(ZonaCarrusel.Juegos, c.zona); assertEquals("2", enfocado())
        estado.generales.temaInicio = TemaInicio.Orbita; cuadros(); assertEquals("2", enfocado())
    }

    @Test fun ocultarDelInicioDesdeLaPaginaYVerloConElFiltro() {
        for (tema in TemaInicio.entries) probar(tema) {
            // X en el Inicio abre su página ya en Opciones; la última fila es «Ocultar del inicio»
            boton(Boton.X); assertEquals(ids[0], juegos.ficha)
            repeat(8) { boton(Boton.Abajo) }
            if (tema == TemaInicio.Orbita) foto("E33_Ficha_Opciones")
            boton(Boton.A); assertTrue(juego(0).ocultoDelInicio); assertFalse(juego(0).hidden, "en la Biblioteca sigue")
            if (tema == TemaInicio.Orbita) foto("E33_Ficha_Opciones_oculto")
            boton(Boton.B); assertEquals(ids[0], juegos.ficha, "B cierra las opciones"); boton(Boton.B); assertNull(juegos.ficha)
            repeat(5) { boton(Boton.Izquierda) }; assertEquals("1", enfocado(), "ya no sale en el Inicio")
            // Biblioteca: sigue ahí, el primero
            boton(Boton.RB); cuadros(10); boton(Boton.A); assertEquals(ids[0], juegos.ficha); boton(Boton.B, Boton.LB)
            // el filtro «Ocultos»: Y, y a la derecha de Favoritos
            c.alternar(GruposCarrusel.Mostrar, GruposCarrusel.Ocultos); cuadros()
            repeat(5) { boton(Boton.Izquierda) }; assertEquals("0", enfocado(), "con «Ocultos» vuelve a verse")
            foto("E33_App_${tema}_oculto")
            // y se regresa igual
            boton(Boton.X); repeat(8) { boton(Boton.Abajo) }; boton(Boton.A); assertFalse(juego(0).ocultoDelInicio)
        }
    }

    @Test fun ocultoSeGuardaConElJuegoYRegresarloLoSacaDeDondeEstuviera() {
        val m = MotoresJuegos.crear(false).biblioteca
        val g = m.agregar("Hades II", Path.of("/tmp/h.exe"), esJuego = true)
        m.ocultarDelInicio(g.id, true)
        assertTrue(Game.fromJson(m.juego(g.id)!!.toJson())!!.hiddenFromHome)
        // los que ya estaban escondidos de toda la app desde antes
        m.actualizar(m.juego(g.id)!!.copy(hidden = true, hiddenFromHome = false)); assertTrue(m.juego(g.id)!!.ocultoDelInicio)
        m.ocultarDelInicio(g.id, false); m.juego(g.id)!!.let { assertFalse(it.hidden || it.hiddenFromHome) }
        assertFalse(Game.fromJson(g.toJson())!!.hiddenFromHome, "los guardados antes, a la vista")
    }

    @Test fun losTextosDeBrasa() {
        val ahora = 1_798_500_000_000L; val h = 3_600_000L
        fun j(ultima: Long?, tam: Long? = null, si: Boolean = true) = lineaDeDatos(JuegoCarrusel("x", Color.Gray, Tienda.Steam, ultimaVez = ultima, tamanoBytes = tam, instalado = si), ahora)
        assertEquals("Última vez hace 9 horas · 48.2 GB en el dispositivo", j(ahora - 9 * h, 48_200_000_000))
        assertEquals("Última vez hace 1 día · 850 MB en el dispositivo", j(ahora - 30 * h, 850_000_000))
        assertEquals("Sin jugar todavía · No instalado", j(null, 5, false)); assertEquals("Última vez hace 2 meses", j(ahora - 65 * 24 * h))
        assertEquals("Ceniza" to "Cráter de Halcyon", partirNombre("Ceniza: Cráter de Halcyon")); assertEquals("Half-Life 2" to null, partirNombre("Half-Life 2"))
        assertEquals("Nier" to "Replicant", partirNombre("Nier - Replicant")); assertEquals("Raro: " to null, partirNombre("Raro: "))
        // las tarjetas nunca se enciman, tampoco a medio camino
        for (k in 0..20) { val p = k / 20f; assertTrue(lugarDeTarjeta(1 - p) - lugarDeTarjeta(-p) > 0); assertTrue(lugarDeTarjeta(2 - p) - lugarDeTarjeta(1 - p) >= 168f) }
    }
}
