@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.juegos

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import com.aio.prueba.enHiloUi
import com.aio.ui.ConEstiloBase
import com.aio.ui.Miniaturas
import java.io.File
import java.nio.file.Files
import java.util.Collections
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Mide cuántas portadas de Descubrir se bajan al abrirlo y al bajar por el catálogo (con un descargador de mentira que
 * cuenta cada petición), que la miniatura queda en disco y en memoria, y que una portada que sale de pantalla cancela
 * su descarga. El resultado queda en build/aio-medidas/portadas-descubrir.txt.
 */
class DescubrirCargaTest {
    private lateinit var carpeta: File
    private val pedidas = Collections.synchronizedList(mutableListOf<String>())
    private val lentas = java.util.concurrent.atomic.AtomicBoolean(false)

    /** Una portada de 600×900 (como las de Steam, antes de la miniatura). */
    private val portadaGrande: ByteArray by lazy {
        val s = org.jetbrains.skia.Surface.makeRasterN32Premul(600, 900)
        s.canvas.clear(0xFF3366AA.toInt())
        s.makeImageSnapshot().encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG, 90)!!.bytes
    }

    @BeforeTest fun preparar() {
        carpeta = Files.createTempDirectory("aio-miniaturas").toFile()
        Miniaturas.carpeta = carpeta
        Miniaturas.vaciarMemoria()
        Miniaturas.reiniciarContadores()
        pedidas.clear()
        lentas.set(false)
        Miniaturas.descargador = { url, cancelado ->
            pedidas += url
            if (lentas.get()) {
                // una descarga lenta: se queda esperando y, si la portada sale de pantalla, se cancela
                var espera = 0
                while (espera < 200) {
                    if (cancelado()) throw kotlinx.coroutines.CancellationException("ya no hace falta")
                    Thread.sleep(10); espera++
                }
            }
            portadaGrande
        }
    }

    @AfterTest fun limpiar() {
        Miniaturas.vaciarMemoria()
        Miniaturas.descargador = { _, _ -> error("restaurado por la prueba siguiente") }
        carpeta.deleteRecursively()
    }

    private fun catalogo(n: Int) = List(n) { i ->
        TarjetaDescubrir(
            id = "juego-$i", nombre = "Juego %03d".format(i), detalle = "RPG · 10 GB", color = Color(0xFF2E4A7A),
            fuentes = listOf(FuenteJuego("F1")), portada = "https://ejemplo.test/portada-$i.jpg", agregado = 1_000L - i,
        )
    }

    /** Deja que las descargas (hilos de IO) terminen y se pinten. */
    private fun asentar(e: ImageComposeScene, t: Long): Long {
        var tiempo = t
        repeat(6) { Thread.sleep(60); tiempo += 20_000_000L; e.render(tiempo) }
        return tiempo
    }

    private class Medida(val abrir: Int, val abrirIds: Int, val tras: List<Pair<Int, Int>>, val paginas: Int)

    @Test fun portadasQueSeBajanAlAbrirYAlBajar() = enHiloUi {
        val todas = catalogo(300)
        val estado = EstadoDescubrir()
        val pedidosDeDatos = Collections.synchronizedList(mutableListOf<List<String>>())
        val acciones = AccionesDescubrir(alPedirDatos = { ids -> pedidosDeDatos += ids })
        val escena = ImageComposeScene(1440, 900, Density(1f)) {
            CompositionLocalProvider { ConEstiloBase { PaginaJuegos(PestanaJuegos.Descubrir) { m -> DescubrirJuegos(estado, todas, null, m, acciones, enfocadoSinMapa = 0) } } }
        }
        try {
            var t = 0L
            escena.render(t)
            t = asentar(escena, t + 1_000_000L)
            val alAbrir = Miniaturas.descargadas.get()
            val idsAlAbrir = pedidosDeDatos.lastOrNull().orEmpty().size
            assertEquals(JuegosPorPagina, estado.paginados(todas).size, "al abrir hay 10 filas de 7 (70 juegos)")
            assertTrue(alAbrir > 0, "las portadas a la vista se bajan")
            assertTrue(alAbrir < JuegosPorPagina, "solo las que se ven (y una fila más), no las 70: bajó $alAbrir")
            assertTrue(idsAlAbrir in 1 until JuegosPorPagina, "a Steam solo se le piden los de la ventana: $idsAlAbrir")
            assertEquals(1, estado.paginas)

            // bajar de a poco por el catálogo (como la rueda del mouse o el stick): lo que se baja crece con lo que se recorre
            val tras = mutableListOf<Pair<Int, Int>>()
            repeat(40) { paso ->
                estado.desplazamiento.dispatchRawDelta(180f)
                t = asentar(escena, t)
                if (paso % 5 == 4) tras += estado.desplazamiento.value to Miniaturas.descargadas.get()
            }
            val alFinal = Miniaturas.descargadas.get()
            assertTrue(alFinal > alAbrir, "al bajar se piden más")
            assertTrue(estado.paginas >= 2, "cerca del final de las 70 entra otra página (140): paginas=${estado.paginas}")
            assertTrue(alFinal < estado.paginas * JuegosPorPagina, "no se baja todo lo cargado: $alFinal de ${estado.paginas * JuegosPorPagina}")
            // una portada no se baja dos veces (queda en memoria y en disco)
            assertEquals(pedidas.size, pedidas.toSet().size, "ninguna portada se pidió dos veces")
            val miniaturas = carpeta.listFiles { f -> f.name.startsWith("mini_") }.orEmpty()
            assertEquals(alFinal, miniaturas.size, "cada portada bajada dejó su miniatura en disco")
            assertTrue(miniaturas.all { it.length() < 60_000 }, "las miniaturas pesan poco: ${miniaturas.maxOfOrNull { it.length() }} bytes como máximo")

            val informe = buildString {
                appendLine("Portadas de Descubrir (catálogo de ${todas.size} juegos, ventana 1440×900, portadas de 600×900 → miniatura de ${Miniaturas.ANCHO} px)")
                appendLine("Al abrir: $alAbrir portadas pedidas (y $idsAlAbrir juegos pedidos a Steam) de ${JuegosPorPagina} en la primera página")
                tras.forEach { (px, n) -> appendLine("Tras bajar $px px: $n portadas pedidas en total") }
                appendLine("Al final: $alFinal portadas pedidas, ${estado.paginas} páginas cargadas, ${miniaturas.size} miniaturas en disco")
                appendLine("Canceladas por salir de pantalla: ${Miniaturas.canceladas.get()}")
            }
            File("build/aio-medidas").apply { mkdirs() }.resolve("portadas-descubrir.txt").writeText(informe)
            println(informe)
        } finally { escena.close() }
    }

    @Test fun laMiniaturaSeGuardaYSeReusa() {
        val url = "https://ejemplo.test/uno.jpg"
        kotlinx.coroutines.runBlocking {
            val a = Miniaturas.cargar(url)
            assertNotNull(a)
            assertTrue(a.width <= Miniaturas.ANCHO, "se reduce a ${Miniaturas.ANCHO} px de ancho: ${a.width}")
            assertEquals(1, Miniaturas.descargadas.get())
            // en memoria: no vuelve a pedir ni a leer el disco
            Miniaturas.cargar(url)
            assertEquals(1, Miniaturas.descargadas.get())
            assertEquals(0, Miniaturas.deDisco.get())
            // sin memoria (otra sesión): sale de la miniatura guardada, sin internet
            Miniaturas.vaciarMemoria()
            assertNotNull(Miniaturas.cargar(url))
            assertEquals(1, Miniaturas.descargadas.get(), "no se vuelve a bajar")
            assertEquals(1, Miniaturas.deDisco.get(), "se leyó de la miniatura en disco")
        }
        assertTrue(carpeta.listFiles().orEmpty().single { it.name.startsWith("mini_") }.length() < portadaGrande.size, "la miniatura pesa menos que la original")
    }

    @Test fun unaPortadaQueFallaNoSeReintentaSinParar() {
        Miniaturas.descargador = { url, _ -> pedidas += url; error("sin red") }
        kotlinx.coroutines.runBlocking {
            assertNull(Miniaturas.cargar("https://ejemplo.test/mala.jpg"))
            assertNull(Miniaturas.cargar("https://ejemplo.test/mala.jpg"))
        }
        assertEquals(1, pedidas.size, "la que falló no se pide otra vez en la misma sesión")
    }

    @Test fun alSalirDePantallaSeCancelaLaDescarga() = enHiloUi {
        lentas.set(true)
        val todas = catalogo(300)
        val estado = EstadoDescubrir()
        val escena = ImageComposeScene(1440, 900, Density(1f)) {
            CompositionLocalProvider { ConEstiloBase { PaginaJuegos(PestanaJuegos.Descubrir) { m -> DescubrirJuegos(estado, todas, null, m, AccionesDescubrir(), enfocadoSinMapa = 0) } } }
        }
        try {
            var t = 0L
            escena.render(t)
            t += 1_000_000L; escena.render(t)
            Thread.sleep(150)
            // se baja rápido de golpe: las portadas de arriba, que seguían bajándose, ya no hacen falta
            repeat(12) { estado.desplazamiento.dispatchRawDelta(400f); t += 16_000_000L; escena.render(t); Thread.sleep(40) }
            t = asentar(escena, t)
            assertTrue(Miniaturas.canceladas.get() > 0, "las descargas de las portadas que salieron de pantalla se cancelaron")
            assertTrue(Miniaturas.descargadas.get() < estado.paginas * JuegosPorPagina)
        } finally { escena.close() }
    }

    @Test fun laVentanaDeFilasCalculaLoQueSeVe() {
        // 10 filas de 300 px, ventana de 600 px que empieza en el desplazamiento 0, la rejilla empieza en y = 100
        val v0 = calcularVentana(desplazado = 0f, arriba = 100f, altoVista = 600f, altoFila = 300f, filas = 10)
        assertEquals(0..1, v0.visibles, "con 500 px de las filas a la vista caben 2 filas de 300")
        assertEquals(0..3, v0.compuestas, "2 filas de margen para componer")
        assertEquals(0..2, v0.imagenes, "una fila de margen para bajar imágenes")
        val v1 = calcularVentana(desplazado = 1500f, arriba = 100f, altoVista = 600f, altoFila = 300f, filas = 10)
        assertEquals(4..6, v1.visibles, "a media lista")
        assertTrue(v1.imagenes.first == v1.visibles.first - 1 && v1.imagenes.last == v1.visibles.last + 1)
        val fin = calcularVentana(desplazado = 99_999f, arriba = 100f, altoVista = 600f, altoFila = 300f, filas = 10)
        assertEquals(9, fin.compuestas.last, "no pasa de la última fila")
        val vacia = calcularVentana(0f, 0f, 600f, 300f, 0)
        assertTrue(vacia.compuestas.isEmpty() && vacia.imagenes.isEmpty() && vacia.visibles.isEmpty(), "sin filas no hay ventana")
    }

    @Test fun paginasDeSetentaJuegos() {
        val todas = catalogo(200)
        val e = EstadoDescubrir()
        assertEquals(70, e.paginados(todas).size)
        assertTrue(e.hayMas(todas))
        e.paginas = 2
        assertEquals(140, e.paginados(todas).size)
        e.paginas = 3
        assertEquals(200, e.paginados(todas).size)
        assertTrue(!e.hayMas(todas), "ya no hay más páginas")
        val firma = e.firma()
        e.busqueda = "juego 1"
        assertTrue(e.firma() != firma, "buscar cambia la firma: las páginas y el desplazamiento vuelven al inicio")
        val f2 = e.firma()
        e.orden = OrdenDescubrir.Precio
        assertTrue(e.firma() != f2, "cambiar el orden también")
    }

    @Test fun lasOpcionesDeOrdenSoloSonLasQueSePuedenCalcular() {
        val sinFechas = catalogo(3).map { it.copy(agregado = 0) }
        val e = EstadoDescubrir()
        assertEquals(OrdenDescubrir.NombreAZ, e.ordenEfectivo(sinFechas), "sin fecha de subida en las fuentes, «Recién agregados» pasa a A–Z")
        assertTrue(OrdenDescubrir.RecienAgregados !in e.ordenesOfrecidos(sinFechas), "y no se ofrece")
        val conFechas = catalogo(3)
        assertTrue(OrdenDescubrir.RecienAgregados in e.ordenesOfrecidos(conFechas))
        assertEquals(OrdenDescubrir.RecienAgregados, e.ordenEfectivo(conFechas), "de fábrica: lo más nuevo primero")
        assertEquals(listOf("Juego 000", "Juego 001", "Juego 002"), e.aplicar(conFechas).map { it.nombre }, "el de fecha de subida más reciente primero")
        e.orden = OrdenDescubrir.MasPopulares
        val populares = conFechas.mapIndexed { i, t -> t.copy(resenas = i * 100) }
        assertEquals(listOf("Juego 002", "Juego 001", "Juego 000"), e.aplicar(populares).map { it.nombre })
        e.orden = OrdenDescubrir.RecienEstrenados
        val hoy = java.time.LocalDate.of(2026, 6, 1)
        val fechas = conFechas.mapIndexed { i, t -> t.copy(lanzamiento = hoy.minusDays(i * 30L)) } + conFechas[0].copy(id = "futuro", nombre = "Futuro", lanzamiento = hoy.plusDays(40))
        assertEquals(listOf("Juego 000", "Juego 001", "Juego 002"), e.aplicar(fechas, hoy).filter { it.id != "futuro" }.map { it.nombre })
        assertEquals("Futuro", e.aplicar(fechas, hoy).last().nombre, "lo que aún no sale va al final")
        // LB/RB recorren solo lo que se ofrece, dando la vuelta
        e.orden = OrdenDescubrir.RecienAgregados
        val ofrecidos = e.ordenesOfrecidos(conFechas)
        repeat(ofrecidos.size) { e.moverOrden(1, conFechas) }
        assertEquals(OrdenDescubrir.RecienAgregados, e.orden, "una vuelta completa regresa al mismo")
    }
}
