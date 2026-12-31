package com.aio.musica

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * A dónde lleva la barra lateral de Música. Los dos estilos usan los mismos destinos con otros nombres y otro orden
 * ([tituloDestino]); las listas (Me gusta, Descargas, En mi PC y tus playlists) se abren como [PantallaMusica.Coleccion].
 */
enum class DestinoMusica {
    /** «Escuchar ahora» (Tarjetas) o «Inicio» (Barra). */
    Inicio,
    Buscar,
    /** «Explorar»: lo hecho para ti y lo que siguió sonando (solo Tarjetas; en Barra va en el Inicio). */
    Descubrir,
    /** «Escuchado recientemente» (Tarjetas). */
    Recientes,
    Artistas,
    Albumes,
    /** «Todas las playlists» (Tarjetas). */
    Playlists,
}

/** El nombre de [d] en [estilo]. */
fun tituloDestino(d: DestinoMusica, estilo: EstiloMusica): String = when (d) {
    DestinoMusica.Inicio -> if (estilo == EstiloMusica.Tarjetas) "Escuchar ahora" else "Inicio"
    DestinoMusica.Buscar -> "Buscar"
    DestinoMusica.Descubrir -> "Explorar"
    DestinoMusica.Recientes -> "Escuchado recientemente"
    DestinoMusica.Artistas -> "Artistas"
    DestinoMusica.Albumes -> "Álbumes"
    DestinoMusica.Playlists -> "Todas las playlists"
}

/** Lo que está encima del destino (la pila: B regresa). */
sealed interface PantallaMusica {
    /** Lo que B vuelve a abrir además de quitar esta pantalla (null: nada, se ve lo que estaba debajo). */
    val regreso: RegresoMusica? get() = null

    /**
     * [desde]: de dónde se abrió («Inicio», «Buscar»), para la ruta de arriba. [cancion]: la canción desde la que se llegó a su
     * álbum («Ir a álbum»): queda señalada en la lista.
     */
    data class Coleccion(val ref: RefColeccion, val desde: String? = null, val cancion: CancionMusica? = null, override val regreso: RegresoMusica? = null) : PantallaMusica
    /** «Ir a álbum» de una canción que no dice de qué álbum es: se busca y, al hallarlo, su página ocupa este lugar. */
    data class BuscandoAlbum(val cancion: CancionMusica, val desde: String? = null, override val regreso: RegresoMusica? = null) : PantallaMusica
    data class Artista(val id: String, val nombre: String = "", val desde: String? = null) : PantallaMusica
}

/**
 * Dónde estaba quien eligió «Ir a álbum», si no era solo una pantalla de la pila: la pantalla de reproducción (con sus letras o su
 * cola), o fuera de Música ([afuera] lo vuelve a abrir: la banda sonora de un juego, la sección donde se abrió el mini).
 */
class RegresoMusica(val reproduciendo: Boolean = false, val letras: Boolean = false, val cola: Boolean = false, val afuera: (() -> Unit)? = null)

/** Sobre qué se abrió el menú de opciones (RB o clic derecho). */
sealed interface ObjetivoMenu {
    /**
     * [enPlaylist]: la canción está en una playlist tuya (se puede quitar de ahí). [enAlbum]: es un renglón de la página de su
     * álbum (ahí «Ir a álbum» no llevaría a ningún lado).
     */
    data class Cancion(val cancion: CancionMusica, val enPlaylist: String? = null, val enAlbum: Boolean = false) : ObjetivoMenu
    /** [editable]: es una playlist tuya (se renombra y se borra). [conEnlace]: tiene enlace para compartir. */
    data class Lista(val tarjeta: TarjetaMusica, val editable: Boolean = tarjeta.ref.tipo == TipoColeccion.Playlist, val conEnlace: Boolean = false) : ObjetivoMenu
}

/**
 * El menú de opciones abierto: sobre qué, la opción enfocada y si está abierto «Buscar ›». [ancla]: dónde se abre, en
 * dp de la ventana (donde se hizo clic derecho o se dejó el dedo); null: al centro.
 */
data class MenuMusica(
    val objetivo: ObjetivoMenu,
    val enfocada: Int = 0,
    val submenu: Boolean = false,
    val enfocadaSub: Int = 0,
    val ancla: androidx.compose.ui.geometry.Offset? = null,
    /** Se abrió en el mini reproductor: lo dibuja él, esté donde esté AIO. */
    val enMini: Boolean = false,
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

// ───────────── Filtrar y ordenar ─────────────

/** Cómo se ordena una lista de canciones. */
enum class OrdenCanciones(val titulo: String) {
    Lista("Orden de la lista"), Titulo("Título"), Artista("Artista"), Album("Álbum"), Duracion("Duración"),
}

/** Qué canciones se dejan ver (se pueden juntar). */
enum class SoloCanciones(val titulo: String) {
    Descargadas("Descargadas"), MiPc("De mi PC"), ConLetra("Con letra guardada"), MeGusta("Que te gustan"),
}

/** «Filtrar y ordenar» de una lista de canciones. */
data class FiltroCanciones(val orden: OrdenCanciones = OrdenCanciones.Lista, val descendente: Boolean = false, val solo: Set<SoloCanciones> = emptySet()) {
    val activo: Boolean get() = orden != OrdenCanciones.Lista || descendente || solo.isNotEmpty()
}

/** Las canciones que se ven con [f], en su orden (es el orden en que suenan al reproducir desde la lista). */
fun filtrarCanciones(canciones: List<CancionMusica>, f: FiltroCanciones, meGusta: (String) -> Boolean): List<CancionMusica> {
    val filtradas = canciones.filter { c ->
        f.solo.all { s ->
            when (s) {
                SoloCanciones.Descargadas -> c.descarga == EstadoDescarga.Descargada
                SoloCanciones.MiPc -> c.origen == OrigenCancion.MiPc
                SoloCanciones.ConLetra -> c.letraGuardada
                SoloCanciones.MeGusta -> meGusta(c.id)
            }
        }
    }
    val ordenadas = when (f.orden) {
        OrdenCanciones.Lista -> filtradas
        OrdenCanciones.Titulo -> filtradas.sortedBy { normalizar(it.titulo) }
        OrdenCanciones.Artista -> filtradas.sortedWith(compareBy({ normalizar(it.artista) }, { normalizar(it.album ?: "") }))
        OrdenCanciones.Album -> filtradas.sortedWith(compareBy({ normalizar(it.album ?: "") }, { normalizar(it.titulo) }))
        OrdenCanciones.Duracion -> filtradas.sortedBy { it.duracionSeg }
    }
    return if (f.descendente) ordenadas.reversed() else ordenadas
}

/** Cómo se ordena tu biblioteca (tarjetas). */
enum class OrdenTarjetas(val titulo: String) { Recientes("Recientes"), Alfabetico("Alfabético"), Tipo("Por tipo") }

/** «Filtrar y ordenar» de una lista de tarjetas (tu biblioteca, artistas, álbumes, playlists). */
data class FiltroTarjetas(val orden: OrdenTarjetas = OrdenTarjetas.Recientes, val tipos: Set<FiltroBiblioteca> = emptySet()) {
    val activo: Boolean get() = orden != OrdenTarjetas.Recientes || tipos.isNotEmpty()
}

/** ¿[t] entra en [f]? */
fun coincideTarjeta(t: TarjetaMusica, f: FiltroBiblioteca): Boolean = when (f) {
    FiltroBiblioteca.Playlists -> t.ref.tipo in setOf(TipoColeccion.MeGusta, TipoColeccion.Playlist, TipoColeccion.PlaylistInternet)
    FiltroBiblioteca.Albumes -> t.ref.tipo == TipoColeccion.Album
    FiltroBiblioteca.Artistas -> t.ref.tipo == TipoColeccion.Artista
    FiltroBiblioteca.Descargado -> t.descargada
    FiltroBiblioteca.EnMiPc -> t.ref.tipo == TipoColeccion.EnMiPc
}

/** Las tarjetas que se ven con [f] (con varios tipos elegidos, las que son de cualquiera), en su orden. */
fun filtrarTarjetas(tarjetas: List<TarjetaMusica>, f: FiltroTarjetas): List<TarjetaMusica> {
    val t = if (f.tipos.isEmpty()) tarjetas else tarjetas.filter { x -> f.tipos.any { coincideTarjeta(x, it) } }
    return when (f.orden) {
        OrdenTarjetas.Recientes -> t
        OrdenTarjetas.Alfabetico -> t.sortedBy { normalizar(it.titulo) }
        OrdenTarjetas.Tipo -> t.sortedBy { it.ref.tipo.ordinal }
    }
}

/**
 * Qué lista tiene abierto su panel «Filtrar y ordenar»: [clave] identifica la lista (cada una guarda su filtro mientras AIO
 * está abierto); [canciones] true: lista de canciones, false: de tarjetas.
 */
data class PanelFiltrar(val clave: String, val canciones: Boolean)

/**
 * Estado de Música mientras AIO está abierto (no se guarda): el destino, la pila, lo escrito en Buscar, la pantalla de
 * reproducción, los menús, los filtros y el mini reproductor. Lo que sí se guarda (Me gusta, playlists, historial,
 * ajustes) es del motor.
 */
class EstadoMusica {
    var destino by mutableStateOf(DestinoMusica.Inicio)
        private set
    val pila = mutableStateListOf<PantallaMusica>()
    var busqueda by mutableStateOf("")
    var filtroBuscar by mutableStateOf(FiltroBuscarMusica.Todo)
    /** Se pidió escribir en Buscar (Y o el menú lateral): la caja toma el foco (y con el control abre el teclado en pantalla). */
    var pedirBusqueda by mutableStateOf(false)
    var menu by mutableStateOf<MenuMusica?>(null)
    var elegirPlaylist by mutableStateOf<ElegirPlaylist?>(null)
    /** El menú «Crear»: nueva playlist o importar. */
    var menuCrear by mutableStateOf(false)
    /** La ventana para nombrar o renombrar una playlist. */
    var nombrar by mutableStateOf<NombrarPlaylist?>(null)
    /** La ventana para buscar a mano la letra de la canción que suena. */
    var buscarLetra by mutableStateOf<BuscarLetraMusica?>(null)
    /** En la ventana Importar: se está revisando lo que no se halló con seguridad. */
    var revisando by mutableStateOf(false)
    /** La ventana «Importar playlist»: null cerrada; si no, el enlace escrito. */
    var importar by mutableStateOf<String?>(null)
    var aviso by mutableStateOf<String?>(null)

    /** La pantalla de reproducción (portada grande sobre su fondo desenfocado). */
    var reproduciendo by mutableStateOf(false)
    /** Las letras: en Tarjetas, junto a la portada en la pantalla de reproducción; en Barra, en lugar del contenido. */
    var letras by mutableStateOf(false)
    /** La cola: en Tarjetas, junto a la portada en la pantalla de reproducción; en Barra, el panel de la derecha. */
    var cola by mutableStateOf(false)

    /** El panel «Filtrar y ordenar» abierto (null: cerrado). */
    var filtrar by mutableStateOf<PanelFiltrar?>(null)
    val filtrosCanciones = mutableStateMapOf<String, FiltroCanciones>()
    val filtrosTarjetas = mutableStateMapOf<String, FiltroTarjetas>()
    /** Cuántas quedan en la lista del panel abierto (lo pone la lista; el panel lo dice en «Ver N …»). */
    var totalFiltrado by mutableStateOf(0)

    /** El deslizador que se está ajustando con ←/→ (volumen, avance): A entra, A o B salen. null: ninguno. */
    var ajustando by mutableStateOf<String?>(null)

    /**
     * El mini reproductor desplegado (arriba a la derecha de toda la app) y su cola. Sin desplegar queda asomada su
     * etiqueta con la canción (ver [EtiquetaMini]).
     */
    var miniAbierto by mutableStateOf(false)
        private set
    var miniCola by mutableStateOf(false)

    /** La píldora se ensanchó y enseña todos sus botones (al primer paso de la cruceta, con el mouse encima o al tocarla). */
    var miniEnsanchado by mutableStateOf(false)
        private set
    /** Cuántas veces se ha abierto (cada una empieza de cero). */
    var vecesMini by mutableIntStateOf(0)
        private set
    fun ensancharMini() { if (miniAbierto) miniEnsanchado = true }

    /** Se quitó la etiqueta con ✕: no se asoma hasta volver a abrir el mini (L3 o M). */
    var miniQuitado by mutableStateOf(false)
        private set

    /** Los mapas de enfoque de lo que está abierto, el de más arriba al final (para las pruebas). */
    internal val mapas = mutableListOf<com.aio.entrada.MapaEnfoque>()

    fun filtroCanciones(clave: String): FiltroCanciones = filtrosCanciones[clave] ?: FiltroCanciones()
    fun filtroTarjetas(clave: String): FiltroTarjetas = filtrosTarjetas[clave] ?: FiltroTarjetas()

    /** Abre el mini reproductor (L3 o M mantenidos). false (sin hacer nada) si Música no tiene nada cargado. */
    fun abrirMini(hayCancion: Boolean): Boolean {
        if (!hayCancion) return false
        if (!miniAbierto) { vecesMini++; miniEnsanchado = false }
        miniAbierto = true
        miniCola = false
        miniQuitado = false
        return true
    }

    /** Lo guarda: queda asomada la etiqueta con la canción. */
    fun cerrarMini() { miniAbierto = false; miniCola = false; if (menu?.enMini == true) menu = null }

    /** La ✕ del mini: lo guarda y quita también la etiqueta. */
    fun quitarMini() { cerrarMini(); miniQuitado = true }

    /** L3 o M mantenidos: despliega el mini reproductor o lo guarda (sin detener la música). false si no hay nada cargado y estaba guardado. */
    fun alternarMini(hayCancion: Boolean): Boolean {
        if (miniAbierto) { cerrarMini(); return true }
        return abrirMini(hayCancion)
    }

    val arriba: PantallaMusica? get() = pila.lastOrNull()

    /** Cierra los menús y ventanas que estén abiertos encima. */
    private fun cerrarEncima() {
        menu = null; menuCrear = false; filtrar = null; ajustando = null
    }

    /** Va a un destino de la barra lateral (cierra lo de encima, la pila y la pantalla de reproducción). */
    fun irA(d: DestinoMusica) {
        cerrarEncima()
        pila.clear()
        reproduciendo = false
        letras = false
        destino = d
    }

    /** Buscar con la caja lista para escribir. */
    fun buscar() {
        irA(DestinoMusica.Buscar)
        pedirBusqueda = true
    }

    /** Una lista de la barra lateral (Me gusta, Descargas, En mi PC, una playlist): queda como lo único abierto. */
    fun irAColeccion(ref: RefColeccion) {
        cerrarEncima()
        pila.clear()
        reproduciendo = false
        letras = false
        pila.add(PantallaMusica.Coleccion(ref))
    }

    fun abrir(p: PantallaMusica) {
        cerrarEncima()
        reproduciendo = false
        letras = false
        if (arriba == p) return
        pila.add(p)
    }

    fun abrirColeccion(ref: RefColeccion) = abrir(PantallaMusica.Coleccion(ref, desdeAhora()))

    fun abrirArtista(id: String, nombre: String = "") = abrir(PantallaMusica.Artista(id, nombre, desdeAhora()))

    /** La canción que la página de su álbum tiene que enfocar y dejar a la vista en cuanto la tenga (null: ya está, o ninguna). */
    var porSenalar by mutableStateOf<CancionMusica?>(null)

    /**
     * «Ir a álbum»: lo llaman todos los menús de una canción (Música, la cola, el mini reproductor y la banda sonora de un juego).
     * Abre la página de su álbum con [c] señalada; si no se sabe cuál es, primero la que lo busca. Si ya se está viendo ese
     * álbum, va a la canción. B regresa a donde se estaba. [conocido]: el álbum, si quien llama ya lo sabe; [afuera]: si se
     * venía de fuera de Música, cómo volver ahí.
     */
    fun irAAlbum(c: CancionMusica, conocido: RefColeccion? = null, afuera: (() -> Unit)? = null) {
        val ref = c.albumId?.let { RefColeccion(TipoColeccion.Album, it, c.album ?: conocido?.titulo ?: "Álbum") } ?: conocido
        val regreso = if (reproduciendo || letras || afuera != null) RegresoMusica(reproduciendo, letras, cola, afuera) else null
        val desde = desdeAhora()
        cerrarEncima()
        reproduciendo = false
        letras = false
        if (ref == null) pila.add(PantallaMusica.BuscandoAlbum(c, desde, regreso)) else ponerAlbum(ref, c, desde, regreso)
    }

    private fun ponerAlbum(ref: RefColeccion, c: CancionMusica, desde: String?, regreso: RegresoMusica?) {
        val a = arriba as? PantallaMusica.Coleccion
        if (regreso == null && a != null && a.ref.tipo == ref.tipo && a.ref.id == ref.id) pila[pila.lastIndex] = a.copy(cancion = c)
        else pila.add(PantallaMusica.Coleccion(ref, desde, c, regreso))
        porSenalar = c
    }

    /** Se halló el álbum que buscaba [p]: su página toma ese lugar (si ya se salió de ahí, no se abre nada). */
    fun albumHallado(p: PantallaMusica.BuscandoAlbum, ref: RefColeccion) {
        if (arriba !== p) return
        pila.removeAt(pila.lastIndex)
        ponerAlbum(ref, p.cancion, p.desde, p.regreso)
    }

    /** Se salió de Música por otro lado: B ya no regresa a lo de fuera. */
    fun olvidarAfuera() {
        for (i in pila.indices) {
            val r = pila[i].regreso?.takeIf { it.afuera != null } ?: continue
            val nuevo = RegresoMusica(r.reproduciendo, r.letras, r.cola)
            pila[i] = when (val p = pila[i]) {
                is PantallaMusica.Coleccion -> p.copy(regreso = nuevo)
                is PantallaMusica.BuscandoAlbum -> p.copy(regreso = nuevo)
                is PantallaMusica.Artista -> p
            }
        }
    }

    private fun desdeAhora(): String = when (val a = arriba) {
        is PantallaMusica.Coleccion -> a.ref.titulo
        is PantallaMusica.BuscandoAlbum -> a.cancion.album ?: a.cancion.titulo
        is PantallaMusica.Artista -> a.nombre
        null -> destino.name
    }

    /** La pantalla de reproducción (con las letras o la cola a un lado en Tarjetas). */
    fun abrirReproduciendo(conLetras: Boolean = false, conCola: Boolean = false) {
        cerrarEncima()
        reproduciendo = true
        letras = conLetras
        cola = conCola
    }

    /**
     * Letras: en Tarjetas se ven junto a la portada en la pantalla de reproducción; en Barra ocupan el contenido. Otra vez
     * las quita.
     */
    fun alternarLetras(estilo: EstiloMusica) {
        cerrarEncima()
        if (estilo == EstiloMusica.Tarjetas) {
            if (reproduciendo && letras) letras = false else { reproduciendo = true; letras = true; cola = false }
        } else {
            reproduciendo = false
            letras = !letras
        }
    }

    /** La cola: en Tarjetas, junto a la portada en la pantalla de reproducción; en Barra, el panel de la derecha. */
    fun alternarCola(estilo: EstiloMusica) {
        cerrarEncima()
        if (estilo == EstiloMusica.Tarjetas) {
            if (reproduciendo && cola) cola = false else { reproduciendo = true; cola = true; letras = false }
        } else if (reproduciendo) { reproduciendo = false; cola = true } else cola = !cola
    }

    /**
     * B: cierra el menú, la ventana, el deslizador que se ajusta, la pantalla de reproducción, las letras o lo de arriba;
     * false si no había nada (quien llama decide: la barra lateral o el menú lateral de AIO).
     */
    fun volver(): Boolean {
        when {
            menu?.submenu == true -> menu = menu?.copy(submenu = false)
            menu != null -> menu = null
            menuCrear -> menuCrear = false
            nombrar != null -> nombrar = null
            buscarLetra != null -> buscarLetra = null
            elegirPlaylist != null -> elegirPlaylist = null
            importar != null -> importar = null
            filtrar != null -> filtrar = null
            ajustando != null -> ajustando = null
            reproduciendo -> { reproduciendo = false; letras = false }
            letras -> letras = false
            pila.isNotEmpty() -> pila.removeAt(pila.lastIndex).regreso?.let { r ->
                reproduciendo = r.reproduciendo
                letras = r.letras
                if (r.reproduciendo) cola = r.cola
                r.afuera?.invoke()
            }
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
        if (!o.enAlbum) add(OpcionMenuMusica.IrAlAlbum)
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
