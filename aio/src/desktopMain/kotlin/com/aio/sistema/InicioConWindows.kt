package com.aio.sistema

import com.aio.juegos.motor.WinEnv
import com.aio.juegos.motor.WinRegistry

/**
 * «Inicio con Windows»: AIO se abre sola al iniciar sesión. Se anota en la clave «Run» del usuario actual
 * (HKCU\Software\Microsoft\Windows\CurrentVersion\Run), que Windows lee al entrar y que no pide permisos de
 * administrador. Quitarlo borra ese valor. Solo en Windows y solo si se sabe cuál es el programa de AIO.
 */
object InicioConWindows {
    const val CLAVE = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run"
    const val NOMBRE = "AIO"

    /** Lo que hace falta del registro (las pruebas usan uno falso). */
    interface Registro {
        fun leer(nombre: String): String?
        fun poner(nombre: String, valor: String): Boolean
        fun borrar(nombre: String): Boolean
    }

    private object RegistroWindows : Registro {
        override fun leer(nombre: String) = WinRegistry.queryValue(CLAVE, nombre)
        override fun poner(nombre: String, valor: String) = WinRegistry.setString(CLAVE, nombre, valor)
        override fun borrar(nombre: String) = WinRegistry.deleteValue(CLAVE, nombre)
    }

    /**
     * El programa de AIO: el que lanza jpackage (instalador o portable: «AIO.exe»). null si AIO corre de otra forma
     * (desde Gradle, por ejemplo): ahí no hay un .exe que anotar.
     */
    fun programa(): String? = System.getProperty("jpackage.app-path")?.takeIf { it.isNotBlank() }
        ?: ProcessHandle.current().info().command().orElse(null)?.takeIf { it.endsWith("AIO.exe", ignoreCase = true) }

    /** Lo que se anota: la ruta entre comillas (Windows la parte por los espacios si no). */
    fun comando(programa: String): String = "\"$programa\""

    enum class Estado { NoDisponible, Apagado, Encendido, Desactualizado }

    /**
     * [Estado.Encendido]: anotado con este mismo programa. [Estado.Desactualizado]: anotado con otra ruta (se movió o
     * se reinstaló); se arregla volviendo a encenderlo.
     */
    fun estado(programa: String? = programa(), registro: Registro = RegistroWindows, esWindows: Boolean = WinEnv.isWindows): Estado {
        if (!esWindows || programa == null) return Estado.NoDisponible
        val anotado = registro.leer(NOMBRE) ?: return Estado.Apagado
        return if (anotado.trim().trim('"').equals(programa, ignoreCase = true)) Estado.Encendido else Estado.Desactualizado
    }

    /** Enciende o apaga. Devuelve si quedó como se pidió. */
    fun poner(encender: Boolean, programa: String? = programa(), registro: Registro = RegistroWindows, esWindows: Boolean = WinEnv.isWindows): Boolean {
        if (!esWindows || programa == null) return false
        return if (encender) registro.poner(NOMBRE, comando(programa)) else registro.borrar(NOMBRE) || registro.leer(NOMBRE) == null
    }
}
