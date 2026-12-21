package com.aio.juegos

import androidx.compose.runtime.Composable
import com.aio.entrada.accion
import java.time.LocalDate

/**
 * Panel de filtros de Descubrir: plano, a la derecha, sin vidrio, brillos ni animaciones (aparece y desaparece al
 * momento) y con chips que se marcan al elegirlos. Los que dependen de Steam lo dicen. El orden no va aquí: tiene su
 * propio menú (botón «Orden»). [fuentesDisponibles]: los nombres de tus fuentes; [total]: cuántos juegos hay con lo elegido.
 */
@Composable
fun PanelFiltrosDescubrir(
    estado: EstadoDescubrir,
    fuentesDisponibles: List<String>,
    total: Int,
    alCerrar: () -> Unit,
    hoy: LocalDate = LocalDate.now(),
) {
    PanelPlano("Filtros", total, alQuitar = { estado.quitarFiltros() }, alCerrar = alCerrar) {
        if (fuentesDisponibles.isNotEmpty()) GrupoPlano("Fuentes") {
            fuentesDisponibles.forEach { f -> ChipPlano("fuente:$f", f, f in estado.fuentes) { estado.fuentes = estado.fuentes.alternar(f) } }
        }
        GrupoPlano("Peso") {
            PesoJuego.entries.forEach { x -> ChipPlano("peso:${x.name}", x.titulo, x in estado.pesos) { estado.pesos = estado.pesos.alternar(x) } }
        }
        GrupoPlano("Categoría", nota = "datos de Steam") {
            GeneroJuego.entries.forEach { x -> ChipPlano("genero:${x.name}", x.titulo, x in estado.generos) { estado.generos = estado.generos.alternar(x) } }
        }
        GrupoPlano("Tipo de juego", nota = "datos de Steam") {
            TipoJuego.entries.forEach { x -> ChipPlano("tipo:${x.name}", x.titulo, x in estado.tipos) { estado.tipos = estado.tipos.alternar(x) } }
        }
        GrupoPlano("Lanzamiento", nota = "datos de Steam") {
            LanzamientoJuego.entries.forEach { x ->
                ChipPlano("lanz:${x.name}", x.titulo(hoy), x in estado.lanzamientos) { estado.lanzamientos = estado.lanzamientos.alternar(x) }
            }
        }
        GrupoPlano("Precio (MXN)", nota = "Steam, GOG, Fanatical y Humble") {
            PrecioJuego.entries.forEach { x -> ChipPlano("precio:${x.name}", x.titulo, x in estado.precios) { estado.precios = estado.precios.alternar(x) } }
        }
        GrupoPlano("Calificación", nota = "datos de Steam") {
            CalificacionDescubrir.entries.forEach { x ->
                ChipPlano("calif:${x.name}", x.titulo, x in estado.calificaciones) { estado.calificaciones = estado.calificaciones.alternar(x) }
            }
        }
    }
}
