package com.aio.ui

import java.io.ByteArrayInputStream
import java.io.File
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip

/**
 * El sonido de AIO al navegar: un clic seco de 50 ms, el mismo en toda la app (al mover el enfoque, al elegir y al regresar, y
 * también en el reproductor de Cine y en lo que dibuja Nuvio). Es `aio/sonidos/navegar.wav`, sacado de la grabación del usuario.
 * Si la carpeta Sonidos tiene mover, elegir o atras (en .wav u .ogg), suenan esos. El volumen es el de Configuración. Aparte está el de
 * una descarga que termina (`descarga-lista.wav`, o tu archivo «descarga»), con el mismo volumen: en 0 tampoco suena.
 *
 * Está cargado en memoria y suena desde su propio hilo: nunca detiene la interfaz. Al moverse rápido suena a lo más un clic
 * cada [CadaMs] ms; los de más se pierden en lugar de amontonarse.
 */
object SonidosNavegacion {
    enum class Momento(val archivo: String) {
        Mover("mover"), Elegir("elegir"), Atras("atras"),
        /** Un juego terminó de bajarse: tres notas propias de AIO (las hace herramientas/sonidos/descarga_lista.py). */
        DescargaLista("descarga"),
    }

    /** Lo que decide qué suena (lo pone la app; null: no suena nada, como en las pruebas). */
    class Ajustes(val volumen: Int, val misArchivos: File?)

    @Volatile var ajustes: (() -> Ajustes)? = null

    /** El clic de fábrica, dentro de la app. */
    internal const val Recurso = "/aio/sonidos/navegar.wav"
    internal const val RecursoDescarga = "/aio/sonidos/descarga-lista.wav"
    internal const val CadaMs = 40L
    /** Cuántas copias de cada sonido se tienen abiertas: a un clic cada 40 ms, el anterior siempre termina sin cortarse. */
    private const val Copias = 3

    /** Un sonido ya abierto, en varias copias que se turnan. */
    private class Voces(val clips: List<Clip>) {
        private var turno = 0
        fun sonar() {
            val c = clips[turno]
            turno = (turno + 1) % clips.size
            // detenerlo y vaciarlo antes de volver al principio: si no, en Windows a veces no vuelve a sonar
            c.stop()
            c.flush()
            c.framePosition = 0
            c.start()
        }
        fun cerrar() = clips.forEach { it.close() }
    }

    private val voces = LinkedHashMap<String, Voces>()
    private val hilo = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "sonidos-navegacion").apply { isDaemon = true } }

    fun mover() = sonar(Momento.Mover)
    fun elegir() = sonar(Momento.Elegir)
    fun atras() = sonar(Momento.Atras)

    /** Terminó de bajarse un juego. No le toca el límite de los clics: aunque se esté navegando, suena. */
    fun descargaLista() = sonar(Momento.DescargaLista)

    /** Cuántas veces se pidió un sonido (lo leen las pruebas: el carrusel y los menús deben pedirlo al moverse). */
    @Volatile var pedidos = 0
        private set
    /** El último que se pidió. */
    @Volatile var ultimo: Momento? = null
        private set

    /** Deja pasar un clic cada [CadaMs] ms. */
    internal class Ritmo(private val cadaMs: Long = CadaMs) {
        private val anterior = java.util.concurrent.atomic.AtomicLong(Long.MIN_VALUE)
        fun toca(ahoraMs: Long): Boolean {
            val a = anterior.get()
            return (a == Long.MIN_VALUE || ahoraMs - a >= cadaMs) && anterior.compareAndSet(a, ahoraMs)
        }
    }
    private val ritmo = Ritmo()

    /**
     * Deja abiertos los sonidos con el volumen de ahora (lo llama la app al arrancar): el primer movimiento suena
     * al momento, sin esperar a que Windows abra la salida de audio.
     */
    fun precargar() {
        val a = runCatching { ajustes?.invoke() }.getOrNull() ?: return
        if (a.volumen <= 0) return
        hilo.execute { Momento.entries.forEach { m -> runCatching { vocesDe(m, a) } } }
    }

    private fun vocesDe(m: Momento, a: Ajustes): Voces {
        val propio = a.misArchivos?.let { dir -> listOf("wav", "ogg").map { File(dir, "${m.archivo}.$it") }.firstOrNull { it.isFile } }
        val clave = if (propio != null) "archivo:${propio.absolutePath}:${propio.lastModified()}:${a.volumen}" else "${if (m == Momento.DescargaLista) "descarga" else "navegar"}:${a.volumen}"
        voces[clave]?.let { return it }
        val audio = if (propio != null) leerArchivo(propio, a.volumen, if (m == Momento.DescargaLista) 5f else 2f) else deFabrica(a.volumen, m)
        val nuevas = Voces(List(Copias) {
            AudioSystem.getClip().apply {
                open(AudioInputStream(ByteArrayInputStream(audio.pcm), audio.formato, audio.pcm.size.toLong() / audio.formato.frameSize))
            }
        })
        voces[clave] = nuevas
        // al cambiar el volumen quedan los de antes
        while (voces.size > 8) { val vieja = voces.keys.first(); voces.remove(vieja)?.cerrar() }
        return nuevas
    }

    private fun sonar(m: Momento) {
        pedidos++
        ultimo = m
        val a = runCatching { ajustes?.invoke() }.getOrNull() ?: return
        if (a.volumen <= 0 || (m != Momento.DescargaLista && !ritmo.toca(System.nanoTime() / 1_000_000))) return
        hilo.execute { runCatching { vocesDe(m, a).sonar() } }
    }

    private fun leerRecurso(r: String): Audio =
        AudioSystem.getAudioInputStream(ByteArrayInputStream(SonidosNavegacion::class.java.getResourceAsStream(r)!!.use { it.readBytes() }))
            .use { Audio(it.format, it.readAllBytes()) }

    private val clic: Audio by lazy { leerRecurso(Recurso) }
    private val descarga: Audio by lazy { leerRecurso(RecursoDescarga) }

    /** El sonido de AIO para [m] (el clic, o el de la descarga lista) al volumen [volumen]. */
    internal fun deFabrica(volumen: Int, m: Momento = Momento.Mover): Audio =
        (if (m == Momento.DescargaLista) descarga else clic).let { Audio(it.formato, conVolumen(it.pcm, volumen / 100.0)) }

    /** Sonido ya leído: su formato (PCM de 16 bits) y sus muestras. */
    internal class Audio(val formato: AudioFormat, val pcm: ByteArray)

    /**
     * Un archivo tuyo como PCM de 16 bits con su misma frecuencia y canales (javax.sound no cambia la frecuencia), con
     * el volumen aplicado; a lo más [segundos]. El .wav lo lee javax.sound; el .ogg, JOrbis.
     */
    internal fun leerArchivo(f: File, volumen: Int, segundos: Float = 2f): Audio {
        if (f.name.endsWith(".ogg", ignoreCase = true)) {
            val (formatoOgg, pcm) = Ogg.decodificar(f.readBytes(), segundosMaximos = segundos) ?: error("No se pudo leer ${f.name}")
            return Audio(formatoOgg, conVolumen(pcm, volumen / 100.0))
        }
        val original = AudioSystem.getAudioInputStream(f)
        val base = original.format
        val destino = AudioFormat(AudioFormat.Encoding.PCM_SIGNED, base.sampleRate, 16, base.channels, base.channels * 2, base.sampleRate, false)
        val pcm = if (base.matches(destino)) original else AudioSystem.getAudioInputStream(destino, original)
        val maximo = (destino.sampleRate * segundos).toInt() * destino.frameSize
        val bytes = pcm.use { it.readNBytes(maximo) }.let { it.copyOf(it.size - it.size % destino.frameSize) }
        return Audio(destino, conVolumen(bytes, volumen / 100.0))
    }

    private fun conVolumen(pcm: ByteArray, v: Double): ByteArray {
        val salida = pcm.copyOf()
        var i = 0
        while (i + 1 < salida.size) {
            val s = ((salida[i].toInt() and 0xFF) or (salida[i + 1].toInt() shl 8)).toShort().toInt()
            val n = (s * v).toInt().coerceIn(-32768, 32767)
            salida[i] = (n and 0xFF).toByte(); salida[i + 1] = (n shr 8).toByte()
            i += 2
        }
        return salida
    }
}

/** Decodifica un .ogg (Vorbis) a PCM de 16 bits con JOrbis (también los muy cortos, de una sola página). */
internal object Ogg {
    fun decodificar(datos: ByteArray, segundosMaximos: Float): Pair<AudioFormat, ByteArray>? = runCatching {
        val oy = com.jcraft.jogg.SyncState()
        val os = com.jcraft.jogg.StreamState()
        val og = com.jcraft.jogg.Page()
        val op = com.jcraft.jogg.Packet()
        val vi = com.jcraft.jorbis.Info()
        val vc = com.jcraft.jorbis.Comment()
        val vd = com.jcraft.jorbis.DspState()
        val vb = com.jcraft.jorbis.Block(vd)
        oy.init()
        var pos = 0
        fun alimentar(): Boolean {
            if (pos >= datos.size) return false
            val n = minOf(4096, datos.size - pos)
            val i = oy.buffer(n)
            System.arraycopy(datos, pos, oy.data, i, n)
            oy.wrote(n)
            pos += n
            return true
        }
        fun pagina(): Boolean {
            while (true) {
                when (oy.pageout(og)) {
                    1 -> return true
                    0 -> if (!alimentar()) return false
                    else -> {} // hueco en los datos: se sigue
                }
            }
        }
        // los tres encabezados de Vorbis
        if (!pagina()) return@runCatching null
        os.init(og.serialno())
        vi.init(); vc.init()
        if (os.pagein(og) < 0 || os.packetout(op) != 1 || vi.synthesis_headerin(vc, op) < 0) return@runCatching null
        var encabezados = 1
        val pendientes = ArrayList<com.jcraft.jogg.Packet>()
        while (encabezados < 3) {
            while (encabezados < 3) {
                val r = os.packetout(op)
                if (r == 0) break
                if (r < 0) return@runCatching null
                vi.synthesis_headerin(vc, op)
                encabezados++
            }
            if (encabezados < 3 && !pagina().also { if (it) os.pagein(og) }) return@runCatching null
        }
        val canales = vi.channels
        val maximo = (vi.rate * segundosMaximos).toInt() * canales * 2
        vd.synthesis_init(vi)
        vb.init(vd)
        val salida = java.io.ByteArrayOutputStream()
        val pcm = arrayOf<Array<FloatArray>?>(null)
        @Suppress("UNCHECKED_CAST")
        val pcmJ = pcm as Array<Array<FloatArray>>
        val indice = IntArray(canales)
        fun paquetes() {
            while (salida.size() < maximo) {
                val r = os.packetout(op)
                if (r == 0) return
                if (r < 0) continue
                if (vb.synthesis(op) == 0) vd.synthesis_blockin(vb)
                while (true) {
                    val n = vd.synthesis_pcmout(pcmJ, indice)
                    if (n <= 0) break
                    val canal = pcmJ[0]
                    for (k in 0 until n) for (c in 0 until canales) {
                        val v = (canal[c][indice[c] + k] * 32767f).toInt().coerceIn(-32768, 32767)
                        salida.write(v and 0xFF)
                        salida.write((v shr 8) and 0xFF)
                    }
                    vd.synthesis_read(n)
                }
            }
        }
        // lo que quedó en la página de los encabezados y luego las demás páginas; la posición de la última página dice
        // cuántas muestras tiene el sonido de verdad (el último bloque decodificado trae relleno de más)
        var muestras = -1L
        paquetes()
        while (salida.size() < maximo && og.eos() == 0 && pagina()) {
            os.pagein(og)
            if (og.granulepos() > 0) muestras = og.granulepos()
            paquetes()
        }
        var largo = minOf(salida.size(), maximo)
        if (muestras > 0) largo = minOf(largo.toLong(), muestras * canales * 2).toInt()
        val bytes = salida.toByteArray().copyOf(largo - largo % (canales * 2))
        AudioFormat(vi.rate.toFloat(), 16, canales, true, false) to bytes
    }.getOrNull()
}
