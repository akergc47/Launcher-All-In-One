package com.aio.temas

import androidx.compose.runtime.Immutable

/**
 * Los 13 temas de AIO (diseno/ilustraciones/TemasJuegos.dc.html y TemasMas.dc.html). Cada tema cambia el Inicio
 * general y el inicio de Juegos; en «Ajustes de cada tema» se elige dónde se aplica y algunos detalles, que se
 * guardan por tema.
 */
enum class IdTema(val nombre: String, val inspirado: String, val etiquetas: List<String>) {
    Aurora("Aurora", "Inspirado en PlayStation 5", listOf("Íconos cuadrados arriba", "Fondo grande del juego", "Letra delgada", "Sonido: tono suave")),
    Verde("Verde", "Inspirado en Xbox Series", listOf("Mosaicos horizontales", "Esquinas casi rectas", "Fila de fijados", "Sonido: clic seco")),
    Toque("Toque", "Inspirado en Nintendo Switch", listOf("Mosaicos cuadrados grandes", "Tema claro u oscuro", "Íconos redondos abajo", "Sonido: clic de juguete")),
    GranPantalla("Gran Pantalla", "Inspirado en Steam Big Picture", listOf("Portadas horizontales", "Pestañas de texto", "Fondo difuminado", "Sonido: deslizamiento")),
    SoloLogo("Solo logo", "Minimalista", listOf("Solo el logo", "Fondo difuminado", "Puntos de posición", "Sonido: ninguno")),
    Vitrina("Vitrina vertical", "Clásico", listOf("Portadas verticales arriba", "Esquinas rectas", "Fondo con o sin difuminado", "Sonido: clic suave")),
    BibliotecaEscritorio("Biblioteca de escritorio", "Mismo acomodo que la biblioteca de Steam", listOf("Lista a la izquierda", "Banner grande", "Botón Jugar verde", "Sonido: clic suave")),
    LateralOscuro("Lateral oscuro", "Mismo acomodo que Hydra", listOf("Menú lateral", "Catálogo con banner", "Muy oscuro y plano", "Sonido: ninguno")),
    OlaAzul("Ola azul", "Inspirado en PlayStation 4", listOf("Fila de cuadros", "El elegido crece", "Fondo azul con ondas", "Sonido: campanita")),
    SesentaYCuatro("Sesenta y cuatro", "Inspirado en Nintendo 64", listOf("Cartuchos de colores", "Letras gruesas", "Fondo de cuadros", "Sonido: retro 8-bit")),
    Cubo("Cubo", "Inspirado en GameCube", listOf("Cubo que gira", "Menú en cruz", "Discos abajo", "Sonido: burbuja")),
    Canales("Canales", "Inspirado en Wii", listOf("Cuadrícula de canales", "Tema claro", "Reloj grande abajo", "Sonido: tintineo")),
    Cuchillas("Cuchillas", "Inspirado en Xbox 360", listOf("Pestañas tipo navaja", "Verde y blanco", "Menú de lista", "Sonido: zumbido corto")),
    ;

    companion object {
        /** Los 6 de «Temas de AIO». */
        val Principales = listOf(Aurora, Verde, Toque, GranPantalla, SoloLogo, Vitrina)

        /** Los 7 de «Más temas». */
        val Mas = listOf(BibliotecaEscritorio, LateralOscuro, OlaAzul, SesentaYCuatro, Cubo, Canales, Cuchillas)
    }
}

/** «Se aplica en»: dónde cambia el tema. */
enum class AplicaEn(val etiqueta: String) { InicioYJuegos("Inicio y Juegos"), SoloInicio("Solo Inicio"), SoloJuegos("Solo Juegos") }

/** Opciones rápidas de «Ajustes de cada tema» (las mismas que el editor ajusta con más detalle). */
enum class FormaPortadas(val etiqueta: String) { Verticales("Verticales"), Horizontales("Horizontales"), Cuadradas("Cuadradas") }

enum class Esquinas(val etiqueta: String) { Redondeadas("Redondeadas"), Rectas("Rectas") }

enum class FondoTema(val etiqueta: String) { Grande("Grande"), Difuminado("Difuminado"), SoloLogo("Solo logo"), ColorLiso("Color liso") }

enum class SonidosTema(val etiqueta: String) { DelTema("Del tema"), MisArchivos("Mis archivos"), Apagados("Apagados") }

/**
 * Lo que se guarda por tema en «Ajustes de cada tema». Lo que es null usa lo que trae el tema (por eso en la
 * ilustración solo «Inicio y Juegos» sale marcado: lo demás está como viene en el tema).
 */
@Immutable
data class AjustesDeTema(
    val aplicaEn: AplicaEn = AplicaEn.InicioYJuegos,
    val portadas: FormaPortadas? = null,
    val esquinas: Esquinas? = null,
    val fondo: FondoTema? = null,
    val sonidos: SonidosTema? = null,
)
