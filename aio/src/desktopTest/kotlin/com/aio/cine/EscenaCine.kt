package com.aio.cine

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.aio.cine.calendario.CalendarioCine
import com.aio.cine.calendario.FuentesCalendario
import com.aio.cine.calendario.SeguidosCine
import com.aio.datos.MotorCineMuestra
import com.aio.entrada.Aparato
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.EventoEntrada
import com.aio.entrada.LocalDespachador
import com.aio.entrada.TipoEvento
import com.aio.prueba.enHiloUi
import com.aio.ui.ConEstiloBase
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.time.Instant

/** La sección Cine sin ventana, con el motor de muestra y los botones del control. */
internal class EscenaCine(
    val motor: MotorCineMuestra = MotorCineMuestra(),
    val estado: EstadoCine = EstadoCine(),
    val calendario: CalendarioCine = CalendarioCine(motor.fuentesCalendario, SeguidosCine(null), null),
    ancho: Int = 1440, alto: Int = 810,
    /** false: el póster enfocado no se abre a los 3 s (de reloj de verdad: en una máquina lenta caería a media medida). */
    vistaPrevia: Boolean = true,
    volumenTrailer: () -> Int = { 0 },
    grande: TrailerGrande? = null,
) : AutoCloseable {
    val d = Despachador()
    /** Con [volumenTrailer] en 0 (tu música), pedir el sonido lo pone en 50. */
    val sonido = SonidoTrailerCine(volumenTrailer, { 50 })
    var salidas = 0
    var ajustes = 0
    /** El tiempo de la escena (ns): nunca regresa. */
    var t = 0L
    val escena = ImageComposeScene(ancho, alto, Density(1f)) {
        CompositionLocalProvider(LocalDespachador provides d, LocalVistaPreviaCine provides vistaPrevia, LocalSonidoTrailer provides sonido, LocalTrailerGrande provides grande) {
            ConEstiloBase { SeccionCine(motor, estado, calendario, alSalir = { salidas++ }, abrirAjustes = { ajustes++ }, hora = "7:24 p. m."); grande?.let { CapaTrailerGrande(it) } }
        }
    }

    init { cuadros(4) }

    /** [n] cuadros de 16 ms, sin esperar de verdad (los retrasos de verdad no avanzan). */
    fun cuadros(n: Int) = repeat(n) { t += 16_666_667L; escena.render(t) }

    /** Deja pasar [ms] de verdad (imágenes, retrasos y animaciones). */
    fun esperar(ms: Long) {
        val inicio = System.nanoTime(); val t0 = t
        // los cuadros llevan el tiempo de verdad (dibujar sin tarjeta de video tarda más de 16 ms)
        while (System.nanoTime() - inicio < ms * 1_000_000L) { t = maxOf(t + 1_000_000L, t0 + System.nanoTime() - inicio); escena.render(t); Thread.sleep(6) }
    }

    fun boton(vararg botones: Boton) = botones.forEach { b ->
        d.enviar(EventoEntrada(b, TipoEvento.Pulsar, Aparato.Control))
        d.enviar(EventoEntrada(b, TipoEvento.Soltar, Aparato.Control))
        cuadros(2)
    }

    /** El enfoque de lo que se ve ahora: la pestaña o la pantalla de encima. */
    val foco: EnfoqueFilas get() = estado.enfoque(estado.arriba ?: estado.pestana)
    /** «fila:elemento» enfocado. */
    val donde: String get() = "${foco.fila}:${foco.fila?.let(foco::indice)}"

    fun guardar(archivo: File) { archivo.parentFile?.mkdirs(); archivo.writeBytes(escena.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes) }

    override fun close() { escena.close(); System.gc() }
}

internal fun conCine(
    motor: MotorCineMuestra = MotorCineMuestra(), calendario: CalendarioCine = CalendarioCine(motor.fuentesCalendario, SeguidosCine(null), null),
    preparar: (EstadoCine) -> Unit = {}, vistaPrevia: Boolean = true, volumenTrailer: () -> Int = { 0 }, grande: TrailerGrande? = null, cuerpo: EscenaCine.() -> Unit,
) = enHiloUi { EscenaCine(motor, EstadoCine().also(preparar), calendario, vistaPrevia = vistaPrevia, volumenTrailer = volumenTrailer, grande = grande).use { it.cuerpo() } }

/** Un calendario con [fuentes] y la hora fija de [ahora], ya actualizado. */
internal fun calendarioDe(fuentes: FuentesCalendario, ahora: String, seguidos: SeguidosCine = SeguidosCine(null), archivo: File? = null): CalendarioCine =
    CalendarioCine(fuentes, seguidos, archivo, pausaTvMazeMs = 0) { Instant.parse(ahora) }.also { c -> kotlinx.coroutines.runBlocking { c.actualizar() } }
