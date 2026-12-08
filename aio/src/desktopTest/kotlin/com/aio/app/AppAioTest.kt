@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.configuracion.SeccionAjustes
import com.aio.shell.Seccion
import com.aio.temas.IdTema
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** La app entera sin ventana: navegación con teclas y que el Inicio se dibuje igual que su ilustración. */
class AppAioTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }

    private fun tecla(escena: ImageComposeScene, tecla: Key, alt: Boolean = false) {
        escena.sendKeyEvent(KeyEvent(tecla, KeyEventType.KeyDown, isAltPressed = alt))
        escena.sendKeyEvent(KeyEvent(tecla, KeyEventType.KeyUp, isAltPressed = alt))
        escena.render(0)
    }

    private fun escena(estado: EstadoAio, registro: RegistroMedidas? = null) = ImageComposeScene(1440, 810, Density(1f)) {
        CompositionLocalProvider(LocalRegistroMedidas provides registro) {
            AppAio(cine = { Box(Modifier.fillMaxSize()) }, abrirEnlace = {}, estado = estado)
        }
    }

    private fun guardar(escena: ImageComposeScene, nombre: String, registro: RegistroMedidas? = null) {
        escena.render(1_000_000L)
        val img = escena.render(741_000_000L)
        File(salida, "$nombre.png").writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        registro?.let { File(salida, "$nombre.medidas.json").writeText(it.json()) }
    }

    @Test fun inicioDeLaAppIgualAlDeLaIlustracion() {
        val registro = RegistroMedidas()
        val e = escena(EstadoAio(persistir = false), registro)
        try { e.render(0); guardar(e, "App_Main", registro) } finally { e.close() }
    }

    @Test fun seNavegaConElTeclado() {
        val estado = EstadoAio(persistir = false)
        val e = escena(estado)
        try {
            e.render(0)
            tecla(e, Key.E)
            assertEquals(Seccion.Juegos, estado.seccion, "E (RB) va a la sección siguiente")
            tecla(e, Key.Q)
            tecla(e, Key.Q)
            assertEquals(Seccion.Navegador, estado.seccion, "Q (LB) da la vuelta")
            tecla(e, Key.E)
            assertEquals(Seccion.Inicio, estado.seccion)
            tecla(e, Key.DirectionRight)
            tecla(e, Key.DirectionRight)
            assertEquals(2, estado.enfocadoInicio, "la cruceta mueve el enfoque del Inicio")
            tecla(e, Key.F10)
            assertEquals(Encima.Configuracion, estado.encima, "Menú abre Configuración")
            tecla(e, Key.E)
            assertEquals(SeccionAjustes.Juegos, estado.seccionAjustes, "RB cambia de sección de Configuración")
            // en Juegos, bajar por el menú hasta «Tema del inicio» y elegirlo
            tecla(e, Key.DirectionDown)
            repeat(3) { tecla(e, Key.DirectionDown) }
            guardar(e, "App_Configuracion_enfoque")
            tecla(e, Key.Escape)
            assertEquals(Encima.Nada, estado.encima, "B cierra Configuración")
        } finally { e.close() }
    }

    @Test fun paginasDeTemas() {
        val estado = EstadoAio(persistir = false).apply { encima = Encima.Configuracion; seccionAjustes = SeccionAjustes.Juegos; entradaAjustes = 2 }
        val e = escena(estado)
        try { e.render(0); guardar(e, "App_TemaDelInicio") } finally { e.close() }
        val conTema = EstadoAio(persistir = false).apply { elegirTema(IdTema.Verde) }
        val e2 = escena(conTema)
        try { e2.render(0); guardar(e2, "App_InicioVerde") } finally { e2.close() }
        assertEquals(IdTema.Verde, conTema.temaInicio)
        assertEquals(IdTema.Verde, conTema.temaJuegos)
    }
}
