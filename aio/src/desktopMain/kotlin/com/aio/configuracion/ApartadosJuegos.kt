package com.aio.configuracion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.aio.cine.FilaBoton
import com.aio.cine.GrupoCineAjustes
import com.aio.datos.Tienda
import com.aio.juegos.HorasJugadas
import com.aio.juegos.Mostrar
import com.aio.juegos.OrdenBiblioteca
import com.aio.juegos.PreferenciasJuegos
import com.aio.juegos.TamanoPortadas

/* Juegos: biblioteca y portadas, tiendas, mientras juegas y horas y calificaciones (las fuentes, en ApartadoFuentes.kt). */

/** Tamaño de las portadas, cómo abre la Biblioteca, qué llevan las portadas y las animaciones. [animacionInicio]: el nombre de la elegida. */
fun apartadoBiblioteca(p: PreferenciasJuegos, animacionInicio: String = "", alAnimacionInicio: () -> Unit = {}) = ContenidoPagina(
    listOf(
        grupo(
            "Al abrir la Biblioteca",
            uno("tamano", "Tamaño de portadas", "Qué tan grandes se ven en la Biblioteca.", TamanoPortadas.entries, p.tamano, { it.titulo }) { p.tamano = it },
            uno("filtroAbrir", "Filtro al abrir la Biblioteca", "Lo que ves primero en la Biblioteca.", Mostrar.entries, p.filtroAlAbrir, { it.titulo }) { p.filtroAlAbrir = it },
            uno("ordenAbrir", "Orden al abrir la Biblioteca", "Cómo se acomodan tus juegos al entrar.", OrdenBiblioteca.entries, p.ordenAlAbrir, { it.titulo }) { p.ordenAlAbrir = it },
            si("ocultos", "Mostrar juegos ocultos", "Los que escondiste vuelven a salir en la Biblioteca.", p.mostrarOcultos) { p.mostrarOcultos = it },
        ),
        grupo(
            "Portadas",
            si("animadas", "Descargar portadas animadas", "WebP animado ligero (≈ 1–3 MB), sin pixeles.", p.portadasAnimadas) { p.portadasAnimadas = it },
            si("animadasFicha", "Portada animada al iniciar un juego", "También se mueve en la animación que sale al darle Jugar.", p.animadasEnFicha) { p.animadasEnFicha = it },
            si("iconoTienda", "Ícono de la tienda en la portada", "Arriba a la derecha de cada portada.", p.iconoTienda) { p.iconoTienda = it },
            si("amigos", "Amigos que tienen el juego", "Sus fotos de perfil en la esquina inferior derecha de cada portada.", p.amigosEnPortada) { p.amigosEnPortada = it },
            si("formatos", "Bajar todos los formatos de portada", "Vertical, horizontal, cuadrada, fondo, logo e ícono: así se ven bien en cualquier pantalla.", p.todosLosFormatos) { p.todosLosFormatos = it },
            si("buscarPortadas", "Buscar portadas que falten", "Para juegos y apps agregados a mano.", p.buscarPortadas) { p.buscarPortadas = it },
        ),
        grupo(
            "Animaciones",
            si("portadaAbrir", "Entrada al abrir un juego", "La página del juego aparece con una entrada suave.", p.portadaAlAbrir) { p.portadaAlAbrir = it },
            si("favorito", "Chispas al marcar favorito", "Un corazón con chispas.", p.favoritoChispas) { p.favoritoChispas = it },
            boton("animacionInicio", "Animación al iniciar un juego", "Se ve al darle Jugar, con su sonido. Se abre la página para verlas y elegir.", animacionInicio.ifEmpty { "Elegir…" }, hacer = alAnimacionInicio),
        ),
    ),
    vistas = mapOf("tamano" to { i -> VistaTamanos(i ?: p.tamano.ordinal) }),
)

@Composable
private fun VistaTamanos(elegido: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(20.n), verticalAlignment = Alignment.Bottom) {
        listOf(44 to 62, 60 to 84, 78 to 108, 94 to 130).forEachIndexed { i, (w, h) ->
            Box(Modifier.size(w.n, h.n).clip(RoundedCornerShape(8.n)).background(if (i == elegido) ColoresAjustes.acento else Color(0xFF2E3446)))
        }
    }
}

/** Una tienda. [origen]: el nombre de su GameSource. [instalada]: se encontró en esta PC. */
data class InfoTienda(val origen: String, val tienda: Tienda, val nombre: String, val explicacion: String, val juegos: Int, val instalada: Boolean)

/** Qué tiendas se buscan y se ven, y cuándo buscar. [busqueda]: «Buscando en Steam…» mientras busca. */
fun apartadoTiendas(p: PreferenciasJuegos, tiendas: List<InfoTienda>, busqueda: String?, alBuscarAhora: () -> Unit = {}) = ContenidoPagina(
    listOf(
        GrupoCineAjustes(
            "Tiendas que se buscan",
            tiendas.map { t ->
                val cuantos = if (t.instalada || t.juegos > 0) "${t.juegos} ${if (t.juegos == 1) "juego" else "juegos"}" else "No instalada"
                si("tienda:${t.origen}", t.nombre, listOf(cuantos, t.explicacion).filter { it.isNotEmpty() }.joinToString(" · "), t.origen !in p.tiendasApagadas) { on ->
                    p.tiendasApagadas = if (on) p.tiendasApagadas - t.origen else p.tiendasApagadas + t.origen
                }
            },
            "Una tienda apagada no se busca y sus juegos no salen en la Biblioteca ni en el Inicio; sus horas se guardan.",
        ),
        grupo(
            "Búsqueda de juegos",
            si("buscarAlIniciar", "Buscar juegos nuevos al abrir AIO", "Unos segundos después de abrir AIO.", p.buscarAlIniciar) { p.buscarAlIniciar = it },
            si("appsComoJuegos", "Agregar mis apps como juegos", "Programas instalados que parecen juegos y no son de una tienda.", p.appsComoJuegos) { p.appsComoJuegos = it },
            boton("buscarAhora", "Buscar juegos ahora", busqueda ?: "En todas las tiendas encendidas.", if (busqueda != null) "Buscando…" else "Buscar") { if (busqueda == null) alBuscarAhora() },
            nota = "Tu cuenta de Steam (juegos no instalados y amigos) y las portadas de SteamGridDB usan claves gratis: se ponen en Cuentas.",
        ),
    ),
)

/** Lo que «Mientras juegas» no resuelve solo. */
class AccionesAlJugar(
    /** Empieza a esperar el atajo nuevo de Lossless Scaling. */
    val alCambiarAtajo: () -> Unit = {},
    /** Elegir LosslessScaling.exe (o su carpeta) en el explorador. */
    val alBuscarLossless: () -> Unit = {},
    /** Volver a la detección automática (borra la ruta puesta a mano). */
    val alQuitarRutaLossless: () -> Unit = {},
    val alCambiarPrioridad: (Boolean) -> Unit = {},
)

/** La fila del atajo de Lossless Scaling (la misma preferencia la usan Juegos y Cine). */
internal fun filaAtajoLossless(clave: String, titulo: String, atajo: String, capturando: Boolean, alCambiar: () -> Unit): FilaBoton = boton(
    clave, titulo,
    if (capturando) "Presiona la combinación en el teclado. Esc cancela y Retroceso vuelve a Ctrl+Alt+S."
    else "El mismo que tienes en Lossless Scaling; AIO lo manda a los juegos y a Cine.",
    if (capturando) "Presiona el atajo…" else atajo, hacer = alCambiar,
)

/**
 * AIO se aparta mientras juegas, el atajo que manda a Lossless Scaling, su ruta si AIO no lo encuentra solo y la prioridad baja.
 * [atajo]: «Ctrl+Alt+S»; [capturando]: esperando el atajo nuevo; [deteccion]: lo que dice la búsqueda de Lossless Scaling.
 */
fun apartadoAlJugar(
    p: PreferenciasJuegos, atajo: String, capturando: Boolean, prioridadBaja: Boolean, a: AccionesAlJugar = AccionesAlJugar(),
    deteccion: String = "Se busca solo en tus bibliotecas de Steam y en Archivos de programa",
) = ContenidoPagina(
    listOf(
        grupo(
            "Al abrir un juego desde AIO",
            si("minimizar", "Minimizar AIO al jugar", "Deja el procesador y la tarjeta de video al juego.", p.minimizarAlJugar) { p.minimizarAlJugar = it },
            si("volver", "Volver a AIO al cerrar el juego", "Cuando ya no queda ningún juego abierto.", p.volverAlSalir) { p.volverAlSalir = it },
            si("prioridadBaja", "Prioridad baja de AIO", "Mientras hay un juego abierto, Windows le da el procesador primero al juego.", prioridadBaja, cambiar = a.alCambiarPrioridad),
        ),
        grupo(
            "Lossless Scaling",
            filaAtajoLossless("atajoLossless", "Atajo de Lossless Scaling", atajo, capturando, a.alCambiarAtajo),
            boton("rutaLossless", "Ruta de Lossless Scaling", if (p.rutaLossless.isBlank()) deteccion else "${p.rutaLossless} · $deteccion", "Buscar…", hacer = a.alBuscarLossless),
            if (p.rutaLossless.isNotBlank()) boton("quitarRutaLossless", "Detectar Lossless Scaling solo", "Olvida la ruta de arriba y lo busca solo.", "Quitar ruta", hacer = a.alQuitarRutaLossless) else null,
        ),
    ),
)

/** De dónde salen las horas jugadas, si AIO cuenta las suyas y de dónde salen las calificaciones y la duración. */
fun apartadoHoras(p: PreferenciasJuegos) = ContenidoPagina(
    listOf(
        grupo(
            "Horas y calificaciones",
            uno("horas", "De dónde salen las horas jugadas", "Toma las horas de Steam, GOG y Epic; suma las de AIO.", HorasJugadas.entries, p.horas, { it.titulo }) { p.horas = it },
            si("contarHoras", "Contar horas al jugar desde AIO", "Cada sesión se guarda para Estadísticas.", p.contarHoras) { p.contarHoras = it },
            si("calificaciones", "Calificaciones de la comunidad", "Reseñas de Steam y estrellas de GOG, poco a poco.", p.calificacionesComunidad) { p.calificacionesComunidad = it },
            si("cuantoDura", "Cuánto dura cada juego", "Historia, extras y 100 % (HowLongToBeat).", p.cuantoDura) { p.cuantoDura = it },
            nota = "La calificación de la crítica (OpenCritic) sale en cada juego si pones su clave gratis en Cuentas.",
        ),
    ),
)

/**
 * El atajo de una tecla con sus modificadores, como lo entiende AIO al mandarlo («ctrl+alt+s»). [codigo]: el VK de
 * Java. Letras y números necesitan Ctrl, Alt o Win (para no confundirse con escribir); F1–F24 pueden ir solas. null: aún
 * no es un atajo (solo modificadores) o es una tecla que AIO no sabe mandar.
 */
fun combinacionDe(ctrl: Boolean, alt: Boolean, shift: Boolean, win: Boolean, codigo: Int): String? {
    val tecla = when (codigo) {
        in java.awt.event.KeyEvent.VK_A..java.awt.event.KeyEvent.VK_Z -> ('a' + (codigo - java.awt.event.KeyEvent.VK_A)).toString()
        in java.awt.event.KeyEvent.VK_0..java.awt.event.KeyEvent.VK_9 -> ('0' + (codigo - java.awt.event.KeyEvent.VK_0)).toString()
        in java.awt.event.KeyEvent.VK_F1..java.awt.event.KeyEvent.VK_F12 -> "f${codigo - java.awt.event.KeyEvent.VK_F1 + 1}"
        in java.awt.event.KeyEvent.VK_F13..java.awt.event.KeyEvent.VK_F24 -> "f${codigo - java.awt.event.KeyEvent.VK_F13 + 13}"
        else -> return null
    }
    val modificadores = listOfNotNull("ctrl".takeIf { ctrl }, "alt".takeIf { alt }, "shift".takeIf { shift }, "win".takeIf { win })
    if (!tecla.startsWith("f") && modificadores.none { it != "shift" }) return null
    return (modificadores + tecla).joinToString("+")
}
