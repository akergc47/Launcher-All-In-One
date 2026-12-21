@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.musica

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.avisos.ServicioAvisos
import com.aio.datos.MotorMusicaMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.MapaEnfoque
import com.aio.entrada.TipoEvento
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Música dentro de AIO, manejada con los botones de un control (o el teclado), como la usa quien la abre. */
internal class PruebaMusica(
    val e: ImageComposeScene, val d: Despachador, val aio: EstadoAio, val m: EstadoMusica, val motor: MotorMusicaMuestra, val avisos: ServicioAvisos,
    private val alto: Int, private val reloj: LongArray,
) {
    private var cuadro = 0L
    /** Unos cuadros de 40 ms: terminan las animaciones y el desplazamiento. */
    fun cuadros(n: Int = 6) = repeat(n) {
        d.hayControl = true // aquí no hay un control de verdad: el lector de controles lo pone en false
        cuadro += 40_000_000L
        e.render(cuadro).close()
    }

    fun baja(b: Boton, t: TipoEvento = TipoEvento.Pulsar) { d.enviar(EventoEntrada(b, t, Aparato.Control)); cuadros() }
    fun boton(b: Boton) {
        d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control))
        d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control))
        cuadros()
    }
    fun mantener(b: Boton, ms: Long = 1000) {
        d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control))
        reloj[0] += ms
        d.mantenedor.paso()
        d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control))
        cuadros(10)
    }
    fun tecla(k: Key) {
        e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown))
        e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp))
        cuadros()
    }
    fun clic(x: Float, y: Float) {
        e.sendPointerEvent(PointerEventType.Move, Offset(x, y))
        e.sendPointerEvent(PointerEventType.Press, Offset(x, y), button = PointerButton.Primary)
        e.sendPointerEvent(PointerEventType.Release, Offset(x, y), button = PointerButton.Primary)
        cuadros()
    }

    val mapa: MapaEnfoque get() = m.mapas.last()
    val foco: Any? get() = mapa.enfocado

    /** El primer paso de la cruceta hacia [clave] (búsqueda a lo ancho sobre el mapa de enfoque); null: no se llega. */
    private fun camino(clave: Any): List<Boton>? {
        val mp = mapa
        val inicio = mp.enfocado
        val cola = ArrayDeque(listOf(inicio to emptyList<Boton>()))
        val vistos = mutableSetOf(inicio)
        var r: List<Boton>? = null
        while (cola.isNotEmpty()) {
            val (k, pasos) = cola.removeFirst()
            if (k == clave) { r = pasos; break }
            for (b in listOf(Boton.Abajo, Boton.Derecha, Boton.Izquierda, Boton.Arriba)) {
                mp.enfocado = k
                if (mp.mover(b) && vistos.add(mp.enfocado)) cola.addLast(mp.enfocado to pasos + b)
            }
        }
        mp.enfocado = inicio
        return r
    }

    /** Lleva el enfoque a [clave] solo con la cruceta. */
    fun irA(clave: Any) {
        if (foco == null) boton(Boton.Abajo)
        repeat(80) {
            if (foco == clave) return
            val c = camino(clave)
            assertTrue(c != null, "no se llega a $clave con la cruceta desde $foco (hay ${mapa.claves})")
            baja(c.first())
        }
        assertEquals(clave, foco, "la cruceta llega a $clave")
    }

    fun elegir(clave: Any) { irA(clave); boton(Boton.A) }

    /** Lo que no se alcanza con la cruceta desde lo enfocado. */
    fun sinAlcanzar(): List<Any> {
        val mp = mapa
        val inicio = mp.enfocado
        val vistos = mutableSetOf(inicio)
        val cola = ArrayDeque(listOf(inicio))
        while (cola.isNotEmpty()) {
            val k = cola.removeFirst()
            for (b in listOf(Boton.Abajo, Boton.Derecha, Boton.Izquierda, Boton.Arriba)) {
                mp.enfocado = k
                if (mp.mover(b) && vistos.add(mp.enfocado)) cola.addLast(mp.enfocado)
            }
        }
        mp.enfocado = inicio
        return mp.claves.filter { it !in vistos }
    }

    fun captura(nombre: String) {
        cuadros(20)
        val carpeta = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }
        val img = e.render(cuadro)
        File(carpeta, "$nombre${if (alto == 900) "_1610" else ""}.png").writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        img.close()
    }

    companion object {
        fun probar(estilo: EstiloMusica, alto: Int = 810, seccion: Seccion = Seccion.Musica, portadas: (String) -> String? = { null }, cuerpo: PruebaMusica.() -> Unit) = enHiloUi {
            val reloj = longArrayOf(0L)
            val aio = EstadoAio(persistir = false).apply { this.seccion = seccion }
            val m = EstadoMusica()
            val motor = MotorMusicaMuestra(portadas).apply { cambiarAjustes { it.copy(estilo = estilo) } }
            val d = Despachador { reloj[0] }
            val avisos = ServicioAvisos(aio.avisos)
            val e = ImageComposeScene(1440, alto, Density(1f)) {
                AppAio(cine = null, abrirEnlace = {}, estado = aio, musica = motor, estadoMusica = m, despachador = d, avisos = avisos)
            }
            try {
                PruebaMusica(e, d, aio, m, motor, avisos, alto, reloj).apply { cuadros() }.cuerpo()
            } finally {
                e.close()
                // la memoria de los dibujos es de Skia (fuera de Java): sin esto se junta la de decenas de pantallas
                System.gc()
            }
        }

        /** Para los dos estilos. */
        fun enCadaEstilo(cuerpo: PruebaMusica.(EstiloMusica) -> Unit) = EstiloMusica.entries.forEach { es -> probar(es) { cuerpo(es) } }
    }
}
