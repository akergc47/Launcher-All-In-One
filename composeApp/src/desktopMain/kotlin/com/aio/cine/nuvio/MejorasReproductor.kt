package com.aio.cine.nuvio

import com.aio.cine.pantallas.EnviarAPantalla
import com.aio.cine.pantallas.FlujoCompartido
import com.aio.cine.pantallas.ReproductorLocal
import com.aio.cine.pantallas.SubtituloCompartido
import com.aio.cine.pantallas.VistaEnvio
import com.aio.cine.reproductor.AspectoVideo
import com.aio.cine.reproductor.DatosReproductor
import com.aio.cine.reproductor.EstiloSubtitulos
import com.aio.cine.reproductor.FiltrosSonido
import com.aio.cine.reproductor.LugarSecundario
import com.aio.cine.reproductor.PreferenciasReproductor
import com.aio.cine.reproductor.RecorteAutomatico
import com.aio.reproduccion.DisponibleLossless
import com.aio.reproduccion.LosslessCine
import com.aio.reproduccion.LosslessScaling
import com.aio.sistema.FrecuenciaPantalla
import com.aio.video.CuadrosVideo
import com.nuvio.app.features.debrid.DirectDebridPlayableResult
import com.nuvio.app.features.debrid.DirectDebridPlaybackResolver
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.PlayerStreamsRepository
import com.nuvio.app.features.player.SubtitleStyleState
import com.nuvio.app.features.player.subtitleOutlineWidthRange
import com.nuvio.app.features.player.toStorageHexString
import com.nuvio.app.features.streams.StreamItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArrayBuilder
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO

/** «No hay subtítulos en español»: lo que se dice una vez al empezar sin ellos. */
internal fun sinSubtitulos(codigo: String): String =
    "No hay subtítulos en ${if (codigo.equals("es-419", true)) "español" else com.aio.cine.reproductor.nombreCorto(codigo).lowercase(Locale.ROOT)}"

/**
 * Lo que el reproductor de Cine tiene además de lo de Nuvio, hecho sobre mpv: el retardo y la amplificación del sonido,
 * reducir los sonidos fuertes, realzar el diálogo, el audio de otra fuente, la salida de audio, el subtítulo secundario,
 * los estilos de subtítulos con nombre, el recorte automático, las miniaturas de la barra y de los capítulos, los datos
 * técnicos y la frecuencia del monitor. Uno por reproductor abierto; todo menos hablar con mpv corre en el hilo de la
 * interfaz ([alcance]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class MejorasReproductor(
    private val alcance: CoroutineScope,
    private val preferencias: PreferenciasReproductor,
    private val aviso: (String) -> Unit,
    rutaLibreria: () -> String?,
    /** El atajo de Lossless Scaling (Configuración › Juegos › Mientras juegas). */
    private val atajoLossless: () -> String = { "ctrl+alt+s" },
    private val lossless: LosslessCine? = null,
) {
    /** mpv puede tardar en contestar: nunca en el hilo de la interfaz, y en orden. */
    private val mpv: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val carpeta = File(System.getProperty("java.io.tmpdir"), "aio-reproductor-${ProcessHandle.current().pid()}-${System.nanoTime().toString(36)}")
    private val cuadros = CuadrosVideo(rutaLibreria, File(carpeta, "cuadros"))
    private val control get() = ReproductorAio.control
    private val d get() = preferencias.datos

    // ───── Lo de esta película ─────
    private var retardo = 0
    private var salida = "auto"
    private var salidas: List<Pair<String, String>> = emptyList()
    private var audioExterno: AudioExterno? = null
    private var secundario: Secundario? = null
    private var recortando = false
    /** Esta fuente da miniaturas (la página pone su recuadro solo si es cierto). */
    private var miniaturas = false
    private var fuenteVista: String? = null
    private val respuesta = AtomicInteger(1)
    private val esperando = HashMap<Int, (Boolean) -> Unit>()
    private var trabajoInfo: Job? = null
    private var trabajoSubtitulos: Job? = null
    private val descargas = ArrayDeque<Double>()

    init {
        ReproductorAio.aspecto = { d.aspecto }
        com.nuvio.app.features.player.OwnSubtitleLanguages.showAll = d.todosLosIdiomas
        aplicarIdiomas()
        com.nuvio.app.features.player.OwnSubtitleLanguages.onMissing = { codigo -> avisar(sinSubtitulos(EleccionNuvio.idiomaDe(codigo) ?: codigo)) }
    }

    private class AudioExterno(val nombre: String, val estado: String)
    private class Secundario(val interno: Int?, val url: String?, val idioma: String, val titulo: String)

    // ───── Lossless Scaling y Enviar a pantalla ─────
    /** Uno por película: el botón solo sale en Windows. */
    private var trabajoLossless: Job? = null
    /** El dibujo tuyo para su botón, si lo pusiste (Iconos/lossless.png o .svg en los datos de AIO). */
    private val iconoLossless: String? by lazy { com.aio.reproduccion.LosslessScaling.iconoPropio() }
    private val envio = EnviarAPantalla(alcance, object : ReproductorLocal {
        override fun flujo(): FlujoCompartido? {
            val c = control ?: return null
            val (url, cabeceras) = c.fuenteAio ?: return null
            val v = c.snapshot().takeIf { it.durationMs > 0 } ?: return null
            val s = c.controlesAio.subtitleOptionItems.firstOrNull { it.isSelected && it.kind == "addon" && it.url.isNotBlank() }
            val titulo = listOf(c.controlesAio.title, c.controlesAio.episodeText).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Película" }
            return FlujoCompartido(
                titulo, url, cabeceras.mapNotNull { l -> l.indexOf(':').takeIf { it > 0 }?.let { l.take(it).trim() to l.drop(it + 1).trim() } }.toMap(),
                v.durationMs, v.positionMs, s?.let { SubtituloCompartido(it.url, it.languageKey) },
            )
        }
        override fun pausar() { control?.pause() }
        override fun seguir(ms: Long?) { control?.let { c -> ms?.let(c::seekTo); c.play() } }
    }, alCambiar = { v -> ReproductorAio.mensaje(mensajeEnvio(v)) })

    private fun vigilarLossless() {
        val l = lossless ?: return
        if (!LosslessScaling.compatible) return
        trabajoLossless?.cancel()
        trabajoLossless = alcance.launch {
            // buscar el programa mira muchas carpetas: una vez por película
            val instalado = withContext(Dispatchers.IO) { runCatching { LosslessScaling.instalado() }.getOrDefault(false) }
            while (isActive) {
                val abierto = withContext(Dispatchers.IO) { LosslessScaling.abierto() }
                val antes = l.disponible to l.activo
                l.revisar(if (abierto) DisponibleLossless.Abierto else if (instalado) DisponibleLossless.Cerrado else DisponibleLossless.NoInstalado)
                if (antes != l.disponible to l.activo) ReproductorAio.refrescar()
                delay(4_000)
            }
        }
    }

    private fun alternarLossless() {
        val l = lossless ?: return
        alcance.launch {
            // «Abriendo…» se ve mientras tanto
            val vista = launch { delay(150); ReproductorAio.refrescar() }
            val error = l.alternar(atajoLossless())
            vista.cancel()
            avisar(error ?: if (l.activo) "Lossless Scaling activado" else if (l.abriendo) "Lossless Scaling se está abriendo…" else "Lossless Scaling desactivado")
            ReproductorAio.refrescar()
        }
    }

    private fun enMpv(f: (com.nuvio.app.features.player.desktop.NativePlayerController) -> Unit) {
        val c = control ?: return
        alcance.launch { withContext(mpv) { f(c) } }
    }

    private fun comando(vararg partes: String, alTerminar: (Boolean) -> Unit) {
        val c = control ?: return alTerminar(false)
        val id = respuesta.getAndIncrement()
        esperando[id] = alTerminar
        alcance.launch { withContext(mpv) { c.comandoAio(id, *partes) } }
    }

    // ───── Empezar y terminar ─────

    /** Hay un motor de video nuevo (al abrir y al cambiar de fuente): se le pone todo otra vez. */
    fun alCrearse() {
        val fuente = control?.fuenteAio
        val nueva = fuente?.first != fuenteVista
        fuenteVista = fuente?.first
        esperando.clear()
        descargas.clear()
        if (nueva) audioExterno = null
        // las fuentes locales de P2P y Usenet se descargan según lo que se ve: pedirles otra parte las frenaría
        miniaturas = fuente != null && !fuente.first.contains(Regex("""^https?://(127\.0\.0\.1|localhost|\[::1])""", RegexOption.IGNORE_CASE))
        if (miniaturas && fuente != null) cuadros.poner(fuente.first, fuente.second)
        retardo = d.retardoDe(salida)
        filtros = null
        enMpv { c ->
            c.ponerAio("screenshot-jpeg-quality", "70")
            c.ponerAio("screenshot-high-bit-depth", "no")
            if (salida != "auto") c.ponerAio("audio-device", salida)
        }
        aplicarSonido()
        aplicarRetardo()
        if (trabajoLossless == null) vigilarLossless()
        if (nueva && envio.activo) alcance.launch { var i = 0; while (isActive && !ReproductorAio.hayImagen() && i++ < 120) delay(500); envio.cambioLaPelicula() }
        alcance.launch {
            // la película ya abrió: las salidas de audio, el recorte, el monitor y el subtítulo secundario
            var intentos = 0
            while (isActive && !ReproductorAio.hayImagen() && intentos++ < 240) delay(500)
            leerSalidas()
            if (d.aspecto != AspectoVideo.Automatica) { avisarAspecto(); if (d.aspecto.buscaFranjas) recortar() }
            secundario?.let { ponerSecundario(it) }
            if (d.igualarFrecuencia) igualarFrecuencia()
        }
    }

    /** Algo de lo guardado cambió, también desde Configuración › Cine (con la película en la ventanita). */
    fun alCambiarPreferencias() { aplicarSonido(); aplicarIdiomas() }

    fun cerrar() {
        ReproductorAio.aspecto = { null }
        com.nuvio.app.features.player.OwnSubtitleLanguages.onMissing = null
        trabajoInfo?.cancel()
        trabajoLossless?.cancel()
        envio.cerrar()
        cuadros.cerrar()
        esperando.clear()
        // el monitor vuelve a su frecuencia; el cambio tarda un instante: no en el hilo de la interfaz
        Thread({ FrecuenciaPantalla.restaurar(); Thread.sleep(1500); carpeta.deleteRecursively() }, "aio-reproductor-cerrar").apply { isDaemon = true }.start()
        alcance.coroutineContext[Job]?.cancelChildren()
    }

    private suspend fun igualarFrecuencia() {
        val c = control ?: return
        val hz = withContext(mpv) {
            val fps = c.propiedadAio("container-fps").toDoubleOrNull() ?: return@withContext null
            c.ventanaAio()?.let { FrecuenciaPantalla.igualar(com.sun.jna.Pointer(it), fps) }
        }
        if (hz != null) avisar("Monitor a $hz Hz")
    }

    // ───── Lo que la página pide ─────

    /** true si era de aquí. */
    fun evento(tipo: String, texto: String, valor: Double): Boolean {
        val n = valor.toInt()
        val si = valor >= 0.5
        when (tipo) {
            "mpvReply", "mpvReplyError" -> esperando.remove(n)?.invoke(tipo == "mpvReply")
            "aioSonido" -> when (n) { 1 -> com.aio.ui.SonidosNavegacion.elegir(); 2 -> com.aio.ui.SonidosNavegacion.atras(); else -> com.aio.ui.SonidosNavegacion.mover() }
            "aioControles" -> subirSubtitulos(n)
            "aioLossless" -> alternarLossless()
            "aioCastAbrir" -> { ReproductorAio.mensaje(mensajeEnvio(envio.vista)); if (!envio.activo) envio.abrir() }
            "aioCastBuscar" -> envio.abrir()
            "aioCastVlc" -> envio.compartir()
            "aioCastA" -> envio.enviarA(texto)
            "aioCastPausa" -> envio.alternarPausa()
            "aioCastSaltar" -> envio.saltar(valor.toLong())
            "aioCastFin" -> envio.terminar(seguirAqui = si)
            "aioCastCopiar" -> envio.vista.enlace?.let { runCatching { java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(it), null) } }
            "aioFondo" -> capturarFondo()
            "aioVista" -> if (d.vistaPrevia) cuadros.pedir("vista", valor.toLong(), 0) { f -> llego("vista", valor.toLong(), f) }
            "aioVistaFin" -> cuadros.olvidar("vista")
            "aioCapitulos" -> if (d.vistaPrevia) control?.controlesAio?.chapters.orEmpty().forEachIndexed { i, cap ->
                // un poco después de que empieza: el primer cuadro suele ser negro
                cuadros.pedir("capitulo-$i", cap.startMs + 4_000, 2 + kotlin.math.abs(i - n)) { f -> llego("capitulo", i.toLong(), f) }
            }
            "aioAspecto" -> ponerAspecto(AspectoVideo.de(n))
            "aioRetardo" -> { retardo = n.coerceIn(-DatosReproductor.RetardoMaximo, DatosReproductor.RetardoMaximo); preferencias.cambiar { it.conRetardo(retardo, salida) }; aplicarRetardo(); ReproductorAio.refrescar() }
            "aioGanancia" -> preferencias.cambiar { it.copy(ganancia = n.coerceIn(0, DatosReproductor.GananciaMaxima)) }
            "aioSuave" -> preferencias.cambiar { it.copy(suave = si) }
            "aioDialogo" -> preferencias.cambiar { it.copy(dialogo = n.coerceIn(0, 2)) }
            "aioRecordarAudio" -> preferencias.cambiar { it.copy(recordarAudio = si).conRetardo(retardo, salida) }
            "aioPorDispositivo" -> preferencias.cambiar { it.copy(porDispositivo = si, recordarAudio = it.recordarAudio || si).conRetardo(retardo, salida) }
            "aioSalida" -> salidas.getOrNull(n)?.let { elegirSalida(it.first) }
            "aioPaso" -> preferencias.cambiar { it.copy(paso = n.takeIf { p -> p in DatosReproductor.Pasos } ?: it.paso) }
            "aioOpcion" -> cambiarOpcion(texto, si)
            "aioEstilo" -> d.estilos.firstOrNull { it.id == texto }?.let(::usarEstilo)
            "aioEstiloSiguiente" -> preferencias.siguienteEstilo(estiloActual())?.let(::usarEstilo)
            "aioEstiloGuardar" -> avisar("Estilo guardado: ${preferencias.guardarEstilo(estiloActual(), texto).nombre}")
            "aioEstiloNombre" -> { preferencias.renombrarEstilo(texto.substringBefore('|'), texto.substringAfter('|')); avisar("Estilo renombrado") }
            "aioEstiloBorrar" -> { val e = d.estilos.firstOrNull { it.id == texto }; preferencias.borrarEstilo(texto); e?.let { avisar("Estilo eliminado: ${it.nombre}") } }
            "aioTodosIdiomas" -> { com.nuvio.app.features.player.OwnSubtitleLanguages.showAll = si; ReproductorAio.refrescar() }
            "aioSecundario" -> elegirSecundario(texto, n)
            "aioSecundarioLugar" -> { preferencias.cambiar { it.copy(lugarSecundario = LugarSecundario.entries.getOrElse(n) { LugarSecundario.Arriba }) }; aplicarLugarSecundario() }
            "aioAudioFuente" -> usarAudioDe(n)
            "aioAudioFuenteQuitar" -> quitarAudioExterno()
            "aioInfo" -> verInfo(si)
            "aioGrosor" -> ponerEstilo(estilo.let { it.copy(outlineWidth = (it.outlineWidth + n).coerceIn(subtitleOutlineWidthRange)) })
            else -> return false
        }
        return true
    }

    private fun cambiarOpcion(cual: String, si: Boolean) {
        when (cual) {
            "horaFin" -> preferencias.cambiar { it.copy(horaFin = si) }
            "horaActual" -> preferencias.cambiar { it.copy(horaActual = si) }
            "vistaPrevia" -> preferencias.cambiar { it.copy(vistaPrevia = si) }
            "segmentos" -> preferencias.cambiar { it.copy(segmentosEnBarra = si) }
            "datosEncima" -> preferencias.cambiar { it.copy(datosEncima = si) }
            "mantenerAcelera" -> preferencias.cambiar { it.copy(mantenerAcelera = si) }
            "gestosMouse" -> preferencias.cambiar { it.copy(gestosMouse = si) }
            "estadoCarga" -> PlayerSettingsRepository.setShowPlayerLoadingStatus(si)
            "acelerar" -> PlayerSettingsRepository.setHoldToSpeedEnabled(si)
        }
        ReproductorAio.refrescar()
    }

    private fun avisar(t: String) = ReproductorAio.mensaje(buildJsonObject { put("t", "aviso"); put("texto", t) })

    // ───── Imágenes ─────

    private fun llego(que: String, id: Long, f: File?) {
        if (f == null && que == "vista") return
        alcance.launch { ReproductorAio.mensaje(buildJsonObject { put("t", que); put("id", id); put("src", f?.toURI()?.toASCIIString().orEmpty()) }) }
    }

    private var numeroFondo = 0

    /** El cuadro que se está viendo, para el vidrio de los paneles (la página no puede desenfocar el video de atrás). */
    private fun capturarFondo() {
        carpeta.mkdirs()
        val f = File(carpeta, "fondo-${numeroFondo++}.jpg")
        comando("screenshot-to-file", f.absolutePath, "window") { bien ->
            ReproductorAio.mensaje(buildJsonObject { put("t", "fondo"); put("src", if (bien) f.toURI().toASCIIString() else "") })
            // los anteriores ya no se usan
            File(carpeta, "fondo-${numeroFondo - 4}.jpg").delete()
        }
    }

    // ───── Imagen ─────

    private fun ponerAspecto(a: AspectoVideo) {
        preferencias.cambiar { it.copy(aspecto = a) }
        enMpv { it.ponerAio("video-crop", "") }
        control?.aplicarAspecto()
        avisarAspecto()
        if (a.buscaFranjas) recortar()
        ReproductorAio.refrescar()
    }

    /** Dice cuál quedó puesta (y si con este video no puede cambiar nada). */
    private fun avisarAspecto() {
        val a = d.aspecto
        alcance.launch {
            val c = control
            val (video, pantalla) = withContext(mpv) {
                fun n(p: String) = c?.propiedadAio(p)?.toDoubleOrNull()?.takeIf { it > 0 }
                // sin video-params/par: con una forma impuesta ya trae la nueva
                val video = n("video-dec-params/w")?.let { w -> n("video-dec-params/h")?.let { h -> w / h * (n("video-dec-params/par") ?: 1.0) } }
                video to n("osd-width")?.let { w -> n("osd-height")?.let { h -> w / h } }
            }
            if (d.aspecto == a) avisar(a.aviso(video, pantalla))
        }
    }

    /** Un cuadro de lo que se está viendo, tal como viene en el video (sin pedirle nada más a la fuente). */
    private suspend fun cuadroActual(i: Int): File? {
        carpeta.mkdirs()
        val f = File(carpeta, "franjas-$i.jpg")
        val listo = kotlinx.coroutines.CompletableDeferred<Boolean>()
        comando("screenshot-to-file", f.absolutePath, "video") { listo.complete(it) }
        return f.takeIf { kotlinx.coroutines.withTimeoutOrNull(3_000) { listo.await() } == true }
    }

    /**
     * Busca las franjas negras que vienen dibujadas en el video y las recorta (`video-crop` de mpv): en seis momentos de la
     * película o, con las fuentes que se descargan según se ven (P2P y Usenet), en lo que se va viendo.
     */
    private fun recortar() {
        if (recortando) return
        recortando = true
        alcance.launch {
            val c = control
            val a = d.aspecto
            val (ancho, alto, ms) = withContext(mpv) {
                Triple(c?.propiedadAio("video-params/w")?.toIntOrNull() ?: 0, c?.propiedadAio("video-params/h")?.toIntOrNull() ?: 0, ((c?.propiedadAio("duration")?.toDoubleOrNull() ?: 0.0) * 1000).toLong())
            }
            val fotos = if (miniaturas) {
                val momentos = listOf(0.12, 0.27, 0.41, 0.55, 0.68, 0.81)
                val llegados = kotlinx.coroutines.channels.Channel<File?>(momentos.size)
                momentos.forEachIndexed { i, p -> cuadros.pedir("recorte-$i", (ms * p).toLong(), 1) { llegados.trySend(it) } }
                momentos.mapNotNull { kotlinx.coroutines.withTimeoutOrNull(12_000) { llegados.receive() } }
            } else (0 until 4).mapNotNull { i -> if (i > 0) delay(2_500); if (control === c && d.aspecto == a) cuadroActual(i) else null }
            val r = withContext(Dispatchers.IO) { RecorteAutomatico.calcular(fotos.mapNotNull { runCatching { ImageIO.read(it) }.getOrNull() }, ancho, alto) }
            recortando = false
            // se cambió de película o de opción mientras tanto
            if (control !== c) return@launch
            if (d.aspecto != a) { if (d.aspecto.buscaFranjas) recortar(); return@launch }
            when {
                r != null -> withContext(mpv) { c?.ponerAio("video-crop", r.mpv) }
                a == AspectoVideo.QuitarFranjas -> avisar(if (fotos.size < 2) "No se pudieron buscar las franjas negras en esta fuente" else "Este video no tiene franjas negras dibujadas")
            }
        }
    }

    // ───── Sonido ─────

    private var filtros: String? = null

    private fun aplicarSonido() {
        val af = FiltrosSonido.cadena(d.suave, d.dialogo, d.ganancia)
        ReproductorAio.refrescar()
        if (af == filtros) return
        filtros = af
        enMpv { it.ponerAio("af", af) }
    }

    private fun aplicarRetardo() = String.format(Locale.ROOT, "%.3f", retardo / 1000.0).let { v -> enMpv { it.ponerAio("audio-delay", v) } }

    private suspend fun leerSalidas() {
        val c = control ?: return
        val (lista, actual) = withContext(mpv) { c.propiedadAio("audio-device-list") to c.propiedadAio("audio-device") }
        salidas = runCatching {
            Json.parseToJsonElement(lista).jsonArray.map { x -> x.jsonObject.let { it.getValue("name").jsonPrimitive.content to it.getValue("description").jsonPrimitive.content } }
        }.getOrDefault(emptyList())
            // en Windows, wasapi es la buena; las demás (openal, sdl) repiten los mismos aparatos
            .filter { (n, _) -> n == "auto" || n.substringBefore('/') == (salidaPrincipal(lista) ?: n.substringBefore('/')) }
            .map { (n, t) -> n to if (n == "auto") "Predeterminada del sistema" else t.substringBefore(" (wasapi)") }
        salida = actual.ifEmpty { "auto" }
        ReproductorAio.refrescar()
    }

    private fun salidaPrincipal(lista: String): String? = listOf("wasapi", "pipewire", "pulse", "alsa", "coreaudio").firstOrNull { "\"$it/" in lista }

    private fun elegirSalida(id: String) {
        salida = id
        retardo = d.retardoDe(id).takeIf { d.recordarAudio && d.porDispositivo } ?: retardo
        enMpv { it.ponerAio("audio-device", id) }
        aplicarRetardo()
        ReproductorAio.refrescar()
    }

    /** Suma las pistas de audio de otra fuente (la que está en [i] de la lista de fuentes) a la película que se ve. */
    private fun usarAudioDe(i: Int) {
        val s = PlayerStreamsRepository.sourceState.value.groups.flatMap { it.streams }.getOrNull(i) ?: return
        val nombre = s.streamLabel.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: s.addonName
        audioExterno = AudioExterno(nombre, "buscando")
        ReproductorAio.refrescar()
        alcance.launch {
            val listo = resolver(s)
            val url = listo?.playableDirectUrl
            if (url == null || s.isTorrentStream && listo === s) {
                audioExterno = null
                avisar("El audio de esa fuente no se puede usar aquí")
                ReproductorAio.refrescar()
                return@launch
            }
            quitarPistasExternas()
            comando("audio-add", url, "select", "AIO") { bien ->
                audioExterno = if (bien) AudioExterno(nombre, "activo") else null
                avisar(if (bien) "Audio de $nombre. Si no va a tiempo, muévelo con Retardo de audio." else "No se pudo abrir el audio de esa fuente")
                ReproductorAio.refrescar()
            }
        }
    }

    private suspend fun resolver(s: StreamItem): StreamItem? {
        if (!DirectDebridPlaybackResolver.shouldResolveToPlayableStream(s)) return s
        val ep = control?.controlesAio?.episodeItems?.firstOrNull { it.isCurrent }
        return (runCatching { DirectDebridPlaybackResolver.resolveToPlayableStream(s, ep?.season, ep?.episode) }.getOrNull() as? DirectDebridPlayableResult.Success)?.stream
    }

    private suspend fun quitarPistasExternas() = withContext(mpv) {
        val c = control ?: return@withContext
        val total = c.propiedadAio("track-list/count").toIntOrNull() ?: 0
        (total - 1 downTo 0).filter { c.propiedadAio("track-list/$it/type") == "audio" && c.propiedadAio("track-list/$it/external") == "yes" }
            .forEach { c.comandoAio(0, "audio-remove", c.propiedadAio("track-list/$it/id")) }
    }

    private fun quitarAudioExterno() {
        audioExterno = null
        alcance.launch { quitarPistasExternas(); withContext(mpv) { control?.ponerAio("aid", "auto") } }
        ReproductorAio.refrescar()
    }

    // ───── Subtítulos ─────

    /** Nuvio guarda aparte el estilo de los subtítulos ASS: se cambia el que se está viendo. */
    private val estiloDeAss get() = control?.controlesAio?.showCustomSubtitleStyleToggle == true
    private val estilo: SubtitleStyleState get() = PlayerSettingsRepository.uiState.value.let { if (estiloDeAss) it.assSubtitleStyle else it.subtitleStyle }
    private fun ponerEstilo(e: SubtitleStyleState) = if (estiloDeAss) PlayerSettingsRepository.setAssSubtitleStyle(e) else PlayerSettingsRepository.setSubtitleStyle(e)

    private fun estiloActual(): EstiloSubtitulos = estilo.comoEstilo()

    private fun usarEstilo(e: EstiloSubtitulos) {
        preferencias.elegirEstilo(e.id)
        ponerEstilo(estilo.conEstilo(e))
        avisar("Estilo: ${e.nombre}")
        ReproductorAio.refrescar()
    }

    /** El estilo de los subtítulos cambió desde el panel: el estilo guardado en uso cambia con él. */
    fun alCambiarEstilo() {
        preferencias.actualizarElegido(estiloActual())
        ReproductorAio.refrescar()
        // Nuvio pone la altura del estilo: si los controles están a la vista, los subtítulos siguen arriba de ellos
        if (nivelSubtitulos > 0) alcance.launch { delay(200); withContext(mpv) { control?.ponerAio("sub-pos", alturaSubtitulos(nivelSubtitulos).toString()) } }
    }

    /**
     * Con los controles a la vista los subtítulos suben para no quedar debajo ([nivel] 1) y con el panel de abajo suben más (2).
     * El video y la letra no se tocan: solo `sub-pos`.
     */
    private var nivelSubtitulos = 0
    private fun subirSubtitulos(nivel: Int) {
        val desde = alturaSubtitulos(nivelSubtitulos)
        nivelSubtitulos = nivel
        val hasta = alturaSubtitulos(nivel)
        trabajoSubtitulos?.cancel()
        if (desde == hasta) return
        trabajoSubtitulos = alcance.launch {
            val pasos = 6
            for (i in 1..pasos) {
                val t = i / pasos.toDouble()
                val y = desde + (hasta - desde) * (1 - (1 - t) * (1 - t))
                withContext(mpv) { control?.ponerAio("sub-pos", Math.round(y).toString()) }
                delay(24)
            }
        }
    }

    private fun alturaSubtitulos(nivel: Int): Int {
        val base = (100 - estilo.bottomOffset / 2).coerceIn(0, 150)
        return when (nivel) { 0 -> base; 1 -> minOf(base, 80); else -> minOf(base, 60) }
    }

    private fun elegirSecundario(que: String, i: Int) {
        val nuevo = when (que) {
            "interno" -> control?.getSubtitleTracks()?.firstOrNull { it.index == i }?.let { Secundario(it.id.toIntOrNull(), null, it.language.orEmpty(), it.label) }
            "externo" -> control?.controlesAio?.subtitleOptionItems?.firstOrNull { it.kind == "addon" && it.index == i }?.let { Secundario(null, it.url, it.languageKey, it.title) }
            else -> null
        }
        secundario = nuevo
        if (nuevo == null) enMpv { it.ponerAio("secondary-sid", "no") } else ponerSecundario(nuevo)
        ReproductorAio.refrescar()
    }

    private fun ponerSecundario(s: Secundario) {
        aplicarLugarSecundario()
        if (s.interno != null) { enMpv { it.ponerAio("secondary-sid", s.interno.toString()) }; return }
        val url = s.url ?: return
        comando("sub-add", url, "auto", TituloSecundario) { bien ->
            if (!bien) { secundario = null; avisar("No se pudo abrir el subtítulo secundario"); ReproductorAio.refrescar() } else enMpv { c -> idSecundario(c)?.let { c.ponerAio("secondary-sid", it) } }
        }
    }

    private fun idSecundario(c: com.nuvio.app.features.player.desktop.NativePlayerController): String? {
        val total = c.propiedadAio("track-list/count").toIntOrNull() ?: return null
        return (total - 1 downTo 0).firstOrNull { c.propiedadAio("track-list/$it/type") == "sub" && c.propiedadAio("track-list/$it/title") == TituloSecundario }?.let { c.propiedadAio("track-list/$it/id") }
    }

    /** Nuvio quita todos los subtítulos externos al cambiar el principal: el secundario se vuelve a poner. */
    fun revisarSecundario() {
        val s = secundario ?: return
        if (s.url == null) return
        alcance.launch {
            delay(900)
            val c = control ?: return@launch
            if (secundario === s && withContext(mpv) { idSecundario(c) } == null) ponerSecundario(s)
        }
    }

    private fun aplicarLugarSecundario() {
        val pos = if (d.lugarSecundario == LugarSecundario.Arriba) 0 else (alturaSubtitulos(0) - 12).coerceAtLeast(0)
        enMpv { it.ponerAio("secondary-sub-pos", pos.toString()) }
        ReproductorAio.refrescar()
    }

    // ───── Datos técnicos ─────

    /** Mientras se ve «Info» (o los datos encima del video) la página recibe los datos cada segundo. */
    private fun verInfo(si: Boolean) {
        trabajoInfo?.cancel()
        if (!si) return
        trabajoInfo = alcance.launch {
            while (isActive) {
                val c = control
                if (c != null) ReproductorAio.mensaje(withContext(mpv) { info(c) })
                delay(1000)
            }
        }
    }

    private fun info(c: com.nuvio.app.features.player.desktop.NativePlayerController) = buildJsonObject {
        fun p(n: String) = c.propiedadAio(n).trim()
        fun mbps(n: String) = p(n).toDoubleOrNull()?.takeIf { it > 0 }?.let { if (it >= 1_000_000) String.format(Locale.ROOT, "%.1f Mbps", it / 1e6) else "${Math.round(it / 1000)} kbps" }
        val bajada = (p("cache-speed").toDoubleOrNull() ?: 0.0) * 8 / 1e6
        descargas.addLast(bajada)
        while (descargas.size > 60) descargas.removeFirst()
        val hw = p("hwdec-current").takeIf { it.isNotEmpty() && it != "no" }
        put("t", "info")
        putJsonArray("motor") {
            fila("Motor", "mpv")
            fila("Versión", p("mpv-version").removePrefix("mpv ").substringBefore("-g").take(18))
            fila("Descarga", if (bajada > 0.05) String.format(Locale.ROOT, "%.1f Mbps", bajada) else "—")
            fila("En memoria", p("demuxer-cache-duration").toDoubleOrNull()?.let { "${Math.round(it)} s" })
        }
        putJsonArray("descarga") { descargas.forEach { add(JsonPrimitive(Math.round(it * 10) / 10.0)) } }
        putJsonArray("video") {
            fila("Códec", nombreCodec(p("video-format").ifEmpty { p("current-tracks/video/codec") }))
            fila("Resolución", p("video-params/w").takeIf { it.isNotEmpty() }?.let { "$it × ${p("video-params/h")}" })
            fila("Cuadros por segundo", (p("container-fps").toDoubleOrNull() ?: p("estimated-vf-fps").toDoubleOrNull())?.let { String.format(Locale.ROOT, "%.3f fps", it) })
            fila("Rango dinámico", p("current-tracks/video/dolby-vision-profile").takeIf { it.isNotEmpty() }?.let { "Dolby Vision" } ?: when (p("video-params/gamma")) { "pq" -> "HDR10"; "hlg" -> "HLG"; "" -> null; else -> "SDR" })
            fila("Perfil Dolby Vision", p("current-tracks/video/dolby-vision-profile"))
            fila("Bitrate", mbps("video-bitrate"))
            fila("Contenedor", p("file-format").substringBefore(',').uppercase())
            fila("Decodificador", hw?.let { "Tarjeta de video ($it)" } ?: "Procesador")
        }
        putJsonArray("audio") {
            fila("Códec", nombreCodec(p("audio-codec-name")))
            fila("Canales", canales(p("audio-params/hr-channels").ifEmpty { p("current-tracks/audio/demux-channels") }))
            fila("Salida", canales(p("audio-out-params/hr-channels")))
            fila("Idioma", p("current-tracks/audio/lang").takeIf { it.isNotEmpty() }?.let { Locale.of(it).getDisplayLanguage(Locale.of("es", "MX")).replaceFirstChar(Char::uppercase) })
            fila("Bitrate", mbps("audio-bitrate"))
            fila("Muestreo", p("audio-params/samplerate").toDoubleOrNull()?.let { String.format(Locale.ROOT, "%.1f kHz", it / 1000) })
            fila("Diferencia con el video", p("avsync").toDoubleOrNull()?.let { "${Math.round(it * 1000)} ms" })
            fila("Procesado", FiltrosSonido.cadena(d.suave, d.dialogo, d.ganancia).takeIf { it.isNotEmpty() }?.let { "Filtros de AIO" } ?: "Directo")
        }
    }

    private fun JsonArrayBuilder.fila(nombre: String, valor: String?) { if (!valor.isNullOrBlank()) addJsonArray { add(JsonPrimitive(nombre)); add(JsonPrimitive(valor)) } }

    private fun nombreCodec(c: String) = when (c.lowercase()) {
        "hevc" -> "HEVC (H.265)"; "h264" -> "AVC (H.264)"; "av1" -> "AV1"; "vp9" -> "VP9"; "eac3" -> "E-AC-3"; "ac3" -> "AC-3"; "truehd" -> "TrueHD"; "dts" -> "DTS"
        else -> c.uppercase()
    }

    private fun canales(c: String) = when (c) { "" -> null; "stereo" -> "Estéreo"; "mono" -> "Mono"; else -> "Envolvente $c" }

    // ───── Lo que lee la página ─────

    /** Los ajustes y el estado de aquí, dentro de `aio`. */
    /** Los subtítulos de tus idiomas; «Mostrar todos los idiomas» los enseña todos hasta cerrar la película. */
    private fun aplicarIdiomas() {
        com.nuvio.app.features.player.OwnSubtitleLanguages.languages = EleccionNuvio.idiomasDeSubtitulos(d)
    }

    fun escribir(j: JsonObjectBuilder) = with(j) {
        put("todosLosIdiomas", com.nuvio.app.features.player.OwnSubtitleLanguages.showAll)
        putJsonObject("ajustes") {
            put("paso", d.paso); put("horaFin", d.horaFin); put("horaActual", d.horaActual); put("vistaPrevia", d.vistaPrevia); put("segmentos", d.segmentosEnBarra)
            put("datosEncima", d.datosEncima); put("mantenerAcelera", d.mantenerAcelera); put("gestosMouse", d.gestosMouse)
            put("recordarAudio", d.recordarAudio); put("porDispositivo", d.porDispositivo)
            put("estadoCarga", PlayerSettingsRepository.uiState.value.showPlayerLoadingStatus)
            putJsonArray("botones") { d.visibles.forEach { add(JsonPrimitive(it.id)) } }
        }
        put("miniaturas", miniaturas)
        put("cast", true)
        val familia = com.aio.ui.GlifosBotones.actual
        putJsonObject("glifos") { for (b in listOf("A", "B", "X", "Y", "LB", "RB", "LT", "RT")) put(b, com.aio.ui.GlifosBotones.etiqueta(b, familia)) }
        if (lossless != null && LosslessScaling.compatible) putJsonObject("lossless") { put("activo", lossless.activo); put("abriendo", lossless.abriendo); put("disponible", lossless.disponible.id); iconoLossless?.let { put("icono", it) } }
        put("aspecto", d.aspecto.indice)
        put("retardo", retardo); put("ganancia", d.ganancia); put("suave", d.suave); put("dialogo", d.dialogo)
        putJsonArray("salidas") { salidas.forEach { add(JsonPrimitive(it.second)) } }
        put("salida", salidas.indexOfFirst { it.first == salida })
        putJsonArray("estilos") { d.estilos.forEach { e -> addJsonObject { put("id", e.id); put("nombre", e.nombre) } } }
        put("estilo", preferencias.estiloDe(estiloActual())?.id.orEmpty())
        put("nombreSugerido", preferencias.nombreSugerido())
        put("grosor", estilo.outlineWidth)
        secundario?.let { s -> putJsonObject("secundario") { put("interno", s.interno != null); put("idioma", s.idioma); put("titulo", s.titulo); put("url", s.url.orEmpty()) } }
        put("lugarSecundario", d.lugarSecundario.ordinal)
        audioExterno?.let { a -> putJsonObject("audioFuente") { put("nombre", a.nombre); put("estado", a.estado) } }
        putJsonArray("segmentos") {
            control?.controlesAio?.skipSegments.orEmpty().forEach { s -> addJsonObject { put("desde", s.startMs); put("hasta", s.endMs); put("tipo", s.type) } }
        }
    }

    private companion object { const val TituloSecundario = "aio-secundario" }
}

/** Lo que lee la página (pantallas.js) de «Enviar a pantalla». */
internal fun mensajeEnvio(v: VistaEnvio) = buildJsonObject {
    put("t", "cast"); put("fase", v.fase.id); put("buscando", v.buscando)
    putJsonArray("pantallas") { v.pantallas.forEach { p -> addJsonObject { put("id", p.id); put("nombre", p.nombre); put("modelo", p.modelo) } } }
    v.destino?.let { put("destino", it.nombre) }
    v.quien?.let { put("quien", it) }
    v.enlace?.let { put("enlace", it) }
    put("desde", v.enlaceDesdeAqui != null); put("qr", v.qr.orEmpty()); put("lado", v.ladoQr); put("anuncia", v.seAnuncia)
    put("aqui", v.posicionMs); v.posicionAlla?.let { put("alla", it) }; put("pausa", v.enPausaAlla)
    v.error?.let { put("error", it) }
}

/** El estilo de los subtítulos de Nuvio, como los que AIO guarda con nombre. */
internal fun SubtitleStyleState.comoEstilo() = EstiloSubtitulos(
    "", "", textColor.toStorageHexString(), backgroundColor.toStorageHexString(), outlineColor.toStorageHexString(), outlineEnabled, outlineWidth,
    bold, fontSizeSp, bottomOffset, appearance.fontId, appearance.shadowEnabled, appearance.shadowOpacity, appearance.shadowSize,
)

/** El de Nuvio con el estilo [e] (lo que no es del estilo, como los idiomas, se queda). */
internal fun SubtitleStyleState.conEstilo(e: EstiloSubtitulos): SubtitleStyleState {
    fun color(hex: String) = hex.removePrefix("#").toLongOrNull(16)?.let { androidx.compose.ui.graphics.Color(if (hex.length <= 7) it or 0xFF000000L else it) }
    return copy(
        textColor = color(e.texto) ?: textColor, backgroundColor = color(e.fondo) ?: backgroundColor, outlineColor = color(e.contorno) ?: outlineColor,
        outlineEnabled = e.conContorno, outlineWidth = e.grosor, bold = e.negrita, fontSizeSp = e.tamano, bottomOffset = e.altura,
        appearance = appearance.copy(fontId = e.letra, shadowEnabled = e.sombra, shadowOpacity = e.sombraOpacidad, shadowSize = e.sombraTamano),
    )
}
