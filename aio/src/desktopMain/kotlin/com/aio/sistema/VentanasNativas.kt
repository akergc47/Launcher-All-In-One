package com.aio.sistema

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.app.enfocarLienzo
import com.aio.app.ventanaAio
import java.awt.Color
import java.awt.EventQueue
import java.awt.FileDialog
import java.awt.GraphicsEnvironment
import java.io.File
import javax.swing.JColorChooser
import javax.swing.JDialog
import javax.swing.JFileChooser

/**
 * Las ventanas de Windows para elegir un archivo o una carpeta.
 *
 * Antes se abrían a la mitad de un clic y sin dueña: mientras estaban, AIO no se dibujaba ni leía el control, y con AIO en pantalla
 * completa podían quedar detrás de ella (se veía AIO trabada y no había cómo salir). Ahora tienen a AIO de dueña (siempre quedan
 * encima), no detienen la interfaz y lo elegido llega después, a [alElegir]. [cancelar] las cierra: con B, o al abrir el menú.
 */
internal object VentanasNativas {
    /** Hay una abierta. */
    var abierta by mutableStateOf(false)
        private set

    /** Una ventana que se puede abrir (se queda esperando y devuelve lo elegido) y cerrar desde otro lado. */
    interface Ventana { fun mostrar(): File?; fun cerrar() }

    /** Las pruebas ponen la suya (no hay pantalla). Lo que recibe: el título. */
    internal var dePrueba: ((String) -> Ventana)? = null

    private var actual: Ventana? = null

    /** Un archivo de los tipos [extensiones] (vacía: cualquiera). [carpeta]: dónde empieza. */
    fun archivo(titulo: String, extensiones: List<String> = emptyList(), carpeta: File? = null, nombre: String? = null, alElegir: (File) -> Unit) =
        abrir(titulo, { VentanaArchivo(titulo, FileDialog.LOAD, extensiones, carpeta, nombre) }, alElegir)

    /** Dónde guardar un archivo que se llama [nombre]. */
    fun guardar(titulo: String, carpeta: File?, nombre: String, alElegir: (File) -> Unit) =
        abrir(titulo, { VentanaArchivo(titulo, FileDialog.SAVE, emptyList(), carpeta, nombre) }, alElegir)

    fun carpeta(titulo: String, actual: String? = null, alElegir: (File) -> Unit) = abrir(titulo, { VentanaCarpeta(titulo, actual) }, alElegir)

    fun color(titulo: String, inicial: Color, alElegir: (Color) -> Unit) = abrir(titulo, { VentanaColor(titulo, inicial, alElegir) }) {}

    /** Cierra la que esté abierta, como si se cancelara. */
    fun cancelar() { actual?.let { v -> runCatching { v.cerrar() } } }

    private fun abrir(titulo: String, crear: () -> Ventana, alElegir: (File) -> Unit) {
        // una a la vez: si no, la segunda queda detrás de la primera
        if (abierta) return
        val v = dePrueba?.invoke(titulo) ?: if (GraphicsEnvironment.isHeadless()) return else runCatching(crear).getOrNull() ?: return
        actual = v
        abierta = true
        Thread({
            val f = runCatching { v.mostrar() }.getOrNull()
            EventQueue.invokeLater {
                actual = null
                abierta = false
                // el teclado regresa a AIO, no a su marco
                if (dePrueba == null) runCatching { enfocarLienzo() }
                if (f != null) alElegir(f)
            }
        }, "ventana-nativa").apply { isDaemon = true }.start()
    }

    private class VentanaArchivo(titulo: String, modo: Int, extensiones: List<String>, carpeta: File?, nombre: String?) : Ventana {
        @Volatile private var cancelada = false
        private val d = FileDialog(ventanaAio(), titulo, modo).apply {
            if (extensiones.isNotEmpty()) setFilenameFilter { _, n -> extensiones.any { n.endsWith(".$it", ignoreCase = true) } }
            carpeta?.takeIf { it.isDirectory }?.let { directory = it.absolutePath }
            (nombre ?: extensiones.joinToString(";") { "*.$it" }.ifEmpty { null })?.let { file = it }
        }

        override fun mostrar(): File? {
            d.isVisible = true
            return d.file?.takeIf { !cancelada }?.let { File(d.directory, it) }.also { d.dispose() }
        }

        override fun cerrar() { cancelada = true; d.dispose() }
    }

    private class VentanaColor(private val titulo: String, private val inicial: Color, private val alElegir: (Color) -> Unit) : Ventana {
        override fun mostrar(): File? {
            EventQueue.invokeAndWait {
                val c = JColorChooser(inicial)
                JColorChooser.createDialog(ventanaAio(), titulo, true, c, { alElegir(c.color) }, null).apply { isVisible = true; dispose() }
            }
            return null
        }

        override fun cerrar() { EventQueue.invokeLater { java.awt.Window.getWindows().firstOrNull { it is JDialog && it.title == titulo && it.isVisible }?.dispose() } }
    }

    /** Swing: se arma y se muestra en su hilo, pero ya fuera del clic que la pidió. */
    private class VentanaCarpeta(private val titulo: String, private val actual: String?) : Ventana {
        @Volatile private var selector: JFileChooser? = null

        override fun mostrar(): File? {
            var f: File? = null
            EventQueue.invokeAndWait {
                val c = JFileChooser(actual).apply { fileSelectionMode = JFileChooser.DIRECTORIES_ONLY; dialogTitle = titulo }
                selector = c
                if (c.showOpenDialog(ventanaAio()) == JFileChooser.APPROVE_OPTION) f = c.selectedFile
            }
            return f
        }

        override fun cerrar() { EventQueue.invokeLater { selector?.cancelSelection() } }
    }
}
