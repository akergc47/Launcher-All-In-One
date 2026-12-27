@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.aio.descargas

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.EstadoAio
import com.aio.app.MotoresJuegos
import com.aio.datos.MotorCineMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.ModoDescargas
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.ResultadoAbrir
import com.aio.juegos.motor.DownloadState
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** «Mis descargas» con el control: A entra a las acciones de una fila, A de nuevo las hace y B regresa. */
class DescargasConMandoTest {
    private class Prueba(val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val motores: MotoresJuegos, val juegos: EstadoJuegos, val registro: RegistroMedidas, val abiertos: MutableList<String>) {
        var t = 0L
        val dl get() = motores.descargas
        val ds get() = juegos.descargas
        fun cuadros(n: Int = 6) = repeat(n) { t += 16_666_667L; e.render(t) }
        fun boton(b: Boton) { for (f in listOf(TipoEvento.Pulsar, TipoEvento.Soltar)) d.enviar(EventoEntrada(b, f, Aparato.Control)); cuadros() }
        fun tecla(k: Key) { e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown)); e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp)); cuadros() }
        fun dice(x: String) = registro.todas().any { it.tipo == "txt" && it.valor == x }
        /** Lo que tarda en leer la carpeta fuera de la interfaz. */
        fun hasta(que: String, listo: () -> Boolean) { val fin = System.currentTimeMillis() + 8_000; while (!listo()) { check(System.currentTimeMillis() < fin) { "no llegó: $que" }; cuadros(1); Thread.sleep(10) }; cuadros() }
        fun captura(n: String) { cuadros(2); File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }.let { File(it, "$n.png").writeBytes(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes) } }
    }

    private fun carpeta(vararg a: String) = Files.createTempDirectory("aio-mando").also { d -> a.forEach { x -> d.resolve(x).also { Files.createDirectories(it.parent); Files.write(it, ByteArray(9)) } } }.toString()

    private fun probar(ancho: Int = 1440, alto: Int = 810, cuerpo: Prueba.() -> Unit): Unit = enHiloUi {
        val estado = EstadoAio(persistir = false); val motores = MotoresJuegos.crear(false); estado.motoresDePrueba = motores
        val juegos = EstadoJuegos(); val d = Despachador(); val registro = RegistroMedidas(); val abiertos = mutableListOf<String>()
        motores.preferencias.avisoDescarga = false
        motores.descargas.abridor = { abiertos += it.toString().replace('\\', '/'); ResultadoAbrir.Abierto }
        val e = ImageComposeScene(ancho, alto, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) { AppAio(cine = MotorCineMuestra().also { m -> androidx.compose.runtime.remember { m } }, abrirEnlace = {}, estado = estado, juegos = juegos, despachador = d) }
        }
        try {
            Prueba(e, d, estado, motores, juegos, registro, abiertos).run {
                val ahora = System.currentTimeMillis()
                fun hecha(id: String, titulo: String, c: String) = trabajo(id, DownloadState.DONE, avance = 1f, totalGb = 18.0, creado = ahora, titulo = titulo).copy(folder = c, finishedMs = ahora)
                dl.trabajos = listOf(
                    trabajo("p", DownloadState.PAUSED, avance = 0.4f, totalGb = 26.0, creado = ahora, titulo = "Hades II · Mi fuente"),
                    hecha("i", "Stardew Valley · Mi fuente", carpeta("Stardew/Disc1/Setup.exe")),
                    hecha("v", "Celeste · Mi fuente", carpeta("Base/setup.exe", "Extras/setup.exe")),
                    hecha("s", "Tunic · Mi fuente", carpeta("Tunic/tunic.exe")),
                    trabajo("f", DownloadState.FAILED, avance = 0.4f, creado = ahora, titulo = "Sea of Thieves · Mi fuente", mensaje = "Sin espacio"),
                )
                estado.seccion = Seccion.Juegos; juegos.abrirPestana(PestanaJuegos.Descargas); ds.modo = ModoDescargas.MisDescargas; cuadros(10)
                ds.irA = "i"; cuadros(10)
                cuerpo()
            }
        } finally { e.close() }
    }

    @Test fun aEntraALasAccionesYDeNuevoLaHace() = probar {
        assertTrue(dice("Opciones"), "la leyenda lo dice")
        boton(Boton.A); assertEquals("trabajo:i", ds.abierta); assertTrue(abiertos.isEmpty(), "el primer toque no instala nada"); assertTrue(dice("Cerrar opciones"))
        // la cruceta no se sale de la fila
        repeat(4) { boton(Boton.Abajo) }; boton(Boton.Izquierda); assertEquals("trabajo:i", ds.abierta)
        boton(Boton.A); hasta("se abrió el instalador") { abiertos.isNotEmpty() }
        assertTrue(abiertos.single().endsWith("Stardew/Disc1/Setup.exe"), "lo busca en las subcarpetas: $abiertos")
        // B regresa a la fila, y desde ahí ↑ ↓ siguen por la lista
        boton(Boton.B); assertNull(ds.abierta); assertFalse(estado.menuPrincipal)
        boton(Boton.Abajo); boton(Boton.A); assertEquals("trabajo:v", ds.abierta)
    }

    @Test fun conVariosInstaladoresPreguntaCual() = probar {
        boton(Boton.Abajo); boton(Boton.A); boton(Boton.A); hasta("la lista") { ds.instaladores.size == 2 }
        assertTrue(abiertos.isEmpty()); captura("App_DescargasInstaladores")
        boton(Boton.Abajo); boton(Boton.A); hasta("abrió") { abiertos.isNotEmpty() }
        assertTrue(abiertos.single().endsWith("Extras/setup.exe"), "$abiertos"); assertTrue(ds.instaladores.isEmpty())
    }

    @Test fun quitarReanudarYLosDemasTambien() = probar {
        boton(Boton.Arriba); boton(Boton.A); assertEquals("trabajo:p", ds.abierta); boton(Boton.B)
        ds.irA = "f"; cuadros(10); boton(Boton.A); boton(Boton.Derecha); boton(Boton.Derecha); boton(Boton.A)
        assertTrue(dl.trabajos.none { it.id == "f" }, "se quitó"); assertNull(ds.abierta)
        // uno que no trae instalador lo explica y se puede agregar a la biblioteca
        ds.irA = "s"; cuadros(10); boton(Boton.A); boton(Boton.A); hasta("el aviso") { juegos.aviso != null }
        assertTrue("no necesita instalarse" in juegos.aviso!!, juegos.aviso); juegos.aviso = null
        boton(Boton.Derecha); boton(Boton.Derecha); boton(Boton.A); hasta("en la biblioteca") { motores.biblioteca.juegos.any { it.exePath?.endsWith("tunic.exe") == true } }
    }

    @Test fun conElTecladoTambien() = probar {
        tecla(Key.Enter); assertEquals("trabajo:i", ds.abierta); tecla(Key.Escape); assertNull(ds.abierta); tecla(Key.DirectionDown); tecla(Key.Enter); assertEquals("trabajo:v", ds.abierta)
    }

    @Test fun capturas() { for ((w, h, s) in listOf(Triple(1920, 1080, ""), Triple(1920, 1200, "-1610"))) probar(w, h) { captura("App_DescargasFila$s"); boton(Boton.A); captura("App_DescargasAcciones$s") } }
}
