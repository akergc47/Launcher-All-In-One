package com.aio.teclado

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import com.aio.entrada.PosicionTeclado

/** El campo al que escribe el teclado en pantalla: lo que tiene escrito, dónde está el cursor y cómo cambiarlo. */
interface ObjetivoTexto {
    val texto: String
    /** Posición del cursor (0 a texto.length). */
    val cursor: Int
    fun poner(texto: String, cursor: Int)
    /** Lo que dice la tecla de confirmar: «Buscar» en un campo de búsqueda, «Listo» en los demás. */
    val etiquetaListo: String
    /** Una clave: el teclado muestra puntos en vez de lo escrito. */
    val oculto: Boolean
    /** Se confirmó con la tecla de confirmar (o con Menú). */
    fun alListo()
    /** Dónde está el campo en la ventana (null: no se sabe). */
    val zona: Rect?
}

enum class Mayusculas { No, Una, Fija }

/**
 * El teclado en pantalla de AIO (Configuración › Control › Teclado en pantalla): qué campo escribe, si va en mayúsculas o
 * símbolos, dónde se pone en la pantalla y las acciones de cada tecla. La interfaz está en [TecladoPantalla]; esto no
 * dibuja nada (así se prueba sin ventana). Un solo teclado para todo AIO: lo abre el campo que se enfoca con el control o se
 * toca con el dedo.
 */
class EstadoTeclado(
    private val posicion: () -> PosicionTeclado = { PosicionTeclado.Automatica },
    private val abrirSolo: () -> Boolean = { true },
    /** Lo último que se usó es el control o un dedo (con el teclado físico o el ratón no se abre solo). */
    private val sinTecladoFisico: () -> Boolean = { true },
    /** Lo último que se usó es un dedo. */
    private val conDedo: () -> Boolean = { false },
) {
    var objetivo by mutableStateOf<ObjetivoTexto?>(null)
        private set
    var mayusculas by mutableStateOf(Mayusculas.No)
    var simbolos by mutableStateOf(false)
    /** Se pulsó ´: la siguiente vocal sale con acento. */
    var acentoPendiente by mutableStateOf(false)
    /** El teclado arriba o abajo por el botón «Mover teclado» (null: según Configuración). */
    var arribaManual by mutableStateOf<Boolean?>(null)

    /** Lo que hay que hacer al cerrar: quitarle el foco al campo (para poder abrir el teclado de nuevo con A). */
    var devolverFoco: () -> Unit = {}

    val abierto get() = objetivo != null

    /** Un campo recibió el foco: con el control o el dedo (y si está encendido en Configuración), se abre el teclado. */
    fun alEnfocar(o: ObjetivoTexto) {
        if (!abrirSolo() || !sinTecladoFisico()) return
        abrir(o)
    }

    /** Se tocó un campo que ya podía tener el foco (el teclado se había cerrado): con el dedo se abre otra vez. */
    fun alTocarCampo(o: ObjetivoTexto) { if (conDedo()) alEnfocar(o) }

    /** Dónde está dibujado el teclado (lo anota la interfaz). */
    var zonaTeclado: Rect? = null

    /** Un clic o un toque en [donde] (de la ventana): fuera del teclado y de su campo, se cierra. */
    fun alTocarPantalla(donde: androidx.compose.ui.geometry.Offset) {
        val o = objetivo ?: return
        val teclado = zonaTeclado ?: return
        // la zona del campo es solo su texto: alrededor está su caja
        if (donde !in teclado && o.zona?.inflate(28f)?.contains(donde) != true) cerrar(true)
    }

    fun abrir(o: ObjetivoTexto) {
        if (objetivo !== o) { simbolos = false; mayusculas = Mayusculas.No; acentoPendiente = false; arribaManual = null }
        objetivo = o
    }

    /** [soltarFoco]: el campo deja de estar enfocado (B, Ocultar, confirmar); false si se pasó al teclado físico (el campo sigue enfocado). */
    fun cerrar(soltarFoco: Boolean = true) {
        if (objetivo == null) return
        objetivo = null
        acentoPendiente = false
        if (soltarFoco) devolverFoco()
    }

    /** El campo ya no existe (cambió la pantalla). */
    fun soltar(o: ObjetivoTexto) { if (objetivo === o) objetivo = null }

    /** ¿El teclado va arriba? [altoPantalla] y la zona del campo deciden en «Automática»: arriba si el campo quedaría tapado. */
    fun arriba(altoPantalla: Float): Boolean = decidirArriba(altoPantalla).also { arribaActual = it }

    private fun decidirArriba(altoPantalla: Float): Boolean {
        arribaManual?.let { return it }
        return when (posicion()) {
            PosicionTeclado.Arriba -> true
            PosicionTeclado.Abajo -> false
            PosicionTeclado.Automatica -> objetivo?.zona?.let { it.bottom > altoPantalla * 0.48f } ?: false
        }
    }

    /** «Mover teclado»: de abajo a arriba y al revés. */
    fun alternarPosicion() { arribaManual = !(arribaActual ?: false) }

    /** Dónde está ahora (lo anota la interfaz). */
    var arribaActual: Boolean? = null

    // ───────────── teclas

    /** Escribe [c] en el cursor (una letra sale en mayúscula si toca; ´ pone acento a la siguiente vocal). */
    fun escribir(c: String) {
        val o = objetivo ?: return
        if (c == "´") {
            if (acentoPendiente) { insertar(o, "´"); acentoPendiente = false } else acentoPendiente = true
            return
        }
        var t = if (mayusculas != Mayusculas.No && c.length == 1 && c[0].isLetter()) c.uppercase() else c
        if (acentoPendiente) {
            acentoPendiente = false
            val con = Acentuadas[t]
            if (con != null) t = con else { insertar(o, "´") }
        }
        insertar(o, t)
        if (mayusculas == Mayusculas.Una) mayusculas = Mayusculas.No
    }

    private fun insertar(o: ObjetivoTexto, t: String) {
        val texto = o.texto
        val i = o.cursor.coerceIn(0, texto.length)
        o.poner(texto.substring(0, i) + t + texto.substring(i), i + t.length)
    }

    fun espacio() = escribir(" ")

    /** Borra la letra de antes del cursor (o quita el acento pendiente). */
    fun borrar() {
        val o = objetivo ?: return
        if (acentoPendiente) { acentoPendiente = false; return }
        val texto = o.texto
        val i = o.cursor.coerceIn(0, texto.length)
        if (i == 0) return
        // una letra puede ser dos caracteres (emoji): se quita completa
        val desde = if (i >= 2 && Character.isLowSurrogate(texto[i - 1]) && Character.isHighSurrogate(texto[i - 2])) i - 2 else i - 1
        o.poner(texto.substring(0, desde) + texto.substring(i), desde)
    }

    /** Mueve el cursor [d] lugares (−1 a la izquierda, 1 a la derecha). */
    fun moverCursor(d: Int) {
        val o = objetivo ?: return
        val nuevo = (o.cursor + d).coerceIn(0, o.texto.length)
        if (nuevo != o.cursor) o.poner(o.texto, nuevo)
    }

    /** LT: una mayúscula; otra vez, fija; otra vez, minúsculas. */
    fun alternarMayusculas() {
        mayusculas = when (mayusculas) { Mayusculas.No -> Mayusculas.Una; Mayusculas.Una -> Mayusculas.Fija; Mayusculas.Fija -> Mayusculas.No }
    }

    /** RT: letras ↔ números y símbolos. */
    fun alternarSimbolos() { simbolos = !simbolos; acentoPendiente = false }

    /** Menú o la tecla de confirmar: avisa al campo y cierra. */
    fun confirmar() {
        val o = objetivo ?: return
        cerrar(true)
        o.alListo()
    }

    companion object {
        private val Acentuadas = mapOf(
            "a" to "á", "e" to "é", "i" to "í", "o" to "ó", "u" to "ú",
            "A" to "Á", "E" to "É", "I" to "Í", "O" to "Ó", "U" to "Ú",
        )

        /** Las filas del teclado (los caracteres de cada tecla); la primera es de números en las dos. */
        val Numeros = "1234567890".map { it.toString() }
        val Letras = listOf(
            "qwertyuiop".map { it.toString() } + "´",
            "asdfghjklñ".map { it.toString() },
            "zxcvbnm".map { it.toString() } + listOf(",", ".", "-"),
        )
        val Simbolos = listOf(
            listOf("!", "\"", "#", "$", "%", "&", "/", "(", ")", "=", "?"),
            listOf("+", "-", "_", "*", ":", ";", "'", "¡", "¿", "~"),
            listOf("`", "\\", "|", "<", ">", "[", "]", "{", "}", "€"),
        )
    }
}

/** El teclado en pantalla de la ventana (lo pone AppAio; null en las pruebas que no lo usan). */
val LocalTeclado = staticCompositionLocalOf<EstadoTeclado?> { null }
