package com.aio.configuracion

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.ColumnaCss
import com.aio.ui.Texto
import com.aio.ui.tarjeta
import com.aio.ui.texto

/** Una carpeta de AIO: para qué es, dónde está y cuánto ocupa. */
class CarpetaAio(val titulo: String, val explicacion: String, val ruta: String, val tamano: String)

/** Los límites que se eligen para la caché de imágenes (MB). */
val LimitesCache = listOf(100, 200, 500, 1000, 2000)

/**
 * Sistema y datos › Carpetas y espacio (sin ilustración; con el mismo acomodo que las demás páginas de ajustes): la
 * carpeta principal del asistente, dónde guarda AIO lo suyo y la caché de portadas, con su límite y «Liberar espacio».
 * [principal]: la carpeta principal (null: AIO usa sus carpetas de siempre); [avisoPrincipal]: lo que pasó al cambiarla.
 */
@Composable
fun PaginaCarpetas(
    carpetas: List<CarpetaAio>,
    cache: String,
    limiteMb: Int,
    liberando: Boolean,
    alAbrir: (Int) -> Unit = {},
    alCambiarLimite: () -> Unit = {},
    alLiberar: () -> Unit = {},
    principal: String? = null,
    avisoPrincipal: String? = null,
    alCambiarPrincipal: () -> Unit = {},
) {
    Grupo("Carpeta principal") {
        FilaAjuste(
            AioIconos.Carpeta, "Carpeta principal",
            avisoPrincipal ?: ((principal ?: "Sin elegir: AIO usa sus carpetas de siempre") + " · ahí van los juegos que bajas, los videos de inicio, la música y los respaldos"),
            linea = true, Modifier.accion("carpetaPrincipal", 12.dp, alElegir = alCambiarPrincipal),
        ) {
            Texto("Cambiar…", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
            AioIcono(AioIconos.i043, AioColores.Apagado, 18.dp)
        }
    }
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Carpetas")
        ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(4.dp)) {
            carpetas.forEachIndexed { i, c ->
                FilaAjuste(AioIconos.Carpeta, c.titulo, "${c.ruta} · ${c.tamano}", linea = true, Modifier.accion("carpeta:$i", 12.dp) { alAbrir(i) }) {
                    Texto("Abrir", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                    AioIcono(AioIconos.i043, AioColores.Apagado, 18.dp)
                }
            }
        }
    }
    ColumnaCss(separacion = 8.dp) {
        EtiquetaGrupo("Caché de portadas")
        ColumnaCss(Modifier.fillMaxWidth().tarjeta().padding(4.dp)) {
            FilaAjuste(AioIconos.Imagen, "Portadas e imágenes", "Tus portadas elegidas y las imágenes bajadas de Steam y SteamGridDB", linea = true) {
                Texto(cache, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
            }
            FilaAjuste(
                AioIconos.Deslizadores, "Límite", "Al pasarlo, AIO borra las imágenes bajadas más viejas (se vuelven a bajar al verlas)", linea = true,
                Modifier.accion("limiteCache", 12.dp, alElegir = alCambiarLimite),
            ) {
                Texto(if (limiteMb >= 1000) "${limiteMb / 1000} GB" else "$limiteMb MB", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                AioIcono(AioIconos.i043, AioColores.Apagado, 18.dp)
            }
            FilaAjuste(
                AioIconos.Sincronizar, "Liberar espacio", "Borra las imágenes bajadas; tus portadas elegidas se quedan", linea = true,
                Modifier.accion("liberarCache", 12.dp, alElegir = alLiberar),
            ) {
                Texto(if (liberando) "Liberando…" else "Liberar", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
                AioIcono(AioIconos.i043, AioColores.Apagado, 18.dp)
            }
        }
    }
}
