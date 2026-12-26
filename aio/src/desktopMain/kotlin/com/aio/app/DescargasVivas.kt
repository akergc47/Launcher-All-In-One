package com.aio.app

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.unit.dp
import com.aio.cine.DescargaEnPelicula
import com.aio.cine.EstadoCine
import com.aio.cine.MotorCine
import com.aio.descargas.AccionesAviso
import com.aio.descargas.CapaDescargas
import com.aio.descargas.EstadoAvisoDescargas
import com.aio.descargas.EstorbosDescarga
import com.aio.descargas.LugarDescarga
import com.aio.descargas.MedidasDescarga
import com.aio.descargas.SitioDescarga
import com.aio.descargas.elegirSitio
import com.aio.descargas.vistaDe
import com.aio.entrada.Despachador
import com.aio.entrada.ReglaMantener
import com.aio.entrada.TiemposMantener
import com.aio.guias.Guias
import com.aio.juegos.EstadoJuegos
import com.aio.juegos.MotorDescubrir
import com.aio.juegos.PestanaJuegos
import com.aio.juegos.miniatura
import com.aio.musica.AnchoMiniReproductor
import com.aio.musica.EstadoMusica
import com.aio.shell.ExtraLeyendas
import com.aio.shell.Pista
import com.aio.shell.Seccion
import com.aio.ui.SonidosNavegacion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate

/*
 * La notificación de descarga conectada con la app: sigue la cola de MotorDescargas, la acomoda donde no tape nada, atiende su atajo y, en
 * una película, se la pasa a la interfaz del reproductor (la ventana del video tapa lo que dibuja Compose).
 */

/** Cada cuánto se pone al día, a lo más (la cola avisa unas dos veces por segundo por descarga). */
internal const val CadaCuantoDescargasMs = 200L

/** Sigue la cola, suena al terminar una y le da su momento antes de quitarla. No dibuja nada. */
@Composable
internal fun SeguirDescargas(estado: EstadoAio, motores: MotoresJuegos, despachador: Despachador) {
    val aviso = estado.descargas
    val p = motores.preferencias
    LaunchedEffect(aviso, motores) {
        snapshotFlow { motores.descargas.trabajos to p.avisoDescarga }.conflate().collect { (trabajos, activa) ->
            val listas = aviso.actualizar(trabajos, activa) { j -> vistaDe(j, motores.descargas.nombreJuego(j.title), motores.descubrir.portadaDe(j.gameId)) }
            if (listas > 0 && p.avisoDescargaSonido) SonidosNavegacion.descargaLista()
            delay(CadaCuantoDescargasMs)
        }
    }
    val lista = aviso.celebrando
    LaunchedEffect(lista) {
        if (lista == null) return@LaunchedEffect
        // detrás de un juego o de otra ventana no se vería: espera a que regreses
        while (!despachador.paraAio()) delay(500)
        delay(estado.celebracionMs)
        aviso.terminarCelebracion()
    }
}

/** La portada de un juego de Descubrir, si ya se conoce. */
private fun MotorDescubrir.portadaDe(clave: String?): String? = clave?.let { datos[it]?.miniatura }

/** Lo que la app necesita saber de la notificación para acomodar lo demás. */
internal class DescargasEnPantalla(
    /** Dónde va (null: aquí no se dibuja: no hay, está apagada o la dibuja el reproductor). */
    val sitio: SitioDescarga?,
    val oculta: Boolean, val leyendas: ExtraLeyendas,
) {
    /** Cuánto se corre a la izquierda el círculo de «mantener» para no caer encima. */
    val corrido: Float get() = if (sitio?.lugar == LugarDescarga.AbajoDerecha) (if (oculta) MedidasDescarga.Alto else MedidasDescarga.Ancho) + 12f else 0f
    /** Desde dónde sale la barra del volumen (arriba a la derecha). */
    val bajoVolumen: Float get() = if (sitio?.lugar == LugarDescarga.ArribaDerecha) MedidasDescarga.Arriba + MedidasDescarga.Alto + 8f else 26f
}

/** Dónde va la notificación ahora. [escala]: los píxeles de cada punto del diseño. [bloqueado]: el asistente o el video de inicio. */
@Composable
internal fun rememberDescargasEnPantalla(
    estado: EstadoAio, motores: MotoresJuegos, juegos: EstadoJuegos, estadoCine: EstadoCine, estadoMusica: EstadoMusica, cine: MotorCine?,
    teclado: com.aio.teclado.EstadoTeclado, anchoPx: Float, altoPx: Float, escala: Float, bloqueado: Boolean,
): DescargasEnPantalla {
    val ancho = anchoPx / escala
    val alto = altoPx / escala
    val aviso = estado.descargas
    val p = motores.preferencias
    val hay by remember(aviso) { derivedStateOf { aviso.hay && p.avisoDescarga } }
    val ventanita = ventanitaEnPuntos(hay && estadoCine.enImagenEnImagen, cine, ancho)
    if (!hay || bloqueado || estado.asistente || viendoPelicula(estado, estadoCine) || juegos.iniciandoConStart != null) return DescargasEnPantalla(null, aviso.oculta, ExtraLeyendas())
    val sitio = elegirSitio(
        p.avisoDescargaLugar,
        EstorbosDescarga(
            enMusica = estado.encima == Encima.Nada && estado.seccion == Seccion.Musica, menuLateral = estado.menuPrincipal,
            tecladoArriba = if (teclado.abierto) teclado.arriba(altoPx) else null,
            anchoMini = if (estadoMusica.miniAbierto) AnchoMiniReproductor.value else 0f, ventanita = ventanita,
        ),
        ancho, alto,
    )
    val reserva = if (sitio.lugar == LugarDescarga.AbajoIzquierda) MedidasDescarga.Borde + (if (aviso.oculta) MedidasDescarga.Alto else MedidasDescarga.Ancho) + 14f else 0f
    return DescargasEnPantalla(sitio, aviso.oculta, ExtraLeyendas(reserva.dp, p.avisoDescargaAtajo.pista?.let { Pista(it, aviso.queHaceElAtajo) }))
}

/** La película en imagen en imagen en los puntos de la ventana de AIO (se mira cada segundo: la puede mover el usuario). */
@Composable
private fun ventanitaEnPuntos(si: Boolean, cine: MotorCine?, ancho: Float): java.awt.geom.Rectangle2D? = produceState<java.awt.geom.Rectangle2D?>(null, si, cine, ancho) {
    value = null
    while (si) {
        val v = cine?.ventanita
        val w = ventanaAio()?.bounds
        value = if (v == null || w == null || w.width <= 0) null else (ancho / w.width).let { k -> java.awt.geom.Rectangle2D.Float((v.x - w.x) * k, (v.y - w.y) * k, v.width * k, v.height * k) }
        delay(1_000)
    }
}.value

/** El atajo (mantener Menú, o el que se eligió) y la notificación sobre una película. */
@Composable
internal fun ConectarDescargas(estado: EstadoAio, motores: MotoresJuegos, juegos: EstadoJuegos, despachador: Despachador, cine: MotorCine?, estadoCine: EstadoCine, bloqueado: () -> Boolean) {
    val aviso = estado.descargas
    val p = motores.preferencias
    val atajo = p.avisoDescargaAtajo
    DisposableEffect(despachador, aviso, atajo) {
        // solo mientras hay una descarga a la vista: el resto del tiempo el botón ni se entera
        fun vale() = p.avisoDescarga && aviso.hay && aviso.celebrando == null && !bloqueado() && !estado.asistente && juegos.iniciandoConStart == null && estado.guias.actual == null && !estado.novedades.ventana
        val quitar = atajo.botones.map { b ->
            despachador.mantenedor.registrar(
                ReglaMantener(b, TiemposMantener.Atajo, { aviso.queHaceElAtajo }, alActivar = { aviso.alternar(); SonidosNavegacion.elegir() }, alToque = { despachador.toque(b) }, habilitada = ::vale),
            )
        }
        onDispose { quitar.forEach { it() } }
    }
    val viendo = cine != null && viendoPelicula(estado, estadoCine)
    LaunchedEffect(viendo, cine, atajo) {
        if (cine == null) return@LaunchedEffect
        if (!viendo) { cine.mostrarDescarga(null); return@LaunchedEffect }
        snapshotFlow {
            if (!p.avisoDescarga) null else aviso.resumen?.let { r ->
                // de medio en medio por ciento: más fino no se nota y serían mensajes de sobra
                DescargaEnPelicula(r.titulo, r.detalle, Math.round((r.avance ?: 0f) * 200) / 200f, r.tono.name, r.cuantas, aviso.oculta, aviso.terminada, atajo.botones.firstOrNull()?.name, aviso.queHaceElAtajo)
            }
        }.collect { cine.mostrarDescarga(it) }
    }
}

/** La notificación dibujada, con lo que hacen sus botones. */
@Composable
internal fun BoxScope.DescargaDeToda(estado: EstadoAio, motores: MotoresJuegos, juegos: EstadoJuegos, estadoCine: EstadoCine, d: DescargasEnPantalla) {
    val sitio = d.sitio ?: return
    val g = estado.guias
    // la primera descarga de todas: una línea dice cómo guardarla, unos segundos
    var ayuda by remember { mutableStateOf(false) }
    LaunchedEffect(g, g.vuelta) {
        if (!g.habilitadas || g.vista(Guias.AvisoDescarga)) return@LaunchedEffect
        delay(1_200)
        ayuda = true
        g.marcarVista(Guias.AvisoDescarga)
        delay(9_000)
        ayuda = false
    }
    val dl = motores.descargas
    CapaDescargas(
        estado.descargas, sitio,
        AccionesAviso(
            alPausar = dl::pausar, alReanudar = dl::reanudar,
            alVerDescargas = {
                estado.menuPrincipal = false; estado.encima = Encima.Nada
                // lo que esté abierto encima de Juegos (una ficha) se cierra
                juegos.ficha = null; juegos.descarga = null; juegos.fuentesDe = null
                juegos.descargas.modo = com.aio.juegos.ModoDescargas.MisDescargas
                juegos.pestana = PestanaJuegos.Descargas
                estado.seccion = Seccion.Juegos
            },
        ),
        motores.preferencias.avisoDescargaAtajo.pista, ayuda && !estado.descargas.oculta && estado.descargas.celebrando == null,
    )
}
