package com.aio.conexiones

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.cine.alPasarRaton
import com.aio.configuracion.Interruptor
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.TipoEvento
import com.aio.entrada.verticalConDedo
import com.aio.guias.Guias
import com.aio.guias.PedirGuia
import com.aio.guias.anclaGuia
import com.aio.juegos.CampoTexto
import com.aio.shell.GlifoBoton
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.LocalAioTema
import com.aio.ui.SonidosNavegacion
import com.aio.ui.Texto
import com.aio.ui.medida
import com.aio.ui.tapaElRaton
import com.aio.ui.texto
import com.aio.ui.titulo

/** Lo que mide el panel, junto al menú lateral. */
internal val AnchoPanelConexiones = 800.dp

/**
 * «Conexiones rápidas»: el espacio que se abre junto al menú lateral, como el de Notificaciones. LB/RB cambian de sección, ↑ ↓ recorren,
 * ← → suben o bajan una barra, A y X hacen lo que dicen las indicaciones y B regresa ([alCerrar]: al menú). [siempre]: también se
 * pone al día con la ventana detrás de otra (las pruebas no tienen ventana).
 */
@Composable
internal fun PanelConexiones(estado: EstadoConexiones, siempre: Boolean, alCerrar: () -> Unit) {
    com.aio.entrada.VentanaAbierta()
    val filas = estado.filas()
    val enfocada = estado.enfocada(filas)
    val campo = remember { FocusRequester() }
    val ventana = rememberUpdatedState(LocalWindowInfo.current.isWindowFocused)
    LaunchedEffect(estado) { estado.vivir { siempre || ventana.value } }
    val pagina = estado.pagina
    // la contraseña y el PIN: el campo toma el foco (y con el control se abre el teclado en pantalla)
    val escribe = pagina is PaginaConexiones.Clave || estado.pregunta?.que == PreguntaPareja.Que.Pedir
    LaunchedEffect(pagina, escribe) { if (escribe) runCatching { campo.requestFocus() } }
    ManejarEntrada { e -> manejar(estado, e.boton, e.tipo, { runCatching { campo.requestFocus() } }, alCerrar) }
    PedirGuia(remember { Guias.conexiones() }, lista = estado.cambio == null && estado.pregunta == null && pagina == null)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                AioIcono(AioIconos.Deslizadores, AioColores.Texto, 24.dp)
                Texto("Conexiones rápidas", titulo(26.sp), Modifier.weight(1f), sinCorte = true)
                GlifoBoton("LB"); GlifoBoton("RB")
            }
            Row(Modifier.padding(top = 14.dp).fillMaxWidth().anclaGuia(Guias.AnclaConexiones), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SeccionConexiones.entries.forEach { s -> Pestana(s, estado.resumen(s), estado.ls.interruptor.activo, s == estado.seccion, Modifier.weight(1f)) { SonidosNavegacion.mover(); estado.irA(s) } }
            }
            // cada sección y cada página empieza arriba
            val lista = remember(estado.seccion, pagina) { ScrollState(0) }
            Column(Modifier.padding(top = 10.dp).weight(1f).fillMaxWidth().verticalConDedo(lista).padding(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val primera = filas.firstOrNull { it.enfocable }?.clave
                filas.forEach { f -> key(f.clave) { Renglon(estado, f, f === enfocada, lista.takeIf { f.clave == primera }, campo) } }
            }
        }
        val cambio = estado.cambio
        val pregunta = estado.pregunta
        if (cambio != null) Encima {
            Texto("¿Se ve bien?", titulo(28.sp), sinCorte = true)
            Texto(cambio.que, texto(16.sp, color = AioColores.TextoSecundario), Modifier.padding(top = 6.dp), lineas = 2)
            Texto("Si no contestas, regresa como estaba en ${cambio.segundos} s.", texto(16.sp), Modifier.padding(top = 14.dp), lineas = 2)
            Botones("Conservar" to estado::conservarCambio, "Deshacer" to estado::deshacerCambio)
        } else if (pregunta != null) Encima { Pregunta(estado, pregunta, campo) }
    }
}

/** Los botones del panel. Todo se queda en él, menos Menú y Guía (cierran el menú lateral). */
private fun manejar(estado: EstadoConexiones, boton: Boton, tipo: TipoEvento, escribir: () -> Unit, alCerrar: () -> Unit): Boolean {
    if (boton == Boton.Menu || boton == Boton.Guia) return false
    if (tipo == TipoEvento.Soltar) return true
    val pulsar = tipo == TipoEvento.Pulsar
    val pregunta = estado.pregunta
    if (estado.cambio != null || pregunta != null) {
        if (pulsar) when (boton) {
            Boton.A -> { SonidosNavegacion.elegir(); if (estado.cambio != null) estado.conservarCambio() else if (pregunta?.que == PreguntaPareja.Que.Pedir) escribir() else if (pregunta?.que == PreguntaPareja.Que.Confirmar) estado.responder(true) }
            Boton.X -> if (estado.cambio == null && pregunta?.que == PreguntaPareja.Que.Pedir) { SonidosNavegacion.elegir(); estado.responder(true) }
            Boton.B -> { SonidosNavegacion.atras(); estado.atras() }
            else -> {}
        }
        return true
    }
    val filas = estado.filas()
    val f = estado.enfocada(filas)
    when (boton) {
        Boton.Arriba, Boton.Abajo -> if (estado.mover(filas, if (boton == Boton.Arriba) -1 else 1)) SonidosNavegacion.mover()
        Boton.Izquierda, Boton.Derecha -> {
            val poner = f?.poner
            if (poner != null) poner(f.nivel + if (boton == Boton.Izquierda) -PasoNivel else PasoNivel)
            // donde no hay nada que bajar, ← regresa, como en los demás menús de al lado
            else if (boton == Boton.Izquierda && pulsar) { SonidosNavegacion.mover(); if (!estado.atras()) alCerrar() }
        }
        Boton.LB, Boton.RB -> if (pulsar && estado.pagina == null) { SonidosNavegacion.mover(); estado.moverSeccion(if (boton == Boton.LB) -1 else 1) }
        Boton.A -> if (pulsar && f?.a != null) { SonidosNavegacion.elegir(); estado.enfocar(f.clave); if (f.clase == FilaConexion.Clase.Campo) escribir() else f.a.invoke() }
        Boton.X -> if (pulsar && f?.x != null) { SonidosNavegacion.elegir(); estado.enfocar(f.clave); f.x.invoke() }
        Boton.B -> if (pulsar) { SonidosNavegacion.atras(); if (!estado.atras()) alCerrar() }
        else -> {}
    }
    return true
}

@Composable
private fun Modifier.toque(alTocar: () -> Unit): Modifier = clickable(remember { MutableInteractionSource() }, null, onClick = alTocar)

/** La pestaña de una sección, con lo que hay en ella: juntas son el resumen del equipo. */
@Composable
private fun Pestana(s: SeccionConexiones, resumen: String, ls: Boolean, aqui: Boolean, modifier: Modifier, alElegir: () -> Unit) {
    val acento = LocalAioTema.current.acento
    val forma = RoundedCornerShape(14.dp)
    Column(
        modifier.height(80.dp).clip(forma).background(if (aqui) AioColores.Boton else Color.Transparent).border(if (aqui) 2.dp else 1.dp, if (aqui) acento else AioColores.BordeTarjeta, forma)
            .toque(alElegir).padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        if (s == SeccionConexiones.Lossless) MonogramaLs(ls, 22.dp) else AioIcono(s.icono(), if (aqui) AioColores.Texto else AioColores.TextoSecundario, 20.dp)
        Texto(s.nombre, texto(13.sp, FontWeight.Bold), sinCorte = true)
        Texto(resumen, texto(11.5.sp, color = if (resumen == "No disponible") AioColores.Apagado else AioColores.TextoSecundario), lineas = 1)
    }
}

@Composable
private fun Renglon(estado: EstadoConexiones, f: FilaConexion, enfocada: Boolean, alInicio: ScrollState?, campo: FocusRequester) {
    if (f.clase == FilaConexion.Clase.Titulo) {
        Texto(f.titulo.uppercase(), texto(12.sp, FontWeight.Bold, AioColores.Apagado, espaciado = 0.6.sp), Modifier.padding(start = 14.dp, top = 12.dp, bottom = 4.dp), lineas = 1)
        return
    }
    val acento = LocalAioTema.current.acento
    val aLaVista = remember { BringIntoViewRequester() }
    LaunchedEffect(enfocada) { if (enfocada && !estado.conRaton) { if (alInicio != null) alInicio.animateScrollTo(0) else aLaVista.bringIntoView() } }
    val haciendo = estado.ocupadas[f.clave]
    val resultado = estado.resultados[f.clave]
    val confirmando = estado.confirmando == f.clave
    val forma = RoundedCornerShape(12.dp)
    val tinta = if (f.apagada || !f.enfocable) AioColores.TextoSecundario else AioColores.Texto
    fun elegir() { estado.enfocar(f.clave, raton = true); SonidosNavegacion.elegir(); if (f.clase == FilaConexion.Clase.Campo) runCatching { campo.requestFocus() } else f.a?.invoke() }
    var m = Modifier.bringIntoViewRequester(aLaVista).medida("caja", "fila:${f.clave}").fillMaxWidth().clip(forma)
        .background(if (confirmando) AioColores.Rojo.copy(alpha = 0.28f) else if (enfocada) AioColores.Boton else Color.Transparent)
        .border(2.dp, if (confirmando) AioColores.Rojo else if (enfocada) acento else Color.Transparent, forma)
    if (f.enfocable) m = m.alPasarRaton { if (estado.foco != f.clave) { estado.enfocar(f.clave, raton = true); SonidosNavegacion.mover() } }
    if (f.a != null && f.clase != FilaConexion.Clase.Barra) m = m.toque(::elegir)
    Row(m.heightIn(min = 54.dp).padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        val icono = f.icono
        if (f.ls != null) MonogramaLs(f.ls, 34.dp)
        if (icono != null) Box(
            Modifier.size(34.dp).clip(CircleShape).background(if (f.activa && f.clase == FilaConexion.Clase.Accion) acento else if (f.enfocable) AioColores.Circulo else Color.Transparent)
                .let { if (f.clase == FilaConexion.Clase.Barra && f.a != null) it.toque(::elegir) else it },
            contentAlignment = Alignment.Center,
        ) { AioIcono(icono, if (f.activa && f.clase == FilaConexion.Clase.Accion) Color.White else tinta, 18.dp) }
        Column(Modifier.weight(1f)) {
            Texto(f.titulo, if (!f.enfocable && f.icono == null) texto(14.sp, color = tinta) else texto(15.5.sp, FontWeight.SemiBold, tinta), lineas = if (f.enfocable) 1 else 3)
            val (t, c) = when {
                confirmando && f.confirmar != null -> f.confirmar to AioColores.Texto
                haciendo != null -> haciendo to AioColores.Naranja
                resultado != null -> resultado.texto to if (resultado.error) Color(0xFFFF8A8D) else AioColores.Verde
                else -> f.detalle to AioColores.Apagado
            }
            if (t.isNotEmpty()) Texto(t, texto(12.5.sp, color = c), Modifier.padding(top = 2.dp), lineas = if (f.enfocable) 3 else 7)
            if (f.clase == FilaConexion.Clase.Campo) CampoClave(campo, estado.clave, { estado.clave = it; estado.resultados.remove("clave") }, estado.verClave, "Conectar", estado::mandarClave)
        }
        when (f.clase) {
            FilaConexion.Clase.Interruptor -> Interruptor(f.activa)
            FilaConexion.Clase.Barra -> {
                BarraNivel(f.nivel, f.apagada, Modifier.width(300.dp)) { n -> estado.enfocar(f.clave, raton = true); f.poner?.invoke(n) }
                Box(Modifier.width(50.dp), contentAlignment = Alignment.CenterEnd) { Texto("${f.nivel} %", texto(14.sp, FontWeight.Bold, tinta), sinCorte = true) }
            }
            else -> {
                if (f.derecha.isNotEmpty()) Texto(f.derecha, texto(13.sp, color = AioColores.TextoSecundario), sinCorte = true)
                if (f.clase == FilaConexion.Clase.Opcion && f.activa) AioIcono(AioIconos.Palomita, acento, 20.dp)
            }
        }
        // lo de X, para el dedo y el ratón; con el control lo dice la indicación de abajo
        if (f.x != null && haciendo == null) Box(
            Modifier.height(34.dp).clip(CircleShape).background(if (confirmando) AioColores.Rojo else AioColores.Circulo)
                .toque { estado.enfocar(f.clave, raton = true); SonidosNavegacion.elegir(); f.x.invoke() }.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) { Texto(if (confirmando) "Sí, olvidar" else f.textoX, texto(13.sp, FontWeight.SemiBold), sinCorte = true) }
    }
}

/** Una barra de 0 a 100: un toque la pone ahí y arrastrar la lleva. Solo se queda con el gesto si va de lado. */
@Composable
private fun BarraNivel(nivel: Int, apagada: Boolean, modifier: Modifier, alPoner: (Int) -> Unit) {
    val poner = rememberUpdatedState(alPoner)
    val acento = LocalAioTema.current.acento
    val color = if (apagada) AioColores.BordeTenue else acento
    Box(
        modifier.medida("caja", "barra").height(34.dp)
            .pointerInput(Unit) { detectTapGestures { poner.value((it.x * 100 / size.width).toInt().coerceIn(0, 100)) } }
            .pointerInput(Unit) { detectHorizontalDragGestures { c, _ -> c.consume(); poner.value((c.position.x * 100 / size.width).toInt().coerceIn(0, 100)) } },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(AioColores.Circulo)) {
            Box(Modifier.fillMaxWidth(nivel / 100f).fillMaxHeight().clip(CircleShape).background(color))
        }
    }
}

@Composable
private fun CampoClave(campo: FocusRequester, valor: String, alCambiar: (String) -> Unit, ver: Boolean, listo: String, alListo: () -> Unit) {
    Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(42.dp).clip(RoundedCornerShape(10.dp)).background(AioColores.FondoOscuro).border(1.dp, AioColores.BordeTenue, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
        CampoTexto(valor, if (ver) valor else "•".repeat(valor.length), texto(16.sp), alCambiar, Modifier.fillMaxWidth(), pedir = campo, alEnter = alListo, etiquetaListo = listo, oculto = !ver)
    }
}

/** Una pregunta encima del panel: lo de atrás no recibe nada. */
@Composable
private fun Encima(contenido: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().tapaElRaton().background(AioColores.FondoOscuro.copy(alpha = 0.86f)).toque { }, contentAlignment = Alignment.Center) {
        Column(Modifier.width(520.dp).clip(RoundedCornerShape(20.dp)).background(AioColores.Boton).border(1.dp, AioColores.BordeTenue, RoundedCornerShape(20.dp)).padding(28.dp)) { contenido() }
    }
}

@Composable
private fun Botones(vararg b: Pair<String, () -> Unit>, alto: Dp = 44.dp) {
    Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        b.forEachIndexed { i, (t, hacer) ->
            Box(Modifier.height(alto).clip(CircleShape).background(if (i == 0) Color.White else AioColores.Circulo).toque { SonidosNavegacion.elegir(); hacer() }.padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
                Texto(t, texto(15.5.sp, FontWeight.Bold, if (i == 0) AioColores.FondoOscuro else AioColores.Texto), sinCorte = true)
            }
        }
    }
}

/** Lo que pide un dispositivo para emparejarse. */
@Composable
private fun Pregunta(estado: EstadoConexiones, p: PreguntaPareja, campo: FocusRequester) {
    when (p.que) {
        PreguntaPareja.Que.Escribir -> {
            Texto("Escribe este PIN en el dispositivo", titulo(24.sp), lineas = 2)
            Texto(p.pin, titulo(44.sp), Modifier.padding(top = 12.dp), sinCorte = true)
            Texto("Si es un teclado, termina con Enter.", texto(14.sp, color = AioColores.TextoSecundario), Modifier.padding(top = 8.dp), lineas = 2)
            Botones("Cancelar" to { estado.responder(false) })
        }
        PreguntaPareja.Que.Confirmar -> {
            Texto("¿El dispositivo muestra este mismo PIN?", titulo(24.sp), lineas = 2)
            Texto(p.pin, titulo(44.sp), Modifier.padding(top = 12.dp), sinCorte = true)
            Botones("Sí, es el mismo" to { estado.responder(true) }, "Cancelar" to { estado.responder(false) })
        }
        PreguntaPareja.Que.Pedir -> {
            Texto("Escribe el PIN del dispositivo", titulo(24.sp), lineas = 2)
            Texto("Viene en su manual; muchos usan 0000 o 1234.", texto(14.sp, color = AioColores.TextoSecundario), Modifier.padding(top = 6.dp), lineas = 2)
            CampoClave(campo, estado.pin, { estado.pin = it }, true, "Emparejar") { estado.responder(true) }
            Botones("Emparejar" to { estado.responder(true) }, "Cancelar" to { estado.responder(false) })
        }
    }
}
