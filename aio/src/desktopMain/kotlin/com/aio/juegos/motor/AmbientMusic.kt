package com.aio.juegos.motor

import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicBoolean
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** The built-in background tracks. They are generated live (no audio files, no licences needed). */
internal enum class AmbientPreset(val id: String, val title: String, val description: String, val bpm: Double) {
    AURORA("aurora", "Aurora", "Acordes suaves y espaciales", 60.0),
    LOFI("lofi", "Lo-fi nocturno", "Piano eléctrico, ritmo tranquilo y vinilo", 78.0),
    SYNTHWAVE("synthwave", "Synthwave", "Arpegios retro de los 80", 100.0),
    SPACE("space", "Espacio profundo", "Drones lentos y viento estelar", 50.0),
    PIANO("piano", "Piano de menú", "Notas de piano relajadas", 72.0),
    CHIPTUNE("chiptune", "Retro 8-bit", "Melodía de consola clásica", 120.0),
    ;

    companion object {
        fun fromId(id: String?): AmbientPreset? = entries.firstOrNull { "builtin:${it.id}" == id || it.id == id }
    }
}

/** A small polyphonic synthesizer that plays an endless, gently varying piece for each preset. */
internal class AmbientSynth(private val preset: AmbientPreset, private val sampleRate: Int = 44_100) {
    private enum class Wave { SINE, TRIANGLE, SAW, SQUARE, PULSE, NOISE }

    private class Voice(
        val freq: Double,
        val wave: Wave,
        val gain: Double,
        val pan: Double,
        val attack: Double,
        val decay: Double,
        val sustain: Double,
        val release: Double,
        val lengthSec: Double,
        val detune: Double = 0.0,
        val vibrato: Double = 0.0,
        val fm: Double = 0.0,
    ) {
        var phase = 0.0
        var phase2 = 0.0
        var modPhase = 0.0
        var age = 0.0
        var lp = 0.0
        val done: Boolean get() = age > lengthSec + release
    }

    private val voices = ArrayList<Voice>()
    private val random = Random(System.nanoTime())
    private val dt = 1.0 / sampleRate
    private var time = 0.0
    private var nextStepAt = 0.0
    private var step = 0
    private val stepSec = 60.0 / preset.bpm / 2.0 // eighth notes

    // Stereo feedback delay as a cheap reverb.
    private val delayL = DoubleArray((sampleRate * 0.37).toInt())
    private val delayR = DoubleArray((sampleRate * 0.43).toInt())
    private var delayIdxL = 0
    private var delayIdxR = 0
    private var lowpassL = 0.0
    private var lowpassR = 0.0
    private var crackle = 0.0

    private fun midi(note: Int): Double = 440.0 * 2.0.pow((note - 69) / 12.0)

    // Chord progressions (MIDI root + intervals) per preset.
    private val progression: List<List<Int>> = when (preset) {
        AmbientPreset.AURORA -> listOf(listOf(48, 55, 59, 64, 67), listOf(45, 52, 55, 60, 64), listOf(41, 48, 52, 57, 60), listOf(43, 50, 55, 59, 62))
        AmbientPreset.LOFI -> listOf(listOf(50, 57, 60, 65, 69), listOf(43, 53, 57, 59, 64), listOf(48, 55, 59, 64, 67), listOf(45, 55, 60, 64, 67))
        AmbientPreset.SYNTHWAVE -> listOf(listOf(45, 52, 57, 60, 64), listOf(41, 48, 53, 57, 60), listOf(48, 55, 60, 64, 67), listOf(43, 50, 55, 59, 62))
        AmbientPreset.SPACE -> listOf(listOf(38, 45, 50, 57, 62), listOf(36, 43, 50, 55, 62), listOf(41, 48, 53, 60, 65), listOf(34, 41, 50, 53, 58))
        AmbientPreset.PIANO -> listOf(listOf(48, 55, 64, 67, 72), listOf(45, 52, 60, 64, 69), listOf(41, 53, 57, 60, 65), listOf(43, 55, 59, 62, 67))
        AmbientPreset.CHIPTUNE -> listOf(listOf(48, 55, 60, 64, 67), listOf(45, 52, 57, 60, 64), listOf(41, 48, 53, 57, 60), listOf(43, 50, 55, 59, 62))
    }
    private val pentatonic = listOf(0, 2, 4, 7, 9)

    private fun schedule() {
        val stepsPerChord = 16
        val chord = progression[(step / stepsPerChord) % progression.size]
        val beatInChord = step % stepsPerChord
        val chordSec = stepSec * stepsPerChord
        when (preset) {
            AmbientPreset.AURORA -> {
                if (beatInChord == 0) chord.forEachIndexed { i, n ->
                    voices += Voice(midi(n), if (i == 0) Wave.SINE else Wave.SAW, if (i == 0) 0.16 else 0.045, (i - 2) * 0.3, 2.5, 1.0, 0.8, 3.0, chordSec, detune = 0.004)
                }
                if (beatInChord % 4 == 2 && random.nextDouble() < 0.55) {
                    val n = chord[1] + 24 + pentatonic[random.nextInt(pentatonic.size)]
                    voices += Voice(midi(n), Wave.SINE, 0.05, random.nextDouble(-0.6, 0.6), 0.02, 1.2, 0.0, 1.5, 0.2)
                }
            }
            AmbientPreset.LOFI -> {
                if (beatInChord == 0 || beatInChord == 10) chord.drop(1).forEachIndexed { i, n ->
                    voices += Voice(midi(n), Wave.SINE, 0.07, (i - 1.5) * 0.25, 0.01, 1.4, 0.35, 0.8, stepSec * 6, fm = 1.6)
                }
                if (beatInChord % 8 == 0) voices += Voice(midi(chord[0] - 12), Wave.SINE, 0.22, 0.0, 0.01, 0.4, 0.6, 0.3, stepSec * 3)
                if (beatInChord % 8 == 0 || beatInChord % 8 == 5) voices += Voice(55.0, Wave.SINE, 0.32, 0.0, 0.001, 0.18, 0.0, 0.05, 0.12, vibrato = -40.0)
                if (beatInChord % 2 == 1) voices += Voice(0.0, Wave.NOISE, 0.025, 0.2, 0.001, 0.04, 0.0, 0.02, 0.03)
                if (beatInChord % 8 == 4) voices += Voice(0.0, Wave.NOISE, 0.06, -0.1, 0.002, 0.15, 0.0, 0.05, 0.08)
            }
            AmbientPreset.SYNTHWAVE -> {
                if (beatInChord == 0) chord.drop(1).forEachIndexed { i, n ->
                    voices += Voice(midi(n), Wave.SAW, 0.03, (i - 1.5) * 0.35, 0.6, 1.0, 0.7, 1.2, chordSec, detune = 0.006)
                }
                val arp = chord[1 + step % 4] + 12
                voices += Voice(midi(arp), Wave.SQUARE, 0.035, if (step % 2 == 0) -0.4 else 0.4, 0.005, 0.18, 0.2, 0.1, stepSec * 0.8)
                if (step % 2 == 0) voices += Voice(midi(chord[0] - 12), Wave.SAW, 0.07, 0.0, 0.005, 0.2, 0.5, 0.08, stepSec * 0.9)
                if (beatInChord % 4 == 0) voices += Voice(60.0, Wave.SINE, 0.3, 0.0, 0.001, 0.2, 0.0, 0.05, 0.15, vibrato = -45.0)
            }
            AmbientPreset.SPACE -> {
                if (beatInChord == 0) chord.forEachIndexed { i, n ->
                    voices += Voice(midi(n), if (i % 2 == 0) Wave.SINE else Wave.TRIANGLE, 0.07, (i - 2) * 0.4, 4.0, 2.0, 0.9, 4.0, chordSec, detune = 0.003, vibrato = 0.6)
                }
                if (beatInChord == 8) voices += Voice(0.0, Wave.NOISE, 0.02, random.nextDouble(-0.8, 0.8), 3.0, 1.0, 0.6, 3.0, chordSec * 0.5)
                if (random.nextDouble() < 0.08) {
                    val n = chord[2] + 24 + pentatonic[random.nextInt(pentatonic.size)]
                    voices += Voice(midi(n), Wave.SINE, 0.035, random.nextDouble(-0.9, 0.9), 0.5, 2.0, 0.0, 2.5, 0.6)
                }
            }
            AmbientPreset.PIANO -> {
                if (beatInChord == 0) voices += Voice(midi(chord[0]), Wave.TRIANGLE, 0.12, -0.2, 0.005, 2.5, 0.0, 1.5, chordSec)
                if (beatInChord % 2 == 0) {
                    val idx = listOf(1, 2, 3, 4, 3, 2, 4, 1)[(beatInChord / 2) % 8]
                    val octave = if (random.nextDouble() < 0.2) 12 else 0
                    voices += Voice(midi(chord[idx] + octave), Wave.TRIANGLE, 0.07, (idx - 2.5) * 0.25, 0.004, 1.6, 0.0, 1.2, 0.5, fm = 0.8)
                }
            }
            AmbientPreset.CHIPTUNE -> {
                val melody = listOf(0, 2, 4, 2, 3, 4, 3, 1, 0, 2, 4, 4, 3, 2, 1, 0)
                val n = chord[1 + melody[beatInChord] % 4] + 12
                if (random.nextDouble() > 0.12) voices += Voice(midi(n), Wave.PULSE, 0.05, 0.15, 0.002, 0.08, 0.5, 0.05, stepSec * 0.85)
                if (step % 2 == 0) voices += Voice(midi(chord[0] - 12), Wave.TRIANGLE, 0.14, -0.1, 0.002, 0.1, 0.8, 0.05, stepSec * 1.6)
                if (beatInChord % 4 == 2) voices += Voice(0.0, Wave.NOISE, 0.05, 0.0, 0.001, 0.05, 0.0, 0.02, 0.04)
            }
        }
        step++
    }

    private fun oscillator(v: Voice): Double {
        val f = v.freq * (1.0 + v.vibrato.coerceIn(-1.0, 1.0) * 0.003 * sin(2 * PI * 5 * v.age))
        val pitchDrop = if (v.vibrato < -1.0) exp(v.vibrato * v.age) * 3.0 + 1.0 else 1.0 // kick drum sweep
        val freq = f * pitchDrop
        v.phase = (v.phase + freq * dt) % 1.0
        v.phase2 = (v.phase2 + freq * (1.0 + v.detune) * dt) % 1.0
        fun wave(p: Double): Double = when (v.wave) {
            Wave.SINE -> sin(2 * PI * p)
            Wave.TRIANGLE -> 4.0 * abs(p - 0.5) - 1.0
            Wave.SAW -> 2.0 * p - 1.0
            Wave.SQUARE -> if (p < 0.5) 1.0 else -1.0
            Wave.PULSE -> if (p < 0.25) 1.0 else -1.0
            Wave.NOISE -> random.nextDouble(-1.0, 1.0)
        }
        var sample = if (v.fm > 0) {
            v.modPhase = (v.modPhase + freq * 2.0 * dt) % 1.0
            val env = exp(-v.age * 3.0)
            sin(2 * PI * v.phase + v.fm * env * sin(2 * PI * v.modPhase))
        } else {
            wave(v.phase)
        }
        if (v.detune != 0.0) sample = (sample + wave(v.phase2)) * 0.5
        if (v.wave == Wave.SAW || v.wave == Wave.SQUARE) {
            // Soften harsh waveforms with a one-pole low-pass.
            v.lp += (sample - v.lp) * 0.18
            sample = v.lp
        }
        return sample
    }

    private fun envelope(v: Voice): Double {
        val t = v.age
        val level = when {
            t < v.attack -> t / v.attack
            t < v.attack + v.decay -> 1.0 - (1.0 - v.sustain) * ((t - v.attack) / v.decay)
            t < v.lengthSec -> v.sustain
            else -> {
                val held = if (v.lengthSec < v.attack + v.decay) {
                    // Released before the decay ended: fade from where it was.
                    if (v.lengthSec < v.attack) v.lengthSec / v.attack else 1.0 - (1.0 - v.sustain) * ((v.lengthSec - v.attack) / v.decay)
                } else {
                    v.sustain
                }
                held * (1.0 - ((t - v.lengthSec) / v.release).coerceIn(0.0, 1.0))
            }
        }
        // Percussive voices (no sustain) still need a tail.
        return if (v.sustain == 0.0 && t >= v.attack) (exp(-(t - v.attack) / (v.decay * 0.5))).coerceIn(0.0, 1.0) * if (t > v.lengthSec + v.release) 0.0 else 1.0 else level
    }

    /** Fills [out] with [frames] interleaved stereo 16-bit samples. */
    fun render(out: ShortArray, frames: Int) {
        for (i in 0 until frames) {
            while (time >= nextStepAt) {
                schedule()
                nextStepAt += stepSec
            }
            var left = 0.0
            var right = 0.0
            val iterator = voices.iterator()
            while (iterator.hasNext()) {
                val v = iterator.next()
                if (v.done) {
                    iterator.remove()
                    continue
                }
                val s = oscillator(v) * envelope(v) * v.gain
                left += s * (1.0 - v.pan.coerceIn(-1.0, 1.0)) * 0.5
                right += s * (1.0 + v.pan.coerceIn(-1.0, 1.0)) * 0.5
                v.age += dt
            }
            if (preset == AmbientPreset.LOFI) {
                // Vinyl crackle.
                crackle *= 0.9
                if (random.nextDouble() < 0.0006) crackle = random.nextDouble(-0.05, 0.05)
                left += crackle
                right += crackle
            }
            val dl = delayL[delayIdxL]
            val dr = delayR[delayIdxR]
            val feedback = if (preset == AmbientPreset.CHIPTUNE) 0.18 else 0.38
            delayL[delayIdxL] = left + dr * feedback
            delayR[delayIdxR] = right + dl * feedback
            delayIdxL = (delayIdxL + 1) % delayL.size
            delayIdxR = (delayIdxR + 1) % delayR.size
            left += dl * 0.35
            right += dr * 0.35
            lowpassL += (left - lowpassL) * 0.5
            lowpassR += (right - lowpassR) * 0.5
            out[i * 2] = (softClip(lowpassL) * 32767).toInt().toShort()
            out[i * 2 + 1] = (softClip(lowpassR) * 32767).toInt().toShort()
            time += dt
        }
    }

    private fun softClip(x: Double): Double = if (abs(x) < 0.7) x else (if (x > 0) 1.0 else -1.0) * (0.7 + 0.3 * kotlin.math.tanh((abs(x) - 0.7) / 0.3))
}

/** A track for the background music: a built-in preset or one of the user's own files. */
internal sealed interface BgTrack {
    data class Builtin(val preset: AmbientPreset) : BgTrack
    data class File(val path: Path) : BgTrack

    val id: String get() = when (this) {
        is Builtin -> "builtin:${preset.id}"
        is File -> path.toString()
    }

    companion object {
        fun fromId(id: String): BgTrack? = AmbientPreset.fromId(id)?.let(::Builtin)
            ?: runCatching { Path.of(id) }.getOrNull()?.takeIf { Files.isRegularFile(it) }?.let(::File)
    }
}

/**
 * Plays the background music on its own thread through Java Sound, with smooth fades. Own files
 * are WAV/AIFF directly; MP3, OGG, FLAC, M4A… are decoded by ffmpeg when it is available.
 */
internal class BackgroundMusicPlayer(private val ffmpegPath: () -> String?) {
    private val format = AudioFormat(44_100f, 16, 2, true, false)
    private val running = AtomicBoolean(false)
    private var thread: Thread? = null
    @Volatile private var track: BgTrack? = null
    @Volatile private var wantPlaying = false
    @Volatile var volume: Float = 0.35f
    @Volatile private var gain = 0.0
    @Volatile private var trackChanged = false
    @Volatile var lastError: String? = null
        private set

    val isActive: Boolean get() = wantPlaying

    fun setTrack(newTrack: BgTrack?) {
        if (newTrack?.id == track?.id) return
        track = newTrack
        trackChanged = true
        ensureThread()
    }

    fun play() {
        wantPlaying = true
        ensureThread()
    }

    /** Fades out and stops sending audio (the device is released while paused). */
    fun pause() {
        wantPlaying = false
    }

    fun shutdown() {
        wantPlaying = false
        running.set(false)
        thread?.interrupt()
        thread = null
    }

    private fun ensureThread() {
        if (running.compareAndSet(false, true)) {
            thread = Thread({ loop() }, "aio-background-music").apply {
                isDaemon = true
                priority = Thread.NORM_PRIORITY + 1
                start()
            }
        }
    }

    private interface Source : AutoCloseable {
        /** Reads interleaved stereo shorts; returns frames read, or -1 at the end. */
        fun read(out: ShortArray, frames: Int): Int
    }

    private class SynthSource(preset: AmbientPreset) : Source {
        private val synth = AmbientSynth(preset)
        override fun read(out: ShortArray, frames: Int): Int {
            synth.render(out, frames)
            return frames
        }
        override fun close() {}
    }

    private class StreamSource(private val input: InputStream, private val onClose: () -> Unit = {}) : Source {
        private val bytes = ByteArray(4 * 4096)
        override fun read(out: ShortArray, frames: Int): Int {
            val wanted = frames * 4
            var got = 0
            while (got < wanted) {
                val n = input.read(bytes, got, wanted - got)
                if (n < 0) break
                got += n
            }
            if (got == 0) return -1
            val framesRead = got / 4
            for (i in 0 until framesRead * 2) {
                out[i] = ((bytes[i * 2].toInt() and 0xFF) or (bytes[i * 2 + 1].toInt() shl 8)).toShort()
            }
            return framesRead
        }
        override fun close() {
            runCatching { input.close() }
            onClose()
        }
    }

    private fun open(track: BgTrack): Source? = when (track) {
        is BgTrack.Builtin -> SynthSource(track.preset)
        is BgTrack.File -> openFile(track.path)
    }

    private fun openFile(path: Path): Source? {
        val name = path.fileName.toString().lowercase()
        if (name.endsWith(".wav") || name.endsWith(".aiff") || name.endsWith(".aif") || name.endsWith(".au")) {
            val decoded = runCatching {
                val raw = AudioSystem.getAudioInputStream(path.toFile())
                val pcm: AudioInputStream = AudioSystem.getAudioInputStream(format, raw)
                StreamSource(pcm)
            }.getOrNull()
            if (decoded != null) return decoded
        }
        val ffmpeg = ffmpegPath() ?: run {
            lastError = "Para reproducir ${path.fileName} instala ffmpeg (o usa un archivo WAV)."
            return null
        }
        return runCatching {
            val process = ProcessBuilder(
                ffmpeg, "-v", "quiet", "-i", path.toString(), "-f", "s16le", "-acodec", "pcm_s16le", "-ac", "2", "-ar", "44100", "-",
            ).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            StreamSource(process.inputStream) { process.destroy() }
        }.getOrNull()
    }

    private fun loop() {
        var line: SourceDataLine? = null
        var source: Source? = null
        val frames = 2048
        val buffer = ShortArray(frames * 2)
        val bytes = ByteArray(frames * 4)
        try {
            while (running.get()) {
                if (!wantPlaying && gain <= 0.0001) {
                    // Silent: release the audio device and wait.
                    line?.let { runCatching { it.drain(); it.stop(); it.close() } }
                    line = null
                    Thread.sleep(120)
                    continue
                }
                if (trackChanged || source == null) {
                    trackChanged = false
                    source?.close()
                    source = track?.let { open(it) }
                    if (source == null) {
                        wantPlaying = false
                        gain = 0.0
                        continue
                    }
                }
                if (line == null) {
                    line = runCatching {
                        AudioSystem.getSourceDataLine(format).also {
                            it.open(format, frames * 4 * 4)
                            it.start()
                        }
                    }.getOrNull()
                    if (line == null) {
                        lastError = "No hay salida de audio disponible."
                        Thread.sleep(1_000)
                        continue
                    }
                }
                var read = source!!.read(buffer, frames)
                if (read < 0) {
                    // End of a file: start it again.
                    source.close()
                    source = track?.let { open(it) }
                    continue
                }
                if (read == 0) read = frames
                val target = if (wantPlaying) volume.toDouble().coerceIn(0.0, 1.0) else 0.0
                for (i in 0 until read) {
                    gain += (target - gain) * 0.00006 // about a second to fade
                    val l = (buffer[i * 2] * gain).toInt()
                    val r = (buffer[i * 2 + 1] * gain).toInt()
                    bytes[i * 4] = l.toByte()
                    bytes[i * 4 + 1] = (l shr 8).toByte()
                    bytes[i * 4 + 2] = r.toByte()
                    bytes[i * 4 + 3] = (r shr 8).toByte()
                }
                if (!wantPlaying && gain < 0.001) gain = 0.0
                line.write(bytes, 0, read * 4)
            }
        } catch (_: InterruptedException) {
        } finally {
            source?.close()
            line?.let { runCatching { it.stop(); it.close() } }
            running.set(false)
        }
    }
}
