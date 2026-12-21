package com.aio.capturas

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.cine.EnFila
import com.aio.cine.EstadoCine
import com.aio.cine.PestanaCine
import com.aio.cine.SeccionCine
import com.aio.datos.MotorCineMuestra
import com.aio.prueba.enHiloUi
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/**
 * Las pantallas de Cine con lo de sus ilustraciones (MuestraCine) y lo enfocado en ellas, para revisarlas con
 * medir.py y comparar.py (build/aio-capturas/Cine*.png).
 */
class CapturasCineTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }

    private fun capturar(nombre: String, enfoque: Any?, alto: Int = 900, preparar: (EstadoCine) -> Unit) = enHiloUi {
        val registro = RegistroMedidas()
        val motor = MotorCineMuestra()
        val estado = EstadoCine().also(preparar)
        val escena = ImageComposeScene(1440, alto, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) {
                ConEstiloBase { SeccionCine(motor, estado, enfoqueInicial = enfoque) }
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

    @Test fun descargas() = capturar("CineDescargas", com.aio.cine.EnDescarga("d2")) { it.pestana = PestanaCine.Descargas }

    @Test fun biblioteca() = capturar("CineBiblioteca", EnFila(com.aio.cine.FilaBiblioteca, 12)) { it.pestana = PestanaCine.Biblioteca }

    @Test fun buscar() = capturar("CineBuscar", EnFila("buscar:movie", 1)) { it.pestana = PestanaCine.Buscar; it.busqueda = "dune" }

    @Test fun colecciones() = capturar("CineColecciones", "col:archivo") {
        it.pestana = PestanaCine.Colecciones; it.importarColecciones = com.aio.datos.MuestraCine.jsonColecciones
    }

    @Test fun complementos() = capturar("CineComplementos", com.aio.cine.EnComplemento(1), alto = 1000) {
        it.pestana = PestanaCine.Complementos
        it.moviendo = com.aio.cine.MovimientoComplemento("https://torrentio.strem.fun/manifest.json", 1, 1)
    }

    @Test fun ficha() = capturar("CineFicha", EnFila(com.aio.cine.FilaEpisodios, 2)) {
        it.abrir(com.aio.cine.PantallaCine.Ficha("series", com.aio.datos.MuestraCine.tlou.id, "The Last of Us", "Inicio › Seguir viendo"))
    }

    @Test fun fuentes() = capturar("CineFuentes", com.aio.cine.EnFuente(0)) {
        it.abrir(com.aio.cine.PantallaCine.Ficha("series", com.aio.datos.MuestraCine.tlou.id, "The Last of Us", "Inicio"))
        it.abrir(com.aio.cine.PantallaCine.Fuentes(1))
    }

    @Test fun inicio() = capturar("CineInicio", EnFila("cinemeta:movie:top", 2)) { it.pestana = PestanaCine.Inicio }

    /** Configuración › Cine como en AjustesCine.dc.html (1440×1480, «Probar con un video de muestra» enfocado). */
    @Test fun ajustes() = capturarAjustes("AjustesCine", com.aio.cine.PaginaCine.SesentaFps, "ls:probar", 1480)

    @Test fun ajustesDeSubtitulos() = capturarAjustes("AjustesCineSubtitulos", com.aio.cine.PaginaCine.Subtitulos, "aj:fuente", 900)

    private fun capturarAjustes(nombre: String, pagina: com.aio.cine.PaginaCine, enfoque: Any, alto: Int) = enHiloUi {
        val registro = RegistroMedidas()
        val motor = MotorCineMuestra()
        val preferencias = com.aio.juegos.PreferenciasJuegos()
        val mapa = com.aio.entrada.MapaEnfoque().apply { enfocado = enfoque }
        val escena = ImageComposeScene(1440, alto, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro, com.aio.entrada.LocalMapaEnfoque provides mapa) {
                ConEstiloBase {
                    com.aio.configuracion.PantallaAjustesCine(pagina, motor.ajustes(pagina), preferencias, "Ctrl + Alt + S", capturando = false, marco = marcoCine(pagina))
                }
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
}
