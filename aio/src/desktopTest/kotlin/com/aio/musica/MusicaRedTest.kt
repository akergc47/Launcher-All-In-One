package com.aio.musica

import com.aio.musica.motor.ClienteLrclib
import com.aio.musica.motor.YouTubeMusica
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Pruebas que van a internet (YouTube Music y LRCLIB). Solo corren con «-Paio.red=true»; sin eso no hacen nada (la
 * compilación normal no depende de la red).
 */
class MusicaRedTest {
    private val conRed = System.getProperty("aio.red") == "true"

    @Test fun buscaUnaCancionYResuelveSuAudio() {
        if (!conRed) return
        val canciones = YouTubeMusica.buscarCanciones("Bohemian Rhapsody Queen")
        println("canciones: ${canciones.take(3)}")
        assertTrue(canciones.isNotEmpty())
        val c = canciones.first()
        val audio = YouTubeMusica.resolverAudio(c.id.removePrefix("yt:"), CalidadMusica.Alta)
        println("audio: itag=${audio.itag} ${audio.codec} ${audio.bitrate} bps ${audio.tamano} B ${audio.extension} cabeceras=${audio.cabeceras.keys} url=${audio.url.take(120)}")
        assertTrue(audio.url.startsWith("http"))
        // los primeros bytes del audio (que la dirección sirve con esas cabeceras)
        val con = java.net.URI(audio.url).toURL().openConnection() as java.net.HttpURLConnection
        audio.cabeceras.forEach { (k, v) -> con.setRequestProperty(k, v) }
        con.setRequestProperty("Range", "bytes=0-1023")
        // desde servidores con IP que cambia en cada conexión, googlevideo responde 403 (la dirección va firmada para
        // la IP que la pidió); en una PC normal debe dar 206. Por eso aquí solo se muestra.
        println("rango: HTTP ${con.responseCode} ${con.getHeaderField("Content-Range")}")
        con.disconnect()
    }

    @Test fun buscaAlbumesArtistasYPlaylists() {
        if (!conRed) return
        // donde YouTube Music no tiene catálogo (p. ej. desde servidores) no hay álbumes: se prueba con una playlist
        val albumes = YouTubeMusica.buscarAlbumes("A Night at the Opera Queen")
        println("álbumes: ${albumes.take(3)}")
        val listas = albumes.ifEmpty { YouTubeMusica.buscarPlaylists("Queen greatest hits") }
        assertTrue(listas.isNotEmpty())
        val l = YouTubeMusica.lista(listas.first().id)
        println("álbum: ${l.titulo} de ${l.autor} (${l.autorId}) · ${l.canciones.size} canciones · ${l.canciones.firstOrNull()}")
        assertTrue(l.canciones.isNotEmpty())
        val artistas = YouTubeMusica.buscarArtistas("Queen")
        println("artistas: ${artistas.take(3)}")
        assertTrue(artistas.isNotEmpty())
        val a = YouTubeMusica.artista(artistas.first().id)
        println("artista: ${a.nombre} · populares ${a.populares.size} · álbumes ${a.albumes.size} · sencillos ${a.sencillos.size}")
        val playlists = YouTubeMusica.buscarPlaylists("para manejar")
        println("playlists: ${playlists.take(3)}")
        // (canciones de esa lista pueden no estar disponibles en el país de la conexión: se usa la primera que se busca)
        val semilla = YouTubeMusica.buscarCanciones("Bohemian Rhapsody Queen").first().id.removePrefix("yt:")
        val mix = YouTubeMusica.mix(semilla, 20)
        println("mix: ${mix.size} · ${mix.take(3).map { it.titulo }}")
        assertTrue(mix.isNotEmpty())
    }

    /** «Ir a álbum» con canciones de verdad que no dicen su álbum (solo se muestra: sin catálogo de YouTube Music en ese país no hay álbumes). */
    @Test fun elAlbumDeCancionesDeVerdad() {
        if (!conRed) return
        val f = com.aio.musica.motor.FuenteAlbumPublica
        for ((t, a) in listOf("Bohemian Rhapsody" to "Queen", "Eres" to "Café Tacvba", "Ella Baila Sola" to "Eslabon Armado", "Thriller" to "Michael Jackson")) {
            println("$t: nombres ${f.nombres(t, a)}")
            val t0 = System.currentTimeMillis()
            val l = runCatching { com.aio.musica.motor.BuscadorAlbum.buscar(CancionMusica("yt:x", t, listOf(ArtistaRef(a))), f) }
            println("$t: ${l.map { x -> x?.let { "${it.titulo} de ${it.autor}, ${it.canciones.size} canciones, ${it.id}" } }} en ${System.currentTimeMillis() - t0} ms; álbumes hallados: ${runCatching { f.albumes("$t $a").take(2) }}")
        }
    }

    /** Las recomendaciones con las listas de verdad (Apple Music y Deezer), de alguien que oye a tres artistas. */
    @Test fun recomendacionesDeVerdad() {
        if (!conRed) return
        val datos = java.nio.file.Files.createTempDirectory("aio-rec").toFile()
        fun g(id: String, a: String) = id to com.aio.musica.motor.CancionGuardada(CancionMusica(id, "x$id", listOf(ArtistaRef(a))), reproducciones = 2)
        com.aio.musica.motor.AlmacenMusica(datos).guardar(com.aio.musica.motor.DatosMusica(
            canciones = mapOf(g("yt:1", "Junior H"), g("yt:2", "Peso Pluma"), g("yt:3", "Café Tacvba")),
            historial = listOf("yt:1", "yt:2", "yt:1", "yt:3").map { com.aio.musica.motor.Escucha(it, System.currentTimeMillis()) }, busquedas = listOf("Natanael Cano"),
        ))
        val m = com.aio.musica.motor.MotorMusicaReal(com.aio.musica.motor.ReproductorMpv({ null }), datos)
        com.aio.prueba.enHiloUi {
            val e = androidx.compose.ui.ImageComposeScene(1440, 1800, androidx.compose.ui.unit.Density(1f)) { com.aio.ui.ConEstiloBase { SeccionMusica(m, androidx.compose.runtime.remember { EstadoMusica() }) } }
            var t = 0L
            val fin = System.currentTimeMillis() + 60_000
            var v: VistaInicioMusica? = null
            val lee = androidx.compose.ui.ImageComposeScene(8, 8) { v = m.vistaInicio() }
            while (System.currentTimeMillis() < fin && (v == null || v!!.actualizando || v!!.estantes.isEmpty())) { t += 16_000_000; e.render(t).close(); lee.render(t).close(); Thread.sleep(50) }
            repeat(200) { t += 16_000_000; e.render(t).close(); Thread.sleep(25) }
            v!!.estantes.forEach { x -> println("== ${x.titulo} · ${x.detalle} (${x.canciones.size})"); x.canciones.take(5).forEach { println("   ${it.artista} — ${it.titulo} ${it.anio.orEmpty()}") } }
            java.io.File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }.let { d -> java.io.File(d, "Red_MusicaInicio.png").writeBytes(e.render(t).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes) }
            lee.close(); e.close()
            assertTrue(v!!.estantes.size >= 5, "${v!!.estantes.map { it.titulo }}")
        }
        m.cerrar(); datos.deleteRecursively()
    }

    @Test fun traeLaLetraSincronizadaDeLrclib() {
        if (!conRed) return
        val l = ClienteLrclib.buscar("Bohemian Rhapsody", "Queen", null, 355)
        println("letra: ${l?.sincronizada} ${l?.lineas?.size} renglones · ${l?.lineas?.take(2)}")
        assertTrue(l != null && l.sincronizada)
    }
}
