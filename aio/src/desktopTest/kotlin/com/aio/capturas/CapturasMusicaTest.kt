@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.capturas

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.configuracion.PaginaAjustes
import com.aio.datos.MotorMusicaMuestra
import com.aio.entrada.Boton
import com.aio.prueba.enHiloUi
import com.aio.musica.DestinoMusica
import com.aio.musica.EstiloMusica
import com.aio.musica.apartadosMusica
import com.aio.musica.PanelFiltrar
import com.aio.musica.PruebaMusica
import com.aio.musica.RefColeccion
import com.aio.musica.TipoColeccion
import com.aio.shell.Seccion
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import org.jetbrains.skia.Color as ColorSkia
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface
import java.io.File
import java.nio.file.Files
import kotlin.test.Test

/**
 * Cada pantalla de cada estilo de Música dentro de AIO, en 16:9 y 16:10 (Musica_<Estilo>_<Pantalla>[_1610].png). Las portadas
 * son dibujos hechos aquí (para que se vean las tarjetas y el fondo desenfocado).
 */
class CapturasMusicaTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }

    private fun capturar(nombre: String, seccion: Seccion = Seccion.Musica, preparar: PruebaMusica.(EstiloMusica) -> Unit) {
        for (estilo in EstiloMusica.entries) for (alto in listOf(810, 900)) {
            PruebaMusica.probar(estilo, alto, seccion, Portadas::de) { preparar(estilo); cuadros(20); captura("Musica_${estilo.name}_$nombre") }
        }
    }

    @Test fun inicio() = capturar("Inicio") { boton(Boton.Derecha) }
    @Test fun buscar() = capturar("Buscar") { m.irA(DestinoMusica.Buscar); m.busqueda = "luces apagadas"; esperarBusqueda() }
    @Test fun buscarVacio() = capturar("BuscarVacio") { m.irA(DestinoMusica.Buscar) }
    @Test fun buscarConTeclado() = capturar("BuscarTeclado") { boton(Boton.Y) }
    @Test fun album() = capturar("Album") { m.abrirColeccion(RefColeccion(TipoColeccion.Album, "OLAKruta57", "Ruta 57")); cuadros(); irA("c:OLAKruta57:1") }
    @Test fun playlist() = capturar("Playlist") { m.irAColeccion(RefColeccion(TipoColeccion.Playlist, "importada", "Mi playlist importada")) }
    @Test fun artista() = capturar("Artista") { m.abrirArtista("UCsatelites", "Los Satélites") }
    @Test fun biblioteca() = capturar("Biblioteca") { m.irA(DestinoMusica.Artistas) }
    @Test fun explorar() = capturar("Explorar") { m.irA(DestinoMusica.Descubrir) }
    @Test fun reproduciendo() = capturar("Reproduciendo") { boton(Boton.LB) }
    @Test fun letras() = capturar("Letras") { es -> m.alternarLetras(es) }
    @Test fun cola() = capturar("Cola") { es -> m.alternarCola(es) }
    @Test fun volumen() = capturar("Volumen") { elegir("rep:volumen") }
    @Test fun opciones() = capturar("Opciones") { m.abrirColeccion(RefColeccion(TipoColeccion.Album, "OLAKruta57", "Ruta 57")); cuadros(); irA("c:OLAKruta57:1"); boton(Boton.RB) }
    @Test fun filtrar() = capturar("Filtrar") {
        m.irAColeccion(RefColeccion(TipoColeccion.Playlist, "importada", "Mi playlist importada")); cuadros()
        m.filtrar = PanelFiltrar("c:Playlist:importada", canciones = true)
    }
    @Test fun importar() = capturar("Importar") { m.importar = ""; motor.importar("https://music.youtube.com/playlist?list=PLmanejar") }
    @Test fun mini() = capturar("Mini", Seccion.Juegos) { mantener(Boton.L3) }
    @Test fun miniCola() = capturar("MiniCola", Seccion.Juegos) { mantener(Boton.L3); elegir("mini:cola") }

    private fun PruebaMusica.esperarBusqueda() { repeat(4) { Thread.sleep(150); cuadros(4) } }

    private fun ajustes(nombre: String, pagina: PaginaAjustes, ajustar: (MotorMusicaMuestra) -> Unit = {}) = enHiloUi {
        val registro = RegistroMedidas()
        val motor = MotorMusicaMuestra().also(ajustar)
        val escena = ImageComposeScene(1440, 810, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) {
                ConEstiloBase { val todos = apartadosMusica(motor); MarcoEn(listOf(pagina).plus(todos.keys - pagina).associateWith { todos.getValue(it) }) }
            }
        }
        try {
            escena.render(0); escena.render(1_000_000L)
            val imagen = escena.render(741_000_000L)
            File(salida, "$nombre.png").writeBytes(imagen.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            File(salida, "$nombre.medidas.json").writeText(registro.json())
        } finally { escena.close() }
    }

    @Test fun ajustesAspecto() = ajustes("MusicaAjustes__aspecto", PaginaAjustes.MusicaAspecto)
    @Test fun ajustesDescargas() = ajustes("MusicaAjustes", PaginaAjustes.MusicaDescargas)
    @Test fun ajustesReproduccion() = ajustes("MusicaAjustes__reproduccion", PaginaAjustes.MusicaReproduccion)
    @Test fun ajustesLetras() = ajustes("MusicaAjustes__letras", PaginaAjustes.MusicaLetras) { it.cambiarAjustes { a -> a.copy(traduccion = true) } }
    @Test fun ajustesPc() = ajustes("MusicaAjustes__pc", PaginaAjustes.MusicaPc)
    @Test fun ajustesCuenta() = ajustes("MusicaAjustes__cuenta", PaginaAjustes.MusicaCuenta)
    @Test fun ajustesMini() = ajustes("MusicaAjustes__mini", PaginaAjustes.MusicaMini)
}

/** Portadas de prueba: degradados y figuras de colores, una por id. */
internal object Portadas {
    private val carpeta by lazy { Files.createTempDirectory("aio-portadas").toFile().apply { deleteOnExit() } }

    fun de(id: String): String {
        val n = id.hashCode() and 0x7fffffff
        val f = File(carpeta, "$n.png")
        if (!f.exists()) f.writeBytes(dibujar(n))
        return f.absolutePath
    }

    private fun tono(h: Int, s: Float, v: Float) = ColorSkia.makeARGB(255, 0, 0, 0) or (java.awt.Color.HSBtoRGB(h / 360f, s, v) and 0xFFFFFF)

    private fun dibujar(n: Int): ByteArray {
        val lado = 480f
        val h = n % 360
        val sup = Surface.makeRasterN32Premul(lado.toInt(), lado.toInt())
        val a = tono(h, 0.75f, 0.85f)
        val b = tono((h + 70) % 360, 0.8f, 0.35f)
        val c = tono((h + 190) % 360, 0.65f, 0.95f)
        sup.canvas.drawRect(Rect.makeWH(lado, lado), Paint().apply { shader = Shader.makeLinearGradient(0f, 0f, lado, lado, org.jetbrains.skia.Gradient(org.jetbrains.skia.Gradient.Colors(arrayOf(org.jetbrains.skia.Color4f(a), org.jetbrains.skia.Color4f(b)), null, org.jetbrains.skia.FilterTileMode.CLAMP))) })
        val r = java.util.Random(n.toLong())
        repeat(3) { sup.canvas.drawCircle(r.nextFloat() * lado, r.nextFloat() * lado, 60f + r.nextFloat() * 120f, Paint().apply { color = c; alpha = 150 }) }
        sup.canvas.drawRect(Rect.makeXYWH(0f, lado * 0.62f, lado, 18f), Paint().apply { color = ColorSkia.WHITE; alpha = 190 })
        return sup.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes
    }
}
