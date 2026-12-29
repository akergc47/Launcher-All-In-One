package com.aio.sistema

import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

/**
 * Con AIO en la bandeja ya no se le ve en la barra de tareas: quien vuelva a abrirlo desde su acceso directo tendría dos AIO escribiendo los
 * mismos archivos. Mientras está ahí, deja anotado en [archivo] un puerto de esta misma PC; la AIO nueva lo encuentra, le pide que se muestre
 * y se cierra. Fuera de la bandeja no hay ni puerto ni hilo, y esperando no gasta nada.
 */
class AvisoDeRegreso(private val archivo: File) {
    private var servidor: ServerSocket? = null

    /** [alPedir]: la llaman desde otro hilo. */
    @Synchronized
    fun escuchar(alPedir: () -> Unit) {
        if (servidor != null) return
        runCatching {
            val s = ServerSocket(0, 2, InetAddress.getLoopbackAddress())
            val clave = java.util.UUID.randomUUID().toString()
            servidor = s
            archivo.writeText("${s.localPort} $clave")
            Thread({
                while (!s.isClosed) try {
                    s.accept().use { c ->
                        c.soTimeout = EsperaMs
                        if (c.getInputStream().bufferedReader().readLine() == clave) { c.getOutputStream().write("si\n".toByteArray()); c.getOutputStream().flush(); alPedir() }
                    }
                } catch (_: Exception) { }
            }, "aio-en-bandeja").apply { isDaemon = true; start() }
        }
    }

    @Synchronized
    fun dejar() {
        val s = servidor ?: return
        servidor = null
        runCatching { s.close() }
        runCatching { archivo.delete() }
    }

    companion object {
        /**
         * Se cierra ya. En Windows, de golpe: si el archivo de arranque de esta versión aún no existe, al terminar con normalidad Java lo
         * guardaría con las pocas clases que se alcanzaron a usar, y serviría de poco.
         */
        fun terminar() {
            if (com.aio.juegos.motor.WinEnv.isWindows) runCatching { com.sun.jna.platform.win32.Kernel32.INSTANCE.let { it.TerminateProcess(it.GetCurrentProcess(), 0) } }
            Runtime.getRuntime().halt(0)
        }

        private const val EsperaMs = 1_500

        fun deEstaPc() = AvisoDeRegreso(com.aio.datos.Rutas.archivo("en-bandeja.txt"))

        /** Al abrir AIO: ¿había otra en la bandeja y ya se está mostrando? (entonces esta se cierra). Sin el archivo no cuesta nada. */
        fun mostrarLaQueYaEsta(archivo: File = com.aio.datos.Rutas.archivo("en-bandeja.txt")): Boolean {
            if (!archivo.isFile) return false
            // quien se acaba de abrir puede ponerse al frente: le pasa ese permiso a la otra
            runCatching { com.aio.juegos.motor.User32Extra.instance?.AllowSetForegroundWindow(-1) }
            val contesto = runCatching {
                val (puerto, clave) = archivo.readText().trim().split(' ')
                Socket().use { c ->
                    c.connect(InetSocketAddress(InetAddress.getLoopbackAddress(), puerto.toInt()), EsperaMs)
                    c.soTimeout = EsperaMs
                    c.getOutputStream().write("$clave\n".toByteArray()); c.getOutputStream().flush()
                    c.getInputStream().bufferedReader().readLine() == "si"
                }
            }.getOrDefault(false)
            // lo dejó una que se cerró de golpe
            if (!contesto) runCatching { archivo.delete() }
            return contesto
        }
    }
}
