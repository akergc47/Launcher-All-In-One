package com.aio.ui

import java.io.ByteArrayInputStream
import java.io.File
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Los sonidos al navegar: al mover el enfoque, al elegir (A) y al regresar (B). Suena «Cristal», hecho aquí mismo; si
 * la carpeta Sonidos tiene mover, elegir o atras (en .wav u .ogg), suenan esos. El volumen es el de Configuración › Juegos.
 * Cine elige y regresa con dos sonidos más suaves y graves (también hechos aquí), para que lo que se oiga sea el clic corto
 * al mover el enfoque, como en la app de Apple TV.
 */
object SonidosNavegacion {
    enum class Momento(val archivo: String, val tono: Double, val suave: Boolean = false) {
        Mover("mover", 1.0), Elegir("elegir", 1.26), Atras("atras", 0.8),
        ElegirSuave("elegir", 1.0, suave = true), AtrasSuave("atras", 0.75, suave = true),
    }

    /** Lo que decide qué suena (lo pone la app; null: no suena nada, como en las pruebas). */
    class Ajustes(val volumen: Int, val misArchivos: File?)

    @Volatile var ajustes: (() -> Ajustes)? = null

    private const val Muestras = 44_100f
    private val formato = AudioFormat(Muestras, 16, 1, true, false)
    private val clips = HashMap<String, Clip>()
    private val hilo = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "sonidos-navegacion").apply { isDaemon = true } }

    fun mover() = sonar(Momento.Mover)
    fun elegir() = sonar(Momento.Elegir)
    fun atras() = sonar(Momento.Atras)
    fun elegirSuave() = sonar(Momento.ElegirSuave)
    fun atrasSuave() = sonar(Momento.AtrasSuave)

    /** Cuántas veces se pidió un sonido (lo leen las pruebas: el carrusel y los menús deben pedirlo al moverse). */
    @Volatile var pedidos = 0
        private set
    /** El último que se pidió. */
    @Volatile var ultimo: Momento? = null
        private set

    /**
     * Deja abiertos los sonidos con el volumen de ahora (lo llama la app al arrancar): el primer movimiento suena
     * al momento, sin esperar a que Windows abra la salida de audio.
     */
    fun precargar() {
        val a = runCatching { ajustes?.invoke() }.getOrNull() ?: return
        if (a.volumen <= 0) return
        hilo.execute { Momento.entries.forEach { m -> runCatching { clipDe(m, a) } } }
    }

    private fun clipDe(m: Momento, a: Ajustes): Clip {
        val propio = a.misArchivos?.let { dir -> listOf("wav", "ogg").map { File(dir, "${m.archivo}.$it") }.firstOrNull { it.isFile } }
        val clave = if (propio != null) "archivo:${propio.absolutePath}:${propio.lastModified()}:${a.volumen}" else "cristal:${m.name}:${a.volumen}"
        val clip = clips.getOrPut(clave) {
            val audio = if (propio != null) leerArchivo(propio, a.volumen)
            else Audio(formato, if (m.suave) suave(m.tono, a.volumen) else cristal(m.tono, a.volumen))
            AudioSystem.getClip().apply {
                open(AudioInputStream(ByteArrayInputStream(audio.pcm), audio.formato, audio.pcm.size.toLong() / audio.formato.frameSize))
            }
        }
        if (clips.size > 24) clips.entries.firstOrNull { it.key != clave }?.let { (k, c) -> c.close(); clips.remove(k) }
        return clip
    }

    private fun sonar(m: Momento) {
        pedidos++
        ultimo = m
        val a = runCatching { ajustes?.invoke() }.getOrNull() ?: return
        if (a.volumen <= 0) return
        hilo.execute {
            runCatching {
                val clip = clipDe(m, a)
                // detenerlo y vaciarlo antes de volver al principio: si no, en Windows a veces no vuelve a sonar al
                // moverse rápido (el clip anterior sigue «terminando»)
                clip.stop()
                clip.flush()
                clip.framePosition = 0
                clip.start()
            }
        }
    }

    /** Sonido ya leído: su formato (PCM de 16 bits) y sus muestras. */
    internal class Audio(val formato: AudioFormat, val pcm: ByteArray)

    /**
     * Un archivo tuyo como PCM de 16 bits con su misma frecuencia y canales (javax.sound no cambia la frecuencia), con
     * el volumen aplicado; a lo más 2 s. El .wav lo lee javax.sound; el .ogg, JOrbis.
     */
    internal fun leerArchivo(f: File, volumen: Int): Audio {
        if (f.name.endsWith(".ogg", ignoreCase = true)) {
            val (formatoOgg, pcm) = Ogg.decodificar(f.readBytes(), segundosMaximos = 2f) ?: error("No se pudo leer ${f.name}")
            return Audio(formatoOgg, conVolumen(pcm, volumen / 100.0))
        }
        val original = AudioSystem.getAudioInputStream(f)
        val base = original.format
        val destino = AudioFormat(AudioFormat.Encoding.PCM_SIGNED, base.sampleRate, 16, base.channels, base.channels * 2, base.sampleRate, false)
        val pcm = if (base.matches(destino)) original else AudioSystem.getAudioInputStream(destino, original)
        val maximo = (destino.sampleRate * destino.frameSize * 2).toInt()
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

    /** «Cristal»: dos tonos agudos que se apagan rápido (16 bits, mono). 3 ms de entrada y salida suaves (sin chasquidos). */
    internal fun cristal(tono: Double, volumen: Int): ByteArray = sintetizar(0.12, 0.003, volumen, 0.5) { t ->
        (0.7 * sin(2 * PI * 1760.0 * tono * t) + 0.3 * sin(2 * PI * 2640.0 * tono * t)) * exp(-t * 38)
    }

    /** El de Cine al elegir y regresar: un tono grave y redondo, a la mitad de fuerza y con la entrada más lenta. */
    internal fun suave(tono: Double, volumen: Int): ByteArray = sintetizar(0.11, 0.008, volumen, 0.26) { t ->
        (0.85 * sin(2 * PI * 740.0 * tono * t) + 0.15 * sin(2 * PI * 1110.0 * tono * t)) * exp(-t * 30)
    }

    /** [onda] por [segundos] s (16 bits, mono), con [borde] s de entrada y salida suaves y a [fuerza] del máximo. */
    private inline fun sintetizar(segundos: Double, borde: Double, volumen: Int, fuerza: Double, onda: (Double) -> Double): ByteArray {
        val n = (segundos * Muestras).toInt()
        val b = ByteArray(n * 2)
        for (i in 0 until n) {
            val t = i / Muestras.toDouble()
            val s = (onda(t) * minOf(1.0, t / borde, (segundos - t) / borde) * (volumen / 100.0) * fuerza * 32767).toInt().coerceIn(-32768, 32767)
            b[2 * i] = (s and 0xFF).toByte(); b[2 * i + 1] = (s shr 8).toByte()
        }
        return b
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
