package com.aio.juegos

import com.aio.juegos.motor.MediaType
import java.awt.Color
import java.awt.image.BufferedImage
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AgregarTest {
    private fun exe(p: java.nio.file.Path, bytes: Int = 10) { Files.createDirectories(p.parent); Files.write(p, ByteArray(bytes)) }

    @Test fun escanearUnaCarpeta() {
        val dir = Files.createTempDirectory("aio-agregar")
        exe(dir.resolve("emu.exe"))
        exe(dir.resolve("setup.exe"))
        exe(dir.resolve("RetroArch/retroarch.exe"), 5000)
        exe(dir.resolve("RetroArch/unins000.exe"))
        exe(dir.resolve("Vacia/leeme.txt"))
        val l = EscanerProgramas.escanear(dir)
        assertEquals(listOf("Emu", "RetroArch", "Setup"), l.map { it.nombre })
        assertEquals("retroarch.exe", l[1].archivo)
        assertEquals(true, l.last().noEsJuego)
        assertEquals(false, l.last().marcado)
        // los que ya están en la biblioteca no salen
        val ya = setOf(dir.resolve("emu.exe").toString().lowercase())
        assertEquals(listOf("RetroArch", "Setup"), EscanerProgramas.escanear(dir, ya).map { it.nombre })
    }

    @Test fun ejecutableElegidoAMano() {
        assertEquals("Hades II", EscanerProgramas.elegido(java.nio.file.Paths.get("D:/Juegos/Hades II/Hades2.exe")).nombre)
        assertEquals("Mi juego", EscanerProgramas.elegido(java.nio.file.Paths.get("D:/Cosas/mi_juego.exe")).nombre)
    }

    private fun cand(t: TipoImagen = TipoImagen.Portada, w: Int = 600, h: Int = 900, medio: MediaType = MediaType.IMAGE, url: String = "https://x/a.png") = ImagenCandidata("a", url, url, t, medio, w, h, "Steam")

    @Test fun loQueSeDiceDeCadaImagen() {
        assertEquals("600×900 · Se adapta bien", OpcionesImagen.detalle(cand()))
        assertEquals("GIF · Recortado a 2:3 automáticamente", OpcionesImagen.detalle(cand(w = 500, h = 500, medio = MediaType.ANIMATED, url = "https://x/c.gif")))
        assertEquals("920×430 · Recortado a 2:3 automáticamente", OpcionesImagen.detalle(cand(w = 920, h = 430)))
        assertEquals("640×360 · Se adapta bien", OpcionesImagen.detalle(cand(TipoImagen.Logo, 640, 360)), "el logo nunca se recorta")
    }

    /** Da [hay] imágenes de cada tipo con el nombre buscado adentro. */
    private class Tiendas(val hay: Int = 14) : ProveedorArte {
        val nombres = mutableListOf<String>()
        override fun tanda(juego: com.aio.juegos.motor.Game, tipo: TipoImagen, clave: String, pagina: Int): List<ImagenCandidata> {
            nombres += juego.title
            return if (pagina == 0 && juego.title != "Nada") List(hay) { ImagenCandidata("${juego.title}:$tipo$it", "/no/$it.png", "/no/$it.png", tipo, MediaType.IMAGE, 600, 900, "Steam") } else emptyList()
        }
        override fun sirve(c: ImagenCandidata) = true
    }
    private val aqui = kotlinx.coroutines.Dispatchers.Unconfined
    private fun edicion(p: ProveedorArte, enLinea: Boolean = true) = EdicionAgregar({ "" }, enLinea, p, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + aqui), aqui)

    @Test fun lasImagenesDeCadaJuegoSeBuscanSolasPorSuNombre() {
        val t = Tiendas(); val e = edicion(t)
        e.agregarEjecutable(java.nio.file.Paths.get("/juegos/Hades II/Hades2.exe")); e.verImagenes()
        assertEquals(listOf("Hades II"), t.nombres)
        assertEquals(10, e.arte().opciones.size)
        assertEquals("Hades II:Portada0", e.arte().opciones.single { it.enUso }.id, "si no eliges, la primera")
        e.elegirImagen("Hades II:Portada3"); assertEquals("Hades II:Portada3", e.arte().opciones.single { it.enUso }.id)
        e.otrasImagenes(); assertTrue(e.arte().opciones.any { it.id == "Hades II:Portada12" })
        e.ui.moverTipo(1); e.verImagenes(); assertTrue(e.arte().opciones.all { "Fondo" in it.id })
        // otro juego tiene las suyas; al volver al primero sigue lo elegido
        e.agregarEjecutable(java.nio.file.Paths.get("/juegos/Celeste/Celeste.exe")); e.ui.tipo = TipoImagen.Portada; e.verImagenes()
        assertEquals("Celeste:Portada0", e.arte().opciones.first().id)
        assertEquals(mapOf(TipoImagen.Portada to "Hades II:Portada3", TipoImagen.Fondo to "Hades II:Fondo0"), e.imagenesDe(e.programas[0].ruta).mapValues { it.value.id })
        // A en otro lo muestra; en el mismo, lo desmarca
        e.elegirPrograma(0); assertEquals(0, e.ui.actual); assertTrue(e.programas[0].marcado); e.elegirPrograma(0); assertEquals(listOf("Celeste"), e.marcados.map { it.nombre })
        e.cerrar()
    }

    @Test fun conOtroNombreSeBuscaOtraVezYLoTuyoSeQueda() {
        val t = Tiendas(); val e = edicion(t)
        e.agregarEjecutable(java.nio.file.Paths.get("/juegos/Hades/hades.exe")); e.verImagenes(); e.elegirImagen("Hades:Portada2")
        val img = Files.createTempFile("logo", ".png").also { javax.imageio.ImageIO.write(BufferedImage(300, 450, BufferedImage.TYPE_INT_RGB), "png", it.toFile()) }
        e.ui.tipo = TipoImagen.Logo; e.subir(img)
        assertEquals("Tu archivo", e.arte().opciones.first().fuente); assertTrue(e.arte().opciones.first().enUso)
        e.ui.tipo = TipoImagen.Portada
        for (n in listOf("C", "Ce", "Celeste")) e.cambiarNombre(n)
        Thread.sleep(EdicionAgregar.EsperaNombreMs + 400)
        assertEquals("Celeste", t.nombres.last()); assertTrue("Ce" !in t.nombres, "se espera a que termines de escribir")
        assertEquals("Celeste:Portada0", e.arte().opciones.single { it.enUso }.id, "la de Hades ya no se usa")
        assertEquals("Celeste", e.programas.single().nombre)
        assertTrue(e.imagenesDe(e.programas.single().ruta)[TipoImagen.Logo]!!.local)
        e.cambiarNombre("Nada"); Thread.sleep(EdicionAgregar.EsperaNombreMs + 400)
        assertTrue(e.arte().opciones.isEmpty()); assertTrue("No se encontraron portadas" in e.arte().mensaje!!)
        e.cambiarNombre(""); Thread.sleep(EdicionAgregar.EsperaNombreMs + 400); assertTrue("Escribe el nombre" in e.arte().mensaje!!)
        e.cerrar()
    }

    @Test fun sinInternetLoDiceYSePuedeUsarUnaTuya() {
        val e = edicion(Tiendas(), enLinea = false)
        e.agregarEjecutable(java.nio.file.Paths.get("/juegos/Hades/hades.exe")); e.verImagenes()
        assertEquals(SelectorArte.SinRed, e.arte().mensaje); assertTrue(e.imagenesDe(e.programas.single().ruta).isEmpty())
        e.cerrar()
    }

    @Test fun elExploradorSoloMuestraLoQueSirve() {
        val dir = Files.createTempDirectory("aio-explorar"); exe(dir.resolve("juego.exe"), 3_000_000); exe(dir.resolve("leeme.txt")); exe(dir.resolve("sub/x.exe")); exe(dir.resolve("foto.png"))
        assertEquals(listOf("sub", "juego.exe"), EstadoExplorador.leer(dir.toFile(), QueElegir.Ejecutable).map { it.nombre })
        assertEquals(listOf("sub"), EstadoExplorador.leer(dir.toFile(), QueElegir.Carpeta).map { it.nombre })
        assertEquals(listOf("sub", "foto.png"), EstadoExplorador.leer(dir.toFile(), QueElegir.Imagen).map { it.nombre })
        assertTrue(EstadoExplorador.leer(null, QueElegir.Ejecutable).isNotEmpty())
    }

    @Test fun recorteInteligente() {
        val img = Files.createTempFile("ancha", ".png")
        javax.imageio.ImageIO.write(BufferedImage(1800, 900, BufferedImage.TYPE_INT_RGB), "png", img.toFile())
        // 1800×900: se toma el centro en 2:3 (600×900), que ya es el tamaño de la portada
        val r = GuardarImagen.ajustar(img, TipoImagen.Portada)
        assertNotNull(r)
        assertEquals(600 to 900, EdicionAgregar.tamanoDe(r))
        // 2400×3600 se reduce a 600×900
        val enorme = Files.createTempFile("enorme", ".png")
        javax.imageio.ImageIO.write(BufferedImage(2400, 3600, BufferedImage.TYPE_INT_RGB), "png", enorme.toFile())
        assertEquals(600 to 900, EdicionAgregar.tamanoDe(GuardarImagen.ajustar(enorme, TipoImagen.Portada)!!))
        // el fondo se recorta a 1920:620
        val fondo = Files.createTempFile("fondo", ".png")
        javax.imageio.ImageIO.write(BufferedImage(1920, 1080, BufferedImage.TYPE_INT_RGB), "png", fondo.toFile())
        assertEquals(1920 to 620, EdicionAgregar.tamanoDe(GuardarImagen.ajustar(fondo, TipoImagen.Fondo)!!))
        // no se agranda: una chica queda de su tamaño (recortada a 2:3)
        val chica = Files.createTempFile("chica", ".png")
        javax.imageio.ImageIO.write(BufferedImage(200, 300, BufferedImage.TYPE_INT_RGB), "png", chica.toFile())
        assertEquals(200 to 300, EdicionAgregar.tamanoDe(GuardarImagen.ajustar(chica, TipoImagen.Portada)!!))
    }

    @Test fun gifAnimadoSeAchicaConSusTiempos() {
        val dir = Files.createTempDirectory("aio-gif")
        val cuadros = (0 until 3).map { k ->
            val i = BufferedImage(1200, 1800, BufferedImage.TYPE_INT_ARGB)
            i.createGraphics().apply { color = listOf(Color.RED, Color.GREEN, Color.BLUE)[k]; fillRect(0, 0, 1200, 1800); dispose() }
            ComprimirGif.Cuadro(i, 5 + k)
        }
        val grande = dir.resolve("grande.gif")
        ComprimirGif.escribir(cuadros, grande)
        val chica = dir.resolve("chica.gif")
        assertTrue(ComprimirGif.comprimir(grande, chica, 600, 900, recortar = true))
        val leidos = ComprimirGif.leer(chica)!!
        assertEquals(3, leidos.size)
        assertEquals(listOf(5, 6, 7), leidos.map { it.centesimas })
        assertEquals(600, leidos[0].imagen.width)
        assertEquals(900, leidos[0].imagen.height)
        // el color de cada cuadro se conserva
        assertEquals(Color.BLUE.rgb and 0xFFFFFF, leidos[2].imagen.getRGB(300, 450) and 0xFFFFFF)
        assertTrue(Files.size(chica) < Files.size(grande) || Files.size(grande) < 50_000)
    }
}
