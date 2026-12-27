package com.aio.juegos

import com.aio.juegos.motor.CoincidenciaSteam
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.InfoSteam
import com.aio.juegos.motor.LecturaCatalogo
import com.aio.juegos.motor.MediaType
import com.aio.juegos.motor.PreciosJuego
import com.aio.juegos.motor.TrailerJuego
import com.aio.musica.ArtistaRef
import com.aio.musica.CancionMusica
import com.aio.musica.TipoColeccion
import com.aio.musica.motor.ItemListaYt
import com.aio.prueba.enHiloUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lo que hay detrás de la página de un juego: los 10 parecidos, la banda sonora, el tráiler y elegir las imágenes. */
class FichaPartesTest {
    // ───────────── Similares

    private fun juego(nombre: String, ms: Long = 0) = JuegoCatalogo(NombresCatalogo.clave(nombre), nombre, emptyList(), emptyList(), null, ms)
    private fun info(app: String, nombre: String, vararg etiquetas: String, resenas: Int = 100) = InfoSteam(app, nombre, etiquetas = etiquetas.toList(), positivas = resenas, negativas = 0)

    private val base = BaseSimilares(info("1", "Red Dead Redemption 2", "Open World", "Story Rich", "Western", "Action", "Horses"))

    @Test fun sonDiezYLosMasParecidosVanPrimero() {
        val catalogo = listOf(juego("Red Dead Redemption 2")) + (1..30).map { juego("Relleno $it", it.toLong()) } +
            listOf(juego("Desperados III"), juego("Days Gone"), juego("Red Dead Redemption"))
        val datos = mapOf(
            "desperados iii" to info("10", "Desperados III", "Western", "Stealth"),
            "days gone" to info("11", "Days Gone", "Open World", "Zombies", "Western"),
            // la misma app con otro nombre: es el mismo juego
            "relleno 5" to info("1", "RDR2"),
        )
        val l = Similares.elegir("Red Dead Redemption 2", base, catalogo, datos)
        assertEquals(10, l.size)
        assertEquals(10, l.map { it.id }.distinct().size)
        assertEquals(setOf("Red Dead Redemption", "Days Gone"), l.take(2).map { it.nombre }.toSet(), "la saga y el que comparte dos etiquetas")
        assertEquals("Desperados III", l[2].nombre)
        assertEquals("En común: Western", l[2].motivo)
        assertTrue(l.none { it.id == "red dead redemption 2" || it.id == "relleno 5" }, "nunca él mismo")
        assertTrue(l.take(3).all { it.parecido } && l.drop(3).none { it.parecido }, "los que completan la lista se distinguen")
        assertEquals("Relleno 30", l[3].nombre, "y son los más recientes")
        assertEquals("Reciente en tus fuentes", l[3].motivo)
    }

    @Test fun conLasListasPorEtiquetaNoHaceFaltaPreguntarPorCadaJuego() {
        val catalogo = (1..40).map { juego("Juego $it", it.toLong()) }
        val b = base.copy(comunes = (1..12).associate { "juego $it" to CoincidenciaEtiquetas("app$it", if (it <= 4) setOf("Western", "Open World") else setOf("Western")) })
        val l = Similares.elegir("Red Dead Redemption 2", b, catalogo, emptyMap())
        assertEquals(10, l.size)
        assertTrue(l.all { it.parecido })
        assertEquals((1..4).map { "juego $it" }.toSet(), l.take(4).map { it.id }.toSet())
        assertTrue(l.first().portada!!.contains("/app"), "con la portada de Steam")
    }

    @Test fun elEnfocadoSeQuedaEnSuLugarYLosTuyosVanAlFinal() {
        val catalogo = (1..20).map { juego("Juego $it", it.toLong()) }
        val previos = Similares.elegir("Otro", BaseSimilares(null), catalogo, emptyMap()).map { it.id }
        assertEquals(10, previos.size, "aunque no se sepa nada del juego")
        val b = base.copy(comunes = (1..10).associate { "juego $it" to CoincidenciaEtiquetas("a$it", setOf("Western")) })
        val l = Similares.elegir("Otro", b, catalogo, emptyMap(), previos = previos, fijo = previos[3])
        assertEquals(10, l.size)
        assertEquals(previos[3], l[3].id, "llegaron otros mejores y el que se está viendo no se mueve")
        val sinMios = Similares.elegir("Otro", b, catalogo, emptyMap(), mios = setOf("juego 1"))
        assertEquals("juego 1", sinMios.last().id)
        assertEquals(3, Similares.elegir("Otro", b, catalogo.take(3), emptyMap()).size, "si no hay 10, los que haya")
    }

    @Test fun reconoceLaSaga() {
        assertTrue(Similares.mismaSaga("hades", "hades ii"))
        assertTrue(Similares.mismaSaga("resident evil 4", "resident evil village"))
        assertFalse(Similares.mismaSaga("red dead redemption 2", "red alert 3"))
        assertFalse(Similares.mismaSaga("dead space", "dead cells"))
    }

    @Test fun elMotorJuntaSusDatosYLasEtiquetas() {
        val raiz = Files.createTempDirectory("aio-similares")
        val pedidos = java.util.concurrent.atomic.AtomicInteger() // las etiquetas se piden a la vez
        val motor = MotorDescubrir(raiz, object : ProveedorCatalogo {
            override fun buscar(nombre: String) = CoincidenciaSteam("77", nombre)
            override fun detalles(appId: String) = InfoSteam(appId, "Hades")
            override fun etiquetas(appId: String) = Triple(listOf("Action", "Roguelike", "Mythology"), 90, 10)
            override fun tiendas() = emptyMap<String, String>()
            override fun ofertas(appId: String, tiendas: Map<String, String>) = PreciosJuego(emptyList())
            override fun tipoCambio(): Double? = null
            override fun trailer(appId: String) = TrailerJuego("T", "https://video/$appId", null)
            override fun conEtiqueta(etiqueta: String): Map<String, JuegoEtiqueta> { pedidos.incrementAndGet(); return mapOf("5" to JuegoEtiqueta("Dead Cells", 900), "6" to JuegoEtiqueta("Balatro")) }
        })
        try {
            val b = runBlocking(Dispatchers.Default) { enOtroHilo { motor.parecidosA("Hades", null) } }
            assertEquals("77", b.info?.appId)
            assertEquals(2, pedidos.get(), "«Action» no dice nada: solo se piden las propias")
            assertEquals(setOf("Roguelike", "Mythology"), b.comunes.getValue("dead cells").etiquetas)
            runBlocking(Dispatchers.Default) { enOtroHilo { motor.parecidosA("Hades", null) } }
            assertEquals(2, pedidos.get(), "y se recuerdan")
            assertEquals("https://video/77", motor.trailer("hades")?.url)
        } finally { motor.detener() }
    }

    /** Servicios que tardan lo suyo (a escala 1:10): la lista sale con lo primero que llegue y no con la suma de todos. */
    @Test fun losParecidosSalenEnseguidaYSeCompletanALaVez() {
        val raiz = Files.createTempDirectory("aio-similares-lentos")
        val etiquetas = listOf("Roguelike", "Mythology", "Dungeon Crawler", "Bullet Hell", "Fantasy")
        fun motor(red: Boolean, pedidos: java.util.concurrent.atomic.AtomicInteger) = MotorDescubrir(raiz, object : ProveedorCatalogo {
            fun espera(ms: Long) { pedidos.incrementAndGet(); if (!red) throw java.io.IOException("sin red"); Thread.sleep(ms) }
            override fun buscar(nombre: String): CoincidenciaSteam { espera(40); return CoincidenciaSteam("77", nombre) }
            override fun detalles(appId: String): InfoSteam { espera(150); return InfoSteam(appId, "Hades") }
            override fun etiquetas(appId: String): Triple<List<String>, Int?, Int?> { espera(120); return Triple(etiquetas, 90, 10) }
            override fun tiendas() = emptyMap<String, String>()
            override fun ofertas(appId: String, tiendas: Map<String, String>) = PreciosJuego(emptyList())
            override fun tipoCambio(): Double? = null
            override fun conEtiqueta(etiqueta: String): Map<String, JuegoEtiqueta> { espera(300); return mapOf("5" to JuegoEtiqueta("Dead Cells", 900), etiqueta to JuegoEtiqueta("Juego $etiqueta")) }
        })
        val pedidos = java.util.concurrent.atomic.AtomicInteger()
        val m = motor(true, pedidos)
        val avances = java.util.concurrent.CopyOnWriteArrayList<Pair<Long, BaseSimilares>>()
        val t0 = System.nanoTime()
        fun ms() = (System.nanoTime() - t0) / 1_000_000
        try {
            val b = runBlocking(Dispatchers.Default) { m.parecidosA("Hades", null) { avances += ms() to it } }
            val total = ms()
            println("parecidos: lo primero a los ${avances.first().first} ms, con datos de Steam a los ${avances.first { it.second.info != null }.first} ms, completos a los $total ms (uno por uno serían ${40 + 150 + 120 + 5 * 300} ms)")
            assertTrue(avances.first().first < 100, "la primera lista no espera a nadie")
            assertTrue(total < 1_200, "$total ms")
            assertEquals(etiquetas.toSet(), b.comunes.getValue("dead cells").etiquetas)
            assertTrue(avances.size >= 4, "mejora según llega cada parte: ${avances.size}")
            // otra vez: ya no pregunta nada
            val antes = pedidos.get(); runBlocking(Dispatchers.Default) { m.parecidosA("Hades", null) }; assertEquals(antes, pedidos.get())
        } finally { m.detener() }
        // al abrir AIO otra vez las etiquetas salen del disco, aunque no haya red
        val otro = motor(false, java.util.concurrent.atomic.AtomicInteger())
        try {
            otro.datos = mapOf("hades" to InfoSteam("77", "Hades", etiquetas = etiquetas, completo = true))
            val b = runBlocking(Dispatchers.Default) { otro.parecidosA("Hades", null) }
            assertEquals(etiquetas.toSet(), b.comunes.getValue("dead cells").etiquetas); assertFalse(b.sinRed)
        } finally { otro.detener() }
    }

    private suspend fun <T> enOtroHilo(b: suspend () -> T): T = b()

    @Test fun leeElTrailerDeSteam() {
        val nuevo = """{"1":{"success":true,"data":{"movies":[{"name":"A","hls_h264":"https://x/a.m3u8","highlight":false},{"name":"B","thumbnail":"https://x/b.jpg","dash_h264":"https://x/b.mpd","hls_h264":"https://x/b.m3u8","highlight":true}]}}}"""
        assertEquals(TrailerJuego("B", "https://x/b.m3u8", "https://x/b.jpg"), LecturaCatalogo.trailer(JSONObject(nuevo), "1"))
        val viejo = """{"1":{"success":true,"data":{"movies":[{"name":"V","webm":{"480":"http://x/v.webm"},"highlight":true}]}}}"""
        assertEquals("https://x/v.webm", LecturaCatalogo.trailer(JSONObject(viejo), "1")?.url)
        assertNull(LecturaCatalogo.trailer(JSONObject("""{"1":{"success":true,"data":[]}}"""), "1"), "sin tráiler")
    }

    // ───────────── Lo de la tienda, los logros, la última vez y la carpeta

    @Test fun loDeSteamSePideUnaVezYSeGuarda() {
        val raiz = Files.createTempDirectory("aio-mio")
        var fichas = 0; var busquedas = 0; var red = true
        val proveedor = object : ProveedorCatalogo {
            override fun buscar(nombre: String): CoincidenciaSteam? { if (!red) throw java.io.IOException("sin red"); busquedas++; return if (nombre == "Raro") null else CoincidenciaSteam("77", nombre) }
            override fun detalles(appId: String) = null
            override fun etiquetas(appId: String) = Triple(emptyList<String>(), null, null)
            override fun tiendas() = emptyMap<String, String>()
            override fun ofertas(appId: String, tiendas: Map<String, String>) = PreciosJuego(emptyList())
            override fun tipoCambio(): Double? = null
            override fun ficha(appId: String, previa: com.aio.juegos.motor.FichaTienda): com.aio.juegos.motor.FichaTienda {
                if (!red) throw java.io.IOException("sin red")
                fichas++; return previa.copy(descripcion = "De qué trata $appId", steamMs = System.currentTimeMillis())
            }
        }
        fun pedir(m: MotorDescubrir, nombre: String, app: String? = null, enLinea: Boolean = true) = enHiloUi { var r = false; val t = Thread { r = runBlocking { m.completarMio(nombre, app, enLinea) } }.apply { start() }; while (t.isAlive) { Thread.sleep(2); atenderUi() }; r }
        val m = MotorDescubrir(raiz, proveedor)
        assertTrue(pedir(m, "Hades"))
        assertEquals("De qué trata 77", m.fichas[m.claveMia("Hades", null)]?.descripcion)
        assertTrue(pedir(m, "Hades")); assertEquals(1, fichas, "ya se sabía")
        assertTrue(pedir(m, "Otro", "88")); assertEquals(1, busquedas, "con su app de Steam no se busca por nombre")
        assertTrue(pedir(m, "Raro")); assertNull(m.fichas[m.claveMia("Raro", null)]?.descripcion, "Steam no lo tiene: no se inventa")
        // AIO se cierra y se abre sin internet: sigue lo guardado, y lo que no estaba lo dice
        red = false
        val otro = MotorDescubrir(raiz, proveedor)
        assertTrue(pedir(otro, "Hades")); assertEquals("De qué trata 77", otro.fichas[otro.claveMia("Hades", null)]?.descripcion)
        assertFalse(pedir(otro, "Nuevo")); assertFalse(pedir(otro, "Nuevo", enLinea = false))
        m.detener(); otro.detener()
    }

    private fun atenderUi() { val cola = java.awt.Toolkit.getDefaultToolkit().systemEventQueue; while (cola.peekEvent() != null) (cola.nextEvent as? java.awt.ActiveEvent)?.dispatch() }

    @Test fun losLogrosDeSteam() {
        assertEquals(LogrosJuego(2, 3), MotorAmigos.leerLogros(JSONObject("""{"playerstats":{"success":true,"achievements":[{"apiname":"a","achieved":1},{"apiname":"b","achieved":0},{"apiname":"c","achieved":1}]}}""")))
        assertNull(MotorAmigos.leerLogros(JSONObject("""{"playerstats":{"error":"Requested app has no stats","success":false}}""")), "sin logros")
    }

    @Test fun laUltimaVezDiceHoyYAyerPorDia() {
        val zona = java.time.ZoneId.of("America/Matamoros")
        fun ms(d: Int, h: Int, min: Int) = java.time.ZonedDateTime.of(2026, 12, d, h, min, 0, 0, zona).toInstant().toEpochMilli()
        val ahora = ms(22, 1, 0)
        assertEquals("Hoy, 00:30", ultimaVez(ms(22, 0, 30), ahora, zona))
        assertEquals("Ayer, 22:14", ultimaVez(ms(21, 22, 14), ahora, zona), "hace menos de 24 horas, pero fue ayer")
        assertEquals("Hace 3 días", ultimaVez(ms(19, 23, 0), ahora, zona))
    }

    @Test fun laCarpetaDelJuegoEsLaDeInstalacion() {
        val raiz = Files.createTempDirectory("aio-carpeta").toFile()
        val bin = File(raiz, "bin/x64").apply { mkdirs() }
        val exe = File(bin, "juego.exe").apply { writeText("x") }
        val g = juegoDe.copy(installDir = raiz.path, exePath = exe.path)
        assertEquals(raiz, carpetaDe(g))
        assertEquals(bin, carpetaDe(g.copy(installDir = null)), "sin ella, la del ejecutable")
        assertEquals(bin, carpetaDe(g.copy(installDir = File(raiz, "borrada").path)))
        assertNull(carpetaDe(g.copy(installDir = exe.path, exePath = null)), "un archivo no es una carpeta: no se abre")
        assertNull(carpetaDe(juegoDe))
    }

    // ───────────── Banda sonora

    private fun item(id: String, titulo: String) = ItemListaYt(id, titulo, "Autor", null, -1, "")
    private fun cancion(id: String, titulo: String = id) = CancionMusica("yt:$id", titulo, listOf(ArtistaRef("Autor")), duracionSeg = 120)

    private class Banda(val a: List<ItemListaYt> = emptyList(), val p: List<ItemListaYt> = emptyList(), val c: List<CancionMusica> = emptyList(), val l: Map<String, List<CancionMusica>> = emptyMap()) : FuenteBanda {
        override fun albumes(texto: String) = a
        override fun playlists(texto: String) = p
        override fun canciones(texto: String) = c
        override fun lista(id: String) = l[id].orEmpty()
    }

    @Test fun distingueLaBandaSonoraDeLoQueSeLeParece() {
        fun si(j: String, t: String, lista: Boolean = false) = BuscadorBanda.puntos(j, t, esLista = lista) > 0
        assertTrue(si("Hades", "Hades: Original Soundtrack"))
        assertFalse(si("Hades", "Hades II Original Soundtrack"), "otra entrega")
        assertTrue(si("Hades II", "Hades 2 (Original Soundtrack)"), "el número en romano o no")
        assertTrue(si("Red Dead Redemption 2", "The Music of Red Dead Redemption 2 (Original Score)"))
        assertFalse(si("Red Dead Redemption 2", "Red Dead Redemption (Original Soundtrack)"))
        assertFalse(si("Control", "Out of Control"), "sin decir que es una banda sonora")
        assertFalse(si("Control", "Conquer & Control Original Soundtrack"), "otro juego")
        assertFalse(si("Celeste", "Celeste Piano Collections OST"), "una versión de otro")
        assertFalse(si("Celeste", "Celeste", lista = true), "una playlist tiene que decirlo")
    }

    @Test fun prefiereElAlbumYSiNoHayDiceQueNo() {
        val dos = (1..6).map { cancion("$it") }
        val f = Banda(a = listOf(item("mal", "Otra cosa"), item("ok", "Celeste Original Soundtrack")), p = listOf(item("pl", "Celeste OST")), l = mapOf("ok" to dos, "pl" to dos, "mal" to dos))
        val h = assertNotNull(BuscadorBanda.buscar("Celeste", f))
        assertEquals("ok", h.ref?.id); assertEquals(TipoColeccion.Album, h.ref?.tipo)
        assertEquals("6 canciones · 12 min", BuscadorBanda.resumen(h.canciones))
        assertEquals("pl", BuscadorBanda.buscar("Celeste", Banda(p = f.p, l = f.l))?.ref?.id, "sin álbum, la playlist")
        // un sencillo cede su lugar a lo completo, pero es mejor que nada
        val sencillo = item("s", "Celeste OST: Una")
        assertEquals("pl", BuscadorBanda.buscar("Celeste", Banda(a = listOf(sencillo), p = f.p, l = f.l + ("s" to dos.take(2))))?.ref?.id)
        assertEquals("s", BuscadorBanda.buscar("Celeste", Banda(a = listOf(sencillo), l = mapOf("s" to dos.take(2))))?.ref?.id)
        assertNull(BuscadorBanda.buscar("Celeste", Banda(a = listOf(item("mal", "Otra cosa")), l = f.l)))
        assertFailsWith<java.io.IOException>("sin red no es «no se encontró»") {
            BuscadorBanda.buscar("Celeste", object : FuenteBanda {
                private fun no(): Nothing = throw java.io.IOException("sin red")
                override fun albumes(texto: String) = no(); override fun playlists(texto: String) = no()
                override fun canciones(texto: String) = no(); override fun lista(id: String) = no()
            })
        }
    }

    // ───────────── Portada, fondo y logo

    private fun candidata(t: TipoImagen, i: Int, url: String = "https://x/$t$i.png") = ImagenCandidata("$t$i", url, url, t, MediaType.IMAGE, 600, 900, "SteamGridDB")

    private class Arte(val hay: Int, val porTanda: Int = 6, val rotas: Set<String> = emptySet(), val sinRed: Boolean = false, val hacer: (TipoImagen, Int) -> ImagenCandidata) : ProveedorArte {
        override fun tanda(juego: Game, tipo: TipoImagen, clave: String, pagina: Int): List<ImagenCandidata> {
            if (sinRed) throw java.io.IOException("sin red")
            return (0 until hay).drop(pagina * porTanda).take(porTanda).map { hacer(tipo, it) }
        }
        override fun sirve(c: ImagenCandidata) = c.id !in rotas
    }

    private val juegoDe = Game(id = "manual:x", source = GameSource.MANUAL, sourceId = "x", title = "X")
    private fun selector(p: ProveedorArte, clave: String = "k", enLinea: Boolean = true, guardar: suspend (ImagenCandidata) -> String? = { null }) =
        SelectorArte({ juegoDe }, { clave }, p, CoroutineScope(Dispatchers.Unconfined), guardar, enLinea, Dispatchers.Unconfined)

    @Test fun diezOpcionesYOtrasDiezCadaVez() {
        for (t in TipoImagen.entries) {
            val s = selector(Arte(27, rotas = setOf("${t}2"), hacer = ::candidata))
            s.abrir(t)
            val primeras = s.vista(t).opciones.map { it.id }
            assertEquals(listOf(0, 1, 3, 4, 5, 6, 7, 8, 9, 10).map { "$t$it" }, primeras, "10, saltando la que no existe")
            s.otras(t)
            val segundas = s.vista(t).opciones.map { it.id }
            assertEquals(10, segundas.size)
            assertTrue(segundas.none { it in primeras }, "otras 10")
            assertNull(s.vista(t).mensaje)
            s.otras(t)
            assertEquals(10, s.vista(t).opciones.size, "las que quedan y se empieza otra vez")
            assertTrue(s.vista(t).mensaje!!.startsWith("Ya viste todas"))
            repeat(4) { s.otras(t); assertEquals(10, s.vista(t).opciones.map { it.id }.distinct().size) }
        }
    }

    /** Salen conforme se revisan, y se puede elegir una sin esperar a las demás. */
    @Test fun lasImagenesLleganPocoAPoco() = enHiloUi {
        val pase = java.util.concurrent.Semaphore(5)
        val p = object : ProveedorArte {
            override fun tanda(juego: Game, tipo: TipoImagen, clave: String, pagina: Int) = if (pagina == 0) List(10) { candidata(tipo, it) } else emptyList()
            override fun sirve(c: ImagenCandidata): Boolean { pase.acquire(); return true }
        }
        val alcance = CoroutineScope(Dispatchers.Main)
        val s = SelectorArte({ juegoDe }, { "k" }, p, alcance, { null })
        fun hasta(si: () -> Boolean) { val f = System.currentTimeMillis() + 5_000; val cola = java.awt.Toolkit.getDefaultToolkit().systemEventQueue; while (!si()) { check(System.currentTimeMillis() < f); while (cola.peekEvent() != null) (cola.nextEvent as? java.awt.ActiveEvent)?.dispatch(); Thread.sleep(5) } }
        val t = TipoImagen.Portada
        s.abrir(t); assertTrue(s.vista(t).buscando)
        hasta { s.vista(t).opciones.size == 5 }; assertTrue(s.vista(t).buscando, "faltan las demás")
        s.elegir(t, "${t}1"); hasta { s.vista(t).opciones.any { it.enUso } }
        pase.release(5); hasta { !s.vista(t).buscando }
        assertEquals(10, s.vista(t).opciones.size); assertEquals("${t}1", s.vista(t).opciones.single { it.enUso }.id)
        // otro nombre a media búsqueda: lo de antes ya no llega
        s.otras(t); s.olvidar(); pase.release(20)
        assertTrue(s.vista(t).opciones.isEmpty()); assertFalse(s.vista(t).buscando)
    }

    @Test fun sinRedOSinClaveLoDice() {
        val t = TipoImagen.Logo
        selector(Arte(8, sinRed = true, hacer = ::candidata)).let { it.abrir(t); assertEquals(SelectorArte.SinRed, it.vista(t).mensaje); assertFalse(it.vista(t).buscando) }
        selector(Arte(8, hacer = ::candidata), enLinea = false).let { it.abrir(t); assertEquals(SelectorArte.SinRed, it.vista(t).mensaje) }
        selector(Arte(0, hacer = ::candidata), clave = "").let { it.abrir(t); assertTrue(it.vista(t).faltaClave); assertTrue("SteamGridDB" in it.vista(t).mensaje!!) }
        selector(Arte(1, hacer = ::candidata), clave = "").let { it.abrir(t); assertEquals(1, it.vista(t).opciones.size); assertTrue(it.vista(t).faltaClave) }
        val mala = object : ProveedorArte {
            override fun tanda(juego: Game, tipo: TipoImagen, clave: String, pagina: Int) = throw com.aio.juegos.motor.HttpException(401, "no")
            override fun sirve(c: ImagenCandidata) = true
        }
        selector(mala).let { it.abrir(t); assertTrue("no aceptó tu clave" in it.vista(t).mensaje!!) }
    }

    @Test fun laElegidaSeGuardaEnElJuegoYNoLaCambiaUnaBusqueda() = enHiloUi {
        val raiz = Files.createTempDirectory("aio-arte")
        val imagen = File(raiz.toFile(), "origen.png").apply {
            javax.imageio.ImageIO.write(java.awt.image.BufferedImage(1000, 1000, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", this)
        }
        val motor = MotorJuegos(raiz)
        val g = motor.agregar("Juego", raiz.resolve("juego.exe"), esJuego = true)
        for (t in TipoImagen.entries) {
            val c = candidata(t, 0, imagen.path).copy(local = true)
            val error = runBlockingUi { motor.ponerImagen(g.id, c) }
            assertNull(error)
            val puesta = motor.juego(g.id)!!.artwork[t.clase()]!!
            assertTrue(File(puesta.location).isFile && !puesta.isRemote, "queda en la carpeta de Portadas: sirve sin conexión")
            assertTrue(motor.juego(g.id)!!.isEdited(Game.artworkField(t.clase())))
        }
        val conArte = motor.juego(g.id)!!
        assertEquals(conArte.artwork.cover!!.location, conArte.aBiblioteca().portada, "la misma en la Biblioteca y el Inicio")
        fichaDe(conArte).let { f ->
            assertEquals(listOf(conArte.artwork.cover!!.location, conArte.artwork.hero!!.location, conArte.artwork.logo!!.location), listOf(f.portada, f.fondo, f.logo))
        }
        // otra portada: la de antes se borra y solo cambia esa
        val vieja = File(conArte.artwork.cover!!.location)
        Thread.sleep(5)
        assertNull(runBlockingUi { motor.ponerImagen(g.id, candidata(TipoImagen.Portada, 1, imagen.path).copy(local = true)) })
        val despues = motor.juego(g.id)!!
        assertNotEquals(vieja.path, despues.artwork.cover!!.location)
        assertFalse(vieja.exists())
        assertEquals(conArte.artwork.hero, despues.artwork.hero)
        // se guarda y se vuelve a leer
        val leido = Game.fromJson(JSONObject(despues.toJson().toString()))!!
        assertEquals(despues.artwork, leido.artwork); assertEquals(despues.userEdited, leido.userEdited)
        // una búsqueda en la tienda no la cambia
        val nueva = com.aio.juegos.motor.DetectedGame(GameSource.MANUAL, despues.sourceId, "Juego", true, artwork = com.aio.juegos.motor.GameArtwork(cover = com.aio.juegos.motor.ArtworkRef("https://tienda/x.jpg")))
        assertEquals(despues.artwork.cover, com.aio.juegos.motor.LibraryMerger.update(despues, nueva).artwork.cover)
        // una que no se puede bajar no cambia nada
        assertNotNull(runBlockingUi { motor.ponerImagen(g.id, candidata(TipoImagen.Portada, 2, "/no/existe.png").copy(local = true)) })
        assertEquals(despues.artwork, motor.juego(g.id)!!.artwork)
        motor.detener()
    }

    private fun <T> runBlockingUi(b: suspend () -> T): T = runBlocking { b() }
}
