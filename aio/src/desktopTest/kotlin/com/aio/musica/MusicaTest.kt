@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.musica

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.datos.MotorMusicaMuestra
import com.aio.datos.MuestraMusica
import com.aio.musica.motor.AlmacenMusica
import com.aio.musica.motor.ArchivosMusica
import com.aio.musica.motor.ClienteLrclib
import com.aio.musica.motor.DatosMusica
import com.aio.musica.motor.ImportarPlaylist
import com.aio.musica.motor.MotorMusicaReal
import com.aio.musica.motor.OyenteReproductor
import com.aio.musica.motor.PistaExterna
import com.aio.musica.motor.PlaylistGuardada
import com.aio.musica.motor.Reproductor
import com.aio.prueba.enHiloUi
import com.aio.reproduccion.ControlCine
import com.aio.reproduccion.ControlMusica
import com.aio.reproduccion.ControlMusicaFondo
import com.aio.reproduccion.MotivoPausaFondo
import com.aio.reproduccion.ReglasReproduccion
import com.aio.shell.Seccion
import org.jetbrains.skia.EncodedImageFormat
import org.json.JSONArray
import java.io.File
import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Música: cola, letras, biblioteca guardada, importar, archivos, el motor sin red, las reglas y la sección con teclado. */
class MusicaTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }
    private fun c(n: Int, dur: Int = 200) = CancionMusica("yt:v$n", "Canción $n", listOf(ArtistaRef("Artista")), duracionSeg = dur)

    // ───────────── Cola ─────────────

    @Test fun laColaEmpiezaDondeSePideYRevuelveSinPerderLaActual() {
        val q = ColaMusica(Random(1))
        val lista = (1..8).map { c(it) }
        q.poner(lista, 3, enAleatorio = true)
        assertEquals("yt:v4", q.actual?.id, "con aleatorio, la elegida suena primero")
        assertEquals(8, q.cola.size)
        assertEquals(lista.map { it.id }.toSet(), q.cola.map { it.id }.toSet())
        q.siguiente()
        val segunda = q.actual?.id
        q.alternarAleatorio()
        assertEquals(segunda, q.actual?.id, "al quitar el aleatorio sigue la misma")
        assertEquals(lista.map { it.id }, q.cola.map { it.id }, "y lo demás vuelve a su orden")
    }

    @Test fun laColaRepiteUnaTodoONadaYAnteriorDaLaVuelta() {
        val q = ColaMusica(Random(2))
        q.poner((1..3).map { c(it) }, 2, enAleatorio = false)
        assertNull(q.siguiente(), "sin repetir, después de la última se acaba")
        q.poner((1..3).map { c(it) }, 2, enAleatorio = false)
        q.repetir = Repetir.Una
        assertEquals("yt:v3", q.siguiente(automatico = true)?.id, "repetir una: al terminar sola se repite")
        assertEquals("yt:v1", q.siguiente(automatico = false)?.id, "pero «Siguiente» avanza (y da la vuelta)")
        q.irA(2)
        q.repetir = Repetir.Todo
        assertEquals("yt:v1", q.siguiente()?.id, "repetir todo: vuelve a empezar")
        assertEquals("yt:v3", q.anterior()?.id, "y de la primera, «Anterior» va a la última")
    }

    @Test fun laColaAgregaQuitaYMueveSinCambiarLaQueSuena() {
        val q = ColaMusica()
        q.poner((1..4).map { c(it) }, 1, enAleatorio = false)
        q.agregar(listOf(c(9)), despues = true)
        assertEquals("yt:v9", q.cola[2].id, "«Reproducir después» va justo detrás")
        q.agregar(listOf(c(10)), despues = false)
        assertEquals("yt:v10", q.cola.last().id)
        q.mover(0, 4)
        assertEquals("yt:v2", q.actual?.id)
        q.quitar(1)
        assertEquals("yt:v2", q.actual?.id, "quitar otra no cambia la que suena")
        q.limpiarSiguientes()
        assertEquals("yt:v2", q.cola.last().id)
    }

    // ───────────── Letras ─────────────

    @Test fun leeLrcConVariasMarcasDesfaseYPalabras() {
        val l = leerLetra(
            """
            [ti:Prueba]
            [offset:+500]
            [00:10.00][00:40.00]Coro que se repite
            [00:20.50]<00:20.50> Si <00:21.00> mañana <00:22.00> no
            [00:05.00]Primera
            """.trimIndent(),
        )
        assertTrue(l.sincronizada)
        assertTrue(l.porPalabra)
        assertEquals(listOf("Primera", "Coro que se repite", "Si mañana no", "Coro que se repite"), l.lineas.map { it.texto })
        assertEquals(4_500L, l.lineas[0].inicioMs, "[offset:+500] adelanta la letra medio segundo")
        assertEquals(3, l.lineas[2].palabras.size)
        assertEquals(1, lineaEn(l.lineas, 12_000))
        assertEquals(-1, lineaEn(l.lineas, 1_000))
        assertEquals(0, lineaEn(l.lineas, 12_000, desfaseMs = 7_000), "con desfase la letra va después")
        val otra = leerLetra(escribirLrc(l.lineas))
        assertEquals(l.lineas.map { it.texto to it.inicioMs }, otra.lineas.map { it.texto to it.inicioMs }, "lo que se guarda se lee igual")
        assertFalse(leerLetra("Hola\nmundo").sincronizada)
    }

    @Test fun hallaUnPedazoDeLaLetraSinImportarAcentos() {
        val l = leerLetra(MuestraMusica.letraLucesDeNeon).lineas
        assertEquals("…la ciudad con las luces apagadas y el radio repetía…", fragmentoCon(l, "luces apagadas"))
        assertNotNull(fragmentoCon(l, "RADIO REPETIA"))
        assertNull(fragmentoCon(l, "no está en la letra"))
    }

    @Test fun eligeLaLetraDeLrclibQueMejorSeParece() {
        val lista = JSONArray(
            """[
              {"trackName":"Luces de neon","artistName":"Los Satelites","duration":250,"syncedLyrics":"[00:01.00]mal","instrumental":false},
              {"trackName":"Luces de neón","artistName":"Los Satélites","duration":188,"syncedLyrics":"[00:01.00]bien","instrumental":false},
              {"trackName":"Luces de neón","artistName":"Los Satélites","duration":188,"plainLyrics":"","instrumental":true}
            ]""",
        )
        val m = ClienteLrclib.mejor(lista, "Luces de neón", "Los Satélites", 188)
        assertEquals("[00:01.00]bien", m?.optString("syncedLyrics"))
        assertEquals("Luces de neón", ClienteLrclib.limpiarTitulo("Luces de neón (Remastered 2011)"))
    }

    // ───────────── Guardar, importar y archivos ─────────────

    @Test fun laBibliotecaSeGuardaYSeLeeIgual() {
        val dir = Files.createTempDirectory("aio-musica").toFile()
        val a = AlmacenMusica(dir)
        val d = DatosMusica(
            meGusta = listOf("yt:v1"),
            playlists = listOf(PlaylistGuardada("p1", "Para manejar", listOf("yt:v1", "pc:C:/x.mp3"), 5, "https://x", "Deezer")),
            busquedas = listOf("luces apagadas"),
            ajustes = AjustesMusica(calidad = CalidadMusica.Maxima, estiloLetras = EstiloLetras.Karaoke, carpetasPc = listOf("D:/Música")),
            ultimaCola = listOf("yt:v1"), ultimoIndice = 0,
        )
        a.guardar(d)
        assertEquals(d, a.cargar())
        // un archivo dañado no rompe nada
        File(dir, "biblioteca.json").writeText("{no es json")
        assertEquals(DatosMusica(), a.cargar())
        dir.deleteRecursively()
    }

    @Test fun leePlaylistsM3uYCsvYEmpareja() {
        val m3u = ImportarPlaylist.leerM3u("#EXTM3U\n#EXTINF:188,Los Satélites - Luces de neón\nnoexiste/luces.mp3\nsin info.mp3\n", null)
        assertEquals(listOf("Luces de neón", "sin info"), m3u.map { it.titulo })
        assertEquals("Los Satélites", m3u[0].artista)
        assertEquals(188, m3u[0].duracionSeg)
        val csv = ImportarPlaylist.leerCsv("\"Track Name\",\"Artist Name(s)\",\"Duration (ms)\"\n\"Ruta 57\",\"Los Satélites;Mar Azul\",\"265000\"\n")
        assertEquals(PistaExterna("Ruta 57", "Los Satélites, Mar Azul", 265), csv.single())
        assertEquals(188, ImportarPlaylist.duracionIso("PT3M8S"))
        val buena = CancionMusica("yt:b", "Luces de neón", listOf(ArtistaRef("Los Satélites")), duracionSeg = 189)
        val mala = CancionMusica("yt:m", "Luces", listOf(ArtistaRef("Otro")), duracionSeg = 300)
        val (hallada, segura) = ImportarPlaylist.emparejar(m3u[0]) { listOf(mala, buena) }
        assertEquals("yt:b", hallada?.id)
        assertTrue(segura)
        val (_, dudosa) = ImportarPlaylist.emparejar(PistaExterna("Otra cosa", "Nadie", 100)) { listOf(mala) }
        assertFalse(dudosa, "si no se parece, queda por revisar")
    }

    @Test fun losNombresDeArchivoSonValidosEnWindows() {
        assertEquals("AC_DC_ Live_", ArchivosMusica.nombreSeguro("AC/DC: Live?"))
        assertEquals("_CON", ArchivosMusica.nombreSeguro("CON"))
        val dir = Files.createTempDirectory("aio-musica").toFile()
        val f = ArchivosMusica.destino(dir, MuestraMusica.lucesDeNeon, "webm")
        assertEquals(File(File(File(dir, "Los Satélites"), "Ruta 57"), "Luces de neón.webm"), f)
        f.parentFile.mkdirs(); f.writeText("x")
        assertEquals("Luces de neón (2).webm", ArchivosMusica.destino(dir, MuestraMusica.lucesDeNeon, "webm").name)
        assertEquals("Luces de neón.lrc", ArchivosMusica.letraJunto(f).name)
        dir.deleteRecursively()
    }

    // ───────────── Motor real sin red ─────────────

    /** Un reproductor de mentira: anota lo que se le pide. */
    private class ReproductorFalso : Reproductor {
        override val disponible = true
        override var oyente: OyenteReproductor? = null
        val abiertos = mutableListOf<String>()
        var pausado = false
        override fun abrir(url: String, cabeceras: Map<String, String>, inicioMs: Long, pausado: Boolean) { abiertos += url; this.pausado = pausado }
        override fun pausar(pausa: Boolean) { pausado = pausa }
        override fun irA(ms: Long) = Unit
        override fun volumen(v: Int) = Unit
        override fun silencio(s: Boolean) = Unit
        override fun detener() = Unit
        override fun normalizar(si: Boolean) = Unit
        override fun salida(id: String) = Unit
        override fun salidas() = listOf("auto" to "La de Windows")
        override fun cerrar() = Unit
    }

    private fun esperar(cond: () -> Boolean) {
        val fin = System.currentTimeMillis() + 8000
        while (!cond() && System.currentTimeMillis() < fin) Thread.sleep(30)
        assertTrue(cond(), "no pasó a tiempo")
    }

    @Test fun elMotorRealTocaLoDeTuPcGuardaYNuncaBorraTusArchivos() {
        val datos = Files.createTempDirectory("aio-musica-datos").toFile()
        val mia = Files.createTempDirectory("aio-musica-pc").toFile()
        File(mia, "Nova Ríos - Madrugada.mp3").writeBytes(ByteArray(64))
        File(mia, "Nova Ríos - Madrugada.lrc").writeText("[00:01.00]con las luces apagadas te escuché llegar\n")
        File(mia, "Mar Azul - Faro.flac").writeBytes(ByteArray(64))
        val rep = ReproductorFalso()
        val m = MotorMusicaReal(rep, datos, enLinea = false)
        val eventos = mutableListOf<String>()
        m.conectar(ServiciosMusica(alEmpezarMusica = { eventos += "suena" }, alPausarMusica = { eventos += "pausa" }))
        m.agregarCarpetaPc(mia.absolutePath)
        esperar { m.ajustes.carpetasPc.isNotEmpty() && File(datos, "mipc.json").isFile }
        // lo de tu PC se lee del nombre (las etiquetas falsas no se pueden leer) y su .lrc va de letra
        val conocidas = AlmacenMusica.leer(org.json.JSONObject().put("x", 1)) // (no hay datos aún)
        assertTrue(conocidas.canciones.isEmpty())
        val pc = com.aio.musica.motor.EnMiPc(datos).cargarIndice()
        assertEquals(setOf("Madrugada", "Faro"), pc.map { it.cancion.titulo }.toSet())
        assertTrue(pc.first { it.cancion.titulo == "Madrugada" }.cancion.letraGuardada)
        val canciones = pc.map { it.cancion }.sortedBy { it.titulo }
        m.reproducir(canciones, 0)
        esperar { rep.abiertos.isNotEmpty() }
        assertTrue(rep.abiertos.single().endsWith("Faro.flac"))
        assertEquals(listOf("suena"), eventos)
        m.pausar()
        assertEquals(EstadoSonido.EnPausa, m.ahora.estado)
        assertEquals(listOf("suena", "pausa"), eventos)
        m.reanudar()
        rep.oyente?.alTerminar()
        esperar { rep.abiertos.size == 2 }
        assertTrue(rep.abiertos[1].endsWith("Madrugada.mp3"), "al terminar sola, sigue la siguiente de la cola")
        rep.oyente?.alTerminar()
        esperar { m.ahora.estado == EstadoSonido.Detenido }
        assertEquals(listOf("suena", "pausa", "suena", "pausa"), eventos, "al acabarse la cola se avisa que ya no suena")
        // Me gusta y una playlist quedan guardados para la próxima vez
        m.alternarMeGusta(canciones[0])
        val id = m.crearPlaylist("Para manejar", canciones)
        m.guardarYa()
        val otra = MotorMusicaReal(ReproductorFalso(), datos, enLinea = false)
        assertTrue(otra.esMeGusta(canciones[0].id))
        assertEquals(listOf(id), otra.misPlaylists().map { it.ref.id })
        // liberar todo no toca «En mi PC»
        otra.liberar(TipoLiberar.Todo)
        Thread.sleep(300)
        assertTrue(File(mia, "Nova Ríos - Madrugada.mp3").isFile && File(mia, "Nova Ríos - Madrugada.lrc").isFile)
        m.cerrar(); otra.cerrar()
        datos.deleteRecursively(); mia.deleteRecursively()
    }

    // ───────────── Reglas ─────────────

    @Test fun laMusicaPausaACineEnImagenEnImagenYLaMusicaDeFondo() {
        val fondo = mutableListOf<String>()
        var pausaConMusica = true
        val r = ReglasReproduccion { m -> if (m == MotivoPausaFondo.Musica) pausaConMusica else true }
        var cineSonando = true
        var pip = true
        r.cine = object : ControlCine {
            override val reproduciendo = true
            override fun cerrarReproduccion() = Unit
            override val enImagenEnImagen get() = pip
            override fun pausar(): Boolean { val era = cineSonando; cineSonando = false; return era }
            override fun reanudar() { cineSonando = true }
        }
        r.musicaFondo = object : ControlMusicaFondo {
            override fun pausar() { fondo += "pausa" }
            override fun reanudar() { fondo += "sigue" }
        }
        r.alEmpezarMusica()
        assertFalse(cineSonando, "con Cine en imagen en imagen, tu música lo pausa")
        assertTrue(r.cinePausadoPorMusica)
        r.alPausarMusica()
        assertTrue(cineSonando, "al pausar la música, Cine sigue solo")
        assertFalse(r.cinePausadoPorMusica)
        assertEquals(listOf("pausa", "sigue"), fondo, "la música de fondo de los juegos se pausa mientras suena tu música")
        // sin imagen en imagen, Cine no se toca
        pip = false
        r.alEmpezarMusica()
        assertTrue(cineSonando)
        // si Cine ya estaba en pausa, no se reanuda al pausar la música
        r.alPausarMusica()
        pip = true
        cineSonando = false
        r.alEmpezarMusica()
        r.alPausarMusica()
        assertFalse(cineSonando)
        // «Se pausa sola cuando: Escuchas música» apagado: la música de fondo sigue
        fondo.clear()
        pausaConMusica = false
        r.alEmpezarMusica()
        assertTrue(fondo.isEmpty())
        // al empezar Cine se pausa tu música guardando el lugar
        var musicaPausada = false
        r.musica = object : ControlMusica {
            override val sonando = true
            override fun pausarGuardando() { musicaPausada = true }
        }
        r.alEmpezarCine()
        assertTrue(musicaPausada)
    }

    // ───────────── Sección con teclado ─────────────

    private fun tecla(escena: ImageComposeScene, tecla: Key) {
        escena.sendKeyEvent(KeyEvent(tecla, KeyEventType.KeyDown))
        escena.sendKeyEvent(KeyEvent(tecla, KeyEventType.KeyUp))
        escena.render(0)
    }

    private fun captura(e: ImageComposeScene, nombre: String) {
        val img = e.render(0)
        File(salida, "App_Musica_$nombre.png").writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    @Test fun seUsaMusicaConElTeclado() = enHiloUi {
        val estado = EstadoAio(persistir = false).apply { seccion = Seccion.Musica }
        val em = EstadoMusica()
        val motor = MotorMusicaMuestra()
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(cine = null, abrirEnlace = {}, estado = estado, musica = motor, estadoMusica = em)
        }
        try {
            e.render(0)
            captura(e, "Inicio")
            // RT / LT: canción siguiente y anterior
            tecla(e, Key.PageDown)
            assertEquals("Ruta 57", motor.ahora.actual?.titulo)
            tecla(e, Key.PageUp)
            // Y (F): letras; otra vez, de vuelta
            tecla(e, Key.F)
            assertEquals(PestanaMusica.Letras, em.pestana)
            captura(e, "Letras")
            tecla(e, Key.Escape)
            assertEquals(PestanaMusica.Inicio, em.pestana)
            // la cruceta llega a una tarjeta y A la abre
            // (el primer enfoque cae en «+» de Tu biblioteca: su menú se cierra con Esc y se sigue bajando por la columna)
            repeat(30) { if (em.menuCrear) tecla(e, Key.Escape) else if (em.arriba == null) { tecla(e, Key.DirectionDown); if (em.arriba == null && em.pestana == PestanaMusica.Inicio && !em.menuCrear) tecla(e, Key.Enter) } }
            assertNotNull(em.arriba, "A en una tarjeta del Inicio abre su lista")
            e.render(0)
            // en la lista: abajo hasta una canción, Menú (F10) abre sus opciones y Esc las cierra
            assertEquals(com.aio.app.Encima.Nada, estado.encima)
            tecla(e, Key.DirectionRight)
            repeat(5) { tecla(e, Key.DirectionDown) }
            captura(e, "Lista")
            tecla(e, Key.F10)
            assertEquals(com.aio.app.Encima.Nada, estado.encima, "Menú sobre una canción no abre Configuración")
            assertNotNull(em.menu, "Menú sobre una canción abre sus opciones")
            captura(e, "Menu")
            tecla(e, Key.Escape)
            assertNull(em.menu)
            tecla(e, Key.Escape)
            assertNull(em.arriba)
            tecla(e, Key.Escape)
            assertEquals(Seccion.Inicio, estado.seccion, "B sin nada abierto regresa al Inicio de AIO")
            // en otra sección se ve el mini reproductor
            estado.seccion = Seccion.Juegos
            e.render(0)
            captura(e, "Mini")
        } finally { e.close() }
    }
}
