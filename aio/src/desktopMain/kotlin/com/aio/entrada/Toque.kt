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

    /** Hay un dedo apoyado. */
    @Volatile private var abajo = false
    /** La última vez que un dedo tocó, se movió o se levantó. */
    @Volatile private var ultimo = Long.MIN_VALUE / 2

    /** Anota lo que hace el dedo (lo llama la raíz de AIO con cada evento, y cada lista que se arrastra). */
    fun anotar(e: PointerEvent) {
        if (!abajo && !es(e)) return
        // con el dedo apoyado, los movimientos ya no traen la seña de Windows: siguen siendo de él hasta que se levanta
        abajo = e.changes.any { it.pressed }
        ultimo = System.nanoTime()
    }

    /**
     * ¿Lo que pasa ahora viene de un dedo? Al levantarlo, Windows deja el puntero ahí y manda «el ratón entró en este control»: eso no
     * es que alguien haya pasado el ratón, y no debe mover el enfoque.
     */
    fun reciente(ms: Long = 700): Boolean = abajo || System.nanoTime() - ultimo < ms * 1_000_000L

    /** Olvida al dedo (las pruebas, entre una y otra). */
    fun olvidar() { abajo = false; ultimo = Long.MIN_VALUE / 2 }
}
