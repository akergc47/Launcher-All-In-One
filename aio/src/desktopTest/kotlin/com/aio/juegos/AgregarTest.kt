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

    private fun cand(id: String, t: TipoImagen = TipoImagen.Portada, w: Int = 600, h: Int = 900, medio: MediaType = MediaType.IMAGE, prov: String = "SteamGridDB", url: String = "https://x/$id.png") =
        ImagenCandidata(id, url, url, t, medio, w, h, prov)

    @Test fun opcionesConSusInsigniasYDetalles() {
        val l = listOf(
            cand("a", prov = "Steam"),
            cand("b"),
            cand("c", w = 500, h = 500, medio = MediaType.ANIMATED, url = "https://x/c.gif"),
            cand("d", w = 1200, h = 1800),
            cand("e", w = 920, h = 430),
        )
        val o = OpcionesImagen.opciones(l, animadas = true)
        assertEquals(listOf("Auto", "SGDB", "GIF", "HD", "SGDB"), o.map { it.insignia })
        assertEquals("600×900 · Se adapta bien", o[0].detalle)
        assertEquals("GIF · Recortado a 2:3 automáticamente", o[2].detalle)
        assertEquals("1200×1800 · Se adapta bien", o[3].detalle)
        assertEquals("920×430 · Recortado a 2:3 automáticamente", o[4].detalle)
        // sin animadas, la GIF no sale
        assertEquals(listOf("a", "b", "d", "e"), OpcionesImagen.opciones(l, animadas = false).map { it.id })
        // el logo nunca se recorta
        assertEquals("640×360 · Se adapta bien", OpcionesImagen.detalle(cand("l", TipoImagen.Logo, 640, 360)))
    }

    @Test fun colaDeImagenesSinInternet() {
        val e = EdicionAgregar({ "" }, enLinea = false)
        val dir = Files.createTempDirectory("aio-agregar2")
        exe(dir.resolve("A/a.exe")); exe(dir.resolve("B/b.exe"))
        e.programas = EscanerProgramas.escanear(dir)
        e.buscarPortadas()
        assertEquals(2, e.cola?.size)
        assertEquals("A · 1 de 2 en cola", e.datos("0 MB de 200 MB").enCola)
        assertEquals(EstadoPrograma.Pendiente, e.programas[0].estado)
        // una imagen tuya queda elegida y se guarda con «Guardar y siguiente»
        val img = Files.createTempFile("portada", ".png")
        javax.imageio.ImageIO.write(BufferedImage(300, 450, BufferedImage.TYPE_INT_RGB), "png", img.toFile())
        e.subir(img)
        assertEquals("Tuya", e.opcionesActuales().single().insignia)
        assertEquals("300×450 · Se adapta bien", e.opcionesActuales().single().detalle)
        e.guardarYSiguiente()
        assertNotNull(e.elegidas[e.programas[0].ruta]?.get(TipoImagen.Portada))
        assertEquals(EstadoPrograma.Lista, e.programas[0].estado)
        assertEquals("B · 2 de 2 en cola", e.datos("").enCola)
        e.omitir()
        assertTrue(e.terminado)
        assertEquals(false, e.datos("").siguiente)
        assertEquals(null, e.elegidas[e.programas[1].ruta])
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
