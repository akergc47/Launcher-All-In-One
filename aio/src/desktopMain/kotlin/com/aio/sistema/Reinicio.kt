package com.aio.sistema

import com.aio.actualizar.Instalacion
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Cerrar AIO y volver a abrirla (para poner una configuración importada): la nueva espera a que esta termine de cerrarse, porque al
 * cerrar se guardan cosas; si no, se escribirían encima de lo importado.
 */
object Reinicio {
    private const val Espera = "--aio-espera="

    /** El programa de AIO (null: abierta desde el código, no se puede volver a abrir sola). */
    fun programa(): File? = when (val i = Instalacion.deEstaPc()) {
        is Instalacion.Portable -> i.programa
        is Instalacion.Instalada -> i.programa
        Instalacion.NoSePuede -> null
    }

    /** Abre [programa] a la espera de que esta se cierre. */
    fun programar(programa: File): Boolean = runCatching {
        ProcessBuilder(programa.path, Espera + ProcessHandle.current().pid()).directory(programa.parentFile).start(); true
    }.getOrDefault(false)

    /** Lo primero al abrir: si se viene de un reinicio, espera a la anterior (a lo más 30 s). */
    fun esperar(args: Array<String>) {
        val pid = args.firstOrNull { it.startsWith(Espera) }?.removePrefix(Espera)?.toLongOrNull() ?: return
        runCatching { ProcessHandle.of(pid).ifPresent { it.onExit().get(30, TimeUnit.SECONDS) } }
    }
}
