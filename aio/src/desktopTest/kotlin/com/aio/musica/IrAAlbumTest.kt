@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.aio.musica

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import com.aio.capturas.Portadas
import com.aio.entrada.Boton
import com.aio.musica.motor.BuscadorAlbum
import com.aio.musica.motor.FuenteAlbum
import com.aio.musica.motor.FuenteAlbumPublica
import com.aio.musica.motor.ItemListaYt
import com.aio.musica.motor.ListaYt
import com.aio.musica.motor.MotorMusicaReal
import com.aio.musica.motor.OyenteReproductor
import com.aio.musica.motor.Reproductor
import com.aio.shell.Seccion
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** «Ir a álbum»: de qué álbum es una canción, a dónde lleva desde cada menú y a dónde regresa B. */
class IrAAlbumTest {
    private fun cancion(id: String, titulo: String, artista: String = "Nova Ríos", album: String? = null) = CancionMusica(id, titulo, listOf(ArtistaRef(artista)), album = album)

    /** Un catálogo de mentira: álbum (id, título, autor) → sus canciones. */
    private class Fuente(val nombres: List<String> = emptyList(), vararg val discos: Triple<String, String, String>, val canciones: Map<String, List<String>> = emptyMap(), val sinRed: Boolean = false, val tarda: Long = 0) : FuenteAlbum {
        var pedidos = 0
        private fun red() { pedidos++; if (tarda > 0) Thread.sleep(tarda); if (sinRed) throw java.io.IOException("sin red") }
        override fun nombres(titulo: String, artista: String): List<String> { red(); return nombres }
        override fun albumes(texto: String): List<ItemListaYt> { red(); return discos.map { (id, t, a) -> ItemListaYt(id, t, a, null, -1, "") } }
        override fun lista(id: String): ListaYt {
            red()
            val d = discos.first { it.first == id }
            return ListaYt(id, d.second, d.third, null, null, canciones[id].orEmpty().mapIndexed { i, t -> CancionMusica("yt:$id$i", t, listOf(ArtistaRef(d.third)), album = d.second, albumId = id) }, "")
        }
    }

    // ───────────── De qué álbum es

    @Test fun sinSaberElAlbumLoHallaYSoloValeUnoQueLaTenga() {
        val c = cancion("dz:1", "Faro (Video oficial)")
        val f = Fuente(
            listOf("Grandes éxitos", "Faro", "Mareas"), Triple("rec", "Grandes éxitos", "Nova Ríos"), Triple("otro", "Mareas", "Otra Banda"), Triple("sen", "Faro", "Nova Ríos"), Triple("ok", "Mareas (Edición de lujo)", "Nova Ríos"),
            canciones = mapOf("rec" to List(12) { "Éxito $it" } + "Faro", "otro" to listOf("Olas", "Nada", "Tres", "Cuatro"), "sen" to listOf("Faro"), "ok" to listOf("Uno", "Nova Ríos - Faro", "Tres", "Cuatro", "Cinco")),
        )
        assertEquals("ok", BuscadorAlbum.buscar(c, f)?.id, "el disco antes que el sencillo y la recopilación")
        val soloSencillo = Fuente(listOf("Faro"), Triple("sen", "Faro", "Nova Ríos"), canciones = mapOf("sen" to listOf("Faro")))
        assertEquals("sen", BuscadorAlbum.buscar(c, soloSencillo)?.id, "un sencillo también es su álbum")
        assertNull(BuscadorAlbum.buscar(c, Fuente(listOf("Mareas"), Triple("otro", "Mareas", "Otra Banda"), canciones = mapOf("otro" to listOf("Olas")))), "uno que se llama igual pero no la tiene, no")
        assertNull(BuscadorAlbum.buscar(c, Fuente()))
        val cuatro = listOf("Faro", "Dos", "Tres", "Cuatro")
        assertEquals("ok", BuscadorAlbum.buscar(c, Fuente(listOf("Mareas 25 Super Deluxe", "Mareas"), Triple("25", "Mareas 25 Super Deluxe", "Nova Ríos"), Triple("ok", "Mareas", "Nova Ríos"), canciones = mapOf("25" to cuatro, "ok" to cuatro)))?.id, "el disco original antes que su reedición")
    }

    @Test fun conElNombreDelAlbumLoAbreAunqueElTituloVengaDistinto() {
        val f = Fuente(emptyList(), Triple("x", "Mareas", "Otra Banda"), Triple("ok", "Mareas", "Nova Ríos"), canciones = mapOf("x" to listOf("Olas"), "ok" to listOf("Lighthouse", "Dos")))
        assertEquals("ok", BuscadorAlbum.buscar(cancion("pc:a.mp3", "Faro", album = "Mareas"), f)?.id)
    }

    @Test fun sinRedNoEsLoMismoQueNoEncontrarlo() {
        assertFailsWith<java.io.IOException> { BuscadorAlbum.buscar(cancion("dz:1", "Faro"), Fuente(sinRed = true)) }
    }

    @Test fun leeLosAlbumesDelCatalogoPublico() {
        fun t(titulo: String, artista: String, album: String) = """{"title":"$titulo","artist":{"name":"$artista"},"album":{"title":"$album"}}"""
        val r = FuenteAlbumPublica.deBusqueda("""{"data":[${t("Faro", "Nova Ríos", "Mareas")},${t("Faro (Live)", "Nova Ríos", "En vivo")},${t("Faro", "Karaoke Total", "Pistas")},${t("Faro rojo", "Nova Ríos", "Otro")},${t("Faro", "Nova Ríos", "Mareas")}]}""", "Faro", "Nova Ríos")
        assertEquals(listOf("Mareas", "En vivo"), r)
    }

    private object Mudo : Reproductor {
        override val disponible = true
        override var oyente: OyenteReproductor? = null
        override fun abrir(url: String, cabeceras: Map<String, String>, inicioMs: Long, pausado: Boolean) = Unit
        override fun pausar(pausa: Boolean) = Unit
        override fun irA(ms: Long) = Unit
        override fun volumen(v: Int) = Unit
        override fun silencio(s: Boolean) = Unit
        override fun detener() = Unit
        override fun normalizar(si: Boolean) = Unit
        override fun salida(id: String) = Unit
        override fun salidas() = emptyList<Pair<String, String>>()
        override fun cerrar() = Unit
    }

    private fun conMotor(f: FuenteAlbum?, espera: Long = 5_000, cuerpo: suspend (MotorMusicaReal) -> Unit) {
        val datos = Files.createTempDirectory("aio-album").toFile()
        val m = MotorMusicaReal(Mudo, datos, enLinea = false, fuenteAlbum = f, esperaAlbumMs = espera)
        try { runBlocking { cuerpo(m) } } finally { m.cerrar(); datos.deleteRecursively() }
    }

    @Test fun elMotorLoRecuerdaYNoEsperaDeMas() {
        val c = cancion("dz:1", "Faro")
        val f = Fuente(listOf("Mareas"), Triple("ok", "Mareas", "Nova Ríos"), canciones = mapOf("ok" to listOf("Faro", "Dos", "Tres", "Cuatro")))
        conMotor(f) { m ->
            val esperado = ResultadoAlbum.Hallado(RefColeccion(TipoColeccion.Album, "ok", "Mareas"))
            assertEquals(esperado, m.albumDe(c))
            val n = f.pedidos
            assertEquals(esperado, m.albumDe(c.copy(id = "yt:otra")), "la misma canción de otro lado")
            assertEquals(n, f.pedidos, "no se vuelve a buscar")
            assertEquals(ResultadoAlbum.Hallado(RefColeccion(TipoColeccion.Album, "ya", "Ya")), m.albumDe(cancion("yt:z", "Z", album = "Ya").copy(albumId = "ya")))
            assertEquals(n, f.pedidos, "si la canción ya lo dice, no se busca")
        }
        conMotor(Fuente()) { m -> assertEquals(ResultadoAlbum.NoHallado, m.albumDe(c)) }
        val caida = Fuente(sinRed = true)
        conMotor(caida) { m ->
            assertEquals(ResultadoAlbum.SinRespuesta, m.albumDe(c))
            val n = caida.pedidos
            m.albumDe(c)
            assertTrue(caida.pedidos > n, "un fallo de red no se recuerda")
        }
        conMotor(Fuente(tarda = 1500), espera = 150) { m ->
            val t = System.nanoTime()
            assertEquals(ResultadoAlbum.SinRespuesta, m.albumDe(c))
            assertTrue((System.nanoTime() - t) / 1_000_000 < 1200, "tiene un tiempo máximo")
        }
        // sin internet, lo de tu PC se abre con tus archivos
        conMotor(null) { m ->
            val r = assertIs<ResultadoAlbum.Hallado>(m.albumDe(cancion("pc:a.mp3", "Faro", album = "Mareas").copy(origen = OrigenCancion.MiPc)))
            assertTrue(r.ref.id.startsWith("pc:")); assertEquals("Mareas", r.ref.titulo)
        }
    }

    // ───────────── La acción que comparten los menús

    private val album = RefColeccion(TipoColeccion.Album, "OLAKruta57", "Ruta 57")

    @Test fun abreElAlbumYBRegresaADondeEstabas() {
        val e = EstadoMusica(); val c = MuestraMusicaCancion
        e.irAColeccion(RefColeccion.MeGusta)
        e.irAAlbum(c)
        val p = assertIs<PantallaMusica.Coleccion>(e.arriba)
        assertEquals(album, p.ref); assertEquals(c, p.cancion); assertEquals(c, e.porSenalar)
        // otra del mismo álbum: no se amontona otra página
        val otra = com.aio.datos.MuestraMusica.album[4]
        e.irAAlbum(otra)
        assertEquals(2, e.pila.size); assertEquals(otra, e.porSenalar)
        e.volver()
        assertEquals(RefColeccion.MeGusta, (e.arriba as PantallaMusica.Coleccion).ref)
        // desde la pantalla de reproducción con su cola
        e.abrirReproduciendo(conCola = true)
        e.irAAlbum(c)
        assertFalse(e.reproduciendo)
        e.volver()
        assertTrue(e.reproduciendo && e.cola && !e.letras)
        assertEquals(1, e.pila.size)
    }

    @Test fun mientrasSeBuscaNoSeAbreNadaSiYaTeFuiste() {
        val e = EstadoMusica(); val c = cancion("dz:1", "Faro")
        e.irAAlbum(c)
        val p = assertIs<PantallaMusica.BuscandoAlbum>(e.arriba)
        e.volver()
        e.albumHallado(p, album)
        assertNull(e.arriba)
        e.irAAlbum(c)
        e.albumHallado(e.arriba as PantallaMusica.BuscandoAlbum, album)
        assertEquals(1, e.pila.size)
        assertEquals(album, (e.arriba as PantallaMusica.Coleccion).ref)
        assertTrue(e.volver()); assertNull(e.arriba)
        // si debajo ya estaba ese álbum, se queda uno solo
        e.irAAlbum(MuestraMusicaCancion); e.irAAlbum(c)
        e.albumHallado(e.arriba as PantallaMusica.BuscandoAlbum, album)
        assertEquals(1, e.pila.size)
    }

    @Test fun regresaAfueraSoloSiNoSalisteDeMusica() {
        val e = EstadoMusica(); var veces = 0
        e.irAAlbum(cancion("yt:b1", "Pista"), conocido = album, afuera = { veces++ })
        assertEquals(album, (e.arriba as PantallaMusica.Coleccion).ref)
        e.volver(); assertEquals(1, veces)
        e.irAAlbum(cancion("yt:b1", "Pista"), conocido = album, afuera = { veces++ })
        e.olvidarAfuera(); e.volver(); assertEquals(1, veces); assertNull(e.arriba)
    }

    @Test fun todaCancionLaOfreceMenosEnLaPaginaDeSuAlbum() {
        assertEquals("Ir a álbum", OpcionMenuMusica.IrAlAlbum.titulo)
        for (c in listOf(MuestraMusicaCancion, cancion("dz:1", "Faro"), cancion("pc:a.mp3", "Faro").copy(origen = OrigenCancion.MiPc))) {
            assertTrue(OpcionMenuMusica.IrAlAlbum in opcionesMenu(ObjetivoMenu.Cancion(c), false), c.id)
            assertTrue(OpcionMenuMusica.IrAlAlbum in opcionesMenu(ObjetivoMenu.Cancion(c, enPlaylist = "x"), true), c.id)
        }
        assertFalse(OpcionMenuMusica.IrAlAlbum in opcionesMenu(ObjetivoMenu.Cancion(MuestraMusicaCancion, enAlbum = true), false))
    }

    // ───────────── En la app

    private val MuestraMusicaCancion = com.aio.datos.MuestraMusica.album[5]

    /** Con el menú abierto: baja hasta «Ir a álbum» y A. */
    private fun PruebaMusica.elegirIrAAlbum(que: String) {
        val o = assertNotNull(m.menu, "$que: se abrió el menú").objetivo as ObjetivoMenu.Cancion
        val ops = opcionesMenu(o, motor.esMeGusta(o.cancion.id))
        assertTrue(OpcionMenuMusica.IrAlAlbum in ops, que)
        repeat(ops.indexOf(OpcionMenuMusica.IrAlAlbum) - m.menu!!.enfocada) { boton(Boton.Abajo) }
        boton(Boton.A)
        assertNull(m.menu, que)
        cuadros(12)
    }

    private fun PruebaMusica.enElAlbum(que: String, titulo: String) {
        val p = assertIs<PantallaMusica.Coleccion>(m.arriba, "$que: se abrió el álbum")
        assertEquals(album.id, p.ref.id, que)
        val i = com.aio.datos.MuestraMusica.album.indexOfFirst { it.titulo == titulo }
        assertEquals("c:OLAKruta57:$i", foco, "$que: el enfoque llega a la canción")
        val r = assertNotNull(mapa.lugar("c:OLAKruta57:$i"))
        assertTrue(r.top >= 0f && r.bottom <= 810f, "$que: y está a la vista: $r")
    }

    private fun PruebaMusica.derecho(clave: Any, mp: com.aio.entrada.MapaEnfoque = mapa) {
        val r = assertNotNull(mp.lugar(clave), "$clave está en la pantalla")
        val p = Offset(r.left + 30f, r.center.y)
        e.sendPointerEvent(PointerEventType.Move, p)
        e.sendPointerEvent(PointerEventType.Press, p, button = PointerButton.Secondary)
        e.sendPointerEvent(PointerEventType.Release, p, button = PointerButton.Secondary)
        cuadros()
    }

    private fun PruebaMusica.esperar(cond: () -> Boolean) { repeat(60) { if (!cond()) { Thread.sleep(30); cuadros(2) } }; assertTrue(cond()) }

    @Test fun desdeUnaPlaylistYLaBusquedaConElControl() = PruebaMusica.enCadaEstilo { es ->
        m.irAColeccion(RefColeccion(TipoColeccion.Playlist, "importada", "Mi playlist importada")); cuadros()
        irA("c:importada:5"); boton(Boton.RB)
        elegirIrAAlbum("$es playlist")
        enElAlbum("$es playlist", "Antes del amanecer")
        boton(Boton.B)
        assertEquals("importada", (m.arriba as PantallaMusica.Coleccion).ref.id)
        assertEquals("c:importada:5", foco, "$es: B regresa a la misma canción")
        // un resultado de la búsqueda no dice su álbum: se busca y, si no está, se dice
        m.irA(DestinoMusica.Buscar); m.busqueda = "luces apagadas"
        esperar { mapa.claves.any { it.toString().startsWith("res:") } }
        val res = mapa.claves.first { it.toString() == "res:1:yt:apagadas" }
        irA(res); boton(Boton.RB); elegirIrAAlbum("$es búsqueda")
        assertIs<PantallaMusica.BuscandoAlbum>(m.arriba)
        assertTrue("album yt:apagadas" in motor.registro)
        assertTrue(mapa.tiene("album:buscar"), "$es: se ofrece buscarla")
        captura("MusicaAlbumNoHallado__$es")
        boton(Boton.B)
        assertNull(m.arriba); assertEquals(DestinoMusica.Buscar, m.destino); assertEquals("luces apagadas", m.busqueda)
    }

    @Test fun unaRecomendadaBuscaSuAlbumYLlega() = PruebaMusica.enCadaEstilo { es ->
        val listo = kotlinx.coroutines.CompletableDeferred<ResultadoAlbum>()
        motor.buscarAlbum = { listo.await() }
        val clave = mapa.claves.first { it.toString().startsWith("rec:para-ti:1") } // «Kilómetro cero», sin álbum
        irA(clave); boton(Boton.RB); elegirIrAAlbum("$es recomendada")
        assertIs<PantallaMusica.BuscandoAlbum>(m.arriba, "$es: mientras, se ve que se busca")
        captura("MusicaBuscandoAlbum__$es")
        listo.complete(ResultadoAlbum.Hallado(album))
        esperar { m.arriba is PantallaMusica.Coleccion && m.porSenalar == null }
        enElAlbum("$es recomendada", "Kilómetro cero")
        boton(Boton.B)
        assertNull(m.arriba); assertEquals(clave, foco, "$es: B regresa a la recomendada")
    }

    @Test fun clicDerechoEnTodosLados() = PruebaMusica.enCadaEstilo { es ->
        fun probar(que: String, titulo: String? = null) {
            assertNotNull(assertNotNull(m.menu, "$es $que").ancla)
            elegirIrAAlbum("$es $que")
            if (titulo != null) enElAlbum("$es $que", titulo)
        }
        // lo que suena, en el reproductor de abajo
        derecho("rep:abrir"); probar("reproductor", "Luces de neón"); boton(Boton.B)
        // el resultado principal
        m.irA(DestinoMusica.Buscar); m.busqueda = "luces apagadas"; esperar { mapa.tiene("principal") }
        derecho("principal"); probar("principal", "Luces de neón"); boton(Boton.B)
        // la cola y la portada de la pantalla de reproducción: B regresa a ella
        m.irA(DestinoMusica.Inicio); m.alternarCola(es); cuadros(10)
        derecho("cola:3"); probar("cola", "Marea alta")
        boton(Boton.B)
        assertTrue(m.cola, "$es: la cola sigue abierta"); assertEquals(es == EstiloMusica.Tarjetas, m.reproduciendo)
        m.abrirReproduciendo(); cuadros(10)
        boton(Boton.RB); elegirIrAAlbum("$es reproduciendo"); enElAlbum("$es reproduciendo", "Luces de neón")
        boton(Boton.B); assertTrue(m.reproduciendo, "$es: B regresa a la pantalla de reproducción")
    }

    @Test fun elDedoQuietoAbreElMenuYNoPoneLaCancion() = PruebaMusica.enCadaEstilo { es ->
        m.irAColeccion(RefColeccion(TipoColeccion.Playlist, "importada", "Mi playlist importada")); cuadros(10)
        val r = assertNotNull(mapa.lugar("c:importada:2"))
        val p = Offset(r.left + 200f, r.center.y)
        var ms = 100_000L
        fun dedo(t: PointerEventType, donde: Offset) { e.sendPointerEvent(t, donde, timeMillis = ms, type = PointerType.Touch); cuadros(1) }
        val antes = motor.ahora.actual
        dedo(PointerEventType.Press, p)
        repeat(12) { Thread.sleep(80); cuadros(1) }
        ms += 900
        assertNotNull(m.menu, "$es: el menú sale sin levantar el dedo")
        dedo(PointerEventType.Release, p); cuadros()
        assertNotNull(m.menu, "$es: y se queda al levantarlo")
        assertEquals(antes, motor.ahora.actual, "$es: sin poner la canción")
        m.menu = null; cuadros()
        // arrastrar no es dejar el dedo; tocar sigue poniendo la canción
        dedo(PointerEventType.Press, p); ms += 20; dedo(PointerEventType.Move, p.copy(y = p.y - 60)); repeat(9) { Thread.sleep(80); cuadros(1) }; ms += 800
        dedo(PointerEventType.Release, p.copy(y = p.y - 60)); cuadros()
        assertNull(m.menu, "$es: arrastrar no lo abre")
        val q = assertNotNull(mapa.lugar("c:importada:2")).let { Offset(it.left + 200f, it.center.y) }
        dedo(PointerEventType.Press, q); ms += 40; dedo(PointerEventType.Release, q); cuadros()
        assertNull(m.menu); assertEquals("Kilómetro cero", motor.ahora.actual?.titulo, "$es: un toque la pone")
    }

    @Test fun desdeElMiniEnOtraSeccionYBRegresaAhi() = PruebaMusica.enCadaEstilo2(Seccion.Juegos) { es ->
        mantener(Boton.L3); elegir("mini:cola"); cuadros(10)
        irA("mini:cola:3"); boton(Boton.RB)
        assertTrue(m.menu!!.enMini)
        captura("MiniOpciones__$es")
        elegirIrAAlbum("$es mini")
        assertEquals(Seccion.Musica, aio.seccion); assertFalse(m.miniAbierto)
        enElAlbum("$es mini", "Marea alta")
        boton(Boton.B)
        assertEquals(Seccion.Juegos, aio.seccion, "$es: B regresa a Juegos")
        assertNull(m.arriba)
        // B cierra solo el menú; agregar a la cola no saca de donde se está
        mantener(Boton.L3); boton(Boton.RB); boton(Boton.B)
        assertNull(m.menu); assertTrue(m.miniAbierto)
        boton(Boton.RB); boton(Boton.A); assertEquals(Seccion.Juegos, aio.seccion); assertTrue(m.miniAbierto)
    }

    private fun PruebaMusica.Companion.enCadaEstilo2(s: Seccion, cuerpo: PruebaMusica.(EstiloMusica) -> Unit) = EstiloMusica.entries.forEach { es -> probar(es, seccion = s) { cuerpo(es) } }

    @Test fun capturas() = EstiloMusica.entries.forEach { es ->
        PruebaMusica.probar(es, portadas = Portadas::de) {
            m.irAColeccion(RefColeccion(TipoColeccion.Playlist, "importada", "Mi playlist importada")); cuadros()
            irA("c:importada:5"); boton(Boton.RB)
            val ops = opcionesMenu(m.menu!!.objetivo, false)
            repeat(ops.indexOf(OpcionMenuMusica.IrAlAlbum)) { boton(Boton.Abajo) }
            captura("MusicaIrAAlbum_lista__$es")
            boton(Boton.A); cuadros(12)
            captura("MusicaIrAAlbum_llegada__$es")
            boton(Boton.B); m.alternarCola(es); cuadros(10); derecho("cola:3")
            captura("MusicaIrAAlbum_cola__$es")
        }
    }
}
