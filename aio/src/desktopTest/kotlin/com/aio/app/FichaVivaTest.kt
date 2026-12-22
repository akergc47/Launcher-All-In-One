@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.aio.app

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.aio.cine.EstadoCine
import com.aio.datos.MotorMusicaMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.FuenteBanda
import com.aio.juegos.ImagenCandidata
import com.aio.juegos.OrigenFicha
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.ProveedorArte
import com.aio.juegos.TipoImagen
import com.aio.juegos.motor.DownloadSource
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.MediaType
import com.aio.musica.ArtistaRef
import com.aio.musica.CancionMusica
import com.aio.musica.EstadoMusica
import com.aio.musica.motor.ItemListaYt
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import com.aio.ui.SonidosNavegacion
import org.jetbrains.skia.EncodedImageFormat
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La página de un juego dentro de AIO: a pantalla completa, sin que nada pase a lo de atrás, y sus paneles con el control. */
class FichaVivaTest {
    private class Prueba(val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val juegos: EstadoJuegos, val motores: MotoresJuegos, val musica: MotorMusicaMuestra) {
        var t = 0L
        fun cuadros(n: Int = 4) = repeat(n) { t += 16_666_667L; e.render(t).close() }
        fun boton(b: Boton) { d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control)); d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control)); cuadros() }
        fun tecla(k: Key) { e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown)); e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp)); cuadros() }
        /** Lo que otro hilo manda a la interfaz corre aquí (la prueba tiene ocupado ese hilo). */
        fun atender() {
            val cola = java.awt.Toolkit.getDefaultToolkit().systemEventQueue
            while (cola.peekEvent() != null) (cola.nextEvent as? java.awt.ActiveEvent)?.dispatch()
        }
        /** Espera (con cuadros) lo que llega de otro hilo. */
        fun hasta(que: String, si: () -> Boolean) {
            val limite = System.currentTimeMillis() + 10_000
            while (!si()) {
                check(System.currentTimeMillis() < limite) { "no llegó: $que" }
                atender()
                Thread.sleep(5); cuadros(1)
            }
            cuadros(6)
        }
        fun captura(nombre: String) {
            // lo que se mueve termina: pocos cuadros, más separados
            repeat(12) { t += 100_000_000L; e.render(t).close() }
            t += 16_666_667L
            val png = e.render(t).encodeToData(EncodedImageFormat.PNG) ?: return
            File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }.resolve("$nombre.png").writeBytes(png.bytes)
        }
        val id get() = motores.biblioteca.juegos.first { it.title == "Hades" }.id
        fun abrir(desde: OrigenFicha = OrigenFicha.Carrusel) { juegos.abrirFicha(id, motores.biblioteca.juegos.map { it.id }, desde); cuadros(8) }
        fun bajarA(n: Int) = repeat(n) { boton(Boton.Abajo) }
    }

    private val carpeta: File = Files.createTempDirectory("aio-ficha-imagenes").toFile()
    private fun imagen(nombre: String, w: Int, h: Int, matiz: Float): String {
        val f = File(carpeta, "$nombre.png")
        if (!f.isFile) {
            val b = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
            val g = b.createGraphics()
            g.paint = java.awt.GradientPaint(0f, 0f, Color.getHSBColor(matiz, 0.7f, 0.75f), w.toFloat(), h.toFloat(), Color.getHSBColor(matiz + 0.15f, 0.8f, 0.3f))
            g.fillRect(0, 0, w, h)
            g.paint = Color(255, 255, 255, 60)
            repeat(9) { i -> g.fillOval(w * i / 9, h * ((i * 5) % 9) / 9, w / 5, w / 5) }
            g.dispose()
            javax.imageio.ImageIO.write(b, "png", f)
        }
        return f.path
    }

    private val arte = object : ProveedorArte {
        override fun tanda(juego: Game, tipo: TipoImagen, clave: String, pagina: Int): List<ImagenCandidata> {
            val (w, h) = when (tipo) { TipoImagen.Portada -> 600 to 900; TipoImagen.Fondo -> 1920 to 620; TipoImagen.Logo -> 640 to 240 }
            return if (pagina > 0) emptyList() else (0 until 9).map { i ->
                val u = imagen("$tipo$i", w, h, i / 9f)
                ImagenCandidata("$tipo$i", u, u, tipo, MediaType.IMAGE, w, h, if (i == 0) "Steam" else "SteamGridDB", local = true)
            }
        }
        override fun sirve(c: ImagenCandidata) = true
    }

    private class Banda(val hay: Boolean) : FuenteBanda {
        override fun albumes(texto: String) = if (hay) listOf(ItemListaYt("OLAK1", "Hades: Original Soundtrack", "Estudio de ejemplo", null, -1, "")) else emptyList()
        override fun playlists(texto: String) = emptyList<ItemListaYt>()
        override fun canciones(texto: String) = emptyList<CancionMusica>()
        override fun lista(id: String) = (1..14).map { CancionMusica("yt:b$it", "Pista de ejemplo $it", listOf(ArtistaRef("Estudio de ejemplo")), duracionSeg = 150 + it * 7) }
    }

    private fun probar(catalogo: Int = 30, banda: FuenteBanda = Banda(true), enLinea: Boolean = true, cuerpo: Prueba.() -> Unit): Unit = enHiloUi {
        val motores = MotoresJuegos.crear(false).apply { proveedorArte = arte; fuenteBanda = banda; preferencias.buscarPortadas = false }
        if (catalogo > 0) {
            val nombres = listOf("Hades II", "Dead Cells", "Bastion", "Transistor", "Pyre", "Curse of the Dead Gods", "Children of Morta", "Cult of the Lamb", "Rogue Legacy 2", "Balatro", "Ravenswatch", "Celeste") + (13..catalogo).map { "Juego $it" }
            motores.descubrir.guardadas.upsert(DownloadSource(id = "f1", name = "Mi fuente 1", url = null, trust = com.aio.juegos.motor.SourceTrust.TRUSTED))
            motores.descubrir.guardadas.writeCache("f1", """{"name":"Mi fuente 1","downloads":[${nombres.mapIndexed { i, n -> """{"title":"$n","uris":["magnet:?xt=urn:btih:$i"],"uploadDate":"2026-01-%02dT10:00:00.000Z","fileSize":"${3 + i} GB"}""".format(28 - i % 28) }.joinToString(",")}]}""")
        }
        val estado = EstadoAio(persistir = false).apply { motoresDePrueba = motores }
        val juegos = EstadoJuegos(); val d = Despachador(); val musica = MotorMusicaMuestra()
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(cine = null, abrirEnlace = {}, estado = estado, juegos = juegos, estadoCine = EstadoCine(), musica = musica, estadoMusica = EstadoMusica(), despachador = d)
        }
        try {
            Prueba(e, d, estado, juegos, motores, musica).run {
                cuadros()
                hasta("la biblioteca y las fuentes") { motores.biblioteca.cargado && motores.descubrir.cargado }
                for (n in listOf("Hades", "Otro juego", "Un tercero")) motores.biblioteca.agregar(n, Path.of("/tmp/${n.replace(' ', '-')}.exe"), esJuego = true)
                motores.fichaEnLinea = enLinea
                cuadros()
                cuerpo()
            }
            Unit
        } finally { e.close(); System.gc() }
    }

    @Test fun conElMouseNoSuenaNiSeMueveElCarruselDeAtras() = probar {
        val centro = Offset(720f, 390f)
        fun rueda() { e.sendPointerEvent(PointerEventType.Move, centro); e.sendPointerEvent(PointerEventType.Scroll, centro, scrollDelta = Offset(0f, 1f)); cuadros() }
        // sin la página, la rueda sí mueve el carrusel (con su sonido): así se sabe que la prueba prueba algo
        val libre = SonidosNavegacion.pedidos
        rueda()
        assertTrue(SonidosNavegacion.pedidos > libre && estado.enfocadoInicio == 1)
        estado.enfocadoInicio = 0
        abrir()
        val lugar = estado.enfocadoInicio
        val antes = SonidosNavegacion.pedidos
        for (y in 60..700 step 80) for (x in 100..1340 step 155) {
            e.sendPointerEvent(PointerEventType.Move, Offset(x.toFloat(), y.toFloat()))
            e.sendPointerEvent(PointerEventType.Scroll, Offset(x.toFloat(), y.toFloat()), scrollDelta = Offset(0f, 1f))
            cuadros(1)
        }
        // un clic en un hueco tampoco pasa a la portada de atrás
        e.sendPointerEvent(PointerEventType.Press, Offset(1150f, 150f), button = PointerButton.Primary); e.sendPointerEvent(PointerEventType.Release, Offset(1150f, 150f), button = PointerButton.Primary)
        cuadros()
        assertEquals(antes, SonidosNavegacion.pedidos, "sobre la página del juego no suena el carrusel")
        assertEquals(lugar, estado.enfocadoInicio, "ni se mueve")
        assertEquals(id, juegos.ficha, "y la página sigue abierta")
    }

    @Test fun laCalificacionYElFavoritoConElControl() = probar {
        abrir()
        bajarA(2)
        boton(Boton.Derecha); boton(Boton.Derecha); boton(Boton.Derecha); boton(Boton.Izquierda)
        assertEquals(2, motores.biblioteca.juego(id)!!.userRating, "← → cambian las estrellas sin salir de la fila")
        boton(Boton.Arriba); boton(Boton.A)
        assertTrue(motores.biblioteca.juego(id)!!.favorite)
        boton(Boton.B)
        assertNull(juegos.ficha)
    }

    @Test fun diezSimilaresYSeAbrenEnDescubrir() = probar(enLinea = false) {
        abrir()
        boton(Boton.LT)
        hasta("los parecidos") { motores.descubrir.juegos.isNotEmpty() && run { boton(Boton.Abajo); boton(Boton.Derecha); d.aparato == Aparato.Control } }
        repeat(30) { Thread.sleep(5); cuadros(1) }
        captura("App_FichaSimilares")
        // abajo del todo son 10: al abrir el enfocado, su lista tiene los 10
        boton(Boton.Derecha); boton(Boton.A)
        hasta("Descubrir") { juegos.descarga != null }
        assertNull(juegos.ficha)
        assertEquals(Seccion.Juegos, estado.seccion); assertEquals(PestanaJuegos.Descubrir, juegos.pestana)
        assertEquals(10, juegos.listaFicha.size, "10 juegos similares")
        assertTrue(juegos.descarga in juegos.listaFicha && "hades" !in juegos.listaFicha)
        assertEquals("hades ii", juegos.listaFicha.first(), "el de la saga va primero")
        boton(Boton.B)
        assertNull(juegos.descarga)
    }

    @Test fun sinFuentesLoDiceYLlevaAAgregarlas() = probar(catalogo = 0, enLinea = false) {
        abrir(); boton(Boton.LT); cuadros(10)
        captura("App_FichaSimilares_sinFuentes")
        boton(Boton.A)
        assertEquals(Encima.Configuracion, estado.encima)
    }

    @Test fun laBandaSonoraSeListaYSeTocaDesdeLaPista() = probar {
        abrir(); bajarA(4); boton(Boton.A)
        hasta("la banda sonora") { motores.bandas[id] != null }
        cuadros(50)
        boton(Boton.Abajo); boton(Boton.Abajo); boton(Boton.A)
        assertEquals("yt:b2", musica.ahora.actual?.id)
        assertEquals(14, musica.ahora.cola.size)
        assertEquals("OLAK1", musica.ahora.desde?.id)
        captura("App_FichaBandaSonora")
        boton(Boton.A)
        assertFalse(musica.ahora.sonando, "otra vez A: pausa")
        boton(Boton.B); cuadros(60)
        assertEquals(id, juegos.ficha, "B vuelve al juego")
        boton(Boton.B)
        assertNull(juegos.ficha)
    }

    @Test fun laBandaSonoraQueNoSeEncuentraLoDice() = probar(banda = Banda(false)) {
        abrir(); bajarA(4); boton(Boton.A)
        hasta("la respuesta") { id in motores.bandas }
        assertNull(motores.bandas[id])
        captura("App_FichaBandaSonora_noEncontrada")
    }

    @Test fun seEligenPortadaFondoYLogo() = probar {
        abrir()
        captura("App_Ficha_sinImagenes")
        bajarA(5); boton(Boton.A)
        cuadros(10); repeat(40) { Thread.sleep(5); cuadros(1) }
        captura("App_FichaPortadas")
        boton(Boton.Derecha); boton(Boton.A)
        hasta("la portada") { motores.biblioteca.juego(id)!!.artwork.cover != null }
        boton(Boton.RB); repeat(40) { Thread.sleep(5); cuadros(1) }
        // otras 4 con Y
        boton(Boton.Y); repeat(40) { Thread.sleep(5); cuadros(1) }
        captura("App_FichaFondos")
        boton(Boton.A)
        hasta("el fondo") { motores.biblioteca.juego(id)!!.artwork.hero != null }
        boton(Boton.RB); repeat(40) { Thread.sleep(5); cuadros(1) }
        captura("App_FichaLogos")
        boton(Boton.A)
        hasta("el logo") { motores.biblioteca.juego(id)!!.artwork.logo != null }
        val g = motores.biblioteca.juego(id)!!
        assertTrue(listOf(g.artwork.cover, g.artwork.hero, g.artwork.logo).all { File(it!!.location).isFile })
        boton(Boton.B); repeat(20) { Thread.sleep(5); cuadros(1) }
        captura("App_Ficha")
        assertEquals(id, juegos.ficha)
        // las teclas también: Re Pág abre Similares, Esc cierra y sale
        tecla(Key.PageUp); tecla(Key.Escape)
        assertNotNull(juegos.ficha)
        tecla(Key.Escape)
        assertNull(juegos.ficha)
    }

    /** Con internet de verdad (solo con «-Paio.red=true»): los parecidos, un tráiler, las imágenes de Steam y sus capturas. */
    @Test fun conInternet() {
        if (System.getProperty("aio.red") != "true") return
        probar {
            motores.proveedorArte = com.aio.juegos.ProveedorArteReal
            motores.biblioteca.juego(id)!!.let { g -> motores.biblioteca.actualizar(g.copy(steamAppId = "1145360", artwork = com.aio.juegos.motor.tiendas.SteamLibrary.defaultArtwork("1145360"))) }
            fun esperar(ms: Int) = repeat(ms / 100) { Thread.sleep(95); atender(); cuadros(1); if (it % 10 == 0) System.gc() }
            abrir(); esperar(4000)
            captura("Red_Ficha")
            boton(Boton.LT); esperar(12_000)
            captura("Red_FichaSimilares")
            boton(Boton.A); esperar(12_000)
            captura("Red_FichaTrailer")
            boton(Boton.B); boton(Boton.B)
            bajarA(5); boton(Boton.A); esperar(6000)
            captura("Red_FichaPortadas")
            boton(Boton.RB); esperar(6000)
            captura("Red_FichaFondos")
            boton(Boton.RB); esperar(4000)
            captura("Red_FichaLogos")
        }
    }
}
