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
import com.aio.cine.FilaBarra
import com.aio.inicio.TemaInicio
import com.aio.juegos.PreferenciasJuegos
import com.aio.juegos.Transiciones
import com.aio.app.AjustesGenerales
import com.aio.app.FormatoHora
import com.aio.app.TamanoInterfaz
import com.aio.salvapantallas.CategoriaSalva
import com.aio.salvapantallas.categoriasSalva
import com.aio.salvapantallas.ponerCategoriaSalva
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.texto
import com.aio.ui.titulo
import com.aio.video.VideosInicio
import com.aio.video.VistaVideo

/* Pantalla y sonido: color, fondo y hora; sonidos y animaciones, y video de inicio. */

/** Lo que cambia «Inicio, color y hora». */
class AccionesAspecto(
    val alElegirColor: (Color) -> Unit = {},
    /** «Otro color…»: el selector de colores de Windows. */
    val alElegirColorPropio: () -> Unit = {},
    val alElegirFondo: (negroPuro: Boolean) -> Unit = {},
    val alCambiarTextoGrande: (Boolean) -> Unit = {},
    val alCambiarTamano: (TamanoInterfaz) -> Unit = {},
    val alCambiarFormatoHora: (FormatoHora) -> Unit = {},
    val alElegirTema: (TemaInicio) -> Unit = {},
)

/** El tema del Inicio, el color principal (los ocho del primer inicio y uno propio), el fondo, el tamaño de la interfaz, el texto grande y cómo se escribe la hora. */
fun apartadoAspecto(acento: Color, negroPuro: Boolean, textoGrande: Boolean, formato: FormatoHora, horaAhora: String, a: AccionesAspecto = AccionesAspecto(), tema: TemaInicio = TemaInicio.Orbita, tamano: TamanoInterfaz = TamanoInterfaz.Automatico): ContenidoPagina {
    val propio = ColoresPrincipales.none { it.first == acento }
    // el propio solo entra en la vuelta de ← → cuando está puesto: si no, pasar por ahí abriría el selector de Windows
    val colores = ColoresPrincipales.map { it.second } + if (propio) listOf("Personalizado") else emptyList()
    return ContenidoPagina(
        listOf(
            grupo(
                "Inicio",
                uno("temaInicio", "Tema de inicio", "Cómo se ve el Inicio: Órbita es el carrusel 3D; Brasa, el arte del juego a pantalla completa con la fila «Volver a jugar»; Galería, las portadas en fila arriba con el arte y el logo del juego de fondo. Cambia al momento.", TemaInicio.entries, tema, { it.titulo }, detalle = { it.detalle }, elegir = a.alElegirTema),
            ),
            grupo(
                "Color, fondo y hora",
                com.aio.cine.FilaOpciones(
                    "color", "Color principal", "Se usa en los botones principales, las barras y lo elegido, en toda AIO.",
                    colores, if (propio) colores.lastIndex else ColoresPrincipales.indexOfFirst { it.first == acento },
                ) { i -> ColoresPrincipales.getOrNull(i)?.let { a.alElegirColor(it.first) } },
                boton("color:propio", "Otro color", "Abre el selector de colores de Windows para usar el que quieras.", "Elegir…", hacer = a.alElegirColorPropio),
                uno("fondo", "Fondo", "El fondo de toda AIO.", listOf(false, true), negroPuro, { if (it) "Negro puro" else "Oscuro" }, detalle = { if (it) "Ideal para pantallas OLED" else "Gris muy oscuro" }, elegir = a.alElegirFondo),
                uno("tamanoInterfaz", "Tamaño de la interfaz", "Botones, portadas y letras de toda AIO. Automático los hace más chicos en un monitor con Windows al 100 o 125 %. Cambia al momento.", TamanoInterfaz.entries, tamano, { it.titulo }, detalle = { it.detalle }, elegir = a.alCambiarTamano),
                si("textoGrande", "Texto grande", "Las letras de toda AIO, un 15 % más grandes.", textoGrande, cambiar = a.alCambiarTextoGrande),
                uno("formatoHora", "Formato de hora", "La hora del menú lateral. Ahora se ve «$horaAhora».", FormatoHora.entries, formato, { it.titulo }, elegir = a.alCambiarFormatoHora),
            ),
        ),
        vistas = mapOf(
            "color" to { i -> VistaColor(i?.let { ColoresPrincipales.getOrNull(it)?.first } ?: LocalAioTema.current.acento) },
            "fondo" to { i -> VistaFondo((i ?: if (negroPuro) 1 else 0) == 1) },
            "temaInicio" to { i -> VistaTemaInicio(TemaInicio.entries[i ?: tema.ordinal]) },
            "textoGrande" to { _ -> Texto("Así se leen los textos", texto(26.ns, FontWeight.SemiBold), sinCorte = true) },
            "formatoHora" to { _ -> Texto(horaAhora, titulo(54.ns), sinCorte = true) },
        ),
    )
}

/** Un dibujo chico de cada tema: solo recuadros, sin leer ninguna imagen. */
@Composable
private fun VistaTemaInicio(t: TemaInicio) {
    val acento = LocalAioTema.current.acento
    val gris = Color(0xFF39425C)
    Canvas(Modifier.fillMaxSize().padding(16.n).clip(RoundedCornerShape(12.n)).background(Color(0xFF10131B))) {
        fun caja(x: Float, y: Float, w: Float, h: Float, c: Color, r: Float = 0.02f) =
            drawRoundRect(c, androidx.compose.ui.geometry.Offset(x * size.width, y * size.height), androidx.compose.ui.geometry.Size(w * size.width, h * size.height), androidx.compose.ui.geometry.CornerRadius(r * size.width))
        if (t == TemaInicio.Orbita) {
            for (n in 3 downTo 1) for (lado in listOf(-1, 1)) { val e = 1f - n * 0.18f; val h = 0.5f * e; val w = 0.16f * e; caja(0.5f + lado * n * 0.115f - w / 2, 0.4f - h / 2, w, h, gris.copy(alpha = 0.95f - n * 0.2f)) }
            caja(0.41f, 0.12f, 0.18f, 0.56f, acento)
            caja(0.4f, 0.76f, 0.2f, 0.05f, Color.White.copy(alpha = 0.85f), 0.01f)
            caja(0.44f, 0.86f, 0.12f, 0.07f, acento, 0.01f)
        } else if (t == TemaInicio.Galeria) {
            drawRect(androidx.compose.ui.graphics.Brush.radialGradient(0f to Color(0xFF8A3B22), 1f to Color(0xFF120E12), center = androidx.compose.ui.geometry.Offset(size.width * 0.62f, size.height * 0.5f), radius = size.width * 0.6f))
            caja(-0.04f, 0.12f, 0.1f, 0.15f, gris.copy(alpha = 0.6f), 0.012f); caja(0.075f, 0.12f, 0.1f, 0.15f, gris, 0.012f)
            caja(0.182f, 0.105f, 0.176f, 0.28f, Color.White, 0.02f); caja(0.19f, 0.12f, 0.16f, 0.25f, Color(0xFFB8602F), 0.016f)
            for (n in 0..5) caja(0.375f + n * 0.112f, 0.12f, 0.1f, 0.15f, gris.copy(alpha = 1f - n * 0.13f), 0.012f)
            caja(0.375f, 0.31f, 0.22f, 0.04f, Color.White.copy(alpha = 0.85f), 0.008f)
            caja(0.19f, 0.56f, 0.26f, 0.13f, Color.White.copy(alpha = 0.9f), 0.01f)
            caja(0.19f, 0.76f, 0.2f, 0.08f, Color.White.copy(alpha = 0.45f), 0.04f); caja(0.405f, 0.76f, 0.045f, 0.08f, Color.White.copy(alpha = 0.3f), 0.04f)
        } else {
            val brasa = Color(0xFFF2A477)
            drawRect(androidx.compose.ui.graphics.Brush.radialGradient(0f to Color(0xFFB8602F), 1f to Color(0xFF17111A), center = androidx.compose.ui.geometry.Offset(size.width * 0.7f, size.height * 0.35f), radius = size.width * 0.6f))
            caja(0.06f, 0.18f, 0.3f, 0.09f, Color.White.copy(alpha = 0.9f), 0.01f)
            caja(0.06f, 0.36f, 0.1f, 0.08f, Color.White, 0.01f); caja(0.175f, 0.36f, 0.08f, 0.08f, Color.White.copy(alpha = 0.3f), 0.01f)
            caja(0.05f, 0.555f, 0.32f, 0.35f, brasa); caja(0.06f, 0.573f, 0.3f, 0.314f, Color(0xFF5A2E22), 0.015f)
            for (n in 0..4) caja(0.385f + n * 0.125f, 0.665f, 0.11f, 0.222f, gris.copy(alpha = 1f - n * 0.18f), 0.012f)
        }
    }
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
            "Sonidos y animaciones",
            FilaBarra("sonidosVolumen", "Volumen de sonidos", "Es el volumen de los clics al navegar por AIO. No cambia la música ni las películas.", p.sonidosVolumen, paso = 5) { p.sonidosVolumen = it },
            boton("misSonidos", "Mis sonidos", "Con archivos llamados mover, elegir, atras y descarga (.wav u .ogg; «descarga» suena al terminar de bajar un juego) en $carpetaSonidos cambian los sonidos de AIO.", "Abrir carpeta", hacer = alAbrirSonidos),
            uno("transiciones", "Animaciones", "La entrada de la página de un juego, sus paneles y las chispas de Favorito.", Transiciones.entries, p.transiciones, { it.titulo }) { p.transiciones = it },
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
                // apagado, lo demás no hace falta
                if (d.activo && d.videos.isNotEmpty()) com.aio.cine.FilaOpciones(
                    "videoElegido", "Video elegido", "Tus videos están en ${d.carpeta}.", d.videos.map { it.archivo.nameWithoutExtension }, elegido,
                    detalles = d.videos.map { if (it.duracionMs > 0) VideosInicio.duracionTexto(it.duracionMs) else "" },
                ) { a.alElegir(d.videos[it]) } else null,
                if (d.activo) boton("videoSubir", "Subir mi video", "Se copia a ${d.carpeta}. Acepta .webm y .mp4.", "Elegir…", hacer = a.alSubir) else null,
                if (d.activo && d.videos.isNotEmpty() && d.hayLibmpv) boton("videoProbar", "Probar el video", "Lo reproduce ahora, como al abrir AIO.", "Probar", hacer = a.alProbar) else null,
                if (d.activo && d.videos.size > 1) si("videoAleatorio", "Un video distinto cada vez", "Elige al azar entre tus videos.", d.aleatorio, cambiar = a.alCambiarAleatorio) else null,
                FilaBarra("videoVolumen", "Volumen del video de inicio", "Solo el del video al abrir AIO.", d.volumen, paso = 5, cambiar = a.alCambiarVolumen).takeIf { d.activo },
                si("videoMensaje", "Mensaje de bienvenida", "Aparece arriba a la derecha a mitad del video.", d.mensaje, cambiar = a.alCambiarMensaje).takeIf { d.activo },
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

/** Salvapantallas: si sale, cuándo, cuánto se ve cada cosa, qué se muestra, de dónde sale y probarlo ahora. [avisar]: un aviso corto. */
internal fun apartadoSalvapantallas(g: AjustesGenerales, guardar: () -> Unit, alProbar: () -> Unit, avisar: (String) -> Unit = {}): ContenidoPagina {
    val puestas = g.categoriasSalva
    fun con(c: CategoriaSalva) = c in puestas
    return ContenidoPagina(
        listOf(
            grupo(
                "Salvapantallas",
                si(
                    "salvaActivo", "Mostrar el salvapantallas",
                    "Sale cuando dejas de usar AIO. Cualquier botón, tecla, toque o movimiento del mouse lo cierra y regresas a donde estabas. No sale con música, una película, un juego o una ventana abierta.",
                    g.salvaActivo,
                ) { g.salvaActivo = it; guardar() },
                if (!g.salvaActivo) null else uno(
                    "salvaMinutos", "Tiempo de espera", "Cuánto tiempo sin usar AIO.", AjustesGenerales.MinutosSalva, g.salvaMinutos,
                    { if (it == 1) "1 minuto" else "$it minutos" },
                ) { g.salvaMinutos = it; guardar() },
                if (!g.salvaActivo) null else uno(
                    "salvaSegundos", "Tiempo de cada uno", "Cuánto se ve cada película, serie, juego o canción antes de pasar al siguiente.", AjustesGenerales.SegundosSalva, g.salvaSegundos, { "$it segundos" },
                ) { g.salvaSegundos = it; guardar() },
                if (!g.salvaActivo) null else com.aio.cine.FilaVarias(
                    "salvaQue", "Qué se muestra", "Todo va mezclado. Deja una sola y solo sale esa; si las quitas todas, vuelven a salir todas.",
                    CategoriaSalva.entries.map { it.titulo }, puestas.map { it.ordinal }.toSet(),
                    if (puestas.size == CategoriaSalva.entries.size) "Todo" else if (puestas.size == 1) "Solo ${puestas.first().titulo.lowercase()}" else puestas.joinToString(", ") { it.titulo },
                ) { i, on ->
                    if (g.ponerCategoriaSalva(CategoriaSalva.entries[i], on)) avisar("Tiene que quedar algo que mostrar: otra vez sale todo.")
                    guardar()
                },
                boton("salvaProbar", "Probar el salvapantallas", "Lo muestra ahora con lo que elegiste, en un orden distinto cada vez.", "Probar ahora", hacer = alProbar),
                nota = "Una categoría sin nada tuyo se salta. Sin nada que mostrar, sale el fondo de AIO con la hora. Con las animaciones reducidas (también sin cargador, si así lo elegiste) las imágenes se quedan quietas.",
            ),
            grupo(
                "Además de lo tuyo",
                si("salvaInteresJuegos", "Juegos que podrían interesarte", "Agrega algunos de los que ya se cargaron en Juegos › Descubrir y no tienes. Sin esto, solo salen los de tu biblioteca.", g.salvaInteresJuegos) { g.salvaInteresJuegos = it; guardar() }.takeIf { con(CategoriaSalva.Videojuegos) },
                si("salvaInteresCine", "Películas y series que podrían interesarte", "Agrega algunas de los catálogos de tus complementos. Sin esto, solo salen las que estás viendo o sigues.", g.salvaInteresCine) { g.salvaInteresCine = it; guardar() }
                    .takeIf { con(CategoriaSalva.Peliculas) || con(CategoriaSalva.Series) },
                si("salvaInteresMusica", "Canciones parecidas a las que te gustan", "Se buscan en YouTube Music a partir de tus Me gusta. Sin esto, solo salen esas y las que has escuchado.", g.salvaInteresMusica) { g.salvaInteresMusica = it; guardar() }.takeIf { con(CategoriaSalva.Musica) },
            ).takeIf { g.salvaActivo },
        ).filterNotNull(),
    )
}
