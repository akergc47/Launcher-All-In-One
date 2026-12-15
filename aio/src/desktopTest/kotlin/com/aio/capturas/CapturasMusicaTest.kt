package com.aio.capturas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.datos.MotorMusicaMuestra
import com.aio.musica.EstadoMusica
import com.aio.musica.SeccionMusica
import com.aio.prueba.enHiloUi
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/** Las pantallas de Música con lo de sus ilustraciones (MuestraMusica), para medir.py y comparar.py (build/aio-capturas/Musica*.png). */
class CapturasMusicaTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }

    private fun capturar(nombre: String, alto: Int = 810, escritorio: Boolean = true, enfoque: Any? = null, preparar: (EstadoMusica, MotorMusicaMuestra) -> Unit = { _, _ -> }) = enHiloUi {
        val registro = RegistroMedidas()
        val motor = MotorMusicaMuestra()
        val estado = EstadoMusica()
        preparar(estado, motor)
        val escena = ImageComposeScene(1440, alto, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro, com.aio.shell.LocalModoEscritorio provides escritorio) {
                ConEstiloBase { SeccionMusica(motor, estado, enfoqueInicial = enfoque) }
            }
        }
        try {
            escena.render(0)
            escena.render(1_000_000L)
            val imagen = escena.render(741_000_000L)
            File(salida, "$nombre.png").writeBytes(imagen.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            File(salida, "$nombre.medidas.json").writeText(registro.json())
        } finally {
            escena.close()
        }
    }

    @Test fun inicio() = capturar("MusicaInicio") { _, m -> m.posicionLetraMs = 22_000 }

    @Test fun album() = capturar("MusicaAlbum") { e, _ ->
        e.abrirColeccion(com.aio.musica.RefColeccion(com.aio.musica.TipoColeccion.Album, "OLAKruta57", "Ruta 57"))
        e.menu = com.aio.musica.MenuMusica(
            com.aio.musica.ObjetivoMenu.Cancion(com.aio.datos.MuestraMusica.album[1]), enfocada = 6, submenu = true, enfocadaSub = 0,
            ancla = androidx.compose.ui.geometry.Offset(616f, 392f),
        )
    }

    @Test fun buscar() = capturar("MusicaBuscar") { e, _ ->
        e.irA(com.aio.musica.PestanaMusica.Buscar); e.busqueda = "luces apagadas"
    }

    @Test fun importar() = capturar("MusicaBuscar__importar") { e, m ->
        e.irA(com.aio.musica.PestanaMusica.Buscar); e.busqueda = "luces apagadas"; e.importar = ""
        m.importar("https://music.youtube.com/playlist?list=PLmanejar")
    }

    private fun letras(nombre: String, estilo: com.aio.musica.EstiloLetras) = capturar(nombre) { e, m ->
        e.irA(com.aio.musica.PestanaMusica.Letras)
        m.cambiarAjustes { it.copy(estiloLetras = estilo) }
    }

    @Test fun letrasBrillo() = letras("MusicaLetras", com.aio.musica.EstiloLetras.Brillo)
    @Test fun letrasBloque() = letras("MusicaLetras__estilo1", com.aio.musica.EstiloLetras.Bloque)
    @Test fun letrasKaraoke() = letras("MusicaLetras__estilo2", com.aio.musica.EstiloLetras.Karaoke)
    @Test fun letrasMinimal() = letras("MusicaLetras__estilo3", com.aio.musica.EstiloLetras.Minimal)

    @Test fun bigPicture() = capturar("MusicaBigPicture", escritorio = false, enfoque = "sigue:1:RDmix1") { e, _ ->
        e.menu = com.aio.musica.MenuMusica(
            com.aio.musica.ObjetivoMenu.Lista(com.aio.datos.MuestraMusica.inicio.sigueEscuchando.getOrNull(1) ?: com.aio.datos.MuestraMusica.inicio.sigueEscuchando[0], conEnlace = false),
            enfocada = 0, ancla = androidx.compose.ui.geometry.Offset(470f, 260f),
        )
    }

    /** El mini reproductor sobre un fondo liso (la ilustración lo pone sobre la biblioteca de Juegos). */
    @Test fun mini() = enHiloUi {
        val registro = RegistroMedidas()
        val motor = MotorMusicaMuestra()
        val estado = EstadoMusica()
        val escena = ImageComposeScene(1440, 810, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) {
                ConEstiloBase {
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF0B0D12))) {
                        com.aio.musica.MiniReproductor(motor, estado, cinePausado = true, esquina = 3, alAbrirMusica = {})
                    }
                }
            }
        }
        try {
            escena.render(0); escena.render(1_000_000L)
            val imagen = escena.render(741_000_000L)
            File(salida, "MiniReproductor.png").writeBytes(imagen.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            File(salida, "MiniReproductor.medidas.json").writeText(registro.json())
        } finally { escena.close() }
    }

    private fun ajustes(nombre: String, pagina: Int, ajustar: (MotorMusicaMuestra) -> Unit = {}) = enHiloUi {
        val registro = RegistroMedidas()
        val motor = MotorMusicaMuestra().also(ajustar)
        val escena = ImageComposeScene(1440, 930, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) {
                ConEstiloBase {
                    com.aio.configuracion.MarcoConfiguracion(com.aio.configuracion.SeccionAjustes.Musica, pagina) {
                        com.aio.musica.PaginaAjustesMusica(motor, pagina)
                    }
                }
            }
        }
        try {
            escena.render(0); escena.render(1_000_000L)
            val imagen = escena.render(741_000_000L)
            File(salida, "$nombre.png").writeBytes(imagen.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            File(salida, "$nombre.medidas.json").writeText(registro.json())
        } finally { escena.close() }
    }

    @Test fun ajustesDescargas() = ajustes("MusicaAjustes", 1)
    @Test fun ajustesReproduccion() = ajustes("MusicaAjustes__reproduccion", 0)
    @Test fun ajustesLetras() = ajustes("MusicaAjustes__letras", 2) { it.cambiarAjustes { a -> a.copy(traduccion = true) } }
    @Test fun ajustesPc() = ajustes("MusicaAjustes__pc", 3)
    @Test fun ajustesCuenta() = ajustes("MusicaAjustes__cuenta", 4)
    @Test fun ajustesMini() = ajustes("MusicaAjustes__mini", 5)
}
