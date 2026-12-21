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
import com.aio.juegos.Mostrar
import com.aio.juegos.OrdenBiblioteca
import com.aio.juegos.PreferenciasJuegos
import com.aio.juegos.TamanoPortadas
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

/** Lo que una página de ajustes no resuelve sola (abrir la carpeta de sonidos, la página de animaciones). */
class AccionesAjustesJuegos(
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
internal fun ValorVolumen(v: Int) {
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
 * Juegos › Biblioteca y portadas (ilustración AjustesJuegos): tamaño de las portadas, cómo abre la Biblioteca, qué
 * llevan las portadas, las animaciones al abrir, marcar favorito e iniciar un juego, y abajo lo avanzado.
 * [animacionInicio]: el nombre de la animación elegida.
 */
@Composable
fun PaginaBibliotecaPortadas(p: PreferenciasJuegos, animacionInicio: String = "", acciones: AccionesAjustesJuegos = AccionesAjustesJuegos()) {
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
    Grupo("Al abrir la Biblioteca") {
        FilaValor("filtroAbrir", AioIconos.i059, "Filtro al abrir", "Lo que ves primero en la Biblioteca", p.filtroAlAbrir.enAjustes) {
            p.filtroAlAbrir = siguiente(p.filtroAlAbrir, Mostrar.entries)
        }
        FilaValor("ordenAbrir", AioIconos.i060, "Orden al abrir", "", p.ordenAlAbrir.titulo) {
            p.ordenAlAbrir = siguiente(p.ordenAlAbrir, OrdenBiblioteca.entries)
        }
        FilaSi("ocultos", AioIconos.i040, "Mostrar juegos ocultos", "", p.mostrarOcultos) { p.mostrarOcultos = it }
    }
    Grupo("Portadas") {
        FilaSi("animadas", AioIconos.i055, "Descargar portadas animadas", "WebP animado ligero (≈ 1–3 MB), sin pixeles", p.portadasAnimadas) { p.portadasAnimadas = it }
        FilaSi("animadasFicha", AioIconos.i038, "Animadas también en la página del juego", "", p.animadasEnFicha) { p.animadasEnFicha = it }
        FilaSi("iconoTienda", AioIconos.i058, "Ícono de la tienda en la esquina", "Arriba a la derecha de cada portada", p.iconoTienda) { p.iconoTienda = it }
        FilaSi("amigos", AioIconos.i057, "Amigos que lo tienen en cada portada", "Fotos de perfil en la esquina inferior derecha", p.amigosEnPortada) { p.amigosEnPortada = it }
    }
    Grupo("Animaciones") {
        FilaSi("portadaAbrir", AioIconos.i038, "Portada al abrir un juego", "Se acerca y brilla al entrar a la página", p.portadaAlAbrir) { p.portadaAlAbrir = it }
        FilaSi("favorito", AioIconos.i067, "Al marcar favorito", "Corazón con chispas", p.favoritoChispas) { p.favoritoChispas = it }
        FilaValor("animacionInicio", AioIconos.i055, "Animación al iniciar un juego", "Se ve al darle Jugar (con su sonido)", animacionInicio, acciones.alAnimacionInicio)
    }
    Grupo("Avanzado") {
        FilaSi("formatos", AioIconos.i056, "Bajar todos los formatos", "Vertical, horizontal, cuadrada, fondo, logo e ícono: así se ven bien en cualquier pantalla", p.todosLosFormatos) { p.todosLosFormatos = it }
        FilaSi("buscarPortadas", AioIconos.i021, "Buscar portadas que falten", "Para juegos y apps agregados a mano", p.buscarPortadas) { p.buscarPortadas = it }
    }
}

/**
 * Pantalla y sonido › Sonidos y movimiento: el volumen de los sonidos al navegar (de toda AIO), tus propios sonidos y
 * las transiciones entre páginas (ilustración AjustesSonidos, sin lo que se quitó).
 */
@Composable
fun PaginaSonidosMovimiento(
    p: PreferenciasJuegos,
    carpetaSonidos: String,
    acciones: AccionesAjustesJuegos = AccionesAjustesJuegos(),
) {
    Grupo("Sonidos al navegar") {
        FilaAjuste(AioIconos.i011, "Volumen", "En 0 % AIO no suena al moverte", linea = true, Modifier.accion("sonidosVolumen", 12.dp) { p.sonidosVolumen = siguienteVolumen(p.sonidosVolumen) }) {
            ValorVolumen(p.sonidosVolumen)
        }
        FilaValor("misSonidos", AioIconos.i066, "Mis sonidos", "Con mover, elegir y atras (.wav u .ogg) en $carpetaSonidos cambian los sonidos de AIO", "Abrir carpeta", acciones.alAbrirSonidos)
    }
    Grupo("Movimiento") {
        FilaValor("transiciones", AioIconos.i056, "Transiciones entre páginas", "Completas, sencillas o ninguna", p.transiciones.titulo) {
            p.transiciones = siguiente(p.transiciones, com.aio.juegos.Transiciones.entries)
        }
    }
    Grupo("Avanzado") {
        FilaSi("reducir", AioIconos.i020, "Reducir animaciones sin cargador", "Ahorra batería y procesador cuando la PC no está cargando", p.reducirSinCargador) { p.reducirSinCargador = it }
    }
}
