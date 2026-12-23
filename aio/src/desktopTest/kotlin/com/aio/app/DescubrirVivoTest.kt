@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.aio.app

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.cine.EstadoCine
import com.aio.cine.TrailerCorto
import com.aio.cine.VideoTarjeta
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MotorMusicaMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.juegos.CategoriaDescubrir
import com.aio.juegos.EsperaPortadaMs
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.FilaVerMas
import com.aio.juegos.GeneroJuego
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.ProveedorCatalogo
import com.aio.juegos.ProveedorReal
import com.aio.juegos.VistaDescubrir
import com.aio.juegos.motor.CapturaJuego
import com.aio.juegos.motor.CoincidenciaSteam
import com.aio.juegos.motor.DownloadSource
import com.aio.juegos.motor.DuracionJuego
import com.aio.juegos.motor.FichaTienda
import com.aio.juegos.motor.InfoSteam
import com.aio.juegos.motor.PreciosJuego
import com.aio.juegos.motor.TrailerJuego
import com.aio.musica.EstadoMusica
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Descubrir dentro de AIO: de la pantalla principal a «Ver más» y a la página del juego y de regreso, y sus tráileres. */
class DescubrirVivoTest {
    /** Un video de mentira: corre [rapidez] veces más rápido que el reloj y al llegar al final se queda ahí. */
    private class VideoFalso(val rapidez: Int, override val duracionMs: Long = 60_000L) : VideoTarjeta {
        var abiertos = 0; var vueltas = 0; var cerrado = false; var volumen = 0; var enPausa = true; var grande = false; var saltos = 0L
        private var desde = 0L; private var base = 0L
        override fun abrir(t: TrailerCorto, ancho: Int, alto: Int, conSonido: Boolean): Boolean { abiertos++; base = 0; return true }
        override fun volumen(v: Int) { volumen = v }
        override val listo get() = !enPausa || base > 0
        override val posicionMs get() = (base + if (enPausa) 0 else (System.nanoTime() - desde) / 1_000_000 * rapidez).coerceAtMost(duracionMs)
        override val acabado get() = posicionMs >= duracionMs
        override val cuadro: ImageBitmap? = ImageBitmap(16, 9)
        override fun correr() { desde = System.nanoTime(); enPausa = false }
        override fun pausar() { base = posicionMs; enPausa = true }
        override fun volverAlInicio() { vueltas++; base = 0; desde = System.nanoTime(); enPausa = false }
        override fun agrandar(ancho: Int, alto: Int) { grande = true }
        override fun achicar() { grande = false }
        override fun saltar(ms: Long) { val p = posicionMs; base = (p + ms).coerceAtLeast(0); desde = System.nanoTime(); saltos += ms }
        override fun cerrar() { cerrado = true }
    }

    /** Steam y las tiendas sin red. Los que terminan en 3 no tienen tráiler. */
    private class SinRed : ProveedorCatalogo {
        private fun n(app: String) = app.toInt() - 900_000
        override fun buscar(nombre: String) = CoincidenciaSteam("${900_000 + nombre.filter { it.isDigit() }.toInt()}", nombre, 19_900)
        override fun detalles(appId: String) = InfoSteam(
            appId, "Juego %02d".format(n(appId)), generos = setOf(if (n(appId) % 2 == 0) 1 else 3), lanzamiento = LocalDate.of(2024, 1, 1 + n(appId) % 28), precioCentavos = 19_900,
            positivas = 900 + n(appId), negativas = 50, descripcion = "De qué trata el juego ${n(appId)}.",
        )
        override fun etiquetas(appId: String) = Triple(listOf(if (n(appId) % 2 == 0) "Action" else "RPG", "Roguelike"), 900 + n(appId), 50)
        override fun tiendas() = emptyMap<String, String>()
        override fun ofertas(appId: String, tiendas: Map<String, String>) = PreciosJuego(emptyList())
        override fun tipoCambio(): Double? = 18.0
        override fun trailer(appId: String) = if (n(appId) % 10 == 3) null else TrailerJuego("T", "https://ejemplo.invalid/$appId.m3u8", null)
        override fun ficha(appId: String, previa: FichaTienda) = previa.copy(
            desarrollador = "Estudio de prueba", editor = "Editora", acerca = "El universo del juego.\nUna historia larga.", capturas = List(7) { CapturaJuego("/no/existe/$it-m.jpg", "/no/existe/$it.jpg") },
            trailer = trailer(appId), steamMs = System.currentTimeMillis(),
        )
        override fun duracion(nombre: String) = DuracionJuego(12.0, null)
    }

    private class Prueba(
        val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val juegos: EstadoJuegos, val motores: MotoresJuegos, val musica: MotorMusicaMuestra, val videos: MutableList<VideoFalso>, val abiertos: MutableList<String>,
    ) {
        var t = 0L
        var conTeclado = false
        fun cuadros(n: Int = 4) = repeat(n) { t += 16_666_667L; e.render(t).close() }
        fun boton(b: Boton) {
            if (conTeclado) return tecla(Teclas.getValue(b))
            d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control)); d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control)); cuadros()
        }
        fun tecla(k: Key) { e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown)); e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp)); cuadros() }
        fun atender() { val cola = java.awt.Toolkit.getDefaultToolkit().systemEventQueue; while (cola.peekEvent() != null) (cola.nextEvent as? java.awt.ActiveEvent)?.dispatch() }
        fun hasta(que: String, ms: Long = 20_000, si: () -> Boolean) {
            val limite = System.currentTimeMillis() + ms
            while (!si()) { check(System.currentTimeMillis() < limite) { "no llegó: $que" }; atender(); Thread.sleep(8); cuadros(1) }
            cuadros(2)
        }
        fun esperar(ms: Long) { val f = System.currentTimeMillis() + ms; while (System.currentTimeMillis() < f) { atender(); Thread.sleep(8); cuadros(1) } }
        fun captura(nombre: String) {
            repeat(10) { t += 60_000_000L; e.render(t).close() }
            val png = e.render(t).encodeToData(EncodedImageFormat.PNG) ?: return
            File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }.resolve("$nombre.png").writeBytes(png.bytes)
        }
        val dd get() = juegos.descubrir
        fun abrirDescubrir() { estado.seccion = Seccion.Juegos; juegos.pestana = PestanaJuegos.Descubrir; cuadros(6) }
        companion object {
            val Teclas = mapOf(
                Boton.Arriba to Key.DirectionUp, Boton.Abajo to Key.DirectionDown, Boton.Izquierda to Key.DirectionLeft, Boton.Derecha to Key.DirectionRight, Boton.A to Key.Enter, Boton.B to Key.Escape,
                Boton.X to Key.X, Boton.Y to Key.F, Boton.LB to Key.Q, Boton.RB to Key.E, Boton.Vista to Key.V,
            )
        }
    }

    private fun probar(
        proveedor: ProveedorCatalogo = SinRed(), enLinea: Boolean = false, rapidez: Int = 1, nombres: List<String> = (1..90).map { "Juego %02d".format(it) }, video: ((MutableList<VideoFalso>) -> VideoTarjeta)? = null, cuerpo: Prueba.() -> Unit,
    ): Unit = enHiloUi {
        val motores = MotoresJuegos.crear(false, proveedor)
        for ((f, resto) in listOf("Fuente A" to 0, "Fuente B" to 1)) {
            val id = "f$resto"
            motores.descubrir.guardadas.upsert(DownloadSource(id = id, name = f, url = null, trust = com.aio.juegos.motor.SourceTrust.TRUSTED))
            motores.descubrir.guardadas.writeCache(id, """{"name":"$f","downloads":[${nombres.filterIndexed { i, _ -> i % 3 != resto }.mapIndexed { i, n -> """{"title":"$n","uris":["https://ejemplo.invalid/$i.zip"],"uploadDate":"2026-01-%02dT%02d:00:00.000Z","fileSize":"${3 + i} GB"}""".format(28 - i % 28, 23 - i / 28) }.joinToString(",")}]}""")
        }
        val estado = EstadoAio(persistir = false).apply { motoresDePrueba = motores }
        val juegos = EstadoJuegos(); val d = Despachador(); val musica = MotorMusicaMuestra()
        val videos = mutableListOf<VideoFalso>(); val abiertos = mutableListOf<String>()
        val cine = MotorCineMuestra().apply { this.video = { video?.invoke(videos) ?: VideoFalso(rapidez).also { videos += it } } }
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(cine = cine, abrirEnlace = { abiertos += it }, estado = estado, juegos = juegos, estadoCine = EstadoCine(), musica = musica, estadoMusica = EstadoMusica(), despachador = d)
        }
        try {
            Prueba(e, d, estado, juegos, motores, musica, videos, abiertos).run {
                cuadros()
                hasta("las fuentes") { motores.descubrir.cargado }
                motores.fichaEnLinea = enLinea
                cuerpo()
            }
        } finally { e.close(); System.gc() }
    }

    private fun Prueba.recorrido() {
        abrirDescubrir()
        assertEquals("recientes", dd.foco.fila, "se empieza en la primera portada")
        boton(Boton.Derecha); boton(Boton.Derecha); boton(Boton.Izquierda)
        assertEquals(1, dd.foco.indice("recientes"))
        // arriba están los botones del destacado (con datos de Steam) o las categorías; abajo del todo, «Ver más»
        boton(Boton.RB); assertEquals(CategoriaDescubrir.Novedades, dd.categoria)
        boton(Boton.LB); assertEquals(CategoriaDescubrir.Destacados, dd.categoria)
        var n = 0
        while (dd.foco.fila != FilaVerMas && n++ < 20) boton(Boton.Abajo)
        assertEquals(FilaVerMas, dd.foco.fila, "bajando se llega a «Ver más»")
        boton(Boton.A)
        assertEquals(VistaDescubrir.VerMas, dd.vista)
        assertTrue(dd.deslizando, "con la animación del Inicio a la Biblioteca")
        // mientras se desliza, los botones no hacen nada
        boton(Boton.B); assertEquals(VistaDescubrir.VerMas, dd.vista)
        cuadros(30); assertFalse(dd.deslizando)

        // la rejilla: tres columnas; a la derecha de la última, los precios
        assertEquals("tarjetas", dd.focoVerMas.fila)
        boton(Boton.Abajo); assertEquals(3, dd.focoVerMas.indice("tarjetas"))
        boton(Boton.Derecha); boton(Boton.Derecha); boton(Boton.Derecha)
        assertTrue(dd.comparando)
        boton(Boton.A); assertEquals(1, abiertos.size, "A en una tienda abre su página"); assertTrue(abiertos.single().startsWith("https://store.steampowered.com/"))
        boton(Boton.B); assertFalse(dd.comparando)
        boton(Boton.X); assertTrue(dd.comparando); boton(Boton.Izquierda); assertFalse(dd.comparando)

        // A: la página del juego; B regresa al mismo juego
        val lugar = dd.focoVerMas.indice("tarjetas")
        boton(Boton.A)
        val id = assertNotNull(juegos.descarga)
        cuadros(6)
        boton(Boton.RB); assertTrue(juegos.descarga != id, "RB: el juego de al lado")
        boton(Boton.LB); assertEquals(id, juegos.descarga)
        // X: las fuentes (la página de siempre) y B de regreso a la del juego
        boton(Boton.X); assertEquals(id, juegos.fuentesDe); cuadros(4)
        boton(Boton.B); assertNull(juegos.fuentesDe); assertEquals(id, juegos.descarga)
        boton(Boton.B); assertNull(juegos.descarga)
        assertEquals(lugar, dd.focoVerMas.indice("tarjetas")); assertEquals(VistaDescubrir.VerMas, dd.vista)
        boton(Boton.B)
        assertEquals(VistaDescubrir.Principal, dd.vista); assertTrue(dd.deslizando); cuadros(30); assertFalse(dd.deslizando)
        assertEquals(FilaVerMas, dd.foco.fila, "de vuelta donde estabas")
        boton(Boton.B); assertEquals("recientes", dd.foco.fila, "B: a la primera fila")
        boton(Boton.B); assertTrue(estado.menuPrincipal, "y ahí, el menú")
    }

    @Test fun deDescubrirAVerMasYALaPaginaConElControl() = probar { recorrido() }
    @Test fun lomismoConElTeclado() = probar { conTeclado = true; recorrido() }

    @Test fun laAnimacionCorreLasDosPantallas() = probar {
        abrirDescubrir()
        dd.abrirVerMas(); cuadros(3)
        // a la mitad se ven las dos: la que se va (arriba) y la que llega (abajo)
        cuadros(9); assertTrue(dd.deslizando); val png = e.render(t).encodeToData(EncodedImageFormat.PNG)!!
        File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }.resolve("App_DescubrirDeslizando.png").writeBytes(png.bytes)
        cuadros(25); assertFalse(dd.deslizando)
    }

    @Test fun seBuscaYSeFiltra() = probar {
        abrirDescubrir()
        boton(Boton.Y); cuadros(30)
        assertEquals(VistaDescubrir.VerMas, dd.vista); assertTrue(d.escribiendo, "Y va directo a escribir")
        dd.busqueda = "juego 4"; cuadros(4)
        tecla(Key.Escape); assertFalse(d.escribiendo); assertEquals(VistaDescubrir.VerMas, dd.vista, "Esc suelta la caja y nada más")
        boton(Boton.Abajo); boton(Boton.A)
        assertTrue("4" in juegos.descarga!!); boton(Boton.B)
        // LB / RB cambian el género; el menú de orden y el panel de filtros se abren y se cierran
        boton(Boton.RB); assertEquals(setOf(GeneroJuego.Accion), dd.generos); boton(Boton.LB); assertEquals(emptySet(), dd.generos)
        dd.focoVerMas.enfocar("barra", 3); cuadros(2); boton(Boton.A); assertNotNull(dd.menu); boton(Boton.Abajo); boton(Boton.A); assertNull(dd.menu)
        dd.focoVerMas.enfocar("barra", 4); cuadros(2); boton(Boton.A); assertTrue(dd.panelFiltros); boton(Boton.B); assertFalse(dd.panelFiltros); assertEquals(VistaDescubrir.VerMas, dd.vista)
    }

    private fun Prueba.conMusica() { com.aio.datos.MuestraMusica.let { musica.reanudar() }; cuadros(); check(musica.ahora.sonando) { "la música de muestra no suena" } }

    @Test fun laPortadaSeAbreConSuTrailerYPausaLaMusica() = probar(enLinea = true) {
        conMusica()
        abrirDescubrir()
        hasta("el tráiler") { videos.isNotEmpty() && videos.last().volumen > 0 }
        assertFalse(musica.ahora.sonando, "la música se pausa mientras suena")
        captura("App_DescubrirTrailer")
        // otra portada: el de antes se cierra y abre el suyo; la música no vuelve entre uno y otro
        val primero = videos.last()
        boton(Boton.Derecha)
        hasta("el siguiente") { videos.size == 2 && videos.last().volumen > 0 }
        assertTrue(primero.cerrado); assertFalse(musica.ahora.sonando)
        // X: sin sonido, y la música sigue
        boton(Boton.X)
        hasta("la música otra vez") { musica.ahora.sonando }
        assertEquals(0, videos.last().volumen)
        boton(Boton.X); hasta("se oye otra vez") { videos.last().volumen > 0 && !musica.ahora.sonando }
        // fuera de Descubrir: se cierra y la música sigue enseguida
        juegos.pestana = PestanaJuegos.Biblioteca
        hasta("cerrado y con música", 3_000) { videos.last().cerrado && musica.ahora.sonando }
    }

    /** Quieto 5 s en una portada; pasar a otra empieza la cuenta de nuevo. */
    @Test fun laPortadaEsperaCincoSegundosYMoverseLaCancela() = probar(enLinea = true) {
        assertEquals(5_000L, EsperaPortadaMs); assertEquals(3_000L, com.aio.cine.MovimientoCine.ExpandirMs, "en Cine siguen siendo 3")
        abrirDescubrir()
        esperar(3_500); assertTrue(videos.isEmpty(), "todavía no")
        boton(Boton.Derecha); val desde = System.currentTimeMillis()
        esperar(3_500); assertTrue(videos.isEmpty(), "la cuenta empezó otra vez")
        captura("App_DescubrirEspera")
        hasta("se abre") { videos.isNotEmpty() }
        assertTrue(System.currentTimeMillis() - desde >= 4_900, "${System.currentTimeMillis() - desde} ms")
    }

    private fun Prueba.clic(x: Float, y: Float) {
        val p = androidx.compose.ui.geometry.Offset(x, y)
        e.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Move, p); cuadros(1)
        e.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Press, p, button = androidx.compose.ui.input.pointer.PointerButton.Primary); cuadros(1)
        e.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Release, p, button = androidx.compose.ui.input.pointer.PointerButton.Primary); cuadros()
    }

    /** A pantalla completa es el mismo video: al volver sigue donde iba, con la portada enfocada y abierta. */
    private fun Prueba.irYVolver() {
        conMusica(); abrirDescubrir()
        boton(Boton.Derecha)
        hasta("el tráiler") { videos.isNotEmpty() && videos.last().volumen > 0 }
        val v = videos.single(); esperar(600)
        val antes = v.posicionMs
        boton(Boton.Vista); cuadros(20)
        assertTrue(v.grande, "Vista lo agranda"); captura("App_TrailerGrande")
        // lo de atrás no recibe ningún botón
        boton(Boton.RB); assertEquals(CategoriaDescubrir.Destacados, dd.categoria)
        boton(Boton.Derecha); assertEquals(10_000L, v.saltos); assertEquals(1, dd.foco.indice("recientes"))
        boton(Boton.A); assertTrue(v.enPausa); val quieto = v.posicionMs; esperar(2_200); assertEquals(quieto, v.posicionMs)
        captura("App_TrailerGrandePausa")
        assertFalse(musica.ahora.sonando, "en pausa la música no regresa")
        boton(Boton.B)
        assertFalse(v.grande); assertFalse(v.enPausa, "sigue corriendo"); assertFalse(v.cerrado)
        assertEquals(1, videos.size); assertEquals(1, v.abiertos); assertEquals(0, v.vueltas, "no empezó otra vez")
        assertTrue(v.posicionMs >= quieto && quieto >= antes + 10_000)
        assertEquals("recientes", dd.foco.fila); assertEquals(1, dd.foco.indice("recientes")); assertFalse(estado.menuPrincipal); assertNull(juegos.descarga)
        esperar(800); captura("App_TrailerDeVuelta")
        assertFalse(musica.ahora.sonando); assertTrue(v.volumen > 0)
        juegos.pestana = PestanaJuegos.Biblioteca
        hasta("cerrado y con música", 4_000) { v.cerrado && musica.ahora.sonando }
    }
    @Test fun elTrailerAPantallaCompletaVuelveDondeIba() = probar(enLinea = true) { irYVolver() }
    @Test fun elTrailerAPantallaCompletaConElTeclado() = probar(enLinea = true) { conTeclado = true; irYVolver() }

    @Test fun elTrailerAPantallaCompletaConElRaton() = probar(enLinea = true) {
        abrirDescubrir()
        hasta("el tráiler") { videos.lastOrNull()?.let { it.volumen > 0 } == true }; esperar(500)
        val v = videos.single()
        clic(120f, 60f + (572 + 44 + 8 + 32) * 0.75f)
        assertTrue(v.grande, "un clic en «Pantalla completa»"); assertNull(juegos.descarga, "y no abre el juego")
        cuadros(20); clic(700f, 400f); assertTrue(v.enPausa, "un clic en el video lo pausa"); clic(700f, 400f); assertFalse(v.enPausa)
        clic(90f, 54f); assertFalse(v.grande, "«Volver»"); assertFalse(v.cerrado); assertEquals(1, v.abiertos)
    }

    /** Ya pasó su parte corta: se abre otra vez, completo, y al terminar regresa solo. */
    @Test fun elTrailerQueYaTerminoSeAbreOtraVez() = probar(enLinea = true, rapidez = 40) {
        abrirDescubrir()
        hasta("terminó su parte corta") { videos.firstOrNull()?.cerrado == true }
        assertEquals(1, videos.size)
        boton(Boton.Vista)
        hasta("a pantalla completa") { videos.size == 2 && videos.last().grande }
        hasta("terminó") { videos.last().cerrado }
        assertTrue(videos.last().posicionMs >= 60_000, "hasta el final, no solo 40 s"); assertFalse(videos.last().grande)
        boton(Boton.Derecha); assertEquals(1, dd.foco.indice("recientes"), "los botones ya son de Descubrir")
    }

    /** La misma barra de Biblioteca, Descargas y Estadísticas. */
    @Test fun laBarraDePestanasEsLaDeSiempre() = probar {
        abrirDescubrir()
        d.enviar(EventoEntrada(Boton.LT, TipoEvento.Pulsar, Aparato.Control)); cuadros(); assertEquals(PestanaJuegos.Biblioteca, juegos.pestana)
        abrirDescubrir()
        repeat(6) { boton(Boton.Arriba) }
        assertEquals("pestanas", dd.foco.fila); assertEquals(1, dd.foco.indice("pestanas"), "se entra a Descubrir")
        captura("App_DescubrirBarra")
        boton(Boton.Derecha); boton(Boton.A); assertEquals(PestanaJuegos.Descargas, juegos.pestana)
        abrirDescubrir(); clic(125f, 35f); assertEquals(PestanaJuegos.Biblioteca, juegos.pestana, "con el ratón")
        // la categoría, sin LB y RB: A en su botón
        abrirDescubrir(); dd.foco.enfocar("categorias", 0); cuadros(); val antes = dd.categoria; boton(Boton.A); assertTrue(antes != dd.categoria)
        // y en «Ver más»
        dd.abrirVerMas(); cuadros(40); repeat(6) { boton(Boton.Arriba) }; assertEquals("pestanas", dd.focoVerMas.fila)
        captura("App_VerMasBarra")
        boton(Boton.Izquierda); boton(Boton.A); assertEquals(PestanaJuegos.Biblioteca, juegos.pestana)
    }

    @Test fun sinTrailerSeQuedaLaPortada() = probar(enLinea = true, nombres = (0..9).map { "Juego %d3".format(it) }) {
        conMusica(); abrirDescubrir(); esperar(EsperaPortadaMs + 1_500)
        assertTrue(videos.isEmpty()); assertTrue(musica.ahora.sonando)
    }

    @Test fun elMiniTrailerSeVeDosVecesYSeQuedaQuieto() = probar(enLinea = true, rapidez = 60) {
        conMusica(); abrirDescubrir()
        boton(Boton.A); assertNotNull(juegos.descarga)
        hasta("la segunda vuelta") { videos.lastOrNull()?.vueltas == 1 }
        val v = videos.last()
        hasta("se queda quieto") { v.enPausa }
        esperar(2_500)
        assertEquals(1, v.vueltas, "una vez y otra más: dos en total")
        assertFalse(v.cerrado, "se queda en su último cuadro"); assertTrue(v.posicionMs > 0)
        assertTrue(musica.ahora.sonando, "al terminar, la música sigue")
        // en el cuadro, A lo empieza otra vez
        boton(Boton.Derecha); boton(Boton.Derecha)
        val antes = videos.size
        boton(Boton.A); hasta("otra vez") { videos.size > antes || abiertos.isNotEmpty() || juegos.fuentesDe != null }
        assertTrue(videos.size > antes, "A en el cuadro del tráiler")
        boton(Boton.B); assertNull(juegos.descarga)
    }

    @Test fun laPaginaTraeSusDatosYSusCapturas() = probar(enLinea = true) {
        abrirDescubrir(); boton(Boton.A)
        val id = juegos.descarga!!
        hasta("sus datos") { motores.descubrir.fichas[id]?.let { it.steamMs > 0 && it.horasMs > 0 } == true }
        esperar(1_500)
        val p = datosDePagina(motores, motores.descubrir.juego(id)!!, emptyList())
        fun dato(t: String) = p.datos.first { it.titulo == t }.valor
        assertEquals("12 h", dato("Historia principal")); assertEquals("—", dato("Completarlo al 100 %"), "lo que no se sabe no se inventa")
        assertEquals("$ 199 · Steam", dato("Precio más bajo")); assertEquals("Comprar · $ 199 en Steam", p.comprar); assertEquals("Editora", dato("Editor"))
        captura("App_PaginaFuente")
        // hasta las capturas: A a pantalla completa, ← → y B de regreso
        val antes = juegos.descarga
        repeat(8) { boton(Boton.Abajo) }
        boton(Boton.Arriba); boton(Boton.A); cuadros(6)
        captura("App_PaginaFuenteCaptura")
        boton(Boton.Derecha); boton(Boton.B); assertEquals(antes, juegos.descarga, "B cierra la captura, no la página")
        boton(Boton.B); assertNull(juegos.descarga)
        // lo guardado se lee sin red
        assertTrue(File(motores.descubrir.guardadas.cacheFile("x").parent.parent.parent.toFile(), "Manifiestos/fichas").walk().any { it.extension == "json" } || motores.biblioteca.carpetas.manifests.resolve("fichas").toFile().listFiles().orEmpty().isNotEmpty())
    }

    /** Con internet de verdad (solo «-Paio.red=true»): Steam, GOG y HowLongToBeat, el tráiler de Steam con libmpv y sus capturas. */
    @Test fun conInternet() {
        if (System.getProperty("aio.red") != "true") return
        val trailersVistos = mutableListOf<VideoTarjeta>()
        val nombres = listOf("Curse of the Dead Gods", "Cult of the Lamb", "Pyre", "Transistor", "Bastion", "Hades II", "Dead Cells", "Hollow Knight", "Children of Morta", "Dave the Diver", "Balatro", "Celeste")
        probar(ProveedorReal, enLinea = true, nombres = nombres, video = { com.aio.cine.VideoTarjetaMpv({ null }, mapOf("keep-open" to "yes", "ao" to "null")).also { trailersVistos += it } }) {
            // las consultas a Steam de Descubrir, a mano (el motor de prueba no las hace solo)
            motores.descubrir.pedir(motores.descubrir.juegos.map { it.clave })
            val hilo = kotlin.concurrent.thread { kotlinx.coroutines.runBlocking { while (motores.descubrir.procesarUno()) Unit } }
            hasta("los datos de Steam", 120_000) { !hilo.isAlive }
            abrirDescubrir(); esperar(12_000); captura("Red_Descubrir")
            // libmpv de verdad: a pantalla completa y de vuelta, el mismo video en el segundo en que iba
            val t = trailersVistos.last(); val antes = t.posicionMs; boton(Boton.Vista); esperar(4_000); captura("Red_TrailerGrande")
            boton(Boton.Derecha); esperar(3_000); val lejos = t.posicionMs; println("RED tráiler: $antes → $lejos de ${t.duracionMs} ms, cuadro ${t.cuadro?.width}×${t.cuadro?.height}")
            boton(Boton.A); esperar(700); val quieto = t.posicionMs; esperar(1_000); assertEquals(quieto, t.posicionMs)
            boton(Boton.B); esperar(1_500); println("RED de vuelta: ${t.posicionMs} ms, cuadro ${t.cuadro?.width}×${t.cuadro?.height}"); captura("Red_TrailerDeVuelta")
            assertTrue(lejos > antes + 12_000 && t.posicionMs > quieto && t.posicionMs < quieto + 6_000, "$antes $lejos $quieto ${t.posicionMs}")
            boton(Boton.Abajo); esperar(6_000); captura("Red_DescubrirFila2")
            dd.abrirVerMas(); esperar(4_000); captura("Red_VerMas")
            juegos.abrirDescarga(motores.descubrir.juegos.first { it.nombre == "Hades II" }.clave, motores.descubrir.juegos.map { it.clave })
            esperar(20_000); captura("Red_PaginaFuente")
            motores.descubrir.fichas.forEach { (k, f) -> println("$k → ${f.horas} ${f.gog} ${f.capturas.size} capturas ${f.clasificacion} ${f.trailer?.url}") }
        }
    }
}
