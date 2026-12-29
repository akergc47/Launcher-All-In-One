@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.cine.EstadoCine
import com.aio.cine.PestanaCine
import com.aio.cine.SeccionCine
import com.aio.cine.calendario.CalendarioCine
import com.aio.cine.calendario.SeguidosCine
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MotorMusicaMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.LocalDespachador
import com.aio.entrada.TipoEvento
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.prueba.enHiloUi
import com.aio.ui.AioColores
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalAnimacionesVivas
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** El resaltado de las barras de pestañas: se desliza al cambiar, no al entrar, y sin animaciones queda en su lugar de una vez. */
class IndicadorPestanasTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }

    internal class Escena(val e: ImageComposeScene) {
        var t = 0L
        fun cuadro(): Image { t += 16_666_667L; return e.render(t) }
        fun cuadros(n: Int): Image { repeat(n - 1) { cuadro() }; return cuadro() }
    }

    private fun escena(ancho: Int, alto: Int, contenido: @Composable () -> Unit, cuerpo: Escena.() -> Unit) = enHiloUi {
        val e = ImageComposeScene(ancho, alto, Density(1f)) { ConEstiloBase { Box(Modifier.fillMaxSize().background(AioColores.Fondo)) { contenido() } } }
        try { Escena(e).cuerpo() } finally { e.close() }
    }

    /** Cuántos pixeles cambian (más que un redondeo) entre [a] y [b], de la fila [desde] a la [hasta]. */
    private fun distintos(a: Image, b: Image, desde: Int = 0, hasta: Int = a.height, izq: Int = 0, der: Int = a.width, umbral: Float = 0.06f): Int {
        val pa = a.toComposeImageBitmap().toPixelMap(); val pb = b.toComposeImageBitmap().toPixelMap()
        var n = 0
        for (y in desde until hasta) for (x in izq until der) {
            val c = pa[x, y]; val d = pb[x, y]
            if (abs(c.red - d.red) + abs(c.green - d.green) + abs(c.blue - d.blue) > umbral) n++
        }
        return n
    }

    /** Cuánta luz hay alrededor del ícono con centro en [x]. */
    private fun luz(i: Image, x: Int): Float { val p = i.toComposeImageBitmap().toPixelMap(); var n = 0f; for (a in 22 until 54) for (b in x - 18 until x + 18) n += p[b, a].green - 0.05f; return n }

    private fun guardar(nombre: String, i: Image) = File(salida, "$nombre.png").writeBytes(i.encodeToData(EncodedImageFormat.PNG)!!.bytes)

    @Test fun sinAnimacionesElResaltadoQuedaEnSuLugarDeUnaVez() {
        val ind = IndicadorPestanas()
        var actual by mutableIntStateOf(0)
        val barra: @Composable (Int, IndicadorPestanas) -> Unit = { a, i ->
            CompositionLocalProvider(LocalAnimacionesVivas provides false) { PestanasConIcono(iconos(), a, {}, indicador = i) }
        }
        lateinit var directo: Image
        escena(900, 80, { barra(3, IndicadorPestanas()) }) { directo = cuadros(3) }
        escena(900, 80, { barra(actual, ind) }) {
            cuadros(3)
            actual = 3
            val i = cuadro()
            assertEquals(1f, ind.avance)
            val b = assertNotNull(ind.barra(3))
            // cinco pestañas de 46 (la elegida, 92) separadas 14: la cuarta queda 60 a la derecha del centro
            assertEquals(60f, b.centro, 1f); assertEquals(92f, b.ancho, 0.5f)
            assertEquals(0, distintos(i, directo), "igual que si se hubiera entrado en ella")
        }
    }

    @Test fun alCambiarSeDeslizaYAlEntrarNo() {
        val ind = IndicadorPestanas()
        var actual by mutableIntStateOf(0)
        escena(900, 80, { PestanasConIcono(iconos(), actual, {}, indicador = ind) }) {
            val primero = cuadro()
            assertEquals(1f, ind.avance, "al entrar no se anima")
            assertEquals(0, distintos(primero, cuadros(20)))
            val inicio = ind.barra(0)!!.centro
            actual = 2
            val quieto = cuadro()
            assertEquals(inicio, ind.barra(2)!!.centro, 0.5f, "sale de donde estaba")
            // en el primer cuadro no brinca nada; los dos íconos que cambian de tamaño (330 y 470) solo se dibujan un poco menos nítidos
            for ((izq, der) in listOf(0 to 312, 348 to 452, 488 to 900)) assertEquals(0, distintos(primero, quieto, izq = izq, der = der), "de $izq a $der")
            for (x in listOf(330, 470)) assertEquals(1f, luz(quieto, x) / luz(primero, x), 0.1f, "el ícono de $x sigue del mismo color")
            val pasos = List(24) { val i = cuadro(); if (it == 4) guardar("BarraJuegos__a_medias", i); ind.barra(2)!!.centro }
            assertTrue(pasos.zipWithNext().all { (a, b) -> b >= a }, "siempre hacia adelante: $pasos")
            assertTrue(pasos.any { it > inicio + 10 && it < pasos.last() - 10 }, "pasa por en medio: $pasos")
            assertEquals(1f, ind.avance)
            assertEquals(0f, pasos.last(), 1f, "termina en la de en medio")
            assertTrue(distintos(primero, cuadro(), umbral = 1.2f) > 200, "y al final sí se ve en otro lado")
            // cambiar otra vez a medio camino sigue desde donde va
            actual = 4; cuadros(6)
            val aqui = ind.barra(4)!!.centro
            actual = 1; cuadro()
            assertEquals(aqui, ind.barra(1)!!.centro, 25f)
            cuadros(24)
            assertEquals(1f, ind.avance)
        }
    }

    @Test fun apagarLasAnimacionesAMedioCaminoLoDejaEnSuLugar() {
        val ind = IndicadorPestanas()
        var actual by mutableIntStateOf(0); var vivas by mutableStateOf(true)
        escena(900, 80, { CompositionLocalProvider(LocalAnimacionesVivas provides vivas) { PestanasConIcono(iconos(), actual, {}, indicador = ind) } }) {
            cuadros(2); actual = 4; cuadros(4)
            assertTrue(ind.avance < 1f)
            vivas = false; cuadros(2)
            assertEquals(1f, ind.avance)
        }
    }

    @Test fun lasDeTextoNoCambianDeLugarDeGolpe() {
        var actual by mutableIntStateOf(1)
        val nombres = listOf("Pantalla y sonido", "Control", "Juegos", "Música", "Cine")
        escena(900, 60, { PestanasSeccion(nombres.map { PestanaNav(it) }, actual, {}) }) {
            val antes = cuadros(3)
            actual = 3
            assertTrue(distintos(antes, cuadro()) < 60)
            guardar("BarraSecciones__a_medias", cuadros(5))
            val final = cuadros(30)
            assertTrue(distintos(antes, final) > 100)
            assertEquals(0, distintos(final, cuadros(3)))
        }
    }

    @Test fun conMasPestanasQueAnchoSeSigueALaElegida() {
        val ind = IndicadorPestanas()
        var actual by mutableIntStateOf(0)
        escena(500, 60, {
            FilaDePestanas(ind, 12, actual, 10.dp, Modifier, antes = { GlifoBoton("LB") }, despues = { GlifoBoton("RB") }, detras = { c, a, _ ->
                drawRect(Color.Red, androidx.compose.ui.geometry.Offset(c - a / 2, 0f), androidx.compose.ui.geometry.Size(a, 4f))
            }) { i -> Box(with(ind) { Modifier.deCamino(i) }) { com.aio.ui.Texto("Pestaña $i", com.aio.ui.texto(androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp)), sinCorte = true) } }
        }) {
            cuadros(2)
            for (i in 0 until 12) {
                actual = i; cuadros(24)
                val b = ind.barra(i)!!
                assertTrue(ind.desborda)
                assertTrue(b.centro - b.ancho / 2 >= ind.ventana.start - 1 && b.centro + b.ancho / 2 <= ind.ventana.endInclusive + 1, "la $i queda a la vista: ${b.centro} en ${ind.ventana}")
            }
            actual = 5; val c = ind.barra(11)!!.centro; cuadro()
            assertTrue(abs(ind.barra(5)!!.centro - c) < 2f, "también al correrse sale de donde estaba")
        }
    }

    // ───────────── En la app ─────────────

    @Test fun delInicioALaBibliotecaElResaltadoSigueYDeOtraSeccionNo(): Unit = enHiloUi {
        val estado = EstadoAio(persistir = false); val juegos = EstadoJuegos(); val d = Despachador()
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(cine = MotorCineMuestra(), musica = MotorMusicaMuestra(), abrirEnlace = {}, estado = estado, juegos = juegos, estadoCine = EstadoCine(), despachador = d)
        }
        fun boton(b: Boton) { for (x in listOf(TipoEvento.Pulsar, TipoEvento.Soltar)) d.enviar(EventoEntrada(b, x, Aparato.Control)) }
        fun Escena.cambia(que: () -> Unit): Int { que(); val a = cuadro(); val b = cuadros(30); return distintos(a, b, 8, 70, 480, 960) }
        try {
            Escena(e).apply {
                cuadros(20)
                assertTrue(cambia { boton(Boton.RB) } > 300, "Inicio → Biblioteca, que son pantallas distintas")
                assertEquals(PestanaJuegos.Biblioteca, juegos.pestana)
                assertTrue(cambia { boton(Boton.RB) } > 300, "Biblioteca → Descubrir")
                boton(Boton.RB); cuadros(5); guardar("Juegos__pestanas_a_medias", cuadro()); cuadros(30)
                estado.irASeccion(Seccion.Musica, juegos); cuadros(10)
                assertEquals(0, cambia { estado.irASeccion(Seccion.Juegos, juegos) }, "al llegar de Música no se anima")
                boton(Boton.LB); cuadros(30); boton(Boton.LB); cuadros(30)
                boton(Boton.LB); val a = cuadro()
                assertEquals(Seccion.Inicio, estado.seccion)
                guardar("Inicio__pestanas_al_llegar", a)
                assertTrue(distintos(a, cuadros(30), 8, 70, 480, 960) > 300, "y de regreso al Inicio")
            }
        } finally { e.close() }
    }

    @Test fun enElMenuLateralYEnMusicaTambienSeDesliza(): Unit = enHiloUi {
        val estado = EstadoAio(persistir = false); val juegos = EstadoJuegos(); val d = Despachador(); val musica = com.aio.musica.EstadoMusica()
        val e = ImageComposeScene(1440, 810, Density(1f)) {
            AppAio(cine = MotorCineMuestra(), musica = MotorMusicaMuestra(), abrirEnlace = {}, estado = estado, juegos = juegos, estadoCine = EstadoCine(), estadoMusica = musica, despachador = d)
        }
        fun boton(b: Boton) { for (x in listOf(TipoEvento.Pulsar, TipoEvento.Soltar)) d.enviar(EventoEntrada(b, x, Aparato.Control)) }
        try {
            Escena(e).apply {
                cuadros(5); boton(Boton.Menu); cuadros(30)
                boton(Boton.Abajo); val a = cuadro(); cuadros(4); guardar("MenuLateral__a_medias", cuadro()); val b = cuadros(30)
                assertTrue(distintos(a, b, der = 340) > 3000, "el blanco del menú lateral")
                boton(Boton.Menu); cuadros(30)
                estado.irASeccion(Seccion.Musica, juegos); cuadros(30)
                musica.irA(com.aio.musica.DestinoMusica.Artistas)
                val c = cuadro(); cuadros(4); guardar("MusicaLado__a_medias", cuadro()); val f = cuadros(30)
                assertTrue(distintos(c, f, der = 200) > 100, "la lista de Música: ${distintos(c, f, der = 200)}")
            }
        } finally { e.close() }
    }

    private fun cine(vivas: Boolean, estado: EstadoCine, d: Despachador, cuerpo: Escena.() -> Unit) {
        val motor = MotorCineMuestra()
        val calendario = CalendarioCine(motor.fuentesCalendario, SeguidosCine(null), null)
        escena(1440, 810, {
            CompositionLocalProvider(LocalDespachador provides d, LocalAnimacionesVivas provides vivas) { SeccionCine(motor, estado, calendario) }
        }, cuerpo)
    }

    @Test fun enCineSeDeslizaYSinAnimacionesNo() {
        val barra = 23..57
        for (vivas in listOf(true, false)) {
            val estado = EstadoCine(); val d = Despachador()
            fun boton(b: Boton) { for (x in listOf(TipoEvento.Pulsar, TipoEvento.Soltar)) d.enviar(EventoEntrada(b, x, Aparato.Control)) }
            cine(vivas, estado, d) {
                cuadros(10)
                repeat(2) { boton(Boton.RT) }
                val a = cuadro(); if (vivas) { cuadros(5); guardar("Cine__pestanas_a_medias", cuadro()) }
                val b = cuadros(30)
                assertEquals(PestanaCine.Biblioteca, estado.pestana)
                val n = distintos(a, b, barra.first, barra.last, 300, 1140)
                if (vivas) assertTrue(n > 1000, "$n") else assertEquals(0, n)
                // con el enfoque en las pestañas, el blanco
                repeat(12) { if (estado.enfoque(estado.pestana).fila != com.aio.cine.FilaPestanas) { boton(Boton.Arriba); cuadros(3) } }
                cuadros(20); boton(Boton.Derecha); cuadros(6)
                if (vivas) guardar("Cine__enfoque_a_medias", cuadro())
                cuadros(30); boton(Boton.Derecha); if (vivas) { cuadros(30); guardar("Cine__enfoque_configuracion", cuadro()) }
            }
        }
    }

    private fun iconos() = listOf(null, PestanaJuegos.Biblioteca, PestanaJuegos.Descubrir, PestanaJuegos.Descargas, PestanaJuegos.Estadisticas).map {
        PestanaNav(it?.titulo ?: "Inicio", icono = { com.aio.ui.AioIconos.Inicio })
    }
}
