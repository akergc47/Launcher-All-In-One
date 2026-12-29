@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.unit.Density
import com.aio.cine.PaginaCine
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

    private fun probar(ancho: Int = 1440, alto: Int = 810, registro: RegistroMedidas? = null, preparar: EstadoAio.() -> Unit = {}, motorCine: com.aio.datos.MotorCineMuestra = com.aio.datos.MotorCineMuestra(), cuerpo: Prueba.() -> Unit) = enHiloUi {
        val estado = EstadoAio(persistir = false).apply(preparar)
        val d = Despachador()
        val e = ImageComposeScene(ancho, alto, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) {
                AppAio(
                    cine = motorCine, musica = com.aio.datos.MotorMusicaMuestra(), abrirEnlace = {}, estado = estado, despachador = d)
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
        assertEquals(GrupoAjustes.Ayuda, nav.grupo)
        boton(Boton.B)
        assertEquals(Encima.Nada, estado.encima, "B sale de Configuración")
    }

    @Test fun lbRbSaltanDeSeccionYLtRtDeApartado() = enConfiguracion {
        for (g in GrupoAjustes.entries.drop(1)) { boton(Boton.RB); assertEquals(g, nav.grupo, "RB: sección siguiente") }
        boton(Boton.RB)
        assertEquals(GrupoAjustes.PantallaSonido, nav.grupo, "en la última da la vuelta")
        boton(Boton.LB)
        assertEquals(GrupoAjustes.Ayuda, nav.grupo)
        nav.abrir(PaginaAjustes.Teclado, ajuste = "tecladoPosicion"); pintar()
        boton(Boton.LT)
        assertEquals(ClaveAjuste(PaginaAjustes.Teclado, "tecladoSolo"), nav.claveEnfocada, "LT: primero al principio del apartado")
        boton(Boton.LT)
        assertEquals(PaginaAjustes.Control, nav.pagina)
        boton(Boton.RT)
        assertEquals(PaginaAjustes.Teclado, nav.pagina)
        // con el teclado: Q/E y RePág/AvPág
        tecla(Key.E)
        assertEquals(GrupoAjustes.Juegos, nav.grupo)
        tecla(Key.PageDown)
        assertEquals(PaginaAjustes.Tiendas, nav.pagina)
    }

    /** Calidades preferidas, Idioma favorito y los subtítulos, con sus menús desplegables. */
    @Test fun lasCalidadesElIdiomaYLosSubtitulosDeCine() {
        val medidas = RegistroMedidas()
        lateinit var cine: com.aio.datos.MotorCineMuestra
        fun foto(p: Prueba, n: String) = File("build/aio-capturas").apply { mkdirs() }.resolve("$n.png").writeBytes(p.e.render(900_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        probar(registro = medidas, preparar = { abrirConfiguracion(PaginaAjustes.Aspecto) }, motorCine = com.aio.datos.MotorCineMuestra().also { cine = it }) {
            nav.abrirCine(PaginaCine.Fuentes, "cine:calidad1"); pintar(); pintar()
            assertEquals("cine:calidad1", nav.claveEnfocada.clave)
            fun titulos() = nav.filas.filter { it.pagina == PaginaCine.Fuentes }.map { it.fila.titulo }
            assertEquals(listOf("Primera calidad", "Segunda calidad", "Idioma favorito", "Reproducir siempre con subtítulos", "Idioma de los subtítulos"), titulos())
            foto(this, "N_Cine_Calidades")
            boton(Boton.A)
            assertTrue(nav.desplegable != null, "se abre el menú y no un panel")
            foto(this, "N_Cine_CalidadesMenu")
            boton(Boton.Abajo); boton(Boton.Abajo); boton(Boton.A)
            assertTrue(nav.paneles.isEmpty(), "elegir lo cierra")
            assertEquals(listOf("720p Latino", "1080p Latino"), cine.eleccion.objetivos.map { it.nombre })
            boton(Boton.Derecha)
            assertEquals(listOf("720p Latino", "1080p Latino"), cine.eleccion.objetivos.map { it.nombre }, "← → no lo cambian sin ver el menú")
            boton(Boton.A); boton(Boton.Arriba); boton(Boton.A)
            assertEquals(listOf("1080p Latino", "720p Latino"), cine.eleccion.objetivos.map { it.nombre }, "la de la otra: se intercambian")
            cine.elegir(com.aio.cine.reproductor.EleccionCine()); pintar()
            boton(Boton.Abajo); boton(Boton.Abajo); boton(Boton.A)
            val opciones = nav.desplegable!!.opciones
            assertEquals(listOf("Latino", "Español (España)", "Inglés", "Original (como se filmó)"), opciones.take(4)); assertTrue(opciones.size > 10)
            foto(this, "N_Cine_IdiomaMenu")
            val menu = medidas.todas().first { it.valor == "menuDesplegable" }
            assertTrue(menu.ancho < 1440 * 0.35f && menu.alto < 810 * 0.55f && menu.y >= 0 && menu.y + menu.alto <= 810, "chico y dentro de la pantalla: $menu")
            repeat(9) { boton(Boton.Abajo) }
            foto(this, "N_Cine_IdiomaMenuAbajo")
            boton(Boton.B)
            assertEquals("es-419", cine.eleccion.audio, "B lo cierra sin cambiar"); assertEquals(Encima.Configuracion, estado.encima)
            // los subtítulos: su idioma sale justo debajo, solo con ellos encendidos
            nav.abrirCine(PaginaCine.Fuentes, "cine:subs"); pintar()
            boton(Boton.A)
            assertFalse(cine.eleccion.conSubtitulos); assertFalse("Idioma de los subtítulos" in titulos())
            boton(Boton.A)
            assertTrue(cine.eleccion.conSubtitulos); assertEquals("Reproducir siempre con subtítulos", titulos()[titulos().indexOf("Idioma de los subtítulos") - 1])
            boton(Boton.Abajo); assertEquals("Latino / Español", (nav.enfocada!!.fila as com.aio.cine.FilaOpciones).let { it.opciones[it.elegida] })
            boton(Boton.A); boton(Boton.Abajo)
            foto(this, "N_Cine_SubtitulosMenu")
            boton(Boton.A)
            assertEquals("es", cine.eleccion.subtitulos)
        }
    }

    @Test fun losValoresCambianConIzquierdaYDerecha() = enConfiguracion {
        // un selector: ← → sin abrir nada, y da la vuelta con un toque nuevo
        nav.abrir(PaginaAjustes.Aspecto, ajuste = "color"); pintar()
        boton(Boton.Derecha)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF2F7BFF), estado.acento)
        boton(Boton.Izquierda); boton(Boton.Izquierda)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFEC4899), estado.acento)
        // una barra
        nav.abrir(PaginaAjustes.VideoInicio, ajuste = "videoActivo"); pintar()
        assertTrue(nav.filas.none { it.clave.clave == "videoVolumen" }, "apagado, lo demás del video no sale")
        boton(Boton.Derecha)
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

    private val registro = RegistroMedidas()
    private var ultimo = registro
    /** Dónde está (a media altura) la fila [n] de las que se ven. */
    private fun filaEn(n: Int, r: RegistroMedidas = registro) = r.todas().filter { it.tipo == "caja" && it.valor == "fila" }.sortedBy { it.y }[n].let { it.y + it.alto / 2 }

    @Test fun conElMouse() = probar(registro = registro, preparar = { abrirConfiguracion(PaginaAjustes.Aspecto) }) {
        fun clic(x: Float, y: Float) {
            e.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Move, androidx.compose.ui.geometry.Offset(x, y)); pintar()
            e.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Press, androidx.compose.ui.geometry.Offset(x, y), button = androidx.compose.ui.input.pointer.PointerButton.Primary)
            e.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Release, androidx.compose.ui.geometry.Offset(x, y), button = androidx.compose.ui.input.pointer.PointerButton.Primary)
            pintar()
        }
        // el interruptor de «Texto grande» se cambia con un clic en cualquier parte de la fila
        val y = registro.todas().first { it.tipo == "txt" && it.valor == "Texto grande" }.let { it.y + it.alto / 2 }
        clic(400f, y)
        assertTrue(estado.generales.textoGrande)
        assertEquals("textoGrande", nav.claveEnfocada.clave)
        estado.generales.textoGrande = false; pintar() // (con las letras grandes el índice se corre)
        // la rueda desplaza la lista sin mover el enfoque
        e.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Scroll, androidx.compose.ui.geometry.Offset(500f, 400f), scrollDelta = androidx.compose.ui.geometry.Offset(0f, 5f)); pintar()
        assertEquals("textoGrande", nav.claveEnfocada.clave)
        // el índice salta de apartado
        fun enIndice(t: String) = registro.todas().last { it.tipo == "txt" && it.valor == t && it.x < 240f }.let { clic(it.x + 8f, it.y + it.alto / 2) }
        enIndice("Video de inicio"); assertEquals(PaginaAjustes.VideoInicio, nav.pagina)
        // y las pestañas de arriba, de sección
        registro.todas().first { it.tipo == "txt" && it.valor == "Cine" && it.y < 160f }.let { clic(it.x + 8f, it.y + it.alto / 2) }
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
        assertTrue("Teclado en pantalla y puntero" in titulos("teclado pantalla"), "encuentra apartados")
        assertTrue(titulos("menu rapido").isEmpty(), "el menú rápido ya no existe")
        assertTrue("Audio y subtítulos" in titulos("subtitulos"), "encuentra apartados de Cine")
        assertTrue("Tiendas que se buscan" in titulos("gog"), "y lo que hay dentro de una lista")
        assertTrue("Abrir las carpetas de AIO" in titulos("datos de aio"), "y dentro de un panel")
        assertTrue("Tipografía" in titulos("tipografia"), "y sus ajustes, uno por uno")
        for (q in listOf("gpl", "licencia", "acerca de", "plex", "jellyfin", "servidores multimedia", "liquid glass", "avisos en pantalla")) assertTrue(titulos(q).isEmpty(), "«$q» ya no existe: ${titulos(q)}")
        assertTrue(titulos("zzzz").isEmpty())
        nav.grupos = GrupoAjustes.entries - GrupoAjustes.Musica
        assertTrue(buscarAjustes("letras", nav.filas).none { it.clave.pagina.seccionDeAjustes == GrupoAjustes.Musica }, "sin Música no salen sus ajustes")
    }

    /** Las otras palabras del buscador son de ajustes que existen, y no hay dos filas con el mismo nombre en un apartado. */
    @Test fun cadaAjusteViveEnUnSoloLugar() = enConfiguracion {
        val hay = nav.filas.map { it.clave }.toSet()
        assertEquals(nav.filas.size, hay.size)
        // los que dependen de un control conectado, de un interruptor o de estar en Windows
        val aVeces = setOf("probarBotones", "videoSubir", "videoAleatorio", "videoMensaje", "actualizarSola", "prioridadBaja")
        val faltan = PalabrasAjustes.keys.filter { it !in hay && it.clave !in aVeces }
        assertTrue(faltan.isEmpty(), "palabras de ajustes que no existen: $faltan")
        val propias = nav.filas.filter { it.pagina is PaginaAjustes }
        val nombres = propias.groupBy { normalizar(it.fila.titulo) }.filter { it.value.size > 1 }.keys
        assertTrue(nombres.isEmpty(), "nombres repetidos: $nombres")
    }

    /** Lo que se pidió: menos cosas. Si un apartado vuelve a crecer sin querer, esta prueba lo dice. */
    @Test fun laListaEsCorta() = enConfiguracion {
        val propias = nav.filas.filter { it.pagina is PaginaAjustes }
        assertTrue(propias.size <= 101, "${propias.size} ajustes fuera de Cine: ${propias.groupBy { it.pagina }.mapValues { it.value.size }}")
        assertTrue(PaginaAjustes.entries.size + PaginaCine.entries.size <= 28)
        for ((pagina, filas) in nav.filas.groupBy { it.pagina }) if (pagina != PaginaAjustes.Claves && pagina != PaginaCine.Catalogos && pagina != PaginaCine.Complementos) assertTrue(filas.size <= 14, "$pagina: ${filas.size}")
    }

    @Test fun siempreSeSabeDondeEstasYElIndiceSaltaACualquierApartado() = enConfiguracion {
        nav.abrir(PaginaAjustes.Fuentes); pintar()
        assertEquals(PaginaAjustes.Fuentes, nav.apartado)
        assertEquals(1, nav.lugarEnApartado.first)
        // el índice completo se abre donde estás
        boton(Boton.Vista)
        assertTrue(nav.indiceAbierto); assertEquals(GrupoAjustes.Juegos, nav.indiceSeccion)
        assertEquals(PaginaAjustes.Fuentes, nav.lugaresDe(nav.indiceSeccion)[nav.indiceLugar].clave.pagina)
        // LB/RB cambian de sección ahí mismo, ← regresa a las secciones y → entra; B lo cierra sin mover nada
        boton(Boton.RB); assertEquals(GrupoAjustes.Musica, nav.indiceSeccion)
        boton(Boton.Izquierda); assertEquals(-1, nav.indiceLugar); boton(Boton.Abajo); assertEquals(GrupoAjustes.Cine, nav.indiceSeccion)
        boton(Boton.B); assertFalse(nav.indiceAbierto); assertEquals(PaginaAjustes.Fuentes, nav.apartado); assertTrue(estado.encima == Encima.Configuracion)
        // cada lugar del índice lleva a donde dice
        for (g in nav.grupos) for (l in nav.lugaresDe(g)) {
            nav.abrirIndice(); nav.irALugar(l); pintar()
            assertEquals(l.clave.pagina, nav.apartado, l.nombre); assertTrue(l.ajustes > 0, l.nombre)
            if (l.esGrupo) assertEquals(l.nombre, nav.grupoDelApartado)
        }
        // con el control: dos secciones abajo y el segundo apartado
        nav.abrir(PaginaAjustes.Aspecto); pintar(); boton(Boton.Vista); boton(Boton.RB); boton(Boton.RB)
        val destino = nav.lugaresDe(GrupoAjustes.Juegos)[1]; boton(Boton.Abajo); boton(Boton.A)
        assertEquals(destino.clave.pagina, nav.claveEnfocada.pagina); assertFalse(nav.indiceAbierto)
        tecla(Key.V); assertTrue(nav.indiceAbierto); tecla(Key.Escape); assertFalse(nav.indiceAbierto)
    }

    @Test fun capturasDelIndice() {
        for ((w, h, s) in listOf(Triple(1920, 1080, ""), Triple(1920, 1200, "-1610"))) probar(w, h, preparar = { abrirConfiguracion(PaginaAjustes.Fuentes) }) {
            fun foto(n: String) { pintar(); File(salida, "$n$s.png").writeBytes(e.render(0).encodeToData(EncodedImageFormat.PNG)!!.bytes) }
            repeat(3) { boton(Boton.Abajo) }; foto("Configuracion_DondeEstas")
            boton(Boton.Vista); foto("Configuracion_Indice")
        }
    }

    @Test fun lasTiendasSePrendenEnUnaSolaLista() = enConfiguracion {
        nav.abrir(PaginaAjustes.Tiendas, ajuste = "tiendas"); pintar()
        assertEquals("Todas", (nav.enfocada!!.fila as com.aio.cine.FilaVarias).resumen)
        boton(Boton.A); boton(Boton.A)
        assertEquals("7 de 8", (nav.filas.first { it.clave.clave == "tiendas" }.fila as com.aio.cine.FilaVarias).resumen)
        assertEquals(1, nav.paneles.size, "se pueden marcar varias sin cerrar")
    }

    @Test fun borrarPreguntaAntesYSoloSiHayQueBorrar() = probar(preparar = { motoresDePrueba = MotoresJuegos.crear(false); abrirConfiguracion(PaginaAjustes.Aspecto) }) {
        val imagenes = java.io.File(estado.motoresDePrueba!!.biblioteca.carpetas.root.toFile(), "Manifiestos/imagenes").apply { mkdirs() }
        java.io.File(imagenes, "cine_a.jpg").writeBytes(ByteArray(300_000)); java.io.File(imagenes, "juego_b.jpg").writeBytes(ByteArray(200_000))
        nav.abrir(PaginaAjustes.Carpetas, ajuste = "borrarSeguro")
        repeat(60) { pintar(); Thread.sleep(10) }
        boton(Boton.A)
        assertEquals(1, nav.paneles.size, "pregunta")
        boton(Boton.B)
        assertTrue(nav.paneles.isEmpty())
    }

    private fun Prueba.hasta(que: String, si: () -> Boolean) { val fin = System.currentTimeMillis() + 15_000; while (!si()) { check(System.currentTimeMillis() < fin) { que }; pintar(); Thread.sleep(8) } }
    private fun Prueba.foto(nombre: String) { var t = 0L; repeat(20) { t += 16_666_667L; e.render(t) }; File(salida, "$nombre.png").writeBytes(e.render(t).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes) }
    private fun Prueba.enPanel(clave: String) { nav.paneles.last().foco = clave; pintar() }

    /** Exportar con contraseña e importar en otra AIO, todo con el control. */
    @Test fun exportarEImportarConElControl() {
        val destino = java.nio.file.Files.createTempDirectory("aio-destino").toFile()
        fun datos(e: EstadoAio, vararg p: Pair<String, String>) = java.util.Properties().apply { p.forEach { (k, v) -> setProperty(k, v) } }.let { x -> File(e.carpetaDatos, "claves.properties").outputStream().use { x.store(it, null) }; File(e.carpetaDatos, "aio.properties").writeText("textoGrande=true\n") }
        probar(preparar = { datos(this, "TorBox" to "clave-secreta"); generales.carpetaPrincipal = destino.path; File(destino, "Respaldos").mkdirs(); abrirConfiguracion(PaginaAjustes.Respaldo, ajuste = "configExportar") }) {
            pintar(); boton(Boton.A); assertEquals(1, nav.paneles.size)
            fun marca(c: String) = nav.filaDePanel(0).let { (it as com.aio.cine.FilaPanel).contenido().flatMap { g -> g.filas }.first { f -> f.clave == c } }
            hasta("lo que hay") { (marca("exp:claves") as com.aio.cine.FilaMarca).activa }
            assertTrue((marca("exp:general") as com.aio.cine.FilaMarca).marcada); assertFalse((marca("exp:claves") as com.aio.cine.FilaMarca).marcada, "las claves vienen desmarcadas")
            foto("App_ConfigExportar")
            enPanel("exp:claves"); boton(Boton.A); assertTrue((marca("exp:claves") as com.aio.cine.FilaMarca).marcada)
            enPanel("exp:contrasena"); boton(Boton.A)
            (marca("exp:c1") as com.aio.cine.FilaCampo).escribir("mi contraseña"); (marca("exp:c2") as com.aio.cine.FilaCampo).escribir("otra"); pintar()
            assertFalse(marca("exp:guardar").activa); assertTrue("no son iguales" in marca("exp:guardar").explicacion)
            (marca("exp:c2") as com.aio.cine.FilaCampo).escribir("mi contraseña"); pintar()
            enPanel("exp:guardar"); foto("App_ConfigExportarContrasena"); boton(Boton.A)
            assertEquals(2, nav.paneles.size, "avisa que lleva claves"); foto("App_ConfigExportarAviso")
            boton(Boton.Abajo); boton(Boton.A)
            hasta("el explorador") { estado.explorador?.entradas != null }; foto("App_ConfigCarpeta")
            boton(Boton.Y)
            hasta("guardado") { File(destino, "Respaldos").listFiles().orEmpty().any { it.name.endsWith(".json") } }
            pintar(); assertTrue(nav.paneles.isNotEmpty(), "se regresa al panel, no se sale")
        }
        val archivo = File(destino, "Respaldos").listFiles()!!.single { it.name.endsWith(".json") }
        assertFalse("clave-secreta" in archivo.readText())
        val otra = EstadoAio(persistir = false)
        probar(preparar = { carpetaDatos = otra.carpetaDatos; generales.carpetaPrincipal = destino.path; abrirConfiguracion(PaginaAjustes.Respaldo, ajuste = "configImportar") }) {
            pintar(); boton(Boton.A)
            fun fila(c: String) = (nav.filaDePanel(0) as com.aio.cine.FilaPanel).contenido().flatMap { it.filas }.firstOrNull { it.clave == c }
            enPanel("imp:archivo"); boton(Boton.A); hasta("el explorador") { estado.explorador?.entradas?.isNotEmpty() == true }; foto("App_ConfigArchivo"); boton(Boton.A)
            hasta("pide la contraseña") { fila("imp:contrasena") != null }
            (fila("imp:contrasena") as com.aio.cine.FilaCampo).escribir("mala"); pintar(); enPanel("imp:abrir"); boton(Boton.A)
            hasta("dice que no es") { fila("imp:archivo")!!.explicacion.contains("no es esa") }
            (fila("imp:contrasena") as com.aio.cine.FilaCampo).escribir("mi contraseña"); pintar(); enPanel("imp:abrir"); boton(Boton.A)
            hasta("lo que trae") { fila("imp:claves") != null }
            assertEquals("1 clave", (fila("imp:claves") as com.aio.cine.FilaMarca).valor)
            enPanel("imp:claves"); foto("App_ConfigImportar")
            enPanel("imp:poner"); boton(Boton.A); boton(Boton.Abajo); boton(Boton.A)
            hasta("lista") { com.aio.datos.ConfiguracionPendiente.hay(estado.carpetaDatos) }
            hasta("lo dice") { fila("imp:lista") != null }; foto("App_ConfigLista")
            assertFalse(File(estado.carpetaDatos, "claves.properties").exists(), "todavía no")
        }
        com.aio.datos.ConfiguracionPendiente.alEmpezar(otra.carpetaDatos, otra.carpetaNuvio)
        assertTrue("clave-secreta" in File(otra.carpetaDatos, "claves.properties").readText())
    }

    /** Almacenamiento: por partes, los instaladores y lo que se liberó. */
    @Test fun liberarEspacio() {
        val m = MotoresJuegos.crear(false); val raiz = m.biblioteca.carpetas.root.toFile()
        fun f(r: String, n: Int) = File(raiz, r).apply { parentFile.mkdirs(); java.io.RandomAccessFile(this, "rw").use { it.setLength(n.toLong()) } }
        val cine = f("Manifiestos/imagenes/cine_a.jpg", 42_000_000); val juego = f("Manifiestos/imagenes/juego_a.jpg", 61_000_000); f("Manifiestos/imagenes/mini_a_300.jpg", 9_000_000); f("Manifiestos/fichas/a.json", 3_000_000); f("Registros/a.log", 400_000)
        val zip = f("Hades II.zip", 900_000_000)
        probar(preparar = { motoresDePrueba = m; abrirConfiguracion(PaginaAjustes.Carpetas, ajuste = "borrarSeguro") }) {
            fun fila(c: String) = nav.filas.first { it.clave.clave == c }.fila
            hasta("medir") { (fila("borrarSeguro") as com.aio.cine.FilaBoton).activa && (fila("instaladores") as com.aio.cine.FilaPanel).valor.startsWith("1 archivo") }
            nav.resaltado = null; foto("App_Almacenamiento")
            nav.abrir(PaginaAjustes.Carpetas, ajuste = "espacio"); pintar(); boton(Boton.A); foto("App_AlmacenamientoPartes")
            enPanel("borrar:Cine"); boton(Boton.A); assertTrue(cine.exists(), "pregunta antes"); foto("App_AlmacenamientoPregunta"); boton(Boton.Abajo); boton(Boton.A)
            hasta("borrar los de Cine") { !cine.exists() }; assertTrue(juego.exists())
            boton(Boton.B); nav.abrir(PaginaAjustes.Carpetas, ajuste = "instaladores"); pintar(); boton(Boton.A); foto("App_AlmacenamientoInstaladores")
            enPanel("instalador:0"); boton(Boton.A); boton(Boton.Abajo); boton(Boton.A); hasta("borrar el zip") { !zip.exists() }
            hasta("decir cuánto") { "Se liberaron" in fila("borrarSeguro").explicacion }
            nav.abrir(PaginaAjustes.Carpetas, ajuste = "borrarSeguro"); hasta("medir otra vez") { (fila("borrarSeguro") as com.aio.cine.FilaBoton).activa }
            boton(Boton.A); boton(Boton.Abajo); boton(Boton.A); hasta("todo lo seguro") { !juego.exists() }
        }
    }

    @Test fun abrirDesdeFueraVaAlLugarConNombre() = probar {
        for (p in PaginaAjustes.entries) { estado.abrirConfiguracion(p); pintar(); assertEquals(p, nav.pagina); assertTrue(nav.indice >= 0, "$p tiene ajustes") }
        estado.abrirConfiguracion(PaginaAjustes.Carpetas, ajuste = "borrarSeguro"); pintar()
        assertEquals("borrarSeguro", nav.enfocada?.clave?.clave)
        // «Conectar» de Descargas de otras fuentes: el panel de esa clave
        estado.abrirConfiguracion(PaginaAjustes.Claves, ajuste = claveDe(com.aio.configuracion.ServicioClave.TorBox)); nav.abrirPanel(); pintar()
        assertEquals("Clave de TorBox", nav.filaDePanel(0)?.titulo)
        // Cine (desde el reproductor)
        estado.abrirConfiguracionCine(); completa()
        assertEquals(PaginaCine.Fuentes, nav.paginaCine)
        assertTrue(nav.paneles.isEmpty(), "abrir otra parte cierra los paneles")
    }

    @Test fun losAioPropertiesViejosSeSiguenLeyendo() {
        // un archivo viejo con claves que ya no se usan (temas, Big Picture, idioma, la combinación del menú rápido) se lee sin error
        val p = Properties().apply {
            setProperty("primerInicioHecho", "true"); setProperty("negroPuro", "true"); setProperty("textoGrande", "true")
            setProperty("formatoHora", "Veinticuatro"); setProperty("temaInicio", "Mosaico"); setProperty("aio_modo_big_picture", "Siempre")
            setProperty("prioridadBajaEnJuego", "true")
            setProperty("apariencia", "Desenfoque;Alta;Oscuro;Notificaciones"); setProperty("avisos.duracion", "6")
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
        ultimo = registro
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
            val y = filaEn(0, ultimo)
            raton(androidx.compose.ui.input.pointer.PointerEventType.Press, y, true)
            for (k in 1..13) raton(androidx.compose.ui.input.pointer.PointerEventType.Move, y + k * 13f, true)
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

    /** Sistema › Actualizaciones en cada momento, y cada sección como quedó. */
    @Test fun capturasDeActualizacionesYSecciones() {
        val nueva = com.aio.actualizar.PublicacionAio(215, "abcdef0", "2026-12-23", listOf("Teclado en pantalla con el dedo", "Portadas de Epic, GOG y Xbox"), com.aio.actualizar.PaqueteAio(com.aio.actualizar.PublicacionAio.Portable, 268_000_000, "0".repeat(64)), null)
        class Fuente(val hay: Boolean, val hasta: Long, val espera: Boolean) : com.aio.actualizar.FuenteActualizaciones {
            override fun ultima() = if (hay) nueva else null
            override fun descargar(numero: Int, paquete: com.aio.actualizar.PaqueteAio, destino: File, cancelado: () -> Boolean, avance: (Long) -> Unit) { avance(hasta); while (espera && !cancelado()) Thread.sleep(5); throw java.io.IOException("se cortó la conexión") }
        }
        val casa = java.nio.file.Files.createTempDirectory("aio-cap").toFile()
        val alcance = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO)
        fun con(f: Fuente) = com.aio.actualizar.Actualizador(alcance, File(casa, "a"), { false }, com.aio.actualizar.VersionAio(214, "5558db21", "2026-12-22"), com.aio.actualizar.Instalacion.Portable(casa, File(casa, "AIO.exe")), f, avisar = { _, _ -> })
        fun hasta(si: () -> Boolean) { val fin = System.currentTimeMillis() + 5_000; while (!si()) { check(System.currentTimeMillis() < fin) { "no llegó" }; Thread.sleep(5) } }
        fun foto(nombre: String, a: com.aio.actualizar.Actualizador, despues: Prueba.() -> Unit = {}) = capturar(nombre, 1200, preparar = { actualizadorDePrueba = a; abrirConfiguracion(PaginaAjustes.Actualizaciones, ajuste = "actualizar") }) { nav.resaltado = null; despues() }
        foto("N_Actualizaciones_AlDia", con(Fuente(false, 0, false)).also { a -> a.buscar(); hasta { a.estado is com.aio.actualizar.EstadoActualizacion.AlDia } })
        val hay = con(Fuente(true, 0, false)).also { a -> a.buscar(); hasta { a.estado is com.aio.actualizar.EstadoActualizacion.Hay } }
        foto("N_Actualizaciones_Hay", hay)
        val bajando = con(Fuente(true, 121_000_000, true)).also { a -> a.buscar(bajar = true); hasta { (a.estado as? com.aio.actualizar.EstadoActualizacion.Descargando)?.van == 121_000_000L } }
        foto("N_Actualizaciones_Descargando", bajando) {
            assertTrue("45 %" in nav.enfocada!!.fila.titulo, nav.enfocada!!.fila.titulo)
            // un clic en Actualizar la baja; A (o un toque) la cancela y vuelve a ofrecerla
            boton(Boton.A); hasta { estado.actualizadorDePrueba!!.estado is com.aio.actualizar.EstadoActualizacion.Hay }
            boton(Boton.A); hasta { estado.actualizadorDePrueba!!.estado is com.aio.actualizar.EstadoActualizacion.Descargando }; pintar()
        }
        bajando.cancelar()
        File(casa, "a/nueva").mkdirs(); File(casa, "a/nueva/AIO.exe").writeText("x"); File(casa, "a/lista.json").writeText("""{"numero":215}""")
        val lista = con(Fuente(true, 0, false)).also { a -> a.iniciar(); hasta { a.estado is com.aio.actualizar.EstadoActualizacion.Lista } }
        foto("N_Actualizaciones_Reiniciar", lista)
        // un solo botón, sin preguntar: AIO se cierra, se actualiza y se abre sola
        foto("N_Actualizaciones_Poniendo", lista) { boton(Boton.A); assertEquals(0, nav.paneles.size); hasta { estado.actualizadorDePrueba!!.estado !is com.aio.actualizar.EstadoActualizacion.Lista } }
        for (g in GrupoAjustes.entries) capturar("N_Seccion_${g.name}", 1200, preparar = { if (g == GrupoAjustes.Cine) abrirConfiguracionCine() else abrirConfiguracion(PaginaAjustes.de(g).first()) }) { nav.resaltado = null }
        casa.deleteRecursively()
    }

    @Test fun capturasDeLaLista() {
        // las tres posiciones: arriba, a la mitad y al final
        capturar("N_Configuracion_Arriba", preparar = { abrirConfiguracion(PaginaAjustes.Sonidos, ajuste = "sonidosVolumen") }) { nav.resaltado = null }
        capturar("N_Configuracion_Mitad", preparar = { abrirConfiguracion(PaginaAjustes.Tiendas, ajuste = "tiendas") }) { nav.resaltado = null }
        capturar("N_Configuracion_Final", preparar = { abrirConfiguracion(PaginaAjustes.Respaldo, ajuste = "respaldoImportar") }) { nav.resaltado = null }
        // el foco en cada tipo de fila
        for ((n, a) in listOf(
            "Selector" to (PaginaAjustes.Aspecto to "color"), "Interruptor" to (PaginaAjustes.Aspecto to "textoGrande"), "Barra" to (PaginaAjustes.MusicaReproduccion to "volumen"),
            "Boton" to (PaginaAjustes.Aspecto to "color:propio"), "Panel" to (PaginaAjustes.Claves to "clave:SteamGridDB"), "Mando" to (PaginaAjustes.Control to "btn:A"),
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
        capturar("N_Configuracion_IconosTeclado", preparar = { controles.estiloBotones = com.aio.entrada.EstiloBotones.Teclado; abrirConfiguracion(PaginaAjustes.Control, ajuste = "estiloBotones") }) { nav.resaltado = null }
        capturar("N_Configuracion_Teclado", preparar = { abrirConfiguracion(PaginaAjustes.Aspecto, ajuste = "color") }) { tecla(Key.DirectionDown); tecla(Key.DirectionDown) }
    }
}
