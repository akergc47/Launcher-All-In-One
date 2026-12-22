package com.aio.juegos

import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameSource
import com.aio.video.EstadoVideo
import com.aio.video.VideoMpv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertTrue

/** La página de un juego con internet de verdad (Steam, SteamSpy, YouTube Music y mpv). Solo con «-Paio.red=true». */
class FichaRedTest {
    private val conRed = System.getProperty("aio.red") == "true"

    @Test fun parecidosTrailerYVideo() {
        if (!conRed) return
        val m = MotorDescubrir(Files.createTempDirectory("aio-red"))
        try {
            val b = runBlocking(Dispatchers.IO) { m.parecidosA("Red Dead Redemption 2", "1174180") }
            println("base: ${b.info?.etiquetas?.take(8)} propias=${Similares.propias(b.info?.etiquetas.orEmpty())} comunes=${b.comunes.size}")
            assertTrue(b.comunes.size > 50)
            val catalogo = b.comunes.keys.map { JuegoCatalogo(it, it, emptyList(), emptyList(), null, 0) }
            val l = Similares.elegir("Red Dead Redemption 2", b, catalogo, emptyMap())
            l.forEach { println("  ${it.nombre} · ${it.motivo}") }
            assertTrue(l.size == 10)
            for (app in listOf("1174180", "1145360", "620")) {
                val t = m.trailer("x", app)!!
                val v = VideoMpv({ null }, mapOf("ao" to "null", "hls-bitrate" to "1500000", "network-timeout" to "15"))
                if (!v.disponible) return
                v.tamano(640, 360)
                val t0 = System.currentTimeMillis()
                v.abrir(t.url, 50)
                while (!v.hayImagen && v.estado != EstadoVideo.Fallo && System.currentTimeMillis() - t0 < 20_000) Thread.sleep(50)
                println("tráiler ${t.nombre}: ${v.estado} imagen=${v.hayImagen} en ${System.currentTimeMillis() - t0} ms · ${v.mensaje} · ${t.url.take(90)}")
                Thread.sleep(1500); println("  pos ${v.posicionMs} de ${v.duracionMs}")
                v.cerrar()
            }
        } finally { m.detener() }
    }

    @Test fun imagenesSinClave() {
        if (!conRed) return
        for (n in listOf("Hades", "Celeste", "Hollow Knight: Silksong")) for (t in TipoImagen.entries) {
            val l = ProveedorArteReal.tanda(Game(id = "m:$n", source = GameSource.MANUAL, sourceId = n, title = n), t, "", 0)
            println("$n $t: ${l.map { "${it.id}=${ProveedorArteReal.sirve(it)}" }}")
        }
    }

    @Test fun bandasSonoras() {
        if (!conRed) return
        for (n in listOf("Hades", "Hades II", "Red Dead Redemption 2", "Celeste", "Control", "Stardew Valley", "Forza Horizon 5", "The Witcher 3: Wild Hunt", "HELLDIVERS™ 2")) {
            val h = runCatching { BuscadorBanda.buscar(n, FuenteBandaYouTube) }
            println("$n → " + (h.getOrNull()?.let { "${it.titulo} · ${it.autor} · ${it.ref?.tipo} · ${BuscadorBanda.resumen(it.canciones)} · ${it.canciones.take(2).map { c -> c.titulo }}" } ?: h.exceptionOrNull()?.toString() ?: "nada"))
        }
    }
}
