package com.aio.entrada

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import java.awt.Point
import java.awt.Toolkit
import java.awt.image.BufferedImage

/**
 * ¿Quién mueve el enfoque: el ratón o el control? Al navegar con el control la pantalla se desplaza por debajo del puntero, y
 * Compose avisa que «el ratón entró» en cada cosa que le pasa por debajo aunque nadie lo toque. Desde que se usa el control (o las
 * flechas) el ratón deja de contar y se esconde, hasta que se mueve [Umbral] puntos de verdad o se hace clic.
 */
internal object RatonDeVerdad {
    /** Lo que tiembla un ratón apoyado en la mesa, o un puntero cuando se pulsa un botón de la consola. */
    const val Umbral = 8f

    /** El ratón cuenta: se movió después de la última vez que se usó el control. */
    var manda by mutableStateOf(true)
        private set

    /** Cambia cada vez que el ratón vuelve a mandar. */
    var vuelta = 0
        private set

    private var donde: Offset? = null
    private var quieto: Offset? = null

    /** Se movió el enfoque con el control o el teclado. */
    fun alNavegar() { quieto = donde; if (manda) manda = false }

    /** El ratón se queda quieto en [p]: no manda hasta moverse otra vez desde ahí (al cerrarse el salvapantallas). */
    fun reposar(p: Offset?) { if (p != null) donde = p; alNavegar() }

    /** Todo lo que hace el puntero, antes de que lo vea nadie más (lo llama la raíz de AIO). */
    fun anotar(e: PointerEvent) {
        // lo que cerró el salvapantallas no cuenta
        if (Toque.es(e) || e.changes.any { it.isConsumed }) return
        val p = e.changes.firstOrNull()?.position ?: return
        val clic = e.type == PointerEventType.Press
        if (e.type != PointerEventType.Move && e.type != PointerEventType.Enter && !clic) return
        donde = p
        if (manda) return
        // la primera noticia del ratón después de abrir AIO o de volver a su ventana: desde ahí se mide
        val desde = quieto ?: p.also { quieto = it }
        if (clic || (p - desde).getDistance() > Umbral) { vuelta++; manda = true }
    }

    internal fun olvidar() { manda = true; donde = null; quieto = null }
}

private val SinPuntero by lazy {
    runCatching { PointerIcon(Toolkit.getDefaultToolkit().createCustomCursor(BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB), Point(0, 0), "aio-sin-puntero")) }.getOrDefault(PointerIcon.Default)
}

/** El puntero no se ve mientras se navega con el control o el teclado. */
internal fun Modifier.esconderPunteroQuieto(): Modifier = composed {
    if (RatonDeVerdad.manda || java.awt.GraphicsEnvironment.isHeadless()) this.pointerHoverIcon(PointerIcon.Default) else this.pointerHoverIcon(SinPuntero, overrideDescendants = true)
}
