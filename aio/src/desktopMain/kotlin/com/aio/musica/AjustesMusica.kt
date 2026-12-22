package com.aio.musica

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aio.cine.FilaBarra
import com.aio.cine.FilaDato
import com.aio.cine.FilaMando
import com.aio.cine.FilaMarca
import com.aio.cine.FilaPanel
import com.aio.cine.GrupoCineAjustes
import com.aio.configuracion.ColoresAjustes
import com.aio.configuracion.ContenidoPagina
import com.aio.configuracion.PaginaAjustes
import com.aio.configuracion.VistaVolumen
import com.aio.configuracion.boton
import com.aio.configuracion.grupo
import com.aio.configuracion.n
import com.aio.configuracion.ns
import com.aio.configuracion.si
import com.aio.configuracion.uno
import com.aio.ui.AioColores
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.texto
import kotlinx.coroutines.launch

/*
 * Configuración, sección Música. Todo lo que se ofrece aquí lo hace el motor; lo que no existe (iniciar sesión en YouTube
 * Music, por ejemplo) se dice tal cual y no lleva botón.
 */

internal val Idiomas = listOf("es" to "Español", "en" to "Inglés", "pt" to "Portugués", "fr" to "Francés", "it" to "Italiano", "de" to "Alemán")

/** Todos los apartados de Música con lo que tiene el motor. */
@Composable
fun apartadosMusica(motor: MotorMusica): Map<PaginaAjustes, ContenidoPagina> {
    val v = motor.vistaAjustes()
    val a = v.ajustes
    val alcance = rememberCoroutineScope()
    var aviso by remember { mutableStateOf<String?>(null) }
    val marcados = remember { mutableStateMapOf<TipoLiberar, Set<String>>() }
    fun cambiar(f: (AjustesMusica) -> AjustesMusica) = motor.cambiarAjustes(f)
    val salidas = listOf(SalidaAudio("auto", "La de Windows")) + v.salidas.filter { it.id != "auto" }
    return mapOf(
        PaginaAjustes.MusicaAspecto to ContenidoPagina(
            listOf(
                grupo(
                    "Aspecto",
                    uno(
                        "estilo", "Estilo de Música", "Los dos tienen lo mismo (tu biblioteca, buscar, cola, letras y descargas) y los mismos botones; cambia cómo se acomoda.",
                        EstiloMusica.entries, a.estilo, { it.titulo }, detalle = { it.descripcion.trimEnd('.') },
                    ) { e -> cambiar { it.copy(estilo = e) } },
                ),
            ),
            vistas = mapOf("estilo" to { i -> DibujoEstilo(paletaDe(i?.let { EstiloMusica.entries[it] } ?: a.estilo)) }),
        ),
        PaginaAjustes.MusicaReproduccion to ContenidoPagina(
            listOf(
                grupo(
                    "Reproducción",
                    si("normalizar", "Igualar el volumen de las canciones", "Todas las canciones suenan parecido de fuerte.", a.normalizar) { s -> cambiar { it.copy(normalizar = s) } },
                    si("automatica", "Reproducción automática", "Al acabar la cola siguen canciones parecidas.", a.reproduccionAutomatica) { s -> cambiar { it.copy(reproduccionAutomatica = s) } },
                ),
            ),
        ),
        PaginaAjustes.MusicaDescargas to descargasYEspacio(motor, v, aviso, marcados) { nueva ->
            alcance.launch { aviso = "Moviendo la música…"; aviso = motor.moverCarpeta(nueva) ?: "Listo, movida" }
        },
        PaginaAjustes.MusicaLetras to ContenidoPagina(
            listOf(
                grupo(
                    "Letras",
                    FilaBarra("tamanoLetras", "Tamaño de las letras de canciones", "Más chico o más grande, de −2 a 4; 0 es el normal.", a.tamanoLetras, -2, 4, 1) { n -> cambiar { it.copy(tamanoLetras = n) } },
                    si("guardarLetras", "Guardar las letras", "La letra sincronizada se guarda junto a cada canción.", a.guardarLetras) { s -> cambiar { it.copy(guardarLetras = s) } },
                    si(
                        "traduccion", "Traducción de letras",
                        "Debajo de cada línea. Apagada por defecto: al encenderla, la letra de la canción se envía al traductor público de Google (sin cuenta) para traducirla; si falla, sale sin traducir.",
                        a.traduccion,
                    ) { s -> cambiar { it.copy(traduccion = s) } },
                    uno("idiomaTraduccion", "Traducir las letras al", "El idioma de la traducción.", Idiomas, Idiomas.firstOrNull { it.first == a.idiomaTraduccion } ?: Idiomas.first(), { it.second }, a.traduccion) { e ->
                        cambiar { it.copy(idiomaTraduccion = e.first) }
                    },
                ),
            ),
            vistas = mapOf("tamanoLetras" to { _ -> Texto("Así se ve la letra", texto((26 + a.tamanoLetras * 4).ns, FontWeight.Bold), sinCorte = true) }),
        ),
        PaginaAjustes.MusicaPc to ContenidoPagina(
            listOf(
                GrupoCineAjustes(
                    "Música de mi PC",
                    a.carpetasPc.map { c ->
                        boton("pc:$c", c, "Tus archivos no se tocan: solo deja de salir en «En mi PC».", "Quitar", confirmar = "Se quita $c de la lista. Tus archivos no se tocan.") { motor.quitarCarpetaPc(c) }
                    } + listOf(
                        boton("pc:agregar", "Agregar carpeta de música", "La música de ahí sale en «En mi PC».", "Elegir…") { elegirCarpeta()?.let(motor::agregarCarpetaPc) },
                        boton("pc:buscar", "Buscar música ahora", if (v.buscandoPc) "Buscando…" else "${v.archivosPc} archivos encontrados.", if (v.buscandoPc) "Buscando…" else "Buscar") { motor.buscarEnPc() },
                        si("pc:alIniciar", "Buscar música al abrir AIO", "Solo vuelve a leer lo que cambió.", a.buscarPcAlIniciar) { s -> cambiar { it.copy(buscarPcAlIniciar = s) } },
                    ),
                    "Tus archivos de «En mi PC» nunca se convierten ni se borran desde aquí.",
                ),
            ),
        ),
        PaginaAjustes.MusicaCuenta to ContenidoPagina(listOf(grupo("Cuenta de YouTube Music", FilaDato("cuenta", "Cuenta de YouTube Music", v.cuenta, "Sin cuenta")))),
        PaginaAjustes.MusicaMini to ContenidoPagina(
            listOf(
                grupo(
                    "Mini reproductor y audio",
                    uno("salida", "Salida de audio de la música", "Solo para la música de AIO.", salidas, salidas.firstOrNull { it.id == a.salidaAudio } ?: salidas.first(), { it.nombre }) { s -> cambiar { it.copy(salidaAudio = s.id) } },
                    FilaBarra("volumen", "Volumen de la música", "El de la música de AIO (no cambia el de Windows).", a.volumen, paso = 5) { n -> cambiar { it.copy(volumen = n) } },
                    FilaMando("abrirMini", "Abrir el mini reproductor", "Desde cualquier parte de AIO, manteniendo L3 (la tecla M). Se cierra con B o igual que se abrió.", "Mantener L3"),
                ),
            ),
            vistas = mapOf("volumen" to { _ -> VistaVolumen(a.volumen) }),
        ),
    )
}

/** Un dibujo pequeño de la distribución del estilo [p]. */
@Composable
private fun DibujoEstilo(p: PaletaMusica) {
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize().background(p.fondo)) {
        val w = size.width
        val h = size.height
        fun caja(x: Float, y: Float, an: Float, al: Float, c: Color, r: Float = 4f) =
            drawRoundRect(c, androidx.compose.ui.geometry.Offset(x * w, y * h), androidx.compose.ui.geometry.Size(an * w, al * h), androidx.compose.ui.geometry.CornerRadius(r.dp.toPx()))
        val portadas = listOf(0xFF3D2E7A, 0xFF7A2E5A, 0xFF2E6A4E, 0xFF7A5A2E).map { Color(it) }
        val gris = Color.White.copy(alpha = 0.22f)
        if (p.estilo == EstiloMusica.Barra) {
            caja(0.01f, 0.02f, 0.24f, 0.2f, p.panel)
            caja(0.01f, 0.25f, 0.24f, 0.56f, p.panel)
            caja(0.26f, 0.02f, 0.73f, 0.79f, p.panel)
            repeat(4) { i -> caja(0.025f, 0.29f + i * 0.125f, 0.035f, 0.09f, portadas[i], 2f); caja(0.075f, 0.315f + i * 0.125f, 0.14f, 0.03f, gris, 2f) }
            repeat(8) { i -> caja(0.28f + (i % 4) * 0.175f, 0.08f + (i / 4) * 0.13f, 0.165f, 0.1f, gris.copy(alpha = 0.12f), 2f) }
            repeat(4) { i -> caja(0.28f + i * 0.175f, 0.4f, 0.13f, 0.28f, portadas[i], 4f) }
            caja(0.02f, 0.86f, 0.05f, 0.1f, portadas[0], 2f)
            caja(0.33f, 0.93f, 0.34f, 0.02f, gris, 2f)
            drawCircle(p.acento, 6.dp.toPx(), androidx.compose.ui.geometry.Offset(w * 0.5f, h * 0.875f))
        } else {
            caja(0f, 0f, 0.2f, 1f, p.lado, 0f)
            caja(0.015f, 0.05f, 0.17f, 0.08f, gris.copy(alpha = 0.12f), 3f)
            repeat(6) { i -> caja(0.02f, 0.2f + i * 0.11f, 0.02f, 0.045f, p.acento, 2f); caja(0.055f, 0.21f + i * 0.11f, 0.11f, 0.025f, gris, 2f) }
            caja(0.24f, 0.06f, 0.26f, 0.07f, Color.White.copy(alpha = 0.8f), 2f)
            repeat(3) { i -> caja(0.24f + i * 0.255f, 0.2f, 0.235f, 0.48f, portadas[i], 8f) }
            caja(0.34f, 0.8f, 0.52f, 0.14f, Color(0xFF3A3A3C), 8f)
            caja(0.355f, 0.82f, 0.04f, 0.1f, portadas[1], 3f)
            drawCircle(p.acento, 5.dp.toPx(), androidx.compose.ui.geometry.Offset(w * 0.6f, h * 0.87f))
        }
    }
}


/** Carpeta, calidad, liberar espacio y lo automático; la vista previa es en qué se va el espacio. */
private fun descargasYEspacio(motor: MotorMusica, v: VistaAjustesMusica, aviso: String?, marcados: MutableMap<TipoLiberar, Set<String>>, alMover: (String) -> Unit): ContenidoPagina {
    val a = v.ajustes
    val e = v.espacio
    val cuantos = mapOf(
        TipoLiberar.Cancion to "${miles(e?.numCanciones ?: 0)} canciones", TipoLiberar.Album to "${miles(e?.numAlbumes ?: 0)} álbumes",
        TipoLiberar.Artista to "${miles(e?.numArtistas ?: 0)} artistas", TipoLiberar.Playlist to "${miles(e?.numPlaylists ?: 0)} playlists",
        TipoLiberar.Letras to "${miles(e?.numLetras ?: 0)} letras · ${tamanoLegible(e?.letras ?: 0)}", TipoLiberar.Todo to tamanoLegible(e?.total ?: 0),
    )
    return ContenidoPagina(
        listOf(
            grupo(
                "Descargas de música",
                boton("carpeta", "Carpeta de música", aviso ?: ((a.carpeta.ifBlank { "Música\\AIO de tu usuario" }) + "\\<artista>\\<álbum>"), "Mover…") { elegirCarpeta()?.let(alMover) },
                uno("calidad", "Calidad de descarga", "Medidas para una canción de 3:30. Portadas en WebP de 600 px (~60 KB).", CalidadMusica.entries, a.calidad, { it.titulo }, detalle = { it.detalle }) { c -> motor.cambiarAjustes { it.copy(calidad = c) } },
                si("mantenerMeGusta", "Mantener descargadas las que te gustan", "Las canciones con Me gusta siempre están en tu PC.", a.mantenerMeGusta) { s -> motor.cambiarAjustes { it.copy(mantenerMeGusta = s) } },
                si("borrar60", "Borrar lo que no escuches en 60 días", "Nunca borra lo que está en Me gusta.", a.borrarSinEscuchar60) { s -> motor.cambiarAjustes { it.copy(borrarSinEscuchar60 = s) } },
                FilaPanel(
                    "liberar", "Liberar espacio de música",
                    if (e == null) "Midiendo cuánto ocupa…" else "Ocupa ${tamanoLegible(e.total)}; quedan ${tamanoLegible(e.libreEnDisco)} en ${e.unidad}. Borra solo lo que marques.",
                    e?.let { tamanoLegible(it.total) } ?: "Midiendo…",
                ) {
                    listOf(
                        GrupoCineAjustes(
                            "",
                            TipoLiberar.entries.map { t ->
                                if (t == TipoLiberar.Todo) boton("liberar:Todo", t.titulo, "", "Borrar todo", confirmar = "Se borran todas las canciones descargadas, sus portadas y sus letras (${cuantos.getValue(t)}).") { motor.liberar(TipoLiberar.Todo) }
                                else FilaPanel("liberar:${t.name}", t.titulo, if (t == TipoLiberar.Letras) "Borra las letras guardadas; las canciones se quedan" else "", cuantos.getValue(t)) { elegirQueLiberar(motor, t, marcados) }
                            },
                        ),
                    )
                },
            ),
        ),
        vista = { _ -> VistaEspacio(e) },
    )
}

/** Lo que hay de [tipo], para marcar y borrar. */
private fun elegirQueLiberar(motor: MotorMusica, tipo: TipoLiberar, marcados: MutableMap<TipoLiberar, Set<String>>): List<GrupoCineAjustes> {
    val lista = motor.vistaLiberar(tipo)
    if (lista.isEmpty()) return listOf(grupo("", FilaDato("lib:nada", "No hay nada que borrar", "")))
    val m = marcados[tipo].orEmpty()
    return listOf(
        GrupoCineAjustes(
            "",
            listOf(
                boton("lib:borrar", "Borrar lo marcado", "", "${m.size} ${if (m.size == 1) "marcada" else "marcadas"}", m.isNotEmpty()) { motor.liberar(tipo, m); marcados.remove(tipo) },
                boton("lib:todo", if (m.size == lista.size) "Desmarcar todo" else "Marcar todo", "", "") { marcados[tipo] = if (m.size == lista.size) emptySet() else lista.map { it.id }.toSet() },
            ) + lista.take(200).map { el ->
                FilaMarca("lib:${el.id}", el.titulo, el.detalle, el.id in m, valor = tamanoLegible(el.bytes)) { marcados[tipo] = if (el.id in m) m - el.id else m + el.id }
            },
        ),
    )
}

/** La barra de en qué se va el espacio, con su leyenda. */
@Composable
private fun VistaEspacio(e: EspacioMusica?) {
    if (e == null) { Texto("Midiendo…", texto(19.ns, color = ColoresAjustes.Detalle), sinCorte = true); return }
    val partes = listOf(
        Triple("Canciones", e.canciones, LocalAioTema.current.acento), Triple("Portadas", e.portadas, Color(0xFF2F7BFF)),
        Triple("Letras", e.letras, AioColores.Verde), Triple("Caché temporal", e.cache, AioColores.Naranja),
    )
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.n), verticalArrangement = Arrangement.spacedBy(12.n)) {
        Row(Modifier.fillMaxWidth().height(14.n).clip(RoundedCornerShape(7.n)).background(ColoresAjustes.Riel)) {
            for ((_, b, c) in partes) if (b > 0) Box(Modifier.weight((b.toFloat() / e.total.coerceAtLeast(1)).coerceAtLeast(0.01f)).fillMaxHeight().background(c))
        }
        for ((t, b, c) in partes) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.n), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.n).clip(RoundedCornerShape(3.n)).background(c))
            Texto(t, texto(16.ns, color = ColoresAjustes.Ayuda), Modifier.weight(1f), lineas = 1)
            Texto(tamanoLegible(b), texto(16.ns, FontWeight.SemiBold), sinCorte = true)
        }
    }
}

/** «3 560». */
private fun miles(n: Int) = "%,d".format(java.util.Locale.US, n).replace(',', ' ')
