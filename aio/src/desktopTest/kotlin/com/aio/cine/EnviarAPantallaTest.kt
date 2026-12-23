package com.aio.cine

import com.aio.cine.pantallas.EnviarAPantalla
import com.aio.cine.pantallas.FaseEnvio
import com.aio.cine.pantallas.FlujoCompartido
import com.aio.cine.pantallas.PantallaDlna
import com.aio.cine.pantallas.Pantallas
import com.aio.cine.pantallas.RedLocal
import com.aio.cine.pantallas.ReproductorLocal
import com.aio.cine.pantallas.ServidorFlujo
import com.aio.cine.pantallas.ServidorMedios
import com.aio.cine.pantallas.SubtituloCompartido
import com.aio.cine.pantallas.VistaEnvio
import com.aio.cine.pantallas.encabezados
import com.aio.cine.pantallas.leerXml
import com.aio.cine.pantallas.msDeHora
import com.aio.cine.pantallas.rangoDe
import com.aio.cine.pantallas.texto
import com.google.zxing.BinaryBitmap
import com.google.zxing.LuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** «Enviar a pantalla»: el servidor del video, cómo se anuncia y cómo maneja una pantalla DLNA, con clientes y pantallas de mentira. */
class EnviarAPantallaTest {
    private val aqui: InetAddress = InetAddress.getByName("127.0.0.1")
    private val cliente = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build()
    private val video = ByteArray(300_000) { (it * 31 % 251).toByte() }

    private fun pedir(url: String, vararg cab: Pair<String, String>, metodo: String = "GET", cuerpo: String? = null): HttpResponse<ByteArray> = cliente.send(
        HttpRequest.newBuilder(URI(url)).apply { cab.forEach { (k, v) -> header(k, v) } }.method(metodo, cuerpo?.let(HttpRequest.BodyPublishers::ofString) ?: HttpRequest.BodyPublishers.noBody()).build(),
        HttpResponse.BodyHandlers.ofByteArray(),
    )

    private fun HttpResponse<*>.cab(n: String) = headers().firstValue(n).orElse(null)

    private fun esperar(que: String, cond: () -> Boolean) {
        val fin = System.currentTimeMillis() + 12_000
        while (!cond() && System.currentTimeMillis() < fin) Thread.sleep(20)
        assertTrue(cond(), "no pasó: $que")
    }

    @Test fun losRangos() {
        assertEquals(0L..99L, rangoDe("bytes=0-", 100)); assertEquals(10L..19L, rangoDe("bytes=10-19", 100)); assertEquals(90L..99L, rangoDe("bytes=-10", 100))
        assertEquals(50L..99L, rangoDe("bytes=50-500", 100)); assertNull(rangoDe(null, 100)); assertNull(rangoDe("bytes=-", 100)); assertNull(rangoDe("bytes=0-1,5-6", 100))
        assertEquals(3_765_000L, msDeHora("1:02:45.000")); assertNull(msDeHora("NOT_IMPLEMENTED"))
    }

    @Test fun unArchivoConSusPartes() {
        val a = File.createTempFile("Película ñ", ".mkv").apply { writeBytes(video); deleteOnExit() }
        ServidorFlujo(aqui, 0).use { s ->
            s.poner(FlujoCompartido("Una película", a.toURI().toString()))
            assertTrue(s.enlace.matches(Regex("""http://127\.0\.0\.1:\d+/[a-z0-9]{5}""")), "corto, para escribirlo en la tele: ${s.enlace}")
            val todo = pedir(s.enlace)
            assertEquals(200, todo.statusCode()); assertTrue(todo.body().contentEquals(video)); assertEquals("video/x-matroska", todo.cab("Content-Type")); assertEquals("bytes", todo.cab("Accept-Ranges"))
            val parte = pedir(s.enlace, "Range" to "bytes=1000-1999")
            assertEquals(206, parte.statusCode()); assertEquals("bytes 1000-1999/300000", parte.cab("Content-Range")); assertTrue(parte.body().contentEquals(video.copyOfRange(1000, 2000)))
            assertEquals(416, pedir(s.enlace, "Range" to "bytes=999999-").statusCode())
            val cabeza = pedir(s.enlace, metodo = "HEAD")
            assertEquals(200, cabeza.statusCode()); assertEquals("300000", cabeza.cab("Content-Length"))
            // nada más se puede pedir
            assertEquals(404, pedir(s.base + "/otra").statusCode()); assertEquals(404, pedir(s.base + "/../etc/passwd").statusCode()); assertEquals(405, pedir(s.enlace, metodo = "POST", cuerpo = "x").statusCode())
            // otra película: otra dirección, y la de antes deja de servir
            val vieja = s.enlace
            s.poner(FlujoCompartido("Otra", a.absolutePath + "x")); assertTrue(s.enlace != vieja); assertEquals(404, pedir(vieja).statusCode())
        }
    }

    /** Un servidor de internet que pide sus cabeceras, redirige y no acepta HEAD. */
    private fun conInternet(prueba: (base: String, pedidos: MutableList<String>) -> Unit) {
        val pedidos = java.util.Collections.synchronizedList(mutableListOf<String>())
        val h = HttpServer.create(InetSocketAddress(aqui, 0), 0)
        fun texto(ruta: String, tipo: String, t: String) = h.createContext(ruta) { x -> val b = t.toByteArray(); x.responseHeaders.set("Content-Type", tipo); x.sendResponseHeaders(200, b.size.toLong()); x.responseBody.use { it.write(b) } }
        h.createContext("/v") { x ->
            pedidos += "${x.requestMethod} ${x.requestHeaders.getFirst("Range")}"
            if (x.requestMethod != "GET" || x.requestHeaders.getFirst("Referer") != "https://ejemplo.com/") { x.sendResponseHeaders(403, -1); x.close(); return@createContext }
            val r = rangoDe(x.requestHeaders.getFirst("Range"), video.size.toLong())
            x.responseHeaders.set("Content-Type", "video/mp4")
            if (r != null) x.responseHeaders.set("Content-Range", "bytes ${r.first}-${r.last}/${video.size}")
            val b = if (r != null) video.copyOfRange(r.first.toInt(), r.last.toInt() + 1) else video
            x.sendResponseHeaders(if (r != null) 206 else 200, b.size.toLong()); runCatching { x.responseBody.use { it.write(b) } }
        }
        h.createContext("/salta") { x -> x.responseHeaders.set("Location", "/v"); x.sendResponseHeaders(302, -1); x.close() }
        texto("/lista.m3u8", "application/x-mpegURL", "#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI=\"llave.bin\"\n#EXTINF:4,\nv/1.ts?a=1&b=2\n#EXT-X-ENDLIST\n")
        texto("/llave.bin", "application/octet-stream", "0123456789abcdef")
        texto("/s.vtt", "text/vtt", "WEBVTT\n\n00:01.000 --> 00:02.500 line:80%\nHola, ñandú\n\n2\n01:00:03.000 --> 01:00:04.000\nAdiós\n")
        h.start()
        try { prueba("http://127.0.0.1:${h.address.port}", pedidos) } finally { h.stop(0) }
    }

    @Test fun unoDeInternetConSusCabecerasYPartes() = conInternet { base, pedidos ->
        var quien: InetAddress? = null
        ServidorFlujo(aqui, 0) { quien = it }.use { s ->
            s.poner(FlujoCompartido("De internet", "$base/salta", mapOf("Referer" to "https://ejemplo.com/", "Host" to "malo", "Range" to "bytes=5-")))
            assertEquals("${video.size}", pedir(s.enlace, metodo = "HEAD").cab("Content-Length"), "aunque aquel servidor no acepte HEAD")
            assertNull(quien, "preguntar no es verla")
            val parte = pedir(s.enlace, "Range" to "bytes=200000-")
            assertEquals(206, parte.statusCode()); assertEquals("bytes 200000-299999/300000", parte.cab("Content-Range")); assertTrue(parte.body().contentEquals(video.copyOfRange(200_000, 300_000)))
            assertEquals(aqui, quien); assertTrue("GET bytes=200000-" in pedidos, "$pedidos: solo se baja lo que se pide")
            assertTrue(pedir(s.enlace).body().contentEquals(video))
        }
    }

    @Test fun lasListasHlsYLosSubtitulosPasanPorAqui() = conInternet { base, _ ->
        ServidorFlujo(aqui, 0).use { s ->
            s.poner(FlujoCompartido("Una serie", "$base/lista.m3u8", mapOf("Referer" to "https://ejemplo.com/"), duracionMs = 3_600_000, posicionMs = 125_000, subtitulo = SubtituloCompartido("$base/s.vtt")))
            val l = pedir(s.enlace).body().decodeToString()
            assertFalse(base in l, l)
            val parte = l.lines().first { it.startsWith("http") }
            assertTrue(parte.startsWith(s.enlace) && parte.endsWith(".ts"), parte)
            assertTrue(pedir(parte).body().contentEquals(video), "con las cabeceras que pide")
            assertEquals("0123456789abcdef", pedir(Regex("URI=\"(.+?)\"").find(l)!!.groupValues[1]).body().decodeToString())
            assertEquals("1\n00:00:01,000 --> 00:00:02,500\nHola, ñandú\n\n2\n01:00:03,000 --> 01:00:04,000\nAdiós\n", pedir(s.enlaceSubtitulo!!).body().decodeToString().trimEnd() + "\n")
            // la lista para que VLC empiece donde ibas
            assertEquals("#EXTM3U\n#EXTINF:3600,Una serie\n#EXTVLCOPT:start-time=125\n${s.enlace}\n", pedir(s.enlaceDesdeAqui).body().decodeToString())
        }
    }

    // ───────────── AIO en la red local de VLC ─────────────

    private fun soap(url: String, servicio: String, accion: String, dentro: String = "") = pedir(
        url, "SOAPACTION" to "\"$servicio#$accion\"", "Content-Type" to "text/xml", metodo = "POST",
        cuerpo = """<?xml version="1.0"?><s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/"><s:Body><u:$accion xmlns:u="$servicio">$dentro</u:$accion></s:Body></s:Envelope>""",
    )

    @Test fun seAnunciaYSuCatalogoTraeLaPelicula() {
        val puerto = DatagramSocket(0).use { it.localPort }
        val servicio = "urn:schemas-upnp-org:service:ContentDirectory:1"
        ServidorFlujo(aqui, 0).use { s ->
            s.poner(FlujoCompartido("Tom & Jerry <1>", "https://x.com/a.mkv?t=1&u=2", duracionMs = 5_400_000, posicionMs = 1_800_000, subtitulo = SubtituloCompartido("https://x.com/s.srt")))
            ServidorMedios(s, puertoSsdp = puerto).use { m ->
                assertTrue(m.seAnuncia)
                // como un cliente que busca servidores de medios
                val r = DatagramSocket(InetSocketAddress(aqui, 0)).use { d ->
                    d.soTimeout = 4_000
                    val q = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 1\r\nST: urn:schemas-upnp-org:device:MediaServer:1\r\n\r\n".toByteArray()
                    d.send(DatagramPacket(q, q.size, aqui, puerto))
                    val p = DatagramPacket(ByteArray(2048), 2048); d.receive(p); String(p.data, 0, p.length)
                }
                assertTrue(r.startsWith("HTTP/1.1 200 OK\r\n"))
                val donde = encabezados(r).getValue("location")
                val desc = leerXml(pedir(donde).body().decodeToString())
                assertEquals("AIO", desc.texto("friendlyName")); assertEquals("urn:schemas-upnp-org:device:MediaServer:1", desc.texto("deviceType"))
                assertTrue(desc.texto("UDN")!! in encabezados(r).getValue("usn"))
                leerXml(pedir(URI(donde).resolve(desc.texto("SCPDURL")!!).toString()).body().decodeToString())
                val control = URI(donde).resolve(desc.texto("controlURL")!!).toString()
                val b = leerXml(soap(control, servicio, "Browse", "<ObjectID>0</ObjectID><BrowseFlag>BrowseDirectChildren</BrowseFlag><Filter>*</Filter><StartingIndex>0</StartingIndex><RequestedCount>0</RequestedCount><SortCriteria></SortCriteria>").body().decodeToString())
                assertEquals("2", b.texto("TotalMatches"))
                val didl = leerXml(b.texto("Result")!!)
                assertEquals("Tom & Jerry <1>", didl.texto("dc:title")); assertEquals(s.enlace, didl.texto("res")); assertTrue(b.texto("Result")!!.contains("duration=\"1:30:00.000\"") && b.texto("Result")!!.contains("video/x-matroska"))
                assertEquals(s.enlaceSubtitulo, didl.texto("sec:CaptionInfoEx")); assertTrue("desde 0:30:00" in b.texto("Result")!!)
                assertEquals("1", leerXml(soap(control, servicio, "Browse", "<ObjectID>0</ObjectID><BrowseFlag>BrowseMetadata</BrowseFlag>").body().decodeToString()).texto("NumberReturned"))
                assertEquals(500, soap(control, servicio, "Browse", "<ObjectID>99</ObjectID><BrowseFlag>BrowseMetadata</BrowseFlag>").statusCode())
                assertEquals(500, soap(control, servicio, "Borrar").statusCode())
            }
        }
    }

    // ───────────── Una pantalla DLNA de mentira ─────────────

    private inner class TeleFalsa(val aceptaSaltar: Boolean = true) : AutoCloseable {
        val pasos: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf()); var enlace: String? = null; var meta: String? = null
        @Volatile var estado = "NO_MEDIA_PRESENT"; @Volatile var posicion = 0L
        private val http = HttpServer.create(InetSocketAddress(aqui, 0), 0)
        private val udp = DatagramSocket(InetSocketAddress(aqui, 0))
        val ssdp get() = udp.localSocketAddress as InetSocketAddress
        init {
            val av = "urn:schemas-upnp-org:service:AVTransport:1"
            http.createContext("/d.xml") { x ->
                val b = """<?xml version="1.0"?><root xmlns="urn:schemas-upnp-org:device-1-0"><device><friendlyName>Tele de la sala</friendlyName><modelName>Falsa</modelName><UDN>uuid:tele</UDN><serviceList><service><serviceType>urn:schemas-upnp-org:service:RenderingControl:1</serviceType><controlURL>/rc</controlURL></service><service><serviceType>$av</serviceType><controlURL>/av</controlURL></service></serviceList></device></root>""".toByteArray()
                x.sendResponseHeaders(200, b.size.toLong()); x.responseBody.use { it.write(b) }
            }
            http.createContext("/av") { x ->
                val e = leerXml(x.requestBody.readBytes().decodeToString())
                val a = x.requestHeaders.getFirst("SOAPACTION").trim('"').substringAfter('#')
                if (!a.startsWith("Get")) pasos += a + (e.texto("Target")?.let { " $it" } ?: "")
                var dentro = ""; var bien = true
                when (a) {
                    "SetAVTransportURI" -> { enlace = e.texto("CurrentURI"); meta = e.texto("CurrentURIMetaData"); estado = "STOPPED"; posicion = 0 }
                    "Play" -> estado = "PLAYING"; "Pause" -> estado = "PAUSED_PLAYBACK"; "Stop" -> estado = "STOPPED"
                    "Seek" -> if (aceptaSaltar) posicion = msDeHora(e.texto("Target"))!! else bien = false
                    "GetTransportInfo" -> dentro = "<CurrentTransportState>$estado</CurrentTransportState>"
                    "GetPositionInfo" -> dentro = "<RelTime>${com.aio.cine.pantallas.horaDlna(posicion)}</RelTime>"
                }
                val b = (if (bien) "<s:Envelope xmlns:s=\"x\"><s:Body><u:${a}Response xmlns:u=\"$av\">$dentro</u:${a}Response></s:Body></s:Envelope>" else "<s:Envelope xmlns:s=\"x\"><errorDescription>Seek mode not supported</errorDescription></s:Envelope>").toByteArray()
                x.sendResponseHeaders(if (bien) 200 else 500, b.size.toLong()); x.responseBody.use { it.write(b) }
            }
            http.start()
            Thread {
                val b = ByteArray(2048)
                runCatching { while (true) { val p = DatagramPacket(b, b.size); udp.receive(p); if ("MediaRenderer:1" in String(p.data, 0, p.length)) { val r = "HTTP/1.1 200 OK\r\nLOCATION: http://127.0.0.1:${http.address.port}/d.xml\r\nST: x\r\n\r\n".toByteArray(); udp.send(DatagramPacket(r, r.size, p.socketAddress)) } } }
            }.apply { isDaemon = true }.start()
        }
        override fun close() { http.stop(0); udp.close() }
    }

    private class Local : ReproductorLocal {
        val pasos: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf()); var f: FlujoCompartido? = null
        override fun flujo() = f
        override fun pausar() { pasos += "pausa" }
        override fun seguir(ms: Long?) { pasos += "sigue $ms" }
    }

    /** Con [EnviarAPantalla] en su propio hilo, como el de la interfaz. */
    private fun conEnvio(tele: TeleFalsa, cuerpo: (EnviarAPantalla, Local, (EnviarAPantalla.() -> Unit) -> Unit, () -> VistaEnvio) -> Unit) {
        val hilo = Executors.newSingleThreadExecutor(); val d = hilo.asCoroutineDispatcher(); val alcance = CoroutineScope(d + SupervisorJob())
        val a = File.createTempFile("aio", ".mp4").apply { writeBytes(video); deleteOnExit() }
        val local = Local().apply { f = FlujoCompartido("Una película", a.absolutePath, duracionMs = 7_200_000, posicionMs = 2_470_000) }
        val e = EnviarAPantalla(alcance, local, {}, { aqui }, { Pantallas(it, tele.ssdp) }, puertoSsdp = DatagramSocket(0).use { it.localPort }, puerto = 0)
        fun enUi(f: EnviarAPantalla.() -> Unit) = runBlocking { alcance.launch { e.f() }.join() }
        try { cuerpo(e, local, ::enUi) { e.vista } } finally { enUi { cerrar() }; alcance.cancel(); hilo.shutdownNow() }
    }

    @Test fun seEnviaAUnaPantallaDlnaYSeRegresaDondeIba() = TeleFalsa().use { tele ->
        conEnvio(tele) { _, local, enUi, vista ->
            enUi { abrir() }
            assertNull(vista().enlace, "buscar no comparte nada")
            esperar("sale la tele") { vista().pantallas.map { it.nombre } == listOf("Tele de la sala") }
            enUi { enviarA("uuid:tele") }
            esperar("la ve allá") { vista().fase == FaseEnvio.Viendo && vista().posicionAlla == 2_470_000L }
            assertEquals(listOf("SetAVTransportURI", "Play", "Seek 0:41:10"), tele.pasos.toList()); assertEquals(listOf("pausa"), local.pasos.toList()); assertNull(vista().error)
            assertTrue(pedir(tele.enlace!!, "Range" to "bytes=0-9").body().contentEquals(video.copyOf(10)), "la dirección que recibe sirve"); assertTrue("Una película" in tele.meta!!)
            enUi { alternarPausa() }; esperar("pausa allá") { tele.estado == "PAUSED_PLAYBACK" && vista().enPausaAlla }
            enUi { alternarPausa() }; esperar("sigue allá") { tele.estado == "PLAYING" }
            enUi { saltar(30_000) }; esperar("salta") { tele.posicion == 2_500_000L }
            tele.posicion = 3_000_000; esperar("dice por dónde va") { vista().posicionAlla == 3_000_000L }
            val enlace = tele.enlace!!
            enUi { terminar(seguirAqui = true) }
            esperar("se detiene allá") { tele.estado == "STOPPED" }
            assertEquals(listOf("pausa", "sigue 3000000"), local.pasos.toList()); assertEquals(FaseEnvio.Apagado, vista().fase)
            esperar("ya no se comparte") { runCatching { pedir(enlace).statusCode() }.isFailure }
        }
    }

    @Test fun siNoDejaSaltarLoDiceYSiLaApaganTermina() = TeleFalsa(aceptaSaltar = false).use { tele ->
        conEnvio(tele) { _, _, enUi, vista ->
            enUi { abrir() }; esperar("sale") { vista().pantallas.isNotEmpty() }
            enUi { enviarA("uuid:tele") }; esperar("la ve") { vista().fase == FaseEnvio.Viendo }
            assertTrue("desde el principio" in vista().error!!)
            tele.estado = "STOPPED"; esperar("terminó allá") { vista().fase == FaseEnvio.Apagado }
        }
    }

    @Test fun paraVlcSeComparteYAlPedirlaSePausaAqui() = TeleFalsa().use { tele ->
        conEnvio(tele) { _, local, enUi, vista ->
            enUi { compartir() }
            val v = vista()
            assertEquals(FaseEnvio.Compartiendo, v.fase); assertTrue(v.seAnuncia); assertTrue(local.pasos.isEmpty(), "aquí sigue hasta que la pidan allá")
            assertEquals(v.enlace, leerQr(v.qr!!, v.ladoQr)); assertEquals(v.enlace + ".m3u", v.enlaceDesdeAqui)
            assertEquals(200, pedir(v.enlace!!).statusCode())
            esperar("se pausa aquí") { vista().fase == FaseEnvio.Viendo }
            assertEquals(listOf("pausa"), local.pasos.toList()); assertEquals("127.0.0.1", vista().quien)
            // otra fuente: otra dirección
            local.f = local.f!!.copy(url = local.f!!.url + "2"); enUi { cambioLaPelicula() }
            assertTrue(vista().enlace != v.enlace)
            enUi { terminar(seguirAqui = true) }; assertEquals("sigue null", local.pasos.last(), "donde se quedó: VLC no dice por dónde iba")
        }
    }

    @Test fun soloEnRedesDeCasa() {
        for (a in listOf("192.168.1.5", "10.0.0.3", "172.20.1.1")) assertTrue(RedLocal.esLocal(InetAddress.getByName(a)), a)
        for (a in listOf("8.8.8.8", "172.40.0.1", "169.254.1.1", "0.0.0.0", "127.0.0.1")) assertFalse(RedLocal.esLocal(InetAddress.getByName(a)), a)
        RedLocal.direccion()?.let { assertTrue(it.isSiteLocalAddress) }
    }

    /** Dibuja el trazo del QR y lo lee como un teléfono. */
    private fun leerQr(trazo: String, lado: Int): String {
        val b = Array(lado) { BooleanArray(lado) }
        Regex("""M(\d+) (\d+)h(\d+)""").findAll(trazo).forEach { m -> val (x, y, n) = m.destructured; for (i in 0 until n.toInt()) b[y.toInt()][x.toInt() + i] = true }
        val u = 8; val borde = 4; val l = (lado + borde * 2) * u
        val fuente = object : LuminanceSource(l, l) {
            private fun negro(x: Int, y: Int) = b.getOrNull(y / u - borde)?.getOrNull(x / u - borde) == true
            override fun getRow(y: Int, row: ByteArray?) = ByteArray(l) { if (negro(it, y)) 0 else -1 }
            override fun getMatrix() = ByteArray(l * l) { if (negro(it % l, it / l)) 0 else -1 }
        }
        return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(fuente))).text
    }
}
