@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.cine.PaginaCine
import com.aio.configuracion.CapaConEfecto
import com.aio.configuracion.GrupoAjustes
import com.aio.configuracion.ClaveAjuste
import com.aio.configuracion.PaginaAjustes
import com.aio.configuracion.PalabrasAjustes
import com.aio.configuracion.claveDe
import com.aio.configuracion.seccionDeAjustes
import com.aio.configuracion.buscarAjustes
import com.aio.configuracion.normalizar
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.prueba.enHiloUi
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Configuración en una sola lista: con el control se recorre entera, LB/RB saltan de sección y LT/RT de apartado, ← → cambian
 * valores, B sale (o cierra el panel), se abre por nombre en el ajuste y el buscador encuentra cualquier fila.
 */
class ConfiguracionTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }

    private class Prueba(val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio) {
        val nav get() = estado.ajustes
        fun pintar() { e.render(0); e.render(0) }
        /** Hasta que llegan todos los apartados. */
        fun completa() { repeat(30) { e.render(0) } }
        fun boton(b: Boton) {
            d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control))
            d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control))
            pintar()
        }
        fun tecla(k: Key) {
            e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown))
            e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp))
            pintar()
        }
    }

    private fun probar(ancho: Int = 1440, alto: Int = 810, registro: RegistroMedidas? = null, preparar: EstadoAio.() -> Unit = {}, cuerpo: Prueba.() -> Unit) = enHiloUi {
        val estado = EstadoAio(persistir = false).apply(preparar)
        val d = Despachador()
        val e = ImageComposeScene(ancho, alto, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) {
                AppAio(
                    cine = com.aio.datos.MotorCineMuestra(), musica = com.aio.datos.MotorMusicaMuestra(), abrirEnlace = {}, estado = estado, despachador = d)
            }
        }
        try { Prueba(e, d, estado).apply { completa() }.cuerpo() } finally { e.close(); System.gc() }
    }

    private fun enConfiguracion(cuerpo: Prueba.() -> Unit) = probar(preparar = { abrirConfiguracion(PaginaAjustes.Aspecto) }, cuerpo = cuerpo)

    @Test fun todoSeRecorreConLaCruceta() = enConfiguracion {
        val vistas = mutableListOf<ClaveAjuste>()
        val total = nav.filas.size
        repeat(total + 5) { if (vistas.lastOrNull() != nav.claveEnfocada) vistas += nav.claveEnfocada; boton(Boton.Abajo) }
        assertEquals(nav.filas.map { it.clave }, vistas, "↓ pasa por todos los ajustes, en orden y sin saltarse ninguno")
        val conFilas = vistas.map { it.pagina }.toSet()
        assertTrue(PaginaAjustes.entries.all { it in conFilas }, "faltan: ${PaginaAjustes.entries - conFilas}")
        // el índice sigue al enfoque
        assertEquals(GrupoAjustes.SistemaDatos, nav.grupo)
        boton(Boton.B)
        assertEquals(Encima.Nada, estado.encima, "B sale de Configuración")
    }

    @Test fun lbRbSaltanDeSeccionYLtRtDeApartado() = enConfiguracion {
        for (g in GrupoAjustes.entries.drop(1)) { boton(Boton.RB); assertEquals(g, nav.grupo, "RB: sección siguiente") }
        boton(Boton.RB)
        assertEquals(GrupoAjustes.PantallaSonido, nav.grupo, "en la última da la vuelta")
        boton(Boton.LB)
        assertEquals(GrupoAjustes.SistemaDatos, nav.grupo)
        nav.abrir(PaginaAjustes.Teclado, ajuste = "tecladoPosicion"); pintar()
        boton(Boton.LT)
        assertEquals(ClaveAjuste(PaginaAjustes.Teclado, "tecladoSolo"), nav.claveEnfocada, "LT: primero al principio del apartado")
        boton(Boton.LT)
        assertEquals(PaginaAjustes.Control, nav.pagina)
        boton(Boton.RT); boton(Boton.RT)
        assertEquals(PaginaAjustes.Puntero, nav.pagina)
        // con el teclado: Q/E y RePág/AvPág
        tecla(Key.E)
        assertEquals(GrupoAjustes.Juegos, nav.grupo)
        tecla(Key.PageDown)
        assertEquals(PaginaAjustes.Tiendas, nav.pagina)
    }

    @Test fun losValoresCambianConIzquierdaYDerecha() = enConfiguracion {
        // un selector: ← → sin abrir nada, y da la vuelta con un toque nuevo
        nav.abrir(PaginaAjustes.Aspecto, ajuste = "color"); pintar()
        boton(Boton.Derecha)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF2F7BFF), estado.acento)
        boton(Boton.Izquierda); boton(Boton.Izquierda)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFEC4899), estado.acento)
        // una barra
        nav.abrir(PaginaAjustes.VideoInicio, ajuste = "videoVolumen"); pintar()
        val v = estado.generales.videoVolumen
        boton(Boton.Izquierda)
        assertEquals(v - 5, estado.generales.videoVolumen)
        repeat(24) { d.enviar(EventoEntrada(Boton.Izquierda, TipoEvento.Repetir, Aparato.Control)); pintar() }
        assertEquals(0, estado.generales.videoVolumen, "no baja de 0")
        // un interruptor: → enciende, ← apaga y A alterna
        nav.abrir(PaginaAjustes.Aspecto, ajuste = "textoGrande"); pintar()
        boton(Boton.Derecha); assertTrue(estado.generales.textoGrande)
        boton(Boton.Derecha); assertTrue(estado.generales.textoGrande)
        boton(Boton.Izquierda); assertFalse(estado.generales.textoGrande)
        boton(Boton.A); assertTrue(estado.generales.textoGrande)
        // A en un selector abre sus opciones con la puesta enfocada
        nav.abrir(PaginaAjustes.Aspecto, ajuste = "formatoHora"); pintar()
        boton(Boton.A)
        assertEquals(1, nav.paneles.size)
        assertEquals("op:${estado.generales.formatoHora.ordinal}", nav.focoDelPanel()?.clave)
        boton(Boton.B)
        assertTrue(nav.paneles.isEmpty()); assertEquals(Encima.Configuracion, estado.encima)
    }

    @Test fun conElMouse() = enConfiguracion {
        fun clic(x: Float, y: Float) {
            e.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Move, androidx.compose.ui.geometry.Offset(x, y)); pintar()
            e.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Press, androidx.compose.ui.geometry.Offset(x, y), button = androidx.compose.ui.input.pointer.PointerButton.Primary)
            e.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Release, androidx.compose.ui.geometry.Offset(x, y), button = androidx.compose.ui.input.pointer.PointerButton.Primary)
            pintar()
        }
        // «Texto grande» es la cuarta fila: su interruptor se cambia con un clic en cualquier parte de la fila
        val y = 84f + 34f + 58.5f * 3 + 29f
        clic(400f, y)
        assertTrue(estado.generales.textoGrande)
        assertEquals("textoGrande", nav.claveEnfocada.clave)
        estado.generales.textoGrande = false; pintar() // (con las letras grandes el índice se corre)
        // la rueda desplaza la lista sin mover el enfoque
        e.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Scroll, androidx.compose.ui.geometry.Offset(500f, 400f), scrollDelta = androidx.compose.ui.geometry.Offset(0f, 5f)); pintar()
        assertEquals("textoGrande", nav.claveEnfocada.clave)
        // el índice salta de sección (Cine es la quinta)
        clic(100f, 84f + 18f + 22f + 15f + 30f * 4 + 8f)
        assertEquals(GrupoAjustes.Cine, nav.grupo)
    }

    @Test fun elBuscadorEncuentraYLlevaAlAjusteConElControl() = enConfiguracion {
        boton(Boton.Y)
        assertTrue(nav.buscando, "Y abre el buscador")
        // escribir con el teclado en pantalla: se simula lo escrito y se confirma con Vista («Buscar»)
        nav.consulta = "vibracion"; pintar()
        boton(Boton.Vista)
        assertEquals(0, nav.resultado, "«Buscar» del teclado en pantalla pasa a los resultados")
        boton(Boton.A)
        assertFalse(nav.buscando)
        assertEquals(ClaveAjuste(PaginaAjustes.Control, "vibracion"), nav.claveEnfocada, "el enfoque queda en el ajuste")
        assertEquals(nav.claveEnfocada, nav.resaltado, "y resaltado un momento")
        boton(Boton.B)
        assertEquals(Encima.Nada, estado.encima)
    }

    @Test fun elBuscadorConElTeclado() = enConfiguracion {
        tecla(Key.F)
        assertTrue(nav.buscando, "F (Y) abre el buscador")
        nav.consulta = "lossless"; pintar()
        tecla(Key.DirectionDown)
        assertEquals(0, nav.resultado, "↓ en la caja pasa a los resultados")
        val r = nav.resultados.first()
        tecla(Key.Enter)
        assertEquals(r.clave.pagina, nav.claveEnfocada.pagina)
        // Esc cierra el buscador sin moverse
        tecla(Key.F)
        tecla(Key.Escape)
        assertFalse(nav.buscando)
        assertEquals(Encima.Configuracion, estado.encima)
        assertEquals(r.clave.pagina, nav.claveEnfocada.pagina)
    }

    @Test fun elBuscadorEncuentraPorPalabrasYSinAcentos() = enConfiguracion {
        fun titulos(q: String) = buscarAjustes(q, nav.filas).map { it.titulo }
        assertEquals("Color principal", titulos("color").first())
        assertTrue("Vibración al navegar" in titulos("vibracion"))
        assertTrue("Formato de hora" in titulos("reloj"), "encuentra por otras palabras")
        assertTrue("Teclado en pantalla" in titulos("teclado pantalla"), "encuentra apartados")
        assertTrue(titulos("menu rapido").isEmpty(), "el menú rápido ya no existe")
        assertTrue(titulos("subtitulos").any { it == "Subtítulos" }, "encuentra apartados de Cine")
        assertTrue("Tipografía" in titulos("tipografia"), "y sus ajustes, uno por uno")
        for (q in listOf("gpl", "licencia", "acerca de", "plex", "jellyfin", "servidores multimedia", "github")) assertTrue(titulos(q).isEmpty(), "«$q» ya no existe: ${titulos(q)}")
        assertTrue(titulos("zzzz").isEmpty())
        nav.grupos = GrupoAjustes.entries - GrupoAjustes.Musica
        assertTrue(buscarAjustes("letras", nav.filas).none { it.clave.pagina.seccionDeAjustes == GrupoAjustes.Musica }, "sin Música no salen sus ajustes")
    }

    /** Las otras palabras del buscador son de ajustes que existen, y no hay dos filas con el mismo nombre en un apartado. */
    @Test fun cadaAjusteViveEnUnSoloLugar() = enConfiguracion {
        val hay = nav.filas.map { it.clave }.toSet()
        assertEquals(nav.filas.size, hay.size)
        // los que dependen de un control conectado
        val aVeces = setOf("probarBotones", "probarVibracion")
        val faltan = PalabrasAjustes.keys.filter { it !in hay && it.clave !in aVeces }
        assertTrue(faltan.isEmpty(), "palabras de ajustes que no existen: $faltan")
        val propias = nav.filas.filter { it.pagina is PaginaAjustes }
        val nombres = propias.groupBy { normalizar(it.fila.titulo) }.filter { it.value.size > 1 }.keys
        assertTrue(nombres.isEmpty(), "nombres repetidos: $nombres")
    }

    @Test fun abrirDesdeFueraVaAlLugarConNombre() = probar {
        for (p in PaginaAjustes.entries) { estado.abrirConfiguracion(p); pintar(); assertEquals(p, nav.pagina); assertTrue(nav.indice >= 0, "$p tiene ajustes") }
        estado.abrirConfiguracion(PaginaAjustes.Carpetas, ajuste = "liberarCache"); pintar()
        assertEquals("liberarCache", nav.enfocada?.clave?.clave)
        // «Conectar» de Descargas de otras fuentes: el panel de esa clave
        estado.abrirConfiguracion(PaginaAjustes.Claves, ajuste = claveDe(com.aio.configuracion.ServicioClave.TorBox)); nav.abrirPanel(); pintar()
        assertEquals("Clave de TorBox", nav.filaDePanel(0)?.titulo)
        // Cine (desde el reproductor), y un índice de Cine lleva a su primer apartado con ajustes
        estado.abrirConfiguracionCine(); completa()
        assertEquals(PaginaCine.SesentaFps, nav.paginaCine)
        estado.abrirConfiguracionCine(PaginaCine.Reproduccion); pintar()
        assertEquals(PaginaCine.Fuentes, nav.paginaCine)
        assertTrue(nav.paneles.isEmpty(), "abrir otra parte cierra los paneles")
    }

    @Test fun losAioPropertiesViejosSeSiguenLeyendo() {
        // la apariencia vieja traía «Sólido sin cargador» y «Pausar el efecto» al final y capas que ya no existen
        val vieja = leerApariencia("Desenfoque;Alta;Oscuro;Notificaciones,MiniReproductor,BarraSuperior,MenusYTeclado,MenuRapido;true;false")
        assertEquals(com.aio.ui.EfectoCapas.Desenfoque, vieja.efecto)
        assertEquals(setOf(CapaConEfecto.Notificaciones), vieja.aplicaA)
        assertEquals(vieja, leerApariencia(escribirApariencia(vieja)), "lo nuevo se lee igual")
        // un archivo viejo con claves que ya no se usan (temas, Big Picture, idioma, la combinación del menú rápido) se lee sin error
        val p = Properties().apply {
            setProperty("primerInicioHecho", "true"); setProperty("negroPuro", "true"); setProperty("textoGrande", "true")
            setProperty("formatoHora", "Veinticuatro"); setProperty("temaInicio", "Mosaico"); setProperty("aio_modo_big_picture", "Siempre")
            setProperty("prioridadBajaEnJuego", "true")
        }
        val g = AjustesGenerales().apply { leer(p) }
        assertTrue(g.textoGrande && g.negroPuro && g.prioridadBajaEnJuego)
        assertEquals(FormatoHora.Veinticuatro, g.formatoHora)
        g.negroPuro = false
    }

    // ── Capturas (16:9 y 16:10), para compararlas con la propuesta N.

    private fun Prueba.guardar(nombre: String, registro: RegistroMedidas) {
        e.render(1_000_000L)
        repeat(20) { e.render(1_000_000L + it * 40_000_000L) }
        val img = e.render(1_741_000_000L)
        File(salida, "$nombre.png").writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        File(salida, "$nombre.medidas.json").writeText(registro.json())
    }

    private fun capturar(nombre: String, alto: Int = 1080, ancho: Int = 1920, preparar: EstadoAio.() -> Unit, despues: Prueba.() -> Unit = {}) {
        val registro = RegistroMedidas()
        probar(ancho, alto, registro, preparar) { despues(); guardar(nombre, registro) }
    }

    private fun Prueba.raton(t: androidx.compose.ui.input.pointer.PointerEventType, y: Float, abajo: Boolean) {
        e.sendPointerEvent(t, androidx.compose.ui.geometry.Offset(700f, y), buttons = androidx.compose.ui.input.pointer.PointerButtons(isPrimaryPressed = abajo), button = androidx.compose.ui.input.pointer.PointerButton.Primary)
        pintar()
    }

    @Test fun capturasDeMover() {
        val c = "https://plataformas.example/manifest.json"
        capturar("N_Complementos", preparar = { abrirConfiguracionCine(PaginaCine.Complementos) }) { nav.resaltado = null }
        capturar("N_Complementos_ConA", preparar = { abrirConfiguracionCine(PaginaCine.Complementos) }) {
            d.enviar(EventoEntrada(Boton.A, TipoEvento.Pulsar, Aparato.Control))
            repeat(2) { d.enviar(EventoEntrada(Boton.Abajo, TipoEvento.Pulsar, Aparato.Control)); pintar() }
            assertTrue(nav.llevando != null)
        }
        capturar("N_Complementos_Arrastrando", preparar = { abrirConfiguracionCine(PaginaCine.Complementos) }) {
            nav.abrirCine(PaginaCine.Complementos); pintar()
            raton(androidx.compose.ui.input.pointer.PointerEventType.Press, 226f, true)
            for (k in 1..13) raton(androidx.compose.ui.input.pointer.PointerEventType.Move, 226f + k * 13f, true)
            assertTrue(nav.llevando?.mouse == true)
            for (ms in 1..20) e.render(ms * 16_000_000L)
        }
        capturar("N_Catalogos", preparar = { abrirConfiguracionCine(PaginaCine.Catalogos) }) {
            nav.abrirCine(PaginaCine.Catalogos, "carp:$c/Netflix"); pintar(); boton(Boton.Derecha); nav.abrirCine(PaginaCine.Catalogos); pintar()
        }
        capturar("N_Catalogos_Carpetas", preparar = { abrirConfiguracionCine(PaginaCine.Catalogos) }) {
            nav.abrirCine(PaginaCine.Catalogos, "carp:$c/Netflix"); pintar(); boton(Boton.Derecha); nav.resaltado = null
        }
        capturar("N_Catalogos_Orden", preparar = { abrirConfiguracionCine(PaginaCine.Catalogos) }) { boton(Boton.Derecha); nav.resaltado = null }
        capturar("N_Trailers", preparar = { abrirConfiguracionCine(PaginaCine.VistaPrevia) }) { nav.resaltado = null; boton(Boton.Abajo); boton(Boton.Abajo) }
    }

    @Test fun capturasDeLaLista() {
        // las tres posiciones: arriba, a la mitad y al final
        capturar("N_Configuracion_Arriba", preparar = { abrirConfiguracion(PaginaAjustes.Sonidos, ajuste = "sonidosVolumen") }) { nav.resaltado = null }
        capturar("N_Configuracion_Mitad", preparar = { abrirConfiguracion(PaginaAjustes.Tiendas, ajuste = "tienda:GOG") }) { nav.resaltado = null }
        capturar("N_Configuracion_Final", preparar = { abrirConfiguracion(PaginaAjustes.Respaldo, ajuste = "respaldoImportar") }) { nav.resaltado = null }
        // el foco en cada tipo de fila
        for ((n, a) in listOf(
            "Selector" to (PaginaAjustes.Aspecto to "color"), "Interruptor" to (PaginaAjustes.Aspecto to "textoGrande"), "Barra" to (PaginaAjustes.MusicaMini to "volumen"),
            "Boton" to (PaginaAjustes.Aspecto to "color:propio"), "Panel" to (PaginaAjustes.Claves to "clave:SteamGridDB"), "Mando" to (PaginaAjustes.Control to "btn:A"),
            "Vista" to (PaginaAjustes.Efecto to "efecto"),
        )) capturar("N_Fila_$n", preparar = { abrirConfiguracion(a.first, ajuste = a.second) }) { nav.resaltado = null }
        capturar("N_Cine_Fuentes", preparar = { abrirConfiguracionCine(PaginaCine.Fuentes) }) { nav.resaltado = null; repeat(4) { boton(Boton.Abajo) } }
        capturar("N_Panel_Opciones", preparar = { abrirConfiguracion(PaginaAjustes.Aspecto, ajuste = "color") }) { boton(Boton.A) }
        capturar("N_Panel_Botones", preparar = { abrirConfiguracion(PaginaAjustes.Control, ajuste = "btn:otros") }) { boton(Boton.A) }
        capturar("N_Panel_Clave", preparar = { abrirConfiguracion(PaginaAjustes.Claves, ajuste = "clave:TorBox") }) { boton(Boton.A) }
        capturar("N_Panel_Musica", preparar = { abrirConfiguracion(PaginaAjustes.MusicaDescargas, ajuste = "liberar") }) { boton(Boton.A); boton(Boton.A); boton(Boton.Abajo); boton(Boton.Abajo); boton(Boton.A) }
        capturar("N_Buscar", preparar = { abrirConfiguracion(PaginaAjustes.Control) }) { tecla(Key.F); nav.consulta = "volumen"; pintar(); tecla(Key.DirectionDown); boton(Boton.Abajo) }
        capturar("N_Configuracion_1610", 1200, preparar = { abrirConfiguracion(PaginaAjustes.Sonidos, ajuste = "sonidosVolumen") }) { nav.resaltado = null }
        capturar("N_Configuracion_PlayStation", preparar = { controles.estiloBotones = com.aio.entrada.EstiloBotones.PlayStation; abrirConfiguracion(PaginaAjustes.Control, ajuste = "estiloBotones") }) { nav.resaltado = null }
        capturar("N_Configuracion_Nintendo", preparar = { controles.estiloBotones = com.aio.entrada.EstiloBotones.Nintendo; abrirConfiguracion(PaginaAjustes.Control, ajuste = "estiloBotones") }) { nav.resaltado = null }
        capturar("N_Configuracion_Teclado", preparar = { abrirConfiguracion(PaginaAjustes.Aspecto, ajuste = "color") }) { tecla(Key.DirectionDown); tecla(Key.DirectionDown) }
    }
}
