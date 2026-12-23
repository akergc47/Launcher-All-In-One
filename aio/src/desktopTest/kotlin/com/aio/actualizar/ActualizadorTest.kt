package com.aio.actualizar

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.io.IOException
import java.net.URI
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Actualizar AIO: qué se acepta, cómo se comprueba, qué se lanza y qué pasa al volver a abrir. Lo de Windows no corre aquí: solo se arma su comando. */
class ActualizadorTest {
    private val raiz = Files.createTempDirectory("aio-act").toFile()
    private val app = File(raiz, "AIO").apply { mkdirs(); File(this, "AIO.exe").writeText("viejo"); File(this, "AIOData").mkdirs() }
    private val carpeta = File(app, "AIOData/actualizacion")
    private val portable = Instalacion.Portable(app, File(app, "AIO.exe"))

    private fun zip(vararg entradas: Pair<String, String>): ByteArray = java.io.ByteArrayOutputStream().also { o ->
        ZipOutputStream(o).use { z -> for ((n, t) in entradas) { z.putNextEntry(ZipEntry(n)); if (!n.endsWith("/")) z.write(t.toByteArray()); z.closeEntry() } }
    }.toByteArray()
    private val bueno = zip("AIO.exe" to "nuevo", "app/a.jar" to "a", "runtime\\bin\\java.dll" to "b", "AIOData/LEEME.txt" to "no se toca")
    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    private inner class Fuente(val numero: Int = 12, val contenido: ByteArray = bueno, val dice: String = sha(contenido), val falla: Exception? = null) : FuenteActualizaciones {
        var descargas = 0
        override fun ultima(): PublicacionAio? { falla?.let { throw it }; return PublicacionAio(numero, "abc", "2026-12-23", listOf("Arreglos"), PaqueteAio(PublicacionAio.Portable, contenido.size.toLong(), dice), PaqueteAio(PublicacionAio.Instalador, contenido.size.toLong(), dice)) }
        override fun descargar(numero: Int, paquete: PaqueteAio, destino: File, cancelado: () -> Boolean, avance: (Long) -> Unit) { descargas++; destino.writeBytes(contenido); avance(contenido.size.toLong()) }
    }

    private val lanzados = mutableListOf<List<String>>(); private val avisos = mutableListOf<String>()
    private fun actualizador(f: FuenteActualizaciones = Fuente(), numero: Int = 10, i: Instalacion = portable, sola: Boolean = false, lanzar: (List<String>) -> Unit = { lanzados += it }) =
        Actualizador(CoroutineScope(Dispatchers.Unconfined), carpeta, { sola }, VersionAio(numero, "0123456789", "2026-12-22"), i, f, Dispatchers.Unconfined, { t, _ -> avisos += t }, lanzar = lanzar)

    @Test fun deBuscarAReiniciar() {
        val a = actualizador()
        assertIs<EstadoActualizacion.SinRevisar>(a.estado)
        a.buscar()
        assertEquals(12, assertIs<EstadoActualizacion.Hay>(a.estado).nueva.numero)
        a.descargar()
        assertEquals(12, assertIs<EstadoActualizacion.Lista>(a.estado).numero)
        assertEquals("nuevo", File(carpeta, "nueva/AIO.exe").readText())
        assertTrue(File(carpeta, "nueva/runtime/bin/java.dll").isFile, "las rutas con \\ también")
        assertFalse(File(carpeta, "nueva/AIOData").exists(), "los datos del paquete no se sacan")
        assertEquals("viejo", File(app, "AIO.exe").readText(), "nada cambia hasta reiniciar")
        var cerro = false
        a.reiniciar { cerro = true }
        assertTrue(cerro)
        val c = lanzados.single()
        assertTrue(c.first().endsWith("powershell.exe") && File(c[c.indexOf("-File") + 1]).isFile)
        assertEquals("portable", c[c.indexOf("-Modo") + 1])
        assertEquals(File(app, "AIO.exe").absolutePath, c[c.indexOf("-Programa") + 1])
        assertEquals("${ProcessHandle.current().pid()}", c[c.indexOf("-Proceso") + 1])
    }

    @Test fun alVolverAAbrirDiceQuePaso() {
        actualizador().run { buscar(bajar = true); reiniciar {} }
        avisos.clear()
        // sigue la versión de antes: no se pudo
        File(carpeta, "registro.txt").writeText("2026-12-23T10:00:00 ERROR acceso denegado\n")
        actualizador().run { iniciar(); assertTrue("acceso denegado" in assertIs<EstadoActualizacion.Fallo>(estado).mensaje) }
        assertEquals(listOf("No se pudo actualizar AIO"), avisos); assertTrue(carpeta.listFiles().isNullOrEmpty())
        // ahora sí
        actualizador().run { buscar(bajar = true); reiniciar {} }
        avisos.clear()
        actualizador(numero = 12).run { iniciar(); assertIs<EstadoActualizacion.AlDia>(estado) }
        assertEquals(listOf("AIO se actualizó"), avisos); assertTrue(carpeta.listFiles().isNullOrEmpty(), "no deja basura")
        // descargada y sin reiniciar: sigue lista, sin bajarla otra vez
        val f = Fuente()
        actualizador(f).buscar(bajar = true)
        actualizador(f).run { iniciar(); assertIs<EstadoActualizacion.Lista>(estado) }
        assertEquals(1, f.descargas)
    }

    @Test fun loQueNoEsLoPublicadoSeBorra() {
        actualizador(Fuente(dice = sha("otra cosa".toByteArray()))).run { buscar(bajar = true); assertTrue("dañado" in assertIs<EstadoActualizacion.Fallo>(estado).mensaje) }
        assertTrue(carpeta.listFiles().isNullOrEmpty())
        for (malo in listOf(zip("../../fuera.txt" to "x", "AIO.exe" to "x", "app/a" to "a", "runtime/b" to "b"), zip("AIO.exe" to "x"))) {
            actualizador(Fuente(contenido = malo)).run { buscar(bajar = true); assertIs<EstadoActualizacion.Fallo>(estado) }
            assertFalse(File(app, "fuera.txt").exists() || File(raiz, "fuera.txt").exists() || File(app, "AIOData/fuera.txt").exists())
        }
        assertTrue(lanzados.isEmpty())
    }

    @Test fun elInstaladorSeCompruebaOtraVezJustoAntes() {
        val instalada = Instalacion.Instalada(File(app, "AIO.exe"))
        val a = actualizador(i = instalada).apply { buscar(bajar = true) }
        File(carpeta, PublicacionAio.Instalador).appendText("cambiado")
        a.reiniciar { error("no debe cerrar") }
        assertIs<EstadoActualizacion.Fallo>(a.estado); assertTrue(lanzados.isEmpty())
        val b = actualizador(i = instalada).apply { buscar(bajar = true); reiniciar {} }
        assertIs<EstadoActualizacion.Reiniciando>(b.estado)
        assertTrue(lanzados.single().let { it[it.indexOf("-Modo") + 1] == "instalador" && it[it.indexOf("-Nueva") + 1].endsWith(".msi") })
    }

    @Test fun alDiaSinRedSinPublicacionesYDondeNoSePuede() {
        actualizador(Fuente(numero = 10)).run { buscar(); assertIs<EstadoActualizacion.AlDia>(estado) }
        actualizador(Fuente(numero = 9)).run { buscar(); assertIs<EstadoActualizacion.AlDia>(estado, "nunca baja a una más vieja") }
        actualizador(Fuente(falla = java.net.UnknownHostException("github.com"))).run { buscar(); assertTrue("internet" in assertIs<EstadoActualizacion.Fallo>(estado).mensaje) }
        actualizador(numero = 0).run { buscar(bajar = true); assertIs<EstadoActualizacion.NoDisponible>(estado) }
        actualizador(i = Instalacion.NoSePuede).run { buscar(); assertIs<EstadoActualizacion.NoDisponible>(estado) }
        assertIs<Instalacion.NoSePuede>(Instalacion.deEstaPc(File(app, "AIO.exe").path, esWindows = false))
        assertIs<Instalacion.Portable>(Instalacion.deEstaPc(File(app, "AIO.exe").path, esWindows = true))
        File(app, "AIOData").deleteRecursively()
        assertIs<Instalacion.Instalada>(Instalacion.deEstaPc(File(app, "AIO.exe").path, esWindows = true))
    }

    @Test fun soloSeDescargaDelRepositorioDeAio() {
        fun ok(u: String) = PublicacionesGithub.permitida(URI(u))
        assertTrue(ok("https://github.com/akergc47/Launcher-All-In-One/releases/latest/download/aio-version.json"))
        assertTrue(ok("https://release-assets.githubusercontent.com/github-production-release-asset/1?x=y"))
        for (mala in listOf("http://github.com/akergc47/Launcher-All-In-One/releases/x", "https://github.com/otro/Launcher-All-In-One/releases/x", "https://githubusercontent.com.malo.test/x", "https://malogithubusercontent.com/x", "https://a@github.com/akergc47/Launcher-All-In-One/releases/x", "https://github.com:8443/akergc47/Launcher-All-In-One/releases/x", "file:///c:/x"))
            assertFalse(ok(mala), mala)
        val aqui = URI("https://github.com/akergc47/Launcher-All-In-One/releases/latest/download/aio-version.json")
        assertEquals("/akergc47/Launcher-All-In-One/releases/download/aio-3/x", PublicacionesGithub.siguiente(aqui, "/akergc47/Launcher-All-In-One/releases/download/aio-3/x").path)
        assertFailsWith<IOException> { PublicacionesGithub.siguiente(aqui, "https://malo.test/x") }
        assertFailsWith<IOException> { PublicacionesGithub.siguiente(aqui, null) }
    }

    @Test fun seLeeLoQueEscribeElWorkflow() {
        val h = "a".repeat(64)
        val p = PublicacionAio.leer("""{"numero":77,"commit":"abc","fecha":"2026-12-23","notas":["Una","Dos"],"portable":{"archivo":"AIO-Windows-x64-portable.zip","bytes":5,"sha256":"$h"},"instalador":{"archivo":"AIO-Windows-x64-instalador.msi","bytes":6,"sha256":"$h"}}""")
        assertEquals(77, p.numero); assertEquals(5, p.para(portable)!!.bytes); assertEquals(listOf("Una", "Dos"), p.notas)
        assertFailsWith<IllegalArgumentException> { PublicacionAio.leer("""{"numero":77,"portable":{"archivo":"otro.zip","bytes":5,"sha256":"$h"}}""") }
        assertFailsWith<IllegalArgumentException> { PublicacionAio.leer("""{"numero":77,"portable":{"archivo":"AIO-Windows-x64-portable.zip","bytes":5,"sha256":"corta"}}""") }
        assertFailsWith<IllegalArgumentException> { PublicacionAio.leer("{}") }
        val yml = File("../.github/workflows/aio-windows.yml").readText()
        for (n in listOf(PublicacionAio.Portable, PublicacionAio.Instalador, "aio-version.json", "AIO_BUILD_NUMBER")) assertTrue(n in yml, "el workflow publica $n")
        assertTrue(File("src/desktopMain/resources/actualizar/actualizar.ps1").readBytes().all { it in 9..126 }, "solo ASCII: Windows PowerShell lee mal lo demás")
    }
}
