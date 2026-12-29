package com.aio.capturas

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.cine.EscenaCine
import com.aio.cine.EstadoCine
import com.aio.cine.FilaSeguir
import com.aio.cine.FilasBuscar
import com.aio.cine.FilasFicha
import com.aio.cine.ImagenesMuestra
import com.aio.cine.PantallaCine
import com.aio.cine.PestanaCine
import com.aio.cine.calendario.CalendarioCine
import com.aio.cine.calendario.FilasCalendario
import com.aio.cine.calendario.FuentesFalsas
import com.aio.cine.calendario.SeguidosCine
import com.aio.cine.calendarioDe
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MuestraCine
import com.aio.datos.SinFuentesCalendario
import com.aio.prueba.enHiloUi
import com.aio.ui.ConEstiloBase
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.time.Instant
import kotlin.test.Test

/** Un calendario de ejemplo con sus imágenes dibujadas (en lugar de las de TMDB), a la hora [ahora]. */
internal fun calendarioConImagenes(imagenes: ImagenesMuestra, ahora: String): CalendarioCine {
    val f = File.createTempFile("cine-calendario", ".json").apply { deleteOnExit() }
    calendarioDe(FuentesFalsas.ejemplo { id, n, c -> imagenes.poster(id, n, c.toInt()) }, ahora, archivo = f)
    val colores = listOf(0xFF2E4A3A, 0xFF3A4A5A, 0xFF7A5A2E, 0xFF2E5F7A, 0xFF7A2E2E, 0xFF4A4F5C, 0xFF6B3A2E, 0xFF5A2E6B)
    f.writeText(f.readText().replace(Regex("https:(?:\\\\?/)+image[^\"]*?/([A-Za-z0-9_]+)\\.jpg")) { m -> imagenes.fondo(m.groupValues[1], colores[(m.groupValues[1].hashCode() and 0xFFFF) % colores.size].toInt()) })
    return CalendarioCine(SinFuentesCalendario, SeguidosCine(null), f) { Instant.parse(ahora) }
}

/**
 * Las pantallas de Cine con lo de muestra y con imágenes dibujadas aquí, en 16:9 (1440×810) y 16:10 (1440×900), para
 * compararlas con los cuadros del video de NuvioTVOS (build/aio-capturas/Cine*.png).
 */
class CapturasCineTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }
    private val imagenes = ImagenesMuestra(salida.resolve("muestra"))

    private fun capturar(nombre: String, espera: Long = 900, preparar: (EstadoCine) -> Unit = {}, motor: (MotorCineMuestra) -> Unit = {}, antes: EscenaCine.() -> Unit = {}) = enHiloUi {
        for ((alto, sufijo) in listOf(810 to "", 900 to "-1610")) {
            EscenaCine(MotorCineMuestra(imagenes).also(motor), EstadoCine().also(preparar), calendarioConImagenes(imagenes, "2026-12-21T18:00:00Z"), alto = alto).use { e ->
                e.cuadros(2)
                e.antes()
                e.esperar(espera)
                e.guardar(salida.resolve("$nombre$sufijo.png"))
            }
        }
    }

    @Test fun inicio() = capturar("CineInicio")
    @Test fun inicioAbierto() = capturar("CineInicioAbierto", 4300) { foco.enfocar("cinemeta:movie:top", 2) }
    @Test fun inicioColeccion() = capturar("CineInicioColeccion") { foco.enfocar("coleccion:plataformas", 1) }
    @Test fun inicioSinEncabezado() = capturar("CineInicioSinPortada", preparar = {}, motor = { it.inicio = it.inicio.copy(conEncabezado = false) })
    @Test fun inicioPestanas() = capturar("CineInicioPestanas") { foco.enfocar(com.aio.cine.FilaPestanas, 0) }
    @Test fun fichaSerie() = capturar("CineFicha", preparar = { it.abrirFicha(MuestraCine.tlou) })
    @Test fun fichaEpisodios() = capturar("CineFichaEpisodios", 1400, { it.abrirFicha(MuestraCine.tlou) }) { foco.enfocar(FilasFicha.Episodios, 2) }
    @Test fun fichaReparto() = capturar("CineFichaReparto", 1400, { it.abrirFicha(MuestraCine.tlou) }) { foco.enfocar(FilasFicha.Reparto, 1) }
    @Test fun fichaMas() = capturar("CineFichaMas", 1400, { it.abrirFicha(MuestraCine.tlou) }) { foco.enfocar(FilasFicha.Mas, 1) }
    @Test fun fichaPelicula() = capturar("CineFichaPelicula", preparar = { it.abrirFicha(MuestraCine.dune) })
    @Test fun persona() = capturar("CinePersona", preparar = { it.abrir(PantallaCine.Persona(MuestraCine.ficha.reparto.first())) })
    @Test fun compania() = capturar("CineCompania", preparar = { it.abrir(PantallaCine.Compania(MuestraCine.ficha.cadenas.first())) })
    @Test fun carpeta() = capturar("CineCarpeta", preparar = { it.abrir(PantallaCine.Carpeta("plataformas", "max")) })
    @Test fun buscar() = capturar("CineBuscar", preparar = { it.pestana = PestanaCine.Buscar })
    @Test fun descubrir() = capturar("CineDescubrir", preparar = { it.pestana = PestanaCine.Buscar }) { foco.enfocar(FilasBuscar.Descubrir, 8) }
    @Test fun buscarResultados() = capturar("CineBuscarResultados", preparar = { it.pestana = PestanaCine.Buscar; it.busqueda = "dune" }) { cuadros(2); foco.enfocar(FilasBuscar.Mejor, 0) }
    @Test fun buscarFilas() = capturar("CineBuscarFilas", preparar = { it.pestana = PestanaCine.Buscar; it.busqueda = "dune" }) { cuadros(2); foco.enfocar(FilasBuscar.Series, 1) }
    @Test fun buscarPersonas() = capturar("CineBuscarPersonas", preparar = { it.pestana = PestanaCine.Buscar; it.busqueda = "dune"; it.buscar.tipo = com.aio.cine.FiltroBuscar.Personas }) { cuadros(2); foco.enfocar(FilasBuscar.Personas, 1) }
    @Test fun buscarFiltros() = capturar("CineBuscarFiltros", preparar = { it.pestana = PestanaCine.Buscar; it.busqueda = "dune"; it.buscar.minimo = 7 }) { cuadros(2); boton(com.aio.entrada.Boton.Y, com.aio.entrada.Boton.Derecha, com.aio.entrada.Boton.A) }
    @Test fun buscarFiltrado() = capturar("CineBuscarFiltrado", preparar = { it.pestana = PestanaCine.Buscar; it.busqueda = "dune"; it.buscar.minimo = 7; it.buscar.tipo = com.aio.cine.FiltroBuscar.Peliculas }) { cuadros(2); boton(com.aio.entrada.Boton.Y) }
    @Test fun biblioteca() = capturar("CineBiblioteca", preparar = { it.pestana = PestanaCine.Biblioteca }) { foco.enfocar(foco.filas.last().clave, 9) }
    @Test fun calendarioMes() = capturar("CineCalendario", preparar = { it.pestana = PestanaCine.Calendario })
    @Test fun calendarioDiaAbierto() = capturar("CineCalendarioDia", 4200, { it.pestana = PestanaCine.Calendario; it.calendario.dia = java.time.LocalDate.parse("2026-12-25") }) { foco.recordar(FilasCalendario.Mes, 24) }
    @Test fun calendarioLista() = capturar("CineCalendarioLista", preparar = { it.pestana = PestanaCine.Calendario }) { boton(com.aio.entrada.Boton.A); boton(com.aio.entrada.Boton.Abajo); boton(com.aio.entrada.Boton.Abajo) }
    @Test fun fuentes() = capturar("CineFuentes", preparar = { it.abrir(PantallaCine.Fuentes(1)) })
    @Test fun fuentesNuevas() = capturar("CineFuentesNuevas", preparar = { it.abrir(PantallaCine.Fuentes(1)) }) {
        boton(com.aio.entrada.Boton.Abajo)
        val f = motor.fuentes
        motor.fuentes = f.copy(fuentes = (0..26).map { com.aio.cine.FuenteCine(it, "MediaFusion", "Nueva $it", clave = "n$it") } + f.fuentes.map { it.copy(id = it.id + 27, clave = it.clave) })
    }
    @Test fun fuentesBuscando() = capturar("CineFuentesBuscando", preparar = { it.abrir(PantallaCine.Fuentes(1)) }, motor = { it.fuentes = it.fuentes.copy(fuentes = emptyList(), grupos = it.fuentes.grupos.map { g -> g.copy(cantidad = 0, cargando = true) }, carga = com.aio.cine.EstadoCarga.Cargando) })
    @Test fun fuentesPreparando() = capturar("CineFuentesPreparando", preparar = { it.abrir(PantallaCine.Fuentes(1)) }, motor = { it.fuentes = it.fuentes.copy(preparando = true, mensajePreparando = "Preparando el enlace…") })
    @Test fun menu() = capturar("CineMenu") { foco.enfocar(FilaSeguir, 0); boton(com.aio.entrada.Boton.X) }
    @Test fun colecciones() = capturar("CineColecciones", preparar = { it.abrir(PantallaCine.Colecciones); it.importarColecciones = MuestraCine.jsonColecciones })
    @Test fun descargas() = capturar("CineDescargas", preparar = { it.abrir(PantallaCine.Descargas) })
    @Test fun complementos() = capturar("CineComplementos", preparar = { it.abrir(PantallaCine.Complementos) })

    /** Cine dentro de Configuración: los 60 FPS y, debajo, las filas del motor. */
    @Test fun ajustes() = capturarAjustes("AjustesCine", com.aio.cine.PaginaCine.SesentaFps, "ls:auto")

    @Test fun ajustesPerfil() = capturarAjustes("AjustesCine__perfil", com.aio.cine.PaginaCine.SesentaFps, "ls:perfil", panel = true)

    @Test fun ajustesDeSubtitulos() = capturarAjustes("AjustesCineSubtitulos", com.aio.cine.PaginaCine.Idiomas, "fuente")

    private fun capturarAjustes(nombre: String, pagina: com.aio.cine.PaginaCine, ajuste: String, panel: Boolean = false) = enHiloUi {
        val registro = RegistroMedidas()
        val motor = MotorCineMuestra()
        val preferencias = com.aio.juegos.PreferenciasJuegos()
        val escena = ImageComposeScene(1440, 810, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) {
                ConEstiloBase {
                    val paginas = (listOf(pagina) + com.aio.cine.PaginaCine.entries).distinct().associateWith {
                        if (it == com.aio.cine.PaginaCine.SesentaFps) com.aio.configuracion.apartadoSesentaFps(preferencias)
                        else com.aio.configuracion.ContenidoPagina(motor.ajustes(it))
                    }
                    MarcoEn(paginas, ajuste, panel)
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
