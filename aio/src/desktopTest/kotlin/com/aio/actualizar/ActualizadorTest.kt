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

    /** Un paquete chico de la 10 a la 12: a.jar cambia a la mitad, b.txt es nuevo, viejo.txt se va y AIO.exe queda igual. */
    private fun chico(ajar: String = "hola NUEVO mundo", desde: Int = 10, ruta: String = "app/a.jar"): ByteArray {
        fun archivo(r: String, t: String) = """{"ruta":"$r","bytes":${t.length},"sha256":"${sha(t.toByteArray())}"}"""
        val plan = """{"formato":1,"desde":$desde,"numero":12,"archivos":[${archivo("AIO.exe", "viejo")},${archivo(ruta, "hola NUEVO mundo")},${archivo("app/b.txt", "beta")}],"borrar":["app/viejo.txt"],"fuentes":["app/a.jar","app/viejo.txt"],
            "hacer":[{"ruta":"$ruta","pedazos":[[0,0,5],[-1,5],[0,5,6]]},{"ruta":"app/b.txt","pedazos":[[-1,4]]}]}"""
        return zip("plan.json" to plan, "datos.bin" to ajar.substring(5, 10) + "beta")
    }
    private inner class FuenteChica(val chico: ByteArray) : FuenteActualizaciones {
        val pedidos = mutableListOf<String>()
        private fun p(n: String, b: ByteArray) = PaqueteAio(n, b.size.toLong(), sha(b))
        override fun ultima() = PublicacionAio(12, "abc", "2026-12-23", emptyList(), p(PublicacionAio.Portable, bueno), p(PublicacionAio.Instalador, bueno), mapOf(10 to p(PublicacionAio.nombreCambios(10, 12), chico)))
        override fun descargar(numero: Int, paquete: PaqueteAio, destino: File, cancelado: () -> Boolean, avance: (Long) -> Unit) { pedidos += paquete.archivo; destino.writeBytes(if ("cambios" in paquete.archivo) chico else bueno) }
    }
    private fun instalarLa10() { File(app, "app").mkdirs(); File(app, "app/a.jar").writeText("hola  mundo"); File(app, "app/viejo.txt").writeText("adios") }

    @Test fun unSoloBotonBajaLoQueCambioYLoPone() {
        for (i in listOf(portable, Instalacion.Instalada(File(app, "AIO.exe")))) {
            instalarLa10(); lanzados.clear(); avisos.clear()
            val f = FuenteChica(chico())
            val a = actualizador(f, i = i)
            a.buscar()
            assertEquals(f.chico.size.toLong(), assertIs<EstadoActualizacion.Hay>(a.estado).bytes, "dice lo que de verdad se baja")
            var cerro = false
            a.actualizar { cerro = true }
            assertTrue(cerro, "sin preguntar nada más"); assertIs<EstadoActualizacion.Reiniciando>(a.estado)
            assertEquals(listOf("AIO-cambios-10-a-12.zip"), f.pedidos); assertTrue(avisos.isEmpty())
            assertEquals("hola NUEVO mundo", File(carpeta, "nueva/app/a.jar").readText()); assertEquals("beta", File(carpeta, "nueva/app/b.txt").readText())
            assertFalse(File(carpeta, "nueva/AIO.exe").exists(), "lo que no cambia no se copia")
            assertEquals("hola  mundo", File(app, "app/a.jar").readText(), "nada cambia con AIO abierta")
            val c = lanzados.single()
            assertEquals("cambios", c[c.indexOf("-Modo") + 1]); assertEquals(huellaDe(File(carpeta, "cambios.json")), c[c.indexOf("-Huella") + 1]); assertEquals("12", c[c.indexOf("-Numero") + 1])
            assertEquals(i is Instalacion.Instalada, "-Elevar" in c, "solo la instalada pide permiso")
            val l = org.json.JSONObject(File(carpeta, "cambios.json").readText())
            assertEquals(listOf("app/viejo.txt"), l.getJSONArray("quitar").toList()); assertEquals(2, l.getJSONArray("poner").length())
        }
    }

    @Test fun siLoChicoNoSirveBajaLaCompleta() {
        instalarLa10()
        val completa = listOf(PublicacionAio.nombreCambios(10, 12), PublicacionAio.Portable)
        for (malo in listOf(chico(ajar = "hola OTRO  mundo"), chico(desde = 9), chico(ruta = "../fuera.txt"), chico(ruta = "AIOData/x"), zip("x" to "y"), "no es zip".toByteArray())) {
            val f = FuenteChica(malo)
            actualizador(f).run { buscar(bajar = true); assertIs<EstadoActualizacion.Lista>(estado) }
            assertEquals(completa, f.pedidos); assertTrue(File(carpeta, "nueva/runtime").isDirectory); assertFalse(File(carpeta, "cambios.json").exists())
            assertFalse(File(carpeta, "fuera.txt").exists() || File(app, "AIOData/x").exists())
        }
        // alguien cambió un archivo de la instalada
        File(app, "AIO.exe").writeText("otro!"); FuenteChica(chico()).let { f -> actualizador(f).buscar(bajar = true); assertEquals(completa, f.pedidos) }
        File(app, "AIO.exe").writeText("viejo"); File(app, "app/a.jar").writeText("tocado mundo"); FuenteChica(chico()).let { f -> actualizador(f).buscar(bajar = true); assertEquals(completa, f.pedidos) }
        // desde una versión que ya no está publicada
        FuenteChica(chico()).let { f -> actualizador(f, numero = 3).buscar(bajar = true); assertEquals(listOf(PublicacionAio.Portable), f.pedidos) }
    }

    @Test fun loPreparadoSoloValeParaLaVersionQueEstaba() {
        instalarLa10()
        actualizador(FuenteChica(chico())).buscar(bajar = true)
        actualizador(FuenteChica(chico())).run { iniciar(); assertIs<EstadoActualizacion.Lista>(estado) }
        actualizador(FuenteChica(chico()), numero = 11).run { iniciar(); assertIs<EstadoActualizacion.SinRevisar>(estado) }
        // no se pudo poner: la siguiente va completa; si solo faltó el permiso, otra vez la chica
        for ((error, sigue) in listOf("acceso denegado" to PublicacionAio.Portable, "Windows necesita tu permiso para instalarla (elige Si)" to PublicacionAio.nombreCambios(10, 12))) {
            actualizador(FuenteChica(chico())).run { buscar(); actualizar {} }
            File(carpeta, "registro.txt").writeText("2026-12-23T10:00:00 ERROR $error\n")
            val f = FuenteChica(chico())
            actualizador(f).run { iniciar(); assertIs<EstadoActualizacion.Fallo>(estado); buscar(bajar = true) }
            assertEquals(sigue, f.pedidos.single())
        }
    }

    /**
     * En una PC con Windows y AIO instalada de verdad (.github/workflows/probar-actualizador.yml): la actualiza con el paquete chico.
     * El script espera a que termine este proceso y abre AIO.
     */
    @Test fun deVerdadEnWindows() {
        val programa = System.getenv("AIO_PRUEBA_PROGRAMA") ?: return
        val salida = File(System.getenv("AIO_PRUEBA_SALIDA")); val desde = System.getenv("AIO_PRUEBA_DESDE").toInt()
        val publicada = PublicacionAio.leer(File(salida, "aio-version.json").readText())
        val f = object : FuenteActualizaciones {
            override fun ultima() = publicada
            override fun descargar(numero: Int, paquete: PaqueteAio, destino: File, cancelado: () -> Boolean, avance: (Long) -> Unit) { println("BAJA ${paquete.archivo} ${paquete.bytes}"); File(salida, paquete.archivo).copyTo(destino, true) }
        }
        val i = Instalacion.deEstaPc(programa)
        assertEquals(System.getenv("AIO_PRUEBA_PORTABLE") != "1", i is Instalacion.Instalada)
        val a = Actualizador(CoroutineScope(Dispatchers.Unconfined), File(System.getenv("AIO_PRUEBA_CARPETA")), { false }, VersionAio(desde, "", ""), i, f, Dispatchers.Unconfined)
        a.buscar(); a.actualizar {}
        println("QUEDA " + a.estado + " " + (a.estado as? EstadoActualizacion.Fallo)?.mensaje)
        assertIs<EstadoActualizacion.Reiniciando>(a.estado)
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
        val c = PublicacionAio.leer("""{"numero":77,"cambios":[{"desde":76,"archivo":"AIO-cambios-76-a-77.zip","bytes":5,"sha256":"$h"},{"desde":75,"archivo":"otro.zip","bytes":5,"sha256":"$h"},{"desde":78,"archivo":"AIO-cambios-78-a-77.zip","bytes":5,"sha256":"$h"}]}""")
        assertEquals(setOf(76), c.cambios.keys, "el que no es válido no cuenta")
        assertFailsWith<IllegalArgumentException> { PublicacionAio.leer("""{"numero":77,"portable":{"archivo":"otro.zip","bytes":5,"sha256":"$h"}}""") }
        assertFailsWith<IllegalArgumentException> { PublicacionAio.leer("""{"numero":77,"portable":{"archivo":"AIO-Windows-x64-portable.zip","bytes":5,"sha256":"corta"}}""") }
        assertFailsWith<IllegalArgumentException> { PublicacionAio.leer("{}") }
        val yml = File("../.github/workflows/aio-windows.yml").readText()
        for (n in listOf(PublicacionAio.Portable, PublicacionAio.Instalador, "aio-version.json", "AIO_BUILD_NUMBER", "AIO-cambios-")) assertTrue(n in yml, "el workflow publica $n")
        assertTrue(File("src/desktopMain/resources/actualizar/actualizar.ps1").readBytes().all { it in 9..126 }, "solo ASCII: Windows PowerShell lee mal lo demás")
    }
}
