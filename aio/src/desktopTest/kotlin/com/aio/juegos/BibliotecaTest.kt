package com.aio.juegos

import com.aio.datos.MuestraJuegos
import com.aio.datos.Tienda
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.LibraryMerger
import com.aio.juegos.motor.ScanResult
import com.aio.juegos.motor.tiendas.SteamLibrary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BibliotecaTest {
    @Test fun horasComoEnLasPortadas() {
        assertEquals("2.6 h", textoHoras(156))
        assertEquals("1 h", textoHoras(60))
        assertEquals("6 h", textoHoras(360))
        assertEquals("10 h", textoHoras(600))
        assertEquals("315 h", textoHoras(315 * 60))
        assertEquals("3.6 h", textoHoras(216))
        val j = MuestraJuegos.biblioteca
        assertEquals(listOf("2.6 h", "315 h", "58 h", "10 h", "2.3 h", "12 h", "6 h", "1 h", "Sin jugar", "App"), j.take(10).map { it.detalle })
    }

    @Test fun filtrosYResumen() {
        val e = EstadoBiblioteca(mostrar = Mostrar.Todos, orden = OrdenBiblioteca.MasJugados)
        val todos = MuestraJuegos.biblioteca
        assertEquals(todos.size, e.aplicar(todos).size)
        assertEquals(0, e.cuantosFiltros)
        e.tiendas = setOf(FiltroTienda.Steam, FiltroTienda.Epic)
        val r = e.aplicar(todos)
        assertTrue(r.all { it.tienda == Tienda.Steam || it.tienda == Tienda.Epic })
        assertEquals(2, e.cuantosFiltros)
        e.mostrar = Mostrar.Instalados
        assertEquals(3, e.cuantosFiltros)
        assertEquals("Instalados · Steam, Epic", e.resumen())
        // más jugados primero; las apps (0 min) al final
        assertEquals("HELLDIVERS 2", r.first().nombre)
        e.tiempos = setOf(TiempoJugado.Mas100)
        assertEquals(listOf("HELLDIVERS 2"), e.aplicar(todos).map { it.nombre })
        e.quitarFiltros()
        assertEquals(0, e.cuantosFiltros)
        e.busqueda = "witcher"
        assertEquals(listOf("The Witcher 3"), e.aplicar(todos).map { it.nombre })
    }

    @Test fun ordenNombreYSinJugar() {
        val e = EstadoBiblioteca(mostrar = Mostrar.Todos, orden = OrdenBiblioteca.Nombre)
        val n = e.aplicar(MuestraJuegos.biblioteca).map { it.nombre }
        assertEquals(n.sortedWith(String.CASE_INSENSITIVE_ORDER), n)
        e.tiempos = setOf(TiempoJugado.SinJugar)
        // las apps no cuentan como juegos sin jugar
        assertEquals(listOf("Bread and Fred"), e.aplicar(MuestraJuegos.biblioteca).map { it.nombre })
        e.siguienteOrden()
        assertEquals(OrdenBiblioteca.MasJugados, e.orden, "después de Nombre A–Z vuelve al primero")
    }

    @Test fun manifiestoDeSteamYMezcla() {
        val acf = """
            "AppState"
            {
                "appid"     "1174180"
                "name"      "Red Dead Redemption 2"
                "StateFlags"    "4"
                "installdir"    "Red Dead Redemption 2"
                "SizeOnDisk"    "129953660928"
                "LastPlayed"    "1733500000"
            }
        """.trimIndent()
        val d = assertNotNull(SteamLibrary.parseManifest(acf, null))
        assertEquals("1174180", d.sourceId)
        assertTrue(d.installed)
        assertEquals(1733500000000L, d.lastPlayedMs)
        // una herramienta de Steam no es un juego
        val herramienta = acf.lines().joinToString("\n") { if ("\"name\"" in it) "    \"name\"      \"Proton 9.0\"" else it }
        assertNull(SteamLibrary.parseManifest(herramienta, null))
        val juegos = LibraryMerger.merge(emptyList(), listOf(ScanResult(GameSource.STEAM, listOf(d), complete = true)))
        val g = juegos.single()
        val b = g.aBiblioteca()
        assertEquals(Tienda.Steam, b.tienda)
        assertEquals("Red Dead Redemption 2", b.nombre)
        assertTrue(b.instalado)
        // si la tienda ya no lo encuentra, queda como no instalado (sigue siendo tuyo)
        val despues = LibraryMerger.merge(juegos, listOf(ScanResult(GameSource.STEAM, emptyList(), complete = true)))
        assertFalse(despues.single().installed)
        // el color sin portada es siempre el mismo para el mismo juego
        assertEquals(colorDe(g.id), colorDe(g.id))
    }
}

class FichaRealTest {
    @Test fun paginaDeUnJuegoDeVerdad() {
        val g = com.aio.juegos.motor.Game(
            id = "steam:1174180",
            source = GameSource.STEAM,
            sourceId = "1174180",
            title = "Red Dead Redemption 2",
            installed = true,
            installDir = "D:\\SteamLibrary\\steamapps\\common\\Red Dead Redemption 2",
            sizeBytes = 121_000_000_000L,
            importedMinutes = 156,
            lastPlayedMs = System.currentTimeMillis() - 3 * 86_400_000L,
            communityPercent = 92,
            hltbMainHours = 50.4, hltbExtraHours = 80.0, hltbCompletionistHours = 165.0,
            genres = listOf("Action", "Open World"),
        )
        val otro = g.copy(id = "steam:2", sourceId = "2", title = "Ghost of Tsushima", genres = listOf("Action"))
        val f = fichaDe(g, listOf(g, otro), emptyList())
        assertEquals("Instalado en D:\\SteamLibrary", f.ubicacion)
        assertEquals(listOf("2.6 h", "Hace 3 días", "—", "121 GB", "Steam 92 %"), f.datos.map { it.valor })
        assertEquals(listOf("tomado de Steam", "—", "sin datos de logros", "en D:", "Muy positivas"), f.datos.map { it.detalle })
        assertEquals(listOf("Ghost of Tsushima"), f.similares.map { it.nombre })
        assertNotNull(f.duracion)
        // editar: el nombre y el ejecutable quedan como editados (una nueva búsqueda no los cambia)
        val e = g.conDatos(f.editables.copy(nombre = "RDR2", ejecutable = "D:\\RDR2.exe"))
        assertEquals("RDR2", e.title)
        assertTrue(Game_FIELD_TITLE in e.userEdited && Game_FIELD_EXE in e.userEdited)
    }

    private val Game_FIELD_TITLE = com.aio.juegos.motor.Game.FIELD_TITLE
    private val Game_FIELD_EXE = com.aio.juegos.motor.Game.FIELD_EXE
}
