@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.aio.conexiones

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.aio.app.AppAio
import com.aio.app.Encima
import com.aio.app.EstadoAio
import com.aio.datos.MotorCineMuestra
import com.aio.datos.MotorMusicaMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.guias.Guias
import com.aio.prueba.enHiloUi
import com.aio.reproduccion.DisponibleLossless
import com.aio.shell.Seccion
import com.aio.ui.LocalRegistroMedidas
import com.aio.ui.RegistroMedidas
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** «Conexiones rápidas»: lo que hace el panel sin ventana y, en la app, con el control, el teclado y el ratón. */
class PanelConexionesTest {
    // ───────────── Sin ventana (un segundo dura 10 ms)

    private fun solo(p: ProveedorSimulado = ProveedorSimulado(), ls: LosslessSimulado = LosslessSimulado(), cuerpo: suspend CoroutineScope.(EstadoConexiones, ProveedorSimulado) -> Unit) = runBlocking {
        val trabajo = Job(coroutineContext[Job])
        try { val e = EstadoConexiones(p, CoroutineScope(coroutineContext + trabajo), ls, segundo = 10); SeccionConexiones.entries.forEach { e.actualizar(it) }; cuerpo(e, p) } finally { trabajo.cancelAndJoin() }
    }
    private suspend fun hasta(que: String, listo: () -> Boolean) { val fin = System.currentTimeMillis() + 5_000; while (!listo()) { check(System.currentTimeMillis() < fin) { "no llegó: $que" }; delay(2) } }
    private fun EstadoConexiones.fila(k: String) = filas().first { it.clave == k }

    @Test fun unCambioDePantallaSinContestarSeDeshace() = solo { e, p ->
        e.irA(SeccionConexiones.Pantallas)
        e.fila("proy:SoloSegunda").a!!(); hasta("a prueba") { e.cambio != null }
        assertEquals(Proyeccion.SoloSegunda, p.proyeccion)
        hasta("regresó") { p.proyeccion == Proyeccion.Extender }; assertNull(e.cambio)
        // confirmado, se queda y se guarda
        val m = p.monitores[0]; val otro = m.modos.first { it.hz == 60 }
        e.abrir(PaginaConexiones.Modos(m.id)); e.fila("modo:$otro").a!!(); hasta("a prueba") { e.cambio != null }
        assertTrue(p.pedidos.none { it.startsWith("modo.guardar") }, "mientras se decide no se guarda")
        e.conservarCambio(); hasta("guardado") { "modo.guardar:$otro" in p.pedidos }; delay(250); assertEquals(otro, p.monitores[0].modo)
    }

    @Test fun cerrarElPanelTambienDeshaceYDejaDeLeer() = solo { e, p ->
        val vida = launch { e.vivir() }
        e.irA(SeccionConexiones.Pantallas); e.fila("proy:Duplicar").a!!(); hasta("a prueba") { e.cambio != null }
        vida.cancelAndJoin(); hasta("regresó") { p.proyeccion == Proyeccion.Extender }
        delay(50); val n = p.lecturas; delay(200); assertEquals(n, p.lecturas, "cerrado no lee nada")
        hasta("suelta el ayudante") { p.cerrado == 1 }
    }

    @Test fun elVolumenSoloMandaLoUltimo() = solo(ProveedorSimulado(tardanza = 20)) { e, p ->
        e.irA(SeccionConexiones.Sonido)
        repeat(10) { e.fila("volumen").let { f -> f.poner!!(f.nivel + PasoNivel) } }
        assertEquals("95 %", e.resumen(SeccionConexiones.Sonido), "se ve enseguida")
        hasta("llegó") { p.audio.volumen == 95 }; assertTrue(p.pedidos.count { it.startsWith("volumen") } <= 3, "${p.pedidos}")
        // sube con el silencio puesto: se oye otra vez
        p.audio = p.audio.copy(silencio = true, volumen = 50); delay(40); e.actualizar(SeccionConexiones.Sonido); e.fila("volumen").poner!!(60); hasta("con sonido") { !p.audio.silencio }
    }

    @Test fun lasFallasSeDicenYNoRompenNada() = solo(ProveedorSimulado().apply { fallas = mapOf("bt.conectar" to "No contestó.", "leer:brillo" to "Sin brillo.") }) { e, _ ->
        e.fila("bt:AA:BB:CC:00:00:03").a!!(); assertTrue(e.ocupadas.isNotEmpty())
        hasta("falló") { e.resultados["bt:AA:BB:CC:00:00:03"] == ResultadoAccion("No contestó.", true) }; assertTrue(e.ocupadas.isEmpty())
        e.irA(SeccionConexiones.Brillo); assertEquals("Sin brillo.", e.filas().single().detalle); assertNull(e.enfocada(e.filas())); assertFalse(e.mover(e.filas(), 1))
    }

    @Test fun losslessEsElMismoInterruptorDelReproductor() {
        val ls = LosslessSimulado()
        solo(ls = ls) { e, _ ->
            e.irA(SeccionConexiones.Lossless); assertEquals("Desactivado", e.resumen(SeccionConexiones.Lossless))
            e.fila("ls").a!!(); hasta("activado") { ls.interruptor.activo && e.ocupadas.isEmpty() }
            assertEquals(1, ls.abiertas, "cerrado: lo abre primero"); assertEquals(listOf("ctrl+alt+s"), ls.enviados); assertEquals("Activado", e.resumen(SeccionConexiones.Lossless)); assertEquals(true, e.fila("ls").ls)
            // al empezar una película con «Activar al empezar», ya está puesto: no se manda otra vez (lo apagaría)
            assertNull(ls.interruptor.encender("ctrl+alt+s")); assertEquals(1, ls.enviados.size)
            // lo cerraron por fuera: su efecto se fue
            ls.estado = DisponibleLossless.Cerrado; e.actualizar(SeccionConexiones.Lossless); assertEquals("Desactivado", e.resumen(SeccionConexiones.Lossless))
            e.fila("lsAbrir").a!!(); hasta("abierto") { ls.abiertas == 2 && e.ocupadas.isEmpty() }; assertFalse(ls.interruptor.activo, "abrirlo no lo activa")
        }
        solo(ls = LosslessSimulado(DisponibleLossless.NoInstalado)) { e, _ ->
            e.irA(SeccionConexiones.Lossless); assertEquals("No instalado", e.resumen(SeccionConexiones.Lossless)); assertNull(e.fila("ls").a)
            assertTrue(e.filas().any { "LosslessScaling.exe" in it.detalle }, "dice dónde buscó")
            e.fila("lsAbrir").a!!(); hasta("lo dice") { e.resultados["lsAbrir"]?.error == true }
        }
    }

    // ───────────── En la app

    private class Prueba(val e: ImageComposeScene, val estado: EstadoAio, val d: Despachador, val p: ProveedorSimulado, val ls: LosslessSimulado, val registro: RegistroMedidas) {
        var t = 0L
        fun cuadros(n: Int = 4) = repeat(n) { t += 16_666_667L; e.render(t) }
        fun boton(vararg b: Boton) = b.forEach { for (f in listOf(TipoEvento.Pulsar, TipoEvento.Soltar)) d.enviar(EventoEntrada(it, f, Aparato.Control)); cuadros() }
        fun tecla(k: Key) { e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyDown)); e.sendKeyEvent(KeyEvent(k, KeyEventType.KeyUp)); cuadros() }
        fun dice(x: String) = registro.todas().any { it.tipo == "txt" && it.valor == x }
        fun hasta(que: String, listo: () -> Boolean) {
            val fin = System.currentTimeMillis() + 8_000
            while (!listo()) { check(System.currentTimeMillis() < fin) { "no llegó: $que. Se ve: ${registro.todas().filter { it.tipo == "txt" }.map { it.valor }}" }; cuadros(1); bombear() }
            cuadros()
        }
        /** Las esperas de las corrutinas vuelven por la cola de la interfaz. */
        fun bombear() { val cola = java.awt.Toolkit.getDefaultToolkit().systemEventQueue; val lazo = cola.createSecondaryLoop(); javax.swing.Timer(12) { lazo.exit() }.apply { isRepeats = false; start() }; lazo.enter() }
        fun raton(x: Float, y: Float) {
            val o = Offset(x, y)
            e.sendPointerEvent(PointerEventType.Move, o); e.sendPointerEvent(PointerEventType.Press, o, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            e.sendPointerEvent(PointerEventType.Release, o, buttons = PointerButtons(), button = PointerButton.Primary); cuadros()
        }
        fun clic(valor: String, lado: Float = 0.5f) { val m = registro.todas().last { it.valor == valor }; raton(m.x + m.ancho * lado, m.y + m.alto / 2) }
        fun abrir() { boton(Boton.Menu); repeat(6) { boton(Boton.Abajo) }; boton(Boton.A); hasta("Bluetooth") { dice("Tus dispositivos".uppercase()) } }
        fun captura(n: String) { cuadros(20); File(System.getProperty("aio.capturas") ?: "build/aio-capturas").apply { mkdirs() }.let { File(it, "$n.png").writeBytes(e.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes) } }
    }

    private fun probar(ancho: Int = 1440, alto: Int = 810, p: ProveedorSimulado = ProveedorSimulado(), ls: LosslessSimulado = LosslessSimulado(), guia: Boolean = false, cuerpo: Prueba.() -> Unit): Unit = enHiloUi {
        val estado = EstadoAio(persistir = false).apply { conexionesDePrueba = p; losslessDePrueba = ls; guias.habilitadas = guia }
        val d = Despachador(); val registro = RegistroMedidas()
        val e = ImageComposeScene(ancho, alto, Density(1f)) { CompositionLocalProvider(LocalRegistroMedidas provides registro) { AppAio(cine = MotorCineMuestra(), musica = MotorMusicaMuestra(), abrirEnlace = {}, estado = estado, despachador = d) } }
        try { Prueba(e, estado, d, p, ls, registro).run { cuadros(); abrir(); cuerpo() } } finally { e.close() }
    }

    @Test fun conElControlSinSalirDelMenu() = probar {
        assertEquals(Encima.Nada, estado.encima); assertEquals(Seccion.Inicio, estado.seccion)
        // ↓ al tercer dispositivo (la bocina, sin conectar): A la conecta
        repeat(3) { boton(Boton.Abajo) }; assertTrue(dice("Conectar")); boton(Boton.A)
        hasta("conectada") { p.bt.emparejados[2].conectado }
        // X pide confirmación; B la cancela; dos veces, lo olvida
        boton(Boton.X); assertTrue(dice("¿Olvidar este dispositivo?")); boton(Boton.B); assertTrue(estado.menuPrincipal); assertFalse(dice("¿Olvidar este dispositivo?"))
        assertEquals(4, p.bt.emparejados.size); boton(Boton.X, Boton.X); hasta("olvidada") { p.bt.emparejados.size == 3 }
        // RB: Wi-Fi, Pantallas, Sonido; → sube el volumen
        boton(Boton.RB, Boton.RB, Boton.RB); hasta("Sonido") { dice("SALIDA") }; boton(Boton.Derecha, Boton.Derecha); hasta("55") { p.audio.volumen == 55 }
        boton(Boton.A); hasta("en silencio") { p.audio.silencio }
        // B regresa al menú y otra vez lo cierra
        boton(Boton.B); assertTrue(estado.menuPrincipal); assertFalse(dice("SALIDA")); boton(Boton.B); assertFalse(estado.menuPrincipal)
        boton(Boton.Menu); repeat(6) { boton(Boton.Abajo) }; boton(Boton.A); hasta("donde se quedó") { dice("SALIDA") }
        // ← en una barra la baja; en lo demás regresa al menú, como en los otros
        boton(Boton.Izquierda); assertTrue(dice("SALIDA")); boton(Boton.Abajo, Boton.Izquierda); assertFalse(dice("SALIDA")); assertTrue(estado.menuPrincipal)
        boton(Boton.A); hasta("otra vez") { dice("SALIDA") }
        boton(Boton.Guia); assertFalse(estado.menuPrincipal, "Guía cierra todo")
    }

    @Test fun apagarElBluetoothConUnControlConectadoPregunta() = probar {
        boton(Boton.A); assertTrue(p.bt.encendido); assertTrue(dice("Tu control Bluetooth se va a desconectar. ¿Apagarlo?"))
        boton(Boton.A); hasta("apagado") { !p.bt.encendido }
    }

    @Test fun unaRedNuevaPideSuContrasenaConElTecladoDePantalla() = probar {
        boton(Boton.RB); hasta("redes") { dice("Vecinos") }
        d.hayControl = true; repeat(3) { boton(Boton.Abajo) }; boton(Boton.A)
        assertTrue(dice("CONTRASEÑA DE «VECINOS»")); hasta("el teclado") { estado.teclado?.abierto == true }
        captura("App_Conexiones_Clave")
        val o = estado.teclado!!.objetivo!!; assertTrue(o.oculto); o.poner("secreta123", 10); cuadros(); assertTrue(dice("•".repeat(10))); assertFalse(dice("secreta123"))
        boton(Boton.Vista); hasta("conectada") { p.redes.first { it.ssid == "Vecinos" }.conectada }
        assertTrue(estado.menuPrincipal); assertTrue(p.pedidos.none { "secreta123" in it })
    }

    @Test fun conElTecladoFisico() = probar {
        tecla(Key.E); hasta("redes") { dice("Vecinos") }; tecla(Key.DirectionDown); tecla(Key.Enter); hasta("desconectada") { p.redes.none { it.conectada } }
        tecla(Key.Escape); assertTrue(estado.menuPrincipal); tecla(Key.Escape); assertFalse(estado.menuPrincipal)
    }

    @Test fun conElRatonODedo() = probar {
        clic("Sonido"); hasta("Sonido") { dice("SALIDA") }
        val barra = registro.todas().first { it.valor == "barra" }; raton(barra.x + barra.ancho * 0.8f, barra.y + barra.alto / 2); hasta("80") { p.audio.volumen == 80 }
        clic("Bluetooth"); hasta("Bluetooth") { dice("Bocina de la sala") }
        clic("Bocina de la sala"); hasta("conectada") { p.bt.emparejados.first { it.nombre == "Bocina de la sala" }.conectado }; assertTrue(estado.menuPrincipal)
        // un clic fuera del panel cierra el menú; dentro no
        raton(700f, 780f - 60f); assertTrue(estado.menuPrincipal); raton(1400f, 400f); assertFalse(estado.menuPrincipal)
    }

    @Test fun buscarYEmparejarConPin() = probar(p = ProveedorSimulado().apply { pregunta = PreguntaPareja(PreguntaPareja.Que.Confirmar, "482913") }) {
        repeat(5) { boton(Boton.Abajo) }; boton(Boton.A); hasta("nuevos") { dice("Galaxy Buds2 Pro") }
        boton(Boton.Abajo, Boton.A); hasta("el PIN") { dice("482913") }; captura("App_Conexiones_Pin")
        boton(Boton.A); hasta("emparejado") { p.bt.emparejados.any { it.nombre == "Galaxy Buds2 Pro" } }
    }

    @Test fun losslessDesdeElPanel() = probar {
        clic("Lossless"); hasta("Lossless") { dice("Abrir Lossless Scaling") }; captura("App_Conexiones_LosslessNo")
        boton(Boton.A); hasta("activado") { ls.interruptor.activo && dice("Desactivar") }; captura("App_Conexiones_LosslessSi")
        boton(Boton.A); hasta("desactivado") { !ls.interruptor.activo }; assertEquals(2, ls.enviados.size)
        boton(Boton.Abajo, Boton.A); hasta("dice que abrió") { dice("Abierto") }
    }

    @Test fun laGuiaSaleUnaVez() = probar(guia = true) {
        hasta("la guía") { cuadros(10); estado.guias.pasoActual?.titulo == "Conexiones rápidas" }; captura("App_Conexiones_Guia")
        boton(Boton.A); assertNull(estado.guias.actual); assertTrue(estado.menuPrincipal); assertTrue(Guias.Conexiones in estado.generales.guiasVistas)
    }

    @Test fun capturas() {
        for ((w, h, s) in listOf(Triple(1920, 1080, ""), Triple(1920, 1200, "_1610"))) probar(w, h) {
            for (x in SeccionConexiones.entries) { hasta(x.nombre) { !dice("Leyendo…") }; captura("App_Conexiones_${x.name}$s"); boton(Boton.RB) }
        }
        probar { boton(Boton.RB, Boton.RB); hasta("Pantallas") { dice("Duplicar") }; boton(Boton.Abajo, Boton.A); hasta("pregunta") { dice("¿Se ve bien?") }; captura("App_Conexiones_Cambio"); boton(Boton.B); hasta("deshecho") { p.proyeccion == Proyeccion.Extender } }
        probar(ls = LosslessSimulado(DisponibleLossless.NoInstalado)) { clic("Lossless"); hasta("no está") { dice("No instalado") }; captura("App_Conexiones_LosslessFalta") }
    }
}
