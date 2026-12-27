package com.aio.prueba

import java.lang.reflect.InvocationTargetException
import javax.swing.SwingUtilities

/**
 * Corre [bloque] en el hilo de la interfaz (EDT), como en la app. Compose de escritorio manda ahí los avisos
 * atrasados del RectManager (dispatchCallbacks → defragment); si la escena se maneja desde el hilo de la prueba,
 * los dos se cruzan y a veces falla con «LayoutNode … not found in RectList» (CMP-10678). Así no hay carrera.
 */
fun <T> enHiloUi(bloque: () -> T): T {
    // quién manda (ratón o control) es de toda la app: que no pase de una prueba a otra
    com.aio.entrada.RatonDeVerdad.olvidar()
    if (SwingUtilities.isEventDispatchThread()) return bloque()
    var resultado: Result<T>? = null
    try {
        SwingUtilities.invokeAndWait { resultado = runCatching(bloque) }
    } catch (e: InvocationTargetException) {
        throw e.cause ?: e
    }
    // las imágenes de Skia de la escena se sueltan al recoger la memoria: si no, se juntan las de todas las pruebas
    System.gc()
    return resultado!!.getOrThrow()
}
