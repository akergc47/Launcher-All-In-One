package com.aio.cine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.Boton
import com.aio.entrada.ManejarEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.entrada.accion
import com.aio.shell.Pista
import com.aio.ui.AioColores
import com.aio.ui.AlinearCss
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.absolutoCss
import com.aio.ui.alinearCss
import com.aio.ui.degradadoLinealCss
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import com.aio.ui.titulo

/** Una fuente en el mapa de enfoque. */
internal data class EnFuente(val id: Int)

/** Colores de los grupos de fuentes, en orden (como en la ilustración: verde, azul, naranja, morado, rojo). */
private val ColoresGrupos = listOf(AioColores.Verde, Color(0xFF2F7BFF), AioColores.Naranja, Color(0xFF7C5CFF), AioColores.Rojo, Color(0xFF2EC4C4))

/**
 * Fuentes de una película o episodio (CineFuentes.dc.html): a la izquierda el título, cómo se elige la fuente y en qué
 * se busca; a la derecha los complementos (LT/RT filtran) y cada stream. A reproduce, X copia el enlace, Y abre el
 * reproductor externo, Vista vuelve a pedir los streams.
 */
@Composable
internal fun FuentesCine(v: VistaFuentesCine, a: AccionesFuentesCine, mapa: MapaEnfoque) {
    val acento = LocalAioTema.current.acento
    val enfocada = (mapa.enfocado as? EnFuente)?.let { e -> v.fuentes.firstOrNull { it.id == e.id } }
    val total = v.filtro?.let { f -> v.grupos.firstOrNull { it.id == f }?.cantidad } ?: v.grupos.sumOf { it.cantidad }.takeIf { it > 0 } ?: v.fuentes.size
    val colorDeGrupo = { g: String? -> ColoresGrupos[(v.grupos.indexOfFirst { it.id == g }.coerceAtLeast(0)) % ColoresGrupos.size] }
    ManejarEntrada { e ->
        if (e.tipo != TipoEvento.Pulsar) return@ManejarEntrada false
        when (e.boton) {
            Boton.LT, Boton.RT -> {
                val ids = listOf<String?>(null) + v.grupos.map { it.id }
                val i = ids.indexOf(v.filtro).coerceAtLeast(0)
                a.alFiltrar(ids[(i + (if (e.boton == Boton.LT) -1 else 1) + ids.size) % ids.size])
                true
            }
            Boton.X -> { enfocada?.let(a.alCopiarEnlace); enfocada != null }
            Boton.Y -> if (v.externoDisponible) { enfocada?.let(a.alAbrirExterno); enfocada != null } else false
            Boton.Vista -> { a.alRecargar(); true }
            else -> false
        }
    }
    CajaCss(Modifier.fillMaxSize()) {
        FilaCss(Modifier.fillMaxSize().padding(start = 32.dp, end = 32.dp, top = 8.dp), separacion = 24.dp, alinear = AlinearCss.Inicio) {
            ColumnaCss(Modifier.width(300.dp), separacion = 12.dp) {
                CajaCss(
                    Modifier.size(300.dp, 170.dp).clip(RoundedCornerShape(14.dp))
                        .drawBehind { if (v.fondo == null) drawRect(degradadoLinealCss(120f, 0f to Color(0xFF2E3A4A), 1f to Color(0xFF4A3A2E))) },
                ) { v.fondo?.let { com.aio.ui.ImagenPortada(it, Modifier.fillMaxSize()) } }
                Texto(if (v.episodio != null) "Cine › ${v.titulo}" else "Cine", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                Texto(v.episodio ?: v.titulo, titulo(22.sp, FontWeight.Normal), lineas = 2)
                listOfNotNull(v.duracion, v.reanudar).joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
                    Texto(it, texto(12.sp, color = AioColores.Apagado))
                }
                if (v.reproduccionAutomatica != null || v.reutilizarEnlace != null) ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(12.dp), separacion = 8.dp) {
                    v.reproduccionAutomatica?.let { RenglonAjuste("Reproducir la mejor fuente", it, acento) }
                    v.reutilizarEnlace?.let { RenglonAjuste("Reutilizar el último enlace", it, acento) }
                    Texto("Se cambia en Configuración › Cine › Selección de fuentes.", texto(12.sp, color = AioColores.Apagado))
                }
                if (v.buscandoEn != null || v.pendientes > 0) ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(12.dp), separacion = 6.dp) {
                    Texto("Scrapers activos", texto(12.sp, FontWeight.Bold), sinCorte = true)
                    v.buscandoEn?.let { Texto(it, texto(12.sp, color = AioColores.Apagado)) }
                    if (v.pendientes > 0) Texto("Comprobando más addons… ${v.pendientes} restante${if (v.pendientes == 1) "" else "s"}", texto(12.sp, color = AioColores.Verde))
                }
            }
            ColumnaCss(Modifier.pesoCss(1f).fillMaxSize(), separacion = 10.dp) {
                FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp, justificar = Justificar.Entre, envolver = true) {
                    FilaCss(separacion = 6.dp, envolver = true) {
                        ChipCine(AnnotatedString("Todas · ${v.grupos.sumOf { it.cantidad }}"), v.filtro == null, "grupo:todas") { a.alFiltrar(null) }
                        v.grupos.forEach { g ->
                            ChipCine(AnnotatedString("${g.nombre} · ${if (g.cargando) "…" else g.cantidad}"), v.filtro == g.id, "grupo:${g.id}") { a.alFiltrar(g.id) }
                        }
                    }
                    val n = enfocada?.let { v.fuentes.indexOf(it) + 1 }
                    if (n != null) Texto(posicionDe(n, total).let { p -> androidx.compose.ui.text.buildAnnotatedString { append("Fuente "); append(p) } }, texto(12.sp, FontWeight.Bold), sinCorte = true)
                    else if (v.fuentes.isNotEmpty()) Texto("$total fuentes", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                }
                ColumnaCss(Modifier.fillMaxWidth().pesoCss(1f).verticalScroll(rememberScrollState()).padding(vertical = 6.dp, horizontal = 4.dp), separacion = 10.dp) {
                    v.fuentes.forEach { s -> FilaFuente(s, mapa.enfocado == EnFuente(s.id), colorDeGrupo(s.grupo)) { a.alElegir(s) } }
                    if (v.fuentes.isEmpty()) MensajeCine(
                        if (v.carga == EstadoCarga.Cargando) "Buscando fuentes en tus complementos…" else v.mensaje ?: "No se encontraron fuentes.",
                    )
                    Box(Modifier.height(60.dp))
                }
            }
        }
        CapasCine(
            listOfNotNull(
                Pista("A", "Reproducir"), Pista("X", "Copiar enlace del stream"), Pista("Y", "Abrir en reproductor externo").takeIf { v.externoDisponible },
                Pista("LT", "/ RT Filtrar por complemento"), Pista("View", "Actualizar streams"), Pista("B", "Atrás"),
            ),
            listOfNotNull("Cine", v.titulo, "Fuentes", enfocada?.let { "${v.fuentes.indexOf(it) + 1} de $total" }),
        )
        if (v.preparando) {
            CajaCss(Modifier.absolutoCss(izquierda = 0.dp, derecha = 0.dp, arriba = 0.dp, abajo = 0.dp).background(AioColores.Fondo.copy(alpha = 0.92f)), alineacion = Alignment.Center) {
                ColumnaCss(alinear = AlinearCss.Centro, separacion = 10.dp) {
                    Texto(v.episodio?.let { "${v.titulo} · $it" } ?: v.titulo, titulo(26.sp, FontWeight.Normal))
                    Texto(v.mensajePreparando ?: "Preparando la reproducción…", texto(14.sp, color = AioColores.TextoSecundario))
                }
            }
        }
    }
}

/** Un ajuste que solo se muestra (se cambia en Configuración › Cine): el nombre y su interruptor. */
@Composable
private fun RenglonAjuste(t: String, activo: Boolean, acento: Color) {
    FilaCss(Modifier.fillMaxWidth(), justificar = Justificar.Entre) {
        Texto(t, texto(12.sp), sinCorte = true)
        Interruptor(activo, acento)
    }
}

/** Un stream: la barra del color de su grupo, de dónde es, el archivo, sus etiquetas y, a la derecha, tamaño y semillas. */
@Composable
private fun FilaFuente(s: FuenteCine, enfocada: Boolean, color: Color, alElegir: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    FilaCss(
        Modifier.fillMaxWidth().accion(EnFuente(s.id), 14.dp, anillo = false, alElegir = alElegir).filaEnfocada(enfocada, 14.dp)
            .clip(forma).background(if (enfocada) AioColores.Boton else AioColores.Tarjeta).border(1.dp, AioColores.BordeTarjeta, forma)
            .padding(vertical = 13.dp, horizontal = 17.dp),
        separacion = 14.dp,
    ) {
        Box(Modifier.alinearCss(AlinearCss.Estirar).width(4.dp).clip(RoundedCornerShape(2.dp)).background(color))
        ColumnaCss(Modifier.pesoCss(1f), separacion = 5.dp) {
            Texto(s.origen, texto(12.sp, FontWeight.Bold, color), sinCorte = true)
            Texto(s.archivo ?: s.nombre, texto(14.sp, FontWeight.SemiBold), lineas = 1)
            if (s.etiquetas.isNotEmpty() || s.destacadas.isNotEmpty()) FilaCss(separacion = 6.dp, envolver = true) {
                s.etiquetas.forEach { EtiquetaCine(it) }
                s.destacadas.forEach { EtiquetaCine(it, Color(63, 207, 142).copy(alpha = 0.18f), AioColores.Verde) }
            }
        }
        ColumnaCss(alinear = AlinearCss.Fin, separacion = 4.dp) {
            if (s.tamano == null && s.semillas == null) Texto("—", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
            s.tamano?.let { Texto(it, texto(12.sp, color = AioColores.Apagado), sinCorte = true) }
            s.semillas?.let { Texto(it, texto(12.sp, color = AioColores.Apagado), sinCorte = true) }
        }
    }
}
