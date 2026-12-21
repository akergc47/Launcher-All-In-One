package com.aio.musica

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.configuracion.EtiquetaGrupo
import com.aio.configuracion.FilaAjuste
import com.aio.configuracion.FilaSi
import com.aio.configuracion.FilaValor
import com.aio.configuracion.Grupo
import com.aio.configuracion.lineaAbajo
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.Boton
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto
import kotlinx.coroutines.launch

/*
 * Configuración › Música (MusicaAjustes.dc.html): las páginas del menú. Todo lo que se ofrece aquí lo hace el motor;
 * lo que no existe (iniciar sesión en YouTube Music, por ejemplo) se dice tal cual y no lleva botón.
 */

internal val Idiomas = listOf("es" to "Español", "en" to "Inglés", "pt" to "Portugués", "fr" to "Francés", "it" to "Italiano", "de" to "Alemán")

/** La página [entrada] de Configuración › Música (0 Reproducción, 1 Descargas y espacio, 2 Letras, 3 Música de mi PC, 4 Cuenta de YouTube Music, 5 Mini reproductor y audio, 6 Aspecto). */
@Composable
fun PaginaAjustesMusica(motor: MotorMusica, entrada: Int) {
    val v = motor.vistaAjustes()
    val a = v.ajustes
    fun cambiar(f: (AjustesMusica) -> AjustesMusica) = motor.cambiarAjustes(f)
    when (entrada) {
        0 -> Grupo("Al escuchar") {
            FilaSi("normalizar", AioIconos.Volumen, "Igualar el volumen", "Todas las canciones suenan parecido de fuerte", a.normalizar) { s -> cambiar { it.copy(normalizar = s) } }
            FilaSi("automatica", AioIconos.Aleatorio, "Reproducción automática", "Al acabar la cola siguen canciones parecidas", a.reproduccionAutomatica) { s -> cambiar { it.copy(reproduccionAutomatica = s) } }
        }
        1 -> DescargasYEspacio(motor, v)
        2 -> {
            Grupo("Letras") {
                FilaValor("tamanoLetras", AioIconos.Lista, "Tamaño del texto", "Más chico o más grande, de −2 a +4", if (a.tamanoLetras >= 0) "+${a.tamanoLetras}" else "${a.tamanoLetras}") {
                    cambiar { it.copy(tamanoLetras = if (it.tamanoLetras >= 4) -2 else it.tamanoLetras + 1) }
                }
                FilaSi("guardarLetras", AioIconos.Descargar, "Guardar las letras", "La letra sincronizada se guarda junto a cada canción", a.guardarLetras) { s -> cambiar { it.copy(guardarLetras = s) } }
            }
            Grupo("Traducción") {
                FilaSi(
                    "traduccion", AioIconos.Libro, "Traducción debajo de cada línea",
                    "Apagada por defecto. Al encenderla, la letra de la canción se envía al traductor público de Google (sin cuenta) para traducirla; si falla, la letra sale sin traducir.",
                    a.traduccion,
                ) { s -> cambiar { it.copy(traduccion = s) } }
                if (a.traduccion) {
                    val actual = Idiomas.firstOrNull { it.first == a.idiomaTraduccion } ?: Idiomas.first()
                    FilaValor("idiomaTraduccion", AioIconos.Navegador, "Traducir al", "El idioma de la traducción", actual.second) {
                        cambiar { it.copy(idiomaTraduccion = Idiomas[(Idiomas.indexOf(actual) + 1) % Idiomas.size].first) }
                    }
                }
            }
        }
        3 -> {
            Grupo("Carpetas") {
                a.carpetasPc.forEach { c -> FilaValor("pc:$c", AioIconos.Carpeta, c, "Quita la carpeta de la lista (tus archivos no se tocan)", "Quitar") { motor.quitarCarpetaPc(c) } }
                FilaValor("pc:agregar", AioIconos.Mas, "Agregar carpeta", "La música de ahí sale en «En mi PC»", "Elegir…") { elegirCarpeta()?.let(motor::agregarCarpetaPc) }
            }
            Grupo("Buscar") {
                FilaValor("pc:buscar", AioIconos.Recargar, "Buscar ahora", if (v.buscandoPc) "Buscando…" else "${v.archivosPc} archivos", "Buscar") { motor.buscarEnPc() }
                FilaSi("pc:alIniciar", AioIconos.Reloj, "Buscar al abrir AIO", "Solo vuelve a leer lo que cambió", a.buscarPcAlIniciar) { s -> cambiar { it.copy(buscarPcAlIniciar = s) } }
            }
            Texto("Tus archivos de «En mi PC» nunca se convierten ni se borran desde aquí.", texto(12.sp, color = AioColores.Apagado))
        }
        4 -> Grupo("Cuenta de YouTube Music") {
            FilaAjuste(AioIconos.Usuario, "Sin cuenta", v.cuenta, linea = false)
        }
        6 -> PaginaAspectoMusica(a) { e -> cambiar { it.copy(estilo = e) } }
        else -> {
            Texto(
                "El mini reproductor se abre desde cualquier parte de AIO manteniendo L3 (la tecla M) o en la fila de Música del menú rápido. Se cierra con B o igual que se abrió.",
                texto(13.sp, color = AioColores.TextoSecundario),
            )
            Grupo("Audio") {
                val salidas = listOf(SalidaAudio("auto", "La de Windows")) + v.salidas.filter { it.id != "auto" }
                val actual = salidas.firstOrNull { it.id == a.salidaAudio } ?: salidas.first()
                FilaValor("salida", AioIconos.Audifonos, "Salida de audio", "Solo para la música de AIO", actual.nombre) {
                    val i = salidas.indexOf(actual)
                    cambiar { it.copy(salidaAudio = salidas[(i + 1) % salidas.size].id) }
                }
                FilaValor("volumen", AioIconos.Volumen, "Volumen", "El de la música de AIO (no cambia el de Windows)", "${a.volumen} %") {
                    cambiar { it.copy(volumen = if (it.volumen >= 100) 10 else it.volumen + 10) }
                }
            }
        }
    }
}

/** Aspecto: el estilo de Música, cada uno con un dibujo de su distribución y lo que lo distingue. Se aplica al momento. */
@Composable
private fun PaginaAspectoMusica(a: AjustesMusica, alElegir: (EstiloMusica) -> Unit) {
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Estilo de Música")
        FilaCss(Modifier.fillMaxWidth(), separacion = 14.dp, alinear = AlinearCss.Estirar) {
            EstiloMusica.entries.forEach { e ->
                val p = paletaDe(e)
                val elegido = a.estilo == e
                ColumnaCss(
                    Modifier.pesoCss(1f).clip(RoundedCornerShape(16.dp)).background(if (elegido) AioColores.Boton else AioColores.Tarjeta)
                        .border(2.dp, if (elegido) LocalAioTema.current.acento else AioColores.BordeTarjeta, RoundedCornerShape(16.dp))
                        .accion("estilo:${e.name}", 16.dp) { alElegir(e) }.padding(14.dp),
                    separacion = 10.dp, alinear = AlinearCss.Estirar,
                ) {
                    DibujoEstilo(p)
                    FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, alinear = AlinearCss.Centro) {
                        Texto(e.titulo, texto(16.sp, FontWeight.Bold), Modifier.pesoCss(1f), lineas = 1)
                        if (elegido) AioIcono(AioIconos.Palomita, AioColores.Verde, 18.dp)
                    }
                    Texto(e.descripcion, texto(13.sp, color = AioColores.TextoSecundario))
                }
            }
        }
        Texto("Los dos tienen lo mismo (tu biblioteca, buscar, cola, letras y descargas) y los mismos botones; cambia cómo se acomoda. El cambio se ve al momento.", texto(12.sp, color = AioColores.Apagado))
    }
}

/** Un dibujo pequeño de la distribución del estilo [p]. */
@Composable
private fun DibujoEstilo(p: PaletaMusica) {
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(10.dp)).background(p.fondo)) {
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

/** Un botón `.btn` de la página. */
@Composable
private fun BotonAjuste(texto: String, clave: String, modifier: Modifier = Modifier, fondo: Color = AioColores.Boton, color: Color = AioColores.Texto, tam: Int = 13, relleno: PaddingValues, alElegir: () -> Unit) {
    Boton(modifier.accion(clave, 12.dp, alElegir = alElegir), fondo = fondo, forma = RoundedCornerShape(12.dp), relleno = relleno, clase = "btn") {
        Texto(texto, texto(tam.sp, color = color), sinCorte = true)
    }
}

/** Un cuadrito de color y «Canciones 12.1 GB» de la leyenda del espacio. */
@Composable
private fun LeyendaEspacio(color: Color, nombre: String, tamano: String) {
    FilaCss(separacion = 6.dp, alinear = AlinearCss.Centro) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Texto(nombre, texto(12.sp, color = AioColores.Texto), sinCorte = true)
        Texto(tamano, texto(12.sp, FontWeight.Bold, AioColores.Texto), sinCorte = true)
    }
}

@Composable
private fun DescargasYEspacio(motor: MotorMusica, v: VistaAjustesMusica) {
    val a = v.ajustes
    val e = v.espacio
    val acento = LocalAioTema.current.acento
    val alcance = rememberCoroutineScope()
    var eligiendo by remember { mutableStateOf<TipoLiberar?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    // «Espacio usado por Música»: la barra con lo de cada parte y la carpeta
    ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(vertical = 16.dp, horizontal = 18.dp), separacion = 12.dp) {
        FilaCss(Modifier.fillMaxWidth(), alinear = AlinearCss.Centro) {
            Texto("Espacio usado por Música", texto(14.sp, FontWeight.Bold), Modifier.pesoCss(1f), sinCorte = true)
            Texto(
                if (e == null) AnnotatedString("Midiendo…") else buildAnnotatedString {
                    append(tamanoLegible(e.total) + " ")
                    withStyle(SpanStyle(fontSize = 12.sp, color = AioColores.Apagado)) { append("· quedan ${tamanoLegible(e.libreEnDisco)} en ${e.unidad}") }
                },
                texto(14.sp, FontWeight.Bold), sinCorte = true,
            )
        }
        val colores = listOf(acento, Color(0xFF2F7BFF), AioColores.Verde, AioColores.Naranja)
        if (e != null) {
            val total = e.total.coerceAtLeast(1L).toDouble()
            // porcentajes enteros; lo que existe se ve (mínimo 1 %) y lo último se lleva el resto
            fun pct(b: Long) = if (b <= 0) 0 else Math.round(b / total * 100).toInt().coerceAtLeast(1)
            val p = mutableListOf(pct(e.canciones), pct(e.portadas), pct(e.letras))
            p += (100 - p.sum()).coerceAtLeast(if (e.cache > 0) 1 else 0)
            FilaCss(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(AioColores.Circulo)) {
                p.forEachIndexed { i, w -> if (w > 0) Box(Modifier.pesoCss(w.toFloat()).fillMaxHeight().background(colores[i])) }
            }
            FilaCss(Modifier.fillMaxWidth(), separacion = 16.dp) {
                LeyendaEspacio(colores[0], "Canciones", tamanoLegible(e.canciones))
                LeyendaEspacio(colores[1], "Portadas", tamanoLegible(e.portadas))
                LeyendaEspacio(colores[2], "Letras", tamanoLegible(e.letras))
                LeyendaEspacio(colores[3], "Caché temporal", tamanoLegible(e.cache))
            }
        }
        FilaCss(Modifier.fillMaxWidth().padding(top = 4.dp), separacion = 10.dp, alinear = AlinearCss.Centro) {
            AioIcono(AioIconos.Carpeta, AioColores.Texto, 18.dp)
            ColumnaCss(Modifier.pesoCss(1f)) {
                Texto("Carpeta de música", texto(12.sp, color = AioColores.Apagado), lineas = 1)
                Texto((a.carpeta.ifBlank { "Música\\AIO de tu usuario" }) + "\\<artista>\\<álbum>", texto(14.sp, FontWeight.SemiBold), lineas = 1)
            }
            BotonAjuste(aviso ?: "Mover a otra carpeta…", "carpeta", tam = 14, relleno = PaddingValues(vertical = 10.dp, horizontal = 16.dp)) {
                elegirCarpeta()?.let { nueva -> alcance.launch { aviso = motor.moverCarpeta(nueva)?.let { it } ?: "Listo, movida" } }
            }
        }
    }
    // «Calidad de descarga»
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Calidad de descarga")
        FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp) {
            CalidadMusica.entries.forEach { c ->
                val elegida = a.calidad == c
                ColumnaCss(
                    Modifier.pesoCss(1f).clip(RoundedCornerShape(12.dp)).background(if (elegida) AioColores.Boton else Color.Transparent)
                        .border(2.dp, if (elegida) acento else AioColores.Circulo, RoundedCornerShape(12.dp))
                        .accion("calidadD:${c.name}", 12.dp) { motor.cambiarAjustes { it.copy(calidad = c) } }
                        .padding(14.dp),
                    separacion = 3.dp, alinear = AlinearCss.Estirar,
                ) {
                    Texto(c.titulo, texto(14.sp, FontWeight.Bold), lineas = 1)
                    Texto(c.detalle, texto(12.sp, color = AioColores.Apagado), lineas = 1)
                }
            }
        }
        Texto(
            "Medidas para una canción de 3:30. Portadas en WebP de 600 px (~60 KB). La letra sincronizada se guarda junto a cada canción. " +
                "Tus archivos de «En mi PC» nunca se convierten ni se borran desde aquí.",
            texto(12.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp),
        )
    }
    // «Liberar espacio»
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Liberar espacio")
        ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(vertical = 2.dp, horizontal = 4.dp)) {
            val cuantos = mapOf(
                TipoLiberar.Cancion to "${miles(e?.numCanciones ?: 0)} canciones", TipoLiberar.Album to "${miles(e?.numAlbumes ?: 0)} álbumes",
                TipoLiberar.Artista to "${miles(e?.numArtistas ?: 0)} artistas", TipoLiberar.Playlist to "${miles(e?.numPlaylists ?: 0)} playlists",
                TipoLiberar.Letras to "${miles(e?.numLetras ?: 0)} letras · ${tamanoLegible(e?.letras ?: 0)}", TipoLiberar.Todo to tamanoLegible(e?.total ?: 0),
            )
            val iconos = mapOf(
                TipoLiberar.Cancion to AioIconos.i002, TipoLiberar.Album to AioIconos.Lista, TipoLiberar.Artista to AioIconos.Usuario,
                TipoLiberar.Playlist to AioIconos.Lista, TipoLiberar.Letras to AioIconos.i107, TipoLiberar.Todo to AioIconos.i063,
            )
            TipoLiberar.entries.forEach { t ->
                FilaCss(Modifier.fillMaxWidth().lineaAbajo().padding(vertical = 11.dp, horizontal = 14.dp), separacion = 12.dp, alinear = AlinearCss.Centro) {
                    AioIcono(iconos.getValue(t), AioColores.Texto, 18.dp)
                    if (t == TipoLiberar.Letras) ColumnaCss(Modifier.pesoCss(1f), separacion = 2.dp) {
                        Texto(t.titulo, texto(14.sp, FontWeight.SemiBold), lineas = 1)
                        Texto("Borra las letras guardadas; las canciones se quedan", texto(12.sp, color = AioColores.Apagado), lineas = 1)
                    } else Texto(t.titulo, texto(14.sp, FontWeight.SemiBold), Modifier.pesoCss(1f), lineas = 1)
                    Texto(cuantos.getValue(t), texto(12.sp, color = AioColores.Apagado), sinCorte = true)
                    if (t == TipoLiberar.Todo) BotonAjuste(
                        "Borrar todo", "liberar:Todo", fondo = Color(0xFF3A1D22), color = Color(0xFFFF8A8A),
                        relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp),
                    ) { motor.liberar(TipoLiberar.Todo) }
                    else BotonAjuste("Elegir…", "liberar:${t.name}", relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp)) { eligiendo = if (eligiendo == t) null else t }
                }
                if (eligiendo == t) ElegirLiberar(motor, t) { eligiendo = null }
            }
        }
    }
    Grupo("Automático") {
        FilaSi("mantenerMeGusta", AioIconos.Corazon, "Mantener siempre descargadas las canciones que te gustan", "", a.mantenerMeGusta) { s -> motor.cambiarAjustes { it.copy(mantenerMeGusta = s) } }
        FilaSi("borrar60", AioIconos.Reloj, "Borrar descargas que no escuches en 60 días", "Nunca borra lo que está en Me gusta", a.borrarSinEscuchar60) { s -> motor.cambiarAjustes { it.copy(borrarSinEscuchar60 = s) } }
    }
}

/** «3 560». */
private fun miles(n: Int) = "%,d".format(java.util.Locale.US, n).replace(',', ' ')

/** «Elegir…»: lo que hay de [tipo], para marcar y borrar. */
@Composable
private fun ElegirLiberar(motor: MotorMusica, tipo: TipoLiberar, alTerminar: () -> Unit) {
    val lista = motor.vistaLiberar(tipo)
    var marcados by remember(tipo) { mutableStateOf(setOf<String>()) }
    ColumnaCss(Modifier.fillMaxWidth().padding(start = 44.dp, end = 12.dp, bottom = 10.dp), separacion = 2.dp) {
        if (lista.isEmpty()) Texto("No hay nada que borrar.", texto(12.sp, color = AioColores.Apagado))
        lista.take(200).forEach { el ->
            val m = el.id in marcados
            FilaCss(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).accion("lib:${tipo.name}:${el.id}", 8.dp) { marcados = if (m) marcados - el.id else marcados + el.id }
                    .padding(vertical = 6.dp, horizontal = 8.dp),
                separacion = 10.dp,
            ) {
                AioIcono(if (m) AioIconos.Palomita else AioIconos.Mas, if (m) AioColores.Verde else AioColores.Apagado, 16.dp)
                ColumnaCss(Modifier.pesoCss(1f)) {
                    Texto(el.titulo, texto(13.sp, FontWeight.SemiBold), lineas = 1)
                    Texto(el.detalle, texto(11.sp, color = AioColores.Apagado), lineas = 1)
                }
                Texto(tamanoLegible(el.bytes), texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
            }
        }
        if (lista.isNotEmpty()) FilaCss(Modifier.padding(top = 6.dp), separacion = 10.dp) {
            BotonAjuste("Marcar todo", "lib:todo", relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp)) { marcados = lista.map { it.id }.toSet() }
            BotonAjuste("Borrar ${marcados.size}", "lib:borrar", fondo = Color(0xFF3A1D22), color = Color(0xFFFF8A8A), relleno = PaddingValues(vertical = 7.dp, horizontal = 12.dp)) {
                if (marcados.isNotEmpty()) { motor.liberar(tipo, marcados); marcados = emptySet(); alTerminar() }
            }
        }
    }
}
