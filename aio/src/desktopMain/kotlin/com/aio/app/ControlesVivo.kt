package com.aio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import com.aio.configuracion.AccionesControles
import com.aio.configuracion.AccionesTeclado
import com.aio.configuracion.DatosControles
import com.aio.configuracion.apartadoControl
import com.aio.configuracion.apartadoTeclado
import com.aio.entrada.Aparato
import com.aio.entrada.AjustesControles
import com.aio.entrada.Boton
import com.aio.entrada.LocalControlesAio
import com.aio.entrada.LocalDespachador
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.NivelVibracion
import com.aio.entrada.PosicionTeclado
import com.aio.entrada.TipoEvento
import com.aio.entrada.VelocidadDesplazamiento
import com.aio.entrada.VelocidadPuntero
import com.aio.entrada.ZonaMuertaNav
import com.aio.entrada.ZonaMuertaPuntero
import com.aio.entrada.EstiloBotones
import kotlinx.coroutines.delay

/** Control › Control y botones con los controles de verdad. */
@Composable
internal fun controlVivo(estado: EstadoAio, conImagenEnImagen: Boolean = false): com.aio.configuracion.ContenidoPagina {
    val controles = LocalControlesAio.current
    val despachador = LocalDespachador.current
    val aj = estado.controles
    var esperando by remember { mutableStateOf<Boton?>(null) }
    var probando by remember { mutableStateOf(false) }
    val activo = controles?.activo
    val presionados = controles?.presionadosDe(activo?.id).orEmpty()

    // «Cambiar»: el siguiente botón del control que se presione ocupa el lugar; Esc o 8 s sin tocar nada lo cancelan
    DisposableEffect(esperando, despachador) {
        val b = esperando
        if (b != null && despachador != null) despachador.captura = { fisico ->
            aj.remapeo = AjustesControles.asignar(aj.remapeo, b, fisico)
            estado.guardar()
            esperando = null
        }
        onDispose { despachador?.captura = null }
    }
    // con el menú lateral abierto los botones son de él
    LaunchedEffect(estado.menuPrincipal) { if (estado.menuPrincipal) { esperando = null; probando = false } }
    LaunchedEffect(esperando) { if (esperando != null) { delay(8000); esperando = null } }
    ManejarEntrada(esperando != null) { e ->
        if (e.aparato == Aparato.Teclado && e.boton == Boton.B && e.tipo == TipoEvento.Pulsar) { esperando = null; true } else false
    }
    // «Probar botones»: mientras dura, los botones del control no mueven AIO (solo se ven en el dibujo); se apaga a los 8 s sin tocar nada
    ManejarEntrada(probando) { e -> e.aparato == Aparato.Control }
    // y L3 y R3 mantenidos tampoco abren la música ni la imagen en imagen mientras se prueban
    DisposableEffect(probando, despachador) {
        despachador?.mantenedor?.suspendido = probando
        onDispose { despachador?.mantenedor?.suspendido = false }
    }
    LaunchedEffect(probando, presionados) { if (probando) { delay(8000); probando = false } }

    return apartadoControl(
        DatosControles(
            lista = controles?.lista.orEmpty(),
            activo = activo,
            familia = controles?.familiaDeBotones() ?: aj.estiloBotones.familia ?: com.aio.entrada.FamiliaControl.Xbox,
            estilo = aj.estiloBotones,
            vibracion = aj.vibracion,
            zonaMuerta = aj.zonaMuertaNav,
            remapeo = aj.remapeo,
            presionados = presionados,
            probandoBotones = probando,
            esperando = esperando,
            elegido = aj.controlElegido != null,
            conImagenEnImagen = conImagenEnImagen,
            vueltaEnMenus = aj.vueltaEnMenus,
        ),
        AccionesControles(
            alElegirControl = { aj.controlElegido = it; estado.guardar() },
            alCambiarEstilo = { aj.estiloBotones = it; estado.guardar() },
            alCambiarVibracion = {
                aj.vibracion = it; estado.guardar()
                // se nota al elegir: un golpecito con la fuerza nueva
                controles?.pulsoDeNavegar()
            },
            alCambiarZona = { aj.zonaMuertaNav = it; estado.guardar() },
            alCambiarVuelta = { aj.vueltaEnMenus = it; estado.guardar() },
            alProbarBotones = { probando = !probando },
            alCambiarBoton = { esperando = if (esperando == it) null else it },
            alRestablecerBotones = { aj.remapeo = emptyMap(); estado.guardar() },
        ),
    )
}

/** Control › Teclado en pantalla y puntero. */
internal fun tecladoVivo(estado: EstadoAio): com.aio.configuracion.ContenidoPagina {
    val aj = estado.controles
    return apartadoTeclado(
        aj,
        AccionesTeclado(
            alCambiarAbrirSolo = { aj.tecladoAbrirSolo = it; estado.guardar() },
            alCambiarPosicion = { aj.tecladoPosicion = it; estado.guardar() },
            alCambiarPuntero = { aj.punteroActivo = it; estado.guardar() },
            alCambiarVelocidad = { aj.punteroVelocidad = it; estado.guardar() },
            alCambiarZona = { aj.punteroZona = it; estado.guardar() },
            alCambiarDesplazamiento = { aj.punteroDesplazamiento = it; estado.guardar() },
        ),
    )
}

/** Los controles de la ventana y el teclado en pantalla. */
internal class ControlesYTeclado(val control: com.aio.entrada.ControlesAio, val teclado: com.aio.teclado.EstadoTeclado)

/**
 * Crea los controles (XInput: Xbox y Legion Go; HID: DualSense y Joy-Con; en las pruebas y fuera de Windows no leen
 * nada), el puntero con la palanca derecha (solo en la app real: mueve el ratón del sistema, y solo dentro de AIO), los
 * botones cambiados de lugar, la vibración al navegar y el teclado en pantalla. Está aparte de AppAio para no
 * alargar su composición (el compilador de Compose se pasa de pila con una función tan larga).
 */
@Composable
internal fun rememberControlesYTeclado(
    estado: EstadoAio,
    despachador: com.aio.entrada.Despachador,
    alcance: kotlinx.coroutines.CoroutineScope,
    foco: androidx.compose.ui.focus.FocusRequester,
): ControlesYTeclado {
    val ajustes = estado.controles
    val puntero = remember {
        if (!estado.persistir) null
        else com.aio.entrada.PunteroStick(
            activo = { ajustes.punteroActivo },
            velocidad = { ajustes.punteroVelocidad },
            zonaMuerta = { ajustes.punteroZona },
            desplazamiento = { ajustes.punteroDesplazamiento },
            limites = { limitesDeAio() },
            puedeActuar = { despachador.paraAio() },
            alUsarse = { despachador.ratonPropioHasta = System.currentTimeMillis() + 600 },
        )
    }
    val control = remember { com.aio.entrada.ControlesAio(despachador, ajustes, puntero = puntero) }
    DisposableEffect(control) { control.iniciar(alcance); onDispose { control.detener() } }
    DisposableEffect(despachador, puntero) {
        despachador.remapeo = { ajustes.remapeo }
        despachador.interceptor = puntero?.let { p -> { e -> p.interceptar(e) } }
        var ultimoPulso = 0L
        despachador.alUsarControl = { e ->
            val ahora = System.currentTimeMillis()
            if (e.boton != Boton.Guia && ahora - ultimoPulso > 70) { ultimoPulso = ahora; control.pulsoDeNavegar() }
        }
        onDispose { despachador.remapeo = { emptyMap() }; despachador.interceptor = null; despachador.alUsarControl = null }
    }
    val teclado = remember {
        com.aio.teclado.EstadoTeclado(
            posicion = { ajustes.tecladoPosicion },
            abrirSolo = { ajustes.tecladoAbrirSolo },
            sinTecladoFisico = { despachador.conDedo || (despachador.aparato == Aparato.Control && despachador.hayControl) },
            conDedo = { despachador.conDedo },
        )
    }
    LaunchedEffect(teclado) { teclado.devolverFoco = { runCatching { foco.requestFocus() } } }
    return remember(control, teclado) { estado.teclado = teclado; ControlesYTeclado(control, teclado) }
}

/**
 * Cualquier tecla o clic del teclado y el ratón: los botones que se muestran pasan a ser los del teclado. Un dedo no los cambia.
 * Con el teclado en pantalla abierto, tocar fuera de él y de su campo lo cierra; tocar sus teclas, no.
 */
internal fun androidx.compose.ui.Modifier.avisarSiUsaTecladoORaton(despachador: com.aio.entrada.Despachador, teclado: com.aio.teclado.EstadoTeclado): androidx.compose.ui.Modifier =
    this.onPreviewKeyEvent { if (it.type == androidx.compose.ui.input.key.KeyEventType.KeyDown) despachador.usoTecladoORaton(); false }
        .pointerInput(despachador, teclado) {
            awaitPointerEventScope {
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    com.aio.entrada.Toque.anotar(ev)
                    com.aio.entrada.RatonDeVerdad.anotar(ev)
                    if (ev.type != PointerEventType.Press && ev.type != PointerEventType.Scroll) continue
                    if (com.aio.entrada.Toque.es(ev)) despachador.dedo() else despachador.raton()
                    if (ev.type == PointerEventType.Press) ev.changes.firstOrNull()?.let { teclado.alTocarPantalla(it.position) }
                }
            }
        }

/** Las ventanas de AIO juntas (el puntero con la palanca no sale de ahí). null: no hay ninguna a la vista. */
internal fun limitesDeAio(): java.awt.Rectangle? {
    val ventanas = java.awt.Window.getWindows().filter { it.isShowing && it.width > 0 && it.height > 0 }
    if (ventanas.isEmpty()) return null
    return ventanas.map { it.bounds }.reduce { a, b -> a.union(b) }
}

