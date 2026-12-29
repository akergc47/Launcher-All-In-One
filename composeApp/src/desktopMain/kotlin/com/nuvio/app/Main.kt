package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.aio.sistema.RegistroDeArranque
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.awt.SwingWindow
import androidx.compose.ui.configureSwingGlobalsForCompose
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import kotlinx.coroutines.delay
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.ui.unit.dp
import com.aio.app.AppAio
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.nuvio.app.core.deeplink.handleAppUrl
import com.nuvio.app.core.diagnostics.SentryConfig
import com.nuvio.app.core.diagnostics.SentryInitializer
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.core.ui.ProvideDesktopWindowInsets
import com.nuvio.app.core.ui.platformTouchScroll
import com.nuvio.app.features.discordrpc.DiscordPresenceManager
import com.nuvio.app.features.p2p.P2pStreamingEngine
import com.nuvio.app.features.player.PlatformPlayerSurface
import com.nuvio.app.features.player.desktop.DesktopAppFullscreenController
import com.nuvio.app.features.player.desktop.DesktopHostOs
import com.nuvio.app.features.player.desktop.NativePlayerBridge
import com.nuvio.app.features.player.desktop.applyNativeDesktopWindowChrome
import com.nuvio.app.features.player.desktop.configureMacosWindowBeforePeer
import com.nuvio.app.features.player.desktop.installDesktopAppFullscreenShortcuts
import com.nuvio.app.features.player.desktop.macosTitleBarDoubleClick
import com.nuvio.app.features.player.desktop.MacosAppMenuBar
import com.nuvio.app.features.player.desktop.registerDesktopAppFullscreenToggle
import com.nuvio.app.features.player.desktop.trackMaximizedBoundsForCurrentScreen
import com.nuvio.app.features.settings.applyDesktopRendererPreference
import java.awt.Desktop
import javax.imageio.ImageIO
import java.awt.Color as AwtColor
import javax.swing.JComponent

private val NuvioDesktopNativeBackground = AwtColor(0x0D, 0x0D, 0x0D)
private const val MacosDarkAquaAppearance = "NSAppearanceNameDarkAqua"

@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    RegistroDeArranque.marca("Java lista")
    // AIO: antes que nada lea ajustes, se espera a la AIO anterior (reinicio) y se pone lo que se pidió importar
    com.aio.sistema.Reinicio.esperar(args)
    runCatching { com.aio.datos.Rutas.datos }
    // si ya hay una AIO en la bandeja (se está jugando), se muestra esa y esta se cierra
    if (com.aio.sistema.AvisoDeRegreso.mostrarLaQueYaEsta()) com.aio.sistema.AvisoDeRegreso.terminar()
    // On Linux, initialize GTK BEFORE AWT/Compose/Skia to prevent GdkDisplayManager
    // type registration conflict (Skiko partially loads GDK without full GTK init).
    if (System.getProperty("os.name", "").lowercase().contains("linux")) {
        runCatching { NativePlayerBridge.initGtkEarly() }
    }
    applyDesktopRendererPreference()
    // AIO: sin clave de Sentry (nunca la trae) no hay a quién avisar: ni se carga
    if (SentryConfig.DESKTOP_DSN.isNotBlank()) SentryInitializer.start()
    configureDesktopChrome()
    configureLinuxSwingGlobalsBeforeAwt()
    installDesktopOpenUriHandler()
    handleDesktopLaunchArgs(args)
    // AIO: el puente nativo (libmpv), el motor web, el perfil de Nuvio y la presencia de Discord esperan a que se use Cine (ver
    // ArranqueCine y MotorCineNuvio.preparar): abrir AIO no depende de ellos
    RegistroDeArranque.marca("Ajustes leídos")

    application {
        val smokePlayerUrl = (
            System.getProperty("nuvio.desktop.smokePlayerUrl")
                ?: System.getenv("NUVIO_DESKTOP_SMOKE_PLAYER_URL")
            )
            ?.takeIf { it.isNotBlank() }
        // AIO abre siempre en pantalla completa, sin bordes, en el monitor principal que detecta Windows (no recuerda
        // una posición ni un tamaño anteriores: ese era el origen de ventanas más grandes que la pantalla).
        val principal = remember { pantallaPrincipal() }
        val maxScreenBounds = remember {
            runCatching {
                java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
            }.getOrNull()
        }
        // Maximizada al empezar: si luego se sale de la pantalla completa (F11), vuelve a quedar dentro del monitor
        val initialPlacement = if (DesktopHostOs.current == DesktopHostOs.MACOS) WindowPlacement.Floating else WindowPlacement.Maximized
        val windowState = rememberWindowState(
            width = (maxScreenBounds?.width ?: principal?.ancho ?: 1280).dp,
            height = (maxScreenBounds?.height ?: principal?.alto ?: 820).dp,
            position = principal?.let { WindowPosition.Absolute(x = it.x.dp, y = it.y.dp) } ?: WindowPosition.PlatformDefault,
            placement = initialPlacement,
        )
        val fullscreenController = remember { DesktopAppFullscreenController() }
        val aioIcono = remember {
            runCatching {
                Thread.currentThread().contextClassLoader.getResourceAsStream("icons/aio-app-icon.png")?.use { ImageIO.read(it) }
            }.getOrNull()?.let { androidx.compose.ui.graphics.painter.BitmapPainter(it.toComposeImageBitmap()) }
        }
        val closeApplication = {
            P2pStreamingEngine.shutdown()
            DiscordPresenceManager.shutdown()
            if (SentryConfig.DESKTOP_DSN.isNotBlank()) SentryInitializer.close()
            exitApplication()
        }

        SwingWindow(
            onCloseRequest = closeApplication,
            title = if (smokePlayerUrl == null) "AIO" else "Nuvio Player Smoke",
            state = windowState,
            icon = aioIcono,
            init = ::configureMacosWindowBeforePeer,
        ) {
            MacosAppMenuBar(
                onCloseRequest = closeApplication,
                onMinimizeRequest = { windowState.isMinimized = true },
            )
            SideEffect {
                window.background = NuvioDesktopNativeBackground
                window.rootPane.background = NuvioDesktopNativeBackground
                window.contentPane.background = NuvioDesktopNativeBackground
                (window.contentPane as? JComponent)?.isOpaque = true
            }
            LaunchedEffect(window) {
                // AIO: el ícono de AIO (el cubo). Los tamaños chicos van dibujados aparte (cubo más grande y sin esferas)
                // para que se distinga en la barra de tareas y en Alt+Tab; Windows elige el que necesita.
                val iconImages = listOf("-16", "-20", "-24", "-32", "-40", "-48", "-64", "").mapNotNull { suffix ->
                    runCatching {
                        Thread.currentThread().contextClassLoader.getResourceAsStream("icons/aio-app-icon$suffix.png")?.use { stream ->
                            ImageIO.read(stream)
                        }
                    }.getOrNull()
                }
                if (iconImages.isNotEmpty()) window.iconImages = iconImages
            }

            LaunchedEffect(window) {
                applyNativeDesktopWindowChrome(window)
                installLinuxExtendedMouseButtons()
                installWindowsTouchScroll()
                // AIO: pantalla completa sin bordes en el monitor donde está la ventana (el principal). En Windows se
                // emula de forma nativa y no la refleja WindowPlacement, así que se aplica cuando ya existe la ventana.
                fullscreenController.applyRestoredFullscreenState(window, windowState, true)
            }
            LaunchedEffect(window) {
                // Si cambia el monitor principal de Windows (se conecta o se quita una pantalla, se cambia cuál es la
                // principal, su resolución…) AIO se reacomoda a él; si no cambia, no se toca la ventana.
                var firma = pantallaPrincipal()
                while (true) {
                    delay(2_000)
                    // en la bandeja por un juego: el monitor se revisa al volver
                    com.aio.sistema.Jugando.esperar()
                    val ahora = pantallaPrincipal() ?: continue
                    if (ahora == firma) continue
                    // minimizada (por ejemplo, mientras corre un juego): se reacomoda al volver
                    val minimizada = windowState.isMinimized ||
                        ((window as? java.awt.Frame)?.extendedState ?: 0) and java.awt.Frame.ICONIFIED != 0
                    if (minimizada) continue
                    firma = ahora
                    // si se salió de la pantalla completa con F11 no se mueve nada: la ventana sigue en su monitor
                    if (!fullscreenController.isFullscreen(window, windowState)) continue
                    window.bounds = ahora.rectanguloInterior()
                    delay(150)
                    fullscreenController.refitToScreen(window, windowState)
                }
            }
            DisposableEffect(window, windowState) {
                val unregisterFullscreenToggle = registerDesktopAppFullscreenToggle(
                    handler = { targetWindow ->
                        if (targetWindow == null || targetWindow === window) {
                            fullscreenController.toggle(window, windowState)
                        }
                    },
                    isFullscreen = { targetWindow ->
                        (targetWindow == null || targetWindow === window) &&
                            fullscreenController.isFullscreen(window, windowState)
                    },
                )
                val uninstallFullscreenShortcuts = installDesktopAppFullscreenShortcuts(window)
                val untrackMaximizedBounds = window.trackMaximizedBoundsForCurrentScreen()
                onDispose {
                    fullscreenController.dispose(window)
                    uninstallFullscreenShortcuts()
                    untrackMaximizedBounds()
                    unregisterFullscreenToggle()
                }
            }

            if (smokePlayerUrl == null) {
                ClickableHandCursor(window)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .platformTouchScroll()
                        .macosTitleBarDoubleClick(window = window, windowState = windowState),
                ) {
                    ProvideDesktopWindowInsets(
                        isFullscreen = windowState.placement == WindowPlacement.Fullscreen,
                    ) {
                        MiddleClickAutoscroll {
                            // el primer cuadro solo lleva el logo: se ve algo enseguida, y AIO se arma en el siguiente
                            var conLogo by remember { mutableStateOf(true) }
                            LaunchedEffect(Unit) {
                                withFrameNanos { }
                                RegistroDeArranque.marca("Ventana con el logo")
                                withFrameNanos { }
                                conLogo = false
                            }
                            if (conLogo) { LogoAlAbrir(aioIcono); return@MiddleClickAutoscroll }
                            // AIO es la ventana; Cine usa los repositorios y el reproductor de Nuvio con el diseño de AIO
                            val cine = remember { com.aio.cine.nuvio.MotorCineNuvio() }
                            // Música: YouTube Music, «En mi PC» y el audio con la misma libmpv que trae Cine (sin video)
                            val musica = remember { com.aio.musica.motor.MotorMusicaReal(com.aio.musica.motor.ReproductorMpv(::rutaLibmpvAio)) }
                            AppAio(
                                cine = cine, abrirEnlace = ::abrirEnNavegador, musica = musica,
                                rutaLibmpv = ::rutaLibmpvAio,
                                alCerrarAio = closeApplication,
                            )
                        }
                    }
                }
            } else {
                // The player surface reads LocalNuvioPlatformDensity, which only
                // NuvioTheme provides — the bare smoke harness must supply it too.
                NuvioTheme {
                    PlatformPlayerSurface(
                        sourceUrl = smokePlayerUrl,
                        modifier = Modifier.fillMaxSize(),
                        onControllerReady = {},
                        onSnapshot = {},
                        onError = {},
                    )
                }
            }
        }
    }
}

private fun configureDesktopChrome() {
    if (System.getProperty("os.name").contains("mac", ignoreCase = true)) {
        System.setProperty("apple.awt.application.appearance", MacosDarkAquaAppearance)
        // AWT only installs a window's JMenuBar in the macOS screen menu bar when this is set
        // before AWT starts; otherwise it would be drawn inside our full-window-content window.
        System.setProperty("apple.laf.useScreenMenuBar", "true")
    }
}

// application {} applies Compose's Swing globals, which on Linux include Skiko's
// display-scale detection (it sets sun.java2d.uiScale). AWT reads that property
// once, when its graphics environment starts, and installDesktopOpenUriHandler()
// starts it before application {} runs, which left the UI at 1x on HiDPI Linux
// desktops (#514). Apply the globals before anything touches AWT.
@OptIn(ExperimentalComposeUiApi::class)
private fun configureLinuxSwingGlobalsBeforeAwt() {
    if (DesktopHostOs.current != DesktopHostOs.LINUX) return
    if (System.getProperty("compose.application.configure.swing.globals") != "true") return
    // Skiko's detection overwrites sun.java2d.uiScale, so keep an explicitly
    // set scale (the documented #514 workaround) working by skipping it.
    configureSwingGlobalsForCompose(
        useAutoDpiOnLinux = System.getProperty("sun.java2d.uiScale") == null &&
            System.getProperty("skiko.linux.autodpi", "true") == "true",
    )
}

private fun installDesktopOpenUriHandler() {
    if (!Desktop.isDesktopSupported()) return
    val desktop = runCatching { Desktop.getDesktop() }.getOrNull() ?: return
    if (!desktop.isSupported(Desktop.Action.APP_OPEN_URI)) return

    runCatching {
        desktop.setOpenURIHandler { event ->
            event.uri
                ?.toString()
                ?.trim()
                ?.takeIf(::isDesktopAppUrl)
                ?.let(::handleAppUrl)
        }
    }
}

private fun handleDesktopLaunchArgs(args: Array<String>) {
    args.asSequence()
        .map(String::trim)
        .filter(::isDesktopAppUrl)
        .forEach(::handleAppUrl)
}

private fun isDesktopAppUrl(value: String): Boolean =
    value.startsWith("nuvio://", ignoreCase = true) ||
        value.startsWith("stremio://", ignoreCase = true)

/** AIO: lo primero que se ve, mientras se arma lo demás. Quieto: no gasta nada. */
@androidx.compose.runtime.Composable
private fun LogoAlAbrir(logo: androidx.compose.ui.graphics.painter.Painter?) {
    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF0B0D12)), contentAlignment = androidx.compose.ui.Alignment.Center) {
        if (logo != null) androidx.compose.foundation.Image(logo, null, Modifier.size(180.dp))
    }
}

/**
 * AIO: abre una página (claves de servicios). Hasta que exista el Navegador de AIO (bloque 6), en el navegador del
 * sistema.
 */
private fun abrirEnNavegador(url: String) {
    runCatching { if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(java.net.URI(url)) }
}

/** AIO: la libmpv que trae Cine (libmpv-2.dll en Windows); null si no se encuentra. */
internal fun rutaLibmpvAio(): String? = runCatching {
    com.nuvio.app.features.player.desktop.NativePlayerBridge.ensureLoaded()
    val dir = com.nuvio.app.features.player.desktop.NativePlayerBridge.nativeLibraryDirectory
    when (com.nuvio.app.features.player.desktop.DesktopHostOs.current) {
        com.nuvio.app.features.player.desktop.DesktopHostOs.WINDOWS -> dir?.resolve("libmpv-2.dll")?.takeIf { it.isFile }?.absolutePath ?: "libmpv-2.dll"
        com.nuvio.app.features.player.desktop.DesktopHostOs.MACOS -> dir?.resolve("libmpv.2.dylib")?.takeIf { it.isFile }?.absolutePath ?: "libmpv.2.dylib"
        else -> "libmpv.so.2"
    }
}.getOrNull()
