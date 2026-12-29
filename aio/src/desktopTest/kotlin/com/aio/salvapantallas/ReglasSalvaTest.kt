package com.aio.salvapantallas

import com.aio.app.AjustesGenerales
import com.aio.cine.EstadoCarga
import com.aio.cine.FilaCine
import com.aio.cine.SeguirViendoCine
import com.aio.cine.TituloCine
import com.aio.cine.VistaBibliotecaCine
import com.aio.cine.VistaInicioCine
import com.aio.cine.calendario.Estreno
import com.aio.cine.calendario.TipoEstreno
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.salvapantallas.CategoriaSalva.Musica
import com.aio.salvapantallas.CategoriaSalva.Peliculas
import com.aio.salvapantallas.CategoriaSalva.Series
import com.aio.salvapantallas.CategoriaSalva.Videojuegos
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.Instant
import java.time.LocalDate
import java.util.Properties
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** El temporizador (con un reloj de mentira) y qué salvapantallas toca, sin pantalla. */
class ReglasSalvaTest {
    private var ahora = 1_000L
    private val s = EstadoSalvapantallas { ahora }
    private var impide = false
    private fun paso() = s.paso(60_000) { impide }
    private fun b(t: TipoEvento, x: Boton = Boton.A) = s.boton(EventoEntrada(x, t, Aparato.Control))

    @Test fun saleAlMinutoYSePreparaDiezSegundosAntes() {
        assertEquals(50_000, paso()); assertEquals(FaseSalva.Quieto, s.fase)
        ahora += 50_000; assertEquals(10_000, paso()); assertEquals(FaseSalva.Preparando, s.fase)
        ahora += 9_999; assertEquals(1, paso()); assertFalse(s.activo)
        ahora += 1; assertEquals(0, paso()); assertTrue(s.activo)
    }

    @Test fun usarAioEmpiezaLaEsperaOtraVez() {
        ahora += 55_000; paso(); assertEquals(FaseSalva.Preparando, s.fase)
        assertFalse(b(TipoEvento.Pulsar), "el botón llega a la app"); assertEquals(FaseSalva.Quieto, s.fase)
        ahora += 49_000; assertEquals(1_000, paso())
        s.palanca(); assertEquals(50_000, paso())
        ahora += 60_000; paso(); assertTrue(s.activo)
        s.palanca(); assertFalse(s.activo, "la palanca derecha también lo cierra")
    }

    @Test fun elBotonQueLoCierraNoPasaNiAlSoltarlo() {
        ahora += 60_000; paso()
        assertTrue(b(TipoEvento.Pulsar)); assertFalse(s.activo)
        assertTrue(b(TipoEvento.Repetir)); assertTrue(b(TipoEvento.Soltar))
        assertFalse(b(TipoEvento.Pulsar), "el segundo ya es para la app"); assertFalse(b(TipoEvento.Soltar))
    }

    @Test fun probarAhoraNoSeCierraAlSoltarElBotonQueLoPidio() {
        assertFalse(b(TipoEvento.Pulsar)); s.probar(); s.activar()
        assertFalse(b(TipoEvento.Soltar), "la app recibe el soltar que le faltaba"); assertTrue(s.activo)
        assertTrue(b(TipoEvento.Pulsar, Boton.Abajo)); assertFalse(s.activo); assertFalse(s.prueba)
    }

    @Test fun loQueLoImpideCuentaComoUso() {
        impide = true; ahora += 60_000; assertEquals(50_000, paso()); assertFalse(s.activo)
        impide = false; ahora += 50_000; assertEquals(10_000, paso()); ahora += 10_000; paso(); assertTrue(s.activo)
        val nada = ImpedimentosSalva()
        assertFalse(nada.alguno)
        for (x in listOf(
            nada.copy(musicaSonando = true), nada.copy(enMusica = true), nada.copy(video = true), nada.copy(juegoAbierto = true),
            nada.copy(mini = true), nada.copy(ventanaEncima = true), nada.copy(losslessActivo = true), nada.copy(detras = true),
        )) assertTrue(x.alguno, "$x")
    }

    private val todas = CategoriaSalva.entries.toSet()
    private fun peli(n: String) = PeliculaSalva(n, n, "", "", "fondo-$n", null)
    private fun cancion(n: String) = CancionSalva(n, n, "", "", "", "portada-$n")
    private fun juego(n: String, capturas: Int = 0) = JuegoSalva(n, n, List(capturas) { "$n-$it" }, "arte-$n")
    private val serie = SerieSalva("Andor", "T2 · E5", "img")
    private val datos = DatosSalva(List(3) { peli("p$it") }, listOf(serie), listOf(peli("s1")), List(5) { juego("j$it", 4) }, List(4) { cancion("c$it") })

    @Test fun vaTodoMezcladoYSoloLoEncendido() {
        val e = ReglasSalva.elementos(datos, todas)
        assertEquals(mapOf(Peliculas to 3, Series to 2, Videojuegos to 5, Musica to 4), e.groupingBy { it.categoria }.eachCount())
        for (c in CategoriaSalva.entries) assertEquals(setOf(c), ReglasSalva.elementos(datos, setOf(c)).map { it.categoria }.toSet(), "solo $c")
        // una categoría sin nada se salta, y sin ninguna no hay qué mostrar
        assertEquals(setOf(Peliculas), ReglasSalva.elementos(DatosSalva(listOf(peli("a"))), todas).map { it.categoria }.toSet())
        assertTrue(ReglasSalva.elementos(DatosSalva(), todas).isEmpty()); assertTrue(ReglasSalva.elementos(datos, emptySet()).isEmpty())
        assertNull(BarajaSalva(emptyList()).siguiente())
    }

    @Test fun loQueNoTieneImagenNoEntraYCadaCosaLlevaSuDiseno() {
        val e = ReglasSalva.elementos(
            DatosSalva(List(4) { peli("p$it").copy(poster = "cartel$it") } + peli("sin").copy(fondo = null), listOf(serie.copy(imagen = null)), emptyList(), listOf(juego("tres", 3), juego("una", 1), juego("nada").copy(arte = null)), listOf(cancion("c").copy(portada = null))),
            todas,
        ).associateBy { it.clave }
        assertEquals(setOf("Peliculas:p0", "Peliculas:p1", "Peliculas:p2", "Peliculas:p3", "Peliculas:muro", "Videojuegos:tres", "Videojuegos:una"), e.keys)
        assertIs<EscenaSalva.Pelicula2>(e.getValue("Peliculas:muro").escena)
        assertIs<EscenaSalva.Videojuegos>(e.getValue("Videojuegos:tres").escena)
        assertEquals("arte-una", assertIs<EscenaSalva.Pelicula1>(e.getValue("Videojuegos:una").escena).pelicula.imagen, "con pocas capturas, su arte a pantalla completa")
    }

    @Test fun seBarajaSinRepetirNiDosSeguidasDeLaMisma() {
        val e = ReglasSalva.elementos(datos, todas)
        for (semilla in 0..60) {
            val b = BarajaSalva(e, Random(semilla))
            val dos = List(e.size * 2) { b.siguiente()!! }
            assertEquals(e.toSet(), dos.take(e.size).toSet(), "una vuelta los trae todos")
            assertEquals(e.toSet(), dos.drop(e.size).toSet(), "y la que sigue también")
            dos.zipWithNext().forEachIndexed { i, (x, y) -> assertTrue(x.clave != y.clave, "semilla $semilla, $i: se repite ${x.clave}") }
            assertTrue(dos.take(e.size).zipWithNext().none { (x, y) -> x.categoria == y.categoria }, "semilla $semilla: dos seguidas de la misma")
        }
        assertTrue((0..9).map { BarajaSalva(e, Random(it)).siguiente()!!.clave }.distinct().size > 3, "no empieza siempre igual")
        // con una sola categoría también se baraja; con una sola cosa, esa
        val solo = BarajaSalva(e.filter { it.categoria == Videojuegos }, Random(1)); val v = List(10) { solo.siguiente()!!.clave }
        assertEquals(5, v.take(5).distinct().size); assertTrue(v.zipWithNext().none { (x, y) -> x == y })
        assertEquals(1, BarajaSalva(e.take(1)).let { b -> List(3) { b.siguiente() }.distinct().size })
        // una biblioteca enorme no tapa lo demás
        val muchos = ReglasSalva.elementos(datos.copy(juegos = List(300) { juego("j$it") }), todas)
        assertEquals(ReglasSalva.PorVuelta, ReglasSalva.vuelta(muchos, Random(3)).count { it.categoria == Videojuegos })
    }

    @Test fun cadaUnoDuraLoElegidoSePreparaSoloElQueSigueYSeSueltaElDeAntes() {
        for (segundos in AjustesGenerales.SegundosSalva) runBlocking {
            // un reloj de mentira: cada delay avanza el tiempo al momento
            val reloj = RelojDePrueba()
            val e = ReglasSalva.elementos(datos, todas)
            val cargados = mutableListOf<String>(); val sueltas = mutableListOf<String>(); val cambios = mutableListOf<Pair<Long, String>>()
            val malo = e.first { it.categoria == Musica }.clave
            val t = TurnosSalva(BarajaSalva(e, Random(5)))
            val trabajo = launch(reloj) { t.correr(segundos * 1_000L, esperar = {}, cargar = { x -> (x.clave != malo).also { if (it) cargados += x.clave } }, conservar = { sueltas += it.clave }) }
            reloj.vaciar()
            repeat(5) {
                cambios += reloj.ahora to t.actual!!.clave
                assertTrue(cargados.size <= cambios.size + 1, "a lo más, el que sigue")
                val antes = t.actual
                while (t.actual === antes) reloj.paso()
            }
            assertEquals(List(4) { segundos * 1_000L }, cambios.zipWithNext { x, y -> y.first - x.first })
            assertTrue(cambios.none { it.second == malo }, "lo que no carga se salta")
            assertEquals(cambios.take(4).map { it.second }, sueltas.take(4), "al terminar cada cambio solo queda el que se ve")
            trabajo.cancel(); repeat(4) { reloj.paso() }
        }
    }

    /** Corre las corrutinas cuando se lo piden, saltando de una espera a la siguiente. */
    @OptIn(kotlinx.coroutines.InternalCoroutinesApi::class)
    private class RelojDePrueba : kotlinx.coroutines.CoroutineDispatcher(), kotlinx.coroutines.Delay {
        var ahora = 0L; private set
        private val listos = ArrayDeque<Runnable>()
        private val esperas = java.util.PriorityQueue<Triple<Long, Int, () -> Unit>>(compareBy({ it.first }, { it.second }))
        private var n = 0
        override fun dispatch(context: kotlin.coroutines.CoroutineContext, block: Runnable) { listos += block }
        override fun scheduleResumeAfterDelay(timeMillis: Long, continuation: kotlinx.coroutines.CancellableContinuation<Unit>) {
            esperas += Triple(ahora + timeMillis, n++) { continuation.resumeWith(Result.success(Unit)) }
        }
        /** Lo que ya puede correr, sin que pase el tiempo. */
        fun vaciar() { while (listos.isNotEmpty()) listos.removeFirst().run() }
        /** Salta a la espera que termina primero. */
        fun paso() { vaciar(); esperas.poll()?.let { ahora = it.first; it.third() }; vaciar() }
    }

    // ───────────── de dónde salen los datos

    private fun t(n: String, tipo: String = "movie", generos: List<String> = emptyList(), duracion: String? = null) = TituloCine(n, tipo, n, "poster-$n", "fondo-$n", anio = "2025", generos = generos, duracion = duracion)

    private val inicio = VistaInicioCine(
        EstadoCarga.Listo, listOf(SeguirViendoCine(TituloCine("Dune", "movie", "Dune", fondo = "f"), "v", detalle = "", progreso = 0.5f, posicionMs = 86 * 60_000L, duracionMs = 134 * 60_000L), SeguirViendoCine(t("Andor", "series"), "e", 2, 5, detalle = "", progreso = 0f, posicionMs = 0, duracionMs = 0)),
        listOf(FilaCine("k", "Populares", titulos = listOf(t("Dune", generos = listOf("Acción", "Fantasía", "Drama"), duracion = "2 h 14 min"), t("Wicked"), t("Lost", "series")))),
    )
    private val lista = VistaBibliotecaCine(
        EstadoCarga.Listo, titulos = listOf(t("Heat"), t("Fea"), t("Vista"), t("Severance", "series")),
        estados = mapOf("movie:Fea" to com.aio.cine.EstadoBiblioteca.Abandonado, "movie:Vista" to com.aio.cine.EstadoBiblioteca.Completado),
    )

    @Test fun deFabricaSoloLoTuyoYLoDemasSiLoPides() {
        val l = peliculasDe(inicio, lista)
        assertEquals(listOf("Dune", "Heat"), l.map { it.titulo }, "ni las que dejaste o terminaste, ni las populares")
        assertEquals(listOf("SEGUIR VIENDO", "DE TU LISTA"), l.map { it.antetitulo })
        assertEquals("Acción · Fantasía · 2025 · 2 h 14 min · Te quedan 48 min", l[0].detalle, "completa lo que Seguir viendo no trae")
        assertEquals("f", l[0].imagen)
        assertEquals(listOf("Dune", "Heat", "Wicked"), peliculasDe(inicio, lista, interes = true).map { it.titulo })
        assertEquals("PODRÍA INTERESARTE", peliculasDe(inicio, lista, interes = true).last().antetitulo)
        assertEquals(listOf("Severance"), seriesDeLista(inicio, lista).map { it.titulo }); assertEquals(listOf("Severance", "Lost"), seriesDeLista(inicio, lista, interes = true).map { it.titulo })
        // sin Cine, nada, y sin fallar
        assertTrue(peliculasDe(null, null, interes = true).isEmpty() && seriesDeLista(null, null, interes = true).isEmpty())
    }

    @Test fun lasCancionesTuyasPrimeroYEnGrande() {
        fun c(n: String, p: String? = "p-$n") = com.aio.musica.CancionMusica(n, n, listOf(com.aio.musica.ArtistaRef("Mar Azul")), album = "Olas", anio = "2024", portada = p)
        val l = cancionesDe(listOf(c("a")), listOf(c("b"), c("a")), listOf(c("z"), c("b")))
        assertEquals(listOf("a" to "TE GUSTA", "b" to "LO QUE HAS ESCUCHADO", "z" to "PARECIDA A LO QUE TE GUSTA"), l.map { it.clave to it.antetitulo })
        assertEquals("Olas · 2024", l[0].detalle)
        assertEquals("https://lh3.googleusercontent.com/abc=w1000-h1000-l90-rj", caratulaGrande("https://lh3.googleusercontent.com/abc=w120-h120-l90-rj"))
        assertEquals("https://is1-ssl.mzstatic.com/image/thumb/Music/a.jpg/1000x1000bb.jpg", caratulaGrande("https://is1-ssl.mzstatic.com/image/thumb/Music/a.jpg/500x500bb.jpg"))
        assertEquals("https://cdn-images.dzcdn.net/images/cover/9f/1000x1000-000000-80-0-0.jpg", caratulaGrande("https://cdn-images.dzcdn.net/images/cover/9f/500x500-000000-80-0-0.jpg"))
        assertNull(caratulaGrande("/musica/portada.jpg"))
    }

    private val mediodia = Instant.parse("2026-12-23T18:00:00Z") // 12:00 en México
    private fun e(n: String, dia: String, hora: String? = null) = Estreno(n, "series", n, TipoEstreno.Serie, LocalDate.parse(dia), hora?.let(Instant::parse), temporada = 2, episodio = 5, nombreEpisodio = "Cenizas")

    @Test fun lasSeriesConAlgoQueAnunciar() {
        val toca = VistaInicioCine(EstadoCarga.Listo, listOf(SeguirViendoCine(t("Shogun", "series"), "v", 1, 6, "La vara", detalle = "", progreso = 0.4f, posicionMs = 20 * 60_000L, duracionMs = 60 * 60_000L)))
        val l = seriesDe(listOf(e("Lejos", "2027-01-20"), e("Andor", "2026-12-24"), e("Vieja", "2026-12-01")), toca, mediodia)
        assertEquals(listOf("Andor", "Lejos", "Shogun"), l.map { it.titulo }, "primero la que avisa el Inicio; las que ya pasaron, no")
        assertEquals("T1 · E6 — «La vara»", l.last().episodio)
        assertTrue(seriesDe(listOf(e("Vieja", "2026-12-01")), null, mediodia).isEmpty())
    }

    @Test fun loQueFaltaNuncaSeInventa() {
        fun c(x: Estreno) = cuentaDe(SerieSalva("", null, null, x), mediodia, true).let { "${it.grande}|${it.linea1}|${it.linea2}" }
        assertEquals("2 h 14 m|para que salga|miércoles 23, 14:14", c(e("a", "2026-12-23", "2026-12-23T20:14:00Z")))
        assertEquals("1 d 8 h|para que salga|jueves 24, 20:00", c(e("a", "2026-12-24", "2026-12-25T02:00:00Z")))
        assertEquals("Mañana|se estrena|jueves 24, hora por confirmar", c(e("a", "2026-12-24")))
        assertEquals("Hoy|se estrena|miércoles 23, hora por confirmar", c(e("a", "2026-12-23")))
        assertEquals("Ya salió|se estrenó|miércoles 23, 10:00", c(e("a", "2026-12-23", "2026-12-23T16:00:00Z")))
        val v = SeguirViendoCine(t("S", "series"), "v", 1, 6, detalle = "", progreso = 0.4f, posicionMs = 20 * 60_000L, duracionMs = 60 * 60_000L)
        assertEquals("40 m", cuentaDe(SerieSalva("", null, null, seguir = v), mediodia, true).grande)
        assertEquals("Te toca", cuentaDe(SerieSalva("", null, null, seguir = v.copy(posicionMs = 0, duracionMs = 0)), mediodia, true).grande)
        assertEquals("Pronto", cuentaDe(SerieSalva("", null, null, seguir = v.copy(sinEstrenar = true)), mediodia, true).grande)
    }

    @Test fun losAjustesSeGuardan() {
        val g = AjustesGenerales()
        g.leer(Properties())
        assertTrue(g.salvaActivo); assertEquals(todas, g.categoriasSalva); assertEquals(1, g.salvaMinutos); assertEquals(10, g.salvaSegundos)
        assertFalse(g.salvaInteresJuegos || g.salvaInteresCine || g.salvaInteresMusica, "de fábrica, solo lo tuyo")
        g.salvaActivo = false; g.salvaMinutos = 5; g.salvaSegundos = 20; g.salvaInteresCine = true
        assertFalse(g.ponerCategoriaSalva(Series, false))
        val p = Properties().also(g::escribir)
        val h = AjustesGenerales().also { it.leer(p) }
        assertFalse(h.salvaActivo); assertEquals(5, h.salvaMinutos); assertEquals(20, h.salvaSegundos); assertTrue(h.salvaInteresCine); assertFalse(h.salvaInteresJuegos)
        assertEquals(setOf(Peliculas, Videojuegos, Musica), h.categoriasSalva)
        p.setProperty("salva.minutos", "7"); p.setProperty("salva.segundos", "13"); h.leer(p); assertEquals(1, h.salvaMinutos); assertEquals(10, h.salvaSegundos)
    }

    @Test fun quitarlasTodasVuelveATodasYAvisa() {
        val g = AjustesGenerales()
        val pasos = listOf(Peliculas, Series, Musica).map { g.ponerCategoriaSalva(it, false) }
        assertEquals(listOf(false, false, false), pasos); assertEquals(setOf(Videojuegos), g.categoriasSalva, "deja una sola y solo sale esa")
        assertTrue(g.ponerCategoriaSalva(Videojuegos, false)); assertEquals(todas, g.categoriasSalva)
        // quien las tenía apagadas todas desde una versión anterior
        val p = Properties().apply { for (k in listOf("peliculas", "series", "juegos", "musica")) setProperty("salva.$k", "false") }
        assertEquals(todas, AjustesGenerales().apply { leer(p) }.categoriasSalva)
    }
}
