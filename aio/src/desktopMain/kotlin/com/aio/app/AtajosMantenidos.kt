package com.aio.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.avisos.ServicioAvisos
import com.aio.cine.EstadoCine
import com.aio.cine.MotorCine
import com.aio.cine.PantallaCine
import com.aio.entrada.Boton
import com.aio.entrada.Despachador
import com.aio.entrada.ReglaMantener
import com.aio.entrada.TiemposMantener
import com.aio.musica.EstadoMusica
import com.aio.musica.MotorMusica
import com.aio.shell.Seccion
import com.aio.ui.AioColores
import com.aio.ui.FilaCss
import com.aio.ui.Texto
import com.aio.ui.Vidrio
import com.aio.ui.texto
import kotlinx.coroutines.delay

/*
 * Los botones que solo valen mantenidos (L3 y R3 del control; M y P del teclado), conectados a lo que hacen. Cada uno
 * lleva su círculo de progreso (CapaMantener) y, mientras se mantiene, no dispara nada más. B mantenido para salir del
 * reproductor de Cine vive en el propio reproductor (PantallaCine.kt).
 *
 * - L3 / M: despliega y guarda el mini reproductor de Música en toda la app. Sin nada cargado en Música, avisa (Sistema).
 * - R3 / P: en el reproductor de Cine lo pasa a imagen en imagen; con la imagen en imagen puesta, desde cualquier lugar
 *   de AIO vuelve al reproductor. Lo hace [MotorCine.alternarImagenEnImagen], el único punto de la imagen en imagen.
 *   Un toque (sin mantener) con la ventanita puesta abre sus opciones: pantalla completa, cerrar y cambiarla de esquina;
 *   mientras están abiertas, la cruceta, A y B son de ella.
 */

/** ¿Se está viendo una película a pantalla completa? (sin nada encima ni en imagen en imagen). */
internal fun viendoPelicula(estado: EstadoAio, estadoCine: EstadoCine): Boolean =
    estado.encima == Encima.Nada && estado.seccion == Seccion.Cine && estadoCine.arriba is PantallaCine.Reproductor

/**
 * Registra las reglas de L3 y R3 (y de M y P, que son los mismos botones) y lo que pasa al volver de la imagen en imagen.
 * [bloqueado]: el asistente o el video de inicio están al frente (ahí no valen).
 */
@Composable
internal fun AtajosMantenidos(
    estado: EstadoAio,
    despachador: Despachador,
    musica: MotorMusica?,
    estadoMusica: EstadoMusica,
    cine: MotorCine?,
    estadoCine: EstadoCine,
    avisos: ServicioAvisos,
    bloqueado: () -> Boolean,
) {
    fun libre() = !bloqueado() && !estado.asistente
    fun hayCancion() = musica?.ahora?.actual != null

    // L3 y M: el mini reproductor de Música
    DisposableEffect(despachador, musica) {
        val quitar = despachador.mantenedor.registrar(
            ReglaMantener(
                Boton.L3, TiemposMantener.Atajo,
                etiqueta = { if (estadoMusica.miniAbierto) "Guardar el mini reproductor" else "Mini reproductor" },
                alActivar = {
                    if (estadoMusica.alternarMini(hayCancion())) {
                        // al abrirlo se queda con el control: lo que estuviera abierto encima se cierra
                        if (estadoMusica.miniAbierto) estado.menuPrincipal = false
                    } else {
                        avisos.mandar("Música no tiene nada cargado", "Ponle una canción desde Música")
                    }
                },
                // sin mantener: el sonido del tráiler de la tarjeta abierta de Cine
                alToque = { if (estado.encima == Encima.Nada && estado.seccion == Seccion.Cine && !estado.menuPrincipal && !estadoMusica.miniAbierto) estadoCine.alTocarL3?.invoke() },
                // en la película a pantalla completa el mini (que dibuja Compose) quedaría debajo del video
                habilitada = { musica != null && libre() && !viendoPelicula(estado, estadoCine) },
            ),
        )
        onDispose { quitar() }
    }

    // el mini reproductor se guarda solo (queda su etiqueta) donde no puede estar desplegado: con el menú lateral o el
    // asistente abiertos (tienen su propio enfoque) y con una película a pantalla completa (quedaría debajo del video)
    val estorba = estado.menuPrincipal || estado.asistente || viendoPelicula(estado, estadoCine) || bloqueado()
    LaunchedEffect(estorba) { if (estorba) estadoMusica.cerrarMini() }

    // R3 y P: la imagen en imagen de Cine
    DisposableEffect(despachador, cine) {
        val quitar = despachador.mantenedor.registrar(
            ReglaMantener(
                Boton.R3, TiemposMantener.Atajo,
                etiqueta = { if (estadoCine.enImagenEnImagen) "Volver a la película" else "Imagen en imagen" },
                alActivar = { cine?.alternarImagenEnImagen() },
                alToque = { if (estadoCine.enImagenEnImagen) cine?.ordenReproductor(com.aio.cine.OrdenReproductor.OpcionesVentanita) },
                habilitada = { cine?.admiteImagenEnImagen == true && libre() && (estadoCine.enImagenEnImagen || viendoPelicula(estado, estadoCine)) },
            ),
        )
        onDispose { quitar() }
    }

    // con las opciones de la ventanita abiertas, los botones son de ella (B las cierra); lo demás no se mueve
    androidx.compose.runtime.CompositionLocalProvider(com.aio.entrada.LocalDespachador provides despachador) {
        com.aio.entrada.ManejarEntrada(activo = estadoCine.enImagenEnImagen && cine?.opcionesVentanita == true && !estado.menuPrincipal, encima = true) { e ->
            if (e.boton == Boton.B) { if (e.tipo == com.aio.entrada.TipoEvento.Pulsar) cine?.ordenReproductor(com.aio.cine.OrdenReproductor.CerrarPanel) } else cine?.botonReproductor(e)
            true
        }
    }

    // la imagen en imagen terminó (R3, P o su ventana): se vuelve a ver el reproductor
    LaunchedEffect(estadoCine.verReproductor) {
        if (estadoCine.verReproductor == 0) return@LaunchedEffect
        estado.seccion = Seccion.Cine
        estado.encima = Encima.Nada
        estado.menuPrincipal = false
        traerAioAlFrente(estado)
    }
    // la imagen en imagen empezó: el teclado y el foco regresan a AIO (la ventana pequeña queda encima)
    LaunchedEffect(estadoCine.enImagenEnImagen) {
        if (!estadoCine.enImagenEnImagen) return@LaunchedEffect
        delay(300)
        traerAioAlFrente(estado)
    }
}

/** Trae la ventana de AIO al frente con el foco (no hace nada en las pruebas). */
internal fun traerAioAlFrente(estado: EstadoAio) {
    if (!estado.persistir) return
    ventanaAio()?.let { v ->
        v.extendedState = v.extendedState and java.awt.Frame.ICONIFIED.inv()
        v.toFront()
        runCatching { com.aio.juegos.motor.SystemActions.focusAwtWindow(v) }
    }
}

/**
 * Mientras una película está en imagen en imagen y no se ve el reproductor: una pastilla abajo al centro que lo dice y
 * cómo volver (R3 mantenido; con el mouse, un clic). La ventana pequeña del video queda abajo a la derecha.
 */
@Composable
internal fun PildoraImagenEnImagen(alVolver: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(bottom = 58.dp), contentAlignment = Alignment.BottomCenter) {
        Vidrio(Modifier.clip(RoundedCornerShape(999.dp)), radio = 999.dp) {
            FilaCss(
                Modifier.clickable(remember { MutableInteractionSource() }, null) { alVolver() }.padding(vertical = 8.dp, horizontal = 14.dp),
                separacion = 10.dp,
            ) {
                com.aio.shell.BotonesDe("Mantener R3")
                Texto("Volver a la película · Un toque: opciones de la ventanita", texto(13.sp, color = AioColores.TextoSecundario), sinCorte = true)
            }
        }
    }
}

/**
 * El reproductor de Cine en un solo lugar para toda la app (no dentro de la sección Cine): así, al pasarlo a imagen en
 * imagen, sigue compuesto (el video va en su ventana pequeña) mientras navegas por Inicio, Juegos, Música o Configuración,
 * y al volver no se reinicia. A pantalla completa solo cuando estás en Cine con la película arriba; si no, queda en un
 * punto de 1 dp fuera de la ventana (el motor solo dibuja un marcador cuando la imagen en imagen está puesta).
 */
@Composable
internal fun ReproductorDeCine(estado: EstadoAio, cine: MotorCine?, estadoCine: EstadoCine, densidadVentana: androidx.compose.ui.unit.Density) {
    val r = estadoCine.reproductorActivo ?: return
    if (cine == null) return
    val visible = viendoPelicula(estado, estadoCine) && estadoCine.arriba == r
    val nav = remember(r) { estadoCine.navegacion(r) }
    androidx.compose.runtime.key(r.clave) {
        Box(
            if (visible) Modifier.fillMaxSize()
            else Modifier.offset((-100).dp, (-100).dp).size(1.dp).clipToBounds(),
        ) {
            androidx.compose.runtime.CompositionLocalProvider(com.aio.cine.LocalDensidadVentana provides densidadVentana) {
                cine.Reproductor(r.clave, nav)
            }
        }
    }
}
