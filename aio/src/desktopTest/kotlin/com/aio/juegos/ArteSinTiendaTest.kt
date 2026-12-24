package com.aio.juegos

import com.aio.juegos.motor.ArteConsolas
import com.aio.juegos.motor.ArteIgdb
import com.aio.juegos.motor.ArteWikipedia
import com.aio.juegos.motor.ArtworkRef
import com.aio.juegos.motor.ConsolaLibretro
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameArtwork
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.LecturaLibretro
import com.aio.juegos.motor.MediaType
import com.aio.juegos.motor.pistasDe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Las portadas de los juegos que no vende ninguna tienda (el caso de «Def Jam» con RecompLauncher), con respuestas recortadas de las de verdad. */
class ArteSinTiendaTest {
    private fun dat(vararg n: String) = "clrmamepro (\n\tname \"Una consola\"\n)\n" + n.joinToString("\n") { "game (\n\tname \"$it\"\n\trom ( name \"$it.iso\" size 1 )\n)" }
    private val gc = dat("Def Jam - Fight for NY (Europe) (En,Fr)", "Def Jam - Fight for NY (USA)", "Def Jam - Vendetta (USA)", "Defender (USA)", "Zelda Collection (USA) (Demo)")
    private val n64 = dat("Legend of Zelda, The - Majora's Mask (Europe) (Rev 1)", "Legend of Zelda, The - Majora's Mask (USA)", "Star Fox 64 (USA)")
    private fun consolas(pedidas: AtomicInteger = AtomicInteger(), carpeta: java.io.File = Files.createTempDirectory("aio-consolas").toFile()) = ArteConsolas({ carpeta }, { u ->
        pedidas.incrementAndGet()
        when { "GameCube" in u -> gc; "Nintendo%2064" in u -> n64; "PlayStation%202" in u -> dat("Def Jam - Fight for NY (USA)"); "Xbox" in u -> throw IOException("no contesta"); else -> dat("Otro juego (USA)") }
    }) { u -> u.takeUnless { "Named_Logos" in it } }

    @Test fun elNombreSeReconoceComoQuieraQueVengaEscrito() {
        for (n in listOf("Def Jam Fight for NY", "Def Jam: Fight for NY", "DEF JAM FIGHT FOR NY", "def jam - fight for new york")) {
            val l = consolas().segura(n, emptyList())!!
            assertEquals("Def Jam: Fight for NY", l.nombre, n)
            assertEquals("https://raw.githubusercontent.com/libretro-thumbnails/Nintendo_-_GameCube/master/Named_Boxarts/Def%20Jam%20-%20Fight%20for%20NY%20%28USA%29.png", l.portadas.single().url, "la de Estados Unidos")
            assertTrue(l.logos.isEmpty() && l.capturas.size == 2, "solo las imágenes que existen")
            assertEquals(listOf("RetroArch · GameCube", "RetroArch · PlayStation 2"), consolas().para(n).map { it.tienda }, "una consola que no contesta no detiene a las demás")
        }
        assertEquals("The Legend of Zelda: Majora's Mask", consolas().segura("The Legend of Zelda Majora's Mask", emptyList())?.nombre)
        assertEquals("The Legend of Zelda: Majora's Mask", consolas().segura("Legend of Zelda: Majoras Mask", emptyList())?.nombre)
        assertEquals("The Legend of Zelda: Majora's Mask", consolas().segura("Zelda Majora's Mask", emptyList())?.nombre)
        assertNull(consolas().segura("Zelda", emptyList())?.nombre, "una sola palabra no basta")
        assertNull(consolas().segura("Star Fox", emptyList()), "otro número es otro juego")
    }

    @Test fun conElNombreAMediasDecideElEjecutableYSiHayDudaNoSePoneSola() {
        assertNull(consolas().segura("Def Jam", emptyList()), "Fight for NY o Vendetta: hay duda")
        val g = Game(id = "m", source = GameSource.MANUAL, sourceId = "x", title = "Def Jam", exePath = "C:\\Recomp\\DefJamFightForNY-Recomp\\DefJamFightForNY.exe", installDir = "C:\\Recomp\\DefJamFightForNY-Recomp")
        assertEquals("Def Jam: Fight for NY", consolas().segura(g.title, pistasDe(g))?.nombre)
        // a mano salen todos, para elegir viéndolos
        assertEquals(listOf("Def Jam: Fight for NY", "Def Jam: Vendetta"), consolas().para("Def Jam").map { it.nombre }.distinct())
    }

    @Test fun lasListasSeBajanUnaVezYSinRedSeDice() {
        val n = AtomicInteger(); val c = Files.createTempDirectory("aio-consolas").toFile()
        consolas(n, c).para("Def Jam"); assertEquals(ConsolaLibretro.entries.size, n.get())
        n.set(0); consolas(n, c).para("Star Fox 64"); assertEquals(1, n.get(), "solo la que no contestó")
        assertFailsWith<IOException> { ArteConsolas({ Files.createTempDirectory("x").toFile() }, { throw IOException("sin red") }) { it }.para("Def Jam") }
        assertTrue(LecturaLibretro.nombres(gc).none { "Demo" in it })
    }

    @Test fun unaImagenRepetidaEsUnAccesoDirecto() {
        val u = "https://raw.githubusercontent.com/libretro-thumbnails/Nintendo_-_GameCube/master/Named_Logos/A%20%28USA%29.png"
        assertEquals("https://raw.githubusercontent.com/libretro-thumbnails/Nintendo_-_GameCube/master/Named_Logos/A%20%28Europe%29.png", LecturaLibretro.destino(u, "A (Europe).png\n"))
        assertNull(LecturaLibretro.destino(u, "../../../../otra/cosa.png"), "nunca sale de la colección")
        assertNull(LecturaLibretro.destino(u, "esto no es una ruta"))
    }

    @Test fun wikipediaSoloVideojuegosQueSeLlamenAsi() {
        val j = JSONObject("""{"query":{"pages":{
            "1":{"title":"Def Jam: Fight for NY","description":"2004 video game","original":{"source":"https://upload.wikimedia.org/a.jpg?utm=1","width":256,"height":326},"thumbnail":{"source":"https://upload.wikimedia.org/a.jpg"}},
            "2":{"title":"Def Jam Recordings","description":"American record label","original":{"source":"https://upload.wikimedia.org/b.png","width":300,"height":300}},
            "3":{"title":"Def Jam: Icon","description":"2007 video game","original":{"source":"https://upload.wikimedia.org/c.jpg","width":256,"height":320}},
            "4":{"title":"Def Jam Rapstar","description":"2010 video game","original":{"source":"https://upload.wikimedia.org/logo.svg","width":256,"height":320}}}}}""")
        assertEquals(listOf("Def Jam: Fight for NY" to 3), ArteWikipedia.leer(j, "Def Jam Fight for NY").map { it.first.nombre to it.second })
        assertEquals("https://upload.wikimedia.org/a.jpg", ArteWikipedia.leer(j, "Def Jam Fight for NY").single().first.portadas.single().url)
        assertEquals(setOf("Def Jam: Fight for NY", "Def Jam: Icon"), ArteWikipedia.leer(j, "Def Jam").map { it.first.nombre }.toSet())
        val i = ArteIgdb.leer(JSONArray("""[{"name":"Def Jam: Fight for NY","cover":{"image_id":"co1x"},"artworks":[{"image_id":"ar1"}]},{"name":"Otra cosa","cover":{"image_id":"zz"}}]"""), "Def Jam Fight for NY")
        assertEquals("https://images.igdb.com/igdb/image/upload/t_cover_big_2x/co1x.jpg", i.single().first.portadas.single().url)
    }

    /** «Cambiar imagen» con otro texto: se busca por él y no por el nombre del juego. */
    @Test fun sePuedeBuscarConOtroNombre() {
        val pedidos = ArrayList<String>()
        val p = object : ProveedorArte {
            override fun tanda(juego: Game, tipo: TipoImagen, clave: String, pagina: Int): List<ImagenCandidata> {
                pedidos += "${juego.title}|${juego.steamAppId}|$pagina"
                return if (juego.title == "Def Jam Fight for NY" && pagina == 0) List(3) { ImagenCandidata("a$it", "https://x/$it", "https://x/$it", tipo, MediaType.IMAGE, proveedor = "RetroArch") } else emptyList()
            }
            override fun sirve(c: ImagenCandidata) = true
        }
        val g = Game(id = "m", source = GameSource.MANUAL, sourceId = "x", title = "DJ juego", steamAppId = "99")
        val s = SelectorArte({ g }, { "" }, p, CoroutineScope(Dispatchers.Unconfined), { null }, hilo = Dispatchers.Unconfined)
        s.abrir(TipoImagen.Portada)
        val v = s.vista(TipoImagen.Portada)
        assertTrue(v.opciones.isEmpty() && v.mensaje!!.contains("«DJ juego»") && v.mensaje!!.contains("otro nombre"), "se dice qué se buscó y qué hacer: ${v.mensaje}")
        s.buscar("  Def Jam Fight for NY ", TipoImagen.Portada)
        assertEquals(3, s.vista(TipoImagen.Portada).opciones.size)
        assertTrue("Def Jam Fight for NY|null|0" in pedidos, "sin la app de Steam del otro nombre: $pedidos")
        s.buscar("", TipoImagen.Portada)
        assertEquals("", s.texto, "vacío: otra vez el nombre del juego")
    }

    private fun esperar(que: String, si: () -> Boolean) { val fin = System.currentTimeMillis() + 8_000; while (!si()) { check(System.currentTimeMillis() < fin) { que }; Thread.sleep(10) } }
    private fun arte(u: String) = GameArtwork(cover = ArtworkRef(u, MediaType.IMAGE), hero = ArtworkRef(u, MediaType.IMAGE)) to null

    /** Pocas a la vez, primero lo que se ve, y lo que no hay no se vuelve a buscar en cada arranque. */
    @Test fun laColaVaDeAPocasYPrimeroLoQueSeVe() {
        val juegos = (1..40).map { Game(id = "j$it", source = GameSource.MANUAL, sourceId = "$it", title = "Juego $it") }.associateBy { it.id }
        val archivo = Files.createTempDirectory("aio-cola").resolve("a.json")
        val ahora = AtomicInteger(); val maximo = AtomicInteger(); val orden = java.util.Collections.synchronizedList(ArrayList<String>())
        val puestos = java.util.concurrent.ConcurrentHashMap<String, Any>(); val veces = AtomicInteger()
        fun cola() = ColaArte(CoroutineScope(Dispatchers.IO), { juegos[it] }, { g ->
            orden += g.id; maximo.accumulateAndGet(ahora.incrementAndGet(), ::maxOf); Thread.sleep(15); ahora.decrementAndGet()
            when (g.id) { "j7" -> null; "j8" -> throw IOException("sin red"); else -> arte("https://x/${g.id}") }
        }, { veces.incrementAndGet(); puestos.putAll(it) }) { archivo }
        // sin ventana: se pone en el hilo de Swing, que aquí también corre
        cola().run { priorizar(listOf("j30", "j31")); agregar(juegos.values.toList()); esperar("terminan") { pendientes == 0 && puestos.size == 38 } }
        assertEquals(ColaArte.ALaVez, maximo.get())
        assertTrue(orden.indexOf("j30") < 6 && orden.indexOf("j31") < 7, "$orden")
        assertTrue(veces.get() < 10, "se ponen juntas: ${veces.get()} veces para 38")
        orden.clear()
        cola().run { agregar(listOf(juegos.getValue("j7"), juegos.getValue("j8"))); esperar("otra vez") { pendientes == 0 && orden.isNotEmpty() } }
        assertEquals(listOf("j8"), orden.toList(), "el que no hubo no se busca otra vez; el que falló por la red, sí")
        orden.clear()
        cola().run { agregar(listOf(juegos.getValue("j7").copy(title = "Con otro nombre"))); esperar("con otro nombre") { orden.isNotEmpty() } }
    }

    /** Al corregir el nombre en Editar datos se busca otra vez, sin lo que se halló con el de antes. */
    @Test fun alCambiarElNombreSeBuscaOtraVez() {
        val m = MotorJuegos(Files.createTempDirectory("aio-motor"))
        val buscados = java.util.Collections.synchronizedList(ArrayList<String>())
        m.buscadorArte = { g, _ -> buscados += g.title; if (g.title == "Def Jam Fight for NY") arte("https://x/bien.png") else GameArtwork(cover = ArtworkRef("https://x/mal.png", MediaType.IMAGE)) to "123" }
        com.aio.prueba.enHiloUi { m.agregar("Def Yam", java.nio.file.Path.of("/juegos/recomp.exe"), esJuego = true) }
        esperar("la primera") { m.juegos.single().artwork.cover != null }
        val g = m.juegos.single(); assertEquals("123", g.steamAppId)
        com.aio.prueba.enHiloUi { m.editar(g.id, DatosEditables("Def Jam Fight for NY", "", "", "", g.exePath.orEmpty(), "")) }
        esperar("la segunda") { m.juegos.single().artwork.cover?.location == "https://x/bien.png" }
        assertNull(m.juegos.single().steamAppId, "la app de Steam era del nombre equivocado")
        assertNotNull(m.juegos.single().artwork.hero)
    }

    /** Con internet (-Paio.red=true): el caso del usuario, de punta a punta. */
    @Test fun red_defJam() {
        if (System.getProperty("aio.red") == null) return
        for (n in listOf("Def Jam", "Def Jam Fight for NY", "Def Jam: Fight for NY")) {
            val g = Game(id = "m:$n", source = GameSource.MANUAL, sourceId = n, title = n)
            val t = System.currentTimeMillis()
            for (tipo in TipoImagen.entries) {
                val l = ProveedorArteReal.tanda(g, tipo, "", 0)
                val sirven = l.filter { ProveedorArteReal.sirve(it) }
                println("RED $n · $tipo: ${sirven.size} de ${l.size} · ${sirven.groupBy { it.proveedor }.mapValues { it.value.size }} · ${System.currentTimeMillis() - t} ms")
                if (tipo == TipoImagen.Portada) assertTrue(sirven.isNotEmpty())
            }
        }
        val m = MotorJuegos(Files.createTempDirectory("aio-motor"))
        for (n in listOf("Def Jam Fight for NY", "Def Jam", "Super Mario 64", "Sonic Unleashed", "Zelda Majora's Mask", "Banjo-Kazooie", "Perfect Dark", "Simpsons Hit & Run")) {
            val g = Game(id = "m:$n", source = GameSource.MANUAL, sourceId = n, title = n, exePath = if (n == "Def Jam") "C:\\R\\DefJamFightForNY.exe" else null)
            val t = System.currentTimeMillis()
            println("RED sola $n: ${m.buscadorArte(g, "")?.first?.cover?.location} · ${System.currentTimeMillis() - t} ms")
        }
    }
}
