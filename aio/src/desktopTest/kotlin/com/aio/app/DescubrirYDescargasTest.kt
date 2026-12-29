@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.aio.app

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.cine.EstadoCine
import com.aio.datos.MotorMusicaMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.juegos.CategoriaTienda
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.ListaDescargas
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.ProveedorTienda
import com.aio.juegos.ProveedorTiendaSteam
import com.aio.juegos.motor.DownloadJob
import com.aio.juegos.motor.DownloadRoute
import com.aio.juegos.motor.DownloadState
import com.aio.juegos.motor.JuegoTienda
import com.aio.juegos.motor.RequisitosJuego
import com.aio.musica.EstadoMusica
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import com.aio.ui.Miniaturas
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Descubrir y Descargas dentro de AIO, con el control y sin red: a dónde llega cada botón y qué se pide. */
class DescubrirYDescargasTest {
    private class P(val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val juegos: EstadoJuegos, val motores: MotoresJuegos) {
        var t = 0L
        fun cuadros(n: Int = 5) = repeat(n) { t += 16_666_667L; e.render(t).close() }
        fun boton(b: Boton) { d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control)); d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control)); cuadros(8) }
        fun atender() { val cola = java.awt.Toolkit.getDefaultToolkit().systemEventQueue; while (cola.peekEvent() != null) (cola.nextEvent as? java.awt.ActiveEvent)?.dispatch() }
        fun hasta(que: String, ms: Long = 10_000, si: () -> Boolean) {
            val limite = System.currentTimeMillis() + ms
            while (!si()) { check(System.currentTimeMillis() < limite) { "no llegó: $que" }; atender(); Thread.sleep(5); cuadros(1) }
            cuadros(8)
        }
        fun esperar(ms: Long) { val fin = System.currentTimeMillis() + ms; while (System.currentTimeMillis() < fin) { atender(); Thread.sleep(5); cuadros(1) } }
        fun captura(n: String) {
            repeat(12) { t += 100_000_000L; e.render(t).close() }; t += 16_666_667L
            File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }.resolve("$n.png").writeBytes(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        }
        fun irA(p: PestanaJuegos) { estado.irASeccion(Seccion.Juegos, juegos); juegos.pestana = p; cuadros(12) }
    }

    private class Falsa : ProveedorTienda {
        @Volatile var falla = false
        val pedidas = java.util.concurrent.CopyOnWriteArrayList<String>()
        private val nombres = listOf("Hades II", "Cult of the Lamb", "Pyre", "Transistor", "Bastion", "Children of Morta", "Dave the Diver", "Balatro", "Celeste", "Tunic")
        private fun j(i: Int, tags: List<Int>) = JuegoTienda(
            "${100 + i}", nombres.getOrElse(i) { "Juego $i" }, LocalDate.now().minusDays(i * 9L + 3), tags.ifEmpty { listOf(19, 1716) }, 96 - i % 20, 5_000, 23_200, 29_000, if (i % 7 == 6) 20 else 0,
            editores = listOf("Supergiant Games"), desarrollador = "Supergiant Games", descripcion = "Sinopsis breve del juego $i, tomada de la tienda.", portada = "http://prueba/p$i.jpg", fondo = "http://prueba/f$i.jpg", capsula = "http://prueba/c$i.jpg", conMando = true,
        )
        override fun populares(etiquetas: List<Int>, desde: Int, cuantos: Int): List<JuegoTienda> { pedidas += "$etiquetas+$desde"; if (falla) throw IOException("sin red"); return if (desde > 0) emptyList() else (0 until 36).map { j(it, etiquetas) } }
        override fun buscar(texto: String): List<JuegoTienda> { pedidas += "buscar:$texto"; return listOf(j(7, emptyList())) }
        override fun requisitos(appId: String): RequisitosJuego? { pedidas += "requisitos:$appId"; return RequisitosJuego(8192, 18 * 1024, System.currentTimeMillis()) }
    }

    private fun probar(tienda: ProveedorTienda = Falsa(), cuerpo: P.() -> Unit): Unit = enHiloUi {
        val antes = Miniaturas.descargador; val carpetaAntes = Miniaturas.carpeta
        // las imágenes de una prueba no pasan a otra
        Miniaturas.carpeta = Files.createTempDirectory("aio-e32-mini").toFile(); Miniaturas.vaciarMemoria()
        if (tienda is Falsa) Miniaturas.descargador = { _, _ -> throw IOException("sin red") }
        val motores = MotoresJuegos.crear(false, if (tienda is Falsa) SinSteam else com.aio.juegos.ProveedorReal, tienda).apply { fichaEnLinea = true }
        val estado = EstadoAio(persistir = false).apply { motoresDePrueba = motores }
        val juegos = EstadoJuegos(); val d = Despachador()
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(cine = null, abrirEnlace = { enlaces += it }, estado = estado, juegos = juegos, estadoCine = EstadoCine(), musica = MotorMusicaMuestra(), estadoMusica = EstadoMusica(), despachador = d)
        }
        try { P(e, d, estado, juegos, motores).run { cuadros(); hasta("la biblioteca") { motores.biblioteca.cargado }; cuerpo() } } finally { e.close(); Miniaturas.descargador = antes; Miniaturas.carpeta = carpetaAntes; Miniaturas.vaciarMemoria() }
    }
    private val enlaces = java.util.concurrent.CopyOnWriteArrayList<String>()

    private object SinSteam : com.aio.juegos.ProveedorCatalogo {
        override fun buscar(nombre: String) = null
        override fun detalles(appId: String) = null
        override fun etiquetas(appId: String) = Triple(emptyList<String>(), null, null)
        override fun tiendas() = emptyMap<String, String>()
        override fun ofertas(appId: String, tiendas: Map<String, String>) = com.aio.juegos.motor.PreciosJuego(emptyList())
        override fun tipoCambio(): Double? = null
        override fun ficha(appId: String, previa: com.aio.juegos.motor.FichaTienda) = previa.copy(desarrollador = "Supergiant Games", steamMs = System.currentTimeMillis(), descripcion = "De qué trata.", trailer = com.aio.juegos.motor.TrailerJuego("t", "https://x/t.m3u8", null))
    }

    @Test fun lasPestanasVanEnSuOrdenYNoSePideNadaHastaEntrar() {
        val f = Falsa()
        probar(f) {
            estado.irASeccion(Seccion.Juegos, juegos); cuadros(20)
            assertEquals(listOf("Biblioteca", "Descubrir", "Descargas", "Estadísticas"), PestanaJuegos.visibles(false).map { it.titulo })
            assertTrue(f.pedidas.isEmpty(), "en la Biblioteca no se le pregunta nada a la tienda")
            boton(Boton.RB); assertEquals(PestanaJuegos.Descubrir, juegos.pestana)
            hasta("los juegos") { motores.tienda.listas[CategoriaTienda.Estrenos] != null }
            boton(Boton.RB); assertEquals(PestanaJuegos.Descargas, juegos.pestana); boton(Boton.RB); assertEquals(PestanaJuegos.Estadisticas, juegos.pestana)
            boton(Boton.LB); boton(Boton.LB); assertEquals(PestanaJuegos.Descubrir, juegos.pestana)
            assertEquals(1, f.pedidas.count { it == "[]+0" }, "al volver, no se pide otra vez")
        }
    }

    @Test fun descubrirSeRecorreAbreYRegresaAlMismoLugar() {
        val f = Falsa()
        probar(f) {
            irA(PestanaJuegos.Descubrir); hasta("los juegos") { motores.tienda.listas[CategoriaTienda.Estrenos] != null }
            hasta("los requisitos del destacado") { "requisitos:100" in f.pedidas }
            captura("E32_Descubrir")
            // → pasa al siguiente destacado; A lo abre
            boton(Boton.Derecha); assertEquals(1, juegos.descubrir.destacado)
            boton(Boton.A); assertEquals("Cult of the Lamb", juegos.tienda?.nombre)
            hasta("la página") { motores.descubrir.fichas.isNotEmpty() }
            captura("E32_FichaTienda")
            val antes = f.pedidas.size
            boton(Boton.X); boton(Boton.LB); boton(Boton.RB); assertNotNull(juegos.tienda, "esos botones no hacen nada en la página de la tienda"); assertEquals(PestanaJuegos.Descubrir, juegos.pestana)
            boton(Boton.A); assertEquals("https://store.steampowered.com/app/101/", enlaces.single())
            boton(Boton.B); assertNull(juegos.tienda); assertEquals(1, juegos.descubrir.destacado); assertEquals(PestanaJuegos.Descubrir, juegos.pestana); assertFalse(estado.menuPrincipal)
            assertTrue(f.pedidas.size - antes <= 1)
            // ↓ a la fila, A abre esa portada y B regresa a ella
            boton(Boton.Abajo); boton(Boton.Abajo); boton(Boton.Derecha); boton(Boton.A)
            val abierto = assertNotNull(juegos.tienda); boton(Boton.B); boton(Boton.A); assertEquals(abierto, juegos.tienda, "el enfoque sigue en la misma portada"); boton(Boton.B)
            // X lleva a las categorías
            boton(Boton.X); boton(Boton.Abajo); boton(Boton.A); assertEquals(CategoriaTienda.Indie, juegos.descubrir.categoria)
            hasta("los indies") { motores.tienda.listas[CategoriaTienda.Indie] != null }; captura("E32_DescubrirIndie")
            // B en la raíz abre el menú, como en el resto
            boton(Boton.B); assertTrue(estado.menuPrincipal)
        }
    }

    @Test fun verTodoYBuscar() {
        val f = Falsa()
        probar(f) {
            irA(PestanaJuegos.Descubrir); hasta("los juegos") { motores.tienda.listas[CategoriaTienda.Estrenos] != null }
            juegos.descubrir.verTodo = "principal"; cuadros(12); captura("E32_DescubrirVerTodo")
            boton(Boton.B); assertNull(juegos.descubrir.verTodo); assertFalse(estado.menuPrincipal)
            juegos.descubrir.busqueda = "balatro"; hasta("lo hallado") { juegos.descubrir.hallados != null }
            assertEquals(1, f.pedidas.count { it == "buscar:balatro" }); captura("E32_DescubrirBuscar")
            boton(Boton.B); assertEquals("", juegos.descubrir.busqueda); assertFalse(estado.menuPrincipal)
        }
    }

    @Test fun elQueYaTienesAbreSuPaginaDeSiempre() = probar {
        motores.biblioteca.agregar("Hades II", Path.of("/tmp/Hades2.exe"), esJuego = true)
        irA(PestanaJuegos.Descubrir); hasta("los juegos") { motores.tienda.listas[CategoriaTienda.Estrenos] != null }
        boton(Boton.A)
        assertNull(juegos.tienda); assertEquals("Hades II", motores.biblioteca.juego(juegos.ficha)?.title)
        boton(Boton.B); assertNull(juegos.ficha); assertEquals(PestanaJuegos.Descubrir, juegos.pestana)
        // y con el menú se sale de la página de la tienda sin que se quede encima
        boton(Boton.Derecha); boton(Boton.A); assertNotNull(juegos.tienda)
        estado.irASeccion(Seccion.Musica, juegos); cuadros(); assertNull(juegos.tienda)
    }

    @Test fun sinInternetLoDiceYSePuedeReintentar() {
        val f = Falsa().apply { falla = true }
        probar(f) {
            irA(PestanaJuegos.Descubrir); hasta("el aviso") { motores.tienda.problema != null }
            captura("E32_DescubrirSinConexion")
            f.falla = false; juegos.descubrir.intento++; hasta("los juegos") { motores.tienda.listas[CategoriaTienda.Estrenos] != null }
            assertNull(motores.tienda.problema)
        }
    }

    @Test fun soloSePidenLasPortadasQueSeVen() {
        val vistas = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        probar(Falsa()) {
            Miniaturas.vaciarMemoria(); Miniaturas.descargador = { u, _ -> vistas += u; punto }
            irA(PestanaJuegos.Descubrir); hasta("los juegos") { motores.tienda.listas[CategoriaTienda.Estrenos] != null }; esperar(1200)
            val portadas = vistas.count { "/p" in it }
            println("[E32] portadas pedidas: $portadas"); assertTrue(portadas in 7..20, "se pidieron $portadas portadas de las 60 y tantas que hay en las filas")
        }
    }

    private val punto = java.io.ByteArrayOutputStream().also { javax.imageio.ImageIO.write(java.awt.image.BufferedImage(6, 9, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", it) }.toByteArray()

    private fun P.descargas(): File {
        val d = Files.createTempDirectory("aio-e32-bajadas").toFile().canonicalFile
        motores.descargas.ajustes.folder = d.path
        fun crear(f: File, gb: Double) { f.parentFile.mkdirs(); RandomAccessFile(f, "rw").use { it.setLength((gb * 1_073_741_824).toLong()) } }
        fun t(n: String, archivo: String, gb: Double, uri: String = "https://x.com/$archivo", dias: Long = 1): DownloadJob {
            crear(File(d, "$n/$archivo"), gb)
            return DownloadJob("dl-$n", n, null, null, uri, DownloadRoute.DIRECT, null, File(d, n).path, DownloadState.DONE, files = listOf(archivo), installer = File(d, "$n/$archivo").path.takeIf { archivo.endsWith(".exe") }, finishedMs = System.currentTimeMillis() - dias * 86_400_000L)
        }
        motores.descargas.trabajos = listOf(
            t("Hades II", "h.zip", 12.4), t("Dead Cells", "dc.iso", 2.1, "magnet:?xt=urn:btih:a", 3), t("Hollow Knight", "setup.exe", 9.0, dias = 5), t("Cult of the Lamb", "c.zip", 4.3, dias = 9), t("Pyre", "p.iso", 6.2, "magnet:?xt=urn:btih:b", 20), t("Transistor", "t.zip", 3.1, dias = 40),
        )
        crear(File(d, "Transistor/juego/Transistor.exe"), 5.5)
        motores.biblioteca.agregar("Transistor", File(d, "Transistor/juego/Transistor.exe").toPath(), esJuego = true)
        return d
    }

    @Test fun descargasMideYBorraConConfirmacion() = probar {
        val d = descargas()
        irA(PestanaJuegos.Descargas); hasta("la medida") { juegos.descargas.resumen?.elementos?.size == 7 }; cuadros(20)
        captura("E32_Descargas")
        val zip = File(d, "Hades II/h.zip")
        // el enfoque empieza en el más pesado: X pregunta, y B o Cancelar no borran nada
        boton(Boton.X); assertEquals("Hades II", juegos.descargas.porBorrar?.juego); captura("E32_DescargasPregunta")
        boton(Boton.B); assertNull(juegos.descargas.porBorrar); assertTrue(zip.exists()); assertFalse(estado.menuPrincipal)
        boton(Boton.X); boton(Boton.A); assertNull(juegos.descargas.porBorrar, "A sobre Cancelar"); assertTrue(zip.exists())
        boton(Boton.X); boton(Boton.Derecha); boton(Boton.A); hasta("que se borre") { !zip.exists() && juegos.descargas.porBorrar == null }
        assertTrue(juegos.aviso!!.startsWith("Listo: se liberaron 12.4 GB"), juegos.aviso); assertEquals(6, juegos.descargas.resumen!!.masPesados.size)
        assertFalse(juegos.descargas.resumen!!.historial.first { it.juego == "Hades II" }.enDisco, "queda en el historial")
        // la carpeta instalada: «Borrar» no hace nada sin el «Entiendo»
        val exe = File(d, "Transistor/juego/Transistor.exe")
        juegos.descargas.preguntar(juegos.descargas.resumen!!.elementos.first { it.tipo == com.aio.juegos.TipoDescarga.Carpeta }); cuadros(12); captura("E32_DescargasPreguntaCarpeta")
        boton(Boton.Derecha); boton(Boton.A); esperar(200); assertTrue(exe.exists()); assertNotNull(juegos.descargas.porBorrar)
        juegos.descargas.entendido = true; cuadros(); boton(Boton.A); hasta("que se borre") { !exe.exists() && juegos.descargas.porBorrar == null }
        assertTrue(File(d, "Transistor/t.zip").exists(), "su .zip es otro renglón")
        juegos.descargas.lista = ListaDescargas.Historial; cuadros(12); captura("E32_DescargasHistorial")
        juegos.descargas.busqueda = "pyre"; cuadros(); assertEquals(1, juegos.descargas.visibles().size); boton(Boton.B); assertEquals("", juegos.descargas.busqueda)
        d.deleteRecursively()
    }

    /** Con «-Paio.red=true»: la tienda y sus imágenes de verdad, para compararla con el diseño. */
    @Test fun capturasConLaTiendaDeVerdad() {
        if (System.getProperty("aio.red") != "true") return
        probar(ProveedorTiendaSteam) {
            for (c in listOf(CategoriaTienda.Estrenos, CategoriaTienda.Ligeros, CategoriaTienda.TripleA)) {
                irA(PestanaJuegos.Descubrir); juegos.descubrir.elegir(c); hasta("$c", 40_000) { motores.tienda.listas[c] != null }; esperar(9_000); captura("E32_Red_$c")
            }
            boton(Boton.A); esperar(6_000); captura("E32_Red_Ficha")
        }
    }
}
