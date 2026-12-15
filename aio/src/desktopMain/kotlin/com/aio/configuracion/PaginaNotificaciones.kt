package com.aio.configuracion

import androidx.compose.runtime.Composable
import com.aio.avisos.AjustesAvisos
import com.aio.avisos.CategoriaAviso
import com.aio.avisos.DuracionesAviso
import com.aio.ui.AioIconos

/**
 * Configuración › General › Notificaciones (sin ilustración: las mismas filas que las demás páginas). Si los avisos
 * salen abajo, cuánto duran, de qué se avisa y vaciar el centro. [enCentro]: cuántos avisos hay en el centro.
 */
@Composable
fun PaginaNotificaciones(
    a: AjustesAvisos,
    enCentro: Int,
    alCambiar: () -> Unit = {},
    alVaciar: () -> Unit = {},
) {
    Grupo("Avisos") {
        FilaSi(
            "emergentes", AioIconos.Campana, "Mostrar los avisos al momento",
            "Salen abajo a la izquierda mientras usas AIO. Apagado, solo se guardan en el centro (la campana)", a.emergentes,
        ) { a.emergentes = it; alCambiar() }
        FilaValor("duracion", AioIconos.Reloj, "Cuánto duran en pantalla", "Después se quedan en el centro de notificaciones", "${a.duracion} s") {
            a.duracion = DuracionesAviso[(DuracionesAviso.indexOf(a.duracion) + 1) % DuracionesAviso.size]
            alCambiar()
        }
    }
    Grupo("De qué te avisa AIO") {
        for (c in CategoriaAviso.entries) {
            FilaSi("cat:${c.name}", iconoDe(c), c.titulo, c.explicacion, c !in a.apagadas) { si ->
                a.apagadas = if (si) a.apagadas - c else a.apagadas + c
                alCambiar()
            }
        }
    }
    Grupo("Centro de notificaciones") {
        FilaValor(
            "vaciar", AioIconos.Basura, "Vaciar el centro",
            if (enCentro == 0) "No hay avisos en esta sesión" else "$enCentro ${if (enCentro == 1) "aviso" else "avisos"} de esta sesión (se borran solos al cerrar AIO)",
            "Vaciar", alVaciar,
        )
    }
}

private fun iconoDe(c: CategoriaAviso) = when (c) {
    CategoriaAviso.Dispositivos -> AioIconos.Juegos
    CategoriaAviso.Descargas -> AioIconos.Descargar
    CategoriaAviso.Juegos -> AioIconos.Biblioteca
    CategoriaAviso.Musica -> AioIconos.Musica
    CategoriaAviso.Cine -> AioIconos.Cine
    CategoriaAviso.Sistema -> AioIconos.Camara
}
