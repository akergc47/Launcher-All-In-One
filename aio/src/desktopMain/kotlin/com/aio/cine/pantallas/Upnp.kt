package com.aio.cine.pantallas

import com.sun.net.httpserver.HttpExchange
import org.w3c.dom.Element
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.StandardSocketOptions
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.UUID
import javax.xml.parsers.DocumentBuilderFactory

/*
 * Lo mínimo de UPnP/DLNA para «Enviar a pantalla», en los dos sentidos:
 * - [ServidorMedios]: AIO se anuncia como servidor de medios; VLC (en el Apple TV, en Red local) y otras apps ven «AIO» con la película adentro.
 * - [Pantallas]: busca pantallas que reciben video (teles, consolas) y les dice qué poner.
 */

private const val Grupo = "239.255.255.250"
private const val PuertoSsdp = 1900
internal const val TipoServidor = "urn:schemas-upnp-org:device:MediaServer:1"
internal const val TipoCatalogo = "urn:schemas-upnp-org:service:ContentDirectory:1"
internal const val TipoConexion = "urn:schemas-upnp-org:service:ConnectionManager:1"
internal const val TipoPantalla = "urn:schemas-upnp-org:device:MediaRenderer:1"

internal fun xml(t: String) = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

/** «1:02:45» o «1:02:45.000» de DLNA. */
internal fun horaDlna(ms: Long): String = "%d:%02d:%02d".format(ms / 3_600_000, ms / 60_000 % 60, ms / 1000 % 60)
internal fun msDeHora(t: String?): Long? = Regex("""^(\d+):(\d{2}):(\d{2})""").find(t?.trim() ?: return null)?.destructured?.let { (h, m, s) -> (h.toLong() * 3600 + m.toLong() * 60 + s.toLong()) * 1000 }

/** Los encabezados de un mensaje SSDP, en minúsculas. */
internal fun encabezados(t: String): Map<String, String> = t.lines().drop(1).mapNotNull { l -> l.indexOf(':').takeIf { it > 0 }?.let { l.take(it).trim().lowercase() to l.drop(it + 1).trim() } }.toMap()

/** Un XML que llega de la red: sin DTD ni entidades externas. */
internal fun leerXml(t: String): Element = DocumentBuilderFactory.newInstance().apply {
    setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    isXIncludeAware = false; isExpandEntityReferences = false
}.newDocumentBuilder().parse(t.byteInputStream()).documentElement

internal fun Element.texto(etiqueta: String): String? = getElementsByTagName(etiqueta).let { l -> if (l.length > 0) l.item(0).textContent.trim() else null }

/** La película como la describe UPnP (DIDL-Lite). */
internal fun didl(items: List<String>) =
    """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/" xmlns:sec="http://www.sec.co.kr/">${items.joinToString("")}</DIDL-Lite>"""

internal fun itemDidl(id: String, titulo: String, url: String, tipo: String, duracionMs: Long, subtitulo: String?): String = buildString {
    append("""<item id="$id" parentID="0" restricted="1"><dc:title>${xml(titulo)}</dc:title><upnp:class>object.item.videoItem.movie</upnp:class>""")
    append("""<res protocolInfo="http-get:*:$tipo:${ServidorFlujo.RasgosDlna}"${if (duracionMs > 0) " duration=\"${horaDlna(duracionMs)}.000\"" else ""}>${xml(url)}</res>""")
    // el subtítulo externo: cada receptor lo busca en un lugar distinto
    if (subtitulo != null) append("""<res protocolInfo="http-get:*:text/srt:*">${xml(subtitulo)}</res><sec:CaptionInfoEx sec:type="srt">${xml(subtitulo)}</sec:CaptionInfoEx><sec:CaptionInfo sec:type="srt">${xml(subtitulo)}</sec:CaptionInfo>""")
    append("</item>")
}

/** AIO como servidor de medios de la red local, con lo que tenga [servidor]. Se anuncia mientras esté abierto. */
class ServidorMedios(private val servidor: ServidorFlujo, private val nombre: String = "AIO", private val puertoSsdp: Int = PuertoSsdp) : AutoCloseable {
    private val id = "uuid:" + UUID.nameUUIDFromBytes("aio-${servidor.direccion.hostAddress}".toByteArray())
    private val interfaz: NetworkInterface? = NetworkInterface.getByInetAddress(servidor.direccion)
    private val ubicacion get() = "${servidor.base}/aio/dispositivo.xml"
    private val anuncios = listOf("upnp:rootdevice", id, TipoServidor, TipoCatalogo, TipoConexion)
    @Volatile private var abierto = true
    private var version = 1

    /** null: el puerto de descubrimiento no se pudo abrir (la dirección escrita sigue sirviendo). */
    private val oido: MulticastSocket? = runCatching {
        MulticastSocket(null as java.net.SocketAddress?).apply {
            // Windows ya lo usa (su propio buscador): se comparte
            reuseAddress = true
            runCatching { if (StandardSocketOptions.SO_REUSEPORT in supportedOptions()) setOption(StandardSocketOptions.SO_REUSEPORT, true) }
            bind(InetSocketAddress(puertoSsdp))
            timeToLive = 2
            interfaz?.let { networkInterface = it }
            joinGroup(InetSocketAddress(InetAddress.getByName(Grupo), puertoSsdp), interfaz)
        }
    }.getOrNull()
    val seAnuncia: Boolean get() = oido != null

    init {
        servidor.ruta("/aio/dispositivo.xml") { servidor.texto(it, Xml, descripcion()) }
        servidor.ruta("/aio/catalogo.xml") { servidor.texto(it, Xml, ServicioCatalogo) }
        servidor.ruta("/aio/conexion.xml") { servidor.texto(it, Xml, ServicioConexion) }
        servidor.ruta("/aio/control/catalogo") { catalogo(it) }
        servidor.ruta("/aio/control/conexion") { conexion(it) }
        // quien se suscribe a cambios recibe su número, pero aquí nada cambia mientras se ve
        servidor.ruta("/aio/eventos") { x -> x.responseHeaders.set("SID", "uuid:${UUID.randomUUID()}"); x.responseHeaders.set("TIMEOUT", "Second-1800"); x.sendResponseHeaders(200, -1) }
        if (oido != null) {
            hilo("aio-ssdp") { escuchar(oido) }
            hilo("aio-ssdp-anuncio") { while (abierto) { anunciar("ssdp:alive"); var i = 0; while (abierto && i++ < 120) Thread.sleep(500) } }
        }
    }

    private fun hilo(n: String, f: () -> Unit) { Thread({ runCatching(f) }, n).apply { isDaemon = true }.start() }

    override fun close() {
        if (!abierto) return
        abierto = false
        runCatching { anunciar("ssdp:byebye") }
        runCatching { oido?.close() }
    }

    private fun anunciar(que: String) {
        val s = oido ?: return
        for (n in anuncios) {
            val m = "NOTIFY * HTTP/1.1\r\nHOST: $Grupo:$PuertoSsdp\r\nCACHE-CONTROL: max-age=180\r\nLOCATION: $ubicacion\r\nNT: $n\r\nNTS: $que\r\nSERVER: $Firma\r\nUSN: ${usn(n)}\r\n\r\n".toByteArray()
            runCatching { s.send(DatagramPacket(m, m.size, InetAddress.getByName(Grupo), puertoSsdp)) }
        }
    }

    private fun usn(n: String) = if (n == id) id else "$id::$n"

    private fun escuchar(s: MulticastSocket) {
        val b = ByteArray(4096)
        while (abierto) {
            val p = DatagramPacket(b, b.size)
            try { s.receive(p) } catch (_: Exception) { if (!abierto) return; Thread.sleep(200); continue }
            val t = String(p.data, 0, p.length)
            if (!t.startsWith("M-SEARCH") || !(RedLocal.esLocal(p.address) || p.address.isLoopbackAddress)) continue
            val que = encabezados(t)["st"] ?: continue
            for (n in if (que == "ssdp:all") anuncios else anuncios.filter { it == que }) {
                val r = "HTTP/1.1 200 OK\r\nCACHE-CONTROL: max-age=180\r\nEXT:\r\nLOCATION: $ubicacion\r\nSERVER: $Firma\r\nST: $n\r\nUSN: ${usn(n)}\r\n\r\n".toByteArray()
                runCatching { s.send(DatagramPacket(r, r.size, p.socketAddress)) }
            }
        }
    }

    // ───────────── Descripción y catálogo ─────────────

    private fun descripcion() = """<?xml version="1.0" encoding="utf-8"?>
<root xmlns="urn:schemas-upnp-org:device-1-0" xmlns:dlna="urn:schemas-dlna-org:device-1-0"><specVersion><major>1</major><minor>0</minor></specVersion><device>
<deviceType>$TipoServidor</deviceType><friendlyName>${xml(nombre)}</friendlyName><manufacturer>AIO</manufacturer><modelName>AIO</modelName><modelNumber>1</modelNumber><UDN>$id</UDN><dlna:X_DLNADOC>DMS-1.50</dlna:X_DLNADOC>
<serviceList><service><serviceType>$TipoCatalogo</serviceType><serviceId>urn:upnp-org:serviceId:ContentDirectory</serviceId><SCPDURL>/aio/catalogo.xml</SCPDURL><controlURL>/aio/control/catalogo</controlURL><eventSubURL>/aio/eventos</eventSubURL></service>
<service><serviceType>$TipoConexion</serviceType><serviceId>urn:upnp-org:serviceId:ConnectionManager</serviceId><SCPDURL>/aio/conexion.xml</SCPDURL><controlURL>/aio/control/conexion</controlURL><eventSubURL>/aio/eventos</eventSubURL></service></serviceList></device></root>"""

    /** La película y, si ya ibas a la mitad, otra vez con el lugar donde vas. */
    private fun items(): List<Pair<String, String>> {
        val f = servidor.flujo ?: return emptyList()
        val tipo = ServidorFlujo.tipoDe(f.url)
        return buildList {
            add("1" to itemDidl("1", f.titulo, servidor.enlace, tipo, f.duracionMs, servidor.enlaceSubtitulo))
            if (f.posicionMs > 60_000) add("2" to itemDidl("2", "${f.titulo} · desde ${horaDlna(f.posicionMs)}", servidor.enlaceDesdeAqui, "audio/x-mpegurl", 0, null))
        }
    }

    private fun catalogo(x: HttpExchange) {
        val pedido = x.requestBody.use { it.readNBytes(64 * 1024) }.decodeToString()
        val accion = x.requestHeaders.getFirst("SOAPACTION").orEmpty().trim('"').substringAfter('#')
        val e = runCatching { leerXml(pedido) }.getOrNull()
        when (accion) {
            "Browse" -> {
                val objeto = e?.texto("ObjectID") ?: "0"
                val todos = items()
                val meta = e?.texto("BrowseFlag") == "BrowseMetadata"
                val desde = e?.texto("StartingIndex")?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                val cuantos = e?.texto("RequestedCount")?.toIntOrNull()?.takeIf { it > 0 } ?: 100
                val raiz = """<container id="0" parentID="-1" restricted="1" childCount="${todos.size}"><dc:title>${xml(nombre)}</dc:title><upnp:class>object.container.storageFolder</upnp:class></container>"""
                val (l, total) = when {
                    meta && objeto == "0" -> listOf(raiz) to 1
                    meta -> todos.filter { it.first == objeto }.map { it.second }.let { it to it.size }
                    objeto == "0" -> todos.drop(desde).take(cuantos).map { it.second } to todos.size
                    else -> emptyList<String>() to 0
                }
                if (meta && l.isEmpty()) return falla(x, 701, "No such object")
                responder(x, TipoCatalogo, accion, "<Result>${xml(didl(l))}</Result><NumberReturned>${l.size}</NumberReturned><TotalMatches>$total</TotalMatches><UpdateID>$version</UpdateID>")
            }
            "GetSearchCapabilities" -> responder(x, TipoCatalogo, accion, "<SearchCaps></SearchCaps>")
            "GetSortCapabilities" -> responder(x, TipoCatalogo, accion, "<SortCaps></SortCaps>")
            "GetSystemUpdateID" -> responder(x, TipoCatalogo, accion, "<Id>$version</Id>")
            else -> falla(x, 401, "Invalid Action")
        }
    }

    private fun conexion(x: HttpExchange) {
        x.requestBody.use { it.readNBytes(64 * 1024) }
        when (val accion = x.requestHeaders.getFirst("SOAPACTION").orEmpty().trim('"').substringAfter('#')) {
            "GetProtocolInfo" -> responder(x, TipoConexion, accion, "<Source>http-get:*:video/mp4:*,http-get:*:video/x-matroska:*</Source><Sink></Sink>")
            "GetCurrentConnectionIDs" -> responder(x, TipoConexion, accion, "<ConnectionIDs>0</ConnectionIDs>")
            else -> falla(x, 401, "Invalid Action")
        }
    }

    private fun responder(x: HttpExchange, servicio: String, accion: String, dentro: String) =
        servidor.texto(x, Xml, """<?xml version="1.0" encoding="utf-8"?><s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/"><s:Body><u:${accion}Response xmlns:u="$servicio">$dentro</u:${accion}Response></s:Body></s:Envelope>""")

    private fun falla(x: HttpExchange, codigo: Int, que: String) {
        val b = """<?xml version="1.0"?><s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/"><s:Body><s:Fault><faultcode>s:Client</faultcode><faultstring>UPnPError</faultstring><detail><UPnPError xmlns="urn:schemas-upnp-org:control-1-0"><errorCode>$codigo</errorCode><errorDescription>$que</errorDescription></UPnPError></detail></s:Fault></s:Body></s:Envelope>""".toByteArray()
        x.responseHeaders.set("Content-Type", Xml)
        x.sendResponseHeaders(500, b.size.toLong()); x.responseBody.use { it.write(b) }
    }

    private companion object {
        const val Xml = "text/xml; charset=\"utf-8\""
        const val Firma = "Windows/10 UPnP/1.0 AIO/1"
        private fun arg(n: String, d: String, v: String) = "<argument><name>$n</name><direction>$d</direction><relatedStateVariable>$v</relatedStateVariable></argument>"
        private fun accion(n: String, vararg a: String) = "<action><name>$n</name><argumentList>${a.joinToString("")}</argumentList></action>"
        private fun variable(n: String, t: String, valores: List<String> = emptyList()) = "<stateVariable sendEvents=\"no\"><name>$n</name><dataType>$t</dataType>${if (valores.isEmpty()) "" else valores.joinToString("", "<allowedValueList>", "</allowedValueList>") { "<allowedValue>$it</allowedValue>" }}</stateVariable>"
        private fun scpd(acciones: String, variables: String) = "<?xml version=\"1.0\" encoding=\"utf-8\"?><scpd xmlns=\"urn:schemas-upnp-org:service-1-0\"><specVersion><major>1</major><minor>0</minor></specVersion><actionList>$acciones</actionList><serviceStateTable>$variables</serviceStateTable></scpd>"

        val ServicioCatalogo = scpd(
            accion(
                "Browse", arg("ObjectID", "in", "A_ARG_TYPE_ObjectID"), arg("BrowseFlag", "in", "A_ARG_TYPE_BrowseFlag"), arg("Filter", "in", "A_ARG_TYPE_Filter"), arg("StartingIndex", "in", "A_ARG_TYPE_Index"), arg("RequestedCount", "in", "A_ARG_TYPE_Count"),
                arg("SortCriteria", "in", "A_ARG_TYPE_SortCriteria"), arg("Result", "out", "A_ARG_TYPE_Result"), arg("NumberReturned", "out", "A_ARG_TYPE_Count"), arg("TotalMatches", "out", "A_ARG_TYPE_Count"), arg("UpdateID", "out", "A_ARG_TYPE_UpdateID"),
            ) + accion("GetSearchCapabilities", arg("SearchCaps", "out", "SearchCapabilities")) + accion("GetSortCapabilities", arg("SortCaps", "out", "SortCapabilities")) + accion("GetSystemUpdateID", arg("Id", "out", "SystemUpdateID")),
            variable("A_ARG_TYPE_ObjectID", "string") + variable("A_ARG_TYPE_BrowseFlag", "string", listOf("BrowseMetadata", "BrowseDirectChildren")) + variable("A_ARG_TYPE_Filter", "string") + variable("A_ARG_TYPE_Index", "ui4") + variable("A_ARG_TYPE_Count", "ui4") +
                variable("A_ARG_TYPE_SortCriteria", "string") + variable("A_ARG_TYPE_Result", "string") + variable("A_ARG_TYPE_UpdateID", "ui4") + variable("SearchCapabilities", "string") + variable("SortCapabilities", "string") + variable("SystemUpdateID", "ui4"),
        )
        val ServicioConexion = scpd(
            accion("GetProtocolInfo", arg("Source", "out", "SourceProtocolInfo"), arg("Sink", "out", "SinkProtocolInfo")) + accion("GetCurrentConnectionIDs", arg("ConnectionIDs", "out", "CurrentConnectionIDs")),
            variable("SourceProtocolInfo", "string") + variable("SinkProtocolInfo", "string") + variable("CurrentConnectionIDs", "string"),
        )
    }
}

/** Una pantalla que recibe video. [control]: a dónde se le manda qué poner. */
data class PantallaDlna(val id: String, val nombre: String, val modelo: String, val control: String, val servicio: String)

/** Busca pantallas DLNA en la red local y las maneja. Todo bloquea: fuera de la interfaz. */
class Pantallas(private val direccion: InetAddress, private val destinoSsdp: InetSocketAddress = InetSocketAddress(InetAddress.getByName(Grupo), PuertoSsdp)) {
    private val http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(4)).proxy(HttpClient.Builder.NO_PROXY).build()

    /** Pregunta quién recibe video y espera [ms] a que contesten; [alHallar] conforme aparecen. */
    fun buscar(ms: Long = 4_000, alHallar: (PantallaDlna) -> Unit = {}): List<PantallaDlna> {
        val halladas = LinkedHashMap<String, PantallaDlna>()
        val vistas = HashSet<String>()
        DatagramSocket(InetSocketAddress(direccion, 0)).use { s ->
            s.soTimeout = 300
            val m = "M-SEARCH * HTTP/1.1\r\nHOST: $Grupo:$PuertoSsdp\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: $TipoPantalla\r\nUSER-AGENT: AIO/1 UPnP/1.0\r\n\r\n".toByteArray()
            val fin = System.nanoTime() + ms * 1_000_000
            // los avisos se pierden fácil en el Wi-Fi: se pregunta tres veces
            var preguntas = 0
            val b = ByteArray(4096)
            while (System.nanoTime() < fin) {
                if (preguntas < 3 && System.nanoTime() > fin - ms * 1_000_000 + preguntas * 700_000_000L) { preguntas++; runCatching { s.send(DatagramPacket(m, m.size, destinoSsdp)) } }
                val p = DatagramPacket(b, b.size)
                try { s.receive(p) } catch (_: java.net.SocketTimeoutException) { continue }
                val ubicacion = encabezados(String(p.data, 0, p.length))["location"] ?: continue
                // solo se le pregunta a quien contestó, y si es de la casa
                if (!vistas.add(ubicacion) || runCatching { InetAddress.getByName(URI(ubicacion).host) }.getOrNull() != p.address) continue
                runCatching { describir(ubicacion) }.getOrNull()?.let { if (halladas.putIfAbsent(it.id, it) == null) alHallar(it) }
            }
        }
        return halladas.values.toList()
    }

    internal fun describir(ubicacion: String): PantallaDlna? {
        val r = http.send(HttpRequest.newBuilder(URI(ubicacion)).timeout(Duration.ofSeconds(5)).build(), HttpResponse.BodyHandlers.ofString())
        val e = leerXml(r.body())
        val servicios = e.getElementsByTagName("service")
        val av = (0 until servicios.length).map { servicios.item(it) as Element }.firstOrNull { it.texto("serviceType")?.contains(":AVTransport:") == true } ?: return null
        val base = e.texto("URLBase")?.takeIf { it.isNotBlank() } ?: ubicacion
        return PantallaDlna(e.texto("UDN") ?: ubicacion, e.texto("friendlyName") ?: "Pantalla", e.texto("modelName").orEmpty(), URI(base).resolve(av.texto("controlURL") ?: return null).toString(), av.texto("serviceType")!!)
    }

    private fun accion(p: PantallaDlna, nombre: String, vararg args: Pair<String, String>): Element {
        val cuerpo = """<?xml version="1.0" encoding="utf-8"?><s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/"><s:Body><u:$nombre xmlns:u="${p.servicio}"><InstanceID>0</InstanceID>${args.joinToString("") { (k, v) -> "<$k>${xml(v)}</$k>" }}</u:$nombre></s:Body></s:Envelope>"""
        val r = http.send(
            HttpRequest.newBuilder(URI(p.control)).timeout(Duration.ofSeconds(10)).header("Content-Type", "text/xml; charset=\"utf-8\"").header("SOAPACTION", "\"${p.servicio}#$nombre\"").POST(HttpRequest.BodyPublishers.ofString(cuerpo)).build(),
            HttpResponse.BodyHandlers.ofString(),
        )
        if (r.statusCode() != 200) throw java.io.IOException("${p.nombre} no aceptó «$nombre» (${runCatching { leerXml(r.body()).texto("errorDescription") }.getOrNull() ?: r.statusCode()})")
        return leerXml(r.body())
    }

    /** Pone [f] (que ya da [servidor]) en [p] y, si se puede, desde donde ibas. Devuelve si empezó en ese lugar. */
    fun poner(p: PantallaDlna, servidor: ServidorFlujo, f: FlujoCompartido): Boolean {
        accion(p, "SetAVTransportURI", "CurrentURI" to servidor.enlace, "CurrentURIMetaData" to didl(listOf(itemDidl("1", f.titulo, servidor.enlace, ServidorFlujo.tipoDe(f.url), f.duracionMs, servidor.enlaceSubtitulo))))
        accion(p, "Play", "Speed" to "1")
        if (f.posicionMs < 5_000) return true
        // casi todas aceptan adelantar solo cuando ya están reproduciendo
        var i = 0
        while (i++ < 20 && estado(p) != "PLAYING") Thread.sleep(300)
        return runCatching { accion(p, "Seek", "Unit" to "REL_TIME", "Target" to horaDlna(f.posicionMs)) }.isSuccess
    }

    fun pausar(p: PantallaDlna) { accion(p, "Pause") }
    fun seguir(p: PantallaDlna) { accion(p, "Play", "Speed" to "1") }
    fun detener(p: PantallaDlna) { accion(p, "Stop") }
    fun irA(p: PantallaDlna, ms: Long) { accion(p, "Seek", "Unit" to "REL_TIME", "Target" to horaDlna(ms)) }
    /** PLAYING, PAUSED_PLAYBACK, STOPPED…; null: no contesta. */
    fun estado(p: PantallaDlna): String? = runCatching { accion(p, "GetTransportInfo").texto("CurrentTransportState") }.getOrNull()
    /** Por dónde va; null: no lo dice. */
    fun posicion(p: PantallaDlna): Long? = runCatching { msDeHora(accion(p, "GetPositionInfo").texto("RelTime")) }.getOrNull()
}
