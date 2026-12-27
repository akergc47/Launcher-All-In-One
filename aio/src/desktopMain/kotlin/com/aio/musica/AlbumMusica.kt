package com.aio.musica

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aio.entrada.LocalMapaEnfoque
import com.aio.musica.motor.ClienteLrclib
import com.aio.ui.AioIconos
import com.aio.ui.Texto

/*
 * «Ir a álbum» (EstadoMusica.irAAlbum): la página que busca el álbum de una canción cuando no se sabe, y cómo se llega a la canción
 * dentro de su álbum.
 */

/** El título sin lo que cambia de un lado a otro: «Nova Ríos - Faro (Video oficial)» → «faro». */
internal fun claveTitulo(titulo: String, artista: String): String {
    val t = normalizar(ClienteLrclib.limpiarTitulo(titulo)).ifEmpty { normalizar(titulo) }
    val a = normalizar(artista)
    return if (a.isNotEmpty() && t.startsWith("$a ")) t.removePrefix("$a ") else t
}

/** El lugar de [c] en [canciones] (las de un álbum): la misma o, si viene de otro lado, la que se llama igual. -1: no está. */
internal fun lugarDeCancion(canciones: List<CancionMusica>, c: CancionMusica): Int {
    val exacta = canciones.indexOfFirst { it.id == c.id || (c.videoId != null && it.videoId == c.videoId) }
    if (exacta >= 0) return exacta
    val artista = c.artistas.firstOrNull()?.nombre.orEmpty()
    val k = claveTitulo(c.titulo, artista)
    return if (k.isEmpty()) -1 else canciones.indexOfFirst { claveTitulo(it.titulo, artista) == k }
}

/** Al llegar con «Ir a álbum», en cuanto están las canciones, la de origen toma el enfoque y queda a la vista. [clave]: la del renglón. */
@Composable
internal fun LlegarALaCancion(estado: EstadoMusica, visibles: List<CancionMusica>, clave: (Int) -> Any) {
    val mapa = LocalMapaEnfoque.current
    val c = estado.porSenalar
    LaunchedEffect(c, visibles.isEmpty()) {
        if (c == null || visibles.isEmpty()) return@LaunchedEffect
        val i = lugarDeCancion(visibles, c)
        // si mientras cargaba se fue a la barra lateral, el enfoque es de quien lo movió
        if (i >= 0 && mapa != null && mapa.enfocado?.toString()?.startsWith("lado:") != true) {
            val k = clave(i)
            var cuadros = 0
            while (!mapa.tiene(k) && cuadros++ < 30) withFrameNanos { }
            withFrameNanos { }
            if (mapa.tiene(k)) {
                mapa.enfocado = k
                runCatching { mapa.traer(k)?.bringIntoView() }
            }
        }
        estado.porSenalar = null
    }
}

/** Mientras se busca el álbum de una canción; si no se halla, lo dice. Al hallarlo, su página toma este lugar. */
@Composable
internal fun BuscandoAlbumMusica(motor: MotorMusica, estado: EstadoMusica, a: PantallaMusica.BuscandoAlbum) {
    val p = LocalPaleta.current
    val c = a.cancion
    var intento by remember(a) { mutableIntStateOf(0) }
    var fallo by remember(a) { mutableStateOf<ResultadoAlbum?>(null) }
    LaunchedEffect(a, intento) {
        fallo = null
        when (val r = motor.albumDe(c)) {
            is ResultadoAlbum.Hallado -> estado.albumHallado(a, r.ref)
            else -> fallo = r
        }
    }
    PrimerEnfoque("album:regresar")
    Box(Modifier.fillMaxSize().padding(40.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PortadaMusica(c.portada, c.id, c.color, 180.dp, p.radioPortada)
            Texto(c.titulo, tt(p, 24), Modifier.padding(top = 10.dp), lineas = 1)
            Texto(c.artista, tm(15, color = p.secundario), lineas = 1)
            Texto(
                when (fallo) {
                    null -> "Buscando álbum…"
                    ResultadoAlbum.SinRespuesta -> "No se pudo buscar el álbum. Revisa tu internet y busca otra vez."
                    else -> "No se encontró el álbum de esta canción"
                },
                tm(16, FontWeight.SemiBold, p.texto), Modifier.padding(top = 14.dp, bottom = 6.dp), lineas = 2,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BotonTextoMusica("Regresar", "album:regresar", AioIconos.FlechaIzquierda) { estado.volver() }
                if (fallo == ResultadoAlbum.SinRespuesta) BotonTextoMusica("Buscar otra vez", "album:otra", AioIconos.Reiniciar) { intento++ }
                if (fallo != null) BotonTextoMusica("Buscar en Música", "album:buscar", AioIconos.Buscar) {
                    estado.irA(DestinoMusica.Buscar)
                    estado.busqueda = listOf(c.titulo, c.artista).filter { it.isNotBlank() }.joinToString(" ")
                }
            }
        }
    }
}
