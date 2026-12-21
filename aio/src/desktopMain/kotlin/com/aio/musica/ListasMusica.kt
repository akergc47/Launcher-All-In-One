package com.aio.musica

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/*
 * Lo que las pantallas de los dos estilos leen igual: las listas con su «Filtrar y ordenar» aplicado y lo que se muestra
 * de una búsqueda.
 */

/** Las canciones de la lista [clave] con su «Filtrar y ordenar»; si su panel está abierto, le dice cuántas quedan. */
@Composable
internal fun cancionesVisibles(estado: EstadoMusica, motor: MotorMusica, clave: String, canciones: List<CancionMusica>): List<CancionMusica> {
    val f = estado.filtroCanciones(clave)
    val r = if (!f.activo) canciones else filtrarCanciones(canciones, f, motor::esMeGusta)
    if (estado.filtrar?.clave == clave) SideEffect { estado.totalFiltrado = r.size }
    return r
}

/** Las tarjetas de la lista [clave] con su «Filtrar y ordenar»; si su panel está abierto, le dice cuántas quedan. */
@Composable
internal fun tarjetasVisibles(estado: EstadoMusica, clave: String, tarjetas: List<TarjetaMusica>): List<TarjetaMusica> {
    val f = estado.filtroTarjetas(clave)
    val r = if (!f.activo) tarjetas else filtrarTarjetas(tarjetas, f)
    if (estado.filtrar?.clave == clave) SideEffect { estado.totalFiltrado = r.size }
    return r
}

/** Lo escrito en Buscar, cuando se deja de escribir un momento (así no se busca con cada letra). */
@Composable
internal fun textoBuscado(estado: EstadoMusica): String {
    var texto by remember { mutableStateOf(estado.busqueda) }
    LaunchedEffect(estado.busqueda) { if (texto != estado.busqueda) kotlinx.coroutines.delay(400); texto = estado.busqueda }
    return texto
}

/** Lo que se muestra de una búsqueda con el filtro elegido. */
internal class ResultadosBusqueda(v: VistaBuscarMusica, f: FiltroBuscarMusica) {
    val canciones: List<CancionMusica> = v.canciones.filter {
        when (f) {
            FiltroBuscarMusica.EnMiPc -> it.origen == OrigenCancion.MiPc
            FiltroBuscarMusica.Descargado -> it.descargada
            else -> true
        }
    }
    val principal: CancionMusica? = v.principal.takeIf { f == FiltroBuscarMusica.Todo || f == FiltroBuscarMusica.Letras }
    val conCanciones = f in setOf(FiltroBuscarMusica.Todo, FiltroBuscarMusica.Canciones, FiltroBuscarMusica.EnMiPc, FiltroBuscarMusica.Descargado)
    val artistas: List<TarjetaMusica> = if (f == FiltroBuscarMusica.Todo || f == FiltroBuscarMusica.Artistas) v.artistas else emptyList()
    val albumes: List<TarjetaMusica> = if (f == FiltroBuscarMusica.Todo || f == FiltroBuscarMusica.Albumes) v.albumes else emptyList()
    val playlists: List<PlaylistInternet> = if (f == FiltroBuscarMusica.Todo || f == FiltroBuscarMusica.Playlists) v.playlists else emptyList()
    val porLetra: List<CoincidenciaLetra> = if (f == FiltroBuscarMusica.Todo || f == FiltroBuscarMusica.Letras) v.porLetra else emptyList()
    val nada: Boolean = principal == null && (!conCanciones || canciones.isEmpty()) && artistas.isEmpty() && albumes.isEmpty() && playlists.isEmpty() && porLetra.isEmpty()
}

/** Abre una playlist hallada en internet: la de YouTube Music como lista; las demás, en Importar. */
internal fun abrirPlaylistInternet(pl: PlaylistInternet, motor: MotorMusica, estado: EstadoMusica) {
    if (pl.ref != null) estado.abrirColeccion(pl.ref) else { estado.importar = pl.enlace; motor.importar(pl.enlace) }
}

/** «12 canciones, 43 minutos». */
internal fun resumenCanciones(canciones: List<CancionMusica>): String {
    val n = canciones.size
    val min = canciones.sumOf { it.duracionSeg } / 60
    val dur = if (min >= 60) "${min / 60} h ${min % 60} min" else "$min ${if (min == 1) "minuto" else "minutos"}"
    return "$n ${if (n == 1) "canción" else "canciones"}" + if (min > 0) ", $dur" else ""
}
