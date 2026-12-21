package com.aio.musica

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Las pestañas de Música (las de MusicaBigPicture). LT/RT las cambian. */
enum class PestanaMusica(val titulo: String) {
    Inicio("Inicio"), Buscar("Buscar"), Biblioteca("Biblioteca"), Descargas("Descargas"), Descubrir("Descubrir"), Letras("Letras")
}

/** Lo que está encima de la pestaña (la pila: B regresa). */
sealed interface PantallaMusica {
    /** [desde]: de dónde se abrió («Inicio», «Buscar»), para la ruta de arriba. */
    data class Coleccion(val ref: RefColeccion, val desde: String? = null) : PantallaMusica
    data class Artista(val id: String, val nombre: String = "", val desde: String? = null) : PantallaMusica
    data object Cola : PantallaMusica
}

/** Sobre qué se abrió el menú de clic derecho (o Menú en Big Picture). */
sealed interface ObjetivoMenu {
    /** [enPlaylist]: la canción está en una playlist tuya (se puede quitar de ahí). */
    data class Cancion(val cancion: CancionMusica, val enPlaylist: String? = null) : ObjetivoMenu
    /** [editable]: es una playlist tuya (se renombra y se borra). [conEnlace]: tiene enlace para compartir. */
    data class Lista(val tarjeta: TarjetaMusica, val editable: Boolean = tarjeta.ref.tipo == TipoColeccion.Playlist, val conEnlace: Boolean = false) : ObjetivoMenu
}

/**
 * El menú de clic derecho abierto: sobre qué, la opción enfocada y si está abierto «Buscar ›». [ancla]: dónde se
 * abre, en dp de la ventana (donde se hizo clic o la esquina de lo enfocado); null: en el centro (Big Picture).
 */
data class MenuMusica(
    val objetivo: ObjetivoMenu,
    val enfocada: Int = 0,
    val submenu: Boolean = false,
    val enfocadaSub: Int = 0,
    val ancla: androidx.compose.ui.geometry.Offset? = null,
)

/** La ventana para ponerle nombre a una playlist: [id] null = una nueva (con [canciones] o las de [desde]); si no, renombrar. */
data class NombrarPlaylist(
    val id: String?,
    val nombre: String,
    val canciones: List<CancionMusica> = emptyList(),
    val desde: RefColeccion? = null,
)

/** La ventana «Agregar a una playlist»: a qué canciones (o todas las de la lista [desde]). */
data class ElegirPlaylist(val canciones: List<CancionMusica>, val enfocada: Int = 0, val desde: RefColeccion? = null)

/**
 * Estado de Música mientras AIO está abierto (no se guarda): la pestaña, la pila, lo escrito en Buscar, el menú y las
 * ventanas. Lo que sí se guarda (Me gusta, playlists, historial, ajustes) es del motor.
 */
class EstadoMusica {
    var pestana by mutableStateOf(PestanaMusica.Inicio)
    val pila = mutableStateListOf<PantallaMusica>()
    var busqueda by mutableStateOf("")
    var filtroBuscar by mutableStateOf(FiltroBuscarMusica.Todo)
    /** Chip elegido de «Tu biblioteca»; null: todo. */
    var filtroBiblioteca by mutableStateOf<FiltroBiblioteca?>(null)
    var menu by mutableStateOf<MenuMusica?>(null)
    var elegirPlaylist by mutableStateOf<ElegirPlaylist?>(null)
    /** El menú de la «+» de «Tu biblioteca» (nueva playlist o importar). */
    var menuCrear by mutableStateOf(false)
    /** La ventana para nombrar o renombrar una playlist. */
    var nombrar by mutableStateOf<NombrarPlaylist?>(null)
    /** En la ventana Importar: se está revisando lo que no se halló con seguridad. */
    var revisando by mutableStateOf(false)
    /** Se pidió el mini reproductor desde Música (se ve aunque «Mostrar al salir de Música» esté apagado). */
    var miniPedido by mutableStateOf(false)
    /** La ventana «Importar playlist»: null cerrada; si no, el enlace escrito. */
    var importar by mutableStateOf<String?>(null)
    /** Letras a pantalla completa (botón de MusicaLetras). */
    var letrasCompletas by mutableStateOf(false)
    /** El mini reproductor en las demás secciones (se cierra con su ✕; vuelve al poner otra canción). */
    var miniCerrado by mutableStateOf(false)
    var aviso by mutableStateOf<String?>(null)
    /** Se pidió el mini reproductor con L3 (o M): se ve en toda la app, también dentro de Música, hasta que se vuelva a pedir. */
    var miniPorAtajo by mutableStateOf(false)

    /**
     * ¿Se ve el mini reproductor? [hayCancion]: hay algo cargado. [fueraDeMusica]: estás en otra sección y sin nada encima
     * (así se veía antes de L3); [miniAlSalir]: «Mostrar al salir de Música» de Configuración › Música.
     */
    fun miniVisible(hayCancion: Boolean, fueraDeMusica: Boolean, miniAlSalir: Boolean): Boolean =
        hayCancion && !miniCerrado && (miniPorAtajo || (fueraDeMusica && (miniAlSalir || miniPedido)))

    /**
     * L3 o M mantenidos: abre el mini reproductor si no se ve y lo cierra si se ve (sin detener la música). false (sin hacer
     * nada) si Música no tiene nada cargado.
     */
    fun alternarMini(hayCancion: Boolean, fueraDeMusica: Boolean, miniAlSalir: Boolean): Boolean {
        if (!hayCancion) return false
        if (miniVisible(true, fueraDeMusica, miniAlSalir)) { miniCerrado = true; miniPorAtajo = false; miniPedido = false }
        else { miniCerrado = false; miniPorAtajo = true }
        return true
    }

    val arriba: PantallaMusica? get() = pila.lastOrNull()

    /** LT / RT: pestaña anterior o siguiente (cierra lo de encima). */
    fun moverPestana(d: Int) {
        val t = PestanaMusica.entries
        irA(t[(pestana.ordinal + d + t.size) % t.size])
    }

    fun irA(p: PestanaMusica) {
        pila.clear()
        menu = null
        pestana = p
    }

    fun abrir(p: PantallaMusica) {
        menu = null
        if (arriba == p) return
        pila.add(p)
    }

    fun abrirColeccion(ref: RefColeccion) = abrir(PantallaMusica.Coleccion(ref, desdeAhora()))

    fun abrirArtista(id: String, nombre: String = "") = abrir(PantallaMusica.Artista(id, nombre, desdeAhora()))

    private fun desdeAhora(): String = when (val a = arriba) {
        is PantallaMusica.Coleccion -> a.ref.titulo
        is PantallaMusica.Artista -> a.nombre
        PantallaMusica.Cola -> "Cola"
        null -> pestana.titulo
    }

    /** B: cierra el menú, la ventana o lo de arriba; false si no había nada (la app regresa al Inicio de AIO). */
    fun volver(): Boolean {
        when {
            menu?.submenu == true -> menu = menu?.copy(submenu = false)
            menu != null -> menu = null
            menuCrear -> menuCrear = false
            nombrar != null -> nombrar = null
            elegirPlaylist != null -> elegirPlaylist = null
            importar != null -> importar = null
            letrasCompletas -> letrasCompletas = false
            pila.isNotEmpty() -> pila.removeAt(pila.lastIndex)
            pestana != PestanaMusica.Inicio -> pestana = PestanaMusica.Inicio
            else -> return false
        }
        return true
    }
}

/** Las opciones del menú para [o], en el orden de las ilustraciones (MusicaAlbum para canciones, MusicaBigPicture para listas). */
fun opcionesMenu(o: ObjetivoMenu, meGusta: Boolean): List<OpcionMenuMusica> = when (o) {
    is ObjetivoMenu.Cancion -> buildList {
        add(OpcionMenuMusica.AgregarACola)
        add(OpcionMenuMusica.AgregarAPlaylist)
        add(if (meGusta) OpcionMenuMusica.QuitarMeGusta else OpcionMenuMusica.MeGusta)
        if (o.cancion.origen == OrigenCancion.YouTube) {
            add(if (o.cancion.descarga == EstadoDescarga.Descargada) OpcionMenuMusica.QuitarDescarga else OpcionMenuMusica.Descargar)
        }
        if (o.cancion.artistas.isNotEmpty()) add(OpcionMenuMusica.IrAlArtista)
        if (o.cancion.albumId != null) add(OpcionMenuMusica.IrAlAlbum)
        add(OpcionMenuMusica.Buscar)
        if (o.enPlaylist != null) add(OpcionMenuMusica.QuitarDePlaylist)
        if (o.cancion.origen == OrigenCancion.YouTube) add(OpcionMenuMusica.CompartirEnlace)
    }
    is ObjetivoMenu.Lista -> buildList {
        add(OpcionMenuMusica.Reproducir)
        add(OpcionMenuMusica.ReproducirDespues)
        if (o.tarjeta.ref.tipo != TipoColeccion.EnMiPc && o.tarjeta.ref.tipo != TipoColeccion.Artista) add(OpcionMenuMusica.DescargarLista)
        if (o.tarjeta.ref.tipo != TipoColeccion.Artista) add(OpcionMenuMusica.AgregarAOtraPlaylist)
        if (artistaDeTarjeta(o.tarjeta) != null) add(OpcionMenuMusica.IrAlArtista)
        add(OpcionMenuMusica.Buscar)
        add(OpcionMenuMusica.VerLetras)
        if (o.conEnlace) add(OpcionMenuMusica.CompartirEnlace)
        if (o.editable) { add(OpcionMenuMusica.Renombrar); add(OpcionMenuMusica.BorrarPlaylist) }
    }
}

/** El artista de una tarjeta («Artista», «Álbum · Los Satélites», «Nova Ríos y más»); null si no se sabe. */
fun artistaDeTarjeta(t: TarjetaMusica): String? = when {
    t.ref.tipo == TipoColeccion.Artista -> t.titulo
    t.ref.tipo == TipoColeccion.Album && t.detalle.contains("·") -> t.detalle.substringAfter("·").trim().takeIf { it.isNotBlank() }
    t.ref.tipo == TipoColeccion.PlaylistInternet && t.detalle.endsWith(" y más") -> t.detalle.removeSuffix(" y más").substringBefore(",").trim().takeIf { it.isNotBlank() }
    else -> null
}
