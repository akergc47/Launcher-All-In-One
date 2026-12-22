package com.aio.cine.calendario

import com.aio.cine.TituloCine
import com.aio.cine.calendario.FuentesFalsas.Ep
import com.aio.cine.calendarioDe
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.TimeZone
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** El calendario de estrenos: fechas y horas de México, de dónde salen, qué se sigue y el aviso del Inicio. */
class CalendarioTest {
    private val zonaDeAntes = TimeZone.getDefault()
    @AfterTest fun zona() = TimeZone.setDefault(zonaDeAntes)

    private fun dia(t: String) = LocalDate.parse(t)
    private val seguido = Seguido("tt1", "series", "Serie")

    // ───────────── Zona de México ─────────────

    @Test fun laHoraEsLaDeMexicoYNoLaDeLaPc() {
        // un episodio a las 21:00 de Nueva York en julio (UTC−4) son las 19:00 en el centro de México (UTC−6, sin horario de verano)
        val t = Instant.parse("2026-07-06T01:00:00Z")
        for (z in listOf("America/Chicago", "America/Mexico_City", "Asia/Tokyo", "Europe/Madrid", "America/Tijuana")) {
            TimeZone.setDefault(TimeZone.getTimeZone(z))
            assertEquals("7:00 p. m.", TextosEstreno.hora(t), "con la PC en $z")
            assertEquals("19:00", TextosEstreno.hora(t, en24 = true))
            assertEquals(dia("2026-07-05"), diaEnMexico(t), "y el día es el de México")
        }
    }

    @Test fun losCambiosDeHoraDeEstadosUnidosNoMuevenLaDeMexico() {
        // la misma emisión, 21:00 de Nueva York, antes y después de cada cambio de hora de Estados Unidos
        assertEquals("8:00 p. m.", TextosEstreno.hora(Instant.parse("2026-03-06T02:00:00Z")), "5 de marzo, EST")
        assertEquals("7:00 p. m.", TextosEstreno.hora(Instant.parse("2026-03-13T01:00:00Z")), "12 de marzo, EDT")
        assertEquals("7:00 p. m.", TextosEstreno.hora(Instant.parse("2026-10-30T01:00:00Z")), "29 de octubre, EDT")
        assertEquals("8:00 p. m.", TextosEstreno.hora(Instant.parse("2026-11-06T02:00:00Z")), "5 de noviembre, EST")
        // México ya no cambia de hora: siempre UTC−6
        for (m in 1..12) assertEquals(-6 * 3600, ZonaMexico.rules.getOffset(Instant.parse("2026-%02d-15T12:00:00Z".format(m))).totalSeconds)
    }

    @Test fun unEpisodioDeMadrugadaEnUtcEsDelDiaAnteriorEnMexico() {
        val json = """[{"first_aired":"2026-12-22T02:00:00.000Z","episode":{"season":2,"number":6,"title":"X"},"show":{"title":"Serie","ids":{"imdb":"tt1","tmdb":9}}}]"""
        val e = LeerTrakt.series(json).single()
        assertEquals(dia("2026-12-21"), e.dia)
        assertEquals("8:00 p. m.", TextosEstreno.hora(e.hora))
        assertEquals(FuenteHora.Trakt, e.fuenteHora)
        assertEquals("T2 E6", e.codigo)
    }

    @Test fun sinHoraDiceHoraPorConfirmarYNoInventaNinguna() {
        assertEquals("hora por confirmar", TextosEstreno.hora(null))
        // TMDB solo da el día
        val c = calendarioDe(FuentesFalsas().serie(1, "tt1", "Serie", Ep(1, 2, "2026-12-23")), "2026-12-21T18:00:00Z")
        val e = c.datos.estrenos.single()
        assertNull(e.hora); assertNull(e.fuenteHora)
        assertEquals(dia("2026-12-23"), e.dia)
        // TVmaze sin hora fija (su «airstamp» del mediodía no es una hora de verdad)
        val sin = LeerTvMaze.episodios("""[{"season":1,"number":2,"name":"X","airdate":"2026-12-23","airtime":"","airstamp":"2026-12-23T12:00:00+00:00"}]""").single()
        assertNull(sin.hora)
        assertNull(LeerTvMaze.ponerHoras(listOf(e), listOf(sin)).single().hora)
    }

    @Test fun laHoraDeTvMazeCambiaElDiaAlDeMexico() {
        // sale el 22 a las 2:00 UTC: en México es el 21 en la noche
        val c = calendarioDe(FuentesFalsas().serie(1, "tt1", "Serie", Ep(1, 2, "2026-12-22", hora = "2026-12-22T02:00:00+00:00")), "2026-12-21T18:00:00Z")
        val e = c.datos.estrenos.single()
        assertEquals(dia("2026-12-21"), e.dia)
        assertEquals("8:00 p. m.", TextosEstreno.hora(e.hora))
        assertEquals(FuenteHora.TvMaze, e.fuenteHora)
    }

    @Test fun losTextosDeLosDias() {
        val hoy = dia("2026-12-21")
        assertEquals("Hoy · Lunes 21 de diciembre", TextosEstreno.dia(hoy, hoy))
        assertEquals("Mañana · Martes 22 de diciembre", TextosEstreno.dia(hoy.plusDays(1), hoy))
        assertEquals("Viernes 25 de diciembre", TextosEstreno.dia(dia("2026-12-25"), hoy))
        assertEquals(listOf("Hoy", "Mañana", "Faltan 2 días"), (0..2).map(TextosEstreno::cuenta))
    }

    // ───────────── Películas ─────────────

    private fun pelicula(fecha: String, vararg paises: Pair<String, List<Pair<Int, String>>>) = calendarioDe(
        FuentesFalsas().pelicula(5, "tt5", "Peli", fecha, paises.toMap()), "2026-12-21T18:00:00Z",
    ).datos.estrenos

    @Test fun laFechaDeLasPeliculasEsLaDeMexico() {
        val l = pelicula("2026-12-23", "US" to listOf(3 to "2026-12-23"), "MX" to listOf(1 to "2026-12-20", 2 to "2026-12-26", 3 to "2027-01-01", 4 to "2027-03-01", 5 to "2027-04-01"))
        assertEquals(listOf(ClaseEstreno.Cines to dia("2027-01-01"), ClaseEstreno.Digital to dia("2027-03-01")), l.map { it.clase to it.dia }, "en cines y digital; ni la función especial, ni el limitado, ni el disco")
        assertTrue(l.all { it.pais == null }, "es la de México")
    }

    @Test fun sinFechaDeMexicoSeUsaLaMasCercanaYSeDice() {
        val us = pelicula("2026-12-24", "US" to listOf(3 to "2026-12-25"), "GB" to listOf(3 to "2026-12-22")).single()
        assertEquals(dia("2026-12-25"), us.dia)
        assertEquals("Sin fecha para México: es la de Estados Unidos", TextosEstreno.paisPrestado(us.pais))
        val fr = pelicula("2026-12-24", "FR" to listOf(3 to "2027-01-10"), "GB" to listOf(3 to "2027-01-05")).single()
        assertEquals("Sin fecha para México: es la de Reino Unido", TextosEstreno.paisPrestado(fr.pais))
        val general = pelicula("2026-12-24").single()
        assertEquals("Sin fecha para México: es la fecha general", TextosEstreno.paisPrestado(general.pais))
        assertNull(general.hora, "las películas no tienen hora")
    }

    // ───────────── Qué se sigue ─────────────

    @Test fun agregarQuitarYGuardar() = runBlocking<Unit> {
        val f = File.createTempFile("seguidos", ".json").apply { deleteOnExit(); delete() }
        val fuentes = FuentesFalsas().serie(1, "tt1", "De mi biblioteca", Ep(1, 1, "2026-12-24")).serie(2, "tt2", "Nueva", Ep(1, 1, "2026-12-23"), origen = null)
        val c = calendarioDe(fuentes, "2026-12-21T18:00:00Z", SeguidosCine(f))
        assertTrue(c.sigue("series", "tt1"), "lo de la biblioteca entra solo")
        assertFalse(c.sigue("series", "tt2"))
        val nueva = TituloCine("tt2", "series", "Nueva")
        assertTrue(c.alternar(nueva))
        c.actualizarSiHaceFalta()
        assertEquals(listOf("Nueva", "De mi biblioteca"), c.datos.estrenos.map { it.nombre }, "al seguir algo nuevo se buscan sus fechas, y van en orden")
        // el mismo título por su id de TMDB
        assertTrue(c.sigue("series", "tmdb:2"))
        assertFalse(c.sigue("movie", "tt2"), "una película con el mismo id es otra cosa")
        // quitar lo que entra solo: no vuelve al actualizar
        assertFalse(c.alternar(TituloCine("tt1", "series", "De mi biblioteca")))
        c.actualizar()
        assertEquals(listOf("Nueva"), c.datos.estrenos.map { it.nombre })
        // al volver a abrir AIO sigue igual
        val otra = calendarioDe(fuentes, "2026-12-22T18:00:00Z", SeguidosCine(f))
        assertEquals(listOf("Nueva"), otra.datos.estrenos.map { it.nombre })
        assertTrue(otra.alternar(TituloCine("tt1", "series", "De mi biblioteca")), "y se puede volver a agregar")
        assertEquals(2, SeguidosCine(f).agregados.size)
    }

    @Test fun elMismoTituloPorDosIdsSaleUnaVez() {
        val f = FuentesFalsas().serie(1, "tt1", "Serie", Ep(1, 1, "2026-12-24"))
        f.seguidos += Seguido("tmdb:1", "series", "Serie", tmdb = 1, origen = OrigenSeguido.Viendo)
        assertEquals(1, calendarioDe(f, "2026-12-21T18:00:00Z").datos.estrenos.size)
    }

    @Test fun conTraktEntraSuCalendarioYSuHoraManda() {
        val f = FuentesFalsas().serie(1, "tt1", "Serie", Ep(1, 2, "2026-12-23", hora = "2026-12-24T03:00:00+00:00"))
        f.trakt = { ruta ->
            if (ruta.startsWith("calendars/my/shows/2026-12-14")) """[
                {"first_aired":"2026-12-24T02:00:00.000Z","episode":{"season":1,"number":2,"title":"Dos"},"show":{"title":"Serie","ids":{"imdb":"tt1","tmdb":1}}},
                {"first_aired":"2026-12-26T02:30:00.000Z","episode":{"season":4,"number":1,"title":"Uno"},"show":{"title":"Solo en Trakt","ids":{"imdb":"tt77","tmdb":77}}}]""" else "[]"
        }
        val c = calendarioDe(f, "2026-12-21T18:00:00Z")
        assertTrue(c.datos.trakt)
        assertEquals(listOf("Serie" to "8:00 p. m.", "Solo en Trakt" to "8:30 p. m."), c.datos.estrenos.map { it.nombre to TextosEstreno.hora(it.hora) })
        assertEquals(listOf(FuenteHora.Trakt, FuenteHora.Trakt), c.datos.estrenos.map { it.fuenteHora })
        assertTrue(c.sigue("series", "tt77"), "lo de Trakt se sigue sin agregarlo aquí")
    }

    // ───────────── Fallas ─────────────

    @Test fun sinConexionSeQuedaLoDeAntesYSeDice() = runBlocking<Unit> {
        val archivo = File.createTempFile("calendario", ".json").apply { deleteOnExit(); delete() }
        val f = FuentesFalsas().serie(1, "tt1", "Serie", Ep(1, 1, "2026-12-24"))
        val antes = calendarioDe(f, "2026-12-21T18:00:00Z", archivo = archivo).datos.actualizado
        f.fallo = MotivoFallo.SinConexion
        // al día siguiente, sin internet: lo guardado
        val c = CalendarioCine(f, SeguidosCine(null), archivo) { Instant.parse("2026-12-22T18:00:00Z") }
        assertEquals(1, c.datos.estrenos.size, "se lee al abrir, sin esperar a internet")
        c.actualizarSiHaceFalta()
        assertEquals(ProblemaCalendario.SinConexion, c.datos.problema)
        assertEquals(1, c.datos.estrenos.size)
        assertEquals(antes, c.datos.actualizado, "no presume que se actualizó")
        assertFalse(c.datos.cargando)
    }

    @Test fun sinClaveDeTmdbSeAvisaYLasSeriesSalenDeTvMaze() {
        val f = FuentesFalsas(hayTmdb = false).serie(1, "tt1", "Serie", Ep(1, 2, "2026-12-23", hora = "2026-12-24T02:00:00+00:00")).pelicula(5, "tt5", "Peli", "2026-12-25", emptyMap())
        val c = calendarioDe(f, "2026-12-21T18:00:00Z")
        assertEquals(ProblemaCalendario.SinClave, c.datos.problema)
        assertEquals(listOf("Serie"), c.datos.estrenos.map { it.nombre })
        assertEquals(1, c.datos.sinFecha, "y se dice que falta una")
    }

    @Test fun laClaveRechazadaSeDice() {
        val f = FuentesFalsas().serie(1, "tt1", "Serie", Ep(1, 1, "2026-12-24")).apply { fallo = MotivoFallo.ClaveRechazada }
        assertEquals(ProblemaCalendario.ClaveRechazada, calendarioDe(f, "2026-12-21T18:00:00Z").datos.problema)
    }

    @Test fun nadaQueSeguirNoEsUnProblema() {
        val d = calendarioDe(FuentesFalsas(), "2026-12-21T18:00:00Z").datos
        assertTrue(d.estrenos.isEmpty() && d.seguidos.isEmpty())
        assertNull(d.problema)
    }

    @Test fun unArchivoDanadoNoRompeNada() {
        val f = File.createTempFile("calendario", ".json").apply { deleteOnExit(); writeText("{ esto no es json") }
        assertTrue(SeguidosCine(f).agregados.isEmpty())
        assertTrue(CalendarioCine(FuentesFalsas(), SeguidosCine(f), f).datos.estrenos.isEmpty())
    }

    @Test fun losIdsYaEncontradosNoSeVuelvenAPedir() = runBlocking<Unit> {
        val f = FuentesFalsas().serie(1, "tt1", "Serie", Ep(1, 1, "2026-12-24", hora = "2026-12-24T14:00:00+00:00"))
        val c = calendarioDe(f, "2026-12-21T18:00:00Z")
        f.pedidos.clear()
        c.actualizar()
        assertTrue(f.pedidos.none { "lookup" in it }, "el id de TVmaze se guarda: ${f.pedidos}")
    }

    @Test fun losDiasSeVenAunqueTvMazeTarde() = runBlocking<Unit> {
        val puerta = kotlinx.coroutines.CompletableDeferred<Unit>()
        val falsas = FuentesFalsas().serie(1, "tt1", "Serie", Ep(1, 2, "2026-12-23", hora = "2026-12-24T02:00:00+00:00"))
        val c = CalendarioCine(object : FuentesCalendario by falsas { override suspend fun tvmaze(ruta: String): String { puerta.await(); return falsas.tvmaze(ruta) } }, SeguidosCine(null), null, 0) { Instant.parse("2026-12-21T18:00:00Z") }
        val t = launch(kotlinx.coroutines.Dispatchers.Default) { c.actualizar() }
        kotlinx.coroutines.withTimeout(5_000) { while (c.datos.estrenos.isEmpty()) kotlinx.coroutines.delay(5) }
        assertEquals("hora por confirmar", TextosEstreno.hora(c.datos.estrenos.single().hora))
        assertTrue(c.datos.cargando)
        puerta.complete(Unit); t.join()
        assertEquals("8:00 p. m.", TextosEstreno.hora(c.datos.estrenos.single().hora))
        assertFalse(c.datos.cargando)
    }

    // ───────────── El aviso del Inicio ─────────────

    private fun estreno(nombre: String, d: String, hora: String? = null) =
        Estreno("tt$nombre", "series", nombre, TipoEstreno.Serie, dia(d), hora?.let(Instant::parse), temporada = 1, episodio = 2)

    @Test fun elAvisoCuentaLosDiasEnMexico() {
        val l = listOf(estreno("A", "2026-12-23"))
        fun con(t: String) = avisoDeEstreno(l, Instant.parse(t))
        assertNull(con("2026-12-20T18:00:00Z"), "a tres días, nada")
        assertEquals("Faltan 2 días", con("2026-12-21T18:00:00Z")?.cuenta)
        assertEquals("Mañana", con("2026-12-22T18:00:00Z")?.cuenta)
        // las 23:30 del 22 en México son las 5:30 UTC del 23: todavía es mañana
        assertEquals("Mañana", con("2026-12-23T05:30:00Z")?.cuenta)
        val hoy = assertNotNull(con("2026-12-23T06:00:00Z"))
        assertTrue(hoy.esHoy)
        assertEquals("Hoy se estrena el nuevo episodio de A", hoy.texto)
        assertNull(con("2026-12-24T06:00:00Z"), "al otro día ya no")
    }

    @Test fun elAvisoEsDeLaMasCercanaYDiceCuantasMas() {
        val l = listOf(estreno("B", "2026-12-23"), estreno("A", "2026-12-22", "2026-12-23T02:00:00Z"), estreno("C", "2026-12-22", "2026-12-22T14:00:00Z"), estreno("D", "2026-12-28")).sortedWith(OrdenEstrenos)
        val a = avisoDeEstreno(l, Instant.parse("2026-12-21T18:00:00Z"))!!
        assertEquals("C", a.estreno.nombre, "la que sale más temprano")
        assertEquals(2, a.otras)
        val pelicula = Estreno("tt9", "movie", "Peli", TipoEstreno.Pelicula, dia("2026-12-21"), clase = ClaseEstreno.Cines)
        assertNull(avisoDeEstreno(listOf(pelicula), Instant.parse("2026-12-21T18:00:00Z")), "el aviso es solo de series")
        assertNull(avisoDeEstreno(emptyList(), Instant.parse("2026-12-21T18:00:00Z")))
    }

    @Test fun laAnimacionSaleSoloLaPrimeraVezDelDiaDelEstreno() {
        val l = listOf(estreno("A", "2026-12-23"))
        val ahora = Instant.parse("2026-12-23T15:00:00Z")
        val a = avisoDeEstreno(l, ahora)
        assertTrue(tocaAnimar(a, null, ahora))
        assertTrue(tocaAnimar(a, dia("2026-12-22"), ahora))
        assertFalse(tocaAnimar(a, dia("2026-12-23"), ahora), "la segunda vez, no")
        val ayer = Instant.parse("2026-12-22T15:00:00Z")
        assertFalse(tocaAnimar(avisoDeEstreno(l, ayer), null, ayer), "la víspera, tampoco")
        assertFalse(tocaAnimar(null, null, ahora))
    }
}
