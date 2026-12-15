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

    @Test fun traeLaLetraSincronizadaDeLrclib() {
        if (!conRed) return
        val l = ClienteLrclib.buscar("Bohemian Rhapsody", "Queen", null, 355)
        println("letra: ${l?.sincronizada} ${l?.lineas?.size} renglones · ${l?.lineas?.take(2)}")
        assertTrue(l != null && l.sincronizada)
    }
}
