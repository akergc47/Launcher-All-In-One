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
import com.aio.configuracion.CatalogoAjustes
import com.aio.configuracion.GrupoAjustes
import com.aio.configuracion.NavegacionAjustes
import com.aio.configuracion.NivelAjustes
import com.aio.configuracion.PaginaAjustes
import com.aio.configuracion.ResultadoBusqueda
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
 * Configuración por grupos: cada página se alcanza con el control, B regresa un nivel, LB/RB no hacen nada, el
 * buscador encuentra y lleva al ajuste, ningún ajuste está en dos páginas y los aio.properties viejos se siguen leyendo.
 */
class ConfiguracionTest {
    private val salida = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }

    private class Prueba(val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio) {
        val nav get() = estado.ajustes
        fun pintar() { e.render(0); e.render(0) }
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
                AppAio(cine = com.aio.datos.MotorCineMuestra(), abrirEnlace = {}, estado = estado, despachador = d)
            }
        }
        try { Prueba(e, d, estado).apply { pintar() }.cuerpo() } finally { e.close() }
    }

    /** Con Cine de muestra y sin Música (como en las demás pruebas de la app). */
    private val grupos = GrupoAjustes.entries - GrupoAjustes.Musica

    @Test fun cadaPaginaSeAlcanzaConElControlYBRegresaUnNivel() = probar(preparar = { abrirConfiguracion(PaginaAjustes.Aspecto, NivelAjustes.Grupos) }) {
        val vistas = mutableSetOf<Any>()
        for ((gi, g) in grupos.withIndex()) {
            assertEquals(g, nav.grupo, "↓ en la barra pasa al grupo siguiente")
            assertEquals(NivelAjustes.Grupos, nav.nivel)
            boton(Boton.A)
            assertEquals(NivelAjustes.Paginas, nav.nivel, "A entra a la lista de ${g.nombre}")
            val paginas: List<Any> = if (g == GrupoAjustes.Cine) PaginaCine.entries else PaginaAjustes.de(g)
            for ((pi, p) in paginas.withIndex()) {
                if (pi > 0) boton(Boton.Abajo)
                val actual: Any = if (g == GrupoAjustes.Cine) nav.paginaCine else nav.pagina
                assertEquals(p, actual, "↓ en la lista pasa a la página siguiente")
                vistas += actual
                // A entra a la página (si tiene algo que elegir) y B regresa a la lista con la misma página
                boton(Boton.A)
                if (nav.nivel == NivelAjustes.Pagina) {
                    assertTrue(nav.mapa.enfocado != null, "al entrar a ${nav.nombrePagina} queda enfocado su primer control")
                    boton(Boton.B)
                }
                assertEquals(NivelAjustes.Paginas, nav.nivel, "B regresa de la página a la lista")
                assertEquals(p, if (g == GrupoAjustes.Cine) nav.paginaCine else nav.pagina)
            }
            boton(Boton.B)
            assertEquals(NivelAjustes.Grupos, nav.nivel, "B regresa de la lista a la barra")
            if (gi < grupos.lastIndex) boton(Boton.Abajo)
        }
        val todas: Set<Any> = (PaginaAjustes.entries.filter { it.grupo in grupos } + PaginaCine.entries).toSet()
        assertEquals<Set<Any>>(todas, vistas, "se pasó por todas las páginas")
        // B en la barra cierra Configuración
        boton(Boton.B)
        assertEquals(Encima.Nada, estado.encima)
    }

    @Test fun lbRbNoHacenNadaYLtRtCambianDeGrupo() = probar(preparar = { abrirConfiguracion(PaginaAjustes.Teclado) }) {
        boton(Boton.RB); boton(Boton.LB)
        assertEquals(PaginaAjustes.Teclado, nav.pagina, "LB/RB no cambian de página ni de grupo")
        assertEquals(NivelAjustes.Paginas, nav.nivel)
        boton(Boton.RT)
        assertEquals(GrupoAjustes.Juegos, nav.grupo, "RT: grupo siguiente")
        boton(Boton.LT); boton(Boton.LT)
        assertEquals(GrupoAjustes.PantallaSonido, nav.grupo, "LT: grupo anterior")
        boton(Boton.LT)
        assertEquals(GrupoAjustes.SistemaDatos, nav.grupo, "LT en el primero da la vuelta al último")
        // dentro de una página, ← sin nada a la izquierda regresa a la lista
        estado.abrirConfiguracion(PaginaAjustes.Teclado); pintar()
        boton(Boton.Derecha)
        assertEquals(NivelAjustes.Pagina, nav.nivel)
        boton(Boton.Izquierda)
        assertEquals(NivelAjustes.Paginas, nav.nivel)
        // con el teclado: Re Pág / Av Pág cambian de grupo, Q/E no
        tecla(Key.E)
        assertEquals(GrupoAjustes.Controles, nav.grupo)
        tecla(Key.PageDown)
        assertEquals(GrupoAjustes.Juegos, nav.grupo)
    }

    @Test fun elBuscadorEncuentraYLlevaAlAjusteConElControl() = probar {
        estado.abrirConfiguracion(PaginaAjustes.Aspecto); pintar()
        boton(Boton.Y)
        assertTrue(nav.buscando, "Y abre el buscador")
        // escribir con el teclado en pantalla: se simula lo escrito y se confirma con Vista («Buscar»)
        nav.consulta = "vibracion"; pintar()
        boton(Boton.Vista)
        assertEquals(0, nav.resultado, "«Buscar» del teclado en pantalla pasa a los resultados")
        boton(Boton.A)
        assertFalse(nav.buscando)
        assertEquals(PaginaAjustes.Control, nav.pagina)
        assertEquals(NivelAjustes.Pagina, nav.nivel)
        assertEquals("vibracion", nav.mapa.enfocado, "el enfoque queda en el ajuste")
        assertEquals("vibracion", nav.mapa.resaltado, "y resaltado un momento")
        // B desde ahí regresa a la lista de esa página
        boton(Boton.B)
        assertEquals(NivelAjustes.Paginas, nav.nivel)
    }

    @Test fun elBuscadorConElTeclado() = probar {
        estado.abrirConfiguracion(PaginaAjustes.Aspecto); pintar()
        tecla(Key.F)
        assertTrue(nav.buscando, "F (Y) abre el buscador")
        nav.consulta = "lossless"; pintar()
        tecla(Key.DirectionDown)
        assertEquals(0, nav.resultado, "↓ en la caja pasa a los resultados")
        val r = buscarAjustes("lossless", grupos)
        tecla(Key.Enter)
        assertEquals(r.first().ajuste.pagina ?: PaginaAjustes.AlJugar, nav.pagina)
        // Esc cierra el buscador sin moverse
        tecla(Key.F)
        tecla(Key.Escape)
        assertFalse(nav.buscando)
        assertEquals(com.aio.app.Encima.Configuracion, estado.encima)
    }

    @Test fun elBuscadorEncuentraPorPalabrasYSinAcentos() {
        fun titulos(q: String) = buscarAjustes(q, GrupoAjustes.entries).map { it.titulo }
        assertEquals("Color principal", titulos("color").first())
        assertTrue("Vibración al navegar" in titulos("vibracion"))
        assertTrue("Formato de hora" in titulos("reloj"), "encuentra por otras palabras")
        assertTrue("Teclado en pantalla" in titulos("teclado pantalla"), "encuentra páginas")
        assertTrue(titulos("menu rapido").isEmpty(), "el menú rápido ya no existe")
        assertTrue(titulos("subtitulos").any { it == "Subtítulos" }, "encuentra páginas de Cine")
        assertTrue(titulos("estreno").any { it == "Notificaciones" }, "el aviso de estreno vive en Cine › Notificaciones")
        assertTrue(titulos("enfocar").any { it == "Vista previa al enfocar" })
        for (q in listOf("gpl", "licencia", "acerca", "plex", "jellyfin", "servidores multimedia", "github")) assertTrue(titulos(q).isEmpty(), "«$q» ya no existe: ${titulos(q)}")
        assertTrue(titulos("catalogos de la portada").none { it.startsWith("Catálogos de la portada") })
        assertTrue(titulos("zzzz").isEmpty())
        assertTrue(buscarAjustes("letras", GrupoAjustes.entries - GrupoAjustes.Musica).none { it.ajuste.grupo == GrupoAjustes.Musica }, "sin Música no salen sus ajustes")
    }

    /** Cada ajuste del buscador existe en su página (se llega y su fila está), y ninguna fila está en dos páginas. */
    @Test fun cadaAjusteViveEnUnSoloLugar() = probar(alto = 1400) {
        // en el catálogo: ni nombres ni claves repetidas
        val nombres = CatalogoAjustes.map { normalizar(it.titulo) }
        assertEquals(nombres.size, nombres.toSet().size, "nombres repetidos: ${nombres.groupBy { it }.filter { it.value.size > 1 }.keys}")
        val claves = CatalogoAjustes.mapNotNull { it.clave }
        assertEquals(claves.size, claves.toSet().size, "claves repetidas: ${claves.groupBy { it }.filter { it.value.size > 1 }.keys}")
        // cada uno está en su página
        estado.abrirConfiguracion(PaginaAjustes.Aspecto); pintar()
        for (aj in CatalogoAjustes.filter { it.siempre && it.grupo in grupos }) {
            nav.ir(ResultadoBusqueda(aj.titulo, "", aj)); pintar()
            assertTrue(nav.mapa.tiene(aj.clave!!), "«${aj.titulo}» (${aj.clave}) no está en ${aj.nombrePagina}")
        }
        // y ninguna clave del catálogo sale en otra página
        val dondeEsta = mutableMapOf<String, MutableSet<PaginaAjustes>>()
        for (p in PaginaAjustes.entries.filter { it.grupo in grupos && it.grupo != GrupoAjustes.Cine }) {
            estado.abrirConfiguracion(p); pintar()
            for (c in nav.mapa.claves) if (c is String && c in claves) dondeEsta.getOrPut(c) { mutableSetOf() } += p
        }
        val repetidas = dondeEsta.filter { it.value.size > 1 }
        assertTrue(repetidas.isEmpty(), "ajustes en más de una página: $repetidas")
    }

    @Test fun abrirDesdeFueraVaAlLugarConNombre() = probar {
        // «Controles» del menú lateral
        estado.abrirConfiguracion(PaginaAjustes.Control); pintar()
        assertEquals(GrupoAjustes.Controles, nav.grupo)
        // «Conectar» de Descargas de otras fuentes: Claves con ese servicio abierto
        estado.abrirConfiguracion(PaginaAjustes.Claves, ajuste = "cerrar:TorBox")
        nav.claveAbierta = com.aio.configuracion.ServicioClave.TorBox
        pintar()
        assertTrue(nav.mapa.tiene("cerrar:TorBox"), "la tarjeta de TorBox sale abierta")
        // Cine (desde el reproductor)
        estado.abrirConfiguracionCine(); pintar()
        assertEquals(GrupoAjustes.Cine, nav.grupo)
        assertEquals(PaginaCine.SesentaFps, nav.paginaCine)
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

    @Test fun laNavegacionSolaSinPantalla() {
        val n = NavegacionAjustes()
        val todos = GrupoAjustes.entries
        fun b(x: Boton) = n.manejar(EventoEntrada(x, TipoEvento.Pulsar, Aparato.Control), todos, emptyList()) {}
        assertTrue(b(Boton.LB) && b(Boton.RB), "LB/RB se usan (para que nadie más los tome)…")
        assertEquals(GrupoAjustes.PantallaSonido, n.grupo, "…pero no cambian nada")
        b(Boton.Abajo)
        assertEquals(GrupoAjustes.Controles, n.grupo)
        b(Boton.A)
        b(Boton.Abajo); b(Boton.Abajo); b(Boton.Abajo); b(Boton.Abajo)
        assertEquals(PaginaAjustes.Puntero, n.pagina, "la lista no pasa de la última")
        b(Boton.Y)
        assertTrue(n.buscando)
        b(Boton.LT)
        assertEquals(GrupoAjustes.Controles, n.grupo, "con el buscador abierto LT/RT no cambian de grupo")
        b(Boton.B)
        assertFalse(n.buscando)
        n.abrirCine(PaginaCine.Subtitulos)
        b(Boton.Abajo)
        assertEquals(PaginaCine.Video, n.paginaCine)
    }

    // ── Capturas de las pantallas nuevas (16:9 y 16:10). No hay ilustración de esta estructura: se revisan a ojo.

    private fun capturar(nombre: String, alto: Int, preparar: EstadoAio.() -> Unit, despues: Prueba.() -> Unit = {}) {
        val registro = RegistroMedidas()
        probar(alto = alto, registro = registro, preparar = preparar) {
            despues()
            e.render(1_000_000L)
            val img = e.render(741_000_000L)
            File(salida, "$nombre.png").writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            File(salida, "$nombre.medidas.json").writeText(registro.json())
        }
    }

    private fun arriba(registro: List<RegistroMedidas.Medida>) = registro.filter { it.tipo == "txt" && it.y < 70f }.map { it.valor }

    @Test fun capturasDeLasPantallasNuevas() {
        for ((sufijo, alto) in listOf("" to 810, "_1610" to 900)) {
            capturar("App_Configuracion_Grupos$sufijo", alto, { abrirConfiguracion(PaginaAjustes.Aspecto, NivelAjustes.Grupos) })
            capturar("App_Configuracion_Pagina$sufijo", alto, { abrirConfiguracion(PaginaAjustes.Teclado, ajuste = "tecladoPosicion"); ajustes.mapa.resaltado = null })
            capturar("App_Configuracion_Buscador$sufijo", alto, { abrirConfiguracion(PaginaAjustes.Control) }) {
                boton(Boton.Y)
                nav.consulta = "volumen"; pintar()
                nav.resultado = 1; pintar()
            }
        }
        // el camino de arriba dice dónde estás
        val registro = RegistroMedidas()
        probar(registro = registro, preparar = { abrirConfiguracion(PaginaAjustes.Teclado) }) { pintar() }
        val textos = arriba(registro.todas())
        assertTrue(listOf("Configuración", "Controles y atajos", "Teclado en pantalla").all { it in textos }, "camino: $textos")
    }

}
