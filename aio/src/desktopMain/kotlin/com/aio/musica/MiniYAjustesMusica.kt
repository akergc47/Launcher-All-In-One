package com.aio.musica

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.sp
import com.aio.configuracion.FilaSi
import com.aio.configuracion.FilaValor
import com.aio.configuracion.Grupo
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.BarraProgreso
import com.aio.ui.CajaCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.Portada
import com.aio.ui.Texto
import com.aio.ui.pesoCss
import com.aio.ui.texto
import kotlinx.coroutines.launch

/*
 * El mini reproductor (encima de las demás secciones) y Configuración › Música, MÍNIMOS: funcionan pero sin el diseño
 * de MiniReproductor.dc.html y MusicaAjustes.dc.html.
 */

/**
 * El mini reproductor en una esquina mientras estás en otra sección: la canción, el renglón de la letra, el avance,
 * Me gusta, anterior, pausa, siguiente, letras, «Abrir Música» y cerrar (detiene la música). Si Cine está en pausa por
 * la música ([cinePausado]), lo dice.
 */
@Composable
fun MiniReproductorMinimo(
    motor: MotorMusica,
    estado: EstadoMusica,
    cinePausado: Boolean,
    esquina: Int,
    alAbrirMusica: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val r = motor.vistaReproduccion()
    val c = r.actual ?: return
    if (estado.miniCerrado) return
    val acento = LocalAioTema.current.acento
    val alinear = when (esquina) { 0 -> Alignment.TopStart; 1 -> Alignment.TopEnd; 2 -> Alignment.BottomStart; else -> Alignment.BottomEnd }
    CajaCss(modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 80.dp, bottom = 24.dp), alineacion = alinear) {
        ColumnaCss(Modifier.width(360.dp).clip(RoundedCornerShape(16.dp)).background(AioColores.Tarjeta).padding(12.dp), separacion = 8.dp) {
            FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp) {
                Portada("", null, colorMusica(c.id, c.color), null, Color.Transparent, false, ancho = 48.dp, alto = 48.dp, radio = 6.dp, imagen = c.portada)
                ColumnaCss(Modifier.pesoCss(1f)) {
                    Texto(c.titulo, texto(14.sp, FontWeight.Bold), lineas = 1)
                    Texto(c.artista, texto(12.sp, color = AioColores.Apagado), lineas = 1)
                }
                BotonIconoMusica(AioIconos.Expandir, "mini:abrir") { alAbrirMusica() }
                BotonIconoMusica(AioIconos.Cerrar, "mini:cerrar") { motor.detener(); estado.miniCerrado = true }
            }
            r.lineaLetra?.let { Texto("“$it”", texto(12.sp, color = AioColores.TextoSecundario), lineas = 1) }
            FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp) {
                Texto(formatoTiempo(r.posicionMs), texto(11.sp, color = AioColores.Apagado), sinCorte = true)
                BarraProgreso(r.progreso, Modifier.pesoCss(1f), color = Color.White)
                Texto(formatoTiempo(r.duracionMs), texto(11.sp, color = AioColores.Apagado), sinCorte = true)
            }
            FilaCss(Modifier.fillMaxWidth(), separacion = 4.dp, justificar = com.aio.ui.Justificar.Centro) {
                BotonIconoMusica(AioIconos.Corazon, "mini:megusta", if (motor.esMeGusta(c.id)) AioColores.Verde else AioColores.TextoSecundario) { motor.alternarMeGusta(c) }
                BotonIconoMusica(AioIconos.Anterior, "mini:anterior") { motor.anterior() }
                BotonIconoMusica(if (r.sonando) AioIconos.Pausa else AioIconos.Reproducir, "mini:pausa", Color.White) { motor.alternarPausa() }
                BotonIconoMusica(AioIconos.Siguiente, "mini:siguiente") { motor.siguiente() }
                BotonIconoMusica(AioIconos.Microfono, "mini:letras", acento) { estado.irA(PestanaMusica.Letras); alAbrirMusica() }
            }
            if (cinePausado) ColumnaCss(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.3f)).padding(8.dp)) {
                Texto("Cine · en pausa por la música", texto(12.sp, FontWeight.Bold))
                Texto("Se reanuda solo cuando pausas o cierras la música", texto(11.sp, color = AioColores.Apagado))
            }
        }
    }
}

/**
 * Configuración › Música (las 6 páginas del menú de MusicaAjustes) con lo que ya funciona. [entrada]: la página
 * (0 Reproducción, 1 Descargas y espacio, 2 Letras, 3 Música de mi PC, 4 Cuenta de YouTube Music, 5 Mini reproductor
 * y audio).
 */
@Composable
fun PaginaAjustesMusica(motor: MotorMusica, entrada: Int) {
    val v = motor.vistaAjustes()
    val a = v.ajustes
    fun cambiar(f: (AjustesMusica) -> AjustesMusica) = motor.cambiarAjustes(f)
    when (entrada) {
        0 -> {
            Grupo("Calidad") {
                CalidadMusica.entries.forEach { c ->
                    FilaSi("calidad:${c.name}", AioIconos.Onda, c.titulo, c.detalle, a.calidad == c) { cambiar { it.copy(calidad = c) } }
                }
            }
            Grupo("Al escuchar") {
                FilaSi("normalizar", AioIconos.Volumen, "Igualar el volumen", "Todas las canciones suenan parecido de fuerte", a.normalizar) { s -> cambiar { it.copy(normalizar = s) } }
                FilaSi("automatica", AioIconos.Aleatorio, "Reproducción automática", "Al acabar la cola siguen canciones parecidas", a.reproduccionAutomatica) { s -> cambiar { it.copy(reproduccionAutomatica = s) } }
            }
        }
        1 -> DescargasYEspacio(motor, v)
        2 -> Grupo("Letras") {
            FilaValor("estiloLetras", AioIconos.Microfono, "Estilo de letras", a.estiloLetras.descripcion, a.estiloLetras.titulo) {
                cambiar { it.copy(estiloLetras = EstiloLetras.entries[(it.estiloLetras.ordinal + 1) % EstiloLetras.entries.size]) }
            }
            FilaValor("tamanoLetras", AioIconos.Lista, "Tamaño del texto", "A− / A+", if (a.tamanoLetras >= 0) "+${a.tamanoLetras}" else "${a.tamanoLetras}") {
                cambiar { it.copy(tamanoLetras = if (it.tamanoLetras >= 4) -2 else it.tamanoLetras + 1) }
            }
            FilaSi("traduccion", AioIconos.Libro, "Traducción debajo", "Con el traductor público de Google (sin cuenta); si falla, la letra sale sin traducir", a.traduccion) { s -> cambiar { it.copy(traduccion = s) } }
            FilaSi("guardarLetras", AioIconos.Descargar, "Guardar las letras", "La letra sincronizada se guarda junto a cada canción", a.guardarLetras) { s -> cambiar { it.copy(guardarLetras = s) } }
        }
        3 -> {
            Grupo("Carpetas") {
                a.carpetasPc.forEach { c -> FilaValor("pc:$c", AioIconos.Carpeta, c, "A la quita (tus archivos no se tocan)", "Quitar") { motor.quitarCarpetaPc(c) } }
                FilaValor("pc:agregar", AioIconos.Mas, "Agregar carpeta", "La música de ahí sale en «En mi PC»", "Elegir…") { elegirCarpeta()?.let(motor::agregarCarpetaPc) }
            }
            Grupo("Buscar") {
                FilaValor("pc:buscar", AioIconos.Recargar, "Buscar ahora", if (v.buscandoPc) "Buscando…" else "${v.archivosPc} archivos", "Buscar") { motor.buscarEnPc() }
                FilaSi("pc:alIniciar", AioIconos.Reloj, "Buscar al abrir AIO", "Solo vuelve a leer lo que cambió", a.buscarPcAlIniciar) { s -> cambiar { it.copy(buscarPcAlIniciar = s) } }
            }
            Texto("Tus archivos de «En mi PC» nunca se convierten ni se borran desde aquí.", texto(12.sp, color = AioColores.Apagado))
        }
        4 -> Grupo("Cuenta de YouTube Music") {
            FilaValor("cuenta", AioIconos.Usuario, "Sin cuenta", v.cuenta, "") {}
        }
        else -> {
            Grupo("Mini reproductor") {
                FilaSi("miniAlSalir", AioIconos.ImagenEnImagen, "Mostrar al salir de Música", "Sigue en una esquina mientras usas Juegos o el Inicio", a.miniAlSalir) { s -> cambiar { it.copy(miniAlSalir = s) } }
                val esquinas = listOf("Arriba a la izquierda", "Arriba a la derecha", "Abajo a la izquierda", "Abajo a la derecha")
                FilaValor("esquina", AioIconos.Cuadricula, "Dónde", "", esquinas[a.esquinaMini.coerceIn(0, 3)]) { cambiar { it.copy(esquinaMini = (it.esquinaMini + 1) % 4) } }
            }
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

@Composable
private fun DescargasYEspacio(motor: MotorMusica, v: VistaAjustesMusica) {
    val a = v.ajustes
    val e = v.espacio
    val alcance = rememberCoroutineScope()
    var eligiendo by remember { mutableStateOf<TipoLiberar?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    Grupo("Espacio usado por Música") {
        FilaValor(
            "espacio", AioIconos.Disco,
            e?.let { "${tamanoLegible(it.total)} · quedan ${tamanoLegible(it.libreEnDisco)} en ${it.unidad}" } ?: "Midiendo…",
            e?.let { "Canciones ${tamanoLegible(it.canciones)} · Portadas ${tamanoLegible(it.portadas)} · Letras ${tamanoLegible(it.letras)} · Caché temporal ${tamanoLegible(it.cache)}" } ?: "",
            "",
        ) {}
        FilaValor("carpeta", AioIconos.Carpeta, "Carpeta de música", (a.carpeta.ifBlank { "(Música\\AIO de tu usuario)" }) + "\\<artista>\\<álbum>", aviso ?: "Mover a otra carpeta…") {
            elegirCarpeta()?.let { nueva -> alcance.launch { aviso = motor.moverCarpeta(nueva) ?: "Listo" } }
        }
    }
    Grupo("Calidad de descarga") {
        CalidadMusica.entries.forEach { c -> FilaSi("calidadD:${c.name}", AioIconos.Onda, c.titulo, c.detalle, a.calidad == c) { motor.cambiarAjustes { it.copy(calidad = c) } } }
    }
    Texto(
        "Medidas para una canción de 3:30. Portadas en WebP de 600 px (~60 KB). La letra sincronizada se guarda junto a cada canción. " +
            "Tus archivos de «En mi PC» nunca se convierten ni se borran desde aquí.",
        texto(12.sp, color = AioColores.Apagado),
    )
    Grupo("Liberar espacio") {
        val cuantos = mapOf(
            TipoLiberar.Cancion to "${e?.numCanciones ?: 0} canciones", TipoLiberar.Album to "${e?.numAlbumes ?: 0} álbumes",
            TipoLiberar.Artista to "${e?.numArtistas ?: 0} artistas", TipoLiberar.Playlist to "${e?.numPlaylists ?: 0} playlists",
            TipoLiberar.Letras to "${e?.numLetras ?: 0} letras · ${tamanoLegible(e?.letras ?: 0)}", TipoLiberar.Todo to tamanoLegible(e?.total ?: 0),
        )
        TipoLiberar.entries.forEach { t ->
            val explicacion = if (t == TipoLiberar.Letras) "Borra las letras guardadas; las canciones se quedan" else cuantos[t].orEmpty()
            FilaValor("liberar:${t.name}", if (t == TipoLiberar.Todo) AioIconos.Basura else AioIconos.Lista, t.titulo, explicacion, if (t == TipoLiberar.Todo) "Borrar todo" else "Elegir…") {
                if (t == TipoLiberar.Todo) motor.liberar(TipoLiberar.Todo) else eligiendo = if (eligiendo == t) null else t
            }
            if (eligiendo == t) ElegirLiberar(motor, t) { eligiendo = null }
        }
    }
    Grupo("Automático") {
        FilaSi("mantenerMeGusta", AioIconos.Corazon, "Mantener siempre descargadas las canciones que te gustan", "", a.mantenerMeGusta) { s -> motor.cambiarAjustes { it.copy(mantenerMeGusta = s) } }
        FilaSi("borrar60", AioIconos.Reloj, "Borrar descargas que no escuches en 60 días", "Nunca borra lo que está en Me gusta", a.borrarSinEscuchar60) { s -> motor.cambiarAjustes { it.copy(borrarSinEscuchar60 = s) } }
    }
}

/** «Elegir…»: lo que hay de [tipo], para marcar y borrar. */
@Composable
private fun ElegirLiberar(motor: MotorMusica, tipo: TipoLiberar, alTerminar: () -> Unit) {
    val lista = motor.vistaLiberar(tipo)
    var marcados by remember(tipo) { mutableStateOf(setOf<String>()) }
    ColumnaCss(Modifier.fillMaxWidth().padding(start = 40.dp, end = 12.dp, bottom = 8.dp), separacion = 2.dp) {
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
        if (lista.isNotEmpty()) FilaCss(separacion = 10.dp) {
            BotonMusica("Marcar todo", "lib:todo") { marcados = lista.map { it.id }.toSet() }
            BotonMusica("Borrar ${marcados.size}", "lib:borrar", principal = true) {
                if (marcados.isNotEmpty()) { motor.liberar(tipo, marcados); marcados = emptySet(); alTerminar() }
            }
        }
    }
}
