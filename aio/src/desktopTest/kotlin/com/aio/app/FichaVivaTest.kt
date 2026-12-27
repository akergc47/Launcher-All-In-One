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
import com.aio.juegos.ProveedorCatalogo
import com.aio.juegos.TipoImagen
import com.aio.juegos.motor.CapturaJuego
import com.aio.juegos.motor.CoincidenciaSteam
import com.aio.juegos.motor.DownloadSource
import com.aio.juegos.motor.FichaTienda
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.MediaType
import com.aio.juegos.motor.PreciosJuego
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
    private class Prueba(val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val juegos: EstadoJuegos, val motores: MotoresJuegos, val musica: MotorMusicaMuestra, val estadoMusica: EstadoMusica) {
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
        /** Enfoca el botón [n] de la página (0 Jugar, 1 Banda sonora, 2 Archivos locales, 3 Cambiar portada, 4 Opciones) y lo elige. */
        fun elegirBoton(n: Int) { repeat(n) { boton(Boton.Derecha) }; boton(Boton.A) }
        /** X y la fila [n] de Opciones (0 Favorito, 1 Calificación, 2 Similares, 3 Partidas, 4 Editar). */
        fun elegirOpcion(n: Int) { boton(Boton.X); repeat(n) { boton(Boton.Abajo) }; boton(Boton.A) }
        fun clic(x: Float, y: Float) {
            e.sendPointerEvent(PointerEventType.Move, Offset(x, y)); cuadros(1)
            e.sendPointerEvent(PointerEventType.Press, Offset(x, y), button = PointerButton.Primary); e.sendPointerEvent(PointerEventType.Release, Offset(x, y), button = PointerButton.Primary); cuadros()
        }
        fun imagen(): BufferedImage { t += 16_666_667L; return javax.imageio.ImageIO.read(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes.inputStream()) }
        /** Hasta dónde llega (en px) el panel de la banda sonora, por su color en el borde izquierdo. */
        fun panelBanda(): Int { val b = imagen(); return (0 until b.height).takeWhile { y -> (b.getRGB(30, y) and 0xFFFFFF) == 0x0F1220 }.size }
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
            return if (pagina > 0) emptyList() else (0 until 14).map { i ->
                val u = imagen("$tipo$i", w, h, i / 14f)
                ImagenCandidata("$tipo$i", u, u, tipo, MediaType.IMAGE, w, h, if (i == 0) "Steam" else "SteamGridDB", local = true)
            }
        }
        override fun sirve(c: ImagenCandidata) = true
    }

    /** Steam sin red: siete capturas de cada juego (la página enseña cinco), menos de «Otro juego», que no está. */
    private inner class SteamDePrueba : ProveedorCatalogo {
        override fun buscar(nombre: String) = if (nombre == "Otro juego") null else CoincidenciaSteam("1145360", nombre)
        override fun detalles(appId: String) = null
        override fun etiquetas(appId: String) = Triple(emptyList<String>(), null, null)
        override fun tiendas() = emptyMap<String, String>()
        override fun ofertas(appId: String, tiendas: Map<String, String>) = PreciosJuego(emptyList())
        override fun tipoCambio(): Double? = null
        override fun ficha(appId: String, previa: FichaTienda) = previa.copy(
            desarrollador = "Supergiant Games", editor = "Supergiant Games", clasificacion = "PEGI 12", anio = 2020, steamMs = System.currentTimeMillis(), generos = listOf("Acción", "Rol"),
            descripcion = "Desafía al dios de los muertos y ábrete paso para salir del inframundo.",
            capturas = List(7) { i -> imagen("captura$i", 960, 540, i / 7f).let { CapturaJuego(it, it) } },
        )
    }

    private class Banda(val hay: Boolean) : FuenteBanda {
        override fun albumes(texto: String) = if (hay) listOf(ItemListaYt("OLAK1", "Hades: Original Soundtrack", "Estudio de ejemplo", null, -1, "")) else emptyList()
        override fun playlists(texto: String) = emptyList<ItemListaYt>()
        override fun canciones(texto: String) = emptyList<CancionMusica>()
        override fun lista(id: String) = (1..14).map { CancionMusica("yt:b$it", "Pista de ejemplo $it", listOf(ArtistaRef("Estudio de ejemplo")), duracionSeg = 150 + it * 7) }
    }

    private fun probar(catalogo: Int = 30, banda: FuenteBanda = Banda(true), enLinea: Boolean = true, proveedor: ProveedorCatalogo = SteamDePrueba(), cine: com.aio.cine.MotorCine? = null, cuerpo: Prueba.() -> Unit): Unit = enHiloUi {
        val motores = MotoresJuegos.crear(false, proveedor).apply { proveedorArte = arte; fuenteBanda = banda; fuenteLogros = { com.aio.juegos.LogrosJuego(31, 54) } }
        if (catalogo > 0) {
            val nombres = listOf("Hades II", "Dead Cells", "Bastion", "Transistor", "Pyre", "Curse of the Dead Gods", "Children of Morta", "Cult of the Lamb", "Rogue Legacy 2", "Balatro", "Ravenswatch", "Celeste") + (13..catalogo).map { "Juego $it" }
            motores.descubrir.guardadas.upsert(DownloadSource(id = "f1", name = "Mi fuente 1", url = null, trust = com.aio.juegos.motor.SourceTrust.TRUSTED))
            motores.descubrir.guardadas.writeCache("f1", """{"name":"Mi fuente 1","downloads":[${nombres.mapIndexed { i, n -> """{"title":"$n","uris":["magnet:?xt=urn:btih:$i"],"uploadDate":"2026-01-%02dT10:00:00.000Z","fileSize":"${3 + i} GB"}""".format(28 - i % 28) }.joinToString(",")}]}""")
        }
        val estado = EstadoAio(persistir = false).apply { motoresDePrueba = motores }
        val juegos = EstadoJuegos(); val d = Despachador(); val musica = MotorMusicaMuestra(); val estadoMusica = EstadoMusica()
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(cine = cine, abrirEnlace = {}, estado = estado, juegos = juegos, estadoCine = EstadoCine(), musica = musica, estadoMusica = estadoMusica, despachador = d)
        }
        try {
            Prueba(e, d, estado, juegos, motores, musica, estadoMusica).run {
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

    @Test fun lasCapturasSeVenEnGrandeYSeRegresaALaMisma() = probar {
        abrir(OrigenFicha.Biblioteca)
        hasta("las capturas") { motores.descubrir.fichas.isNotEmpty() }
        captura("App_Biblioteca")
        // de Jugar se baja a la primera y A la abre
        boton(Boton.Abajo); boton(Boton.A); cuadros(20)
        captura("App_Captura1")
        val antes = SonidosNavegacion.pedidos
        boton(Boton.Izquierda)
        assertEquals(antes, SonidosNavegacion.pedidos, "antes de la primera no hay otra")
        repeat(6) { boton(Boton.Derecha) }
        cuadros(20); captura("App_Captura5")
        assertEquals(antes + 4, SonidosNavegacion.pedidos, "son 5: → avanza 4 veces y se queda en la última")
        // X y los demás no hacen nada debajo del visor
        boton(Boton.X); boton(Boton.LB)
        assertEquals(id, juegos.ficha)
        boton(Boton.B); cuadros(20)
        assertEquals(id, juegos.ficha, "B regresa a la página, no a la Biblioteca")
        // quedó en la quinta: A abre otra vez y ← lleva a la cuarta (la abre el teclado igual)
        tecla(Key.Enter); val n = SonidosNavegacion.pedidos
        tecla(Key.DirectionRight); assertEquals(n, SonidosNavegacion.pedidos, "la quinta sigue siendo la última")
        tecla(Key.DirectionLeft); assertEquals(n + 1, SonidosNavegacion.pedidos)
        tecla(Key.Escape); cuadros(20)
        // con el mouse: un clic en una captura, a la derecha pasa a la siguiente, en medio la cierra; «B Biblioteca» sale
        clic(160f, 525f); cuadros(20)
        val m = SonidosNavegacion.pedidos
        clic(1400f, 400f); assertEquals(m + 1, SonidosNavegacion.pedidos); cuadros(20)
        clic(720f, 400f); cuadros(20)
        assertEquals(id, juegos.ficha)
        clic(1350f, 770f)
        assertNull(juegos.ficha, "un clic en «B Biblioteca» también regresa")
    }

    @Test fun laCalificacionYElFavoritoEnOpciones() = probar {
        abrir()
        boton(Boton.X); cuadros(20)
        boton(Boton.A)
        assertTrue(motores.biblioteca.juego(id)!!.favorite)
        boton(Boton.Abajo)
        boton(Boton.Derecha); boton(Boton.Derecha); boton(Boton.Derecha); boton(Boton.Izquierda)
        assertEquals(2, motores.biblioteca.juego(id)!!.userRating, "← → cambian las estrellas sin salir de la fila")
        captura("App_BibliotecaOpciones")
        boton(Boton.B); cuadros(20)
        assertEquals(id, juegos.ficha, "B cierra Opciones")
        boton(Boton.B)
        assertNull(juegos.ficha)
    }

    @Test fun deOpcionesSeVaYSeRegresaAlMismoLugar() = probar {
        abrir()
        elegirOpcion(4); cuadros(10)
        captura("App_BibliotecaEditar")
        boton(Boton.B)
        // sigue en Opciones, en «Editar datos»: ↑ y A abre Partidas
        boton(Boton.Arriba); boton(Boton.A); cuadros(10)
        captura("App_BibliotecaPartidas")
        boton(Boton.B); boton(Boton.B); cuadros(20)
        assertEquals(id, juegos.ficha)
        boton(Boton.B)
        assertNull(juegos.ficha, "tres B: el panel, Opciones y la página")
    }

    @Test fun archivosLocalesAbreLaCarpetaDelJuego() = probar {
        val dir = Files.createTempDirectory("aio-juego").toFile()
        val abiertas = java.util.Collections.synchronizedList(mutableListOf<File>())
        motores.biblioteca.explorador = { abiertas += it }
        motores.biblioteca.actualizar(motores.biblioteca.juego(id)!!.copy(installDir = null, exePath = "/no/existe/hades.exe")); cuadros()
        abrir()
        elegirBoton(2)
        // lo dice abajo, un momento (2.8 s del reloj)
        var b = imagen()
        hasta("el aviso") { b = imagen(); (560..880 step 2).any { x -> (690..715).any { y -> Color(b.getRGB(x, y)).let { it.red > 200 && it.green > 200 && it.blue > 200 } } } }
        javax.imageio.ImageIO.write(imagen(), "png", File(System.getProperty("aio.capturas") ?: "build/aio-capturas", "App_BibliotecaSinCarpeta.png"))
        assertTrue(abiertas.isEmpty(), "sin carpeta no se abre nada")
        motores.biblioteca.actualizar(motores.biblioteca.juego(id)!!.copy(installDir = dir.path)); cuadros()
        boton(Boton.A)
        hasta("la carpeta") { abiertas.isNotEmpty() }
        assertEquals(listOf(dir), abiertas.toList())
        assertEquals(id, juegos.ficha)
    }

    @Test fun lbYRbPasanAlJuegoDeAlLado() = probar {
        abrir(OrigenFicha.Biblioteca)
        hasta("las capturas") { motores.descubrir.fichas.isNotEmpty() }
        val lista = juegos.listaFicha
        val otro = lista.first { motores.biblioteca.juego(it)!!.title == "Otro juego" }
        val paso = lista.indexOf(otro) - lista.indexOf(id)
        boton(Boton.Abajo) // en una captura, que el otro juego no tiene
        repeat(kotlin.math.abs(paso)) { boton(if (paso > 0) Boton.RB else Boton.LB); cuadros(20) }
        assertEquals(otro, juegos.ficha)
        repeat(20) { Thread.sleep(5); atender(); cuadros(1) }
        captura("App_BibliotecaSinSteam")
        // el enfoque está en Jugar: a la derecha, la banda sonora
        boton(Boton.Derecha); boton(Boton.A); cuadros(50)
        assertTrue(panelBanda() > 600)
    }

    @Test fun diezSimilaresYSeAbrenEnDescubrir() = probar(enLinea = false) {
        abrir()
        elegirOpcion(2)
        hasta("los parecidos") { motores.descubrir.juegos.isNotEmpty() && run { boton(Boton.Abajo); d.aparato == Aparato.Control } }
        repeat(30) { Thread.sleep(5); cuadros(1) }
        captura("App_FichaSimilares")
        // abajo del todo son 10: al abrir el enfocado, su lista tiene los 10
        boton(Boton.A)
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
        abrir(); elegirOpcion(2); cuadros(10)
        captura("App_FichaSimilares_sinFuentes")
        boton(Boton.A)
        assertEquals(Encima.Configuracion, estado.encima)
    }

    @Test fun laBandaSonoraBajaSeTocaYSube() = probar {
        abrir(); repeat(1) { boton(Boton.Derecha) }
        d.enviar(EventoEntrada(Boton.A, TipoEvento.Pulsar, Aparato.Control)); d.enviar(EventoEntrada(Boton.A, TipoEvento.Soltar, Aparato.Control))
        // baja desde arriba: cada cuadro llega más abajo, hasta 660 (880 en el diseño)
        cuadros(4)
        val alto = (1..4).map { cuadros(2); if (it == 2) javax.imageio.ImageIO.write(imagen(), "png", File(System.getProperty("aio.capturas") ?: "build/aio-capturas", "App_BandaSonoraBajando.png")); panelBanda() }
        assertTrue(alto.zipWithNext().all { (a, b) -> b >= a } && alto.first() < alto.last(), "baja: $alto")
        hasta("la banda sonora") { motores.bandas[id] != null }
        cuadros(50)
        assertTrue(panelBanda() in 620..664, "y se queda en su lugar: ${panelBanda()}")
        // el enfoque está en la primera: ↓ y A toca la segunda
        boton(Boton.Abajo); boton(Boton.A)
        assertEquals("yt:b2", musica.ahora.actual?.id)
        assertEquals(14, musica.ahora.cola.size)
        assertEquals("OLAK1", musica.ahora.desde?.id)
        captura("App_BandaSonora")
        boton(Boton.A)
        assertFalse(musica.ahora.sonando, "otra vez A: pausa")
        repeat(20) { boton(Boton.Abajo) }; cuadros(20)
        captura("App_BandaSonoraAbajo")
        // abrirla mientras sube la regresa desde donde iba
        boton(Boton.B); cuadros(6); boton(Boton.A); cuadros(60)
        assertTrue(panelBanda() in 620..664)
        boton(Boton.B); cuadros(8)
        val a = panelBanda(); cuadros(8); val b = panelBanda()
        assertTrue(b < a, "sube: $a, $b")
        cuadros(60)
        assertEquals(id, juegos.ficha, "B vuelve al juego")
        // el enfoque sigue en «Banda sonora», y al abrirla está en la que quedó puesta
        boton(Boton.A); cuadros(60); boton(Boton.A)
        assertEquals("yt:b2", musica.ahora.actual?.id); assertTrue(musica.ahora.sonando)
        // un clic debajo del panel también lo cierra
        clic(300f, 700f); cuadros(60)
        assertEquals(0, panelBanda())
        boton(Boton.B)
        assertNull(juegos.ficha)
    }

    @Test fun irAAlbumDesdeLaBandaSonoraYBRegresaAElla() = probar {
        abrir(); elegirBoton(1)
        hasta("la banda sonora") { motores.bandas[id] != null }
        cuadros(60)
        boton(Boton.Abajo); boton(Boton.X); cuadros(10)
        val opciones = opcionesDePista(motores.bandas[id], 1, musica)
        assertTrue(com.aio.juegos.OpcionPista.Album in opciones)
        assertEquals("Ir a álbum", com.aio.juegos.OpcionPista.Album.titulo)
        repeat(opciones.indexOf(com.aio.juegos.OpcionPista.Album)) { boton(Boton.Abajo) }
        captura("App_BandaSonoraIrAAlbum")
        boton(Boton.A); cuadros(10)
        assertEquals(Seccion.Musica, estado.seccion); assertNull(juegos.ficha)
        val p = estadoMusica.arriba as com.aio.musica.PantallaMusica.Coleccion
        assertEquals("OLAK1", p.ref.id); assertEquals("yt:b2", p.cancion?.id)
        boton(Boton.B); cuadros(60)
        assertEquals(id, juegos.ficha, "B regresa al juego"); assertNull(estadoMusica.arriba)
        assertTrue(panelBanda() in 620..664, "con su banda sonora abierta")
        boton(Boton.B); cuadros(60)
        assertEquals(0, panelBanda()); assertEquals(id, juegos.ficha)
    }

    /** Un tráiler de mentira: suena en cuanto se le pide y no se acaba. */
    private class TrailerFalso : com.aio.cine.VideoTarjeta {
        var cerrado = false; var volumen = 0; var corre = false
        override fun abrir(t: com.aio.cine.TrailerCorto, ancho: Int, alto: Int, conSonido: Boolean) = true
        override fun volumen(v: Int) { volumen = v }
        override val listo get() = true
        override val posicionMs get() = 5_000L
        override val duracionMs get() = 60_000L
        override val acabado get() = false
        override val cuadro = androidx.compose.ui.graphics.ImageBitmap(16, 9)
        override fun correr() { corre = true }
        override fun pausar() { corre = false }
        override fun volverAlInicio() {}
        override fun agrandar(ancho: Int, alto: Int) {}
        override fun achicar() {}
        override fun saltar(ms: Long) {}
        override fun cerrar() { cerrado = true }
    }

    @Test fun elTrailerDeLosSimilaresEmpiezaSolo() {
        val videos = mutableListOf<TrailerFalso>()
        val steam = SteamDePrueba()
        val conTrailer = object : ProveedorCatalogo by steam {
            override fun trailer(appId: String) = com.aio.juegos.motor.TrailerJuego("T", "https://ejemplo.invalid/$appId.m3u8", null)
        }
        probar(proveedor = conTrailer, cine = com.aio.datos.MotorCineMuestra().apply { video = { TrailerFalso().also { videos += it } } }) {
            abrir(); elegirOpcion(2)
            hasta("los parecidos y su tráiler, sin pulsar nada") { videos.any { it.corre } }
            assertFalse(musica.ahora.sonando, "la música se pausa mientras suena")
            captura("App_FichaSimilaresTrailer")
            val primero = videos.last { it.corre }
            boton(Boton.Abajo)
            hasta("el de la siguiente") { primero.cerrado && videos.last() !== primero && videos.last().corre }
            // X le quita el sonido
            hasta("con sonido") { videos.last().volumen > 0 }
            boton(Boton.X); hasta("sin sonido") { videos.last().volumen == 0 }
            boton(Boton.B)
            hasta("al salir se cierra") { videos.all { it.cerrado } }
            assertEquals(id, juegos.ficha)
        }
    }

    @Test fun lasOpcionesDeUnaCancionDeLaBandaSonora() = probar {
        abrir(); elegirBoton(1)
        hasta("la banda sonora") { motores.bandas[id] != null }
        cuadros(60)
        val sonaba = musica.ahora.actual?.id
        boton(Boton.Abajo); boton(Boton.X); cuadros(20)
        captura("App_BandaSonoraOpciones")
        // Sonar después, Agregar a la cola, Agregar a tu biblioteca…: la segunda va a la cola sin cambiar lo que suena
        boton(Boton.Abajo); boton(Boton.A); cuadros(20)
        assertTrue(musica.ahora.cola.any { it.id == "yt:b2" }, "va a la cola")
        assertEquals(sonaba, musica.ahora.actual?.id)
        assertTrue(panelBanda() > 600, "el panel sigue abierto")
        // la biblioteca
        assertFalse(musica.esMeGusta("yt:b2"))
        boton(Boton.X); repeat(2) { boton(Boton.Abajo) }; boton(Boton.A); cuadros(20)
        assertTrue(musica.esMeGusta("yt:b2"))
        // B cierra solo las opciones, y A vuelve a tocar la misma canción
        boton(Boton.X); boton(Boton.B); cuadros(20)
        assertTrue(panelBanda() > 600)
        boton(Boton.A); assertEquals("yt:b2", musica.ahora.actual?.id)
        // ver en Música (después de Descargar): cierra la página y abre la sección
        boton(Boton.X); repeat(4) { boton(Boton.Abajo) }; boton(Boton.A); cuadros(20)
        assertNull(juegos.ficha); assertEquals(Seccion.Musica, estado.seccion)
    }

    @Test fun laBandaSonoraQueNoSeEncuentraLoDiceYSeBuscaOtraVez() = probar(banda = Banda(false)) {
        abrir(); elegirBoton(1)
        hasta("la respuesta") { id in motores.bandas }
        assertNull(motores.bandas[id])
        cuadros(50)
        captura("App_BandaSonora_noEncontrada")
        motores.fuenteBanda = Banda(true)
        boton(Boton.A)
        hasta("la segunda vez") { motores.bandas[id] != null }
    }

    @Test fun seEligenPortadaFondoYLogo() = probar {
        abrir()
        elegirBoton(3)
        cuadros(10); repeat(40) { Thread.sleep(5); cuadros(1) }
        captura("App_CambiarPortada")
        boton(Boton.Derecha); boton(Boton.A)
        hasta("la portada") { motores.biblioteca.juego(id)!!.artwork.cover != null }
        cuadros(10); captura("App_CambiarPortada_elegida")
        boton(Boton.RB); repeat(40) { Thread.sleep(5); cuadros(1) }
        // otras 10 con X
        boton(Boton.X); repeat(40) { Thread.sleep(5); cuadros(1) }
        captura("App_CambiarFondo")
        boton(Boton.A)
        hasta("el fondo") { motores.biblioteca.juego(id)!!.artwork.hero != null }
        boton(Boton.RB); repeat(40) { Thread.sleep(5); cuadros(1) }
        captura("App_CambiarLogo")
        boton(Boton.A)
        hasta("el logo") { motores.biblioteca.juego(id)!!.artwork.logo != null }
        val g = motores.biblioteca.juego(id)!!
        assertTrue(listOf(g.artwork.cover, g.artwork.hero, g.artwork.logo).all { File(it!!.location).isFile })
        // cada juego tiene las suyas
        assertTrue(motores.biblioteca.juegos.filter { it.id != id }.all { it.artwork.cover == null && it.artwork.hero == null && it.artwork.logo == null })
        // LB regresa al fondo y con ↓ se llega a «Buscar otras 10»; con el mouse, la pestaña Portada
        boton(Boton.LB); cuadros(10); boton(Boton.Abajo); boton(Boton.A); repeat(40) { Thread.sleep(5); cuadros(1) }
        clic(380f, 72f); repeat(10) { Thread.sleep(5); cuadros(1) }
        captura("App_CambiarPortada_conMouse")
        boton(Boton.B); repeat(20) { Thread.sleep(5); cuadros(1) }
        captura("App_Biblioteca_conImagenes")
        assertEquals(id, juegos.ficha)
        // con el teclado: la F ya no hace nada aquí, X abre Opciones y Esc cierra y sale
        tecla(Key.F); tecla(Key.X); cuadros(20); tecla(Key.Escape); cuadros(20)
        assertNotNull(juegos.ficha)
        tecla(Key.Escape)
        assertNull(juegos.ficha)
    }

    /** Con internet de verdad (solo con «-Paio.red=true»): los parecidos, un tráiler, las imágenes de Steam y sus capturas. */
    @Test fun conInternet() {
        if (System.getProperty("aio.red") != "true") return
        probar(proveedor = com.aio.juegos.ProveedorReal) {
            motores.proveedorArte = com.aio.juegos.ProveedorArteReal
            motores.fuenteBanda = com.aio.juegos.FuenteBandaYouTube
            motores.biblioteca.juego(id)!!.let { g -> motores.biblioteca.actualizar(g.copy(steamAppId = "1145360", artwork = com.aio.juegos.motor.tiendas.SteamLibrary.defaultArtwork("1145360"))) }
            fun esperar(ms: Int) = repeat(ms / 100) { Thread.sleep(95); atender(); cuadros(1); if (it % 10 == 0) System.gc() }
            abrir(OrigenFicha.Biblioteca); esperar(9000)
            captura("Red_Biblioteca")
            boton(Boton.Abajo); boton(Boton.Derecha); boton(Boton.A); esperar(5000)
            captura("Red_Captura")
            boton(Boton.B); cuadros(20); repeat(3) { boton(Boton.Arriba) }; repeat(4) { boton(Boton.Izquierda) }
            elegirBoton(1); esperar(12_000)
            captura("Red_BandaSonora")
            boton(Boton.B); cuadros(60)
            repeat(2) { boton(Boton.Derecha) }; boton(Boton.A); esperar(6000)
            captura("Red_CambiarPortada")
            boton(Boton.RB); esperar(6000)
            captura("Red_CambiarFondo")
            boton(Boton.RB); esperar(4000)
            captura("Red_CambiarLogo")
        }
    }
}
