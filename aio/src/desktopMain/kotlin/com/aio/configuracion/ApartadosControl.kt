package com.aio.configuracion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.aio.cine.FilaDato
import com.aio.cine.FilaMando
import com.aio.cine.FilaPanel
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
import com.aio.shell.GlifoBoton
import com.aio.ui.DibujoMando
import com.aio.ui.GlifosBotones

/*
 * Control: control y botones, y teclado en pantalla y puntero. La vista previa de la ayuda es el control activo
 * dibujado, con los botones que presionas encendidos. Los íconos y las píldoras salen con la marca elegida.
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
    /** Cine puede pasar la película a imagen en imagen (R3 mantenido); si no, la fila ni se muestra. */
    val conImagenEnImagen: Boolean = false,
    /** En el menú lateral, al pasar del último se vuelve al primero (y al revés). */
    val vueltaEnMenus: Boolean = true,
)

class AccionesControles(
    val alElegirControl: (String?) -> Unit = {},
    val alCambiarEstilo: (EstiloBotones) -> Unit = {},
    val alCambiarVibracion: (NivelVibracion) -> Unit = {},
    val alCambiarZona: (ZonaMuertaNav) -> Unit = {},
    val alCambiarVuelta: (Boolean) -> Unit = {},
    val alProbarBotones: () -> Unit = {},
    val alCambiarBoton: (Boton) -> Unit = {},
    val alRestablecerBotones: () -> Unit = {},
)

/** El nombre (de Xbox) del botón físico que hoy hace de [logico] en AIO. */
private fun fisicoDe(d: DatosControles, logico: Boton): String = (d.remapeo.entries.firstOrNull { it.value == logico }?.key ?: logico).name

/** El control activo, los botones que se cambian de lugar, los íconos, la vibración, la zona muerta y las pruebas. */
fun apartadoControl(d: DatosControles, a: AccionesControles = AccionesControles()): ContenidoPagina {
    val f = d.familia
    fun boton(b: Boton, que: String) = FilaMando(
        "btn:${b.name}", que,
        when {
            d.esperando == b -> "Presiona en el control el botón que quieras. Esc lo cancela."
            d.activo == null -> "Conecta un control para cambiarlo de lugar."
            else -> "Elígelo y presiona el botón que quieras en su lugar."
        },
        fisicoDe(d, b), if (d.esperando == b) "Presiona el botón…" else "", hacer = if (d.activo != null) ({ a.alCambiarBoton(b) }) else null,
    )
    val otros = FilaPanel("btn:otros", "Los demás botones", "Lo que hacen en toda AIO. Estos no se cambian de lugar.", "Ver") {
        listOf(
            grupo(
                "",
                FilaMando("b:LTRT", "Pestaña anterior y siguiente", "En el teclado, RePág y AvPág", "LT · RT"),
                FilaMando("b:LBRB", "Lo de al lado: sección de Configuración, orden o juego", "En el teclado, Q y E", "LB · RB"),
                FilaMando("b:G", "Menú lateral", "En el teclado, Inicio", "Guía · Menú"),
                FilaMando("b:L3", "Desplegar o guardar el mini reproductor", "En el teclado, M mantenida", "Mantener L3"),
                FilaMando("b:descarga", "Ocultar o regresar la descarga en curso", "Se cambia en Juegos › Descargas de otras fuentes. En el teclado, Inicio mantenida", "Mantener ≡"),
                FilaMando("b:Vista", "Subir y bajar el volumen", "En el teclado, + y −", "Mantener Vista y ↑ ↓"),
                FilaMando("b:B", "Salir de una película en Cine", "Un toque solo cierra paneles. En el teclado, Esc mantenida", "Mantener ${fisicoDe(d, Boton.B)}"),
                if (d.conImagenEnImagen) FilaMando("b:R3", "Imagen en imagen de Cine", "Mantenido de nuevo, vuelve. En el teclado, P mantenida", "Mantener R3") else null,
            ),
        )
    }
    val automatico = d.activo?.nombre?.let { "Automático ($it)" } ?: "Automático"
    val conVista: VistaAjuste = { _ -> DibujoMando(f, d.presionados, ancho = 285.n, alto = 181.n) }
    return ContenidoPagina(
        listOf(
            grupo(
                "Tu control",
                if (d.lista.isEmpty()) FilaDato("controlActivo", "Control activo", "Conecta un control Xbox, DualSense o Joy-Con (por cable o Bluetooth) y aparece aquí.", "Ninguno conectado")
                else uno(
                    "controlActivo", "Control activo", d.activo?.detalle?.takeIf { it.isNotEmpty() }?.let { "$it. " }.orEmpty() + "En automático se usa el último que toques.",
                    listOf<InfoControl?>(null) + d.lista, if (d.elegido) d.lista.firstOrNull { it.id == d.activo?.id } else null, { it?.nombre ?: automatico },
                    detalle = { it?.detalle.orEmpty() },
                ) { a.alElegirControl(it?.id) },
                uno(
                    "estiloBotones", "Iconos de botones",
                    if (d.estilo == EstiloBotones.Automatico) "Cambian solos con lo último que uses: el control (ahora, ${f.titulo}) o el teclado y el ratón." else if (d.estilo == EstiloBotones.Teclado) "Las leyendas de toda AIO llevan siempre las teclas." else "Las leyendas de toda AIO llevan siempre los de ${d.estilo.titulo}.",
                    EstiloBotones.entries, d.estilo, { it.titulo }, elegir = a.alCambiarEstilo,
                ),
                uno("vibracion", "Vibración al navegar", "Un golpecito al moverte y elegir con Xbox y DualSense; al cambiarla se siente. Los Joy-Con no vibran con AIO.", NivelVibracion.entries, d.vibracion, { it.titulo }, elegir = a.alCambiarVibracion),
                uno("zonaMuerta", "Zona muerta de la palanca izquierda", "Cuánto hay que inclinarla para que cuente como una flecha de la cruceta.", ZonaMuertaNav.entries, d.zonaMuerta, { it.titulo }, elegir = a.alCambiarZona),
                si(
                    "vueltaMenus", "Dar la vuelta en el menú lateral",
                    "En el menú de inicio y sus submenús (Buscar, Configuración, Novedades, Energía…), al bajar del último pasas al primero y al subir del primero, al último. Con la palanca o la flecha mantenida se detiene en la orilla: suéltala y vuelve a moverla para dar la vuelta.",
                    d.vueltaEnMenus, cambiar = a.alCambiarVuelta,
                ),
                if (d.activo != null) boton(
                    "probarBotones", "Probar los botones del control",
                    when {
                        !d.probandoBotones -> "Mientras dura, los botones no mueven AIO: solo se encienden en el dibujo."
                        d.presionados.isEmpty() -> "Presiona botones del control: se encienden en el dibujo. Se termina solo a los 8 s sin tocar nada."
                        else -> "Presionas: " + d.presionados.joinToString(" + ") { GlifosBotones.etiqueta(it.name, f) }
                    },
                    if (d.probandoBotones) "Probando…" else "Probar", hacer = a.alProbarBotones,
                ) else null,
            ),
            grupo(
                "Qué hace cada botón",
                boton(Boton.A, "Elegir y confirmar"), boton(Boton.B, "Regresar"), boton(Boton.X, "Opciones del elemento"), boton(Boton.Y, "Buscar"),
                if (d.remapeo.isNotEmpty()) boton("restablecerBotones", "Restablecer los botones", "A, B, X e Y vuelven a donde estaban.", "Restablecer", hacer = a.alRestablecerBotones) else null,
                otros,
            ),
        ),
        vistas = mapOf("estiloBotones" to { i -> VistaGlifos(i?.let { EstiloBotones.entries[it].familia } ?: f, teclas = (i?.let { EstiloBotones.entries[it] } ?: d.estilo) == EstiloBotones.Teclado) }),
        vista = conVista,
    )
}

/** Los botones de cara y LB/RB con los íconos de una marca. */
@Composable
private fun VistaGlifos(f: FamiliaControl, teclas: Boolean = false) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.n), verticalAlignment = Alignment.CenterVertically) {
            for (b in listOf("A", "B", "X", "Y", "LB", "RB")) GlifoBoton(b, familia = f, comoTecla = teclas, lado = 48.n)
        }
    }
}

class AccionesTeclado(
    val alCambiarAbrirSolo: (Boolean) -> Unit = {},
    val alCambiarPosicion: (PosicionTeclado) -> Unit = {},
    val alCambiarPuntero: (Boolean) -> Unit = {},
    val alCambiarVelocidad: (VelocidadPuntero) -> Unit = {},
    val alCambiarZona: (ZonaMuertaPuntero) -> Unit = {},
    val alCambiarDesplazamiento: (VelocidadDesplazamiento) -> Unit = {},
)

/** El teclado de AIO que se abre al escribir con el control o con el dedo, y el puntero que se mueve con la palanca derecha. */
fun apartadoTeclado(a: AjustesControles, acciones: AccionesTeclado = AccionesTeclado()) = ContenidoPagina(
    listOf(
        grupo(
            "Teclado en pantalla",
            si(
                "tecladoSolo", "Abrir el teclado al escribir",
                "Se abre solo cuando eliges un campo de texto con el control o lo tocas con el dedo. Con un teclado de verdad o el ratón no sale.",
                a.tecladoAbrirSolo, cambiar = acciones.alCambiarAbrirSolo,
            ),
            uno(
                "tecladoPosicion", "Dónde se pone el teclado", "Automática: abajo, o arriba si taparía el campo. También se mueve con su propio botón.",
                PosicionTeclado.entries, a.tecladoPosicion, { it.titulo }, a.tecladoAbrirSolo, elegir = acciones.alCambiarPosicion,
            ),
            nota = "Tocar fuera del teclado lo cierra. Con el control: X borra, Y pone un espacio, LT mayúsculas, RT símbolos y números, LB y RB mueven el cursor, Vista confirma y B cierra.",
        ),
        grupo(
            "Puntero",
            si(
                "punteroActivo", "Mover el puntero con la palanca derecha",
                "Dentro de AIO. A hace clic (mantenerlo arrastra) y LT / RT desplazan hacia arriba y abajo mientras usas el puntero.", a.punteroActivo, cambiar = acciones.alCambiarPuntero,
            ),
            if (a.punteroActivo) uno("punteroVelocidad", "Velocidad del puntero", "Qué tan rápido va con la palanca a fondo.", VelocidadPuntero.entries, a.punteroVelocidad, { it.titulo }, elegir = acciones.alCambiarVelocidad) else null,
            if (a.punteroActivo) uno("punteroDesplazamiento", "Desplazamiento con LT y RT", "Qué tan rápido sube o baja la página.", VelocidadDesplazamiento.entries, a.punteroDesplazamiento, { it.titulo }, elegir = acciones.alCambiarDesplazamiento) else null,
            if (a.punteroActivo) uno("punteroZona", "Zona muerta del puntero", "Súbela si el puntero se mueve solo.", ZonaMuertaPuntero.entries, a.punteroZona, { it.titulo }, elegir = acciones.alCambiarZona) else null,
            nota = "El puntero se usa mientras muevas la palanca derecha y 3 segundos después. Fuera de AIO la palanca no mueve el ratón.",
        ),
    ),
)
