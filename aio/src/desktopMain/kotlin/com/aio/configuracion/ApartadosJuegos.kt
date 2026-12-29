package com.aio.configuracion

import androidx.compose.foundation.layout.size
import com.aio.cine.FilaBoton
import com.aio.datos.Tienda
import com.aio.juegos.HorasJugadas
import com.aio.juegos.Mostrar
import com.aio.juegos.PreferenciasJuegos

/* Juegos: biblioteca, tiendas y mientras juegas (las fuentes, en ApartadoFuentes.kt). */

/** Qué juegos se ven, qué llevan las portadas y de dónde salen las horas y las calificaciones. [animacionInicio]: el nombre de la elegida. */
fun apartadoBiblioteca(p: PreferenciasJuegos, animacionInicio: String = "", alAnimacionInicio: () -> Unit = {}) = ContenidoPagina(
    listOf(
        grupo(
            "Tus juegos",
            si("ocultos", "Mostrar juegos ocultos", "Los que escondiste vuelven a salir en Juegos.", p.mostrarOcultos) { p.mostrarOcultos = it },
        ),
        grupo(
            "Portadas",
            si("animadas", "Portadas animadas", "Se descargan ligeras (≈ 1–3 MB) y también se mueven al darle Jugar.", p.portadasAnimadas) { p.portadasAnimadas = it },
            si("iconoTienda", "Ícono de la tienda en la portada", "Arriba a la derecha de cada portada.", p.iconoTienda) { p.iconoTienda = it },
            si("amigos", "Amigos que tienen el juego", "Sus fotos de perfil en la esquina inferior derecha de cada portada.", p.amigosEnPortada) { p.amigosEnPortada = it },
            boton("animacionInicio", "Animación al iniciar un juego", "Se ve al darle Jugar, con su sonido. Se abre la página para verlas y elegir.", animacionInicio.ifEmpty { "Elegir…" }, hacer = alAnimacionInicio),
        ),
        grupo(
            "Horas y calificaciones",
            uno("horas", "De dónde salen las horas jugadas", "Toma las horas de Steam, GOG y Epic; suma las de AIO.", HorasJugadas.entries, p.horas, { it.titulo }) { p.horas = it },
            si("contarHoras", "Contar horas al jugar desde AIO", "Cada sesión se guarda para Estadísticas.", p.contarHoras) { p.contarHoras = it },
            si("calificaciones", "Buscar calificaciones y cuánto dura", "Reseñas de Steam, estrellas de GOG y duración de HowLongToBeat, poco a poco. La crítica (OpenCritic) usa su clave gratis, en Cuentas.", p.calificacionesComunidad || p.cuantoDura) {
                p.calificacionesComunidad = it; p.cuantoDura = it
            },
        ),
    ),
)

/** Una tienda. [origen]: el nombre de su GameSource. [instalada]: se encontró en esta PC. */
data class InfoTienda(val origen: String, val tienda: Tienda, val nombre: String, val explicacion: String, val juegos: Int, val instalada: Boolean)

/** Qué tiendas se buscan y se ven, y cuándo buscar. [busqueda]: «Buscando en Steam…» mientras busca. */
fun apartadoTiendas(p: PreferenciasJuegos, tiendas: List<InfoTienda>, busqueda: String?, alBuscarAhora: () -> Unit = {}) = ContenidoPagina(
    listOf(
        grupo(
            "Tiendas",
            com.aio.cine.FilaVarias(
                "tiendas", "Tiendas que se buscan", "Una tienda apagada no se busca y sus juegos no salen en Juegos ni en el Inicio; sus horas se guardan.",
                tiendas.map { t -> "${t.nombre} · " + if (t.instalada || t.juegos > 0) "${t.juegos} ${if (t.juegos == 1) "juego" else "juegos"}" else "No instalada" },
                tiendas.indices.filter { tiendas[it].origen !in p.tiendasApagadas }.toSet(),
                tiendas.count { it.origen !in p.tiendasApagadas }.let { n -> if (n == tiendas.size) "Todas" else "$n de ${tiendas.size}" },
            ) { i, on -> tiendas[i].origen.let { o -> p.tiendasApagadas = if (on) p.tiendasApagadas - o else p.tiendasApagadas + o } },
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

/** El atajo de Lossless Scaling: el mismo para los juegos y para Cine. */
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
            "Al abrir un juego",
            si("minimizar", "Minimizar a la bandeja y pausar AIO", "AIO se detiene por completo, también sus descargas, y le deja la memoria y el procesador al juego.", p.minimizarAlJugar) { p.minimizarAlJugar = it },
            si("pausarMusica", "Pausar la música", "Sigue sola al volver a AIO.", p.pausarMusicaAlJugar, activa = p.minimizarAlJugar) { p.pausarMusicaAlJugar = it },
            si("volver", "Volver a AIO al cerrar el juego", "Apagado, AIO se queda en la bandeja, junto al reloj, hasta que hagas clic en su ícono.", p.volverAlSalir, activa = p.minimizarAlJugar) { p.volverAlSalir = it },
            // con AIO en la bandeja la prioridad siempre es baja
            if (p.minimizarAlJugar) null else si("prioridadBaja", "Prioridad baja de AIO", "Mientras hay un juego abierto, Windows le da el procesador primero al juego.", prioridadBaja, cambiar = a.alCambiarPrioridad),
        ),
        grupo(
            "Lossless Scaling",
            filaAtajoLossless("atajoLossless", "Atajo de Lossless Scaling", atajo, capturando, a.alCambiarAtajo),
            boton("rutaLossless", "Ruta de Lossless Scaling", if (p.rutaLossless.isBlank()) deteccion else "${p.rutaLossless} · $deteccion", "Buscar…", hacer = a.alBuscarLossless),
            if (p.rutaLossless.isNotBlank()) boton("quitarRutaLossless", "Detectar Lossless Scaling solo", "Olvida la ruta de arriba y lo busca solo.", "Quitar ruta", hacer = a.alQuitarRutaLossless) else null,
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
