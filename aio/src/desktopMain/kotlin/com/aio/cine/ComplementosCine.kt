package com.aio.cine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.SostenerA
import com.aio.ui.SonidosNavegacion
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.juegos.CampoTexto
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.alinearCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo
import kotlinx.coroutines.launch

/** Un complemento instalado en el mapa de enfoque. */
internal data class EnComplemento(val url: String)

/** Las cajas de texto de Complementos (empiezan con «campo»: B las deja). */
private const val CampoRepo = "campoRepo"

/** Lo que se abre encima en Complementos. */
private sealed interface PanelComplementos {
    data class Detalle(val url: String) : PanelComplementos
    data object Etiquetas : PanelComplementos
    data object Probar : PanelComplementos
}

/**
 * Complementos de Cine (se llega desde Configuración › Cine › Complementos): cuentas arriba; a la izquierda añadir un complemento y los
 * instalados (el orden es la prioridad: se arrastran, o se levantan con A sostenido, X o Alt con ↑↓); a la derecha los plugins, sus repositorios y otros
 * JSON (etiquetas de streams, colecciones y tipografía de subtítulos).
 */
@Composable
internal fun ComplementosCine(motor: MotorCine, estado: EstadoCine, mapa: MapaEnfoque) {
    val v = motor.vistaComplementos()
    val acento = LocalAioTema.current.acento
    val alcance = rememberCoroutineScope()
    val portapapeles = androidx.compose.ui.platform.LocalClipboardManager.current
    var url by remember { mutableStateOf("") }
    var urlRepo by remember { mutableStateOf("") }
    var teclado by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf<PanelComplementos?>(null) }
    val pedirUrl = remember { FocusRequester() }
    val pedirRepo = remember { FocusRequester() }
    val mov = estado.moviendo?.takeIf { m -> v.complementos.any { it.url == m.url } }
    // el orden que se ve: con uno en movimiento, ya en su lugar nuevo
    val lista = if (mov == null) v.complementos else v.complementos.toMutableList().also { l ->
        val c = l.removeAt(mov.desde.coerceIn(0, l.lastIndex))
        l.add(mov.hasta.coerceIn(0, l.size), c)
    }
    val enfocado = (mapa.enfocado as? EnComplemento)?.url?.let { u -> lista.firstOrNull { it.url == u } }
    fun instalar(u: String) {
        val limpio = u.trim()
        if (limpio.isEmpty()) { estado.aviso = "Escribe o pega la dirección del manifest.json."; return }
        alcance.launch {
            estado.aviso = "Instalando…"
            val error = motor.instalarComplemento(limpio)
            estado.aviso = error ?: "Se instaló el complemento."
            if (error == null) url = ""
        }
    }
    fun soltar(m: MovimientoComplemento) {
        if (m.hasta != m.desde) motor.moverComplemento(m.desde, m.hasta)
        estado.moviendo = null
    }
    fun levantar(u: String, sostenido: Boolean): MovimientoComplemento? {
        val i = v.complementos.indexOfFirst { it.url == u }
        if (i < 0 || v.complementos.size < 2) return null
        mapa.enfocado = EnComplemento(u)
        return MovimientoComplemento(u, i, i, sostenido).also { estado.moviendo = it }
    }
    fun llevar(m: MovimientoComplemento, i: Int): MovimientoComplemento {
        val h = i.coerceIn(0, v.complementos.lastIndex)
        if (h != m.hasta) SonidosNavegacion.mover()
        mapa.enfocado = EnComplemento(m.url)
        return m.copy(hasta = h).also { estado.moviendo = it }
    }
    val sostener = remember { SostenerA() }
    fun levantarSiSigue() { val u = sostener.esperando as? String; if (u != null && sostener.cumplido()) { sostener.olvidar(); levantar(u, true)?.let { SonidosNavegacion.elegir() } } }
    val levantarAhora by androidx.compose.runtime.rememberUpdatedState(::levantarSiSigue)
    androidx.compose.runtime.LaunchedEffect(sostener.esperando) { if (sostener.esperando != null) while (true) { kotlinx.coroutines.delay(40); levantarAhora() } }
    val arrastre = remember { ArrastreColumna() }
    fun pasarSobre(u: Any) { estado.moviendo?.let { m -> val i = lista.indexOfFirst { it.url == u }; if (i >= 0) llevar(m, i) } }
    ManejarEntrada(panel == null) { e ->
        val pulsar = e.tipo == TipoEvento.Pulsar
        val dir = when (e.boton) { Boton.Arriba -> -1; Boton.Abajo -> 1; else -> 0 }
        if (e.boton == Boton.A && mov == null) {
            // A sobre un complemento: un toque lo abre (al soltar); sostenida, lo levanta
            when (e.tipo) {
                TipoEvento.Pulsar -> { sostener.pulsar(enfocado?.url ?: return@ManejarEntrada false) }
                TipoEvento.Repetir -> { if (sostener.esperando == null) return@ManejarEntrada false; levantarSiSigue() }
                TipoEvento.Soltar -> { sostener.soltar() ?: return@ManejarEntrada false; if (mapa.elegir()) SonidosNavegacion.elegir() }
            }
            return@ManejarEntrada true
        }
        if (e.boton == Boton.A && mov?.sostenido == true) { if (e.tipo == TipoEvento.Soltar) { soltar(mov); SonidosNavegacion.elegir() }; return@ManejarEntrada true }
        if (!e.baja) return@ManejarEntrada false
        if (mov == null && dir != 0) {
            val sostenida = sostener.esperando as? String
            if (sostenida != null) { sostener.olvidar(); levantar(sostenida, true)?.let { llevar(it, it.hasta + dir) }; return@ManejarEntrada true }
            if (e.alt && enfocado != null) { levantar(enfocado.url, true)?.let { soltar(llevar(it, it.hasta + dir)) }; return@ManejarEntrada true }
        }
        sostener.olvidar()
        if (mov != null) {
            // moviendo: ↑↓ lo cambian de lugar, A lo suelta, B lo regresa; lo demás no hace nada
            when (e.boton) {
                Boton.Arriba, Boton.Abajo -> llevar(mov, mov.hasta + dir)
                Boton.A -> if (pulsar) soltar(mov)
                Boton.B, Boton.X -> if (pulsar) { estado.moviendo = null }
                else -> return@ManejarEntrada e.boton == Boton.Izquierda || e.boton == Boton.Derecha
            }
            return@ManejarEntrada true
        }
        if (!pulsar) return@ManejarEntrada false
        val c = enfocado ?: return@ManejarEntrada false
        val i = lista.indexOf(c)
        when (e.boton) {
            Boton.X -> { estado.moviendo = MovimientoComplemento(c.url, i, i); true }
            Boton.Y -> { panel = PanelComplementos.Detalle(c.url); true }
            Boton.Vista -> { motor.activarComplemento(c.url, !c.activo); true }
            else -> false
        }
    }
    CajaCss(Modifier.fillMaxSize()) {
        ColumnaCss(Modifier.fillMaxSize()) {
            FilaCss(Modifier.padding(start = 32.dp, end = 32.dp, top = 4.dp, bottom = 10.dp), separacion = 12.dp) {
                Cuenta(v.complementos.size, "Complementos")
                Cuenta(v.activos, "Activos")
                Cuenta(v.catalogos, "Catálogos")
                Cuenta(v.repositorios.size, "Repositorios de plugins")
                Cuenta(v.proveedores, "Proveedores")
            }
            FilaCss(Modifier.fillMaxWidth().pesoCss(1f).padding(horizontal = 32.dp), separacion = 20.dp, alinear = AlinearCss.Inicio) {
                val scroll = rememberScrollState()
                var vista by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
                RecorrerAlArrastrar(arrastre, scroll, { vista }, ::pasarSobre)
                ColumnaCss(Modifier.pesoCss(1.15f).fillMaxSize().onGloballyPositioned { vista = it }.verticalScroll(scroll), separacion = 10.dp) {
                    SeccionTitulo("Añadir complemento")
                    FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp) {
                        CampoUrl(url, "https://…/manifest.json", ClaveCampo, pedirUrl, Modifier.pesoCss(1f)) { url = it }
                        BotonCine("Instalar complemento", "comp:instalar", fondo = acento, peso = FontWeight.Bold) { instalar(url) }
                    }
                    FilaCss(separacion = 8.dp, envolver = true) {
                        BotonCine("Elegir archivo .json", "comp:archivo", icono = AioIconos.Archivo) {
                            val texto = elegirArchivo("Elegir archivo .json", ".json") ?: return@BotonCine
                            // un .json con una o varias direcciones de complementos (p. ej. una lista exportada)
                            val urls = Regex("""https?://[^\s"'<>]+?manifest\.json""").findAll(texto).map { it.value }.distinct().toList()
                            if (urls.isEmpty()) estado.aviso = "Ese archivo no tiene la dirección de ningún manifest.json."
                            else alcance.launch {
                                var bien = 0
                                urls.forEach { u -> if (motor.instalarComplemento(u) == null) bien++ }
                                estado.aviso = "Se instalaron $bien de ${urls.size} complemento(s) del archivo."
                            }
                        }
                        BotonCine("Pegar del portapapeles", "comp:pegar", icono = AioIconos.i069) {
                            portapapeles.getText()?.text?.trim()?.let { url = it }
                        }
                        BotonCine("Teclado de AIO", "comp:teclado", icono = AioIconos.Teclado) { teclado = !teclado }
                    }
                    if (teclado) TecladoAio(
                        extras = listOf("https://", ".", "/", ":", "-", "_", "manifest.json"),
                        claveListo = "comp:tecladoListo", listo = "Instalar",
                        alEscribir = { t -> url = escribirEn(url, t) },
                        alListo = { instalar(url) },
                    )
                    Texto(
                        "Acepta la URL del manifiesto (manifest.json). Nuvio la valida y carga los detalles antes de instalar. Un complemento configurable abre su página de configuración.",
                        texto(12.sp, color = AioColores.Apagado),
                    )
                    FilaCss(Modifier.fillMaxWidth().padding(top = 6.dp), justificar = Justificar.Entre) {
                        SeccionTitulo("Complementos instalados")
                        val n = enfocado?.let(lista::indexOf)
                        if (n != null) Texto(posicionDe(n + 1, lista.size, "de ${lista.size} · el orden define la prioridad"), texto(12.sp, FontWeight.Bold), sinCorte = true)
                        else Texto("${lista.size} · el orden define la prioridad", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                    }
                    ColumnaCss(
                        Modifier.fillMaxWidth().padding(4.dp).columnaArrastrable(
                            arrastre, alLevantar = { levantar(it as String, true) != null }, alPasarSobre = ::pasarSobre,
                            alSoltar = { bien -> estado.moviendo?.let { m -> if (bien) { soltar(m); SonidosNavegacion.elegir() } else estado.moviendo = null } },
                        ),
                        separacion = 8.dp,
                    ) {
                        lista.forEach { c -> androidx.compose.runtime.key(c.url) {
                            FilaComplemento(
                                c, enfocado == c, mov?.url == c.url, acento,
                                alElegir = { panel = PanelComplementos.Detalle(c.url) },
                                alConfigurar = { panel = PanelComplementos.Detalle(c.url) },
                                alActualizar = { motor.actualizarComplemento(c.url); estado.aviso = "Actualizando ${c.nombre}…" },
                                alEliminar = { motor.quitarComplemento(c.url); estado.aviso = "Se quitó ${c.nombre}." },
                                modifier = Modifier.filaArrastrable(arrastre, c.url),
                            )
                        } }
                        if (lista.isEmpty()) MensajeCine("No tienes complementos. Pega arriba la dirección de un manifest.json.")
                    }
                    Box(Modifier.height(80.dp))
                }
                ColumnaCss(Modifier.pesoCss(1f).fillMaxSize().verticalScroll(rememberScrollState()), separacion = 10.dp) {
                    SeccionTitulo("Plugins")
                    ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(4.dp)) {
                        RenglonLista(
                            "Usar proveedores de plugins", "Se usan durante la búsqueda de streams", "comp:plugins",
                            final = { Interruptor(v.pluginsActivos, acento) },
                        ) { motor.activarPlugins(!v.pluginsActivos) }
                        RenglonLista(
                            "Agrupar por repositorio", "En Fuentes, un proveedor por repositorio", "comp:agrupar", ultimo = true,
                            final = { Interruptor(v.agruparPorRepositorio, acento) },
                        ) { motor.agruparPorRepositorio(!v.agruparPorRepositorio) }
                    }
                    FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp) {
                        CampoUrl(urlRepo, "URL del repositorio de plugins", CampoRepo, pedirRepo, Modifier.pesoCss(1f)) { urlRepo = it }
                        BotonCine("Instalar", "comp:instalarRepo", fondo = acento, peso = FontWeight.Bold) {
                            val u = urlRepo.trim()
                            if (u.isEmpty()) estado.aviso = "Escribe o pega la dirección del repositorio."
                            else alcance.launch {
                                val error = motor.instalarRepositorioPlugins(u)
                                estado.aviso = error ?: "Se instaló el repositorio."
                                if (error == null) urlRepo = ""
                            }
                        }
                    }
                    ColumnaCss(Modifier.fillMaxWidth(), separacion = 8.dp) {
                        v.repositorios.forEach { r ->
                            FilaCss(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta)
                                    .border(1.dp, AioColores.BordeTarjeta, RoundedCornerShape(12.dp)).padding(vertical = 11.dp, horizontal = 13.dp),
                                separacion = 12.dp,
                            ) {
                                ColumnaCss(Modifier.pesoCss(1f), separacion = 3.dp) {
                                    Texto(r.nombre, texto(14.sp, FontWeight.Bold), sinCorte = true)
                                    val detalle = r.error ?: listOfNotNull("${r.proveedores} proveedor${if (r.proveedores == 1) "" else "es"}", if (r.actualizando) "actualizando…" else r.actualizado).joinToString(" · ")
                                    Texto(detalle, texto(12.sp, color = if (r.error != null) AioColores.Naranja else AioColores.Apagado), sinCorte = true)
                                }
                                BotonChico(AioIconos.Recargar, "repo:actualizar:${r.url}", 32.dp, 16.dp) { motor.actualizarRepositorioPlugins(r.url) }
                                BotonChico(AioIconos.i073, "repo:quitar:${r.url}", 32.dp, 16.dp) { motor.quitarRepositorioPlugins(r.url) }
                            }
                        }
                    }
                    if (v.repositorios.isNotEmpty()) BotonCine("Probar un proveedor", "comp:probar", Modifier.alinearCss(AlinearCss.Inicio)) { panel = PanelComplementos.Probar }
                    SeccionTitulo("Otros JSON", Modifier.padding(top = 6.dp))
                    ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(4.dp)) {
                        val n = v.etiquetas.size
                        RenglonLista(
                            "Etiquetas de streams (estilo Fusion)",
                            "URL JSON · " + (if (n == 0) "ninguna importada" else "$n importada${if (n == 1) "" else "s"}") + " · cada una se actualiza o elimina por separado",
                            "comp:etiquetas", icono = AioIconos.i074,
                        ) { panel = PanelComplementos.Etiquetas }
                        RenglonLista("Colecciones", "Importar o copiar su JSON", "comp:colecciones", icono = AioIconos.Biblioteca) {
                            estado.abrir(PantallaCine.Colecciones)
                        }
                        RenglonLista(
                            "Tipografía de subtítulos", "Archivo .ttf u .otf de hasta 10 MB", "comp:tipografia", icono = AioIconos.Subtitulos, ultimo = true,
                        ) {
                            val f = elegirArchivoBytes("Elegir tipografía", listOf(".ttf", ".otf")) ?: return@RenglonLista
                            estado.aviso = if (f.second.size > 10 * 1024 * 1024) "La tipografía pesa más de 10 MB."
                            else motor.importarTipografia(f.first, f.second) ?: "Se agregó la tipografía «${f.first}»."
                        }
                    }
                    Box(Modifier.height(80.dp))
                }
            }
        }
        val pistas = when {
            mov != null -> {
                val nombre = v.complementos.firstOrNull { it.url == mov.url }?.nombre ?: ""
                listOf(
                    Pista("↑↓", "Mover $nombre"), Pista("A", if (mov.sostenido) "Suelta para dejarlo aquí" else "Dejarlo aquí"), Pista("B", "Regresarlo a su lugar"),
                )
            }
            else -> listOf(Pista("A", "Elegir"), if (com.aio.shell.conTeclas()) Pista("Alt+↑↓", "Mover") else Pista("Mantener A", "Mover"), Pista("Y", "Configurar"), Pista("View", "Activar o desactivar"), Pista("B", "Atrás"))
        }
        CapasCine(pistas)
        when (val p = panel) {
            is PanelComplementos.Detalle -> v.complementos.firstOrNull { it.url == p.url }?.let { c -> DetalleComplemento(c, motor, estado) { panel = null } } ?: run { panel = null }
            PanelComplementos.Etiquetas -> PanelEtiquetas(v, motor, estado) { panel = null }
            PanelComplementos.Probar -> PanelProbar(v, motor) { panel = null }
            null -> {}
        }
    }
}

/** Escribe con el teclado de AIO en un texto (Borrar quita la última letra). */
internal fun escribirEn(t: String, tecla: String): String = when (tecla) {
    "Borrar" -> t.dropLast(1)
    "Espacio" -> "$t "
    else -> t + tecla
}

/** Una cuenta de arriba («.card» 150 de ancho mínimo, relleno 10 16): el número («.h» 22) y qué es. */
@Composable
private fun Cuenta(n: Int, que: String) {
    ColumnaCss(Modifier.defaultMinSize(minWidth = 150.dp).tarjeta().padding(vertical = 10.dp, horizontal = 16.dp), separacion = 2.dp) {
        Texto("$n", titulo(22.sp, FontWeight.Normal), sinCorte = true)
        Texto(que, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
    }
}

/** «.fld»: caja de 42 (radio 12, fondo #0F131A, borde #2A3142) con el ícono de enlace y lo escrito. */
@Composable
private fun CampoUrl(valor: String, ayuda: String, clave: String, pedir: FocusRequester, modifier: Modifier, alCambiar: (String) -> Unit) {
    FilaCss(
        modifier.height(42.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF0F131A)).border(1.dp, AioColores.Circulo, RoundedCornerShape(12.dp))
            .accion(clave, 12.dp) { runCatching { pedir.requestFocus() } }.padding(horizontal = 15.dp),
        separacion = 8.dp,
    ) {
        AioIcono(AioIconos.Enlace, AioColores.TextoSecundario, 16.dp)
        CampoTexto(valor, valor.ifEmpty { ayuda }, texto(13.sp, color = AioColores.TextoSecundario), alCambiar, Modifier.pesoCss(1f), pedir, tecladoEnPantalla = false)
    }
}

/** Un complemento instalado: arrastrar, logo, nombre, versión y etiquetas; configurar, actualizar y quitar. */
@Composable
private fun FilaComplemento(
    c: ComplementoCine,
    enfocado: Boolean,
    moviendo: Boolean,
    acento: Color,
    alElegir: () -> Unit,
    alConfigurar: () -> Unit,
    alActualizar: () -> Unit,
    alEliminar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val forma = RoundedCornerShape(14.dp)
    FilaCss(
        modifier.zIndex(if (moviendo) 1f else 0f).fillMaxWidth().accion(EnComplemento(c.url), 14.dp, anillo = false, alElegir = alElegir).filaEnfocada(enfocado, 14.dp)
            .clip(forma).background(if (enfocado) AioColores.Boton else AioColores.Tarjeta).border(1.dp, if (moviendo) acento else AioColores.BordeTarjeta, forma)
            .padding(vertical = 11.dp, horizontal = 13.dp),
        separacion = 12.dp,
    ) {
        // el ícono va en línea dentro de un <span>: su renglón mide 21 (18 sobre la línea base y 3 debajo)
        Box(Modifier.height(21.dp)) { AioIcono(AioIconos.Arrastrar, AioColores.Apagado, 18.dp) }
        CajaCss(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(colorComplemento(c))) {
            c.logo?.let { com.aio.ui.ImagenPortada(it, Modifier.fillMaxSize()) }
        }
        ColumnaCss(Modifier.pesoCss(1f), separacion = 4.dp) {
            Texto(c.nombre, texto(14.sp, FontWeight.Bold), sinCorte = true)
            FilaCss(separacion = 5.dp, envolver = true) {
                val version = listOfNotNull(c.version?.let { "Versión $it" }, if (c.oficial) "oficial" else null).joinToString(" · ")
                if (version.isNotEmpty()) Texto(version, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                if (c.error != null) EtiquetaCine("Error", Color(0xFF3A1F24), Color(0xFFF2D0D1))
                else if (c.actualizando) EtiquetaCine("Actualizando")
                else if (c.activo) EtiquetaCine("Activo", Color(63, 207, 142).copy(alpha = 0.18f), AioColores.Verde)
                else EtiquetaCine("Desactivado", Color(0xFF3A1F24), Color(0xFFF2D0D1))
                if (c.catalogos > 0) EtiquetaCine("${c.catalogos} catálogo${if (c.catalogos == 1) "" else "s"}")
                if (c.configurable) EtiquetaCine("Configurable")
                c.recursos.filter { it != "Catálogos" && it != "Metadatos" }.forEach { EtiquetaCine(it) }
                if (moviendo) EtiquetaCine("Moviendo", acento, Color.White)
            }
        }
        BotonChico(AioIconos.i035, "comp:configurar:${c.url}", 34.dp, 17.dp, alConfigurar)
        BotonChico(AioIconos.Recargar, "comp:actualizar:${c.url}", 34.dp, 17.dp, alActualizar)
        BotonChico(AioIconos.i073, "comp:eliminar:${c.url}", 34.dp, 17.dp, alEliminar)
    }
}

/** El color del logo mientras no hay imagen (como en la ilustración: el de cada complemento conocido). */
private fun colorComplemento(c: ComplementoCine): Color = when {
    "cinemeta" in c.url -> Color(0xFF7C5CFF)
    "torrentio" in c.url -> AioColores.Verde
    "opensubtitles" in c.url -> AioColores.Naranja
    "comet" in c.url -> Color(0xFF2F7BFF)
    "kitsu" in c.url -> AioColores.Rojo
    else -> colorDe(c.url)
}

/** «.ib» chico (34 o 32) con su ícono: se elige con clic (la fila se recorre con la cruceta). */
@Composable
private fun BotonChico(icono: ImageVector, clave: String, tamano: Dp, tamanoIcono: Dp, alElegir: () -> Unit) {
    CajaCss(
        Modifier.medida("caja", "ib").size(tamano).clip(RoundedCornerShape(12.dp))
            .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClick = alElegir),
        alineacion = Alignment.Center,
    ) { AioIcono(icono, AioColores.TextoSecundario, tamanoIcono) }
}

/** «.lst»: renglón de lista (relleno 12 16, separación 14, línea de abajo #1F2533) con ícono opcional y lo del final. */
@Composable
private fun RenglonLista(
    titulo: String,
    detalle: String,
    clave: String,
    icono: ImageVector? = null,
    ultimo: Boolean = false,
    final: (@Composable () -> Unit)? = null,
    alElegir: () -> Unit,
) {
    FilaCss(
        Modifier.fillMaxWidth().accion(clave, 12.dp, alElegir = alElegir)
            .drawBehind { if (!ultimo) drawLine(AioColores.Separador, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1f) }
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = if (ultimo) 12.dp else 13.dp),
        separacion = 14.dp,
    ) {
        if (icono != null) CajaCss(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(AioColores.Boton), alineacion = Alignment.Center) {
            AioIcono(icono, AioColores.TextoSecundario, 18.dp)
        }
        ColumnaCss(Modifier.pesoCss(1f), separacion = 2.dp) {
            Texto(titulo, texto(14.sp, FontWeight.SemiBold), sinCorte = true)
            Texto(detalle, texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
        if (final != null) final() else AioIcono(AioIconos.i070, AioColores.TextoSecundario, 18.dp)
    }
}

/** «.tog»: interruptor de 44×26 (encendido: el color principal con la bolita blanca a la derecha). */
@Composable
internal fun Interruptor(activo: Boolean, acento: Color) {
    CajaCss(
        Modifier.size(44.dp, 26.dp).clip(RoundedCornerShape(13.dp)).background(if (activo) acento else AioColores.Circulo).padding(3.dp),
        alineacion = if (activo) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(if (activo) Color.White else AioColores.TextoSecundario))
    }
}

/** Abre el selector de archivos del sistema; devuelve el texto del archivo (null si se cancela). */
internal fun elegirArchivo(titulo: String, extension: String): String? = elegirArchivoBytes(titulo, listOf(extension))?.second?.decodeToString()

/** Abre el selector de archivos del sistema; devuelve el nombre y los bytes (null si se cancela). */
internal fun elegirArchivoBytes(titulo: String, extensiones: List<String>): Pair<String, ByteArray>? = runCatching {
    val d = java.awt.FileDialog(null as java.awt.Frame?, titulo, java.awt.FileDialog.LOAD)
    d.setFilenameFilter { _, n -> extensiones.any { n.lowercase().endsWith(it) } }
    d.isVisible = true
    val f = d.file ?: return null
    f to java.io.File(d.directory, f).readBytes()
}.getOrNull()

/** Y o el engrane: lo de un complemento (descripción, dirección) y lo que se puede hacer con él. */
@Composable
private fun DetalleComplemento(c: ComplementoCine, motor: MotorCine, estado: EstadoCine, alCerrar: () -> Unit) {
    val portapapeles = androidx.compose.ui.platform.LocalClipboardManager.current
    val i = motor.vistaComplementos().complementos.indexOfFirst { it.url == c.url }
    val total = motor.vistaComplementos().complementos.size
    DialogoCine(c.nombre, if (c.configurable) "det:configurar" else "det:activar", alCerrar) {
        Texto(listOfNotNull(c.version?.let { "Versión $it" }, c.recursos.joinToString(", ").ifEmpty { null }).joinToString(" · "), texto(12.sp, color = AioColores.Apagado))
        c.descripcion?.let { Texto(it, texto(13.sp, color = AioColores.TextoSecundario), lineas = 4) }
        Texto(c.url, texto(12.sp, color = AioColores.Apagado), lineas = 2)
        Box(Modifier.height(4.dp))
        if (c.configurable) BotonCine("Abrir su página de configuración", "det:configurar", Modifier.fillMaxWidth(), icono = AioIconos.i035) {
            if (motor.paginaConfiguracion(c.url) == null) estado.aviso = "No se pudo abrir la configuración de ${c.nombre}."
            alCerrar()
        }
        BotonCine(if (c.activo) "Desactivar" else "Activar", "det:activar", Modifier.fillMaxWidth()) { motor.activarComplemento(c.url, !c.activo); alCerrar() }
        if (i > 0) BotonCine("Subir (más prioridad)", "det:subir", Modifier.fillMaxWidth()) { motor.moverComplemento(i, i - 1); alCerrar() }
        if (i in 0 until total - 1) BotonCine("Bajar (menos prioridad)", "det:bajar", Modifier.fillMaxWidth()) { motor.moverComplemento(i, i + 1); alCerrar() }
        BotonCine("Copiar la dirección", "det:copiar", Modifier.fillMaxWidth(), icono = AioIconos.i069) {
            portapapeles.setText(AnnotatedString(c.url)); estado.aviso = "Se copió la dirección de ${c.nombre}."; alCerrar()
        }
        BotonCine("Cerrar", "det:cerrar", Modifier.fillMaxWidth()) { alCerrar() }
    }
}

/** Etiquetas de streams (JSON estilo Fusion): importar de una URL, usar una o quitarla. */
@Composable
private fun PanelEtiquetas(v: VistaComplementosCine, motor: MotorCine, estado: EstadoCine, alCerrar: () -> Unit) {
    val portapapeles = androidx.compose.ui.platform.LocalClipboardManager.current
    val alcance = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }
    val pedir = remember { FocusRequester() }
    DialogoCine("Etiquetas de streams", "eti:pegar", alCerrar, ancho = 520.dp) {
        Texto("Un JSON de etiquetas (estilo Fusion) por URL. Se usa una a la vez para marcar calidad, HDR, audio… en Fuentes.", texto(12.sp, color = AioColores.Apagado))
        CampoUrl(url, "https://…/etiquetas.json", "campoEtiquetas", pedir, Modifier.fillMaxWidth()) { url = it }
        FilaCss(separacion = 8.dp) {
            BotonCine("Pegar del portapapeles", "eti:pegar", icono = AioIconos.i069) { portapapeles.getText()?.text?.trim()?.let { url = it } }
            BotonCine("Importar", "eti:importar", fondo = LocalAioTema.current.acento, peso = FontWeight.Bold) {
                val u = url.trim()
                if (u.isNotEmpty()) alcance.launch { estado.aviso = motor.importarEtiquetas(u) ?: "Se importaron las etiquetas.".also { url = "" } }
            }
        }
        v.etiquetas.forEach { e ->
            FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp) {
                ColumnaCss(Modifier.pesoCss(1f)) {
                    Texto(e.nombre, texto(14.sp, FontWeight.Bold), sinCorte = true)
                    Texto(if (e.activa) "En uso" else e.url, texto(12.sp, color = if (e.activa) AioColores.Verde else AioColores.Apagado), lineas = 1)
                }
                if (!e.activa) BotonCine("Usar", "eti:usar:${e.url}") { motor.activarEtiquetas(e.url) }
                BotonCine("Quitar", "eti:quitar:${e.url}") { motor.quitarEtiquetas(e.url) }
            }
        }
        BotonCine("Cerrar", "eti:cerrar", Modifier.fillMaxWidth()) { alCerrar() }
    }
}

/** «Probar un proveedor»: elige uno y dice qué encontró. */
@Composable
private fun PanelProbar(v: VistaComplementosCine, motor: MotorCine, alCerrar: () -> Unit) {
    val alcance = rememberCoroutineScope()
    var resultado by remember { mutableStateOf<String?>(null) }
    DialogoCine("Probar un proveedor", v.listaProveedores.firstOrNull()?.let { "prov:${it.id}" } ?: "prov:cerrar", alCerrar, ancho = 520.dp) {
        Texto(resultado ?: "Elige un proveedor: se le pide un título conocido y se dice cuántos streams encontró.", texto(13.sp, color = AioColores.TextoSecundario))
        ColumnaCss(Modifier.fillMaxWidth().height(320.dp).verticalScroll(rememberScrollState()), separacion = 6.dp) {
            v.listaProveedores.forEach { p ->
                BotonCine("${p.nombre} · ${p.repositorio}" + if (p.activo) "" else " (apagado)", "prov:${p.id}", Modifier.fillMaxWidth()) {
                    resultado = "Probando ${p.nombre}…"
                    alcance.launch { resultado = "${p.nombre}: " + motor.probarProveedor(p.id) }
                }
            }
            if (v.listaProveedores.isEmpty()) Texto("Tus repositorios aún no tienen proveedores.", texto(13.sp, color = AioColores.Apagado))
        }
        BotonCine("Cerrar", "prov:cerrar", Modifier.fillMaxWidth()) { alCerrar() }
    }
}
