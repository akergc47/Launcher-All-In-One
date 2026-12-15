package com.aio.video

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * El video de inicio con libmpv de verdad (sin tarjeta de sonido: «ao=null»). Solo corre si hay libmpv y ffmpeg en
 * esta máquina; si no, no hace nada. Hace un video de prueba, lo abre y revisa que llegue con imagen (no negra), que
 * avise su duración y que termine solo.
 */
class VideoMpvTest {
    private fun hacerVideo(segundos: Int, extension: String = "mp4", codec: List<String> = listOf("-c:v", "libx264", "-pix_fmt", "yuv420p")): File? {
        val f = Files.createTempFile("aio-video", ".$extension").toFile()
        val ok = runCatching {
            ProcessBuilder(
                listOf("ffmpeg", "-y", "-v", "quiet", "-f", "lavfi", "-i", "testsrc=size=640x360:rate=25", "-f", "lavfi", "-i", "sine=frequency=440") +
                    codec + listOf("-t", segundos.toString(), "-shortest", f.absolutePath),
            ).start().waitFor() == 0
        }.getOrDefault(false)
        return f.takeIf { ok && it.length() > 0 }
    }

    private fun probar(archivo: File) {
        val v = VideoMpv({ null }, mapOf("ao" to "null"))
        if (!v.disponible) { println("sin libmpv: no se prueba"); return }
        try {
            v.tamano(640, 360)
            assertTrue(v.abrir(archivo.absolutePath, 50))
            val hasta = System.currentTimeMillis() + 8000
            var claros = 0
            var tamano = ""
            while (v.estado != EstadoVideo.Terminado && v.estado != EstadoVideo.Fallo && System.currentTimeMillis() < hasta) {
                // se mira un cuadro mientras suena (al terminar mpv deja un cuadro negro)
                v.fotograma?.takeIf { v.estado == EstadoVideo.Reproduciendo }?.let { img ->
                    val px = IntArray(img.width * img.height)
                    img.readPixels(px)
                    val c = px.count { ((it shr 16) and 0xFF) + ((it shr 8) and 0xFF) + (it and 0xFF) > 60 }
                    if (System.getProperty("aio.depurar") != null) println("px[0]=${px[0].toString(16)} px[mid]=${px[px.size / 2].toString(16)} max=${px.max().toString(16)} c=$c")
                    if (c > claros) { claros = c; tamano = "${img.width}x${img.height}" }
                }
                if (System.getProperty("aio.depurar") != null) println("t=${System.currentTimeMillis() % 100000} ${v.estado} pos=${v.posicionMs} fot=${v.fotograma != null}")
                Thread.sleep(200)
            }
            assertTrue(v.estado == EstadoVideo.Terminado, "el video termina solo: ${v.estado} ${v.mensaje}")
            assertTrue(v.hayImagen, "llegaron cuadros")
            assertTrue(v.duracionMs in 1500..2500, "duración: ${v.duracionMs}")
            assertTrue(tamano == "640x360", "tamaño: $tamano")
            assertTrue(claros > 640 * 360 / 4, "la imagen no es negra ($claros de ${640 * 360})")
        } finally {
            v.cerrar()
            archivo.delete()
        }
    }

    @Test fun reproduceMp4() { hacerVideo(2)?.let(::probar) ?: println("sin ffmpeg: no se prueba") }

    @Test fun reproduceWebm() {
        hacerVideo(2, "webm", listOf("-c:v", "libvpx", "-b:v", "500k", "-c:a", "libvorbis"))?.let(::probar) ?: println("sin ffmpeg o sin libvpx: no se prueba")
    }

    @Test fun archivoQueNoExisteFalla() {
        val v = VideoMpv({ null }, mapOf("ao" to "null"))
        if (!v.disponible) return
        try {
            v.abrir("/no/existe/video.mp4", 50)
            val hasta = System.currentTimeMillis() + 5000
            while (v.estado == EstadoVideo.Cargando && System.currentTimeMillis() < hasta) Thread.sleep(50)
            assertTrue(v.estado == EstadoVideo.Fallo, "estado ${v.estado}")
        } finally { v.cerrar() }
    }
}
