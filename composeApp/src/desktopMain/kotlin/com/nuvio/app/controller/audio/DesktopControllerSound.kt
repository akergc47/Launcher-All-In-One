/*
 * Ported from NuvioDeck (https://github.com/kllakm/NuvioDeck), GPLv3.
 */
package com.nuvio.app.controller.audio

import com.aio.ui.SonidosNavegacion

/** Los sonidos de Nuvio son el de AIO: el mismo clic, con su volumen y su límite al moverse rápido. */
internal object DesktopControllerSound : ControllerSoundPlayer.Backend {
    fun install() {
        ControllerSoundSettings.ensureLoaded()
        ControllerSoundPlayer.backend = this
    }

    fun uninstall() {
        if (ControllerSoundPlayer.backend === this) ControllerSoundPlayer.backend = null
    }

    override fun playNavigate() { if (ControllerSoundSettings.isEnabled()) SonidosNavegacion.mover() }
    override fun playSelect() { if (ControllerSoundSettings.isEnabled()) SonidosNavegacion.elegir() }
    override fun playBack() { if (ControllerSoundSettings.isEnabled()) SonidosNavegacion.atras() }
}
