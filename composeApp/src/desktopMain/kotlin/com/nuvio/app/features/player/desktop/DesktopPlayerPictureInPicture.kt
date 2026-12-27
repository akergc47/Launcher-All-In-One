package com.nuvio.app.features.player.desktop

import androidx.compose.ui.unit.IntSize
import co.touchlab.kermit.Logger
import com.nuvio.app.features.settings.AppIconRepository
import java.awt.GraphicsEnvironment
import java.awt.KeyboardFocusManager
import java.awt.Rectangle
import java.awt.Window
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Coordinates the independent PiP window without moving the Compose/AWT Canvas. */
internal object DesktopPlayerPictureInPicture {
    private val log = Logger.withTag("DesktopPlayerPiP")
    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes.asStateFlow()

    @Volatile
    var isEnabled: Boolean = false
        private set

    private var host: NativePlayerHost? = null
    private var controller: NativePlayerController? = null
    internal var pipWindow: DesktopPlayerPipWindow? = null
    /** AIO: la imagen en imagen va dentro de la ventana de AIO (modo Xbox, o si así se eligió). */
    var dentroDeAio: () -> Boolean = { false }

    /** AIO: Windows no dejó la ventana pequeña en su lugar y la película pasó a la ventana de AIO. */
    var alPasarDentro: () -> Unit = {}
    private var dentro: PipDentroDeAio? = null

    /** AIO: ¿está ahora mismo dentro de la ventana de AIO? */
    val estaDentro: Boolean get() = dentro != null

    /** AIO: dónde está la película pequeña, en el monitor. */
    val limitesEnPantalla: Rectangle?
        get() = dentro?.panel?.takeIf { it.isShowing }?.let { Rectangle(it.locationOnScreen, it.size) } ?: pipWindow?.takeIf { it.isShowing }?.bounds
    private var windowTitle = ""
    private var lastVideoSize = IntSize.Zero
    private var transition = false
    private var lastToggleAtMs = 0L

    fun setHost(value: NativePlayerHost) = onEdt {
        host = value
    }

    fun setController(value: NativePlayerController) = onEdt {
        controller = value
    }

    /** AIO: el reproductor abierto (para que la música de AIO lo pause y lo siga en imagen en imagen). */
    fun controladorAio(): NativePlayerController? = controller

    fun setWindowTitle(title: String) = onEdt {
        windowTitle = title
        pipWindow?.updateWindowTitle(title)
    }

    fun update(isPlaying: Boolean, videoSize: IntSize) = onEdt {
        val cambio = lastVideoSize != videoSize
        lastVideoSize = videoSize
        if (cambio) dentro?.acomodar()
        pipWindow?.let { window ->
            if (videoSize.width > 0 && videoSize.height > 0) {
                val ratio = videoSize.width.toFloat() / videoSize.height.toFloat()
                if (window.aspectRatio == ratio) return@let
                window.aspectRatio = ratio
                runCatching {
                    val windowPointer = AwtNativeViewResolver.resolveNativeViewPointer(window)
                    NativePlayerBridge.setWindowAspectRatio(windowPointer, ratio)
                }.onFailure { error -> log.w(error) { "failed to update PiP aspect ratio" } }
                window.bounds = desktopPipBoundsForAspectRatio(window.bounds, ratio)
                window.revalidate()
            }
        }
    }

    fun toggle() = onEdt {
        if (!isSupportedHost()) return@onEdt
        if (transition) return@onEdt
        val now = System.currentTimeMillis()
        if (now - lastToggleAtMs < 300L) return@onEdt
        lastToggleAtMs = now
        log.d { "toggle enabled=$isEnabled host=${host != null} controller=${controller != null}" }
        if (isEnabled) restoreOnEdt() else enterOnEdt()
    }

    fun clear() = onEdt {
        if (transition || !isEnabled) return@onEdt
        restoreOnEdt()
    }

    /**
     * AIO: lleva la ventanita a una esquina de su monitor (0 arriba a la izquierda, 1 arriba a la derecha, 2 abajo a la
     * izquierda, 3 abajo a la derecha), deslizándola un cuarto de segundo.
     */
    fun moverAEsquina(esquina: Int) = onEdt {
        dentro?.let { d -> d.poner(d.lugar.enEsquina(esquina)); return@onEdt }
        val w = pipWindow ?: return@onEdt
        val pantalla = w.graphicsConfiguration.bounds
        val m = ToolkitInsets.get(w.graphicsConfiguration)
        val hastaX = if (esquina % 2 == 0) pantalla.x + m.left + 24 else pantalla.x + pantalla.width - m.right - w.width - 24
        val hastaY = if (esquina < 2) pantalla.y + m.top + 24 else pantalla.y + pantalla.height - m.bottom - w.height - margenDeAbajo(pantalla)
        val (desdeX, desdeY) = w.x to w.y
        val inicio = System.nanoTime()
        movimiento?.stop()
        movimiento = javax.swing.Timer(8) { e ->
            val t = ((System.nanoTime() - inicio) / 250e6).coerceAtMost(1.0)
            val k = 1 - (1 - t) * (1 - t) * (1 - t)
            if (pipWindow === w) w.setLocation((desdeX + (hastaX - desdeX) * k).toInt(), (desdeY + (hastaY - desdeY) * k).toInt())
            if (t >= 1.0 || pipWindow !== w) (e.source as javax.swing.Timer).stop()
        }.apply { start() }
    }

    /** AIO: un tamaño más grande (1) o más chico (-1), sin moverla de su esquina. */
    fun cambiarTamano(paso: Int) = onEdt {
        dentro?.let { d -> d.poner(d.lugar.conTamano(paso)); return@onEdt }
        val w = pipWindow ?: return@onEdt
        val pantalla = w.graphicsConfiguration.bounds
        val ancho = (w.width * if (paso > 0) 1.25 else 0.8).toInt().coerceIn(320, pantalla.width / 2)
        val alto = (ancho / w.aspectRatio).toInt()
        val x = if (w.x + w.width / 2 > pantalla.x + pantalla.width / 2) w.x + w.width - ancho else w.x
        val y = if (w.y + w.height / 2 > pantalla.y + pantalla.height / 2) w.y + w.height - alto else w.y
        w.setBounds(x, y, ancho, alto)
        w.validate()
        onEdtLuego { controller?.layoutNativeSubviews() }
    }

    /** AIO: la mueve con el dedo o el mouse cuando está dentro de AIO (la ventana aparte la mueve Windows). */
    fun arrastrarDentro(dx: Int, dy: Int) = onEdt { dentro?.arrastrar(dx, dy) }

    private fun onEdtLuego(accion: () -> Unit) = SwingUtilities.invokeLater(accion)

    /** AIO: la ventanita queda arriba de las indicaciones de botones, que van abajo a la derecha en todas las pantallas. */
    internal fun margenDeAbajo(pantalla: Rectangle): Int {
        val escala = minOf(pantalla.width / 1440f, pantalla.height / 810f).coerceAtLeast(0.5f)
        return (com.aio.shell.AltoBarraBotones.value * escala).toInt() + 12
    }

    private var movimiento: javax.swing.Timer? = null

    fun release() = onEdt {
        transition = true
        val window = pipWindow
        pipWindow = null
        isEnabled = false
        controller?.setPictureInPictureActive(false)
        window?.dispose()
        dentro?.quitar()
        dentro = null
        host = null
        controller = null
        lastVideoSize = IntSize.Zero
        transition = false
        notifyChanged()
    }

    private fun enterOnEdt() {
        val mainHost = host ?: return
        val player = controller ?: return
        if (!mainHost.isDisplayable) return
        if (dentroDeAio() && enterDentro(mainHost, player)) return

        transition = true
        val owner = currentWindow() ?: SwingUtilities.getWindowAncestor(mainHost)
        val window = DesktopPlayerPipWindow(
            ownerWindow = null,
            onCloseRequested = ::clear,
            onResized = { controller?.layoutNativeSubviews() },
            onFocusGained = { controller?.requestKeyboardFocus() },
        ).apply {
            aspectRatio = videoAspectRatio()
            updateWindowTitle(windowTitle)
            bounds = computeDefaultBounds(owner, aspectRatio)
            isAlwaysOnTop = true
            isVisible = true
            AppIconRepository.ensureLoaded()
            val iconKey = AppIconRepository.state.value.selected.key
            runCatching {
                val iconPath = "icons/app-icon-${iconKey}-transparent.png"
                val stream = Thread.currentThread().contextClassLoader.getResourceAsStream(iconPath)
                stream?.use { ImageIO.read(it) }?.let { image -> iconImages = listOf(image) }
            }.onFailure { error -> log.w(error) { "failed to set PiP window icon key=$iconKey" } }
        }
        pipWindow = window

        runCatching {
            val windowPointer = AwtNativeViewResolver.resolveNativeViewPointer(window)
            NativePlayerBridge.setWindowAspectRatio(windowPointer, window.aspectRatio)
            NativePlayerBridge.setWindowResizable(windowPointer, true)
            window.validate()
        }.onFailure { error -> log.w(error) { "failed to enable PiP native resize" } }

        val pipHost = window.videoHolderPanel
        log.d { "created window displayable=${window.isDisplayable} visible=${window.isVisible} pipHostDisplayable=${pipHost.isDisplayable}" }
        if (!pipHost.isDisplayable) {
            window.dispose()
            pipWindow = null
            transition = false
            return
        }
        if (!player.reparentSurface(pipHost)) {
            log.w { "native surface reparent failed; closing PiP window" }
            window.dispose()
            pipWindow = null
            transition = false
            return
        }
        player.setPictureInPictureActive(true)
        isEnabled = true
        log.d { "PiP entered" }
        transition = false
        notifyChanged()
        window.toFront()
        window.requestFocus()
        vigilarVentana(window)
    }

    /**
     * AIO: la película como una capa de la ventana de AIO. Es la misma técnica que a pantalla completa (el video cuelga de un
     * componente de esa ventana), así que funciona donde Windows no deja tener una segunda ventana encima.
     */
    private fun enterDentro(mainHost: NativePlayerHost, player: NativePlayerController): Boolean {
        val duena = SwingUtilities.getWindowAncestor(mainHost)?.takeIf { it is javax.swing.RootPaneContainer } ?: return false
        transition = true
        val d = PipDentroDeAio(duena, ::videoAspectRatio, { margenDeAbajo(Rectangle(duena.size)) }) { onEdtLuego { controller?.layoutNativeSubviews() } }
        if (!d.mostrar() || !player.reparentSurface(d.panel)) {
            log.w { "in-app PiP not available" }
            d.quitar()
            transition = false
            return false
        }
        dentro = d
        player.setPictureInPictureActive(true)
        isEnabled = true
        transition = false
        notifyChanged()
        return true
    }

    /** AIO: poco después de abrir la ventana pequeña se revisa que siga en su lugar; si Windows la agrandó o la escondió, va dentro. */
    private fun vigilarVentana(window: DesktopPlayerPipWindow) {
        if (DesktopHostOs.current != DesktopHostOs.WINDOWS) return
        val pedido = Rectangle(window.bounds)
        javax.swing.Timer(900) {
            if (pipWindow !== window || !isEnabled || transition) return@Timer
            val pantalla = window.graphicsConfiguration.bounds
            // si el usuario la agrandó en ese segundo, sigue siendo suya: solo cuenta lo que llena la pantalla
            if (!pipFueraDeLugar(pedido, window.bounds, pantalla, window.isShowing, PipDentroDeAio.ocultaPorWindows(window))) return@Timer
            log.w { "PiP window misplaced by the shell: ${window.bounds} instead of $pedido" }
            val mainHost = host ?: return@Timer
            val player = controller ?: return@Timer
            pipWindow = null
            if (enterDentro(mainHost, player)) { window.isVisible = false; window.dispose(); alPasarDentro() } else pipWindow = window
        }.apply { isRepeats = false; start() }
    }

    private fun restoreOnEdt() {
        dentro?.let { restoreDentro(it); return }
        val window = pipWindow ?: return
        val mainHost = host
        val player = controller

        transition = true
        if (mainHost != null && mainHost.isDisplayable && player != null) {
            val restored = player.reparentSurface(mainHost)
            log.d { "restoring PiP native surface success=$restored" }
            mainHost.requestFocusInWindow()
        }
        player?.setPictureInPictureActive(false)
        runCatching {
            val windowPointer = AwtNativeViewResolver.resolveNativeViewPointer(window)
            NativePlayerBridge.setWindowResizable(windowPointer, false)
        }
        window.isVisible = false
        window.dispose()
        pipWindow = null
        isEnabled = false
        transition = false
        notifyChanged()
    }

    private fun restoreDentro(d: PipDentroDeAio) {
        val mainHost = host
        val player = controller
        transition = true
        if (mainHost != null && mainHost.isDisplayable && player != null) {
            player.reparentSurface(mainHost)
            mainHost.requestFocusInWindow()
        }
        player?.setPictureInPictureActive(false)
        d.quitar()
        dentro = null
        isEnabled = false
        transition = false
        notifyChanged()
    }

    private fun isSupportedHost(): Boolean =
        DesktopHostOs.current == DesktopHostOs.WINDOWS ||
            DesktopHostOs.current == DesktopHostOs.MACOS

    private fun videoAspectRatio(): Float =
        if (lastVideoSize.width > 0 && lastVideoSize.height > 0) {
            lastVideoSize.width.toFloat() / lastVideoSize.height.toFloat()
        } else {
            16f / 9f
        }

    private fun computeDefaultBounds(window: Window?, aspectRatio: Float): Rectangle {
        val configuration = window?.graphicsConfiguration
            ?: GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration
        val screen = configuration.bounds
        val insets = ToolkitInsets.get(configuration)
        val size = desktopPipBoundsForAspectRatio(Rectangle(0, 0, 480, 180), aspectRatio)
        return Rectangle(
            screen.x + screen.width - insets.right - size.width - 24,
            screen.y + screen.height - insets.bottom - size.height - margenDeAbajo(screen),
            size.width,
            size.height,
        )
    }

    private fun currentWindow(): Window? =
        KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
            ?: Window.getWindows().firstOrNull { it.isDisplayable && it.isVisible }

    private fun onEdt(action: () -> Unit) {
        if (SwingUtilities.isEventDispatchThread()) action() else SwingUtilities.invokeLater(action)
    }

    private fun notifyChanged() {
        _changes.value += 1
    }
}

private object ToolkitInsets {
    fun get(configuration: java.awt.GraphicsConfiguration): java.awt.Insets =
        runCatching { java.awt.Toolkit.getDefaultToolkit().getScreenInsets(configuration) }
            .getOrElse { java.awt.Insets(0, 0, 0, 0) }
}
