package com.aio.conexiones

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.aio.ui.AioIconos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Las secciones del panel, en el orden de LB y RB. */
enum class SeccionConexiones(val nombre: String, val icono: () -> ImageVector) {
    Bluetooth("Bluetooth", { AioIconos.Bluetooth }),
    Wifi("Wi-Fi", { AioIconos.Wifi }),
    Pantallas("Pantallas", { AioIconos.Monitor }),
    Sonido("Sonido", { AioIconos.Volumen }),
    Brillo("Brillo", { AioIconos.Brillo }),
    /** Su icono es el monograma «LS» ([MonogramaLs]); este no se ve. */
    Lossless("Lossless", { AioIconos.Capas }),
    Sistema("Sistema", { AioIconos.Rayo }),
}

/** Lo que se abre dentro de una sección, sin salir del panel. B regresa a la sección. */
sealed interface PaginaConexiones {
    /** La contraseña de una red nueva. */
    data class Clave(val red: RedWifi) : PaginaConexiones
    /** Las resoluciones y frecuencias de un monitor. */
    data class Modos(val monitor: String) : PaginaConexiones
}

/** Un cambio de pantalla a prueba: si nadie dice que se ve bien, se deshace solo (como hace Windows). */
class CambioPantalla(val que: String, val deshacer: suspend () -> Unit, val conservar: suspend () -> Unit) {
    var segundos by mutableStateOf(SegundosPrueba)
        internal set

    companion object { const val SegundosPrueba = 15 }
}

/** Cómo terminó algo que se pidió; se ve un momento en su renglón. */
data class ResultadoAccion(val texto: String, val error: Boolean)

/**
 * El panel «Conexiones rápidas»: lo leído de cada sección, dónde está el enfoque y lo que se está haciendo. Solo lee el equipo mientras
 * [vivir] corre (el panel abierto); lo que se pide sí termina aunque se cierre. No dibuja nada: así se prueba sin ventana.
 */
class EstadoConexiones(
    val proveedor: ProveedorConexiones,
    private val alcance: CoroutineScope,
    val ls: AccesoLossless = LosslessSimulado(),
    /** Cuánto dura un segundo (las pruebas lo encogen). */
    private val segundo: Long = 1000,
    private val reloj: () -> Long = System::currentTimeMillis,
) {
    var bluetooth by mutableStateOf<Lectura<EstadoBluetooth>>(Lectura.Leyendo); private set
    var wifi by mutableStateOf<Lectura<EstadoWifi>>(Lectura.Leyendo); private set
    var pantallas by mutableStateOf<Lectura<EstadoPantallas>>(Lectura.Leyendo); private set
    var sonido by mutableStateOf<Lectura<EstadoSonido>>(Lectura.Leyendo); private set
    var brillo by mutableStateOf<Lectura<List<BrilloPantalla>>>(Lectura.Leyendo); private set
    var sistema by mutableStateOf<Lectura<SistemaPc>>(Lectura.Leyendo); private set

    var lossless by mutableStateOf<Lectura<com.aio.reproduccion.DisponibleLossless>>(Lectura.Leyendo); private set
    /** Dónde se buscó Lossless Scaling, si no está. */
    var losslessBuscado by mutableStateOf(""); private set
    private var buscarLossless = true

    var seccion by mutableStateOf(SeccionConexiones.Bluetooth); private set
    var pagina by mutableStateOf<PaginaConexiones?>(null); private set
    /** La clave del renglón enfocado y su lugar (si ese renglón se va, el que quede ahí). */
    var foco by mutableStateOf(""); private set
    private var lugar = 0
    /** Lo enfocó el ratón: la lista no se mueve sola. */
    var conRaton = false; private set
    private val focos = mutableMapOf<SeccionConexiones, Pair<String, Int>>()

    /** Lo que se está haciendo en cada renglón («Conectando…») y cómo terminó. */
    val ocupadas = mutableStateMapOf<String, String>()
    val resultados = mutableStateMapOf<String, ResultadoAccion>()
    /** El renglón que espera su segundo «sí». */
    var confirmando by mutableStateOf<String?>(null); private set

    /** Buscando dispositivos Bluetooth nuevos, y los que van saliendo. */
    var buscando by mutableStateOf(false); private set
    val vistos = mutableStateListOf<DispositivoBluetooth>()
    var pregunta by mutableStateOf<PreguntaPareja?>(null); private set
    var pin by mutableStateOf("")

    var clave by mutableStateOf(""); var verClave by mutableStateOf(false)

    var cambio by mutableStateOf<CambioPantalla?>(null); private set
    private var cuenta: Job? = null

    // ───────────── Leer

    private suspend fun <T> leer(como: suspend () -> T): Lectura<T> = try { Lectura.Lista(como()) } catch (e: CancellationException) { throw e } catch (e: FallaConexion) { Lectura.No(e.motivo) } catch (_: Exception) { Lectura.No(LecturasWindows.motivo("windows")) }

    /** Una lectura que no contestó a tiempo no borra lo que ya se veía. */
    private fun <T> nueva(antes: Lectura<T>, ahora: Lectura<T>): Lectura<T> = if (ahora is Lectura.No && antes is Lectura.Lista && ahora.motivo == LecturasWindows.motivo("tarda")) antes else ahora

    internal suspend fun actualizar(s: SeccionConexiones) {
        when (s) {
            SeccionConexiones.Bluetooth -> bluetooth = nueva(bluetooth, leer { proveedor.bluetooth() })
            SeccionConexiones.Wifi -> wifi = nueva(wifi, leer { proveedor.wifi() })
            SeccionConexiones.Pantallas -> pantallas = nueva(pantallas, leer { proveedor.pantallas() })
            SeccionConexiones.Sonido -> sonido = nueva(sonido, leer { proveedor.sonido() })
            SeccionConexiones.Brillo -> brillo = nueva(brillo, leer { proveedor.brillo() })
            SeccionConexiones.Lossless -> {
                val l = leer { ls.mirar(buscarLossless) }
                buscarLossless = false
                // si lo cerraron, su efecto también se fue
                l.valor?.let(ls.interruptor::revisar)
                if (l.valor == com.aio.reproduccion.DisponibleLossless.NoInstalado && losslessBuscado.isEmpty()) losslessBuscado = leer { ls.dondeSeBusco() }.valor.orEmpty()
                lossless = l
            }
            SeccionConexiones.Sistema -> sistema = nueva(sistema, leer { proveedor.sistema() })
        }
        if (s == SeccionConexiones.Bluetooth && buscando) {
            val b = leer { proveedor.vistosBluetooth() }.valor
            if (b != null) {
                val ya = bluetooth.valor?.emparejados?.map { it.clave }?.toSet().orEmpty()
                val n = b.vistos.filter { it.clave !in ya }
                if (vistos.toList() != n) { vistos.clear(); vistos.addAll(n) }
                if (!b.sigue && ocupadas.keys.none { it.startsWith("nuevo:") }) buscando = false
            }
        }
        val ahora = reloj()
        niveles.entries.filter { it.value.second < ahora && it.key !in porMandar }.forEach { niveles.remove(it.key) }
    }

    private var descanso: Job? = null

    /** Mantiene al día lo que se ve, de una lectura en una: la sección abierta cada poco, las demás de vez en cuando. [atento]: false, no se lee nada. */
    suspend fun vivir(atento: () -> Boolean = { true }) {
        descanso?.cancel()
        buscarLossless = true; losslessBuscado = ""
        val cada = mutableMapOf<SeccionConexiones, Long>()
        var redes = 0L
        try {
            while (true) {
                if (atento()) {
                    val ahora = reloj()
                    val toca = (listOf(seccion) + Orden).distinct().firstOrNull { s ->
                        val v = cada[s]
                        v == null || ahora - v >= (if (s != seccion) 12 else if (s == SeccionConexiones.Brillo) 10 else if (s == SeccionConexiones.Bluetooth && buscando) 1 else 3) * segundo
                    }
                    if (toca != null) { actualizar(toca); cada[toca] = reloj(); continue }
                    if (seccion == SeccionConexiones.Wifi && wifi.valor?.encendido == true && ahora - redes >= 15 * segundo) { redes = ahora; leer { proveedor.buscarRedes() } }
                }
                delay(segundo / 5)
            }
        } finally { irse() }
    }

    /** El panel se cerró: se deja de buscar, un cambio de pantalla sin confirmar se deshace y, al minuto, se suelta el ayudante. */
    private fun irse() {
        confirmando = null; cerrarPagina()
        if (cambio != null) deshacerCambio()
        val buscaba = buscando
        buscando = false; vistos.clear()
        if (buscaba) alcance.launch { leer { proveedor.pararBluetooth() } }
        descanso = alcance.launch {
            delay(60 * segundo)
            while (ocupadas.isNotEmpty() || cambio != null) delay(segundo)
            proveedor.cerrar()
        }
    }

    // ───────────── Hacer

    /** Hace algo que tarda: [mientras] se ve en el renglón [en], y luego [bien] o el motivo por el que no se pudo. */
    fun hacer(en: String, mientras: String, bien: String = "", accion: suspend () -> Unit): Job? {
        if (en in ocupadas) return null
        ocupadas[en] = mientras; resultados.remove(en)
        val s = seccion
        return alcance.launch {
            val r = when (val l = leer(accion)) { is Lectura.No -> ResultadoAccion(l.motivo, true); else -> ResultadoAccion(bien, false) }
            // que lo nuevo ya se vea cuando deja de decir «Conectando…»
            actualizar(s)
            ocupadas.remove(en)
            if (r.texto.isEmpty()) return@launch
            resultados[en] = r
            delay((if (r.error) 9 else 4) * segundo)
            if (resultados[en] === r) resultados.remove(en)
        }
    }

    /** Volumen y brillo: lo que se ve manda desde que se mueve, y al equipo solo se le manda lo último. */
    private val niveles = mutableStateMapOf<String, Pair<Int, Long>>()
    private val porMandar = mutableMapOf<String, Int>()
    private val mandando = mutableSetOf<String>()

    fun nivel(que: String, leido: Int): Int = niveles[que]?.first ?: leido

    fun ponerNivel(que: String, n: Int, mandar: suspend (Int) -> Unit) {
        val v = n.coerceIn(0, 100)
        niveles[que] = v to reloj() + 2 * segundo
        porMandar[que] = v
        if (!mandando.add(que)) return
        alcance.launch {
            try {
                while (true) {
                    val x = porMandar.remove(que) ?: break
                    val r = leer { mandar(x) }
                    if (r is Lectura.No) { porMandar.remove(que); niveles.remove(que); resultados[que] = ResultadoAccion(r.motivo, true); break } else resultados.remove(que)
                }
            } finally { mandando.remove(que) }
        }
    }

    /** Cambia algo de las pantallas y pregunta si se ve bien. */
    fun probarPantalla(en: String, que: String, aplicar: suspend () -> Unit, deshacer: suspend () -> Unit, conservar: suspend () -> Unit = {}) {
        if (cambio != null) return
        hacer(en, "Cambiando…") {
            aplicar()
            val c = CambioPantalla(que, deshacer, conservar)
            cambio = c
            cuenta = alcance.launch {
                while (c.segundos > 0) { delay(segundo); c.segundos-- }
                cuenta = null; deshacerCambio()
            }
        }
    }

    fun conservarCambio() {
        val c = cambio ?: return
        cuenta?.cancel(); cuenta = null; cambio = null
        alcance.launch { leer { c.conservar() }.let { if (it is Lectura.No) avisar(it.motivo) }; actualizar(SeccionConexiones.Pantallas) }
    }

    fun deshacerCambio() {
        val c = cambio ?: return
        cuenta?.cancel(); cuenta = null; cambio = null
        alcance.launch { leer { c.deshacer() }.let { if (it is Lectura.No) avisar(it.motivo) }; actualizar(SeccionConexiones.Pantallas) }
    }

    private fun avisar(motivo: String) { resultados[foco] = ResultadoAccion(motivo, true) }

    // ───────────── Bluetooth

    fun alternarBusqueda() {
        if (buscando) { buscando = false; vistos.clear(); alcance.launch { leer { proveedor.pararBluetooth() } }; return }
        vistos.clear()
        hacer("buscar", "Preparando…") { proveedor.buscarBluetooth(); buscando = true }
    }

    fun emparejar(d: DispositivoBluetooth) {
        if (ocupadas.keys.any { it.startsWith("nuevo:") }) return
        hacer("nuevo:${d.clave}", "Emparejando…") {
            // al emparejar se deja de buscar: Windows no hace bien las dos cosas a la vez
            proveedor.emparejar(d) { p -> if (p != pregunta) { pregunta = p; pin = "" } }
            vistos.remove(d)
            resultados["bt:${d.clave}"] = ResultadoAccion("Emparejado", false)
        }?.invokeOnCompletion { pregunta = null }
    }

    fun responder(si: Boolean) {
        val p = pregunta ?: return
        val con = pin.trim()
        if (si && p.que == PreguntaPareja.Que.Pedir && con.isEmpty()) return
        pregunta = null; pin = ""
        alcance.launch { leer { proveedor.responderPareja(si, if (p.que == PreguntaPareja.Que.Pedir) con else "") } }
    }

    // ───────────── Lossless Scaling

    /** Lo mismo que el botón «LS» del reproductor de Cine ([com.aio.reproduccion.LosslessCine.alternar]). */
    fun alternarLossless() {
        val i = ls.interruptor
        if (i.abriendo) return
        hacer("ls", if (i.activo) "Desactivando…" else if (lossless.valor == com.aio.reproduccion.DisponibleLossless.Abierto) "Activando…" else "Abriendo Lossless Scaling…") {
            i.alternar(ls.atajo())?.let { throw FallaConexion(it) }
        }
    }

    fun abrirLossless() {
        buscarLossless = true
        hacer("lsAbrir", "Abriendo…", "Abierto") { ls.abrir()?.let { throw FallaConexion(it) } }
    }

    // ───────────── Wi-Fi

    fun conectarRed(r: RedWifi) {
        val perfil = r.perfil
        when {
            r.conectada -> hacer("red:${r.hex}", "Desconectando…", "Desconectada") { proveedor.desconectarWifi() }
            perfil != null -> hacer("red:${r.hex}", "Conectando…", "Conectada") { proveedor.conectarGuardada(perfil) }
            !r.seguridad.nueva -> resultados["red:${r.hex}"] = ResultadoAccion(LecturasWindows.motivo("seguridad"), true)
            r.seguridad.pideClave -> { clave = ""; verClave = false; abrir(PaginaConexiones.Clave(r)); enfocar("clave") }
            else -> hacer("red:${r.hex}", "Conectando…", "Conectada") { proveedor.conectarNueva(r, "") }
        }
    }

    /** Con lo escrito en la página de la contraseña. */
    fun mandarClave() {
        val r = (pagina as? PaginaConexiones.Clave)?.red ?: return
        val c = clave
        LecturasWindows.problemaDeClave(c)?.let { resultados["clave"] = ResultadoAccion(it, true); return }
        val en = "red:${r.hex}"
        cerrarPagina(); enfocar(en)
        hacer(en, "Conectando…", "Conectada") { proveedor.conectarNueva(r, c) }
    }

    // ───────────── Enfoque

    fun abrir(p: PaginaConexiones) { focos[seccion] = foco to lugar; confirmando = null; pagina = p; foco = ""; lugar = 0 }

    fun cerrarPagina() {
        if (pagina == null) return
        pagina = null; clave = ""; verClave = false; resultados.remove("clave")
        focos[seccion].let { foco = it?.first.orEmpty(); lugar = it?.second ?: 0 }
    }

    fun irA(s: SeccionConexiones) {
        if (s == seccion && pagina == null) return
        cerrarPagina()
        focos[seccion] = foco to lugar
        confirmando = null; conRaton = false
        if (buscando && s != SeccionConexiones.Bluetooth) alternarBusqueda()
        seccion = s
        focos[s].let { foco = it?.first.orEmpty(); lugar = it?.second ?: 0 }
    }

    fun moverSeccion(d: Int) { val l = SeccionConexiones.entries; irA(l[(seccion.ordinal + d + l.size) % l.size]) }

    fun enfocar(clave: String, raton: Boolean = false) { if (foco != clave) confirmando = null; foco = clave; conRaton = raton }

    /** El renglón enfocado de [filas]: el de [foco] o, si ya no está, el que quedó en su lugar. */
    fun enfocada(filas: List<FilaConexion>): FilaConexion? {
        val l = filas.filter { it.enfocable }
        val i = l.indexOfFirst { it.clave == foco }
        if (i >= 0) { lugar = i; return l[i] }
        return l.getOrNull(lugar.coerceIn(0, (l.size - 1).coerceAtLeast(0)))
    }

    /** true: se movió. */
    fun mover(filas: List<FilaConexion>, d: Int): Boolean {
        val l = filas.filter { it.enfocable }
        val i = l.indexOf(enfocada(filas))
        val n = l.getOrNull(i + d) ?: return false
        enfocar(n.clave); lugar = i + d
        return true
    }

    /** Lo que no se puede regresar se pide dos veces. */
    fun conConfirmacion(clave: String, accion: () -> Unit) { if (confirmando == clave) { confirmando = null; accion() } else confirmando = clave }

    /** B: cierra lo que esté abierto dentro del panel. false: no hay nada, se cierra el panel. */
    fun atras(): Boolean {
        when {
            cambio != null -> deshacerCambio()
            pregunta != null -> responder(false)
            confirmando != null -> confirmando = null
            pagina != null -> cerrarPagina()
            else -> return false
        }
        return true
    }

    private companion object {
        /** Primero lo que contesta más rápido. */
        val Orden = listOf(SeccionConexiones.Sonido, SeccionConexiones.Wifi, SeccionConexiones.Brillo, SeccionConexiones.Lossless, SeccionConexiones.Sistema, SeccionConexiones.Pantallas, SeccionConexiones.Bluetooth)
    }
}
