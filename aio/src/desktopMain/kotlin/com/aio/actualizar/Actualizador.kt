package com.aio.actualizar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException

/** En qué va la actualización (lo que se lee en Configuración › Sistema › Actualizaciones). */
sealed interface EstadoActualizacion {
    /** Aquí no se puede: [motivo]. */
    class NoDisponible(val motivo: String) : EstadoActualizacion
    object SinRevisar : EstadoActualizacion
    object Buscando : EstadoActualizacion
    object AlDia : EstadoActualizacion
    class Hay(val nueva: PublicacionAio, val bytes: Long) : EstadoActualizacion
    class Descargando(val nueva: PublicacionAio, val van: Long, val total: Long) : EstadoActualizacion { val parte: Float get() = if (total > 0) (van.toFloat() / total).coerceIn(0f, 1f) else 0f }
    /** Se comprueba y se deja lista. */
    class Preparando(val nueva: PublicacionAio) : EstadoActualizacion
    /** Falta reiniciar AIO. */
    class Lista(val numero: Int) : EstadoActualizacion
    object Reiniciando : EstadoActualizacion
    class Fallo(val mensaje: String) : EstadoActualizacion
}

/**
 * Busca, descarga, comprueba y pone las versiones nuevas de AIO que publica GitHub. Con [automatico] lo hace solo al abrir y cada
 * seis horas, hasta dejarla lista; reiniciar siempre lo decide el usuario. [carpeta]: donde guarda lo suyo (en la portable, dentro
 * de AIOData: así cambiar los archivos es moverlos dentro del mismo disco).
 */
class Actualizador(
    private val alcance: CoroutineScope,
    private val carpeta: File,
    private val automatico: () -> Boolean,
    val version: VersionAio = VersionAio.esta,
    private val instalacion: Instalacion = Instalacion.deEstaPc(),
    private val fuente: FuenteActualizaciones = PublicacionesGithub,
    private val hilo: CoroutineDispatcher = Dispatchers.IO,
    /** Hay una versión lista o AIO ya se actualizó (para las notificaciones). */
    private val avisar: (titulo: String, detalle: String) -> Unit = { _, _ -> },
    /** ¿Hay un juego abierto? Mientras tanto no se descarga sola. */
    private val ocupado: () -> Boolean = { false },
    private val lanzar: (List<String>) -> Unit = Aplicador::lanzar,
) {
    var estado by mutableStateOf<EstadoActualizacion>(
        when {
            instalacion == Instalacion.NoSePuede -> EstadoActualizacion.NoDisponible("AIO se actualiza sola en Windows, abierta desde AIO.exe (la versión portable o la instalada).")
            !version.deGithub -> EstadoActualizacion.NoDisponible("Este AIO se compiló a mano: no tiene número con qué comparar. Instala una vez la versión de GitHub y desde ahí se actualiza sola.")
            else -> EstadoActualizacion.SinRevisar
        },
    )
        private set
    /** La última que se encontró (para enseñar qué trae). */
    var nueva by mutableStateOf<PublicacionAio?>(null)
        private set

    private val disponible get() = estado !is EstadoActualizacion.NoDisponible
    private val archivoLista = File(carpeta, "lista.json")
    private val marca = File(carpeta, "aplicando.txt")
    private val registro = File(carpeta, "registro.txt")
    private val extraida = File(carpeta, "nueva")
    private var trabajo: Job? = null
    @Volatile private var cancelada = false

    /** Al abrir AIO: qué pasó con la actualización que se estaba poniendo y, si está encendido, buscar otra cada tanto. */
    fun iniciar(esperaMs: Long = 20_000L) {
        if (!disponible) return
        alcance.launch {
            withContext(hilo) { runCatching { revisarLoPendiente() }.getOrNull() }?.let { estado = it }
            delay(esperaMs)
            while (true) {
                if (automatico() && !ocupado() && trabajo?.isActive != true && estado !is EstadoActualizacion.Lista && estado !is EstadoActualizacion.Reiniciando) { buscar(bajar = true); trabajo?.join() }
                delay(if (ocupado()) 10 * 60_000L else 6 * 3_600_000L)
            }
        }
    }

    /** Lo que dejó la vez anterior: ya se puso, quedó lista sin reiniciar o no se pudo. */
    private fun revisarLoPendiente(): EstadoActualizacion? {
        val numero = runCatching { JSONObject(archivoLista.readText()).optInt("numero") }.getOrNull() ?: run { limpiar(); return null }
        val seIntento = marca.isFile
        if (numero <= version.numero) {
            limpiar()
            if (seIntento) avisar("AIO se actualizó", version.texto)
            return if (seIntento) EstadoActualizacion.AlDia else null
        }
        if (seIntento) {
            val porQue = runCatching { registro.readLines().lastOrNull { "ERROR" in it }?.substringAfter("ERROR ") }.getOrNull()
            limpiar()
            avisar("No se pudo actualizar AIO", porQue ?: "Sigues con la versión de antes.")
            return EstadoActualizacion.Fallo("No se pudo poner la versión nueva" + (porQue?.let { ": $it" } ?: "") + ". Sigues con la de antes; inténtalo otra vez.")
        }
        return if (preparada() != null) EstadoActualizacion.Lista(numero) else { limpiar(); null }
    }

    /** Lo que se le da al que la pone: la carpeta extraída o el .msi. */
    private fun preparada(): File? = when (instalacion) {
        is Instalacion.Portable -> extraida.takeIf { File(it, "AIO.exe").isFile }
        is Instalacion.Instalada -> File(carpeta, PublicacionAio.Instalador).takeIf { it.isFile }
        Instalacion.NoSePuede -> null
    }

    private fun limpiar() { carpeta.listFiles()?.forEach { it.deleteRecursively() } }

    /** Pregunta por la última versión; con [bajar], si hay una nueva la descarga. */
    fun buscar(bajar: Boolean = false) {
        if (!disponible || trabajo?.isActive == true) return
        trabajo = alcance.launch {
            estado = EstadoActualizacion.Buscando
            estado = try {
                val p = withContext(hilo) { fuente.ultima() }
                val paquete = p?.para(instalacion)
                when {
                    p == null || p.numero <= version.numero -> EstadoActualizacion.AlDia
                    paquete == null -> EstadoActualizacion.Fallo("La versión nueva no trae el paquete para tu instalación.")
                    else -> { nueva = p; EstadoActualizacion.Hay(p, paquete.bytes) }
                }
            } catch (e: CancellationException) { throw e } catch (e: Exception) { EstadoActualizacion.Fallo(porQueFallo(e, "No se pudo buscar")) }
            if (bajar) (estado as? EstadoActualizacion.Hay)?.let { bajar(it.nueva) }
        }
    }

    fun descargar() {
        val p = (estado as? EstadoActualizacion.Hay)?.nueva ?: return
        if (trabajo?.isActive == true) return
        trabajo = alcance.launch { bajar(p) }
    }

    fun cancelar() { if (estado is EstadoActualizacion.Descargando) cancelada = true }

    private suspend fun bajar(p: PublicacionAio) {
        val paquete = p.para(instalacion) ?: return
        cancelada = false
        estado = EstadoActualizacion.Descargando(p, 0, paquete.bytes)
        estado = try {
            withContext(hilo) {
                limpiar()
                carpeta.mkdirs()
                // el paquete y, en la portable, lo que sale de él
                val hace = paquete.bytes * (if (instalacion is Instalacion.Portable) 4 else 2)
                if (carpeta.usableSpace in 1 until hace) throw IOException("Faltan ${(hace - carpeta.usableSpace) / 1_048_576 + 1} MB libres en el disco")
                if (instalacion is Instalacion.Portable && runCatching { File.createTempFile("aio", ".tmp", instalacion.carpeta).delete() }.getOrDefault(false).not())
                    throw IOException("Windows no deja escribir en ${instalacion.carpeta}. Mueve la carpeta de AIO a otro lugar, como Documentos")
                val parte = File(carpeta, paquete.archivo + ".part")
                var ultimo = 0L
                fuente.descargar(p.numero, paquete, parte, { cancelada }) { van ->
                    // sin avisar en cada pedazo: unas diez veces por segundo basta
                    val ahora = System.nanoTime()
                    if (ahora - ultimo > 100_000_000L || van == paquete.bytes) { ultimo = ahora; estado = EstadoActualizacion.Descargando(p, van, paquete.bytes) }
                }
                estado = EstadoActualizacion.Preparando(p)
                if (!esElPaquete(parte, paquete)) { parte.delete(); throw IOException("El archivo llegó dañado o no es el publicado: se borró") }
                val archivo = File(carpeta, paquete.archivo)
                java.nio.file.Files.move(parte.toPath(), archivo.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                if (instalacion is Instalacion.Portable) { Aplicador.extraer(archivo, extraida); archivo.delete() }
                archivoLista.writeText(JSONObject().put("numero", p.numero).put("bytes", paquete.bytes).put("sha256", paquete.sha256).toString())
            }
            avisar("Hay una actualización de AIO", "Está lista: reinicia AIO para ponerla.")
            EstadoActualizacion.Lista(p.numero)
        } catch (e: CancellationException) { throw e } catch (e: Exception) {
            withContext(hilo) { runCatching { limpiar() } }
            if (cancelada) EstadoActualizacion.Hay(p, paquete.bytes) else EstadoActualizacion.Fallo(porQueFallo(e, "No se pudo descargar"))
        }
    }

    /** Lanza lo que pone la versión nueva y cierra AIO con [cerrar]. */
    fun reiniciar(cerrar: () -> Unit) {
        if (estado !is EstadoActualizacion.Lista) return
        estado = EstadoActualizacion.Reiniciando
        alcance.launch {
            val error = withContext(hilo) {
                runCatching {
                    val que = preparada() ?: throw IOException("Ya no está lo que se descargó")
                    // el instalador corre con permisos de administrador: se comprueba otra vez justo antes
                    if (instalacion is Instalacion.Instalada) {
                        val o = JSONObject(archivoLista.readText())
                        if (!esElPaquete(que, PaqueteAio(que.name, o.getLong("bytes"), o.getString("sha256")))) throw IOException("El instalador cambió desde que se descargó")
                    }
                    registro.delete()
                    marca.writeText("${version.numero}")
                    lanzar(Aplicador.comando(Aplicador.escribirScript(carpeta), instalacion, que, registro, ProcessHandle.current().pid()))
                }.exceptionOrNull()
            }
            if (error == null) cerrar() else { marca.delete(); estado = EstadoActualizacion.Fallo(porQueFallo(error, "No se pudo reiniciar")) }
        }
    }

    private fun porQueFallo(e: Throwable, que: String): String = when {
        e is java.net.UnknownHostException || e is java.net.ConnectException || e is java.net.SocketTimeoutException -> "$que: revisa tu internet."
        else -> "$que: ${e.message ?: "error"}."
    }
}

/** El actualizador de la ventana (null en las pruebas que no lo usan). */
val LocalActualizador = androidx.compose.runtime.staticCompositionLocalOf<Actualizador?> { null }
