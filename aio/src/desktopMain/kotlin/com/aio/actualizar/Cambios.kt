package com.aio.actualizar

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * El paquete chico: solo lo que cambió desde la versión que está puesta (lo arma herramientas/actualizador/cambios.py al publicar).
 * Aquí se junta con los archivos instalados para dejar en una carpeta los nuevos, idénticos a los publicados. No toca la
 * instalación: eso lo hace actualizar.ps1 con AIO cerrada.
 */
internal object Cambios {
    /** Lo que lee actualizar.ps1: qué poner, con su huella, y qué quitar. */
    const val Lista = "cambios.json"

    private class Archivo(val ruta: String, val bytes: Long, val sha256: String)

    /** Una ruta de adentro de AIO: relativa, sin salirse y nunca de los datos del usuario. */
    internal fun rutaValida(r: String): Boolean = r.isNotEmpty() && r.none { it in "\\:*?\"<>|" || it < ' ' } &&
        r.split('/').let { p -> p.none { it.isEmpty() || it.trimEnd('.', ' ') != it } && !p.first().equals("AIOData", ignoreCase = true) && !p.first().startsWith(".aio-", ignoreCase = true) }

    private fun ruta(r: String): String = if (rutaValida(r)) r else throw IOException("El paquete trae una ruta que no debe: $r")
    private fun JSONArray.textos() = (0 until length()).map { ruta(getString(it)) }

    /**
     * Arma en [nueva] los archivos que cambian y escribe junto a ella [Lista]. [instalada]: la carpeta de AIO.exe. Lanza
     * IOException si el paquete no es para la versión [desde] o si lo instalado no es lo que se publicó (entonces se baja completa).
     */
    fun armar(zip: File, instalada: File, nueva: File, desde: Int, numero: Int): File = ZipFile(zip).use { z ->
        fun entrada(n: String) = z.getEntry(n) ?: throw IOException("Al paquete le falta $n")
        val plan = try { JSONObject(z.getInputStream(entrada("plan.json")).use { it.readBytes() }.toString(Charsets.UTF_8)) } catch (e: org.json.JSONException) { throw IOException("No se entendió el paquete", e) }
        try {
            if (plan.getInt("formato") != 1 || plan.getInt("desde") != desde || plan.getInt("numero") != numero) throw IOException("El paquete no es para esta versión")
            val archivos = plan.getJSONArray("archivos").let { a -> (0 until a.length()).map { a.getJSONObject(it).run { Archivo(ruta(getString("ruta")), getLong("bytes"), getString("sha256").lowercase()) } } }.associateBy { it.ruta }
            if ("AIO.exe" !in archivos) throw IOException("El paquete no trae AIO completo")
            val fuentes = plan.getJSONArray("fuentes").textos()
            val quitar = plan.getJSONArray("borrar").textos()
            if (quitar.any { it in archivos }) throw IOException("El paquete se contradice")
            val hacer = plan.getJSONArray("hacer").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.associateBy { ruta(it.getString("ruta")) }
            if (hacer.keys.any { it !in archivos }) throw IOException("El paquete se contradice")

            // lo que no cambia tiene que estar tal cual: si alguien lo tocó, no se mezcla
            for (a in archivos.values) if (a.ruta !in hacer && !esElPaquete(File(instalada, a.ruta), PaqueteAio(a.ruta, a.bytes, a.sha256))) throw IOException("${a.ruta} no es el de la versión instalada")

            nueva.deleteRecursively(); nueva.mkdirs()
            val hace = hacer.keys.sumOf { archivos.getValue(it).bytes }
            if (nueva.usableSpace in 1 until hace) throw IOException("Faltan ${(hace - nueva.usableSpace) / 1_048_576 + 1} MB libres en el disco")
            val abiertas = HashMap<Int, RandomAccessFile>()
            try {
                z.getInputStream(entrada("datos.bin")).buffered(1 shl 17).use { datos ->
                    val pedazo = ByteArray(1 shl 17)
                    for ((r, h) in hacer) {
                        val a = archivos.getValue(r)
                        val f = File(nueva, r).apply { parentFile.mkdirs() }
                        val huella = MessageDigest.getInstance("SHA-256")
                        var van = 0L
                        f.outputStream().buffered(1 shl 17).use { sale ->
                            val ps = h.getJSONArray("pedazos")
                            for (i in 0 until ps.length()) {
                                val p = ps.getJSONArray(i)
                                val k = p.getInt(0)
                                var falta = if (k < 0) p.getLong(1) else p.getLong(2)
                                van += falta
                                if (falta < 0 || van > a.bytes) throw IOException("$r sale más grande de lo publicado")
                                val viejo = if (k < 0) null else abiertas.getOrPut(k) { RandomAccessFile(File(instalada, fuentes[k]), "r") }.also { it.seek(p.getLong(1)) }
                                while (falta > 0) {
                                    val cuanto = minOf(falta, pedazo.size.toLong()).toInt()
                                    val n = viejo?.read(pedazo, 0, cuanto) ?: datos.read(pedazo, 0, cuanto)
                                    if (n <= 0) throw IOException("Faltan datos para armar $r")
                                    sale.write(pedazo, 0, n); huella.update(pedazo, 0, n); falta -= n
                                }
                            }
                        }
                        if (van != a.bytes || huella.digest().joinToString("") { "%02x".format(it) } != a.sha256) throw IOException("$r no quedó como el publicado")
                    }
                }
            } finally { abiertas.values.forEach { runCatching { it.close() } } }
            File(nueva.parentFile, Lista).also { l ->
                val poner = JSONArray().apply { for (r in hacer.keys) put(JSONObject().put("ruta", r).put("sha256", archivos.getValue(r).sha256)) }
                l.writeText(JSONObject().put("poner", poner).put("quitar", JSONArray(quitar)).toString())
            }
        } catch (e: org.json.JSONException) { throw IOException("No se entendió el paquete", e) } catch (e: IndexOutOfBoundsException) { throw IOException("No se entendió el paquete", e) }
    }
}
