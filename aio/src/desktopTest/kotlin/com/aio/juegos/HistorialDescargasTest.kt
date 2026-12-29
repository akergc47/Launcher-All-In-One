package com.aio.juegos

import com.aio.app.MotoresJuegos
import com.aio.app.borradoDeDescargas
import com.aio.app.borrarDescarga
import com.aio.app.medirDescargas
import com.aio.datos.BorradoSeguro
import com.aio.juegos.motor.DownloadJob
import com.aio.juegos.motor.DownloadRoute
import com.aio.juegos.motor.DownloadState
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Descargas: qué ocupa cada cosa y que borrar nunca salga de sus carpetas. Todo en carpetas temporales. */
class HistorialDescargasTest {
    private val base: File = Files.createTempDirectory("aio-descargas").toFile().canonicalFile
    private fun archivo(f: File, bytes: Int = 1000): File { f.parentFile.mkdirs(); f.writeBytes(ByteArray(bytes)); return f }
    private fun trabajo(id: String, titulo: String, carpeta: File, archivos: List<String>, uri: String = "https://x.com/a.zip", estado: DownloadState = DownloadState.DONE, instalador: String? = null, ms: Long = 1_000) =
        DownloadJob(id, titulo, null, null, uri, DownloadRoute.DIRECT, null, carpeta.path, estado, files = archivos, installer = instalador, createdMs = ms, finishedMs = ms)

    private fun motores(vararg t: (File) -> DownloadJob): Pair<MotoresJuegos, File> {
        val m = MotoresJuegos(File(base, "datos/Juegos").toPath(), enLinea = false)
        val bajadas = File(base, "bajadas").apply { mkdirs() }
        m.descargas.ajustes.folder = bajadas.path
        m.descargas.trabajos = t.map { it(bajadas) }
        return m to bajadas
    }

    @Test fun cadaCosaEnSuTipoYSuma() {
        val (m, d) = motores(
            { d -> trabajo("1", "Hades", File(d, "Hades"), listOf("hades.zip"), ms = 5) },
            { d -> trabajo("2", "Dead Cells", File(d, "Dead Cells"), listOf("dc.iso"), "magnet:?xt=urn:btih:aa", ms = 9) },
            { d -> trabajo("3", "Hollow Knight", File(d, "Hollow Knight"), listOf("setup_hk.exe"), "https://x.com/setup_hk.exe", instalador = File(d, "Hollow Knight/setup_hk.exe").path, ms = 7) },
            { d -> trabajo("4", "Pyre", File(d, "Pyre"), listOf("pyre.zip"), ms = 8) },
            { d -> trabajo("5", "A medias", File(d, "A medias"), listOf("m.zip"), estado = DownloadState.DOWNLOADING) },
        )
        archivo(File(d, "Hades/hades.zip"), 4000); archivo(File(d, "Hades/juego/Hades.exe"), 700); archivo(File(d, "Hades/juego/datos.zip"), 300)
        archivo(File(d, "Dead Cells/dc.iso"), 2000); archivo(File(d, "Hollow Knight/setup_hk.exe"), 1500); archivo(File(d, "A medias/m.zip"), 9999); archivo(File(d, "suelto.rar"), 600)
        m.biblioteca.agregar("Hades", File(d, "Hades/juego/Hades.exe").toPath(), esJuego = true)
        val r = m.medirDescargas()
        assertEquals(mapOf(TipoDescarga.Zip to 4600L, TipoDescarga.Torrent to 2000L, TipoDescarga.Instalador to 1500L, TipoDescarga.Carpeta to 1000L), r.porTipo, "el .zip propio del juego es de su carpeta")
        assertEquals(9100, r.total); assertEquals(4000, r.masPesados.first().bytes)
        assertEquals(4000, r.porLiberar, "el .zip de Hades, que ya está en tu biblioteca")
        val pyre = r.historial.first { it.juego == "Pyre" }
        assertFalse(pyre.enDisco); assertTrue(r.masPesados.none { it.juego == "Pyre" }); assertTrue(r.libres > 0)
        assertEquals("Dead Cells", r.historial.first { it.trabajo != null }.juego, "la más nueva primero"); assertTrue(r.elementos.none { it.juego == "A medias" })
    }

    @Test fun borrarElZipDejaElJuegoYElHistorial() = runBlocking<Unit> {
        val (m, d) = motores({ d -> trabajo("1", "Hades", File(d, "Hades"), listOf("hades.zip")) })
        val zip = archivo(File(d, "Hades/hades.zip"), 4000); val exe = archivo(File(d, "Hades/juego/Hades.exe"), 700); val ajeno = archivo(File(d, "Otra cosa/foto.png"))
        val g = m.biblioteca.agregar("Hades", exe.toPath(), esJuego = true)
        m.borrarDescarga(m.medirDescargas().elementos.first { it.tipo == TipoDescarga.Zip }).let { assertTrue(it.startsWith("Listo"), it) }
        assertFalse(zip.exists()); assertTrue(exe.exists()); assertTrue(m.biblioteca.juego(g.id)!!.installed)
        // la carpeta instalada, aparte
        m.borrarDescarga(m.medirDescargas().elementos.first { it.tipo == TipoDescarga.Carpeta })
        assertFalse(exe.exists()); assertFalse(File(d, "Hades").exists(), "la carpeta vacía se quita"); assertTrue(d.isDirectory); assertTrue(ajeno.exists())
        assertFalse(m.biblioteca.juego(g.id)!!.installed)
        val queda = m.medirDescargas().elementos.single(); assertFalse(queda.enDisco)
        m.borrarDescarga(queda); assertTrue(m.descargas.trabajos.isEmpty())
    }

    @Test fun nuncaSeBorraFueraDeLasCarpetasRegistradas() {
        val d = File(base, "raiz/bajadas").apply { mkdirs() }; val fuera = archivo(File(base, "raiz/importante/tesis.zip")); val hermana = archivo(File(base, "raiz/bajadas-2/x.zip"))
        val dentro = archivo(File(d, "Juego/x.zip")); val propia = archivo(File(d, "Saves/partida.zip"))
        val s = BorradoSeguro(listOf(d), protegidas = listOf(File(d, "Saves")))
        Files.createSymbolicLink(File(d, "atajo").toPath(), fuera.parentFile.toPath()); Files.createSymbolicLink(File(d, "atajo.zip").toPath(), fuera.toPath())
        val malos = listOf(fuera, hermana, d, File(d, "../importante/tesis.zip"), File(d, "Juego/../../importante/tesis.zip"), File(d, "atajo/tesis.zip"), File(d, "atajo.zip"), propia, File(d, "Saves"), File(d, "no-existe.zip"), File("/"), base)
        for (x in malos) assertFalse(s.permitido(x), x.path)
        assertEquals(0, s.borrar(malos)); s.quitarVacias(File(d, "atajo")); s.quitarVacias(fuera.parentFile); s.quitarVacias(d)
        assertTrue(fuera.exists() && hermana.exists() && propia.exists() && d.exists() && Files.isSymbolicLink(File(d, "atajo.zip").toPath()))
        assertTrue(BorradoSeguro.archivosDe(d).none { "tesis" in it.name }, "no entra a los accesos directos")
        assertTrue(s.permitido(dentro)); assertEquals(1000, s.borrar(listOf(dentro))); assertFalse(dentro.exists())
        // una raíz imposible no abre nada
        val casa = File(base, "casa").apply { mkdirs() }
        assertFalse(BorradoSeguro.sirveDeRaiz(File("/"))); assertFalse(BorradoSeguro.sirveDeRaiz(casa, casa)); assertFalse(BorradoSeguro.sirveDeRaiz(base, casa)); assertTrue(BorradoSeguro.sirveDeRaiz(File(casa, "Descargas").apply { mkdirs() }, casa))
        assertFalse(BorradoSeguro(listOf(File("/"))).permitido(fuera))
    }

    @Test fun unHistorialDanadoNoConvierteCualquierCarpetaEnDescargas() = runBlocking<Unit> {
        val ajena = File(base, "Documentos").apply { mkdirs() }; val doc = archivo(File(ajena, "contrato.zip"))
        val (m, d) = motores({ trabajo("1", "Hades", ajena, listOf("contrato.zip")) }, { d -> trabajo("2", "Pyre", File(d, "Pyre"), listOf("../../Documentos/contrato.zip", "p.zip")) })
        archivo(File(d, "Pyre/p.zip"))
        val r = m.medirDescargas()
        assertTrue(r.elementos.flatMap { it.archivos }.none { it.name == "contrato.zip" }); assertFalse(m.borradoDeDescargas().permitido(doc))
        // aunque alguien arme el renglón a mano
        val malo = r.elementos.first { it.juego == "Pyre" }.copy(archivos = listOf(doc))
        assertTrue(m.borrarDescarga(malo).startsWith("No se borró nada")); assertTrue(doc.exists())
    }

    @Test fun loDeAioNoSeBorraAunqueLasDescargasVivanEnSuCarpeta() {
        val m = MotoresJuegos(File(base, "fabrica/Juegos").toPath(), enLinea = false)
        val raiz = File(m.descargas.carpetaJuegos)
        val s = m.borradoDeDescargas().also { archivo(File(raiz, "Hades/h.zip")); archivo(File(raiz, "Saves/a.zip")); archivo(File(raiz, "Descargas/descargas.json")) }
        assertEquals(raiz.canonicalFile, File(base, "fabrica/Juegos").canonicalFile)
        val t = m.borradoDeDescargas()
        assertNotNull(s); assertTrue(t.permitido(File(raiz, "Hades/h.zip"))); assertFalse(t.permitido(File(raiz, "Saves/a.zip"))); assertFalse(t.permitido(File(raiz, "Descargas/descargas.json")))
    }

    @Test fun unaCarpetaInstaladaPideElEntiendo() {
        val e = EstadoDescargas(); val f = archivo(File(base, "x.exe"))
        val x = DescargaEnDisco("1", "1", "Hades", TipoDescarga.Zip, base, listOf(f), 1, 1)
        assertFalse(e.sePuede); e.preguntar(x); assertTrue(e.sePuede)
        e.preguntar(x.copy(tipo = TipoDescarga.Carpeta)); assertFalse(e.sePuede); e.entendido = true; assertTrue(e.sePuede)
        e.preguntar(x.copy(tipo = TipoDescarga.Carpeta)); assertFalse(e.sePuede, "cada vez se pregunta de nuevo")
        assertEquals(listOf("12.4 GB", "9 GB", "3 MB", "1 KB", "0 GB"), listOf(13_314_398_618L, 9_663_676_416L, 3_145_728L, 10L, 0L).map(::pesoCorto))
    }
}
