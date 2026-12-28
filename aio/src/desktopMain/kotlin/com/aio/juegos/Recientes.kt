package com.aio.juegos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.accion
import com.aio.entrada.verticalConDedo
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.Boton
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.LocalAioTema
import com.aio.ui.RejillaCss
import com.aio.ui.Texto
import com.aio.ui.flexCss
import com.aio.ui.pesoCss
import com.aio.ui.texto
import com.aio.ui.titulo

/** Cuántos juegos se ven a lo más: caben en la pantalla o casi, así que abrirla no cuesta. */
internal const val JuegosEnRecientes = 24

/** Clave de enfoque de la portada de un juego. */
fun claveJuego(j: JuegoBiblioteca) = "juego:${j.id}"

/**
 * Los que están abiertos ([abiertos], sus ids), luego los últimos que jugaste y, si faltan, los últimos que se agregaron (los instalados
 * antes). Con [busqueda], los que se llaman así, de toda la biblioteca.
 */
internal fun recientes(todos: List<JuegoBiblioteca>, busqueda: String, abiertos: Set<String>): List<JuegoBiblioteca> {
    val q = busqueda.trim().lowercase()
    return todos.filter { q.isEmpty() || q in it.nombre.lowercase() }.sortedWith(
        compareByDescending<JuegoBiblioteca> { it.id in abiertos }.thenByDescending { it.ultimaVez ?: 0L }.thenByDescending { it.instalado }
            .thenByDescending { it.agregado }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.nombre },
    ).take(JuegosEnRecientes)
}

/**
 * Lo que queda en Juegos mientras se rehacen sus pantallas: buscar entre todos tus juegos, agregar uno y las portadas de [visibles]
 * ([recientes]). No anima nada y compone solo esas portadas.
 */
@Composable
internal fun JuegosRecientes(
    visibles: List<JuegoBiblioteca>,
    busqueda: String,
    alBuscar: (String) -> Unit,
    /** Cuántos tienes en total. */
    total: Int,
    abiertos: Set<String>,
    modifier: Modifier = Modifier,
    conTienda: Boolean = true,
    conAmigos: Boolean = true,
    /** En lugar de las portadas (leyendo la biblioteca, sin juegos, nada con ese nombre). */
    aviso: String? = null,
    alAbrir: (JuegoBiblioteca) -> Unit = {},
    alAgregar: () -> Unit = {},
) {
    ColumnaCss(
        modifier.fillMaxWidth().verticalConDedo(rememberScrollState()).padding(start = 32.dp, end = 32.dp, top = 6.dp, bottom = 32.dp),
        separacion = 16.dp,
    ) {
        AvisoRehaciendo()
        FilaCss(separacion = 10.dp) {
            CampoBusqueda(busqueda, "Buscar en tus juegos", alBuscar, Modifier.flexCss(crecer = 1f, base = 260.dp, minimo = 200.dp))
            Boton(Modifier.accion("agregarApp", 12.dp, alElegir = alAgregar)) {
                AioIcono(AioIconos.Mas, AioColores.Texto, 17.dp)
                Texto("Agregar juegos", texto(14.sp), sinCorte = true)
            }
        }
        if (aviso == null) FilaCss(separacion = 10.dp) {
            Texto(if (busqueda.isBlank()) "Jugados recientemente" else "Resultados", titulo(20.sp), sinCorte = true)
            Texto(if (busqueda.isBlank()) "$total en total: el Inicio los tiene todos" else "${visibles.size}${if (visibles.size == JuegosEnRecientes) " o más" else ""}", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
        if (aviso != null) Texto(aviso, texto(14.sp, color = AioColores.Apagado), Modifier.padding(top = 12.dp))
        val tamano = TamanoPortadas.Grande
        // aire para la enfocada, que crece
        RejillaCss(1, Modifier.padding(top = 6.dp), autoLlenar = tamano.ancho, separacion = 16.dp, separacionFilas = 18.dp) {
            for (j in visibles) key(j.id) { CeldaReciente(j, tamano, j.id in abiertos, conTienda, conAmigos, alAbrir) }
        }
    }
}

/** Un juego. Su enfoque se lee aquí: al moverlo no se vuelven a componer los demás. */
@Composable
private fun CeldaReciente(j: JuegoBiblioteca, tamano: TamanoPortadas, abierto: Boolean, conTienda: Boolean, conAmigos: Boolean, alAbrir: (JuegoBiblioteca) -> Unit) {
    val mapa = LocalMapaEnfoque.current
    val clave = claveJuego(j)
    val enfocada by remember(mapa, clave) { derivedStateOf { mapa?.enfocado == clave } }
    ColumnaCss(separacion = 6.dp) {
        PortadaJuego(
            j, tamano, enfocada, Modifier.accion(clave, 12.dp, anillo = false) { alAbrir(j) }, conTienda = conTienda, conAmigos = conAmigos,
        )
        if (abierto) Texto("Jugando ahora", texto(12.sp, FontWeight.Bold, AioColores.Verde), sinCorte = true)
    }
}

@Composable
private fun AvisoRehaciendo() {
    val forma = RoundedCornerShape(14.dp)
    FilaCss(
        Modifier.fillMaxWidth().clip(forma).background(AioColores.Tarjeta).border(1.dp, AioColores.BordeTarjeta, forma).padding(horizontal = 18.dp, vertical = 14.dp),
        separacion = 14.dp,
    ) {
        AioIcono(AioIconos.Info, LocalAioTema.current.acento, 22.dp)
        ColumnaCss(Modifier.pesoCss(1f), separacion = 2.dp) {
            Texto("Estamos rehaciendo la biblioteca", texto(15.sp, FontWeight.Bold))
            Texto("Biblioteca, Descubrir y Descargas volverán más rápidas. Tus juegos, horas y portadas siguen guardados.", texto(13.sp, color = AioColores.TextoSecundario))
        }
    }
}
