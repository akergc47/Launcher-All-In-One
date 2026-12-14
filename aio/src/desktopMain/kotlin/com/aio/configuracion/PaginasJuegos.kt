package com.aio.configuracion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.juegos.FundidosMusica
import com.aio.juegos.HorasJugadas
import com.aio.juegos.Mostrar
import com.aio.juegos.OrdenBiblioteca
import com.aio.juegos.PreferenciasJuegos
import com.aio.juegos.TamanoPortadas
import com.aio.juegos.Transiciones
import com.aio.juegos.siguienteVolumen
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.AlinearCss
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Justificar
import com.aio.ui.LocalAioTema
import com.aio.ui.Texto
import com.aio.ui.flexCss
import com.aio.ui.medida
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto

/** Lo que una página de ajustes de Juegos no resuelve sola (abrir carpetas, el tema, otra página). */
class AccionesAjustesJuegos(
    /** «Sonido del tema»: el siguiente sonido del tema que usas. */
    val alSonidoTema: () -> Unit = {},
    /** «Al pulsar Jugar»: la siguiente animación del tema que usas. */
    val alAnimacionJugar: () -> Unit = {},
    val alAbrirSonidos: () -> Unit = {},
    /** «Animación al iniciar un juego»: abre la página de las 9 animaciones. */
    val alAnimacionInicio: () -> Unit = {},
)

/** «Mostrar» como se dice en «Filtro al abrir». */
private val Mostrar.enAjustes: String get() = titulo

internal fun <E : Enum<E>> siguiente(e: E, todos: List<E>): E = todos[(todos.indexOf(e) + 1) % todos.size]

/** Valor a la derecha (12 px, #C9D0DD) y la flecha de 18 (#9AA3B5). */
@Composable
internal fun ValorYFlecha(valor: String) {
    Texto(valor, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
    AioIcono(AioIconos.i043, AioColores.Apagado, 18.dp)
}

/** Volumen: barra de 6 (#2A3142, lo lleno con el color principal) y el porcentaje, en 200 de ancho; y la flecha. */
@Composable
private fun ValorVolumen(v: Int) {
    val acento = LocalAioTema.current.acento
    FilaCss(Modifier.width(200.dp), separacion = 10.dp) {
        Box(Modifier.pesoCss(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(AioColores.Circulo)) {
            Box(Modifier.fillMaxWidth(v / 100f).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(acento))
        }
        Texto("$v %", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
    }
    AioIcono(AioIconos.i043, AioColores.Apagado, 18.dp)
}

/** Un grupo: su título y la tarjeta (relleno 4) con sus filas. */
@Composable
internal fun Grupo(titulo: String, filas: @Composable () -> Unit) {
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo(titulo)
        ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(4.dp)) { filas() }
    }
}

@Composable
internal fun FilaSi(clave: String, icono: ImageVector, titulo: String, explicacion: String, valor: Boolean, cambiar: (Boolean) -> Unit) {
    FilaAjuste(icono, titulo, explicacion, linea = true, Modifier.accion(clave, 12.dp) { cambiar(!valor) }) { Interruptor(valor) }
}

@Composable
internal fun FilaValor(clave: String, icono: ImageVector, titulo: String, explicacion: String, valor: String, elegir: () -> Unit) {
    FilaAjuste(icono, titulo, explicacion, linea = true, Modifier.accion(clave, 12.dp, alElegir = elegir)) { ValorYFlecha(valor) }
}

/**
 * Configuración › Juegos › Biblioteca y portadas (ilustración AjustesJuegos): tamaño de las portadas, qué portadas
 * bajar y qué llevan encima, y cómo abre la Biblioteca.
 */
@Composable
fun PaginaBibliotecaPortadas(p: PreferenciasJuegos) {
    val acento = LocalAioTema.current.acento
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Tamaño de portadas")
        // align-items: stretch; las cuatro miden lo que la más alta (la fila se envuelve solo para estirar sus líneas)
        FilaCss(Modifier.fillMaxWidth(), separacion = 10.dp, alinear = AlinearCss.Estirar, envolver = true) {
            listOf(
                Triple(TamanoPortadas.Chica, 30, 42), Triple(TamanoPortadas.Mediana, 40, 56),
                Triple(TamanoPortadas.Grande, 52, 72), Triple(TamanoPortadas.Enorme, 62, 86),
            ).forEach { (t, w, h) ->
                val elegido = p.tamano == t
                val forma = RoundedCornerShape(12.dp)
                ColumnaCss(
                    Modifier.pesoCss(1f).accion("tamano:${t.name}", 12.dp) { p.tamano = t }
                        .clip(forma).background(if (elegido) AioColores.Boton else Color.Transparent)
                        .border(2.dp, if (elegido) acento else AioColores.Circulo, forma).padding(2.dp).padding(12.dp),
                    separacion = 8.dp, alinear = AlinearCss.Centro, justificar = Justificar.Fin,
                ) {
                    Box(Modifier.size(w.dp, h.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF3D4560)))
                    Texto(t.titulo, texto(12.sp, if (elegido) FontWeight.Bold else FontWeight.Medium), sinCorte = true)
                }
            }
        }
    }
    Grupo("Portadas") {
        FilaSi("animadas", AioIconos.i055, "Descargar portadas animadas", "WebP animado ligero (≈ 1–3 MB), sin pixeles", p.portadasAnimadas) { p.portadasAnimadas = it }
        FilaSi("animadasFicha", AioIconos.i038, "Animadas también en la página del juego", "", p.animadasEnFicha) { p.animadasEnFicha = it }
        FilaSi("formatos", AioIconos.i056, "Bajar todos los formatos", "Vertical, horizontal, cuadrada, fondo, logo e ícono: sirven en cualquier tema", p.todosLosFormatos) { p.todosLosFormatos = it }
        FilaSi("amigos", AioIconos.i057, "Amigos que lo tienen en cada portada", "Fotos de perfil en la esquina inferior derecha", p.amigosEnPortada) { p.amigosEnPortada = it }
        FilaSi("iconoTienda", AioIconos.i058, "Ícono de la tienda en la esquina", "Arriba a la derecha de cada portada", p.iconoTienda) { p.iconoTienda = it }
        FilaSi("buscarPortadas", AioIconos.i021, "Buscar portadas que falten", "Para juegos y apps agregados a mano", p.buscarPortadas) { p.buscarPortadas = it }
    }
    Grupo("Biblioteca") {
        FilaValor("filtroAbrir", AioIconos.i059, "Filtro al abrir", "Lo que ves primero en la Biblioteca", p.filtroAlAbrir.enAjustes) {
            p.filtroAlAbrir = siguiente(p.filtroAlAbrir, Mostrar.entries)
        }
        FilaValor("ordenAbrir", AioIconos.i060, "Orden al abrir", "", p.ordenAlAbrir.titulo) {
            p.ordenAlAbrir = siguiente(p.ordenAlAbrir, OrdenBiblioteca.entries)
        }
        FilaValor("horas", AioIconos.i061, "Horas jugadas", "Toma las horas de Steam, GOG y Epic; suma las de AIO", p.horas.titulo) {
            p.horas = siguiente(p.horas, HorasJugadas.entries)
        }
        FilaSi("ocultos", AioIconos.i040, "Mostrar juegos ocultos", "", p.mostrarOcultos) { p.mostrarOcultos = it }
    }
}

/**
 * Configuración › Juegos › Sonidos, música y animaciones (ilustración AjustesSonidos). [sonidoTema] y
 * [animacionJugar] son los del tema que usas (se cambian aquí o en su editor). Al final, la entrada a «Animación al
 * iniciar un juego» (las ilustraciones no dibujan desde dónde se abre).
 */
@Composable
fun PaginaSonidos(
    p: PreferenciasJuegos,
    sonidoTema: String,
    animacionJugar: String,
    carpetaSonidos: String,
    animacionInicio: String,
    acciones: AccionesAjustesJuegos = AccionesAjustesJuegos(),
) {
    Grupo("Música de fondo de cada juego") {
        FilaSi("musicaFondo", AioIconos.i002, "Música de fondo", "Suena el tema del juego enfocado en tu biblioteca", p.musicaFondo) { p.musicaFondo = it }
        FilaAjuste(AioIconos.i011, "Volumen", "", linea = true, Modifier.accion("musicaVolumen", 12.dp) { p.musicaVolumen = siguienteVolumen(p.musicaVolumen) }) {
            ValorVolumen(p.musicaVolumen)
        }
        FilaValor("fundido", AioIconos.i064, "Fundido al cambiar de juego", "Una canción se desvanece y entra la otra", "${p.fundido} s") {
            p.fundido = FundidosMusica[(FundidosMusica.indexOf(p.fundido) + 1) % FundidosMusica.size]
        }
        FilaValor("origen", AioIconos.i006, "De dónde sale", "Banda sonora oficial en YouTube Music; no se descarga", "Banda sonora oficial") {}
    }
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Se pausa sola cuando")
        FilaCss(Modifier.fillMaxWidth(), separacion = 8.dp, envolver = true) {
            Pausa("pausaMusica", "Escuchas música", p.pausaMusica) { p.pausaMusica = it }
            Pausa("pausaCine", "Ves Cine o TV", p.pausaCine) { p.pausaCine = it }
            Pausa("pausaJuego", "Abres un juego", p.pausaJuego) { p.pausaJuego = it }
        }
        Texto(
            "Tu música siempre tiene prioridad: al pausarla, la música del juego vuelve poco a poco.",
            texto(12.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp),
        )
    }
    Grupo("Sonidos al navegar") {
        FilaValor("sonidoTema", AioIconos.i065, "Sonido del tema", "Cada tema trae el suyo; puedes cambiarlo", sonidoTema, acciones.alSonidoTema)
        FilaAjuste(AioIconos.i011, "Volumen", "", linea = true, Modifier.accion("sonidosVolumen", 12.dp) { p.sonidosVolumen = siguienteVolumen(p.sonidosVolumen) }) {
            ValorVolumen(p.sonidosVolumen)
        }
        FilaValor("misSonidos", AioIconos.i066, "Mis sonidos", "Carpeta: $carpetaSonidos (.wav, .ogg)", "Abrir carpeta", acciones.alAbrirSonidos)
    }
    Grupo("Animaciones") {
        FilaSi("portadaAbrir", AioIconos.i038, "Portada al abrir un juego", "Se acerca y brilla al entrar a la página", p.portadaAlAbrir) { p.portadaAlAbrir = it }
        FilaValor("animacionJugar", AioIconos.i028, "Al pulsar Jugar", "Despegue · Destello · Zoom · Ninguna", animacionJugar, acciones.alAnimacionJugar)
        FilaSi("favorito", AioIconos.i067, "Al marcar favorito", "Corazón con chispas", p.favoritoChispas) { p.favoritoChispas = it }
        FilaValor("transiciones", AioIconos.i056, "Transiciones entre páginas", "Banda sonora baja desde arriba a Música", p.transiciones.titulo) {
            p.transiciones = siguiente(p.transiciones, Transiciones.entries)
        }
        FilaSi("reducir", AioIconos.i020, "Reducir animaciones sin cargador", "Ahorra batería y procesador", p.reducirSinCargador) { p.reducirSinCargador = it }
        FilaValor("animacionInicio", AioIconos.i055, "Animación al iniciar un juego", "Se reproduce al presionar Start", animacionInicio, acciones.alAnimacionInicio)
    }
}

/** Una de «Se pausa sola cuando»: interruptor y texto en una pastilla (relleno 8 12, radio 12, #141821). */
@Composable
private fun Pausa(clave: String, t: String, valor: Boolean, cambiar: (Boolean) -> Unit) {
    FilaCss(
        Modifier.accion(clave, 12.dp) { cambiar(!valor) }.clip(RoundedCornerShape(12.dp)).background(AioColores.Tarjeta)
            .padding(vertical = 8.dp, horizontal = 12.dp),
        separacion = 8.dp,
    ) {
        Interruptor(valor)
        Texto(t, texto(12.sp), sinCorte = true)
    }
}
