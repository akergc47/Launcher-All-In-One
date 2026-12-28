@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.descargas

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.Encima
import com.aio.app.EstadoAio
import com.aio.app.MotoresJuegos
import com.aio.cine.EstadoCine
import com.aio.cine.PantallaCine
import com.aio.configuracion.PaginaAjustes
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MotorMusicaMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.motor.DownloadJob
import com.aio.juegos.motor.DownloadState
import com.aio.musica.EstadoMusica
import com.aio.prueba.enHiloUi
import com.aio.shell.Seccion
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import com.aio.ui.SonidosNavegacion
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La notificación de descarga en AIO entera: en todas partes, sin quitarle nada a la pantalla de atrás. Con sus capturas. */
class DescargasEnLaAppTest {
    private class Prueba(
        val e: ImageComposeScene, val d: Despachador, val estado: EstadoAio, val motores: MotoresJuegos, val juegos: EstadoJuegos, val cine: EstadoCine, val motorCine: MotorCineMuestra,
        val musica: EstadoMusica, val registro: RegistroMedidas, val reloj: LongArray, val alto: Int,
    ) {
        var t = 0L
        fun cuadros(n: Int = 3) = repeat(n) { t += 16_666_667L; e.render(t) }
        fun poner(vararg j: DownloadJob) { motores.descargas.trabajos = j.toList(); esperar() }
        /** Deja pasar el tiempo de verdad: la cola se mira cada 200 ms y la barra llega en medio segundo. */
        fun esperar(ms: Long = 850) { val fin = System.currentTimeMillis() + ms; while (System.currentTimeMillis() < fin) { cuadros(1); Thread.sleep(8) } }
        fun evento(b: Boton, f: TipoEvento) { d.enviar(EventoEntrada(b, f, Aparato.Control)); cuadros() }
        fun boton(b: Boton) { evento(b, TipoEvento.Pulsar); evento(b, TipoEvento.Soltar) }
        fun mantener(b: Boton) { evento(b, TipoEvento.Pulsar); reloj[0] += 1000; d.mantenedor.paso(); cuadros(); evento(b, TipoEvento.Soltar); cuadros(20) }
        fun clic(x: Float, y: Float) {
            e.sendPointerEvent(PointerEventType.Move, Offset(x, y)); cuadros(1)
            e.sendPointerEvent(PointerEventType.Press, Offset(x, y), button = PointerButton.Primary); cuadros(1)
            e.sendPointerEvent(PointerEventType.Release, Offset(x, y), button = PointerButton.Primary); cuadros(20)
        }
        private fun caja(n: String) = registro.todas().lastOrNull { it.valor == n }
        fun pildora() = caja("aviso-descarga")
        fun anillo() = caja("aviso-descarga-anillo")
        fun lista() = caja("aviso-descarga-lista")
        fun dice(t: String) = registro.todas().any { it.tipo == "txt" && it.valor == t }
        fun captura(nombre: String) {
            cuadros(2)
            val dir = File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }
            File(dir, "$nombre.png").writeBytes(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        }
    }

    private fun probar(alto: Int = 810, cuerpo: Prueba.() -> Unit): Unit = enHiloUi {
        val estado = EstadoAio(persistir = false); val motores = MotoresJuegos.crear(false); estado.motoresDePrueba = motores
        val juegos = EstadoJuegos(); val cine = EstadoCine(); val motorCine = MotorCineMuestra(); val musica = EstadoMusica(); val reloj = longArrayOf(0L)
        val d = Despachador { reloj[0] }; val registro = RegistroMedidas()
        val e = ImageComposeScene(1440, alto, Density(1f)) {
            CompositionLocalProvider(LocalRegistroMedidas provides registro) {
                AppAio(cine = motorCine, abrirEnlace = {}, estado = estado, juegos = juegos, estadoCine = cine, musica = MotorMusicaMuestra().also { m -> androidx.compose.runtime.remember { m } }, estadoMusica = musica, despachador = d)
            }
        }
        try { Prueba(e, d, estado, motores, juegos, cine, motorCine, musica, registro, reloj, alto).run { cuadros(); cuerpo() } } finally { e.close() }
    }

    private val uno get() = trabajo("a", avance = 0.62f, totalGb = 26.0, mbs = 24, creado = System.currentTimeMillis(), titulo = "Hades II · Mi fuente")
    private fun varios() = arrayOf(
        uno, trabajo("b", avance = 0.21f, totalGb = 48.0, mbs = 17, creado = System.currentTimeMillis(), titulo = "Forza Horizon 5 · Mi fuente"),
        trabajo("c", DownloadState.QUEUED, totalGb = 12.0, creado = System.currentTimeMillis(), titulo = "Stardew Valley · Mi fuente"),
        trabajo("d", DownloadState.FAILED, avance = 0.4f, creado = System.currentTimeMillis(), titulo = "Sea of Thieves · Mi fuente", mensaje = "C:\\Users\\Ana\\x.rar"),
    )

    @Test fun acompanaPorTodaLaAppSinTaparNiQuitarElEnfoque() {
        for ((alto, sufijo) in listOf(810 to "", 900 to "_1610")) probar(alto) {
            assertNull(pildora(), "sin descargas no hay nada")
            poner(uno)
            val p = assertNotNull(pildora(), "sale al empezar")
            assertTrue(kotlin.math.abs(p.x - 24f) < 0.6f && kotlin.math.abs(p.y + p.alto - (alto - 6f)) < 0.6f, "$p")
            assertTrue(dice("Hades II") && dice("62 % · 24 MB/s · 8 min"))
            val lugares: List<Pair<String, () -> Unit>> = listOf(
                "Inicio" to { estado.seccion = Seccion.Inicio }, "Juegos" to { estado.seccion = Seccion.Juegos },
                "Estadisticas" to { juegos.pestana = PestanaJuegos.Estadisticas },
                "Cine" to { estado.seccion = Seccion.Cine }, "Ficha" to { cine.abrirFicha(com.aio.datos.MuestraCine.dune) },
                "Musica" to { estado.seccion = Seccion.Musica },
                "Configuracion" to { estado.abrirConfiguracion(PaginaAjustes.Fuentes, ajuste = "avisoDescarga") }, "Novedades" to { estado.encima = Encima.Novedades },
            )
            for ((nombre, ir) in lugares) {
                ir(); cuadros(40)
                val q = assertNotNull(pildora(), "$nombre: sigue ahí")
                captura("App_Descarga_$nombre$sufijo")
                // las indicaciones de botones no quedan debajo
                registro.todas().filter { it.valor == com.aio.shell.MarcaLeyendas }.lastOrNull()?.let { l ->
                    if (nombre != "Musica") assertTrue(l.x >= q.x + q.ancho || q.y + q.alto <= l.y, "$nombre: ${l.x} contra ${q.x + q.ancho}")
                }
            }
        }
    }

    @Test fun noTocaElControlNiElTeclado() = probar {
        poner(uno)
        repeat(2) { boton(Boton.Derecha) }
        assertEquals(2, estado.enfocadoInicio, "la cruceta es del Inicio")
        e.sendKeyEvent(KeyEvent(Key.DirectionRight, KeyEventType.KeyDown)); e.sendKeyEvent(KeyEvent(Key.DirectionRight, KeyEventType.KeyUp)); cuadros()
        assertEquals(3, estado.enfocadoInicio, "y las flechas")
        // un clic en ella no le quita el teclado a la pantalla ni llega al juego de atrás
        val p = pildora()!!
        clic(p.x + 100, p.y + 20)
        assertNotNull(lista(), "se despliega"); assertEquals(3, estado.enfocadoInicio); assertNull(juegos.ficha)
        e.sendKeyEvent(KeyEvent(Key.DirectionRight, KeyEventType.KeyDown)); e.sendKeyEvent(KeyEvent(Key.DirectionRight, KeyEventType.KeyUp)); cuadros()
        assertEquals(4, estado.enfocadoInicio, "desplegada, las flechas siguen siendo del Inicio")
        boton(Boton.Izquierda); assertEquals(3, estado.enfocadoInicio)
        clic(p.x + 100, p.y + 20); cuadros(60); assertNull(lista(), "otro toque la recoge")
    }

    @Test fun menuMantenidoLaOcultaYUnToqueSigueAbriendoElMenu() = probar {
        // sin descarga, Menú abre el menú al presionarlo, como siempre
        evento(Boton.Menu, TipoEvento.Pulsar); assertTrue(estado.menuPrincipal); evento(Boton.Menu, TipoEvento.Soltar); boton(Boton.Menu); assertFalse(estado.menuPrincipal)
        poner(uno)
        evento(Boton.Menu, TipoEvento.Pulsar)
        reloj[0] += 300; cuadros(); assertTrue(dice("Ocultar descarga"), "el círculo dice qué va a pasar"); captura("App_Descarga_Manteniendo")
        reloj[0] += 700; d.mantenedor.paso(); cuadros(); evento(Boton.Menu, TipoEvento.Soltar); cuadros(20)
        assertTrue(estado.descargas.oculta); assertFalse(estado.menuPrincipal, "mantenido no abre el menú")
        assertNull(pildora()); assertNotNull(anillo()); captura("App_Descarga_Oculta")
        boton(Boton.Menu); assertTrue(estado.menuPrincipal, "un toque sí")
        cuadros(30); boton(Boton.Menu); cuadros(30); assertFalse(estado.menuPrincipal)
        mantener(Boton.Menu); assertFalse(estado.descargas.oculta); assertNotNull(pildora())
        // con el dedo o el ratón
        val p = pildora()!!; clic(p.x + p.ancho - 20, p.y + 22); assertTrue(estado.descargas.oculta)
        val a = anillo()!!; clic(a.x + 22, a.y + 22); assertFalse(estado.descargas.oculta)
        // con el teclado, Inicio (que sola abre el menú)
        e.sendKeyEvent(KeyEvent(Key.MoveHome, KeyEventType.KeyDown)); cuadros(); reloj[0] += 1000; d.mantenedor.paso(); e.sendKeyEvent(KeyEvent(Key.MoveHome, KeyEventType.KeyUp)); cuadros()
        assertTrue(estado.descargas.oculta); assertFalse(estado.menuPrincipal)
        // el botón que se eligió en Configuración; Menú vuelve a ser solo Menú
        motores.preferencias.avisoDescargaAtajo = AtajoDescarga.Y; cuadros()
        mantener(Boton.Y); assertFalse(estado.descargas.oculta)
        evento(Boton.Menu, TipoEvento.Pulsar); assertTrue(estado.menuPrincipal, "sin esperar a soltarlo"); evento(Boton.Menu, TipoEvento.Soltar); boton(Boton.Menu)
        motores.preferencias.avisoDescargaAtajo = AtajoDescarga.Ninguno; cuadros(); mantener(Boton.Y); assertFalse(estado.descargas.oculta)
        motores.preferencias.avisoDescarga = false; esperar(); assertNull(pildora(), "apagada en Configuración")
    }

    @Test fun susAjustesEstanEnUnaSolaFila() = probar {
        estado.abrirConfiguracion(PaginaAjustes.Fuentes, ajuste = "avisoDescarga"); cuadros(40)
        assertTrue(com.aio.configuracion.buscarAjustes("notificacion descarga", estado.ajustes.filas).any { it.fila?.clave?.clave == "avisoDescarga" }, "el buscador la encuentra")
        boton(Boton.A); cuadros(40)
        for (t in listOf("Ver la descarga en toda la app", "Dónde va", "Ocultarla y regresarla", "Sonido al terminar")) assertTrue(dice(t), t)
        captura("App_Descarga_Ajustes")
        boton(Boton.A); cuadros(10)
        assertFalse(motores.preferencias.avisoDescarga); assertFalse(dice("Dónde va"), "apagada, lo demás sobra")
    }

    @Test fun laPrimeraVezDiceComoOcultarlaSinDetenerNada() = probar {
        estado.guias.habilitadas = true
        poner(uno); esperar(1_000)
        assertTrue(dice("la oculta y la regresa")); captura("App_Descarga_PrimeraVez")
        assertNull(estado.guias.actual, "no es una guía que espere un botón"); boton(Boton.Derecha); assertEquals(1, estado.enfocadoInicio)
        esperar(9_500); assertFalse(dice("la oculta y la regresa"), "se va sola"); assertTrue(estado.guias.vista(com.aio.guias.Guias.AvisoDescarga))
    }

    @Test fun variasSeDesplieganYSePausan() = probar {
        poner(*varios())
        assertTrue(dice("Hades II y 3 más")); captura("App_Descarga_Varias")
        val p = pildora()!!; clic(p.x + 100, p.y + 20); esperar(500)
        for (n in listOf("Hades II", "Forza Horizon 5", "Stardew Valley", "Sea of Thieves", "No se pudo descargar")) assertTrue(dice(n), n)
        assertFalse(registro.todas().any { "Ana" in it.valor || ".rar" in it.valor }, "nada de archivos ni carpetas")
        captura("App_Descarga_VariasLista")
        // «Abrir carpeta»: la de la que está bajando (la pantalla de Descargas se está rehaciendo)
        val abiertas = mutableListOf<String>()
        motores.descargas.abridor = { abiertas += it.toString(); com.aio.juegos.ResultadoAbrir.Abierto }
        val seccion = estado.seccion
        val l = lista()!!; clic(l.x + 60, l.y + l.alto - 28); cuadros(60)
        assertEquals(seccion, estado.seccion, "sin salir de donde estabas"); assertNull(lista())
    }

    @Test fun alTerminarSuenaSeCelebraYSeVa() = probar {
        estado.celebracionMs = 900
        poner(uno)
        val antes = SonidosNavegacion.pedidos
        motores.descargas.trabajos = listOf(uno.copy(state = DownloadState.DONE, progress = 1f))
        esperar(620)
        assertEquals(SonidosNavegacion.Momento.DescargaLista, SonidosNavegacion.ultimo); assertEquals(antes + 1, SonidosNavegacion.pedidos)
        assertTrue(dice("Descarga completa")); captura("App_Descarga_Completa")
        // mientras tanto, mantener Menú no la guarda: es el botón de siempre
        evento(Boton.Menu, TipoEvento.Pulsar); assertTrue(estado.menuPrincipal); evento(Boton.Menu, TipoEvento.Soltar); boton(Boton.Menu)
        esperar(1500)
        assertNull(pildora()); assertNull(anillo()); assertFalse(estado.descargas.hay, "no queda nada")
        // guardada también se celebra, en su círculo
        poner(uno.copy(id = "z")); estado.descargas.alternar(); cuadros(20)
        motores.descargas.trabajos = listOf(uno.copy(id = "z", state = DownloadState.DONE, progress = 1f)); esperar(700)
        assertNotNull(anillo()); captura("App_Descarga_CompletaOculta"); esperar(1500); assertNull(anillo())
        // sin sonido, si así se pidió
        motores.preferencias.avisoDescargaSonido = false
        poner(uno.copy(id = "y")); val n = SonidosNavegacion.pedidos
        motores.descargas.trabajos = listOf(uno.copy(id = "y", state = DownloadState.DONE)); esperar(500); assertEquals(n, SonidosNavegacion.pedidos)
    }

    @Test fun enPausaYSiFallaSeQueda() = probar {
        poner(uno.copy(state = DownloadState.PAUSED)); assertNull(pildora(), "una que ya estaba en pausa no sale")
        poner(uno); poner(uno.copy(state = DownloadState.PAUSED)); assertTrue(dice("En pausa · 62 %")); captura("App_Descarga_Pausa")
        poner(uno.copy(state = DownloadState.FAILED, message = "C:\\Users\\Ana\\x.rar")); assertTrue(dice("No se pudo descargar")); captura("App_Descarga_Fallo")
        esperar(1500); assertNotNull(pildora())
        mantener(Boton.Menu); assertFalse(estado.descargas.hay, "el atajo la quita")
        poner(uno); poner(uno.copy(state = DownloadState.CANCELED)); assertNull(pildora(), "cancelada, se va")
    }

    @Test fun sobreUnaPeliculaLaDibujaElReproductor() = probar {
        poner(uno)
        estado.seccion = Seccion.Cine
        cine.abrir(PantallaCine.Reproductor(motorCine.pedirFuentes(com.aio.cine.PedidoReproduccion(com.aio.datos.MuestraCine.tlou, com.aio.datos.MuestraCine.episodios[2])))); cuadros(10)
        assertNull(pildora(), "la ventana del video la taparía")
        val v = assertNotNull(motorCine.descargaMostrada); assertEquals("Hades II", v.titulo); assertEquals("Menu", v.boton); assertEquals(0.62f, v.avance); assertFalse(v.oculta)
        mantener(Boton.Menu); assertTrue(motorCine.descargaMostrada!!.oculta)
        motorCine.servicios!!.alOcultarDescarga(); cuadros(); assertFalse(motorCine.descargaMostrada!!.oculta, "su botón en la página")
        boton(Boton.A); assertTrue("A:Pulsar" in motorCine.botones, "los botones siguen siendo de la película")
        // en imagen en imagen vuelve a dibujarla AIO
        motorCine.alternarImagenEnImagen(); cuadros(40)
        assertNull(motorCine.descargaMostrada); assertNotNull(pildora())
    }

    @Test fun seCorreConElMenuElTecladoYElMini() = probar {
        poner(uno)
        estado.abrirMenuLateral(); cuadros(40); assertTrue(pildora()!!.x > 700f, "no tapa el menú"); captura("App_Descarga_ConMenu")
        estado.menuPrincipal = false; motores.preferencias.avisoDescargaLugar = LugarDescarga.ArribaDerecha; cuadros(30)
        val antes = pildora()!!.x
        mantener(Boton.L3); cuadros(30); assertTrue(musica.miniAbierto); assertTrue(pildora()!!.x < antes - 400f, "al lado del mini reproductor"); captura("App_Descarga_ConMini")
        boton(Boton.B); motores.preferencias.avisoDescargaLugar = LugarDescarga.AbajoDerecha; cuadros(30); captura("App_Descarga_AbajoDerecha")
    }
}
