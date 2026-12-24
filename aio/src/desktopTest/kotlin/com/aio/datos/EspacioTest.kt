package com.aio.datos

import com.aio.ui.ClaseImagen
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Liberar espacio: cada parte borra solo lo suyo y nada de lo que importa. */
class EspacioTest {
    private fun File.con(ruta: String, bytes: Int = 100) = File(this, ruta).apply { parentFile.mkdirs(); writeBytes(ByteArray(bytes)) }

    @Test fun borrarTodoLoSeguroDejaLoQueImporta() {
        val d = Files.createTempDirectory("aio-espacio").toFile(); val n = Files.createTempDirectory("aio-nuvio").toFile()
        val quedan = listOf(
            "aio.properties", "claves.properties", "cine-reproductor.json", "cine-seguidos.json", "cine-calendario.json", "musica/biblioteca.json", "musica/letras/a.lrc", "musica/cache/portadas-pc/a.jpg", "Juegos/Ajustes.json",
            "Juegos/Biblioteca/games.json", "Juegos/Portadas/hades/portada.png", "Juegos/Saves/hades/1.zip", "Juegos/Descargas/descargas.json", "Juegos/Descargas/Fuentes/a.json", "Juegos/Capturas/mia.png", "Juegos/Sonidos/mover.wav", "Juegos/Manifiestos/steam-names.json", "actualizacion/lista.json", "antes-de-importar.zip",
        ).map { d.con(it) } + n.con("player-ui/x.js")
        val seVan = listOf(
            "Juegos/Manifiestos/imagenes/juego_a.jpg", "Juegos/Manifiestos/imagenes/juego_r_b_128x180.img", "Juegos/Manifiestos/imagenes/cine_a.jpg", "Juegos/Manifiestos/imagenes/captura_a.jpg", "Juegos/Manifiestos/imagenes/musica_a.jpg", "Juegos/Manifiestos/imagenes/mini_a_300.jpg",
            "Juegos/Manifiestos/imagenes/otra_a.jpg", "Juegos/Manifiestos/imagenes/0a1b2c.jpg", "Juegos/Manifiestos/fichas/a.json", "Juegos/Manifiestos/descubrir-steam.json", "Juegos/Manifiestos/consolas/N64.txt", "musica/cache/audio/x.webm", "musica/recomendaciones.json", "miniaturas-video/a.png", "cine-trailers.json", "Juegos/Registros/a.log",
        ).map { d.con(it) } + listOf("nuvio-engine/x/1", "gif-cache/a", "sentry/e").map { n.con(it) }
        // un acceso directo dentro de una caché lleva a otra parte: no se sigue
        val ajeno = Files.createTempDirectory("aio-ajeno").toFile().con("importante.txt")
        runCatching { Files.createSymbolicLink(File(d, "musica/cache/enlace").toPath(), ajeno.parentFile.toPath()) }
        val l = LugaresAio(d, nuvioCache = n)
        // cada archivo cuenta en una sola parte
        val todos = QueOcupa.entries.flatMap { l.archivos(it) }; assertEquals(todos.size, todos.toSet().size)
        assertEquals(seVan.size * 100L, QueOcupa.entries.filter { it.seguro }.sumOf { l.ocupa(it) })
        assertEquals(200L, l.borrar(QueOcupa.PortadasJuegos)); assertTrue(seVan.first { it.name == "cine_a.jpg" }.exists(), "solo las de juegos")
        assertEquals(seVan.size * 100L - 200, QueOcupa.entries.filter { it.seguro }.sumOf { l.borrar(it) })
        assertEquals(emptyList(), quedan.filterNot { it.exists() }); assertEquals(emptyList(), seVan.filter { it.exists() }); assertTrue(ajeno.exists())
        assertEquals(100L, l.borrar(QueOcupa.Actualizaciones)); assertEquals(100L, l.borrar(QueOcupa.CopiasPrevias))
    }

    @Test fun cadaImagenVaConLasSuyas() {
        assertEquals(ClaseImagen.Juego, ClaseImagen.de("https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/1/library_600x900.jpg"))
        assertEquals(ClaseImagen.Captura, ClaseImagen.de("https://shared.akamai.steamstatic.com/store_item_assets/steam/apps/1/ss_abc.600x338.jpg"))
        assertEquals(ClaseImagen.Cine, ClaseImagen.de("https://image.tmdb.org/t/p/w500/a.jpg")); assertEquals(ClaseImagen.Musica, ClaseImagen.de("https://lh3.googleusercontent.com/x=w544"))
        assertEquals(ClaseImagen.Juego, ClaseImagen.de("https://raw.githubusercontent.com/libretro-thumbnails/X/master/Named_Boxarts/A.png")); assertEquals(ClaseImagen.Otra, ClaseImagen.de("https://ejemplo.com/a.jpg"))
    }

    @Test fun losInstaladoresQueQuedaronYNuncaUnJuego() {
        val c = Files.createTempDirectory("aio-descargas").toFile()
        c.con("Hades/Hades.zip", 500); c.con("Hades/Hades.exe"); c.con("Hades/datos/niveles.zip", 50); c.con("Celeste/setup.exe", 300); c.con("Celeste/parte.rar.part", 40)
        c.con("Bajando/x.zip", 900); c.con("viejo.7z", 200); c.con("Suelto/juego.iso", 700); c.con("Suelto/leeme.txt"); c.con("Instalado/assets.zip", 80); c.con("Instalado/juego.exe"); c.con("Saves/hades/copia.zip", 60); c.con("Saves/respaldo.zip", 60)
        c.con("fuera.zip").renameTo(File(c.parentFile, "aio-fuera.zip"))
        val l = InstaladoresBajados.buscar(
            c,
            listOf(
                DescargaHecha("$c/Hades", listOf("Hades.zip", "../../aio-fuera.zip"), "Hades", null, false), DescargaHecha("$c/Celeste", listOf("parte.rar"), "Celeste", "$c/Celeste/setup.exe", false),
                DescargaHecha("$c/Bajando", listOf("x.zip"), "Bajando", null, true),
            ),
            enUso = setOf("$c/Hades/Hades.exe", "$c/Instalado/juego.exe"), instalados = listOf("$c/Hades", "$c/Instalado"), propias = listOf(File(c, "Saves")),
        )
        assertEquals(listOf("juego.iso" to false, "Hades.zip" to true, "setup.exe" to true, "viejo.7z" to false, "parte.rar.part" to true), l.map { it.archivo.name to it.deAio })
        // un instalador que ya es de tu biblioteca no se ofrece
        assertFalse(InstaladoresBajados.buscar(c, listOf(DescargaHecha("$c/Celeste", emptyList(), "Celeste", "$c/Celeste/setup.exe", false)), setOf("$c/Celeste/setup.exe"), emptyList(), emptyList()).any { it.archivo.name == "setup.exe" })
        File(c.parentFile, "aio-fuera.zip").delete()
    }
}
