package com.aio.entrada

import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerType
import java.awt.event.MouseEvent

/**
 * ¿Lo hizo un dedo? En Windows, Java convierte cada toque en un clic de ratón y Compose ya no los distingue: la única seña es un
 * campo interno de MouseEvent (el paquete java.awt.event se abre al arrancar, ver jvmArgs en composeApp/build.gradle.kts). Si no
 * se puede leer, cuenta como ratón.
 */
internal object Toque {
    private val campo = runCatching { MouseEvent::class.java.getDeclaredField("causedByTouchEvent").apply { isAccessible = true } }.getOrNull()

    fun es(e: MouseEvent): Boolean = runCatching { campo?.getBoolean(e) == true }.getOrDefault(false)

    fun es(e: PointerEvent): Boolean = e.changes.any { it.type == PointerType.Touch } || (e.nativeEvent as? MouseEvent)?.let(::es) == true
}
