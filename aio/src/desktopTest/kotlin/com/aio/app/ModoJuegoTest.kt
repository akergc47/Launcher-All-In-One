@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class)

package com.aio.app

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.cine.EstadoCine
import com.aio.datos.MotorMusicaMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.TipoEvento
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.motor.Game
import com.aio.juegos.motor.GameSource
import com.aio.juegos.motor.PlaySession
import com.aio.juegos.motor.PlaytimeMonitor
import com.aio.juegos.motor.RunningProcess
import com.aio.prueba.enHiloUi
import com.aio.reproduccion.ControlMusica
import com.aio.sistema.AvisoDeRegreso
import com.aio.sistema.Jugando
import com.aio.ui.Reposo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Image
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Juego en curso: AIO se detiene y se esconde al abrirse un juego, y vuelve como estaba al cerrarse. Con procesos y ventana falsos. */
class ModoJuegoTest {
    private class Acciones : AccionesModoJuego {
        val hechas = ArrayList<String>()
        var alAbrir: () -> Unit = {}
        var escondida = false
        override fun detener() { hechas += "detener"; Jugando.pausar(true) }
        override fun seguir() { hechas += "seguir"; Jugando.pausar(false) }
        override fun esconder(alAbrir: () -> Unit) { hechas += "esconder"; this.alAbrir = alAbrir; escondida = true }
        override fun mostrar() { hechas += "mostrar"; escondida = false }
        override fun prioridad(baja: Boolean) { hechas += if (baja) "baja" else "normal" }
        override fun soltarMemoria(aFondo: Boolean) { hechas += "memoria:$aFondo" }
        override suspend fun vaciarPantalla() = Unit
    }

    private class Musica(override var sonando: Boolean = true) : ControlMusica {
        override fun pausarGuardando() { sonando = false }
        override fun reanudar() { sonando = true }
    }

    private class P(val m: ModoJuego, val a: Acciones, val musica: Musica) {
        var activado = true; var pausarMusica = true; var volver = true; var prioridad = false; var alFrente = false
        fun hechas(): List<String> = a.hechas.toList().also { a.hechas.clear() }
    }

    private fun probar(cuerpo: suspend P.() -> Unit) = runBlocking {
        val alcance = CoroutineScope(coroutineContext + Job())
        val a = Acciones(); val musica = Musica()
        lateinit var p: P
        val m = ModoJuego(alcance, a, AjustesModoJuego({ p.activado }, { p.pausarMusica }, { p.volver }, { p.prioridad }), { musica }, { p.alFrente }, cadaMs = 5)
        p = P(m, a, musica)
        try { p.cuerpo() } finally { m.soltar(); alcance.cancel() }
    }

    @AfterTest fun limpio() { assertFalse(Jugando.si); assertFalse(Jugando.pausa.value) }

    @Test fun entraYSaleConElJuego() = probar {
        m.alAbrir(JuegoAbierto("hades", desdeAio = true))
        assertTrue(m.enPausa && m.hayJuego && Jugando.si && Jugando.pausa.value); assertFalse(musica.sonando)
        delay(20)
        assertEquals(listOf("detener", "baja", "esconder", "memoria:true"), hechas(), "primero se detiene y se vacía la pantalla; luego se esconde y suelta la memoria")
        m.alCerrar("hades")
        assertFalse(m.enPausa || m.hayJuego || Jugando.si || Jugando.pausa.value || a.escondida)
        assertEquals(listOf("seguir", "mostrar", "normal"), hechas()); assertTrue(musica.sonando, "la música que se pausó sola, sigue sola")
    }

    @Test fun conDosJuegosVuelveAlCerrarseElUltimo() = probar {
        m.alAbrir(JuegoAbierto("a", true)); m.alAbrir(JuegoAbierto("b", false)); delay(20); hechas()
        m.alCerrar("a"); assertTrue(m.enPausa); m.alCerrar("nunca-se-abrio"); assertTrue(m.enPausa)
        m.alCerrar("b"); assertFalse(m.enPausa)
    }

    @Test fun volverAManoYAbrirDesdeLaBandeja() = probar {
        volver = false
        m.alAbrir(JuegoAbierto("a", true)); delay(20); m.alCerrar("a")
        assertTrue(m.enPausa && a.escondida, "se queda en la bandeja"); assertFalse(musica.sonando)
        a.alAbrir()
        assertFalse(m.enPausa || a.escondida); assertTrue(musica.sonando); assertEquals("normal", hechas().last())
        // abrirla con el juego en marcha: AIO sirve, la prioridad y la música esperan al juego; y «Jugar» la vuelve a apartar
        m.alAbrir(JuegoAbierto("a", true)); delay(20); hechas(); a.alAbrir()
        assertFalse(m.enPausa); assertTrue(m.hayJuego); assertFalse(Jugando.pausa.value); assertFalse(musica.sonando); assertFalse("normal" in hechas())
        m.volverAlJuego("a"); delay(20); assertTrue(m.enPausa && a.escondida)
        a.alAbrir(); hechas(); m.alCerrar("a"); assertEquals(listOf("normal"), hechas()); assertTrue(musica.sonando)
    }

    @Test fun respetaLosAjustes() = probar {
        pausarMusica = false
        m.alAbrir(JuegoAbierto("a", true)); delay(20); assertTrue(musica.sonando); m.alCerrar("a"); hechas()
        activado = false
        m.alAbrir(JuegoAbierto("a", true)); delay(20)
        assertFalse(m.enPausa); assertTrue(Jugando.si, "aun así mira menos seguido"); assertEquals(listOf("memoria:false"), hechas())
        m.alCerrar("a"); hechas(); prioridad = true
        m.alAbrir(JuegoAbierto("a", true)); assertEquals(listOf("baja", "memoria:false"), hechas()); m.alCerrar("a"); assertEquals(listOf("normal"), hechas())
        // la música que ya estaba en pausa no empieza sola
        activado = true; pausarMusica = true; musica.sonando = false
        m.alAbrir(JuegoAbierto("a", true)); delay(20); m.alCerrar("a"); assertFalse(musica.sonando)
    }

    @Test fun desdeOtraTiendaEsperaAQuedarDetras() = probar {
        alFrente = true
        m.alAbrir(JuegoAbierto("a", false)); delay(40); assertFalse(m.enPausa, "la estás usando")
        alFrente = false; delay(40); assertTrue(m.enPausa); m.alCerrar("a"); assertFalse(m.enPausa)
        // se cerró antes de que quedara detrás
        alFrente = true; m.alAbrir(JuegoAbierto("a", false)); delay(20); m.alCerrar("a"); alFrente = false; delay(40); assertFalse(m.enPausa)
        // ni un programa tuyo ni lo que ya corría al abrir AIO; abierto desde AIO, sí
        m.alAbrir(JuegoAbierto("fondo", false, yaEstaba = true)); m.alAbrir(JuegoAbierto("app", false, esJuego = false)); delay(30); assertFalse(m.enPausa || m.hayJuego)
        m.alAbrir(JuegoAbierto("app", true, esJuego = false)); assertTrue(m.enPausa); m.alCerrar("app")
    }

    @Test fun loQueSeRepiteDuermeMientrasTanto() = runBlocking<Unit> {
        var vueltas = 0
        val t = launch { while (true) { Jugando.esperar(); vueltas++; delay(5) } }
        delay(60); assertTrue(vueltas > 2)
        Jugando.pausar(true); delay(20); val antes = vueltas; delay(80); assertEquals(antes, vueltas)
        Jugando.pausar(false); delay(60); assertTrue(vueltas > antes); t.cancel()
    }

    // ───────────── el proceso del juego

    private class Procesos(vararg juegos: Game) {
        val vivos = LinkedHashSet<RunningProcess>(); val hijos = HashMap<Long, List<RunningProcess>>(); val pasos = ArrayList<String>()
        val monitor = PlaytimeMonitor({ juegos.toList() }, { pasos += "+${it.id}" }, { g, _: PlaySession -> pasos += "-${g.id}" }, childrenOf = { hijos[it].orEmpty() })
        fun en(segundo: Int): List<String> { monitor.tick(segundo * 1000L, vivos.toList()); return pasos.toList().also { pasos.clear() } }
    }
    private fun juego(id: String, dir: String?, exe: String? = null) = Game(id = id, source = GameSource.MANUAL, sourceId = id, title = id, installed = true, installDir = dir, exePath = exe)

    @Test fun unLauncherQueAbreElJuegoEnOtraCarpeta() {
        val x = Procesos(juego("x", null, "C:\\Tienda\\Lanzar.exe"))
        val launcher = RunningProcess(10, "C:\\Tienda\\Lanzar.exe"); val real = RunningProcess(20, "D:\\Otros\\Juego\\Game.exe"); val navegador = RunningProcess(30, "C:\\Program Files\\Google\\chrome.exe")
        x.vivos += launcher; assertEquals(emptyList(), x.en(0).filter { it.startsWith("-") })
        x.vivos += real; x.vivos += navegador; x.hijos[10] = listOf(real, navegador); x.en(4)
        x.vivos -= launcher
        for (s in 8..600 step 40) assertEquals(emptyList(), x.en(s), "sigue: el juego de verdad corre (segundo $s)")
        assertEquals(setOf(20L), x.monitor.pidsOf("x"))
        // al cerrarse el juego termina, aunque el navegador que abrió siga
        x.en(600); x.vivos -= real; assertEquals(emptyList(), x.en(604)); assertEquals(listOf("-x"), x.en(620))
    }

    @Test fun entreElLauncherYElJuegoSeEsperaUnPoco() {
        val x = Procesos(juego("x", "C:\\Juegos\\X"))
        val a = RunningProcess(1, "C:\\Juegos\\X\\Launcher.exe"); val b = RunningProcess(2, "C:\\Juegos\\X\\bin\\X.exe")
        x.vivos += a; assertEquals(listOf("+x"), x.en(0)); assertEquals(setOf("x"), x.monitor.runningBefore, "ya corría la primera vez que se miró")
        x.en(4); x.vivos -= a; assertEquals(emptyList(), x.en(8)); assertEquals(emptyList(), x.en(14)); x.vivos += b; assertEquals(emptyList(), x.en(15))
        for (s in 20..400 step 5) x.en(s)
        x.vivos -= b; assertEquals(emptyList(), x.en(404)); assertEquals(listOf("-x"), x.en(408), "ya avanzada la partida no hace falta esperar tanto")
    }

    /** Un proceso de verdad: el monitor se entera de su final sin preguntar cada rato. */
    @Test fun seEnteraDelFinalDeUnProcesoDeVerdad() {
        val sleep = Path.of("/bin/sleep"); if (!Files.isExecutable(sleep)) return
        val dir = Files.createTempDirectory("aio-juego-falso"); val exe = Files.copy(sleep, dir.resolve("juego")); exe.toFile().setExecutable(true)
        val empezo = CountDownLatch(1); val termino = CountDownLatch(1)
        val m = PlaytimeMonitor({ listOf(juego("x", dir.toString())) }, { empezo.countDown() }, { _, _ -> termino.countDown() }, pollMs = 300)
        val p = ProcessBuilder(exe.toString(), "60").start()
        try {
            Jugando.pausar(true)
            m.start(); assertTrue(empezo.await(10, TimeUnit.SECONDS)); assertEquals(setOf(p.pid()), m.pidsOf("x"))
            Thread.sleep(600); p.destroy()
            // en pausa mira cada 15 s; con la espera de 12 s por si es un launcher, sin el aviso serían hasta 27
            assertTrue(termino.await(16, TimeUnit.SECONDS))
        } finally { Jugando.pausar(false); p.destroyForcibly(); m.stop() }
    }

    // ───────────── una segunda AIO

    @Test fun laSegundaAioPideQueSeMuestreLaDeLaBandeja() {
        val f = Files.createTempDirectory("aio-regreso").resolve("en-bandeja.txt").toFile()
        assertFalse(AvisoDeRegreso.mostrarLaQueYaEsta(f), "no hay otra")
        val pedida = CountDownLatch(1); val s = AvisoDeRegreso(f)
        s.escuchar { pedida.countDown() }
        assertTrue(AvisoDeRegreso.mostrarLaQueYaEsta(f)); assertTrue(pedida.await(3, TimeUnit.SECONDS))
        val puerto = f.readText().substringBefore(' ')
        f.writeText("$puerto otra-clave"); assertFalse(AvisoDeRegreso.mostrarLaQueYaEsta(f), "no es la nuestra")
        s.dejar(); f.writeText("$puerto x")
        assertFalse(AvisoDeRegreso.mostrarLaQueYaEsta(f), "la dejó una que se cerró de golpe"); assertFalse(f.exists())
    }

    // ───────────── en la app entera

    private fun Image.colores(): Set<Int> {
        val b = org.jetbrains.skia.Bitmap.makeFromImage(this)
        return buildSet { for (y in 0 until height step 9) for (x in 0 until width step 9) add(b.getColor(x, y)) }
    }

    @Test fun laPantallaSeVaciaYVuelveDondeEstaba() = enHiloUi {
        val a = Acciones()
        val motores = MotoresJuegos.crear(false)
        val estado = EstadoAio(persistir = false).apply { motoresDePrueba = motores; accionesModoJuegoDePrueba = a }
        val juegos = EstadoJuegos(); val d = Despachador(); val musica = MotorMusicaMuestra()
        val e = ImageComposeScene(1440, 810, Density(1f)) { AppAio(cine = null, abrirEnlace = {}, estado = estado, juegos = juegos, estadoCine = EstadoCine(), musica = musica, despachador = d) }
        var t = 0L
        val cola = java.awt.Toolkit.getDefaultToolkit().systemEventQueue
        fun cuadros(n: Int = 8): Image { lateinit var i: Image; repeat(n) { while (cola.peekEvent() != null) (cola.nextEvent as? java.awt.ActiveEvent)?.dispatch(); t += 16_666_667L; i = e.render(t); Thread.sleep(2) }; return i }
        fun boton(b: Boton) { d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control)); d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control)); cuadros() }
        try {
            val limite = System.currentTimeMillis() + 10_000
            while (!motores.biblioteca.cargado && System.currentTimeMillis() < limite) cuadros(1)
            val id = motores.biblioteca.agregar("Hades", Path.of("/tmp/Hades.exe"), esJuego = true).id
            juegos.abrirFicha(id, listOf(id)); val antes = cuadros(40).colores(); assertTrue(antes.size > 20)
            motores.biblioteca.alAbrirJuego(JuegoAbierto(id, desdeAio = true)); val vacia = cuadros().colores()
            assertTrue(a.escondida); assertEquals(1, vacia.size, "no queda nada compuesto")
            motores.biblioteca.alCerrarJuego(id); val vuelta = cuadros(40).colores()
            assertFalse(a.escondida); assertEquals(id, juegos.ficha, "la página del juego sigue abierta"); assertTrue(vuelta.size > 20)
            boton(Boton.B); assertEquals(null, juegos.ficha, "y los botones responden")
        } finally { e.close() }
    }

    // ───────────── lo decorativo descansa

    @Test fun loDecorativoSeQuietaSiNadieTocaAio() = runBlocking<Unit> {
        Reposo.usar()
        val t = launch(Dispatchers.Default, CoroutineStart.UNDISPATCHED) { Reposo.vigilar(esperaMs = 80) }
        assertFalse(Reposo.si); delay(200); assertTrue(Reposo.si)
        Reposo.usar(); assertFalse(Reposo.si)
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); delay(200); assertTrue(Reposo.si, "y vuelve a descansar")
        t.cancel(); t.join(); assertFalse(Reposo.si)
    }
}
