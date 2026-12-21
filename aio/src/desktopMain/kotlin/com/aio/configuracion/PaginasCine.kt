package com.aio.configuracion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.cine.BotonCine
import com.aio.cine.CapasCine
import com.aio.shell.Pista
import androidx.compose.foundation.layout.fillMaxSize
import com.aio.juegos.CampoTexto
import com.aio.cine.DialogoCine
import com.aio.cine.FilaBoton
import com.aio.cine.FilaCineAjuste
import com.aio.cine.FilaDato
import com.aio.cine.FilaElemento
import com.aio.cine.FilaInterruptor
import com.aio.cine.FilaIr
import com.aio.cine.FilaOpciones
import com.aio.cine.FilaTexto
import com.aio.cine.FilaVarias
import com.aio.cine.GrupoCineAjustes
import com.aio.cine.PaginaCine
import com.aio.cine.TecladoAio
import com.aio.entrada.accion
import com.aio.juegos.PreferenciasJuegos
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
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo

/*
 * Configuración › Cine (AjustesCine.dc.html): la página de los 60 FPS y, con las mismas filas, las de los ajustes
 * de Nuvio que la ilustración solo lista en el menú.
 */

/** El ícono de cada página (también el de sus filas cuando no traen otro). */
fun iconoDe(p: PaginaCine): ImageVector = when (p) {
    PaginaCine.SesentaFps -> AioIconos.i029
    PaginaCine.Reproduccion, PaginaCine.Reproductor, PaginaCine.Fuentes, PaginaCine.Siguiente, PaginaCine.Segmentos,
    PaginaCine.Interfaz, PaginaCine.Audio, PaginaCine.Subtitulos, PaginaCine.Video, PaginaCine.Bufer, PaginaCine.P2p,
    -> AioIconos.Reproducir
    PaginaCine.Contenido, PaginaCine.Complementos, PaginaCine.Plugins, PaginaCine.Servidores -> AioIconos.Complemento
    PaginaCine.Integraciones, PaginaCine.Tmdb, PaginaCine.MdbList, PaginaCine.Debrid, PaginaCine.Usenet -> AioIconos.Enlace
    PaginaCine.Seguimiento -> AioIconos.Ojo
    PaginaCine.Diseno, PaginaCine.Inicio, PaginaCine.Meta, PaginaCine.SeguirViendo, PaginaCine.Poster, PaginaCine.Streams,
    PaginaCine.VistaPrevia,
    -> AioIconos.Biblioteca
    PaginaCine.Notificaciones -> AioIconos.Campana
    PaginaCine.Avanzado -> AioIconos.i035
    PaginaCine.AcercaDe -> AioIconos.Info
}

/** El título de la página: nombre a la izquierda y «Configuración › Cine» a la derecha. */
@Composable
private fun TituloPaginaCine(nombre: String) {
    FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
        Texto(nombre, titulo(24.sp, peso = androidx.compose.ui.text.font.FontWeight.Normal), sinCorte = true)
        Texto("Configuración › Cine", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
    }
}

/** Un grupo con la tarjeta de sus filas y, debajo, la nota. */
@Composable
private fun GrupoCine(titulo: String, nota: String? = null, filas: @Composable () -> Unit) {
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo(titulo)
        ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(4.dp)) { filas() }
        if (nota != null) Texto(nota, texto(12.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp))
    }
}

/** La fila «.lst» de esta ilustración: relleno 12×16, ícono de 18 en su cuadro. */
@Composable
private fun FilaCineBase(
    icono: ImageVector,
    titulo: String,
    explicacion: String,
    linea: Boolean,
    modifier: Modifier = Modifier,
    derecha: @Composable () -> Unit = {},
) {
    FilaCss(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).let { if (linea) it.lineaAbajo() else it }
            .padding(vertical = 12.dp, horizontal = 16.dp),
        separacion = 14.dp,
    ) {
        CajaCss(Modifier.flexCss(encoger = 0f).size(36.dp).clip(RoundedCornerShape(10.dp)).background(AioColores.Boton), alineacion = Alignment.Center) {
            AioIcono(icono, AioColores.Texto, 18.dp)
        }
        ColumnaCss(Modifier.pesoCss(), separacion = 2.dp) {
            Texto(titulo, texto(14.sp, FontWeight.SemiBold))
            if (explicacion.isNotEmpty()) Texto(explicacion, texto(12.sp, color = AioColores.Apagado))
        }
        derecha()
    }
}

/** «.tag» grande (26 de alto): el atajo, o lo que hace una fila de acción. */
@Composable
private fun EtiquetaValor(t: String) {
    CajaCss(
        Modifier.flexCss(encoger = 0f).height(26.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF232A39)).padding(horizontal = 7.dp),
        alineacion = Alignment.Center,
    ) { Texto(t, texto(12.sp, FontWeight.ExtraBold, AioColores.TextoVidrio, espaciado = 0.3.sp), sinCorte = true) }
}

// ───────────────────────── 60 FPS ─────────────────────────

data class AccionesSesentaFps(
    val alCambiarAtajo: () -> Unit = {},
    val alProbar: () -> Unit = {},
    val alAbrirLossless: () -> Unit = {},
)

private val PasosPerfil = listOf(
    "Lossless Scaling debe estar instalado (es de pago en Steam). AIO no lo instala ni crea el perfil.",
    "Cine debe estar en ventana o sin bordes, nunca en pantalla completa exclusiva. AIO ya abre Cine sin bordes.",
    "En Lossless Scaling crea un perfil llamado «Cine AIO» y elige el programa de AIO.",
    "Generación de fotogramas: LSFG 1.1, modo Fixed, ×2. Usuarios de foros la recomiendan para películas y series porque el ritmo de cuadros es constante; LSFG 3 queda para juegos.",
    "Escalado: Off. En video, el escalado da resultados irregulares según los reportes; aquí solo se generan fotogramas.",
    "Captura: prueba WGC y DXGI y deja la que no parpadee.",
    "Cierra overlays (Steam, Discord, grabación, RTSS). Un overlay encima puede cortar la generación de fotogramas.",
    "Si al adelantar o cambiar de episodio se pierde el efecto, toca otra vez «60 FPS (LS)» en el menú rápido.",
)

@Composable
fun Pagina60Fps(p: PreferenciasJuegos, atajo: String, capturando: Boolean, acciones: AccionesSesentaFps = AccionesSesentaFps()) {
    val acento = LocalAioTema.current.acento
    TituloPaginaCine("60 FPS con Lossless Scaling")
    GrupoCine("Menú rápido") {
        FilaCineBase(
            AioIconos.i029, "Mostrar «60 FPS (LS)» en el menú rápido",
            "Aparece en la fila Cine del menú rápido mientras ves una película o serie", linea = true,
            Modifier.accion("ls:menu", 12.dp) { p.losslessCineEnMenu = !p.losslessCineEnMenu },
        ) { Interruptor(p.losslessCineEnMenu) }
        FilaCineBase(
            AioIconos.Reproducir, "Activar al empezar una película o serie", "AIO envía el atajo cuando el reproductor ya está en pantalla", linea = true,
            Modifier.accion("ls:auto", 12.dp) { p.losslessCineAlEmpezar = !p.losslessCineAlEmpezar },
        ) { Interruptor(p.losslessCineAlEmpezar) }
        FilaCineBase(
            AioIconos.Teclado, "Atajo de Lossless Scaling",
            if (capturando) "Pulsa la combinación · Esc cancela · Retroceso: Ctrl + Alt + S" else "Debe ser el mismo que tienes en Lossless Scaling",
            linea = false,
            Modifier.accion("ls:atajo", 12.dp, alElegir = acciones.alCambiarAtajo),
        ) { EtiquetaValor(if (capturando) "…" else atajo) }
    }
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Destino de fotogramas")
        FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp, alinear = AlinearCss.Centro) {
            val triple = p.losslessCineTriple
            Destino(
                "Duplicar (×2)", "Recomendado. 30 → 60 fps y 24 → 48 fps. Es lo que menos artefactos deja.", !triple, acento,
                Modifier.pesoCss().accion("ls:x2", 12.dp) { p.losslessCineTriple = false },
            )
            Destino(
                "×3 en monitores de 144 Hz", "24 → 72 fps. Solo si tu monitor llega a 144 Hz.", triple, acento,
                Modifier.pesoCss().accion("ls:x3", 12.dp) { p.losslessCineTriple = true },
            )
        }
        Texto(
            "Lossless Scaling multiplica los fotogramas: 60 fps exactos salen de contenido a 30 fps. Una película a 24 fps queda en 48 (×2) o 72 (×3).",
            texto(12.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp),
        )
        // el factor se elige en Lossless Scaling: AIO solo lo usa para los fps que muestra
        if (p.losslessCineTriple) Texto(
            "Pon ×3 también en tu perfil de Lossless Scaling: AIO solo envía el atajo y usa este dato para los fps que muestra.",
            texto(12.sp, color = AioColores.TextoSecundario), Modifier.padding(start = 4.dp),
        )
    }
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Crea el perfil «Cine AIO» en Lossless Scaling (una sola vez)")
        ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(vertical = 14.dp, horizontal = 16.dp), separacion = 9.dp) {
            PasosPerfil.forEachIndexed { i, paso ->
                FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp, alinear = AlinearCss.Inicio) {
                    CajaCss(Modifier.flexCss(encoger = 0f).size(22.dp).clip(CircleShape).background(AioColores.Boton), alineacion = Alignment.TopCenter) {
                        Texto("${i + 1}", texto(12.sp, FontWeight.ExtraBold), Modifier.padding(top = 3.dp), sinCorte = true)
                    }
                    // el paso 4 ocupa dos renglones de 17.4 (34.8) y sin este mínimo se quedaría en 34
                    Texto(paso, texto(12.sp, interlineado = 17.4.sp), Modifier.pesoCss().heightIn(min = if (i == 3) 35.dp else 0.dp))
                }
            }
            FilaCss(Modifier.padding(top = 4.dp), separacion = 8.dp) {
                BotonCine(
                    "Probar con un video de muestra", "ls:probar", fondo = AioColores.Texto, color = AioColores.Fondo,
                    peso = FontWeight.Bold, enfoqueGrande = true, alElegir = acciones.alProbar,
                )
                BotonCine("Abrir Lossless Scaling", "ls:abrir", alElegir = acciones.alAbrirLossless)
            }
        }
    }
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Menú rápido y Lossless Scaling juntos (sin probar)")
        ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(vertical = 12.dp, horizontal = 16.dp), separacion = 6.dp) {
            val familia = com.aio.ui.GlifosBotones.Local.current
            val combinacion = com.aio.ui.GlifosBotones.Combinacion.current
            Texto(
                com.aio.ui.GlifosBotones.texto("Al abrir el menú rápido (Vista + Menú), AIO envía el atajo para pausar Lossless Scaling, así el menú no se deforma ni se genera encima. Al cerrarlo, lo reactiva. Puede verse un parpadeo breve al cambiar de estado.", familia, combinacion),
                texto(12.sp, color = AioColores.TextoVidrio, interlineado = 18.sp),
            )
            Texto(
                "La combinación del menú rápido (${com.aio.ui.GlifosBotones.combinacion(combinacion, familia)}) la atrapa AIO antes que Cine: el reproductor no recibe sus botones (por ejemplo Menú para Episodios o Vista para Fuentes) cuando la haces.",
                texto(12.sp, color = AioColores.Apagado),
            )
        }
    }
}

@Composable
private fun Destino(nombre: String, explicacion: String, elegido: Boolean, acento: Color, modifier: Modifier) {
    val forma = RoundedCornerShape(12.dp)
    ColumnaCss(
        modifier.clip(forma).background(if (elegido) acento.copy(alpha = 0.10f) else Color(0xFF0F131A))
            .border(1.dp, if (elegido) acento else AioColores.Circulo, forma).padding(1.dp).padding(vertical = 10.dp, horizontal = 12.dp),
        separacion = 3.dp,
    ) {
        Texto(if (elegido) "✓ $nombre" else nombre, texto(14.sp, FontWeight.Bold))
        Texto(explicacion, texto(12.sp, color = AioColores.Apagado))
    }
}

// ───────────────────────── Las demás páginas ─────────────────────────

/** La ventana abierta sobre la página: qué fila y para qué. */
data class VentanaAjuste(val clave: String, val renombrar: Boolean = false)

/** Los grupos de [pagina] con sus filas. [alVentana] abre la lista, el texto o la confirmación de una fila. */
@Composable
fun PaginaAjustesCine(
    pagina: PaginaCine,
    grupos: List<GrupoCineAjustes>,
    alIr: (PaginaCine?) -> Unit,
    alVentana: (VentanaAjuste) -> Unit,
) {
    TituloPaginaCine(pagina.nombre)
    for (g in grupos) {
        GrupoCine(g.titulo, g.nota) {
            g.filas.forEachIndexed { i, f -> Fila(f, iconoDe(pagina), i < g.filas.lastIndex, alIr, alVentana) }
        }
    }
}

@Composable
private fun Fila(f: FilaCineAjuste, iconoPagina: ImageVector, linea: Boolean, alIr: (PaginaCine?) -> Unit, alVentana: (VentanaAjuste) -> Unit) {
    val icono = f.icono ?: iconoPagina
    val clave = "aj:${f.clave}"
    val apagada = if (f.activa) Modifier else Modifier.alpha(0.45f)
    fun accion(hacer: () -> Unit): () -> Unit = { if (f.activa) hacer() }

    @Composable
    fun fila(hacer: () -> Unit, derecha: @Composable () -> Unit) =
        FilaCineBase(icono, f.titulo, f.explicacion, linea, apagada.accion(clave, 12.dp, alElegir = accion(hacer)), derecha)

    when (f) {
        is FilaInterruptor -> fila({ f.cambiar(!f.valor) }) { Interruptor(f.valor) }
        is FilaOpciones -> fila({ alVentana(VentanaAjuste(f.clave)) }) { ValorYFlecha(f.opciones.getOrNull(f.elegida) ?: "—") }
        is FilaVarias -> fila({ alVentana(VentanaAjuste(f.clave)) }) { ValorYFlecha(f.resumen) }
        is FilaBoton -> fila({ if (f.confirmar != null) alVentana(VentanaAjuste(f.clave)) else f.hacer() }) { EtiquetaValor(f.boton) }
        is FilaTexto -> fila({ alVentana(VentanaAjuste(f.clave)) }) {
            ValorYFlecha(if (f.valor.isEmpty()) "Sin definir" else if (f.secreto) "••••" + f.valor.takeLast(4) else f.valor.take(40))
        }
        is FilaDato -> fila({}) { if (f.valor.isNotEmpty()) Texto(f.valor, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true) }
        is FilaIr -> fila({ alIr(f.pagina) }) { ValorYFlecha("") }
        is FilaElemento -> FilaCineBase(icono, f.titulo, f.explicacion, linea, apagada) {
            // cada control se enfoca por separado (la fila no: los botones quedan dentro de ella)
            f.renombrar?.let { BotonChico("Nombre", "$clave:nombre") { alVentana(VentanaAjuste(f.clave, renombrar = true)) } }
            f.subir?.let { BotonChico("Subir", "$clave:subir", accion(it)) }
            f.bajar?.let { BotonChico("Bajar", "$clave:bajar", accion(it)) }
            Interruptor(f.encendido, Modifier.accion(clave, 13.dp, alElegir = accion { f.cambiar(!f.encendido) }))
        }
    }
}

@Composable
private fun BotonChico(t: String, clave: String, alElegir: () -> Unit) =
    BotonCine(t, clave, relleno = PaddingValues(vertical = 6.dp, horizontal = 10.dp), alElegir = alElegir)

/** La ventana de la fila [ventana] (se vuelve a leer de [grupos], así refleja lo que cambia mientras está abierta). */
@Composable
fun VentanaAjustesCine(ventana: VentanaAjuste, grupos: List<GrupoCineAjustes>, alCerrar: () -> Unit) {
    val f = grupos.asSequence().flatMap { it.filas }.firstOrNull { it.clave == ventana.clave } ?: return
    when {
        f is FilaElemento && ventana.renombrar -> VentanaTexto(f.titulo, "", f.titulo, false, "Nombre del catálogo", alCerrar) { f.renombrar?.invoke(it) }
        f is FilaTexto -> VentanaTexto(f.titulo, f.explicacion, f.valor, f.secreto, f.ejemplo, alCerrar, f.guardar)
        f is FilaOpciones -> VentanaLista(f.titulo, f.opciones, setOf(f.elegida), f.elegida, alCerrar) { f.elegir(it); alCerrar() }
        f is FilaVarias -> VentanaLista(f.titulo, f.opciones, f.marcadas, 0, alCerrar) { f.marcar(it, it !in f.marcadas) }
        f is FilaBoton -> DialogoCine(f.titulo, "v:no", alCerrar, ancho = 460.dp) {
            Texto(f.confirmar.orEmpty(), texto(13.sp, color = AioColores.TextoSecundario))
            BotonCine("Cancelar", "v:no", Modifier.fillMaxWidth(), alElegir = alCerrar)
            BotonCine(f.boton, "v:si", Modifier.fillMaxWidth(), fondo = LocalAioTema.current.acento, peso = FontWeight.Bold) { f.hacer(); alCerrar() }
        }
    }
}

@Composable
private fun VentanaLista(nombre: String, opciones: List<String>, marcadas: Set<Int>, inicial: Int, alCerrar: () -> Unit, alElegir: (Int) -> Unit) {
    DialogoCine(nombre, "v:${inicial.coerceAtLeast(0)}", alCerrar, ancho = 480.dp) {
        ColumnaCss(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(6.dp), separacion = 6.dp) {
            opciones.forEachIndexed { i, o ->
                BotonCine(if (i in marcadas) "✓  $o" else o, "v:$i", Modifier.fillMaxWidth()) { alElegir(i) }
            }
        }
        BotonCine("Cerrar", "v:cerrar", Modifier.fillMaxWidth(), alElegir = alCerrar)
    }
}

@Composable
private fun VentanaTexto(
    nombre: String,
    explicacion: String,
    valor: String,
    secreto: Boolean,
    ejemplo: String,
    alCerrar: () -> Unit,
    alGuardar: (String) -> Unit,
) {
    var escrito by remember { mutableStateOf(valor) }
    var mayusculas by remember { mutableStateOf(false) }
    val pedir = remember { FocusRequester() }
    val portapapeles = LocalClipboardManager.current
    fun guardar() { alGuardar(escrito.trim()); alCerrar() }
    DialogoCine(nombre, "v:pegar", alCerrar, ancho = 520.dp) {
        if (explicacion.isNotEmpty()) Texto(explicacion, texto(12.sp, color = AioColores.Apagado))
        val forma = RoundedCornerShape(12.dp)
        FilaCss(
            Modifier.fillMaxWidth().height(42.dp).clip(forma).background(Color(0xFF0F131A)).border(1.dp, AioColores.Circulo, forma)
                .accion("campoAjuste", 12.dp) { runCatching { pedir.requestFocus() } }.padding(horizontal = 15.dp),
        ) {
            val visto = if (secreto) "•".repeat(escrito.length) else escrito
            CampoTexto(
                escrito, visto.ifEmpty { ejemplo }, texto(13.sp, color = AioColores.TextoSecundario, familia = if (secreto) FontFamily.Monospace else com.aio.ui.AioLetras.Inter),
                { escrito = it }, Modifier.pesoCss(1f), pedir, tecladoEnPantalla = false,
            )
        }
        FilaCss(separacion = 8.dp) {
            BotonCine("Pegar del portapapeles", "v:pegar", icono = AioIconos.i069) { portapapeles.getText()?.text?.trim()?.let { escrito = it } }
            BotonCine("Borrar todo", "v:vaciar") { escrito = "" }
            BotonCine("Cancelar", "v:cancelar", alElegir = alCerrar)
        }
        // para el control: el teclado de AIO
        TecladoAio(
            alEscribir = { t ->
                when (t) {
                    "Espacio" -> escrito += " "
                    "Borrar" -> escrito = escrito.dropLast(1)
                    "Mayús" -> mayusculas = !mayusculas
                    else -> escrito += if (mayusculas) t.uppercase() else t
                }
            },
            alListo = ::guardar,
            listo = "Guardar",
            extras = listOf("Mayús", "https://", ".", "/", ":", "-", "_", "@"),
        )
    }
}

// ───────────────────────── La pantalla ─────────────────────────

/** Lo que Configuración › Cine pide fuera de sí misma. */
data class AccionesAjustesCine(
    val alElegirSeccion: (SeccionAjustes) -> Unit = {},
    val alElegirPagina: (PaginaCine) -> Unit = {},
    val alAbrirComplementos: () -> Unit = {},
    val sesentaFps: AccionesSesentaFps = AccionesSesentaFps(),
)

/**
 * Configuración con la sección Cine: el marco, la [pagina] (60 FPS con las preferencias de AIO; las demás con los
 * [grupos] que da el motor), las pistas de abajo, el «dónde estás» y la ventana de la fila abierta.
 */
@Composable
fun PantallaAjustesCine(
    pagina: PaginaCine,
    grupos: List<GrupoCineAjustes>,
    preferencias: PreferenciasJuegos,
    atajo: String,
    capturando: Boolean,
    acciones: AccionesAjustesCine = AccionesAjustesCine(),
) {
    var ventana by remember(pagina) { mutableStateOf<VentanaAjuste?>(null) }
    val mapa = com.aio.entrada.LocalMapaEnfoque.current
    CajaCss(Modifier.fillMaxSize()) {
        MarcoConfiguracion(
            SeccionAjustes.Cine, pagina.ordinal,
            alElegirSeccion = acciones.alElegirSeccion,
            alElegirEntrada = { acciones.alElegirPagina(PaginaCine.entries[it]) },
        ) {
            if (pagina == PaginaCine.SesentaFps) Pagina60Fps(preferencias, atajo, capturando, acciones.sesentaFps)
            else PaginaAjustesCine(
                pagina, grupos,
                alIr = { if (it == null) acciones.alAbrirComplementos() else acciones.alElegirPagina(it) },
                alVentana = { ventana = it },
            )
            // que lo último no quede bajo las pistas
            Box(Modifier.height(40.dp))
        }
        val donde = when {
            pagina != PaginaCine.SesentaFps -> listOf("Configuración", "Cine", pagina.nombre)
            mapa?.enfocado == "ls:probar" -> listOf("Configuración", "Cine", "60 FPS", "Probar")
            else -> listOf("Configuración", "Cine", "60 FPS")
        }
        CapasCine(listOf(Pista("A", "Elegir"), Pista("LT", "/ RT General · Juegos · Música · Cine"), Pista("B", "Atrás")), donde)
        ventana?.let { VentanaAjustesCine(it, grupos) { ventana = null } }
    }
}
