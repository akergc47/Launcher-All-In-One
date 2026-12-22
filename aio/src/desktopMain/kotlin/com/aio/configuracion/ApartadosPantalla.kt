package com.aio.configuracion

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import com.aio.asistente.ColoresPrincipales
import com.aio.avisos.AjustesAvisos
import com.aio.avisos.CategoriaAviso
import com.aio.avisos.DuracionesAviso
import com.aio.cine.FilaBarra
import com.aio.juegos.PreferenciasJuegos
import com.aio.juegos.Transiciones
import com.aio.app.FormatoHora
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.texto
import com.aio.ui.titulo
import com.aio.video.VideosInicio
import com.aio.video.VistaVideo

/* Pantalla y sonido: color, fondo y hora; sonidos y movimiento; notificaciones y video de inicio (el efecto de vidrio, en AparienciaEfectos.kt). */

/** Lo que cambia «Color, fondo y hora». */
class AccionesAspecto(
    val alElegirColor: (Color) -> Unit = {},
    /** «Otro color…»: el selector de colores de Windows. */
    val alElegirColorPropio: () -> Unit = {},
    val alElegirFondo: (negroPuro: Boolean) -> Unit = {},
    val alCambiarTextoGrande: (Boolean) -> Unit = {},
    val alCambiarFormatoHora: (FormatoHora) -> Unit = {},
)

/** El color principal (los ocho del primer inicio y uno propio), el fondo, el texto grande y cómo se escribe la hora. */
fun apartadoAspecto(acento: Color, negroPuro: Boolean, textoGrande: Boolean, formato: FormatoHora, horaAhora: String, a: AccionesAspecto = AccionesAspecto()): ContenidoPagina {
    val propio = ColoresPrincipales.none { it.first == acento }
    // el propio solo entra en la vuelta de ← → cuando está puesto: si no, pasar por ahí abriría el selector de Windows
    val colores = ColoresPrincipales.map { it.second } + if (propio) listOf("Personalizado") else emptyList()
    return ContenidoPagina(
        listOf(
            grupo(
                "Color, fondo y hora",
                com.aio.cine.FilaOpciones(
                    "color", "Color principal", "Se usa en los botones principales, las barras y lo elegido, en toda AIO.",
                    colores, if (propio) colores.lastIndex else ColoresPrincipales.indexOfFirst { it.first == acento },
                ) { i -> ColoresPrincipales.getOrNull(i)?.let { a.alElegirColor(it.first) } },
                boton("color:propio", "Otro color", "Abre el selector de colores de Windows para usar el que quieras.", "Elegir…", hacer = a.alElegirColorPropio),
                uno("fondo", "Fondo", "El fondo de toda AIO.", listOf(false, true), negroPuro, { if (it) "Negro puro" else "Oscuro" }, detalle = { if (it) "Ideal para pantallas OLED" else "Gris muy oscuro" }, elegir = a.alElegirFondo),
                si("textoGrande", "Texto grande", "Las letras de toda AIO, un 15 % más grandes.", textoGrande, cambiar = a.alCambiarTextoGrande),
                uno("formatoHora", "Formato de hora", "La hora del menú lateral. Ahora se ve «$horaAhora».", FormatoHora.entries, formato, { it.titulo }, elegir = a.alCambiarFormatoHora),
            ),
        ),
        vistas = mapOf(
            "color" to { i -> VistaColor(i?.let { ColoresPrincipales.getOrNull(it)?.first } ?: LocalAioTema.current.acento) },
            "fondo" to { i -> VistaFondo((i ?: if (negroPuro) 1 else 0) == 1) },
            "textoGrande" to { _ -> Texto("Así se leen los textos", texto(26.ns, FontWeight.SemiBold), sinCorte = true) },
            "formatoHora" to { _ -> Texto(horaAhora, titulo(54.ns), sinCorte = true) },
        ),
    )
}

@Composable
private fun VistaColor(c: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(18.n), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(84.n).clip(CircleShape).background(c))
        Box(Modifier.clip(RoundedCornerShape(14.n)).background(c).padding(horizontal = 24.n, vertical = 14.n)) { Texto("Jugar", texto(20.ns, FontWeight.Bold, Color.White), sinCorte = true) }
        InterruptorVista(c)
    }
}

@Composable
private fun InterruptorVista(c: Color) = Box(Modifier.size(64.n, 36.n).clip(CircleShape).background(c).padding(4.n), contentAlignment = Alignment.CenterEnd) {
    Box(Modifier.size(28.n).clip(CircleShape).background(Color.White))
}

@Composable
private fun VistaFondo(negro: Boolean) {
    Box(Modifier.fillMaxSize().padding(16.n).clip(RoundedCornerShape(12.n)).background(if (negro) Color.Black else AioColores.FondoOscuro), contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.n)) { repeat(4) { Box(Modifier.size(64.n, 90.n).clip(RoundedCornerShape(8.n)).background(Color(0xFF232A3C))) } }
    }
}

/** El volumen de los sonidos al navegar (de toda AIO), tus propios sonidos y las transiciones. */
fun apartadoSonidos(p: PreferenciasJuegos, carpetaSonidos: String, alAbrirSonidos: () -> Unit = {}) = ContenidoPagina(
    listOf(
        grupo(
            "Sonidos y movimiento",
            FilaBarra("sonidosVolumen", "Volumen de sonidos", "Es el volumen de los clics al navegar por AIO. No cambia la música ni las películas.", p.sonidosVolumen, paso = 5) { p.sonidosVolumen = it },
            boton("misSonidos", "Mis sonidos", "Con archivos llamados mover, elegir y atras (.wav u .ogg) en $carpetaSonidos cambian los sonidos de AIO.", "Abrir carpeta", hacer = alAbrirSonidos),
            uno("transiciones", "Transiciones entre páginas", "Cómo pasa AIO de una pantalla a otra.", Transiciones.entries, p.transiciones, { it.titulo }) { p.transiciones = it },
            si("reducir", "Reducir animaciones sin cargador", "Ahorra batería y procesador cuando la PC no está cargando.", p.reducirSinCargador) { p.reducirSinCargador = it },
        ),
    ),
    vistas = mapOf("sonidosVolumen" to { _ -> VistaVolumen(p.sonidosVolumen) }),
)

/** La bocina y las cinco rayitas de la propuesta. */
@Composable
internal fun VistaVolumen(v: Int) {
    val acento = ColoresAjustes.acento
    Row(horizontalArrangement = Arrangement.spacedBy(22.n), verticalAlignment = Alignment.CenterVertically) {
        AioIcono(AioIconos.Volumen, acento, 64.n)
        Row(Modifier.height(60.n), horizontalArrangement = Arrangement.spacedBy(6.n), verticalAlignment = Alignment.Bottom) {
            listOf(20, 32, 44, 54, 60).forEachIndexed { i, h ->
                Box(Modifier.size(10.n, h.n).clip(RoundedCornerShape(3.n)).background(if (v > i * 20) acento else ColoresAjustes.Riel))
            }
        }
    }
}

/** Si los avisos salen abajo, cuánto duran y de qué se avisa. */
fun apartadoNotificaciones(a: AjustesAvisos, alCambiar: () -> Unit = {}) = ContenidoPagina(
    listOf(
        grupo(
            "Avisos",
            si("emergentes", "Avisos en pantalla", "Salen abajo a la izquierda mientras usas AIO. Apagado, solo se guardan en Notificaciones.", a.emergentes) { a.emergentes = it; alCambiar() },
            uno("duracion", "Cuánto duran los avisos", "Después se quedan en Notificaciones.", DuracionesAviso, a.duracion, { "$it s" }) { a.duracion = it; alCambiar() },
            nota = "Los avisos de esta sesión quedan en Notificaciones del menú lateral; ahí se vacían con X.",
        ),
        com.aio.cine.GrupoCineAjustes(
            "De qué te avisa AIO",
            CategoriaAviso.entries.map { c ->
                si("cat:${c.name}", "Avisos de ${c.titulo.replaceFirstChar(Char::lowercase)}", c.explicacion, c !in a.apagadas) { si ->
                    a.apagadas = if (si) a.apagadas - c else a.apagadas + c
                    alCambiar()
                }
            },
        ),
    ),
)

/** Lo que muestra Video de inicio. */
class DatosVideoInicio(
    val activo: Boolean,
    val aleatorio: Boolean,
    val volumen: Int,
    val mensaje: Boolean,
    val carpeta: String,
    val videos: List<VistaVideo>,
    /** El nombre del archivo elegido. */
    val elegido: String?,
    val hayLibmpv: Boolean = true,
)

class AccionesVideoInicio(
    val alCambiarActivo: (Boolean) -> Unit = {},
    val alCambiarAleatorio: (Boolean) -> Unit = {},
    val alCambiarVolumen: (Int) -> Unit = {},
    val alCambiarMensaje: (Boolean) -> Unit = {},
    val alSubir: () -> Unit = {},
    val alProbar: () -> Unit = {},
    val alElegir: (VistaVideo) -> Unit = {},
)

/** El video al abrir AIO: si sale, cuál, su volumen y el mensaje; la vista previa es la miniatura del elegido. */
fun apartadoVideoInicio(d: DatosVideoInicio, a: AccionesVideoInicio = AccionesVideoInicio()): ContenidoPagina {
    val elegido = d.videos.indexOfFirst { it.archivo.name == d.elegido }
    return ContenidoPagina(
        listOf(
            grupo(
                "Video de inicio",
                si(
                    "videoActivo", "Mostrar un video de inicio",
                    when {
                        !d.activo -> "Un video corto al abrir AIO. Viene apagado de fábrica."
                        d.videos.isEmpty() -> "Agrega un video abajo: sin videos no se reproduce nada."
                        else -> "Se reproduce al abrir AIO."
                    } + " Para saltarlo, mantén A o Enter 1 segundo.",
                    d.activo, cambiar = a.alCambiarActivo,
                ),
                if (d.videos.isNotEmpty()) com.aio.cine.FilaOpciones(
                    "videoElegido", "Video elegido", "Tus videos están en ${d.carpeta}.", d.videos.map { it.archivo.nameWithoutExtension }, elegido,
                    detalles = d.videos.map { if (it.duracionMs > 0) VideosInicio.duracionTexto(it.duracionMs) else "" },
                ) { a.alElegir(d.videos[it]) } else null,
                boton("videoSubir", "Subir mi video", "Se copia a ${d.carpeta}. Acepta .webm y .mp4.", "Elegir…", hacer = a.alSubir),
                if (d.videos.isNotEmpty() && d.hayLibmpv) boton("videoProbar", "Probar el video", "Lo reproduce ahora, como al abrir AIO.", "Probar", hacer = a.alProbar) else null,
                si("videoAleatorio", "Un video distinto cada vez", "Elige al azar entre tus videos.", d.aleatorio, cambiar = a.alCambiarAleatorio),
                FilaBarra("videoVolumen", "Volumen del video de inicio", "Solo el del video al abrir AIO.", d.volumen, paso = 5, cambiar = a.alCambiarVolumen),
                si("videoMensaje", "Mensaje de bienvenida", "Aparece arriba a la derecha a mitad del video.", d.mensaje, cambiar = a.alCambiarMensaje),
            ),
        ),
        vistas = buildMap {
            if (d.videos.isNotEmpty()) for (k in listOf("videoElegido", "videoActivo", "videoProbar")) put(k) { i -> VistaDeVideo(d.videos.getOrNull(i ?: elegido)) }
            put("videoVolumen") { _ -> VistaVolumen(d.volumen) }
        },
    )
}

@Composable
private fun VistaDeVideo(v: VistaVideo?) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val m = v?.miniatura
        if (m != null) Image(m, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else AioIcono(AioIconos.Video, ColoresAjustes.acento, 64.n)
        if (v != null && v.duracionMs > 0) Box(Modifier.align(Alignment.BottomStart).padding(14.n).clip(RoundedCornerShape(8.n)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 10.n, vertical = 4.n)) {
            Texto(VideosInicio.duracionTexto(v.duracionMs), texto(15.ns), sinCorte = true)
        }
    }
}
