package com.aio.juegos

import androidx.compose.ui.graphics.Color
import com.aio.juegos.motor.DuracionJuego
import com.aio.juegos.motor.FichaTienda
import com.aio.juegos.motor.InfoSteam
import com.aio.juegos.motor.LecturaFicha
import com.aio.juegos.motor.OfertaTienda
import com.aio.juegos.motor.PrecioGog
import com.aio.juegos.motor.PreciosJuego
import com.aio.reproduccion.ControlCine
import com.aio.reproduccion.ControlMusica
import com.aio.reproduccion.ReglasReproduccion
import org.json.JSONObject
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Los datos de la página de un juego, los precios de las tiendas oficiales, las filas de Descubrir y qué se pausa con un tráiler. */
class FichaTiendaTest {
    private val steam = JSONObject(
        """{"7":{"success":true,"data":{"name":"Juego","developers":["Estudio Uno"],"publishers":["Editora"],"ratings":{"esrb":{"rating":"t"},"pegi":{"rating":"16"}},
           "genres":[{"id":"1","description":"Acción"}],"about_the_game":"<h1>El mundo</h1><p>Hola &amp; adiós<video src='x'>nada</video></p><ul><li>Uno</li><li>Dos</li></ul>",
           "screenshots":[{"path_thumbnail":"http://a/1m.jpg","path_full":"http://a/1g.jpg"},{"path_thumbnail":"","path_full":"x"}],
           "movies":[{"name":"T","highlight":true,"hls_h264":"https://a/t.m3u8","thumbnail":"https://a/t.jpg"}]}}}""",
    )

    @Test fun leeLaFichaDeSteam() {
        val f = LecturaFicha.steam(steam, "7", FichaTienda(horas = DuracionJuego(10.0, null)), 5L)!!
        assertEquals("Estudio Uno" to "Editora", f.desarrollador to f.editor)
        assertEquals("PEGI 16", f.clasificacion)
        assertEquals("El mundo\nHola & adiós\n\n• Uno\n\n• Dos", f.acerca)
        assertEquals(listOf("https://a/1m.jpg" to "https://a/1g.jpg"), f.capturas.map { it.mini to it.grande }, "las incompletas no entran")
        assertEquals("https://a/t.m3u8", f.trailer?.url)
        assertEquals(10.0, f.horas?.historia, "lo de los otros servicios se queda")
        assertEquals(f, FichaTienda.fromJson(JSONObject(f.toJson().toString())))
        assertNull(LecturaFicha.steam(JSONObject("""{"7":{"success":false}}"""), "7", FichaTienda(), 5L))
    }

    @Test fun gogSoloElQueSeLlamaIgual() {
        fun p(t: String, usd: String, moneda: String = "USD") = """{"title":"$t","slug":"s","storeLink":"https://www.gog.com/x","price":{"finalMoney":{"amount":"$usd","currency":"$moneda"},"baseMoney":{"amount":"10.00","currency":"$moneda"}}}"""
        assertEquals(PrecioGog(5.0, 10.0, "https://www.gog.com/x"), LecturaFicha.gog(JSONObject("""{"products":[${p("Hollow Knight: Silksong", "9.0")},${p("Hollow Knight", "5.00")}]}"""), "Hollow Knight"))
        assertNull(LecturaFicha.gog(JSONObject("""{"products":[${p("Otro", "5.00")}]}"""), "Hollow Knight"))
        assertNull(LecturaFicha.gog(JSONObject("""{"products":[${p("Hollow Knight", "5.00", "EUR")}]}"""), "Hollow Knight"), "otra moneda no se toma como dólares")
    }

    @Test fun losPreciosNoSeInventan() {
        val info = InfoSteam("7", "Juego", precioCentavos = 20_000)
        val l = TiendasOficiales.lista("Juego", info, PreciosJuego(listOf(OfertaTienda("Epic", 12.0, 12.0, 0, "d"))), PrecioGog(8.0, 10.0, "https://www.gog.com/x"), 20.0)
        assertEquals(listOf("Steam", "GOG", "Epic", "Xbox"), l.map { it.tienda })
        assertEquals("GOG", l.single { it.menor }.tienda)
        assertTrue(l[1].aprox && l[1].oferta && !l[0].aprox)
        assertEquals("Ver en tienda", l[3].texto, "Xbox no da precios sin clave")
        // sin tipo de cambio no hay precio en pesos de GOG ni Epic
        val sin = TiendasOficiales.lista("Juego", info, null, PrecioGog(8.0, 10.0, "https://www.gog.com/x"), null)
        assertEquals(listOf(200.0, null, null, null), sin.map { it.pesos })
        assertTrue(TiendasOficiales.lista("Juego", null, null, null, 20.0).none { it.menor || it.pesos != null })
        assertTrue(l.all { it.enlace.startsWith("https://") })
    }

    private fun t(n: Int, resenas: Int? = null, agregado: Long = 0, fuente: String = "F1", fecha: LocalDate? = null) =
        TarjetaDescubrir("j$n", "Juego $n", "", Color.Gray, listOf(FuenteJuego(fuente)), resenas = resenas, agregado = agregado, lanzamiento = fecha)

    @Test fun lasFilasSalenDeLoQueSeSabe() {
        val hoy = LocalDate.of(2026, 12, 22)
        val todas = listOf(t(1, agregado = 3, fecha = hoy.minusDays(5)), t(2, 50, 9, "F2"), t(3, 900, 1), t(4, 10, 2, fecha = hoy.plusDays(9)))
        assertEquals(listOf("recientes", "populares"), FilasDescubrir.de(CategoriaDescubrir.Destacados, todas, hoy).map { it.clave })
        assertEquals(listOf("j3", "j2", "j4"), FilasDescubrir.de(CategoriaDescubrir.Populares, todas, hoy).first().juegos.map { it.id })
        val n = FilasDescubrir.de(CategoriaDescubrir.Novedades, todas, hoy).associate { f -> f.clave to f.juegos.map { it.id } }
        assertEquals(listOf("j1"), n["estrenos"]); assertEquals(listOf("j4"), n["proximos"])
        assertEquals(listOf("F2", "F1"), FilasDescubrir.de(CategoriaDescubrir.PorFuente, listOf(todas[1], todas[0]), hoy).map { it.titulo })
        assertEquals(emptyList(), FilasDescubrir.de(CategoriaDescubrir.Destacados, emptyList(), hoy))
    }

    @Test fun laFilaDondeEstasNoSeReordenaSola() {
        val antes = listOf(FilaDescubrir("populares", "P", listOf(t(1, 5), t(2, 4))))
        val nuevas = listOf(FilaDescubrir("recientes", "R", listOf(t(9))), FilaDescubrir("populares", "P", listOf(t(3, 99), t(1, 6), t(2, 4))))
        assertEquals(listOf("j1", "j2", "j3"), FilasDescubrir.sinSaltos(antes, nuevas, "populares")[1].juegos.map { it.id })
        assertEquals(6, FilasDescubrir.sinSaltos(antes, nuevas, "populares")[1].juegos[0].resenas, "pero sus datos sí se actualizan")
        assertEquals(nuevas, FilasDescubrir.sinSaltos(antes, nuevas, "recientes"))
    }

    private class Musica(override var sonando: Boolean = true) : ControlMusica {
        var reglas: ReglasReproduccion? = null
        override fun pausarGuardando() { sonando = false; reglas?.alPausarMusica() }
        override fun reanudar() { sonando = true; reglas?.alEmpezarMusica() }
    }
    private class Cine(var corre: Boolean, override val enImagenEnImagen: Boolean = true) : ControlCine {
        override val reproduciendo = true
        override fun cerrarReproduccion() = Unit
        override fun pausar(): Boolean = corre.also { corre = false }
        override fun reanudar() { corre = true }
    }

    @Test fun elTrailerPausaLaMusicaYLaVentanitaYLasSigue() {
        // música
        val r = ReglasReproduccion(); val m = Musica(); m.reglas = r; r.musica = m
        r.alEmpezarTrailer(); r.alEmpezarTrailer()
        assertFalse(m.sonando); assertEquals(setOf("Música"), r.pausadoPorTrailer)
        r.alTerminarTrailer()
        assertTrue(m.sonando); assertEquals(emptySet(), r.pausadoPorTrailer)
        // la que ya estaba en pausa no se enciende sola
        m.sonando = false
        r.alEmpezarTrailer(); r.alTerminarTrailer()
        assertFalse(m.sonando)

        // película en imagen en imagen
        val r2 = ReglasReproduccion(); val c = Cine(corre = true); r2.cine = c
        r2.alEmpezarTrailer(); assertFalse(c.corre); assertEquals(setOf("Película"), r2.pausadoPorTrailer)
        r2.alTerminarTrailer(); assertTrue(c.corre)
        // a pantalla completa no la toca
        val grande = Cine(corre = true, enImagenEnImagen = false); r2.cine = grande
        r2.alEmpezarTrailer(); assertTrue(grande.corre); r2.alTerminarTrailer()
    }

    @Test fun conMusicaYVentanitaLaPeliculaSigueEsperandoALaMusica() {
        val r = ReglasReproduccion(); val m = Musica(sonando = false); m.reglas = r; val c = Cine(corre = true); r.musica = m; r.cine = c
        m.reanudar()
        assertTrue(r.cinePausadoPorMusica && !c.corre)
        r.alEmpezarTrailer()
        assertFalse(m.sonando); assertFalse(c.corre, "pausar la música por el tráiler no enciende la película")
        r.alTerminarTrailer()
        assertTrue(m.sonando); assertFalse(c.corre)
        // y si pones música a la mitad de un tráiler, manda la música
        val r2 = ReglasReproduccion(); val m2 = Musica(sonando = false); m2.reglas = r2; val c2 = Cine(corre = true); r2.musica = m2; r2.cine = c2
        r2.alEmpezarTrailer(); assertFalse(c2.corre)
        m2.reanudar(); r2.alTerminarTrailer()
        assertTrue(m2.sonando); assertFalse(c2.corre, "no suenan los dos")
        m2.pausarGuardando()
        assertTrue(c2.corre)
    }

    @Test fun losTextosDeLoQueSePauso() {
        assertNull(textoPausado(emptySet()))
        assertEquals("Música en pausa · se reanuda al salir del tráiler", textoPausado(setOf("Música")))
        assertEquals("Película en pausa · se reanuda al salir del tráiler", textoPausado(setOf("Película")))
    }
}
