package com.aio.conexiones

import com.aio.juegos.motor.WinEnv
import org.json.JSONObject
import java.io.BufferedWriter
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** Le pide algo a Windows y espera su respuesta (detiene el hilo que lo llama). Si no se puede, [FallaConexion]. */
interface CanalWindows {
    fun pedir(que: String, con: JSONObject = JSONObject(), segundos: Int = 12): JSONObject
    fun cerrar()
}

/**
 * Un PowerShell escondido que se queda abierto mientras se usa el panel (aio/conexiones/ayudante.ps1): abrir uno por cada cosa tardaría
 * más de un segundo cada vez. Se le manda un renglón de JSON y contesta otro, así que ningún nombre de red, dispositivo ni contraseña
 * se vuelve parte de un comando. Si se traba o truena, se cierra ese proceso y no AIO. Lo que se manda no se anota en ningún lado.
 */
internal class Ayudante(
    private val carpeta: File,
    private val programa: List<String> = listOf(
        WinEnv.winDir.resolve("System32/WindowsPowerShell/v1.0/powershell.exe").toString(),
        "-NoLogo", "-NoProfile", "-NonInteractive", "-MTA", "-InputFormat", "None", "-ExecutionPolicy", "Bypass",
    ),
    private val reloj: () -> Long = System::currentTimeMillis,
) : CanalWindows {
    private class Abierto(val proceso: Process, val escribir: BufferedWriter, val respuestas: LinkedBlockingQueue<String>)

    private var abierto: Abierto? = null
    private var numero = 0
    /** No abrió: no se vuelve a intentar con cada lectura. */
    private var descansarHasta = 0L

    @Synchronized
    override fun pedir(que: String, con: JSONObject, segundos: Int): JSONObject = mandar(vivo(), que, con, segundos)

    private fun vivo(): Abierto {
        abierto?.takeIf { it.proceso.isAlive }?.let { return it }
        cerrar()
        if (reloj() < descansarHasta) throw falla("sin_ayudante")
        try {
            for (n in Archivos) {
                val datos = Ayudante::class.java.classLoader.getResourceAsStream("aio/conexiones/$n")!!.use { it.readBytes() }
                val f = File(carpeta.apply { mkdirs() }, n)
                if (!f.isFile || !f.readBytes().contentEquals(datos)) f.writeBytes(datos)
            }
            val p = ProcessBuilder(programa + listOf("-File", File(carpeta, Archivos[0]).path)).directory(carpeta).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            val cola = LinkedBlockingQueue<String>()
            Thread({
                runCatching { p.inputStream.bufferedReader().useLines { l -> l.forEach { if (it.startsWith(Marca)) cola.put(it.substring(Marca.length)) } } }
                cola.put("") // se cerró
            }, "aio-conexiones").apply { isDaemon = true }.start()
            val a = Abierto(p, p.outputStream.bufferedWriter(), cola)
            abierto = a
            // la primera vez compila lo suyo: tarda uno o dos segundos (más con el antivirus)
            mandar(a, "hola", JSONObject(), 40)
            return a
        } catch (e: Exception) {
            cerrar()
            descansarHasta = reloj() + 30_000
            throw if (e is FallaConexion && e.codigo == "tarda") e else falla("sin_ayudante")
        }
    }

    private fun mandar(a: Abierto, que: String, con: JSONObject, segundos: Int): JSONObject {
        val id = ++numero
        try { a.escribir.apply { write(JSONObject().put("id", id).put("pide", que).put("con", con).toString()); write("\n"); flush() } } catch (_: java.io.IOException) { cerrar(); throw falla("windows") }
        val fin = System.nanoTime() + segundos * 1_000_000_000L
        while (true) {
            val r = a.respuestas.poll(fin - System.nanoTime(), TimeUnit.NANOSECONDS)
            // trabado: se cierra; lo siguiente que se pida abre otro
            if (r == null) { cerrar(); throw falla("tarda") }
            if (r.isEmpty()) { cerrar(); throw falla("windows") }
            val o = runCatching { JSONObject(r) }.getOrNull() ?: continue
            if (o.optInt("id") == 0 && !o.optBoolean("ok")) { cerrar(); throw falla(o.optString("codigo")) }
            if (o.optInt("id") != id) continue
            if (!o.optBoolean("ok")) throw falla(o.optString("codigo"))
            return o.optJSONObject("datos") ?: JSONObject()
        }
    }

    @Synchronized
    override fun cerrar() {
        val a = abierto ?: return
        abierto = null
        // sin entrada, termina solo; si no, se le ayuda
        runCatching { a.escribir.close() }
        if (!runCatching { a.proceso.waitFor(300, TimeUnit.MILLISECONDS) }.getOrDefault(false)) a.proceso.destroyForcibly()
    }

    companion object {
        private const val Marca = "@AIO "
        private val Archivos = listOf("ayudante.ps1", "ayudante.cs")
        fun falla(codigo: String) = FallaConexion(LecturasWindows.motivo(codigo), codigo)
    }
}
