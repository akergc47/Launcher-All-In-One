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
import com.aio.configuracion.GrupoAjustes
import com.aio.configuracion.NivelAjustes
import com.aio.configuracion.PaginaAjustes
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.OrdenDescubrir
import com.aio.shell.Seccion
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import com.aio.prueba.enHiloUi

/** La app entera sin ventana: navegación con teclas y que el Inicio se dibuje igual que su ilustración. */
class AppAioTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }

    private fun tecla(escena: ImageComposeScene, tecla: Key, alt: Boolean = false) {
        escena.sendKeyEvent(KeyEvent(tecla, KeyEventType.KeyDown, isAltPressed = alt))
        escena.sendKeyEvent(KeyEvent(tecla, KeyEventType.KeyUp, isAltPressed = alt))
        escena.render(0)
    }

    private fun escena(estado: EstadoAio, registro: RegistroMedidas? = null, juegos: EstadoJuegos = EstadoJuegos()) =
        ImageComposeScene(1440, 810, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) {
                AppAio(cine = com.aio.datos.MotorCineMuestra(), abrirEnlace = {}, estado = estado, juegos = juegos)
            }
        }

    private fun guardar(escena: ImageComposeScene, nombre: String, registro: RegistroMedidas? = null) {
        escena.render(1_000_000L)
        val img = escena.render(741_000_000L)
        File(salida, "$nombre.png").writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        registro?.let { File(salida, "$nombre.medidas.json").writeText(it.json()) }
    }

    @Test fun inicioDeLaAppIgualAlDeLaIlustracion() = enHiloUi {
        val registro = RegistroMedidas()
        val e = escena(EstadoAio(persistir = false), registro)
        try { e.render(0); guardar(e, "App_Main", registro) } finally { e.close() }
    }

    @Test fun seNavegaConElTeclado() = enHiloUi {
        val estado = EstadoAio(persistir = false)
        val e = escena(estado)
        try {
            e.render(0)
            tecla(e, Key.E)
            tecla(e, Key.Q)
            assertEquals(Seccion.Inicio, estado.seccion, "LB/RB (Q/E) ya no cambian de sección")
            tecla(e, Key.DirectionRight)
            tecla(e, Key.DirectionRight)
            assertEquals(2, estado.enfocadoInicio, "la cruceta mueve el enfoque del Inicio")
            // Configuración se abre desde el menú lateral (Configuración › General)
            tecla(e, Key.MoveHome)
            assertEquals(true, estado.menuPrincipal, "Inicio (Guía) abre el menú lateral")
            // sin Música en esta prueba: Inicio, Biblioteca, Descubrir, Descargas, Cine, Buscar, Notificaciones, Configuración
            repeat(7) { tecla(e, Key.DirectionDown) }
            tecla(e, Key.Enter)
            tecla(e, Key.Enter)
            assertEquals(Encima.Configuracion, estado.encima, "Configuración › Pantalla y sonido")
            assertEquals(GrupoAjustes.PantallaSonido, estado.ajustes.grupo)
            tecla(e, Key.E)
            assertEquals(GrupoAjustes.PantallaSonido, estado.ajustes.grupo, "RB no cambia de grupo de Configuración")
            tecla(e, Key.PageDown)
            assertEquals(GrupoAjustes.Controles, estado.ajustes.grupo, "RT: grupo siguiente")
            tecla(e, Key.DirectionDown)
            repeat(3) { tecla(e, Key.DirectionDown) }
            assertEquals(PaginaAjustes.Puntero, estado.ajustes.pagina, "la cruceta recorre la lista de páginas")
            tecla(e, Key.Enter)
            assertEquals(NivelAjustes.Pagina, estado.ajustes.nivel, "A entra a la página")
            tecla(e, Key.DirectionDown)
            guardar(e, "App_Configuracion_enfoque")
            tecla(e, Key.Escape)
            assertEquals(NivelAjustes.Paginas, estado.ajustes.nivel, "B vuelve a la lista")
            tecla(e, Key.Escape)
            assertEquals(NivelAjustes.Grupos, estado.ajustes.nivel, "B vuelve a la barra de grupos")
            tecla(e, Key.Escape)
            assertEquals(Encima.Nada, estado.encima, "B cierra Configuración")
        } finally { e.close() }
    }

    @Test fun juegosConElTeclado() = enHiloUi {
        val estado = EstadoAio(persistir = false)
        val juegos = EstadoJuegos()
        val e = escena(estado, juegos = juegos)
        try {
            e.render(0)
            estado.seccion = Seccion.Juegos
            e.render(0)
            assertEquals(PestanaJuegos.Biblioteca, juegos.pestana, "Juegos abre directo en la biblioteca (sin pantalla de tema)")
            tecla(e, Key.F)
            assertEquals(true, juegos.biblioteca.panelAbierto, "Y abre y cierra «Filtrar y ordenar»")
            e.render(500_000_000L)
            guardar(e, "App_JuegosBiblioteca")
            tecla(e, Key.PageDown)
            assertEquals(PestanaJuegos.Descubrir, juegos.pestana, "RT: pestaña siguiente")
            e.render(500_000_000L)
            guardar(e, "App_JuegosDescubrir")
            // en Descubrir LB/RB (Q/E) cambian el orden (como dicen sus pistas), LT/RT siguen cambiando de pestaña y Y abre los filtros
            tecla(e, Key.E)
            assertEquals(PestanaJuegos.Descubrir, juegos.pestana, "RB no cambia de pestaña")
            assertEquals(OrdenDescubrir.RecienEstrenados, juegos.descubrir.orden, "RB en Descubrir: siguiente orden (sin fechas de fuente, «Recién agregados» no se ofrece)")
            tecla(e, Key.F)
            assertEquals(true, juegos.descubrir.panelFiltros)
            e.render(500_000_000L)
            guardar(e, "App_JuegosDescubrirFiltros")
            tecla(e, Key.Escape)
            assertEquals(false, juegos.descubrir.panelFiltros, "B cierra el panel")
            tecla(e, Key.PageDown)
            assertEquals(PestanaJuegos.Descargas, juegos.pestana, "RT en Descubrir: pestaña siguiente")
            e.render(0)
            tecla(e, Key.PageDown)
            assertEquals(PestanaJuegos.Estadisticas, juegos.pestana, "RT en Descargas: Estadísticas")
            e.render(500_000_000L)
            guardar(e, "App_JuegosEstadisticas")
            tecla(e, Key.PageDown)
            assertEquals(PestanaJuegos.Biblioteca, juegos.pestana, "RT en la última pestaña vuelve a la primera")
            // con una edición abierta aparece «Agregar» al final; Y cambia la vista; B regresa sin cerrarla
            juegos.agregar = com.aio.juegos.EdicionAgregar({ "" }, enLinea = false)
            juegos.pestana = PestanaJuegos.Estadisticas
            e.render(0)
            tecla(e, Key.PageDown)
            assertEquals(PestanaJuegos.Agregar, juegos.pestana, "RT: Agregar después de Estadísticas")
            e.render(500_000_000L)
            guardar(e, "App_JuegosAgregar")
            tecla(e, Key.F)
            assertEquals(com.aio.juegos.VistaImagenes.Mosaico, juegos.agregar?.ui?.vista, "Y: siguiente vista")
            tecla(e, Key.Escape)
            assertEquals(PestanaJuegos.Biblioteca, juegos.pestana, "B regresa a la Biblioteca")
            assertNotNull(juegos.agregar, "la edición sigue abierta")
            cerrarAgregar(juegos)
            assertEquals(null, juegos.agregar)
            juegos.abrirPestana(PestanaJuegos.Biblioteca)
            e.render(0)
            tecla(e, Key.Escape)
            assertEquals(false, juegos.biblioteca.panelAbierto, "B primero cierra el panel")
            tecla(e, Key.Escape)
            assertEquals(Seccion.Juegos, estado.seccion, "B sin nada abierto no cambia de sección…")
            assertEquals(true, estado.menuPrincipal, "…abre el menú lateral")
        } finally { e.close() }
    }

    /** Rendimiento en juego: «Atajo de Lossless Scaling» espera la combinación y la guarda; Esc cancela. */
    @Test fun atajoDeLosslessConElTeclado() = enHiloUi {
        val estado = EstadoAio(persistir = false).apply { abrirConfiguracion(PaginaAjustes.AlJugar) }
        val registro = RegistroMedidas()
        val e = escena(estado, registro)
        try {
            e.render(0)
            // Juegos › Mientras juegas con el enfoque en la lista: → entra a la página (primera fila) y tres abajo está el atajo
            tecla(e, Key.DirectionRight)
            repeat(2) { tecla(e, Key.DirectionDown) }
            assertEquals("atajoLossless", estado.ajustes.mapa.enfocado)
            guardar(e, "App_AtajoEnfocado")
            tecla(e, Key.Enter)
            guardar(e, "App_AtajoEsperando", registro)
            assert("Presiona el atajo…" in registro.json()) { "A en la fila espera el atajo" }
            e.sendKeyEvent(KeyEvent(Key.L, KeyEventType.KeyDown, isCtrlPressed = true, isAltPressed = true))
            e.sendKeyEvent(KeyEvent(Key.L, KeyEventType.KeyUp, isCtrlPressed = true, isAltPressed = true))
            e.render(0)
            guardar(e, "App_AtajoNuevo", registro)
            assert("Ctrl+Alt+L" in registro.json()) { "el atajo nuevo se ve en la fila" }
            assertEquals(Encima.Configuracion, estado.encima, "la combinación no cierra Configuración")
            // otra vez: Esc cancela sin cerrar Configuración y deja el atajo como estaba
            tecla(e, Key.Enter)
            tecla(e, Key.Escape)
            assertEquals(Encima.Configuracion, estado.encima, "Esc solo cancela la espera")
            guardar(e, "App_AtajoCancelado", registro)
            assert("Ctrl+Alt+L" in registro.json() && "Presiona el atajo…" !in registro.json()) { "cancelado: el atajo sigue" }
            // y el teclado vuelve a mover AIO: Esc ahora regresa un nivel y, desde la barra, cierra Configuración
            repeat(3) { tecla(e, Key.Escape) }
            assertEquals(Encima.Nada, estado.encima, "después de esperar el atajo, B vuelve a cerrar Configuración")
        } finally { e.close() }
    }
}
