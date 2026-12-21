package com.aio.configuracion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.datos.Tienda
import com.aio.entrada.accion
import com.aio.juegos.PreferenciasJuegos
import com.aio.ui.AioColores
import com.aio.ui.AioIconos
import com.aio.ui.CajaCss
import com.aio.ui.GlifosBotones
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.Texto
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.tarjeta
import com.aio.ui.texto

/*
 * Páginas sin ilustración propia (Juegos › Tiendas, Mientras juegas, Horas y calificaciones; Controles y atajos ›
 * Menú rápido). Usan las mismas filas que «Biblioteca y portadas»; las tiendas, las del paso de tiendas del primer
 * inicio (PrimerInicioTiendas). Solo traen ajustes que ya funcionan.
 */

/** Una tienda en «Tiendas». [origen]: el nombre de su GameSource. [instalada]: se encontró en esta PC. */
data class InfoTienda(
    val origen: String,
    val tienda: Tienda,
    val nombre: String,
    val explicacion: String,
    val juegos: Int,
    val instalada: Boolean,
)

/** Lo que estas páginas no resuelven solas. */
class AccionesMasJuegos(
    val alBuscarAhora: () -> Unit = {},
    /** Empieza a esperar el atajo nuevo de Lossless Scaling. */
    val alCambiarAtajo: () -> Unit = {},
    /** Elegir LosslessScaling.exe (o su carpeta) en el explorador. */
    val alBuscarLossless: () -> Unit = {},
    /** Volver a la detección automática (borra la ruta puesta a mano). */
    val alQuitarRutaLossless: () -> Unit = {},
    val alCambiarPrioridad: (Boolean) -> Unit = {},
)

/**
 * Una tienda como en el paso 5 del primer inicio: insignia de 38 (radio 10) con su color, nombre (700) y explicación,
 * cuántos juegos (verde, 600) o «No instalado» (#9AA3B5) y el interruptor. Relleno 11 × 14, separación 14.
 */
@Composable
private fun FilaTienda(t: InfoTienda, encendida: Boolean, cambiar: (Boolean) -> Unit) {
    FilaCss(
        Modifier.fillMaxWidth().accion("tienda:${t.origen}", 12.dp) { cambiar(!encendida) }.clip(RoundedCornerShape(12.dp)).lineaAbajo()
            .padding(vertical = 11.dp, horizontal = 14.dp),
        separacion = 14.dp,
    ) {
        CajaCss(
            Modifier.flexCss(encoger = 0f).size(38.dp).clip(RoundedCornerShape(10.dp)).background(t.tienda.color),
            alineacion = Alignment.Center,
        ) {
            Texto(t.tienda.insignia, texto(11.sp, FontWeight.ExtraBold), sinCorte = true)
        }
        ColumnaCss(Modifier.pesoCss(), separacion = 2.dp) {
            Texto(t.nombre, texto(14.sp, FontWeight.Bold))
            if (t.explicacion.isNotEmpty()) Texto(t.explicacion, texto(12.sp, color = AioColores.Apagado))
        }
        if (t.instalada || t.juegos > 0) {
            Texto("${t.juegos} ${if (t.juegos == 1) "juego" else "juegos"}", texto(12.sp, FontWeight.SemiBold, AioColores.Verde), sinCorte = true)
        } else {
            Texto("No instalado", texto(12.sp, FontWeight.SemiBold, AioColores.Apagado), sinCorte = true)
        }
        Interruptor(encendida)
    }
}

/**
 * Juegos › Tiendas: qué tiendas se buscan y se ven (una apagada no se busca y sus juegos se esconden) y cuándo buscar.
 * [busqueda]: «Buscando en Steam…» mientras busca.
 */
@Composable
fun PaginaTiendas(
    p: PreferenciasJuegos,
    tiendas: List<InfoTienda>,
    busqueda: String?,
    acciones: AccionesMasJuegos = AccionesMasJuegos(),
) {
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Tiendas")
        ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(4.dp)) {
            tiendas.forEach { t ->
                FilaTienda(t, t.origen !in p.tiendasApagadas) { si ->
                    p.tiendasApagadas = if (si) p.tiendasApagadas - t.origen else p.tiendasApagadas + t.origen
                }
            }
        }
        Texto(
            "Una tienda apagada no se busca y sus juegos no salen en la Biblioteca ni en el Inicio; sus horas se guardan.",
            texto(12.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp),
        )
    }
    Grupo("Búsqueda") {
        FilaSi("buscarAlIniciar", AioIconos.Sincronizar, "Buscar juegos nuevos al iniciar", "Unos segundos después de abrir AIO", p.buscarAlIniciar) {
            p.buscarAlIniciar = it
        }
        FilaSi("appsComoJuegos", AioIconos.Cuadricula, "Agregar mis apps como juegos", "Programas instalados que parecen juegos y no son de una tienda", p.appsComoJuegos) {
            p.appsComoJuegos = it
        }
        FilaValor("buscarAhora", AioIconos.Buscar, "Buscar ahora", busqueda ?: "En todas las tiendas encendidas", if (busqueda != null) "Buscando…" else "Buscar") {
            if (busqueda == null) acciones.alBuscarAhora()
        }
    }
    Nota("Tu cuenta de Steam (juegos no instalados y amigos) y las portadas de SteamGridDB usan claves gratis: se ponen en Cuentas y claves.")
}

/**
 * Controles y atajos › Menú rápido: la combinación que lo abre, si se abre encima de los juegos y sus accesos (se editan en el propio menú).
 */
@Composable
fun PaginaMenuRapido(
    p: PreferenciasJuegos,
    /** Cuántos accesos tiene el menú ahora. */
    accesos: Int = 14,
    alEditarAccesos: () -> Unit = {},
    alRestablecer: () -> Unit = {},
    /** La combinación del control que abre (y cierra) el menú rápido, y el cambio a la siguiente. */
    combinacion: com.aio.entrada.CombinacionMenuRapido = com.aio.entrada.CombinacionMenuRapido.VistaMenu,
    alCambiarCombinacion: () -> Unit = {},
) {
    Grupo("Menú rápido") {
        FilaValor(
            "combinacionMenuRapido", AioIconos.Teclado, "Combinación para abrirlo",
            combinacion.explicacion + " Alt + Q en el teclado siempre lo abre. Se escucha también con un juego al frente: elige una que tu juego no use.",
            GlifosBotones.combinacion(combinacion, GlifosBotones.Local.current), alCambiarCombinacion,
        )
        FilaSi(
            "menuSobreJuegos", AioIconos.Juegos, "Abrirlo encima de los juegos",
            "Con un juego al frente se abre a la derecha, sin salir del juego (en pantalla completa exclusiva Windows puede taparlo)",
            p.menuSobreJuegos,
        ) { p.menuSobreJuegos = it }
        FilaValor(
            "editarAccesos", AioIconos.Cuadricula, "Accesos del menú",
            "$accesos accesos. También se editan manteniendo A en el menú: mover, quitar y agregar",
            "Editar", alEditarAccesos,
        )
        FilaValor("restablecerAccesos", AioIconos.Deshacer, "Restablecer los accesos", "Los de fábrica, en su orden", "Restablecer", alRestablecer)
    }
}

/**
 * Juegos › Mientras juegas: AIO se aparta mientras juegas, el atajo que manda a Lossless Scaling (también lo usa Cine) y,
 * en Avanzado, la ruta de Lossless Scaling si AIO no lo encuentra solo y la prioridad baja de AIO.
 * [atajo]: «Ctrl+Alt+S»; [capturando]: esperando el atajo nuevo.
 */
@Composable
fun PaginaMientrasJuegas(
    p: PreferenciasJuegos, atajo: String, capturando: Boolean, prioridadBaja: Boolean, acciones: AccionesMasJuegos = AccionesMasJuegos(),
    /** Lo que dice la detección de Lossless Scaling («Encontrado: …» o dónde se buscó). */
    deteccionLossless: String = "Se busca solo en tus bibliotecas de Steam y en Archivos de programa",
) {
    Grupo("Al abrir un juego desde AIO") {
        FilaSi("minimizar", AioIconos.Menos, "Minimizar AIO", "Deja el procesador y la tarjeta de video al juego", p.minimizarAlJugar) {
            p.minimizarAlJugar = it
        }
        FilaSi("volver", AioIconos.Inicio, "Volver a AIO al cerrar el juego", "Cuando ya no queda ningún juego abierto", p.volverAlSalir) {
            p.volverAlSalir = it
        }
    }
    Grupo("Lossless Scaling") {
        FilaValor(
            "atajoLossless", AioIconos.Teclado, "Atajo de Lossless Scaling",
            if (capturando) "Presiona la combinación · Esc cancela · Retroceso vuelve a Ctrl+Alt+S"
            else "El mismo que tienes en Lossless Scaling; AIO lo manda a los juegos y a Cine",
            if (capturando) "Presiona el atajo…" else atajo,
            acciones.alCambiarAtajo,
        )
    }
    Grupo("Avanzado") {
        FilaValor(
            "rutaLossless", AioIconos.Carpeta, "Ruta de Lossless Scaling",
            if (p.rutaLossless.isBlank()) deteccionLossless else "${p.rutaLossless} · $deteccionLossless",
            "Buscar", acciones.alBuscarLossless,
        )
        if (p.rutaLossless.isNotBlank()) {
            FilaValor(
                "quitarRutaLossless", AioIconos.Deshacer, "Usar la detección automática", "Olvida la ruta de arriba y lo busca solo",
                "Quitar", acciones.alQuitarRutaLossless,
            )
        }
        FilaSi(
            "prioridadBaja", AioIconos.Velocimetro, "Prioridad baja de AIO", "Mientras hay un juego abierto, Windows le da el procesador primero al juego",
            prioridadBaja, acciones.alCambiarPrioridad,
        )
    }
}

/**
 * Juegos › Horas y calificaciones: de dónde salen las horas jugadas, si AIO cuenta las suyas y de dónde salen las
 * calificaciones y la duración de cada juego.
 */
@Composable
fun PaginaHorasCalificaciones(p: PreferenciasJuegos) {
    Grupo("Horas jugadas") {
        FilaValor("horas", AioIconos.i061, "De dónde salen", "Toma las horas de Steam, GOG y Epic; suma las de AIO", p.horas.titulo) {
            p.horas = siguiente(p.horas, com.aio.juegos.HorasJugadas.entries)
        }
        FilaSi("contarHoras", AioIconos.Reloj, "Contar horas al jugar desde AIO", "Cada sesión se guarda para Estadísticas", p.contarHoras) {
            p.contarHoras = it
        }
    }
    Grupo("Calificaciones") {
        FilaSi(
            "calificaciones", AioIconos.Estrella, "Traer calificaciones de la comunidad", "Reseñas de Steam y estrellas de GOG, poco a poco",
            p.calificacionesComunidad,
        ) { p.calificacionesComunidad = it }
        FilaSi("cuantoDura", AioIconos.Libro, "Cuánto dura cada juego", "Historia, extras y 100 % (HowLongToBeat)", p.cuantoDura) {
            p.cuantoDura = it
        }
    }
    Nota("La calificación de la crítica (OpenCritic) sale en cada juego si pones su clave gratis en Cuentas y claves.")
}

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
