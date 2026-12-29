package com.aio.juegos

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.LocalMapaEnfoque
import com.aio.entrada.accion
import com.aio.entrada.verticalConDedo
import com.aio.ui.AioColores
import com.aio.ui.AioIconos
import com.aio.ui.ColumnaCss
import com.aio.ui.FilaCss
import com.aio.ui.RejillaCss
import com.aio.ui.Texto
import com.aio.ui.alAcercarse
import com.aio.ui.texto
import com.aio.ui.titulo

/** De cuántas en cuántas se ponen las portadas: las primeras llenan la pantalla o casi, así que abrirla no cuesta. */
internal const val JuegosPorTanda = 24

/** Clave de enfoque de la portada de un juego. */
fun claveJuego(j: JuegoBiblioteca) = "juego:${j.id}"

/**
 * Los que están abiertos ([abiertos], sus ids), luego los últimos que jugaste y después los últimos que se agregaron (los instalados
 * antes). Con [busqueda], solo los que se llaman así.
 */
internal fun ordenDeBiblioteca(todos: List<JuegoBiblioteca>, busqueda: String, abiertos: Set<String>): List<JuegoBiblioteca> {
    val q = busqueda.trim().lowercase()
    return todos.filter { q.isEmpty() || q in it.nombre.lowercase() }.sortedWith(
        compareByDescending<JuegoBiblioteca> { it.id in abiertos }.thenByDescending { it.ultimaVez ?: 0L }.thenByDescending { it.instalado }
            .thenByDescending { it.agregado }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.nombre },
    )
}

/**
 * Biblioteca: buscar entre todos tus juegos, agregar uno y sus portadas. [visibles] son las que ya están puestas ([ordenDeBiblioteca]); al
 * acercarse al final se piden más ([alPonerMas]). No anima nada, y las que quedan lejos de la vista sueltan su imagen.
 */
@Composable
internal fun BibliotecaJuegos(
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
    /** Cuántos se llaman como la [busqueda]. */
    hallados: Int = visibles.size,
    alAbrir: (JuegoBiblioteca) -> Unit = {},
    alAgregar: () -> Unit = {},
    alPonerMas: () -> Unit = {},
) {
    val lugar = rememberScrollState()
    val pedirMas by rememberUpdatedState(alPonerMas)
    // a menos de una pantalla del final
    LaunchedEffect(lugar) { snapshotFlow { Triple(lugar.value, lugar.maxValue, lugar.viewportSize) }.collect { (v, fin, alto) -> if (fin != Int.MAX_VALUE && alto > 0 && fin - v < alto) pedirMas() } }
    ColumnaCss(
        modifier.fillMaxWidth().verticalConDedo(lugar).padding(start = 32.dp, end = 32.dp, top = 6.dp, bottom = 32.dp),
        separacion = 16.dp,
    ) {
        FilaCss(separacion = 10.dp) {
            CampoBusqueda(busqueda, "Buscar en tus juegos", alBuscar, Modifier.width(340.dp))
            com.aio.shell.BotonPlano("Agregar juegos", Modifier.accion("agregarApp", 8.dp, alElegir = alAgregar), icono = AioIconos.Mas, alto = 36.dp)
        }
        if (aviso == null) FilaCss(separacion = 10.dp) {
            Texto(if (busqueda.isBlank()) "Todos tus juegos" else "Resultados", titulo(20.sp), sinCorte = true)
            Texto(if (busqueda.isBlank()) "$total · primero los que jugaste hace menos" else "$hallados", texto(12.sp, color = AioColores.Apagado), sinCorte = true)
        }
        if (aviso != null) Texto(aviso, texto(14.sp, color = AioColores.Apagado), Modifier.padding(top = 12.dp))
        val tamano = TamanoPortadas.Grande
        // aire para la enfocada, que crece
        RejillaCss(1, Modifier.padding(top = 6.dp), autoLlenar = tamano.ancho, separacion = 16.dp, separacionFilas = 18.dp) {
            for (j in visibles) key(j.id) { CeldaJuego(j, tamano, j.id in abiertos, conTienda, conAmigos, alAbrir) }
        }
    }
}

/** Un juego. Su enfoque se lee aquí: al moverlo no se vuelven a componer los demás. */
@Composable
private fun CeldaJuego(j: JuegoBiblioteca, tamano: TamanoPortadas, abierto: Boolean, conTienda: Boolean, conAmigos: Boolean, alAbrir: (JuegoBiblioteca) -> Unit) {
    val mapa = LocalMapaEnfoque.current
    val clave = claveJuego(j)
    val enfocada by remember(mapa, clave) { derivedStateOf { mapa?.enfocado == clave } }
    var cerca by remember { mutableStateOf(false) }
    ColumnaCss(Modifier.alAcercarse { cerca = it }, separacion = 6.dp) {
        PortadaJuego(
            if (cerca) j else j.copy(portada = null), tamano, enfocada, Modifier.accion(clave, 12.dp, anillo = false) { alAbrir(j) }, conTienda = conTienda, conAmigos = conAmigos,
        )
        if (abierto) Texto("Jugando ahora", texto(12.sp, FontWeight.Bold, AioColores.Verde), sinCorte = true)
    }
}
