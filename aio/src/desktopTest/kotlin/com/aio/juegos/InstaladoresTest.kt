package com.aio.juegos

import com.aio.juegos.motor.ArchiveTools
import com.aio.juegos.motor.DownloadJob
import com.aio.juegos.motor.DownloadRoute
import com.aio.juegos.motor.DownloadState
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** De la carpeta extraída al instalador: a cualquier profundidad y con los nombres de siempre. Nunca se abre nada de verdad. */
class InstaladoresTest {
    private fun carpeta(vararg archivos: String): Path = Files.createTempDirectory("aio-inst").also { d ->
        archivos.forEach { a -> d.resolve(a).also { Files.createDirectories(it.parent); Files.write(it, ByteArray(20)) } }
    }

    private fun mejor(vararg a: String) = carpeta(*a).let { Instaladores.buscar(it).firstOrNull()?.donde }

    @Test fun loEncuentraDondeSeaYComoSeLlame() {
        assertEquals("setup.exe", mejor("setup.exe", "data.bin"))
        assertEquals("""Juego (2024)\SETUP.EXE""", mejor("Juego (2024)/SETUP.EXE", "Juego (2024)/fg-01.bin", "Juego (2024)/leeme.txt"))
        assertEquals("""a\b\c\d\Setup.exe""", mejor("a/b/c/d/Setup.exe"))
        assertEquals("""X\install.exe""", mejor("X/install.exe", "X/redist/vcredist_x64.exe"))
        assertEquals("setup_hades_ii_1.0_(64bit).exe", mejor("setup_hades_ii_1.0_(64bit).exe", "setup_hades_ii_1.0_(64bit)-1.bin"))
        assertEquals("""Juego\Mi Juego Setup.exe""", mejor("Juego/Mi Juego Setup.exe"))
        assertEquals("""J\GameSetup.exe""", mejor("J/GameSetup.exe"))
        assertEquals("""J\Juego.msi""", mejor("J/Juego.msi"))
    }

    @Test fun elPrimerDiscoVaAntesQueElSegundo() {
        val l = Instaladores.buscar(carpeta("Disc2/Setup.exe", "Disc1/Setup.exe", "Disc 3/setup.exe"))
        assertEquals("""Disc1\Setup.exe""", l.first().donde)
        assertEquals(1, Instaladores.paraElegir(l).size, "los demás discos los pide el primero")
    }

    @Test fun loQueInstalaElJuegoNoEsSuInstalador() {
        assertNull(mejor("Juego/juego.exe", "Juego/_CommonRedist/vcredist/2015/vc_redist.x64.exe", "Juego/_CommonRedist/setup.exe", "Juego/unins000.exe", "Juego/DXSETUP.exe", "Juego/UE4PrereqSetup_x64.exe", "Juego/EasyAntiCheat/EasyAntiCheat_Setup.exe"))
        assertNull(mejor("Juego/resetup-notas.txt", "Juego/setup.ini", "Juego/Installed.exe"))
        assertNull(Instaladores.buscar(Path.of("/no/existe")).firstOrNull())
    }

    @Test fun autorunDiceCualEs() {
        val c = carpeta("D/arranque.exe", "D/otro.txt"); Files.writeString(c.resolve("D/AUTORUN.INF"), "[autorun]\r\nicon=x.ico\r\nOPEN = arranque.exe /auto\r\n")
        assertEquals("""D\arranque.exe""", Instaladores.buscar(c).first().donde)
        // no se sale de su carpeta
        val m = carpeta("D/a.txt", "fuera.exe"); Files.writeString(m.resolve("D/autorun.inf"), "open=..\\fuera.exe")
        assertTrue(Instaladores.buscar(m).isEmpty())
    }

    @Test fun conVariosParecidosSePregunta() {
        val l = Instaladores.paraElegir(Instaladores.buscar(carpeta("Base/setup.exe", "DLC/setup.exe", "Extra/autorun.exe")))
        assertEquals(listOf("""Base\setup.exe""", """DLC\setup.exe"""), l.map { it.donde })
    }

    private fun conDescarga(c: Path, prueba: (MotorDescargas, MutableList<Path>) -> Unit) {
        val raiz = Files.createTempDirectory("aio-desc")
        val m = MotorDescargas(raiz, com.aio.juegos.motor.MemoryStore())
        val abiertos = mutableListOf<Path>()
        m.abridor = { abiertos.add(it); ResultadoAbrir.Abierto }
        m.trabajos = listOf(DownloadJob(id = "j", title = "Juego", gameId = null, sourceId = null, uri = "http://x/y.zip", route = DownloadRoute.DIRECT, service = null, folder = c.toString()).copy(state = DownloadState.DONE))
        prueba(m, abiertos)
    }

    @Test fun instalarAbreElSuyoOExplicaPorQueNo() {
        carpeta("A/B/setup.exe").let { c -> conDescarga(c) { m, a -> assertEquals(ResultadoInstalar.Abierto("setup.exe"), m.instalar("j")); assertEquals(c.resolve("A/B/setup.exe"), a.single()) } }
        carpeta("Base/setup.exe", "DLC/setup.exe").let { c -> conDescarga(c) { m, a ->
            val r = m.instalar("j") as ResultadoInstalar.Elegir; assertTrue(a.isEmpty(), "sin preguntar no abre ninguno")
            m.instalar("j", r.opciones[1].ruta); assertEquals(c.resolve("DLC/setup.exe"), a.single())
        } }
        carpeta("J/juego.exe").let { c -> conDescarga(c) { m, a -> assertEquals(ResultadoInstalar.SinInstalador(c.resolve("J/juego.exe")), m.instalar("j")); assertTrue(a.isEmpty()) } }
        carpeta("juego.part1.rar", "juego.part2.rar").let { c -> conDescarga(c) { m, _ -> assertEquals(ResultadoInstalar.SinExtraer("juego.part1.rar"), m.instalar("j")) } }
        conDescarga(Path.of("/no/existe")) { m, _ -> assertTrue(m.instalar("j") is ResultadoInstalar.Fallo) }
        carpeta("setup.exe").let { c -> conDescarga(c) { m, _ -> m.abridor = { ResultadoAbrir.Cancelado }; assertEquals(ResultadoInstalar.Cancelado, m.instalar("j")) } }
    }

    @Test fun losErroresDeWindowsSeDicenConPalabras() {
        assertEquals(ResultadoAbrir.Cancelado, AbrirInstalador.error(1223))
        for (c in listOf(2, 5, 193, 225, 1155, 999)) assertTrue((AbrirInstalador.error(c) as ResultadoAbrir.Fallo).motivo.length > 20)
    }

    @Test fun seExtraeYSeEncuentraAunqueVengaUnComprimidoDentroDeOtro() {
        fun zip(d: Path, vararg partes: Pair<String, ByteArray>) = d.also { ZipOutputStream(Files.newOutputStream(it)).use { z -> partes.forEach { (n, b) -> z.putNextEntry(ZipEntry(n)); z.write(b) } } }
        val c = carpeta(); val dentro = Files.readAllBytes(zip(c.resolve("t.zip"), "Disc1/Setup.exe" to ByteArray(9))); Files.delete(c.resolve("t.zip"))
        zip(c.resolve("juego.zip"), "Juego/datos.zip" to dentro)
        assertTrue(ArchiveTools.extract(c.resolve("juego.zip"), c, null) {}.ok); Files.delete(c.resolve("juego.zip"))
        assertNull(ArchiveTools.findInstaller(c))
        val falta = ArchiveTools.pending(c); assertEquals(listOf(c.resolve("Juego/datos.zip")), falta)
        assertTrue(ArchiveTools.extract(falta.single(), falta.single().parent, null) {}.ok)
        assertEquals(c.resolve("Juego/Disc1/Setup.exe"), ArchiveTools.findInstaller(c))
    }

    @Test fun volverAExtraerTerminaConElInstaladorListo() {
        val c = carpeta(); ZipOutputStream(Files.newOutputStream(c.resolve("x.zip"))).use { z -> z.putNextEntry(ZipEntry("J/setup.exe")); z.write(1) }
        val fin = java.util.concurrent.LinkedBlockingQueue<DownloadJob>()
        val motor = com.aio.juegos.motor.DownloadEngine({ com.aio.juegos.motor.DownloadOptions(defenderScan = false) }, { null }, { fin += it })
        motor.extractAgain(DownloadJob(id = "j", title = "J", gameId = null, sourceId = null, uri = "u", route = DownloadRoute.DIRECT, service = null, folder = c.toString()))
        var ultimo: DownloadJob; do { ultimo = fin.poll(10, java.util.concurrent.TimeUnit.SECONDS) ?: error("no terminó") } while (ultimo.state != DownloadState.DONE)
        assertEquals(c.resolve("J/setup.exe").toString(), ultimo.installer)
        motor.shutdown()
    }
}
