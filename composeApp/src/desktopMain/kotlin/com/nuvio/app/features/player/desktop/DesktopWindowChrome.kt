package com.nuvio.app.features.player.desktop

import androidx.compose.ui.awt.ComposeWindow
import java.awt.Window

private const val NuvioWindowBackgroundRgb = 0x0D0D0D
private const val NuvioWindowTextRgb = 0xF5F7F8

/**
 * Configures Apple's native full-window-content title bar before AWT creates the
 * NSWindow peer. The native traffic-light controls and standard window behavior
 * stay owned by macOS, while the Compose content can render under the title bar.
 */
internal fun configureMacosWindowBeforePeer(window: ComposeWindow) {
    if (DesktopHostOs.current != DesktopHostOs.MACOS) return

    check(!window.isDisplayable) {
        "macOS window chrome must be configured before the native peer is created"
    }
    window.rootPane.apply {
        putClientProperty("apple.awt.fullWindowContent", true)
        putClientProperty("apple.awt.transparentTitleBar", true)
        putClientProperty("apple.awt.windowTitleVisible", false)
    }
}

internal fun applyNativeDesktopWindowChrome(window: Window) {
    if (DesktopHostOs.current != DesktopHostOs.WINDOWS || !window.isDisplayable) return
    applyWindowsWindowChrome(window)
}

private fun applyWindowsWindowChrome(window: Window) {
    runCatching {
        val hwnd = AwtNativeViewResolver.resolveNativeViewPointer(window)
        // AIO: sin cargar el puente nativo; si no se puede, con él como antes
        if (VentanaWindows.colores(hwnd, true, NuvioWindowBackgroundRgb, NuvioWindowBackgroundRgb, NuvioWindowTextRgb)) return@runCatching
        NativePlayerBridge.applyWindowChrome(
            windowHwnd = hwnd,
            darkMode = true,
            captionColorRgb = NuvioWindowBackgroundRgb,
            borderColorRgb = NuvioWindowBackgroundRgb,
            textColorRgb = NuvioWindowTextRgb,
        )
    }
}
