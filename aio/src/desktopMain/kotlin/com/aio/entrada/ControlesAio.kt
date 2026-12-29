package com.aio.entrada

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sun.jna.Memory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/** Un aparato que dice qué botones tiene presionados: un control XInput o un aparato HID (DualSense, Joy-Con). */
interface FuenteControl {
    val id: String
    /** null: ya no está. */
    fun info(): InfoControl?
    fun lectura(): LecturaPad?
    /** Pone los motores ([fuerte] y [debil], de 0 a 255); false si el aparato no vibra o no lo aceptó. */
    fun vibrar(fuerte: Int, debil: Int): Boolean
}

/** Los controles XInput (hasta 4). */
private class FuenteXInput(private val indice: Int, private val familia: () -> FamiliaControl) : FuenteControl {
    override val id = "xinput:$indice"
    private val estado = Memory(24) // XINPUT_STATE (16) y lo que XInputGetStateEx agregue
    @Volatile private var ultima: LecturaPad? = null
    private var bateria: Pair<Int, Int>? = null
    private var bateriaMs = 0L

    /** Lee el control; false si no hay uno conectado en este lugar. */
    fun leer(ahoraMs: Long): Boolean {
        val l = XInputWin.leer(indice, estado)
        ultima = l
        // la batería se revisa cada minuto (y al conectar)
        if (l != null && (bateria == null || ahoraMs - bateriaMs > 60_000)) { bateria = XInputWin.bateria(indice); bateriaMs = ahoraMs }
        if (l == null) bateria = null
        return l != null
    }

    override fun info(): InfoControl? {
        if (ultima == null) return null
        val (tipo, nivel) = bateria ?: (255 to 0)
        val conCable = tipo == 1
        val marca = familia()
        return InfoControl(
            id, if (marca == FamiliaControl.PlayStation) "DualShock 4 (como Xbox)" else "Control Xbox o compatible", marca,
            if (conCable) "Por cable" else if (tipo in 2..3) "Inalámbrico" else "XInput",
            bateria = if (conCable || tipo !in 2..3) null else when (nivel) { 0 -> "vacía"; 1 -> "baja"; 2 -> "media"; else -> "llena" },
            vibra = true,
        )
    }

    override fun lectura() = ultima
    override fun vibrar(fuerte: Int, debil: Int) = XInputWin.vibrar(indice, fuerte, debil)
}

/** Un aparato HID abierto (DualSense o Joy-Con / Pro Controller) y su hilo de lectura. */
private class ControlHid(val info: InfoHid, private val aparato: AparatoHid, private val alIrse: (ControlHid) -> Unit) : FuenteControl {
    override val id = if (DualSense.esDualSense(info.vendor, info.producto)) "dualsense:${info.ruta.hashCode().toUInt()}" else "nintendo:${info.producto}"
    private val esSony = DualSense.esDualSense(info.vendor, info.producto)
    @Volatile private var ultima: LecturaPad? = null
    @Volatile private var ultimaMs = 0L
    @Volatile private var bateria: String? = null
    @Volatile private var activo = true
    private var secuencia = 0

    private val hilo = Thread({ leer() }, "control-hid-${info.producto.toString(16)}").apply { isDaemon = true }

    fun iniciar() = hilo.start()

    private fun leer() {
        val buffer = ByteArray(maxOf(info.largoEntrada, 78))
        // Bluetooth: el DualSense manda un reporte simple hasta que alguien lee su calibración; el Joy-Con, hasta que se le pide el estándar
        if (esSony && info.bluetooth) runCatching { aparato.caracteristica(0x05, 41) }
        if (!esSony) runCatching { aparato.escribir(ControlNintendo.pedirReporteCompleto()) }
        var ultimoPedido = System.currentTimeMillis()
        while (activo) {
            val n = runCatching { aparato.leer(buffer, 250) }.getOrDefault(-1)
            if (n < 0) break
            val ahora = System.currentTimeMillis()
            if (n == 0) {
                // un Joy-Con que no dice nada: se le vuelve a pedir el reporte estándar (cada 2 s)
                if (!esSony && ahora - ultimoPedido > 2000) { runCatching { aparato.escribir(ControlNintendo.pedirReporteCompleto(++secuencia)) }; ultimoPedido = ahora }
                if (ahora - ultimaMs > 1500) ultima = ultima?.let { LecturaPad() }
                continue
            }
            if (esSony) DualSense.parsear(buffer, n)?.let { ultima = it.pad; ultimaMs = ahora; it.bateria?.let { b -> bateria = b.texto } }
            else ControlNintendo.parsear(buffer, n)?.let { ultima = it.pad; ultimaMs = ahora; bateria = it.bateria }
        }
        activo = false
        runCatching { aparato.cerrar() }
        alIrse(this)
    }

    fun cerrar() { activo = false; runCatching { aparato.cerrar() } }

    val vivo get() = activo

    fun bateria() = bateria

    override fun info(): InfoControl? = if (!activo) null else InfoControl(
        id, if (esSony) "DualSense" else ControlNintendo.nombre(info.producto),
        familiaDe(info.vendor, info.nombre),
        if (info.bluetooth) "Bluetooth" else "USB", bateria, vibra = esSony && info.largoSalida > 0,
    )

    override fun lectura() = if (activo) ultima else null

    override fun vibrar(fuerte: Int, debil: Int): Boolean {
        if (!esSony || !activo || info.largoSalida <= 0) return false
        val r = DualSense.salidaVibracion(info.bluetooth, fuerte, debil, secuencia++ and 0x0F, info.largoSalida)
        return runCatching { aparato.escribir(r) }.getOrDefault(false)
    }
}

/** Busca los DualSense y Joy-Con (HID) cada 2 segundos, abre los nuevos y se queda con los que siguen ahí. */
class ServicioHid(private val bus: BusHid = HidWindows) {
    /** Hay un bus que se pueda leer (Windows, o uno de prueba). */
    val habilitado get() = if (bus === HidWindows) HidWindows.disponible else bus !== SinHid

    private val abiertos = ConcurrentHashMap<String, ControlHid>()
    @Volatile private var hilo: Thread? = null
    @Volatile private var corre = false

    fun iniciar() {
        if (hilo != null || bus === SinHid) return
        corre = true
        hilo = Thread({
            while (corre) {
                runCatching { buscar() }
                try { Thread.sleep(if (com.aio.sistema.Jugando.si) 10_000 else 2_000) } catch (_: InterruptedException) { break }
            }
        }, "buscar-hid").apply { isDaemon = true; start() }
    }

    /** Cuántos DualShock 4 hay conectados (AIO no los lee, pero dicen de qué marca es el Xbox que imitan). */
    @Volatile var dualShocks = 0
        private set

    private fun buscar() {
        val lista = bus.listar()
        // los juegos de interfaces de un mismo control cuentan por uno
        dualShocks = lista.count { esDualShock4(it.vendor, it.producto) }.coerceAtMost(1)
        for (info in lista) {
            if (esDualShock4(info.vendor, info.producto)) continue
            if (abiertos.containsKey(info.ruta)) continue
            val aparato = bus.abrir(info) ?: continue
            val c = ControlHid(info, aparato) { abiertos.remove(it.info.ruta) }
            abiertos[info.ruta] = c
            c.iniciar()
        }
    }

    fun fuentes(): List<FuenteControl> = abiertos.values.filter { it.vivo }

    fun detener() {
        corre = false
        hilo?.interrupt(); hilo = null
        abiertos.values.forEach { it.cerrar() }
        abiertos.clear()
    }
}

/**
 * Los controles de AIO: XInput (Xbox y Legion Go) y HID (DualSense y Joy-Con), leídos 60 veces por segundo y mandados al
 * [Despachador] como los botones de Xbox (ver [MezcladorControles]). Sabe cuáles hay conectados ([lista]), cuál es el activo
 * ([activo]: el que eligió el usuario o el último que se tocó) y hace vibrar. En un sistema que no es Windows no lee nada.
 */
class ControlesAio(
    private val despachador: Despachador,
    private val ajustes: AjustesControles,
    private val hid: ServicioHid = ServicioHid(),
    /** El puntero con la palanca derecha (null: sin puntero). */
    private val puntero: PunteroStick? = null,
) {
    @Volatile private var cuantosXInput = 0
    private val xinput = List(4) { FuenteXInput(it) { familiaDeXInput(cuantosXInput, hid.dualShocks) } }
    private val ultimo = UltimoControl()

    /** El control que se tocó al último (su id): decide los íconos en «Automático». */
    var ultimoUsado by mutableStateOf<String?>(null)
        private set
    private val mezclador = MezcladorControles { ajustes.zonaMuertaNav.entra }

    /** Los controles conectados ahora (se actualiza solo). */
    var lista by mutableStateOf<List<InfoControl>>(emptyList())
        private set

    /** Qué botones tiene presionados cada control ahora, por su id (para «Probar botones»). */
    var presionados by mutableStateOf<Map<String, Set<Boton>>>(emptyMap())
        private set

    private val ultimaActividad = ConcurrentHashMap<String, Long>()
    private var trabajo: Job? = null
    private val salida: ScheduledExecutorService by lazy { Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "vibracion").apply { isDaemon = true } } }
    @Volatile private var fuentesAhora: List<FuenteControl> = emptyList()

    /** El control activo: el que eligió el usuario si está conectado; si no, el que se tocó más recientemente. */
    val activo: InfoControl?
        get() = lista.find { it.id == ajustes.controlElegido }
            ?: lista.maxByOrNull { ultimaActividad[it.id] ?: 0L }
            ?: lista.firstOrNull()

    /** Hay algún control que se pueda leer en este sistema. */
    val disponible get() = XInputWin.disponible || hid.habilitado

    fun iniciar(alcance: CoroutineScope) {
        if (trabajo != null || !disponible) return
        hid.iniciar()
        trabajo = alcance.launch(Dispatchers.Default) { leer() }
    }

    fun detener() {
        trabajo?.cancel(); trabajo = null
        // los motores no se quedan prendidos
        fuentesAhora.forEach { runCatching { it.vibrar(0, 0) } }
        hid.detener()
        runCatching { salida.shutdownNow() }
    }

    private suspend fun leer() {
        var vueltasSinControl = 0
        var vueltas = 0
        var detras = false
        // XInputGetState tarda en los lugares sin control: esos se revisan cada 2 s, no en cada vuelta
        val conectados = BooleanArray(4)
        var ultimoBarrido = 0L
        var vistas = emptyList<InfoControl>()
        var ultimoPuntero = System.nanoTime()
        var ultimaPalanca = 0L
        while (kotlinx.coroutines.currentCoroutineContext().isActive) {
            // con AIO en la bandeja por un juego no se lee nada y los aparatos quedan sueltos, todos para el juego
            if (com.aio.sistema.Jugando.pausa.value) {
                hid.detener()
                try { com.aio.sistema.Jugando.esperar() } finally { ultimoBarrido = 0L }
                hid.iniciar()
                // que aparezcan antes de contar cuántos hay: si no, avisaría que se desconectaron
                delay(600)
            }
            val ahoraMs = System.currentTimeMillis()
            // los lugares sin control XInput se revisan cada 2 s (cada medio segundo si no hay ningún control)
            val revisarTodos = ahoraMs - ultimoBarrido >= (if (conectados.none { it } && hid.fuentes().isEmpty()) 500 else 2000)
            if (revisarTodos) ultimoBarrido = ahoraMs
            val fuentes = mutableListOf<FuenteControl>()
            for (i in 0 until 4) {
                if (!conectados[i] && !revisarTodos) continue
                conectados[i] = xinput[i].leer(ahoraMs)
                if (conectados[i]) fuentes += xinput[i]
            }
            cuantosXInput = fuentes.size
            fuentes += hid.fuentes()
            fuentesAhora = fuentes
            val lecturas = fuentes.mapNotNull { f -> f.lectura()?.also { l -> if (l.botones.isNotEmpty()) ultimaActividad[f.id] = ahoraMs } }
            val eventos = mezclador.paso(lecturas, ahoraMs)
            val tocado = ultimo.paso(fuentes.mapNotNull { f -> f.lectura()?.let { f.id to it } }.toMap())
            val conectado = fuentes.isNotEmpty()
            if (conectado) vueltasSinControl = 0 else vueltasSinControl++
            val hay = conectado || vueltasSinControl < 4
            val nueva = unirJoyCon(fuentes.mapNotNull { it.info() })
            val botones = fuentes.associate { it.id to (it.lectura()?.botones ?: emptySet()) }
            val ahoraNs = System.nanoTime()
            val dtMs = ((ahoraNs - ultimoPuntero) / 1_000_000L).coerceIn(1, 100)
            ultimoPuntero = ahoraNs
            // el puntero de la palanca derecha (lo que mueve y hace clic lo decide él)
            puntero?.paso(mezclador.derechaX, mezclador.derechaY, lecturas.flatMapTo(mutableSetOf()) { it.botones }, dtMs, ahoraMs)
            // para el salvapantallas la palanca derecha también es usar AIO (con dos veces por segundo basta)
            if (ahoraMs - ultimaPalanca >= 500 && maxOf(kotlin.math.abs(mezclador.derechaX), kotlin.math.abs(mezclador.derechaY)) > PalancaInclinada && despachador.paraAio()) {
                ultimaPalanca = ahoraMs
                withContext(Dispatchers.Main) { despachador.alMoverPalanca?.invoke() }
            }
            val cambioLista = nueva != vistas
            if (eventos.isNotEmpty() || hay != despachador.hayControl || hay == despachador.sinControl || cambioLista || botones != presionados || (tocado != null && tocado != ultimoUsado && despachador.paraAio())) {
                vistas = nueva
                withContext(Dispatchers.Main) {
                    despachador.hayControl = hay
                    despachador.sinControl = !hay
                    if (tocado != null && despachador.paraAio()) ultimoUsado = tocado
                    if (cambioLista) lista = nueva
                    if (botones != presionados) presionados = botones
                    // si un botón falla, los demás siguen: sin esto la lectura del control se acababa hasta volver a abrir AIO
                    eventos.forEach { e -> runCatching { despachador.enviar(e) }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; it.printStackTrace() } }
                }
            }
            // con un juego al frente los botones no son de AIO: basta mirar de vez en cuando, para no quitarle procesador
            if (vueltas++ % 8 == 0 || detras) detras = !despachador.paraAio()
            delay(if (!conectado) 500 else if (detras) 100 else 16)
        }
    }

    private companion object { /** Más que lo que se desvía sola una palanca gastada. */ const val PalancaInclinada = 0.4f }

    /** Los dos Joy-Con de un par se muestran como uno solo («Joy-Con (I) + (D)»). */
    private fun unirJoyCon(l: List<InfoControl>): List<InfoControl> {
        val i = l.find { it.nombre == "Joy-Con (I)" }
        val d = l.find { it.nombre == "Joy-Con (D)" }
        if (i == null || d == null) return l
        val bat = listOfNotNull(i.bateria, d.bateria).takeIf { it.isNotEmpty() }?.joinToString(" y ")
        val junto = InfoControl("nintendo:joycon", "Joy-Con (I) + (D)", FamiliaControl.Nintendo, i.conexion, bat, vibra = false)
        return l.filter { it !== i && it !== d } + junto
    }

    // ───────────── vibración

    private fun destinoVibracion(): List<FuenteControl> {
        val a = activo ?: return emptyList()
        return fuentesAhora.filter { f -> f.id == a.id || (a.id == "nintendo:joycon" && f.id.startsWith("nintendo:")) }
    }

    /** Un golpecito de vibración en el control activo; false si no hay, no vibra o está apagada. Solo si de verdad se manda. */
    fun pulso(fuerte: Int, debil: Int, milisegundos: Int): Boolean {
        val destino = destinoVibracion().filter { it.info()?.vibra == true }
        if (destino.isEmpty() || milisegundos <= 0) return false
        salida.execute {
            destino.forEach { runCatching { it.vibrar(fuerte, debil) } }
        }
        salida.schedule({ destino.forEach { runCatching { it.vibrar(0, 0) } } }, milisegundos.toLong(), TimeUnit.MILLISECONDS)
        return true
    }

    /** El golpecito de Configuración › Control › Control y botones al moverte por AIO. */
    fun pulsoDeNavegar() {
        val n = ajustes.vibracion
        if (n != NivelVibracion.Apagada) pulso(n.fuerte, n.debil, n.milisegundos)
    }

    /** «Probar vibración»: medio segundo, con una fuerza que se note aunque la de navegar esté apagada. */
    fun probarVibracion(): Boolean = pulso(150, 220, 500)

    /** Los botones que tiene presionados el control [id] (el par de Joy-Con junta los dos). */
    fun presionadosDe(id: String?): Set<Boton> = when {
        id == null -> emptySet()
        id == "nintendo:joycon" -> presionados.filterKeys { it.startsWith("nintendo:") }.values.flatten().toSet()
        else -> presionados[id].orEmpty()
    }

    /** La marca del último control que se tocó (null: no hay ninguno). */
    private fun familiaUsada(): FamiliaControl? = lista.find { it.id == ultimoUsado || (it.id == "nintendo:joycon" && ultimoUsado?.startsWith("nintendo:") == true) }?.familia ?: activo?.familia

    /** Los íconos que van ahora en las leyendas. */
    fun iconos(): IconosBotones = IconosBotones.elegir(ajustes.estiloBotones, despachador.aparato, despachador.sinControl, familiaUsada())

    /** Su marca (aunque se vean teclas). */
    fun familiaDeBotones(): FamiliaControl = ajustes.estiloBotones.familia ?: familiaUsada() ?: FamiliaControl.Xbox

    /** ¿El control activo vibra con AIO? */
    val activoVibra: Boolean get() = destinoVibracion().any { it.info()?.vibra == true }
}

/** Los controles de esta ventana (lo pone AppAio; null en las pruebas que no los usan). */
val LocalControlesAio = androidx.compose.runtime.staticCompositionLocalOf<ControlesAio?> { null }
