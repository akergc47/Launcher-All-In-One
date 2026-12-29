package com.aio.descargas

import com.aio.datos.ConfiguracionAio
import com.aio.datos.ParteConfig
import com.aio.juegos.MotorDescargas
import com.aio.juegos.PreferenciasJuegos
import com.aio.juegos.motor.DownloadJob
import com.aio.juegos.motor.DownloadRoute
import com.aio.juegos.motor.DownloadState
import com.aio.juegos.motor.MemoryStore
import com.aio.ui.SonidosNavegacion
import com.sun.net.httpserver.HttpServer
import java.awt.geom.Rectangle2D
import java.net.InetSocketAddress
import java.nio.file.Files
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val Gb = 1_073_741_824L

internal fun trabajo(
    id: String, estado: DownloadState = DownloadState.DOWNLOADING, avance: Float = 0f, totalGb: Double? = 10.0, mbs: Int = 0, creado: Long = 2_000L, mensaje: String? = null,
    titulo: String = "Juego $id · Mi fuente", ruta: DownloadRoute = DownloadRoute.DIRECT,
): DownloadJob {
    val total = totalGb?.let { (it * Gb).toLong() }
    val hechos = ((total ?: 0L) * avance).toLong()
    return DownloadJob(
        id, titulo, null, null, "https://ejemplo.invalid/$id.zip", ruta, null, "C:\\Users\\Ana\\Juegos\\$id", estado, avance,
        bytesDone = hechos, bytesTotal = total, speedBps = mbs * 1_048_576L, etaSeconds = if (mbs > 0 && total != null) (total - hechos) / (mbs * 1_048_576L) else null, message = mensaje, createdMs = creado,
    )
}

/** Qué dice la notificación de descarga y cuándo sale y se va (sin interfaz). */
class AvisoDescargasTest {
    private fun EstadoAvisoDescargas.poner(vararg j: DownloadJob, activa: Boolean = true) = actualizar(j.toList(), activa) { vistaDe(it, it.title.substringBefore(" · "), null) }
    private fun nuevo() = EstadoAvisoDescargas(desdeMs = 1_000L)

    @Test fun diceElAvanceLaVelocidadYLoQueFalta() {
        val e = nuevo()
        e.poner(trabajo("a", DownloadState.QUEUED)); assertEquals("En cola", e.resumen!!.detalle); assertEquals("Juego a", e.resumen!!.titulo)
        e.poner(trabajo("a", DownloadState.RESOLVING, totalGb = null)); assertEquals("Preparando…", e.resumen!!.detalle); assertNull(e.resumen!!.avance)
        e.poner(trabajo("a", avance = 0.62f, mbs = 24)); assertEquals("62 % · 24 MB/s · 3 min", e.resumen!!.detalle); assertEquals(0.62f, e.resumen!!.avance!!, 0.001f)
        // el servidor no dice cuánto pesa: lo bajado, sin inventar un porcentaje
        e.poner(trabajo("a", totalGb = null).copy(bytesDone = 850 * 1_048_576L, speedBps = 1_500_000)); assertEquals("850 MB · 1.4 MB/s", e.resumen!!.detalle); assertNull(e.resumen!!.avance)
        e.poner(trabajo("a", DownloadState.PAUSED, avance = 0.62f)); assertEquals("En pausa · 62 %", e.resumen!!.detalle); assertEquals(TonoDescarga.Pausa, e.resumen!!.tono)
        e.poner(trabajo("a", DownloadState.SCANNING, avance = 1f)); assertEquals("Revisando con Defender…", e.resumen!!.detalle)
        e.poner(trabajo("a", DownloadState.EXTRACTING, avance = 0.34f)); assertEquals("Extrayendo · 34 %", e.resumen!!.detalle)
        assertEquals("menos de 1 min", falta(20)); assertEquals("1 h 20 min", falta(4800)); assertEquals("60 KB/s", velocidad(60 * 1024))
    }

    @Test fun alTerminarSeCelebraUnaVezYSeQuitaPorCompleto() {
        val e = nuevo()
        assertEquals(0, e.poner(trabajo("a", avance = 0.99f)))
        assertEquals(1, e.poner(trabajo("a", DownloadState.DONE, avance = 1f)), "suena una vez")
        assertEquals("Juego a", e.celebrando!!.nombre); assertEquals(TonoDescarga.Lista, e.resumen!!.tono); assertEquals(1f, e.resumen!!.avance)
        // el motor vuelve a avisar («Listo · instalado en…»): ni suena ni se celebra otra vez
        assertEquals(0, e.poner(trabajo("a", DownloadState.DONE, avance = 1f, mensaje = "Listo · instalado en Juegos\\a")))
        e.terminarCelebracion()
        assertFalse(e.hay); assertNull(e.resumen)
        assertEquals(0, e.poner(trabajo("a", DownloadState.DONE, avance = 1f))); assertFalse(e.hay, "y no vuelve")
    }

    @Test fun ocultaSeQuedaOcultaHastaQueLaRegresasOEmpiezaOtra() {
        val e = nuevo()
        e.poner(trabajo("a", avance = 0.1f)); e.alternar(); assertTrue(e.oculta)
        e.poner(trabajo("a", avance = 0.5f)); assertTrue(e.oculta, "el avance no la saca")
        e.alternar(); assertFalse(e.oculta)
        e.alternar(); e.poner(trabajo("a", avance = 0.5f), trabajo("b", DownloadState.QUEUED)); assertFalse(e.oculta, "un juego nuevo sí")
        e.alternar(); assertEquals(1, e.poner(trabajo("a", DownloadState.DONE), trabajo("b"))); assertTrue(e.oculta, "al terminar una, sigue guardada"); assertEquals(TonoDescarga.Lista, e.resumen!!.tono)
        e.terminarCelebracion(); assertEquals("Juego b", e.resumen!!.titulo)
    }

    @Test fun variasSeJuntanEnUna() {
        val e = nuevo()
        e.poner(trabajo("a", avance = 0.5f, totalGb = 30.0, mbs = 40), trabajo("b", avance = 0.2f, totalGb = 10.0, mbs = 10), trabajo("c", DownloadState.QUEUED, totalGb = 10.0))
        val r = e.resumen!!
        assertEquals("Juego a y 2 más", r.titulo); assertEquals(3, r.cuantas)
        assertEquals(17f / 50f, r.avance!!, 0.001f, "por tamaño: 15 + 2 + 0 de 50 GB")
        assertEquals("34 % · 50 MB/s · 12 min", r.detalle)
        // si de una no se sabe el tamaño, cada una pesa igual y no se promete un tiempo
        e.poner(trabajo("a", avance = 0.5f, mbs = 40), trabajo("b", totalGb = null))
        assertEquals("25 % · 40 MB/s", e.resumen!!.detalle)
        // una falla y las demás siguen: se dice, y la barra sigue verde
        e.poner(trabajo("a", avance = 0.5f, mbs = 40), trabajo("b", DownloadState.FAILED))
        assertTrue(e.resumen!!.detalle.endsWith("1 falló")); assertEquals(TonoDescarga.Avanza, e.resumen!!.tono)
        // dos que terminan juntas se celebran una después de otra
        assertEquals(2, e.poner(trabajo("a", DownloadState.DONE), trabajo("b", DownloadState.DONE)))
        assertEquals("Juego a", e.celebrando!!.nombre); e.terminarCelebracion(); assertEquals("Juego b", e.celebrando!!.nombre); e.terminarCelebracion(); assertFalse(e.hay)
    }

    @Test fun siFallaNoSeVaSolaYNoCuentaNadaDelArchivo() {
        val e = nuevo()
        e.poner(trabajo("a", avance = 0.4f))
        val secreto = "No se pudo extraer C:\\Users\\Ana\\Juegos\\a\\a.part1.rar desde https://ejemplo.invalid/a.zip"
        e.poner(trabajo("a", DownloadState.FAILED, avance = 0.4f, mensaje = secreto))
        assertEquals("No se pudo descargar", e.resumen!!.detalle); assertEquals(TonoDescarga.Fallo, e.resumen!!.tono); assertTrue(e.terminada)
        assertFalse(listOf("Ana", "rar", "ejemplo", "http").any { it in e.filas.toString() }, "${e.filas}")
        e.poner(trabajo("a", DownloadState.FAILED, avance = 0.4f, mensaje = secreto)); assertTrue(e.hay)
        // el atajo la quita, y no vuelve sola; al reintentarla, sí
        assertEquals("Quitar aviso", e.queHaceElAtajo); e.alternar(); assertFalse(e.hay)
        e.poner(trabajo("a", DownloadState.FAILED, avance = 0.4f)); assertFalse(e.hay)
        e.poner(trabajo("a", DownloadState.QUEUED, avance = 0.4f)); assertTrue(e.hay); assertFalse(e.oculta)
        // cancelada, se quita sin sonido
        assertEquals(0, e.poner(trabajo("a", DownloadState.CANCELED))); assertFalse(e.hay)
    }

    @Test fun loDeOtrosDiasNoSaleYLoQueNoSeVioEnMarchaSi() {
        val e = nuevo()
        assertEquals(0, e.poner(trabajo("x", DownloadState.DONE, creado = 10), trabajo("y", DownloadState.FAILED, creado = 10), trabajo("z", DownloadState.PAUSED, creado = 10)))
        assertFalse(e.hay)
        e.poner(trabajo("z", DownloadState.QUEUED, creado = 10)); assertTrue(e.hay, "reanudada, sí")
        // una que falló antes de que la notificación la viera
        val f = nuevo(); f.poner(trabajo("r", DownloadState.FAILED)); assertTrue(f.hay)
        // la que se abrió en otra app: AIO no sabe cómo va, y lo dice
        val g = nuevo(); g.poner(trabajo("t", DownloadState.HANDED_OFF, ruta = DownloadRoute.TORRENT_APP)); assertEquals("Sigue en tu app de torrents", g.resumen!!.detalle); assertTrue(g.terminada); assertNull(g.resumen!!.avance)
        // apagada en Configuración: ni suena ni se junta para después
        val h = nuevo(); h.poner(trabajo("a"), activa = false); assertEquals(0, h.poner(trabajo("a", DownloadState.DONE), activa = false)); assertEquals(0, h.poner(trabajo("a", DownloadState.DONE))); assertFalse(h.hay)
    }

    @Test fun seAcomodaDondeNoTapaNada() {
        fun s(p: LugarDescarga = LugarDescarga.AbajoIzquierda, x: EstorbosDescarga = EstorbosDescarga()) = elegirSitio(p, x, 1440f, 810f)
        assertEquals(SitioDescarga(LugarDescarga.AbajoIzquierda, 24f, 6f), s())
        for (l in LugarDescarga.entries) assertEquals(l, s(l).lugar)
        assertEquals(LugarDescarga.ArribaDerecha, s(x = EstorbosDescarga(enMusica = true)).lugar, "abajo está el reproductor de Música")
        assertEquals(84f, s(x = EstorbosDescarga(enMusica = true)).lado, "a la izquierda de la ✕")
        assertEquals(24f + 452f + 12f, s(LugarDescarga.ArribaDerecha, EstorbosDescarga(anchoMini = 452f)).lado, "al lado del mini reproductor")
        assertEquals(LugarDescarga.ArribaDerecha, s(x = EstorbosDescarga(menuLateral = true)).lugar)
        assertEquals(LugarDescarga.ArribaDerecha, s(x = EstorbosDescarga(tecladoArriba = false)).lugar)
        assertEquals(LugarDescarga.AbajoIzquierda, s(LugarDescarga.ArribaDerecha, EstorbosDescarga(tecladoArriba = true)).lugar)
        // la película en la ventanita, en cada esquina
        assertEquals(LugarDescarga.AbajoIzquierda, s(LugarDescarga.AbajoDerecha, EstorbosDescarga(ventanita = Rectangle2D.Float(1150f, 630f, 270f, 152f))).lugar)
        assertEquals(LugarDescarga.ArribaDerecha, s(x = EstorbosDescarga(ventanita = Rectangle2D.Float(20f, 630f, 270f, 170f))).lugar)
        assertEquals(LugarDescarga.AbajoIzquierda, s(x = EstorbosDescarga(ventanita = Rectangle2D.Float(3000f, 630f, 270f, 170f))).lugar, "en otro monitor no estorba")
    }

    @Test fun losAjustesSeGuardanYVanEnElArchivoDeConfiguracion() {
        val almacen = MemoryStore()
        PreferenciasJuegos(almacen).apply {
            assertTrue(avisoDescarga && avisoDescargaSonido); assertEquals(LugarDescarga.AbajoIzquierda, avisoDescargaLugar); assertEquals(AtajoDescarga.Menu, avisoDescargaAtajo)
            avisoDescarga = false; avisoDescargaLugar = LugarDescarga.ArribaDerecha; avisoDescargaAtajo = AtajoDescarga.Y; avisoDescargaSonido = false
        }
        PreferenciasJuegos(almacen).apply { assertFalse(avisoDescarga || avisoDescargaSonido); assertEquals(LugarDescarga.ArribaDerecha, avisoDescargaLugar); assertEquals(AtajoDescarga.Y, avisoDescargaAtajo) }
        for (k in listOf("aio_descarga_aviso", "aio_descarga_lugar", "aio_descarga_atajo", "aio_descarga_sonido")) assertEquals(ParteConfig.Juegos, ConfiguracionAio.parteDe("juegos", k), k)
        // de ida y vuelta por el archivo de verdad
        fun carpeta(json: String?) = Files.createTempDirectory("aio-config").toFile().also { d -> java.io.File(d, "Juegos").mkdirs(); json?.let { java.io.File(d, "Juegos/Ajustes.json").writeText(it) } }
        val a = carpeta("""{"aio_descarga_aviso":"true","aio_descarga_lugar":"AbajoDerecha","aio_descarga_atajo":"Y","aio_descarga_sonido":"false"}""")
        val texto = ConfiguracionAio(a, java.io.File(a, "nuvio")).exportar(setOf(ParteConfig.Juegos), null)
        val paquete = ConfiguracionAio.leer(texto)
        assertEquals(4, paquete.partes[ParteConfig.Juegos]); assertEquals(0, paquete.ignorados)
    }

    @Test fun elSonidoEsPropioYRespetaElVolumen() {
        val m = SonidosNavegacion.Momento.DescargaLista
        val a = SonidosNavegacion.deFabrica(100, m)
        fun pico(pcm: ByteArray) = (0 until pcm.size - 1 step 2).maxOf { kotlin.math.abs(((pcm[it].toInt() and 0xFF) or (pcm[it + 1].toInt() shl 8)).toShort().toInt()) }
        assertEquals(44_100f, a.formato.sampleRate); assertEquals(2, a.formato.channels)
        assertTrue(a.pcm.size / a.formato.frameSize / 44_100.0 in 0.8..1.6); assertTrue(pico(a.pcm) in 15_000..30_000)
        assertTrue(pico(a.pcm.copyOfRange(a.pcm.size - 400, a.pcm.size)) < 200, "termina en silencio, sin tronido")
        assertTrue(SonidosNavegacion.deFabrica(0, m).pcm.all { it == 0.toByte() })
        // el archivo es exactamente el que hace el script
        val raiz = generateSequence(java.io.File("").absoluteFile) { it.parentFile }.first { java.io.File(it, "settings.gradle.kts").isFile }
        val r = runCatching { ProcessBuilder("python3", "herramientas/sonidos/descarga_lista.py", "--revisar").directory(raiz).redirectErrorStream(true).start().waitFor() }.getOrNull()
        if (r != null && !System.getProperty("os.name").startsWith("Windows")) assertEquals(0, r)
    }

    /** Con el motor de verdad bajando un archivo de esta misma PC: la notificación avanza y al final se celebra. */
    @Test fun sigueUnaDescargaDeVerdad() {
        val datos = ByteArray(3 * 1_048_576) { (it % 251).toByte() }
        val servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        servidor.createContext("/") { x ->
            x.responseHeaders.add("Content-Type", "application/octet-stream")
            x.sendResponseHeaders(200, datos.size.toLong())
            x.responseBody.use { s -> for (i in datos.indices step 65_536) { s.write(datos, i, minOf(65_536, datos.size - i)); s.flush(); Thread.sleep(45) } }
        }
        servidor.start()
        val dl = MotorDescargas(Files.createTempDirectory("aio-descarga"), MemoryStore())
        dl.ajustes.folder = Files.createTempDirectory("aio-descarga-juegos").toString()
        val e = EstadoAvisoDescargas()
        val vistos = ArrayList<Float>()
        var sonidos = 0
        try {
            SwingUtilities.invokeAndWait { dl.iniciar(); dl.agregar("Hades II · Mi fuente", null, null, "http://127.0.0.1:${servidor.address.port}/hades.bin", primero = true) }
            val fin = System.currentTimeMillis() + 30_000
            while (System.currentTimeMillis() < fin && e.celebrando == null) {
                SwingUtilities.invokeAndWait { sonidos += e.actualizar(dl.trabajos) { vistaDe(it, dl.nombreJuego(it.title), null) } }
                e.filas.singleOrNull()?.takeIf { it.fase == FaseDescarga.Descargando }?.avance?.let { if (vistos.lastOrNull() != it) vistos += it }
                Thread.sleep(50)
            }
            assertEquals("Hades II", e.celebrando?.nombre, "${dl.trabajos.map { it.state to it.message }}")
            assertEquals(1, sonidos)
            assertTrue(vistos.size >= 3 && vistos == vistos.sorted(), "avanzó de verdad: $vistos")
        } finally { SwingUtilities.invokeAndWait { dl.detener() }; servidor.stop(0) }
    }

    /** Al abrirse un juego lo que se baja vuelve a la cola y nada empieza; al cerrarse, sigue donde iba. */
    @Test fun seApartaMientrasJuegasYSigueDondeIba() {
        val datos = ByteArray(3 * 1_048_576) { (it % 251).toByte() }
        val desdes = java.util.concurrent.CopyOnWriteArrayList<Int>()
        val servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        servidor.createContext("/") { x ->
            val desde = x.requestHeaders.getFirst("Range")?.removePrefix("bytes=")?.substringBefore('-')?.toIntOrNull() ?: 0
            desdes += desde
            x.responseHeaders.add("Content-Type", "application/octet-stream")
            if (desde > 0) x.responseHeaders.add("Content-Range", "bytes $desde-${datos.size - 1}/${datos.size}")
            x.sendResponseHeaders(if (desde > 0) 206 else 200, (datos.size - desde).toLong())
            runCatching { x.responseBody.use { s -> for (i in desde until datos.size step 65_536) { s.write(datos, i, minOf(65_536, datos.size - i)); s.flush(); Thread.sleep(30) } } }
        }
        servidor.executor = java.util.concurrent.Executors.newCachedThreadPool(); servidor.start()
        val dl = MotorDescargas(Files.createTempDirectory("aio-descarga"), MemoryStore())
        dl.ajustes.folder = Files.createTempDirectory("aio-descarga-juegos").toString()
        fun ui(f: () -> Unit) = SwingUtilities.invokeAndWait(f)
        fun hasta(que: String, si: () -> Boolean) { val fin = System.currentTimeMillis() + 20_000; while (!si()) { check(System.currentTimeMillis() < fin) { "$que: ${dl.trabajos.map { it.state to it.message }}" }; Thread.sleep(20) } }
        try {
            ui { dl.iniciar(); dl.agregar("Hades II", null, null, "http://127.0.0.1:${servidor.address.port}/hades.bin", primero = true) }
            hasta("empieza") { dl.trabajos.single().let { it.state == DownloadState.DOWNLOADING && it.progress > 0.1f } }
            ui { dl.apartarse(true) }
            hasta("se aparta") { dl.trabajos.single().state == DownloadState.QUEUED }
            Thread.sleep(700); assertEquals(DownloadState.QUEUED, dl.trabajos.single().state, "no empieza sola mientras juegas")
            ui { dl.agregar("Otra", null, null, "http://127.0.0.1:${servidor.address.port}/otra.bin", primero = false) }
            Thread.sleep(200); assertTrue(dl.trabajos.all { it.state == DownloadState.QUEUED }); assertEquals(1, desdes.size)
            ui { dl.apartarse(false) }
            hasta("terminan") { dl.trabajos.all { it.state == DownloadState.DONE } }
            assertTrue(desdes[1] > 0 || desdes[2] > 0, "sigue donde iba: $desdes")
        } finally { ui { dl.detener() }; servidor.stop(0) }
    }
}
