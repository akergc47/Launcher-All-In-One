@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.novedades

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.aio.app.AjustesGenerales
import com.aio.app.AppAio
import com.aio.app.Encima
import com.aio.app.EstadoAio
import com.aio.configuracion.PaginaAjustes
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MotorMusicaMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.time.LocalDate
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Novedades: qué falta por leer, la ventana que sale una sola vez por versión, el respaldo con las notas del Release y sus pantallas. */
class NovedadesTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }

    private fun v(version: String, n: Int = 2) = VersionNovedades(version, LocalDate.parse("2026-12-25"), List(n) { Novedad(TipoNovedad.entries[it % 3], "Cambio $it de $version") })
    private fun compilacion(n: Int) = VersionNovedades("$n", null, listOf(Novedad(TipoNovedad.MEJORADO, "Mensaje de $n")), n)

    private class Caja(var vistas: NovedadesVistas = NovedadesVistas()) {
        fun estado(l: List<VersionNovedades>, r: VersionNovedades? = null) = EstadoNovedades({ vistas }) { vistas = it }.apply { poner(l, r) }
    }

    @Test fun elArchivoDeLaAppEstaBienEscrito() {
        val texto = javaClass.classLoader.getResourceAsStream("aio/novedades.json")!!.use { it.readBytes().toString(Charsets.UTF_8) }
        val l = ArchivoNovedades.leer(texto)
        val crudo = org.json.JSONObject(texto).getJSONArray("versiones")
        assertEquals(crudo.length(), l.size, "no se descartó ninguna versión")
        assertEquals((0 until crudo.length()).sumOf { crudo.getJSONObject(it).getJSONArray("entradas").length() }, l.sumOf { it.entradas.size }, "ni ningún renglón")
        assertTrue(l.all { it.fecha != null && it.entradas.all { e -> e.texto.length in 10..140 } })
        assertEquals(l.map { it.version }.distinct(), l.map { it.version })
        assertTrue(l.zipWithNext().all { (a, b) -> a.fecha!! >= b.fecha!! })
    }

    @Test fun leeEnOrdenEIgnoraLoMalEscrito() {
        val l = ArchivoNovedades.leer("""{"versiones":[{"version":"1.9","fecha":"x","entradas":[{"tipo":"nuevo","texto":" a "},{"tipo":"RARO","texto":"b"},{"tipo":"MEJORADO","texto":""}]},{"version":"1.10","entradas":[{"tipo":"CORREGIDO","texto":"c"}]},{"version":"2","entradas":[]}]}""")
        assertEquals(listOf("1.10", "1.9"), l.map { it.version })
        assertEquals(listOf(Novedad(TipoNovedad.NUEVO, "a")), l[1].entradas)
        assertTrue(ArchivoNovedades.leer("no es json").isEmpty() && ArchivoNovedades.leer("").isEmpty())
    }

    @Test fun laVentanaSaleUnaSolaVezPorVersion() {
        val c = Caja(NovedadesVistas(leida = "1.3", ventana = "1.3"))
        c.estado(listOf(v("1.4"), v("1.3"))).let { e ->
            e.alAbrir(usuarioNuevo = false)
            assertTrue(e.ventana)
            assertEquals(2, e.sinLeer)
            e.cerrarVentana()
            assertEquals(2, e.sinLeer, "«Continuar» no las da por leídas: la insignia sigue en el menú")
        }
        // la segunda vez que se abre, ya no
        c.estado(listOf(v("1.4"), v("1.3"))).let { e -> e.alAbrir(false); assertFalse(e.ventana); assertEquals(2, e.sinLeer); e.marcarLeidas(); assertEquals(0, e.sinLeer) }
        c.estado(listOf(v("1.4"), v("1.3"))).let { e -> e.alAbrir(false); assertFalse(e.ventana); assertEquals(0, e.sinLeer) }
        // con otra versión, otra vez
        c.estado(listOf(v("1.5", 3), v("1.4"), v("1.3"))).let { e -> e.alAbrir(false); assertTrue(e.ventana); assertEquals(3, e.sinLeer) }
    }

    @Test fun siSeSaltoVersionesCuentanTodasYQuienVieneDeAntesVeLaUltima() {
        val l = listOf(v("1.4"), v("1.3", 3), v("1.2"))
        assertEquals(listOf("1.4", "1.3"), Caja(NovedadesVistas(leida = "1.2")).estado(l).pendientes().map { it.version })
        // actualizó desde un AIO que todavía no tenía Novedades
        assertEquals(listOf("1.4"), Caja().estado(l).pendientes().map { it.version })
        // y regresar a una versión anterior no enseña nada
        assertEquals(0, Caja(NovedadesVistas(leida = "1.5")).estado(l).sinLeer)
    }

    @Test fun aQuienLaAcabaDeInstalarNoLeSaleNada() {
        val c = Caja()
        c.estado(listOf(v("1.4"))).let { e -> e.alAbrir(usuarioNuevo = true); assertFalse(e.ventana); assertEquals(0, e.sinLeer) }
        c.estado(listOf(v("1.4"))).let { e -> e.alAbrir(false); assertFalse(e.ventana, "ni la siguiente vez") }
    }

    @Test fun sinVersionNuevaEnElArchivoSeUsanLasNotasDelRelease() {
        val c = Caja(NovedadesVistas(leida = "1.4", compilacion = 230, desde = 230, ventana = "1.4"))
        c.estado(listOf(v("1.4")), compilacion(230)).let { e -> e.alAbrir(false); assertFalse(e.ventana, "la misma compilación"); assertEquals(listOf("1.4"), e.todas.map { it.version }) }
        c.estado(listOf(v("1.4")), compilacion(231)).let { e ->
            e.alAbrir(false)
            assertTrue(e.ventana); assertEquals("c231", e.pendientes().single().id)
            assertEquals(listOf("Compilación 231", "Versión 1.4"), e.todas.map { it.nombre })
            e.marcarLeidas(); assertEquals(0, e.sinLeer)
            assertEquals("Compilación 231", e.todas.first().nombre, "se queda en la lista")
        }
        // si el archivo sí trae una versión nueva, manda ella
        c.estado(listOf(v("1.5"), v("1.4")), compilacion(232)).let { e ->
            e.alAbrir(false); assertTrue(e.ventana); assertEquals("1.5", e.pendientes().single().version); assertEquals(listOf("1.5", "1.4"), e.todas.map { it.version })
            e.marcarLeidas(); assertEquals(0, e.sinLeer, "y sus notas no salen después como otra novedad"); assertEquals(listOf("1.5", "1.4"), e.todas.map { it.version })
        }
    }

    @Test fun elTipoDeUnaNotaSaleDeComoEmpieza() {
        val n = ArchivoNovedades.deNotas(listOf("- Corrige el teclado", "Agrega guías", "Etapa 30: varias cosas", "", "Etapa 30: varias cosas"))
        assertEquals(listOf(TipoNovedad.CORREGIDO, TipoNovedad.NUEVO, TipoNovedad.MEJORADO), n.map { it.tipo })
        assertEquals("Corrige el teclado", n[0].texto)
    }

    @Test fun seGuardaYUnArchivoViejoNoEstorba() {
        val g = AjustesGenerales().apply { novedades = NovedadesVistas("1.4", 231, 230, "c231"); guiasVistas = setOf("b", "a") }
        val leido = AjustesGenerales().apply { leer(Properties().also(g::escribir)) }
        assertEquals(g.novedades, leido.novedades); assertEquals(setOf("a", "b"), leido.guiasVistas)
        AjustesGenerales().apply { leer(Properties()) }.let { assertEquals(NovedadesVistas(), it.novedades); assertTrue(it.guiasVistas.isEmpty()) }
    }

    // ───────────── En la app ─────────────

    private class Prueba(val e: ImageComposeScene, val estado: EstadoAio, val d: Despachador, val registro: RegistroMedidas) {
        var t = 0L
        fun cuadros(n: Int) = repeat(n) { t += 16_666_667L; e.render(t) }
        fun boton(vararg b: Boton) = b.forEach { d.enviar(EventoEntrada(it, TipoEvento.Pulsar, Aparato.Control)); d.enviar(EventoEntrada(it, TipoEvento.Soltar, Aparato.Control)); cuadros(3) }
        fun texto(t: String) = registro.todas().firstOrNull { it.valor == t }
        fun clic(t: String) {
            val m = texto(t) ?: error("no está «$t»")
            val p = Offset(m.x + m.ancho / 2, m.y + m.alto / 2)
            e.sendPointerEvent(PointerEventType.Move, p); e.sendPointerEvent(PointerEventType.Press, p, button = PointerButton.Primary); e.sendPointerEvent(PointerEventType.Release, p, button = PointerButton.Primary); cuadros(3)
        }
    }

    private fun probar(ancho: Int = 1440, alto: Int = 810, vistas: NovedadesVistas = NovedadesVistas(leida = "1.3"), cuerpo: Prueba.() -> Unit) = enHiloUi {
        val estado = EstadoAio(persistir = false).apply { generales.novedades = vistas; novedades.poner(novedades.todas) }
        val d = Despachador(); val registro = RegistroMedidas()
        val e = ImageComposeScene(ancho, alto, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) { AppAio(cine = MotorCineMuestra(), musica = MotorMusicaMuestra(), abrirEnlace = {}, estado = estado, despachador = d) }
        }
        try { Prueba(e, estado, d, registro).apply { cuadros(3) }.cuerpo() } finally { e.close() }
    }

    private fun Prueba.guardar(n: String) = File(salida, "$n.png").writeBytes(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes)

    @Test fun laVentanaSeManejaConElControlYNadaPasaALaPantallaDeAtras() = probar {
        estado.novedades.alAbrir(false); cuadros(25)
        assertTrue(texto("Esto es lo nuevo") != null)
        guardar("Novedades_Ventana")
        val antes = estado.enfocadoInicio
        boton(Boton.Derecha, Boton.Abajo, Boton.Guia)
        assertEquals(antes, estado.enfocadoInicio); assertFalse(estado.menuPrincipal)
        boton(Boton.B)
        assertFalse(estado.novedades.ventana); assertFalse(estado.menuPrincipal, "B solo cierra la ventana"); assertEquals(Encima.Nada, estado.encima)
        assertTrue(estado.novedades.sinLeer > 0)
        boton(Boton.Derecha); assertEquals(antes + 1, estado.enfocadoInicio, "y el Inicio sigue")
    }

    @Test fun deLaVentanaALaPantallaYDeRegreso() = probar {
        estado.novedades.alAbrir(false); cuadros(25)
        boton(Boton.A)
        assertEquals(Encima.Novedades, estado.encima); assertEquals(0, estado.novedades.sinLeer, "al verlas quedan leídas")
        cuadros(10); guardar("Novedades_Pantalla")
        val versiones = estado.novedades.todas
        assertTrue(versiones.all { v -> registro.todas().any { it.valor == v.nombre } })
        assertTrue(texto(versiones[0].entradas[0].texto) != null)
        boton(Boton.Abajo)
        assertTrue(texto(versiones[1].entradas[0].texto) != null, "↓ enseña la versión anterior")
        // la 1.3 trae más de lo que cabe
        val larga = versiones.first { it.version == "1.3" }
        while (texto(larga.entradas[0].texto) == null) boton(Boton.Abajo)
        // A entra a su lista, ↓ la recorre y B regresa a las versiones
        val y = texto(larga.entradas[0].texto)!!.y
        boton(Boton.A, Boton.Abajo); cuadros(20)
        assertTrue(texto(larga.entradas[0].texto)!!.y < y, "se desplaza")
        guardar("Novedades_PantallaLista")
        boton(Boton.B); assertEquals(Encima.Novedades, estado.encima)
        clic(versiones[1].nombre); assertTrue(texto(versiones[1].entradas[0].texto) != null, "con el ratón o el dedo")
        boton(Boton.B)
        assertEquals(Encima.Nada, estado.encima); assertEquals(Seccion.Inicio, estado.seccion)
    }

    @Test fun conElDedoOElRatonLaVentanaTambien() = probar {
        estado.novedades.alAbrir(false); cuadros(25)
        clic("Continuar"); assertFalse(estado.novedades.ventana)
    }

    @Test fun elMenuLateralLasAnunciaYSuDesplegableLasDaPorLeidas() = probar {
        val n = estado.novedades.sinLeer
        boton(Boton.Guia); cuadros(20)
        assertTrue(texto("NUEVO · $n") != null)
        while (texto("Ver todas las novedades") == null) { boton(Boton.Abajo); if (registro.todas().any { it.valor == "Novedades" }) boton(Boton.Derecha); if (texto("Ver todas las novedades") == null) boton(Boton.Izquierda) }
        cuadros(5)
        assertTrue(texto(estado.novedades.todas.first().entradas[0].texto) != null, "lo principal, ahí mismo")
        assertTrue(texto("NUEVO · $n") != null, "mientras se leen, la insignia sigue")
        guardar("Novedades_Menu")
        boton(Boton.B); cuadros(3)
        assertEquals(0, estado.novedades.sinLeer); assertTrue(texto("NUEVO · $n") == null)
        boton(Boton.Derecha, Boton.A)
        assertEquals(Encima.Novedades, estado.encima); assertFalse(estado.menuPrincipal)
    }

    @Test fun enOtrasResolucionesCabeTodo() {
        for ((w, h) in listOf(2560 to 1600, 1280 to 720, 2560 to 1080)) probar(w, h) {
            estado.novedades.alAbrir(false); cuadros(25)
            val m = registro.todas().first { it.valor == "ventanaNovedades" }
            assertTrue(m.y >= 0 && m.y + m.alto <= h && m.x >= 0 && m.x + m.ancho <= w, "$w×$h: $m")
            assertTrue(texto("Aparece una sola vez por versión. Siempre puedes volver a verlo en Novedades.") != null)
        }
    }

    @Test fun ayudaEnConfiguracionTambienLasAbre() = probar {
        estado.abrirConfiguracion(PaginaAjustes.Ayuda, ajuste = "verNovedades"); cuadros(30)
        guardar("Configuracion_Ayuda")
        boton(Boton.A)
        assertEquals(Encima.Novedades, estado.encima)
    }
}
