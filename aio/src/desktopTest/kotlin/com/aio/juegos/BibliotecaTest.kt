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
        e.moverOrden(1)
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
        // mientras llega lo de Steam, la página ya se ve; lo que no se sabe no se inventa
        val pronto = fichaDe(g, busqueda = BusquedaTienda.Buscando)
        assertEquals(listOf("Buscando…", "Buscando…", "Buscando…", "Hace 3 días", "—", "121 GB"), pronto.datos.map { it.valor })
        assertEquals("Buscando capturas…", pronto.avisoCapturas)
        val tienda = com.aio.juegos.motor.FichaTienda(
            desarrollador = "Rockstar Games", editor = "Take-Two", clasificacion = "PEGI 18", steamMs = 1, descripcion = "Arthur Morgan huye.", anio = 2019,
            capturas = List(9) { com.aio.juegos.motor.CapturaJuego("m$it", "g$it") },
        )
        val f = fichaDe(g, tienda, logros = LogrosJuego(4, 51))
        assertEquals(listOf("Editor", "Desarrollador", "Lanzamiento", "Última vez", "Logros", "Tamaño"), f.datos.map { it.titulo })
        assertEquals(listOf("Take-Two", "Rockstar Games", "2019", "Hace 3 días", "4 de 51", "121 GB"), f.datos.map { it.valor })
        assertEquals(listOf("Rockstar", "Steam", "PEGI 18"), f.recuadros)
        assertEquals("Arthur Morgan huye.", f.descripcion)
        assertEquals(5, f.capturas.size, "las 5 primeras de la tienda")
        assertEquals(listOf("2.6 h", "~50 h", "~165 h", "Steam 92 % · Muy positivas"), f.extras.map { it.valor })
        assertEquals("1998", fichaDe(g.copy(releaseDate = "12 nov 1998"), tienda).datos[2].valor, "lo que tú editaste va primero")
        // lo que se guarda se vuelve a leer igual
        assertEquals(tienda, com.aio.juegos.motor.FichaTienda.fromJson(org.json.JSONObject(tienda.toJson().toString())))
        // editar: el nombre y el ejecutable quedan como editados (una nueva búsqueda no los cambia)
        val e = g.conDatos(f.editables.copy(nombre = "RDR2", ejecutable = "D:\\RDR2.exe"))
        assertEquals("RDR2", e.title)
        assertTrue(Game_FIELD_TITLE in e.userEdited && Game_FIELD_EXE in e.userEdited)
    }

    private val Game_FIELD_TITLE = com.aio.juegos.motor.Game.FIELD_TITLE
    private val Game_FIELD_EXE = com.aio.juegos.motor.Game.FIELD_EXE
}
