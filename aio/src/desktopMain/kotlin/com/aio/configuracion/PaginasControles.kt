package com.aio.configuracion

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import com.aio.entrada.AjustesControles
import com.aio.entrada.Boton
import com.aio.entrada.EstiloBotones
import com.aio.entrada.FamiliaControl
import com.aio.entrada.InfoControl
import com.aio.entrada.NivelVibracion
import com.aio.entrada.PosicionTeclado
import com.aio.entrada.VelocidadDesplazamiento
import com.aio.entrada.VelocidadPuntero
import com.aio.entrada.ZonaMuertaNav
import com.aio.entrada.ZonaMuertaPuntero
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton as BotonAio
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.DibujoMando
import com.aio.ui.FilaCss
import com.aio.ui.GlifosBotones
import com.aio.ui.Justificar
import com.aio.ui.Texto
import com.aio.ui.bordeCss
import com.aio.ui.flexCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto

/*
 * Controles y atajos › Control y botones, Teclado en pantalla y Puntero con la palanca. Control y botones sigue a Controles.dc.html
 * (los botones a la izquierda, el control activo a la derecha) con lo que AIO de verdad hace: cambiar de lugar A, B, X e
 * Y, los íconos de botones, la vibración al navegar, la zona muerta de la palanca, probar la vibración y los botones, y
 * elegir cuál de los controles conectados es el activo. Lo que la ilustración trae y AIO no hace (cambiar LT/RT, Guía y
 * las combinaciones, la luz del DualSense) se muestra sin su botón «Cambiar» o no se muestra. LB/RB ya no cambian de
 * sección (se va de una a otra con el menú lateral: Guía o Menú).
 */

/** Lo que muestra la página de Controles. */
class DatosControles(
    val lista: List<InfoControl>,
    val activo: InfoControl?,
    /** La marca de los íconos que se muestran (el estilo elegido o, en «Automático», la del control activo). */
    val familia: FamiliaControl,
    val estilo: EstiloBotones,
    val vibracion: NivelVibracion,
    val zonaMuerta: ZonaMuertaNav,
    val remapeo: Map<Boton, Boton>,
    /** Los botones que tiene presionados el control activo (para «Probar botones»). */
    val presionados: Set<Boton> = emptySet(),
    val probandoBotones: Boolean = false,
    /** El botón de AIO que está esperando que presiones uno nuevo (null: ninguno). */
    val esperando: Boton? = null,
    /** El usuario eligió un control (si no, es «Automático»). */
    val elegido: Boolean = false,
    /** Una línea de lo que pasó al probar la vibración. */
    val avisoVibracion: String? = null,
    /** Cine puede pasar la película a imagen en imagen (R3 mantenido); si no, la fila ni se muestra. */
    val conImagenEnImagen: Boolean = false,
)

class AccionesControles(
    val alElegirControl: (String?) -> Unit = {},
    val alCambiarEstilo: () -> Unit = {},
    val alCambiarVibracion: () -> Unit = {},
    val alCambiarZona: () -> Unit = {},
    val alProbarVibracion: () -> Unit = {},
    val alProbarBotones: () -> Unit = {},
    val alCambiarBoton: (Boton) -> Unit = {},
    val alRestablecerBotones: () -> Unit = {},
)

// NOTA: todas las funciones de este archivo llevan @UiComposable (el objetivo que de todos modos infiere el compilador de
// Compose). Sin esa anotación, la compilación completa del módulo (la de CI y la de «-Paio.fuentesWindows=true») se
// quedaba sin pila en ComposableTargetAnnotationsTransformer (ApplierInferencer.restartable se repetía miles de veces).

/** «.kbd» de las filas de esta página: mínimo 64 × 28, 13 px. */
@Composable
@androidx.compose.ui.UiComposable
private fun KbdControles(etiqueta: String) {
    val borde = bordeCss(1.5.dp)
    CajaCss(
        Modifier.medida("caja", "kbd").defaultMinSize(minWidth = 64.dp).height(28.dp)
            .border(borde, AioColores.TextoSecundario, RoundedCornerShape(999.dp)).padding(horizontal = 6.dp + borde),
        alineacion = Alignment.Center,
    ) { Texto(etiqueta, texto(13.sp, FontWeight.Bold), sinCorte = true) }
}

/** Una fila de botón: su nombre en el control, lo que hace en AIO y, si se puede, «Cambiar». */
@Composable
@androidx.compose.ui.UiComposable
private fun FilaBotonControl(clave: String, kbd: String, que: String, linea: Boolean, cambiar: (() -> Unit)?, esperando: Boolean = false) {
    FilaCss(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).let { if (linea) it.lineaAbajo() else it }.padding(vertical = 10.dp, horizontal = 14.dp),
        separacion = 14.dp,
    ) {
        KbdControles(kbd)
        Texto(que, texto(14.sp), Modifier.pesoCss(1f))
        if (cambiar != null) BotonAio(
            Modifier.accion(clave, 12.dp, alElegir = cambiar),
            fondo = if (esperando) AioColores.Verde.copy(alpha = 0.25f) else AioColores.Boton,
            relleno = PaddingValues(vertical = 6.dp, horizontal = 12.dp),
        ) { Texto(if (esperando) "Presiona el botón…" else "Cambiar", texto(13.sp), sinCorte = true) }
    }
}

/** El nombre del botón físico que hoy hace de [logico] en AIO (con el nombre de Xbox, traducido a la marca del control). */
private fun kbdDe(d: DatosControles, logico: Boton): String {
    val fisico = d.remapeo.entries.firstOrNull { it.value == logico }?.key ?: logico
    return GlifosBotones.etiqueta(fisico.name, d.familia)
}

/** Controles y atajos › Control y botones (Controles.dc.html). */
@Composable
@androidx.compose.ui.UiComposable
fun PaginaControles(d: DatosControles, a: AccionesControles = AccionesControles()) {
    FilaCss(Modifier.fillMaxWidth(), separacion = 20.dp, alinear = AlinearCss.Inicio, envolver = true) {
        ColumnaBotones(d, a, Modifier.flexCss(crecer = 1f, base = 380.dp, minimo = 0.dp))
        // «flex: 0 1 420px; min-width: 340px»
        ColumnaCss(Modifier.flexCss(crecer = 0f, encoger = 1f, base = 420.dp, minimo = 340.dp), separacion = 12.dp) {
            TarjetaControlActivo(d, a)
        }
    }
}

/** La columna de la izquierda: los botones, las combinaciones y los ajustes del control. */
@Composable
@androidx.compose.ui.UiComposable
private fun ColumnaBotones(d: DatosControles, a: AccionesControles, modifier: Modifier) {
    ColumnaCss(modifier, separacion = 18.dp) {
        GrupoBotones(d, a)
        GrupoCombinaciones(d)
        if (d.remapeo.isNotEmpty()) GrupoBotonesCambiados(a)
        GrupoAjustesControl(d, a)
    }
}

@Composable
@androidx.compose.ui.UiComposable
private fun GrupoBotones(d: DatosControles, a: AccionesControles) {
    val f = d.familia
    val cambiar = d.activo != null
    Grupo("Botones (cambian solos según tu control)") {
        FilaBotonControl("btn:A", kbdDe(d, Boton.A), "Elegir / confirmar", true, if (cambiar) ({ a.alCambiarBoton(Boton.A) }) else null, d.esperando == Boton.A)
        FilaBotonControl("btn:B", kbdDe(d, Boton.B), "Atrás", true, if (cambiar) ({ a.alCambiarBoton(Boton.B) }) else null, d.esperando == Boton.B)
        FilaBotonControl("btn:X", kbdDe(d, Boton.X), "Opciones del elemento", true, if (cambiar) ({ a.alCambiarBoton(Boton.X) }) else null, d.esperando == Boton.X)
        FilaBotonControl("btn:Y", kbdDe(d, Boton.Y), "Buscar", true, if (cambiar) ({ a.alCambiarBoton(Boton.Y) }) else null, d.esperando == Boton.Y)
        FilaBotonControl("btn:LR", GlifosBotones.etiqueta("LT · RT", f), "Pestaña anterior / siguiente", true, null)
        FilaBotonControl("btn:G", GlifosBotones.etiqueta("Guía · Menú", f), "Menú lateral (también la tecla Inicio)", true, null)
        FilaBotonControl("btn:L3", "Mantener " + GlifosBotones.etiqueta("L3", f), "Mini reproductor de Música (también M mantenida)", true, null)
        FilaBotonControl("btn:B3", "Mantener " + kbdDe(d, Boton.B), "Salir de una película en Cine (un toque solo cierra paneles)", d.conImagenEnImagen, null)
        if (d.conImagenEnImagen) FilaBotonControl("btn:R3", "Mantener " + GlifosBotones.etiqueta("R3", f), "Imagen en imagen de Cine; mantenido de nuevo, vuelve (también P)", false, null)
    }
}

@Composable
@androidx.compose.ui.UiComposable
private fun GrupoCombinaciones(d: DatosControles) {
    Grupo("Combinaciones") {
        FilaBotonControl("combo:menuRapido", GlifosBotones.etiqueta("Vista + Menú", d.familia, GlifosBotones.Combinacion.current), "Menú rápido (también dentro de los juegos)", true, null)
        FilaBotonControl("combo:editar", "Mantener " + kbdDe(d, Boton.A), "Editar el menú rápido", true, null)
    }
}

@Composable
@androidx.compose.ui.UiComposable
private fun GrupoBotonesCambiados(a: AccionesControles) {
    Grupo("Botones cambiados") {
        FilaValor("restablecerBotones", AioIconos.Deshacer, "Restablecer los botones", "A, B, X e Y vuelven a donde estaban", "Restablecer", a.alRestablecerBotones)
    }
}

@Composable
@androidx.compose.ui.UiComposable
private fun GrupoAjustesControl(d: DatosControles, a: AccionesControles) {
    Grupo("Ajustes del control") {
        FilaValor(
            "estiloBotones", AioIconos.Juegos, "Íconos de botones",
            if (d.estilo == EstiloBotones.Automatico) "Cambian solos según el control activo (ahora: ${d.familia.titulo})" else "Siempre con los de ${d.estilo.titulo}",
            d.estilo.titulo, a.alCambiarEstilo,
        )
        FilaValor(
            "vibracion", AioIconos.Rayo, "Vibración al navegar",
            "Un golpecito al moverte y elegir con Xbox y DualSense. Los Joy-Con no vibran con AIO", d.vibracion.titulo, a.alCambiarVibracion,
        )
    }
    Grupo("Avanzado") {
        FilaValor(
            "zonaMuerta", AioIconos.Deslizadores, "Zona muerta de la palanca izquierda",
            "Cuánto hay que inclinarla para que cuente como una flecha de la cruceta", d.zonaMuerta.titulo, a.alCambiarZona,
        )
    }
}

@Composable
@androidx.compose.ui.UiComposable
private fun TarjetaControlActivo(d: DatosControles, a: AccionesControles) {
    ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(16.dp), separacion = 12.dp) {
        CabeceraControl(d)
        FilaCss(Modifier.fillMaxWidth().height(221.dp), justificar = Justificar.Centro, alinear = AlinearCss.Centro) {
            DibujoMando(d.familia, if (d.probandoBotones || d.activo != null) d.presionados else emptySet())
        }
        BotonesDeProbar(d, a)
        Texto(lineaDeEstado(d), texto(12.sp, color = AioColores.Apagado).copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth())
        if (d.lista.isNotEmpty()) ListaConectados(d, a)
    }
}

/** «Control activo · lo que configuras aquí», su nombre y cómo está conectado. */
@Composable
@androidx.compose.ui.UiComposable
private fun CabeceraControl(d: DatosControles) {
    FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre, alinear = AlinearCss.Centro) {
        ColumnaCss(Modifier.pesoCss(1f)) {
            Texto("Control activo · lo que configuras aquí", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            Texto(d.activo?.nombre ?: "Ningún control conectado", texto(20.sp, FontWeight.ExtraBold), sinCorte = true)
        }
        if (d.activo != null) FilaCss(
            Modifier.clip(RoundedCornerShape(999.dp)).background(Color(0xFF13261C)).padding(vertical = 5.dp, horizontal = 10.dp),
            separacion = 6.dp,
        ) {
            AioIcono(AioIconos.Juegos, AioColores.Verde, 15.dp)
            Texto(d.activo.detalle, texto(12.sp, FontWeight.Bold, AioColores.Verde), sinCorte = true)
        }
    }
}

@Composable
@androidx.compose.ui.UiComposable
private fun BotonesDeProbar(d: DatosControles, a: AccionesControles) {
    FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, justificar = Justificar.Centro, envolver = true) {
        if (d.activo?.vibra == true) BotonAio(
            Modifier.accion("probarVibracion", 12.dp, alElegir = a.alProbarVibracion),
            relleno = PaddingValues(vertical = 8.dp, horizontal = 12.dp),
        ) {
            AioIcono(AioIconos.Rayo, AioColores.Texto, 15.dp)
            Texto("Probar vibración", texto(13.sp), sinCorte = true)
        }
        if (d.activo != null) BotonAio(
            Modifier.accion("probarBotones", 12.dp, alElegir = a.alProbarBotones),
            fondo = if (d.probandoBotones) AioColores.Verde.copy(alpha = 0.25f) else AioColores.Boton,
            relleno = PaddingValues(vertical = 8.dp, horizontal = 12.dp),
        ) {
            AioIcono(AioIconos.Juegos, AioColores.Texto, 15.dp)
            Texto(if (d.probandoBotones) "Terminar la prueba" else "Probar botones", texto(13.sp), sinCorte = true)
        }
    }
}

/** Lo que dice debajo de los botones: la prueba de botones, el resultado de la vibración o qué hacer. */
private fun lineaDeEstado(d: DatosControles): String = when {
    d.probandoBotones -> if (d.presionados.isEmpty()) "Presiona botones del control: se encienden en el dibujo. Se termina solo a los 8 s sin tocar nada."
    else "Presionas: " + d.presionados.joinToString(" + ") { GlifosBotones.etiqueta(it.name, d.familia) }
    d.avisoVibracion != null -> d.avisoVibracion
    d.activo == null -> "Conecta un control Xbox, DualSense o Joy-Con (por cable o Bluetooth) y aparece aquí."
    d.activo.vibra.not() -> "Este control no vibra con AIO."
    else -> "La batería la dice el propio control (el de Xbox se revisa cada minuto)."
}

/** «Conectados ahora · toca para cambiar». */
@Composable
@androidx.compose.ui.UiComposable
private fun ListaConectados(d: DatosControles, a: AccionesControles) {
    ColumnaCss(Modifier.padding(top = 4.dp), separacion = 6.dp) {
        Texto("Conectados ahora · toca para cambiar", texto(12.sp, FontWeight.Bold, AioColores.TextoSecundario), sinCorte = true)
        for (p in d.lista) FilaConectado(p, p.id == d.activo?.id, a)
        if (d.elegido) FilaValor("controlAutomatico", AioIconos.Sincronizar, "Control automático", "Vuelve a usar el último control que toques", "Volver", { a.alElegirControl(null) })
    }
}

@Composable
@androidx.compose.ui.UiComposable
private fun FilaConectado(p: InfoControl, activo: Boolean, a: AccionesControles) {
    FilaCss(
        Modifier.fillMaxWidth().accion("control:${p.id}", 12.dp) { a.alElegirControl(p.id) }
            .clip(RoundedCornerShape(12.dp)).background(if (activo) AioColores.Boton else AioColores.Tarjeta)
            .let { if (activo) it.border(2.dp, AioColores.Verde, RoundedCornerShape(12.dp)) else it }
            .padding(vertical = 10.dp, horizontal = 12.dp),
        separacion = 12.dp,
    ) {
        ColumnaCss(Modifier.pesoCss(1f)) {
            Texto(p.nombre, texto(14.sp, FontWeight.Bold), sinCorte = true)
            Texto(p.detalle, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
        Texto(if (activo) "Activo" else "Usar este", texto(12.sp, FontWeight.Bold, if (activo) AioColores.Verde else AioColores.Apagado), sinCorte = true)
    }
}

// ───────────────────────── Teclado en pantalla ─────────────────────────

class AccionesTeclado(
    val alCambiarAbrirSolo: (Boolean) -> Unit = {},
    val alCambiarPosicion: () -> Unit = {},
)

/**
 * Controles y atajos › Teclado en pantalla (Teclado.dc.html): el teclado de AIO que se abre al escribir con el
 * control. Solo lo que cambia: si se abre solo y dónde se pone. El teclado físico y el ratón no cambian.
 */
@Composable
@androidx.compose.ui.UiComposable
fun PaginaTecladoPantalla(a: AjustesControles, acciones: AccionesTeclado = AccionesTeclado()) {
    Grupo("Cuándo se abre") {
        FilaSi(
            "tecladoSolo", AioIconos.Teclado, "Abrir al escribir con el control",
            "Se abre solo cuando eliges un campo de texto con el control (buscar, nombres, claves, enlaces). Con el teclado o el ratón no sale",
            a.tecladoAbrirSolo, acciones.alCambiarAbrirSolo,
        )
    }
    Grupo("Cómo se ve") {
        FilaValor(
            "tecladoPosicion", AioIconos.Cuadricula, "Dónde se pone",
            "Abajo, arriba, o «Automática»: arriba solo si el campo quedaría tapado. También se mueve con el botón del teclado",
            a.tecladoPosicion.titulo, acciones.alCambiarPosicion,
        )
    }
    Texto(
        "Con el teclado abierto: X borra, Y pone un espacio, LT cambia mayúsculas, RT cambia a símbolos y números, LB y RB mueven el cursor, " +
            "Vista confirma y B cierra. La tecla ´ pone el acento a la siguiente vocal. Escribir con un teclado físico cierra el teclado en pantalla y deja el campo listo.",
        texto(12.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp),
    )
}

// ───────────────────────── Puntero con la palanca ─────────────────────────

class AccionesPuntero(
    val alCambiarActivo: (Boolean) -> Unit = {},
    val alCambiarVelocidad: () -> Unit = {},
    val alCambiarZona: () -> Unit = {},
    val alCambiarDesplazamiento: () -> Unit = {},
)

/**
 * Controles y atajos › Puntero con la palanca (sin ilustración: las mismas filas que las demás páginas). La palanca
 * derecha mueve el puntero dentro de AIO.
 */
@Composable
@androidx.compose.ui.UiComposable
fun PaginaPunteroStick(a: AjustesControles, acciones: AccionesPuntero = AccionesPuntero()) {
    Grupo("Puntero") {
        FilaSi(
            "punteroActivo", AioIconos.Raton, "Mover el puntero con la palanca derecha",
            "Dentro de AIO. A hace clic (mantenerlo arrastra) y LT / RT desplazan hacia arriba y abajo mientras usas el puntero", a.punteroActivo, acciones.alCambiarActivo,
        )
    }
    Grupo("Cómo se mueve") {
        FilaValor("punteroVelocidad", AioIconos.Velocimetro, "Velocidad", "Qué tan rápido va con la palanca a fondo", a.punteroVelocidad.titulo, acciones.alCambiarVelocidad)
        FilaValor("punteroDesplazamiento", AioIconos.Subir, "Desplazamiento con LT / RT", "Qué tan rápido sube o baja la página", a.punteroDesplazamiento.titulo, acciones.alCambiarDesplazamiento)
    }
    Grupo("Avanzado") {
        FilaValor("punteroZona", AioIconos.Deslizadores, "Zona muerta", "Cuánto hay que inclinar la palanca para que se mueva (sube si el puntero se mueve solo)", a.punteroZona.titulo, acciones.alCambiarZona)
    }
    Texto(
        "El puntero se usa mientras muevas la palanca derecha y 3 segundos después: en ese tiempo A, LT y RT son del puntero. La cruceta, la palanca izquierda y B " +
            "te devuelven al enfoque de siempre. Solo funciona dentro de AIO: fuera de AIO (en otra ventana o encima de un juego) la palanca no mueve el ratón.",
        texto(12.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp),
    )
}
