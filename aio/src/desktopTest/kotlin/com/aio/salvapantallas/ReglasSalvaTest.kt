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
import com.aio.salvapantallas.CategoriaSalva.Peliculas
import com.aio.salvapantallas.CategoriaSalva.Series
import com.aio.salvapantallas.CategoriaSalva.Videojuegos
import java.time.Instant
import java.time.LocalDate
import java.util.Properties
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
    private fun pelis(n: Int) = List(n) { PeliculaSalva("p$it", "P$it", "", "", "fondo$it", "poster$it") }
    private val serie = SerieSalva("Andor", "T2 · E5", null)
    private val juego = JuegoSalva("j", "Hades II", listOf("a"))

    @Test fun cadaParteDeAioTieneLaSuya() {
        assertEquals(listOf(Peliculas), ReglasSalva.orden(LugarSalva.Cine, false, todas))
        assertEquals(listOf(Series, Peliculas), ReglasSalva.orden(LugarSalva.Cine, true, todas))
        assertEquals(listOf(Videojuegos), ReglasSalva.orden(LugarSalva.Juegos, true, todas))
        assertEquals(listOf(Videojuegos, Peliculas), ReglasSalva.orden(LugarSalva.Otro, false, todas))
        // apagada la de aquí, otra de las encendidas
        assertEquals(listOf(Series, Videojuegos), ReglasSalva.orden(LugarSalva.Cine, false, setOf(Series, Videojuegos)))
        assertEquals(listOf(Peliculas), ReglasSalva.orden(LugarSalva.Juegos, false, setOf(Peliculas)))
        assertTrue(ReglasSalva.orden(LugarSalva.Otro, false, emptySet()).isEmpty())
    }

    @Test fun lasDosDePeliculasSeTurnan() {
        val d = DatosSalva(pelis(8)); var ultima = 0
        val salieron = List(4) { ReglasSalva.elegir(listOf(Peliculas), d, ultima).also { ultima = if (it is EscenaSalva.Pelicula1) 1 else 2 }::class }
        assertEquals(listOf(EscenaSalva.Pelicula1::class, EscenaSalva.Pelicula2::class, EscenaSalva.Pelicula1::class, EscenaSalva.Pelicula2::class), salieron)
        // con pocos carteles para un muro, siempre la otra
        assertIs<EscenaSalva.Pelicula1>(ReglasSalva.elegir(listOf(Peliculas), DatosSalva(pelis(2)), 1))
        assertIs<EscenaSalva.Pelicula2>(ReglasSalva.elegir(listOf(Peliculas), DatosSalva(pelis(8).map { it.copy(fondo = null) }), 2))
    }

    @Test fun sinDatosCaeEnLoQueSigue() {
        assertIs<EscenaSalva.ProximoEpisodio>(ReglasSalva.elegir(ReglasSalva.orden(LugarSalva.Cine, true, todas), DatosSalva(pelis(5), serie), 0))
        assertIs<EscenaSalva.Pelicula1>(ReglasSalva.elegir(ReglasSalva.orden(LugarSalva.Cine, true, todas), DatosSalva(pelis(5)), 0), "sin serie, películas")
        assertEquals(EscenaSalva.Neutra, ReglasSalva.elegir(ReglasSalva.orden(LugarSalva.Cine, false, todas), DatosSalva(serie = serie, juegos = listOf(juego)), 0))
        assertEquals(EscenaSalva.Neutra, ReglasSalva.elegir(ReglasSalva.orden(LugarSalva.Juegos, false, todas), DatosSalva(pelis(5)), 0))
        assertIs<EscenaSalva.Pelicula1>(ReglasSalva.elegir(ReglasSalva.orden(LugarSalva.Otro, false, todas), DatosSalva(pelis(5)), 0), "sin biblioteca, películas")
        assertEquals(EscenaSalva.Neutra, ReglasSalva.elegir(emptyList(), DatosSalva(pelis(5), serie, listOf(juego)), 0))
    }

    @Test fun probarLasEnsenaTodas() {
        val d = DatosSalva(pelis(8), serie, listOf(juego))
        assertEquals(5, (1..5).map { ReglasSalva.paraProbar(it, todas, d) }.let { l -> assertEquals(l[0], l[4]); l.distinct().size + 1 })
        assertEquals(EscenaSalva.Neutra, ReglasSalva.paraProbar(1, todas, DatosSalva()))
        assertIs<EscenaSalva.Videojuegos>(ReglasSalva.paraProbar(3, setOf(Videojuegos), d))
    }

    // ───────────── de dónde salen los datos

    private fun t(n: String, tipo: String = "movie", generos: List<String> = emptyList(), duracion: String? = null) = TituloCine(n, tipo, n, "poster-$n", "fondo-$n", anio = "2025", generos = generos, duracion = duracion)

    @Test fun primeroLoTuyoYLuegoLoPopular() {
        val inicio = VistaInicioCine(
            EstadoCarga.Listo, listOf(SeguirViendoCine(TituloCine("Dune", "movie", "Dune", fondo = "f"), "v", detalle = "", progreso = 0.5f, posicionMs = 86 * 60_000L, duracionMs = 134 * 60_000L), SeguirViendoCine(t("Andor", "series"), "e", 2, 5, detalle = "", progreso = 0f, posicionMs = 0, duracionMs = 0)),
            listOf(FilaCine("k", "Populares", titulos = listOf(t("Dune", generos = listOf("Acción", "Fantasía", "Drama"), duracion = "2 h 14 min"), t("Wicked"), t("Lost", "series")))),
        )
        val lista = VistaBibliotecaCine(EstadoCarga.Listo, titulos = listOf(t("Heat"), t("Fea")), estados = mapOf("movie:Fea" to com.aio.cine.EstadoBiblioteca.Abandonado))
        val l = peliculasDe(inicio, lista)
        assertEquals(listOf("Dune", "Heat", "Wicked"), l.map { it.titulo })
        assertEquals(listOf("SEGUIR VIENDO", "DE TU LISTA", "POPULAR"), l.map { it.antetitulo })
        assertEquals("Acción · Fantasía · 2025 · 2 h 14 min · Te quedan 48 min", l[0].detalle, "completa lo que Seguir viendo no trae")
        assertTrue(peliculasDe(null, null).isEmpty())
    }

    private val mediodia = Instant.parse("2026-12-23T18:00:00Z") // 12:00 en México
    private fun e(n: String, dia: String, hora: String? = null) = Estreno(n, "series", n, TipoEstreno.Serie, LocalDate.parse(dia), hora?.let(Instant::parse), temporada = 2, episodio = 5, nombreEpisodio = "Cenizas")

    @Test fun laSerieEsLaMismaDelInicio() {
        val toca = VistaInicioCine(EstadoCarga.Listo, listOf(SeguirViendoCine(t("Shogun", "series"), "v", 1, 6, "La vara", detalle = "", progreso = 0.4f, posicionMs = 20 * 60_000L, duracionMs = 60 * 60_000L)))
        assertEquals("Andor", serieDe(listOf(e("Lejos", "2027-01-20"), e("Andor", "2026-12-24")), toca, mediodia)!!.titulo, "la que avisa el Inicio")
        assertEquals("T1 · E6 — «La vara»", serieDe(listOf(e("Lejos", "2027-01-20")), toca, mediodia)!!.episodio)
        assertEquals("Lejos", serieDe(listOf(e("Vieja", "2026-12-01"), e("Lejos", "2027-01-20")), null, mediodia)!!.titulo)
        assertNull(serieDe(listOf(e("Vieja", "2026-12-01")), null, mediodia))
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

    @Test fun lasCapturasSeMezclan() = assertEquals(listOf("a1", "b1", "a2", "a3"), capturasDe(listOf(JuegoSalva("a", "", listOf("a1", "a2", "a3")), JuegoSalva("b", "", listOf("b1")))))

    @Test fun losAjustesSeGuardan() {
        val g = AjustesGenerales()
        g.leer(Properties())
        assertTrue(g.salvaActivo && g.salvaPeliculas && g.salvaSeries && g.salvaJuegos); assertEquals(1, g.salvaMinutos)
        g.salvaActivo = false; g.salvaMinutos = 5; g.salvaSeries = false; g.salvaUltimaPelicula = 2
        val p = Properties().also(g::escribir)
        val h = AjustesGenerales().also { it.leer(p) }
        assertFalse(h.salvaActivo); assertEquals(5, h.salvaMinutos); assertEquals(setOf(Peliculas, Videojuegos), h.categoriasSalva); assertEquals(2, h.salvaUltimaPelicula)
        p.setProperty("salva.minutos", "7"); h.leer(p); assertEquals(1, h.salvaMinutos)
    }
}
