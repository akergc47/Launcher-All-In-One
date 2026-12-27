package com.aio.cine

import androidx.compose.ui.graphics.vector.ImageVector

/*
 * Las filas de Configuración (todas las secciones usan las mismas) y los apartados de Configuración › Cine. El motor de Cine
 * arma las suyas leyendo sus repositorios; cada acción escribe en ellos. Lo que ya se cambia en ··· del reproductor (tamaño y
 * color de los subtítulos, retardo, realzar el diálogo, cuánto salta…) no se repite aquí.
 */

/** Los apartados de Configuración › Cine, de lo que más se cambia a lo que casi nunca. */
enum class PaginaCine(val nombre: String) {
    Fuentes("Al reproducir"),
    Idiomas("Audio y subtítulos"),
    Complementos("Complementos"),
    Catalogos("Catálogos e Inicio de Cine"),
    VistaPrevia("Tráileres y avisos"),
    Servicios("Servicios conectados"),
    SesentaFps("60 FPS con Lossless Scaling"),
    Avanzado("Avanzado"),
}

/**
 * Una fila de ajustes. [clave] es única dentro de su página (es la clave del enfoque); con [activa] en false se ve
 * apagada y no responde.
 */
sealed class FilaCineAjuste {
    abstract val clave: String
    abstract val titulo: String
    abstract val explicacion: String
    open val activa: Boolean get() = true
    open val icono: ImageVector? get() = null
}

/** Sí / no. */
data class FilaInterruptor(
    override val clave: String,
    override val titulo: String,
    override val explicacion: String,
    val valor: Boolean,
    override val activa: Boolean = true,
    override val icono: ImageVector? = null,
    val cambiar: (Boolean) -> Unit,
) : FilaCineAjuste()

/** Uno de [opciones] (A abre la lista). [elegida] −1: ninguna. */
data class FilaOpciones(
    override val clave: String,
    override val titulo: String,
    override val explicacion: String,
    val opciones: List<String>,
    val elegida: Int,
    override val activa: Boolean = true,
    override val icono: ImageVector? = null,
    /** Lo que distingue a cada opción (vacía: no hace falta explicarlas). */
    val detalles: List<String> = emptyList(),
    /** La lista se abre junto a la fila, en un menú chico, y no en un panel. */
    val desplegable: Boolean = false,
    val elegir: (Int) -> Unit,
) : FilaCineAjuste()

/** Varias de [opciones] (A abre la lista y cada opción se marca o desmarca). */
data class FilaVarias(
    override val clave: String,
    override val titulo: String,
    override val explicacion: String,
    val opciones: List<String>,
    val marcadas: Set<Int>,
    /** Lo que se lee a la derecha («Todos», «3 elegidos»). */
    val resumen: String,
    override val activa: Boolean = true,
    override val icono: ImageVector? = null,
    val marcar: (Int, Boolean) -> Unit,
) : FilaCineAjuste()

/** Una acción; [boton] es lo que se lee a la derecha. Con [confirmar], pregunta antes. */
data class FilaBoton(
    override val clave: String,
    override val titulo: String,
    override val explicacion: String,
    val boton: String,
    override val activa: Boolean = true,
    override val icono: ImageVector? = null,
    val confirmar: String? = null,
    val hacer: () -> Unit,
) : FilaCineAjuste()

/** Un texto que se escribe (con teclado) y se guarda al aceptar. Con [secreto] no se muestra entero. */
data class FilaTexto(
    override val clave: String,
    override val titulo: String,
    override val explicacion: String,
    val valor: String,
    val ejemplo: String = "",
    val secreto: Boolean = false,
    override val activa: Boolean = true,
    override val icono: ImageVector? = null,
    val guardar: (String) -> Unit,
) : FilaCineAjuste()

/** Solo información ([valor] a la derecha). */
data class FilaDato(
    override val clave: String,
    override val titulo: String,
    override val explicacion: String,
    val valor: String = "",
    override val icono: ImageVector? = null,
) : FilaCineAjuste()

/** Lleva fuera de Configuración: a la página Complementos de Cine. */
data class FilaIr(
    override val clave: String,
    override val titulo: String,
    override val explicacion: String,
    override val icono: ImageVector? = null,
) : FilaCineAjuste()

/**
 * Un elemento de una lista que se enciende, se ordena y se puede renombrar (complementos, catálogos, botones del reproductor).
 * A o un clic lo encienden o apagan; lo demás está en X (o «···»).
 *
 * Con [bloque] se puede levantar y mover entre los que tienen el mismo: [alSoltar] recibe su lugar nuevo entre ellos. Con [abierta]
 * es una carpeta: las filas que le siguen con un [nivel] mayor son lo que tiene dentro, y se mueven con ella.
 */
data class FilaElemento(
    override val clave: String,
    override val titulo: String,
    override val explicacion: String,
    val encendido: Boolean,
    override val activa: Boolean = true,
    override val icono: ImageVector? = null,
    val cambiar: (Boolean) -> Unit,
    val subir: (() -> Unit)? = null,
    val bajar: (() -> Unit)? = null,
    val renombrar: ((String) -> Unit)? = null,
    /** Una carpeta con unos encendidos y otros no ([encendido]: todos lo están). */
    val parcial: Boolean = false,
    /** Lo que se lee antes del interruptor («3 de 8»). */
    val valor: String = "",
    val nivel: Int = 0,
    val bloque: String? = null,
    val alSoltar: ((Int) -> Unit)? = null,
    val abierta: Boolean? = null,
    val abrir: ((Boolean) -> Unit)? = null,
    /** Más cosas para el panel de X (actualizar, quitar…). */
    val extras: List<FilaCineAjuste> = emptyList(),
) : FilaCineAjuste() {
    val movible: Boolean get() = bloque != null && alSoltar != null && activa
    val conOpciones: Boolean get() = subir != null || bajar != null || renombrar != null || extras.isNotEmpty()
}

// ───────────── Las que solo usa el resto de Configuración (y sus paneles)

/** Cómo se lee el valor de una fila: normal, bien (verde), mal (rojo) o de aviso (ámbar). */
enum class TonoFila { Normal, Bien, Mal, Aviso }

/** Un número entre [minimo] y [maximo] con su barra; ← → lo cambian de [paso] en [paso]. */
data class FilaBarra(
    override val clave: String,
    override val titulo: String,
    override val explicacion: String,
    val valor: Int,
    val minimo: Int = 0,
    val maximo: Int = 100,
    val paso: Int = 10,
    override val activa: Boolean = true,
    override val icono: ImageVector? = null,
    val cambiar: (Int) -> Unit,
) : FilaCineAjuste()

/**
 * Algo con más pasos (una clave, una fuente, liberar espacio): A abre un panel con las filas de [contenido] y, arriba de
 * ellas, [cuerpo]. [valor]: lo que se lee a la derecha.
 */
data class FilaPanel(
    override val clave: String,
    override val titulo: String,
    override val explicacion: String,
    val valor: String = "",
    val tono: TonoFila = TonoFila.Normal,
    override val activa: Boolean = true,
    override val icono: ImageVector? = null,
    val cuerpo: (@androidx.compose.runtime.Composable () -> Unit)? = null,
    val contenido: () -> List<GrupoCineAjustes>,
) : FilaCineAjuste()

/** Una opción que se marca (las de una lista). [unica]: se elige una sola (redonda en lugar de cuadrada). */
data class FilaMarca(
    override val clave: String,
    override val titulo: String,
    override val explicacion: String,
    val marcada: Boolean,
    val unica: Boolean = false,
    val valor: String = "",
    override val activa: Boolean = true,
    override val icono: ImageVector? = null,
    val alternar: () -> Unit,
) : FilaCineAjuste()

/** Una caja para escribir dentro de un panel (con el control abre el teclado en pantalla). */
data class FilaCampo(
    override val clave: String,
    override val titulo: String,
    val valor: String,
    val ejemplo: String = "",
    val secreto: Boolean = false,
    /** Una contraseña: ni sus últimas letras se ven (con [secreto], sí, para reconocer una clave). */
    val contrasena: Boolean = false,
    override val explicacion: String = "",
    override val icono: ImageVector? = null,
    val escribir: (String) -> Unit,
) : FilaCineAjuste()

/** Un botón del control ([botones], como los escribe una pista) y lo que hace; con [hacer] se puede cambiar. */
data class FilaMando(
    override val clave: String,
    override val titulo: String,
    override val explicacion: String,
    val botones: String,
    val accion: String = "",
    override val activa: Boolean = true,
    override val icono: ImageVector? = null,
    val hacer: (() -> Unit)? = null,
) : FilaCineAjuste()

/** Un grupo (título en mayúsculas, sus filas y una nota debajo). */
data class GrupoCineAjustes(val titulo: String, val filas: List<FilaCineAjuste>, val nota: String? = null)

/** Las claves de Configuración › Cuentas que Cine usa (vacío: no hay). */
data class ClavesCine(val tmdb: String = "", val mdblist: String = "", val torbox: String = "", val realDebrid: String = "", /** «Client ID:Client Secret» de tu app de Trakt. */ val trakt: String = "")
