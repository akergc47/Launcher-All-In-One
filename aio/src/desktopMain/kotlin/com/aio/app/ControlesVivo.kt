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
import com.aio.configuracion.AccionesPuntero
import com.aio.configuracion.AccionesTeclado
import com.aio.configuracion.DatosControles
import com.aio.configuracion.PaginaControles
import com.aio.configuracion.PaginaPunteroStick
import com.aio.configuracion.PaginaTecladoPantalla
import com.aio.configuracion.siguiente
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

/** Configuración › General › Controles con los controles de verdad. */
@Composable
internal fun PaginaControlesViva(estado: EstadoAio, conImagenEnImagen: Boolean = false) {
    val controles = LocalControlesAio.current
    val despachador = LocalDespachador.current
    val aj = estado.controles
    var esperando by remember { mutableStateOf<Boton?>(null) }
    var probando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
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

    PaginaControles(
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
            avisoVibracion = aviso,
            conImagenEnImagen = conImagenEnImagen,
        ),
        AccionesControles(
            alElegirControl = { aj.controlElegido = it; estado.guardar() },
            alCambiarEstilo = { aj.estiloBotones = siguiente(aj.estiloBotones, EstiloBotones.entries); estado.guardar() },
            alCambiarVibracion = {
                aj.vibracion = siguiente(aj.vibracion, NivelVibracion.entries); estado.guardar()
                // se nota al elegir: un golpecito con la fuerza nueva
                controles?.pulsoDeNavegar()
            },
            alCambiarZona = { aj.zonaMuertaNav = siguiente(aj.zonaMuertaNav, ZonaMuertaNav.entries); estado.guardar() },
            alProbarVibracion = {
                aviso = if (controles?.probarVibracion() == true) "Se mandó la vibración (medio segundo) a ${activo?.nombre}." else "No se pudo mandar la vibración a este control."
            },
            alProbarBotones = { probando = !probando; aviso = null },
            alCambiarBoton = { esperando = if (esperando == it) null else it },
            alRestablecerBotones = { aj.remapeo = emptyMap(); estado.guardar() },
        ),
    )
}

/** Configuración › General › Teclado en pantalla. */
@Composable
internal fun PaginaTecladoViva(estado: EstadoAio) {
    val aj = estado.controles
    PaginaTecladoPantalla(
        aj,
        AccionesTeclado(
            alCambiarAbrirSolo = { aj.tecladoAbrirSolo = it; estado.guardar() },
            alCambiarPosicion = { aj.tecladoPosicion = siguiente(aj.tecladoPosicion, PosicionTeclado.entries); estado.guardar() },
        ),
    )
}

/** Configuración › General › Puntero con el stick. */
@Composable
internal fun PaginaPunteroViva(estado: EstadoAio) {
    val aj = estado.controles
    PaginaPunteroStick(
        aj,
        AccionesPuntero(
            alCambiarActivo = { aj.punteroActivo = it; estado.guardar() },
            alCambiarVelocidad = { aj.punteroVelocidad = siguiente(aj.punteroVelocidad, VelocidadPuntero.entries); estado.guardar() },
            alCambiarZona = { aj.punteroZona = siguiente(aj.punteroZona, ZonaMuertaPuntero.entries); estado.guardar() },
            alCambiarDesplazamiento = { aj.punteroDesplazamiento = siguiente(aj.punteroDesplazamiento, VelocidadDesplazamiento.entries); estado.guardar() },
        ),
    )
}

/** Configuración › General › Controles, Teclado en pantalla o Puntero con el stick (las entradas 5, 6 y 7). */
@Composable
internal fun PaginaControlesDeGeneral(estado: EstadoAio, conImagenEnImagen: Boolean = false) {
    when (estado.entradaAjustes) {
        5 -> PaginaControlesViva(estado, conImagenEnImagen)
        6 -> PaginaTecladoViva(estado)
        else -> PaginaPunteroViva(estado)
    }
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
            if (e.boton != Boton.Guia && e.boton != Boton.MenuRapido && ahora - ultimoPulso > 70) { ultimoPulso = ahora; control.pulsoDeNavegar() }
        }
        onDispose { despachador.remapeo = { emptyMap() }; despachador.interceptor = null; despachador.alUsarControl = null }
    }
    val teclado = remember {
        com.aio.teclado.EstadoTeclado(
            posicion = { ajustes.tecladoPosicion },
            abrirSolo = { ajustes.tecladoAbrirSolo },
            conControl = { despachador.aparato == Aparato.Control && despachador.hayControl },
        )
    }
    LaunchedEffect(teclado) { teclado.devolverFoco = { runCatching { foco.requestFocus() } } }
    return remember(control, teclado) { ControlesYTeclado(control, teclado) }
}

/** Cualquier tecla o clic del teclado y el ratón: los botones que se muestran pasan a ser los del teclado. */
internal fun androidx.compose.ui.Modifier.avisarSiUsaTecladoORaton(despachador: com.aio.entrada.Despachador): androidx.compose.ui.Modifier =
    this.onPreviewKeyEvent { if (it.type == androidx.compose.ui.input.key.KeyEventType.KeyDown) despachador.usoTecladoORaton(); false }
        .pointerInput(despachador) {
            awaitPointerEventScope {
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    if (ev.type == PointerEventType.Press || ev.type == PointerEventType.Scroll) despachador.raton()
                }
            }
        }

/** Las ventanas de AIO juntas (el puntero con la palanca no sale de ahí). null: no hay ninguna a la vista. */
internal fun limitesDeAio(): java.awt.Rectangle? {
    val ventanas = java.awt.Window.getWindows().filter { it.isShowing && it.width > 0 && it.height > 0 }
    if (ventanas.isEmpty()) return null
    return ventanas.map { it.bounds }.reduce { a, b -> a.union(b) }
}

