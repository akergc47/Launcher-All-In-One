package com.aio.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.aio.reproduccion.ControlMusica
import com.aio.sistema.AvisoDeRegreso
import com.aio.sistema.BandejaAio
import com.aio.sistema.Jugando
import com.aio.sistema.MemoriaProceso
import com.aio.sistema.PrioridadProceso
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Un juego que empezó. [desdeAio]: con Jugar en AIO. [esJuego]: false, un programa tuyo. [yaEstaba]: ya corría cuando se abrió AIO. */
internal data class JuegoAbierto(val id: String, val desdeAio: Boolean, val esJuego: Boolean = true, val yaEstaba: Boolean = false)

/** Lo que el modo le hace a la PC y a la app (las pruebas ponen uno falso). */
internal interface AccionesModoJuego {
    /** Detiene lo que AIO hace solo: controles, buscadores, sincronizaciones, descargas. */
    fun detener()
    fun seguir()
    /** A la bandeja; [alAbrir]: se pidió abrir AIO desde ahí. */
    fun esconder(alAbrir: () -> Unit)
    fun mostrar()
    fun prioridad(baja: Boolean)
    /** Suelta las imágenes. [aFondo]: AIO ya no se ve; también limpia la memoria de Java y se la regresa a Windows. */
    fun soltarMemoria(aFondo: Boolean)
    /** Se cierra AIO: que no quede nada puesto (el ícono de la bandeja). */
    fun cerrar() {}
    /** Deja que la pantalla se vacíe antes de esconderla: escondida ya no se dibuja, y se quedaría con todo en la memoria. */
    suspend fun vaciarPantalla()
}

/** Configuración › Juegos › Mientras juegas (se consultan en cada juego). */
internal class AjustesModoJuego(
    val activado: () -> Boolean, val pausarMusica: () -> Boolean, val volverSolo: () -> Boolean,
    /** «Prioridad baja de AIO»: solo cuenta con el modo apagado (con el modo, siempre es baja). */
    val prioridadBaja: () -> Boolean = { false },
)

/**
 * Juego en curso. Al abrirse un juego, AIO se detiene entero y se va a la bandeja; al cerrarse el último, vuelve como estaba.
 *
 * Un juego que abriste desde otra tienda también cuenta, pero AIO no se esconde mientras la estés usando: espera a quedar detrás. No cuentan
 * los programas tuyos que abras fuera de AIO ni lo que ya corría al abrir AIO (un fondo de pantalla de Steam, por ejemplo, corre siempre: AIO
 * no volvería nunca).
 *
 * Todo en el hilo de la interfaz.
 */
internal class ModoJuego(
    private val alcance: CoroutineScope, private val a: AccionesModoJuego, private val ajustes: AjustesModoJuego,
    private val musica: () -> ControlMusica? = { null }, private val alFrente: () -> Boolean = { false }, private val cadaMs: Long = 2_000L,
) {
    /** AIO está detenida y escondida. La pantalla no compone nada mientras tanto. */
    var enPausa by mutableStateOf(false)
        private set

    /** Cuántas veces se ha apartado desde que se abrió AIO. */
    var veces = 0
        private set

    private val abiertos = LinkedHashSet<String>()
    val hayJuego: Boolean get() = abiertos.isNotEmpty()
    private var musicaPausada = false
    private var escondiendo: Job? = null
    private var esperando: Job? = null

    fun alAbrir(j: JuegoAbierto) {
        if (!j.desdeAio && (!j.esJuego || j.yaEstaba)) return
        abiertos += j.id
        Jugando.si = true
        if (!ajustes.activado()) {
            if (ajustes.prioridadBaja()) a.prioridad(true)
            a.soltarMemoria(aFondo = false)
            return
        }
        if (j.desdeAio) entrar()
        else if (!enPausa && esperando?.isActive != true) esperando = alcance.launch {
            while (alFrente()) delay(cadaMs)
            entrar()
        }
    }

    fun alCerrar(id: String) {
        if (!abiertos.remove(id) || hayJuego) return
        esperando?.cancel()
        Jugando.si = false
        if (!enPausa) terminar() else if (ajustes.volverSolo()) abrir()
    }

    /** «Jugar» en un juego que ya está abierto: se le pasa el frente y AIO se vuelve a apartar. */
    fun volverAlJuego(id: String) { if (id in abiertos && ajustes.activado()) entrar() }

    private fun entrar() {
        if (enPausa) return
        esperando?.cancel()
        enPausa = true
        veces++
        if (ajustes.pausarMusica()) musica()?.let { m -> if (m.sonando) { m.pausarGuardando(); musicaPausada = true } }
        a.detener()
        a.prioridad(true)
        escondiendo = alcance.launch {
            a.vaciarPantalla()
            a.esconder(::abrir)
            a.soltarMemoria(aFondo = true)
        }
    }

    /** Terminó el juego, o se pidió desde la bandeja (con el juego todavía abierto, si acaso). */
    fun abrir() {
        if (!enPausa) return
        escondiendo?.cancel()
        a.seguir()
        enPausa = false
        a.mostrar()
        if (!hayJuego) terminar()
    }

    /** Ya no hay juego y AIO está a la vista. */
    private fun terminar() {
        a.prioridad(false)
        if (!musicaPausada) return
        musicaPausada = false
        musica()?.let { if (!it.sonando) it.reanudar() }
    }

    /** Se cierra AIO. */
    fun soltar() {
        escondiendo?.cancel(); esperando?.cancel()
        abiertos.clear()
        Jugando.si = false
        if (enPausa) { enPausa = false; a.seguir() }
        a.cerrar()
    }
}

internal object SinModoJuego : AccionesModoJuego {
    override fun detener() = Unit
    override fun seguir() = Unit
    override fun esconder(alAbrir: () -> Unit) = Unit
    override fun mostrar() = Unit
    override fun prioridad(baja: Boolean) = Unit
    override fun soltarMemoria(aFondo: Boolean) = Unit
    override suspend fun vaciarPantalla() = Unit
}

/** Las de verdad. [cerrarCapas]: el menú lateral, un tráiler, el teclado en pantalla… lo que no debe seguir ahí al volver. */
internal class AccionesModoJuegoReales(
    private val alcance: CoroutineScope, private val motores: MotoresJuegos, private val cine: com.aio.cine.MotorCine?,
    alSalir: () -> Unit, private val cerrarCapas: () -> Unit,
) : AccionesModoJuego {
    private val bandeja = BandejaAio(::ventanaAio, alSalir)
    private val aviso = AvisoDeRegreso.deEstaPc()
    private var limpiando: Job? = null

    override fun detener() {
        cerrarCapas()
        Jugando.pausar(true)
        motores.descargas.apartarse(true)
        cine?.apartarse(true)
    }

    override fun seguir() {
        limpiando?.cancel()
        MemoriaProceso.recoleccionPeriodica(true)
        Jugando.pausar(false)
        motores.descargas.apartarse(false)
        cine?.apartarse(false)
    }

    override fun esconder(alAbrir: () -> Unit) {
        bandeja.esconder(alAbrir)
        aviso.escuchar { java.awt.EventQueue.invokeLater(alAbrir) }
    }

    override fun mostrar() { aviso.dejar(); bandeja.mostrar() }
    override fun cerrar() { aviso.dejar(); bandeja.quitar() }
    override fun prioridad(baja: Boolean) { PrioridadProceso.poner(baja) }

    override fun soltarMemoria(aFondo: Boolean) {
        limpiando?.cancel()
        limpiando = alcance.launch(Dispatchers.Default) {
            com.aio.ui.PresupuestoImagenes.soltarTodo()
            cine?.soltarMemoria()
            // letras y trazos ya preparados de Skia
            if (aFondo) runCatching { org.jetbrains.skia.Graphics.purgeAllCaches() }
            System.gc()
            if (!aFondo) return@launch
            // lo que Java soltó tarda un momento en regresar al sistema; después ya no hay nada que recoger
            delay(3_000)
            MemoriaProceso.recoleccionPeriodica(false)
            MemoriaProceso.recortar()
        }
    }

    override suspend fun vaciarPantalla() { withTimeoutOrNull(600) { repeat(3) { withFrameNanos { } } } }
}
