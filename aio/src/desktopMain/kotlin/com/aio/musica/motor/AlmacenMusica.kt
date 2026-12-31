package com.aio.musica.motor

import com.aio.musica.AjustesMusica
import com.aio.musica.ArtistaRef
import com.aio.musica.CalidadMusica
import com.aio.musica.CancionMusica
import com.aio.musica.EstiloMusica
import com.aio.musica.OrigenCancion
import com.aio.musica.RefColeccion
import com.aio.musica.TipoColeccion
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Lo que AIO sabe de una canción que escuchaste, guardaste o bajaste. */
data class CancionGuardada(
    val cancion: CancionMusica,
    /** El archivo bajado (null: no está descargada). */
    val archivo: String? = null,
    val bytes: Long = 0,
    /** La portada guardada (WebP de 600 px) y la letra (.lrc). */
    val portadaArchivo: String? = null,
    val letraArchivo: String? = null,
    val desfaseMs: Long = 0,
    val reproducciones: Int = 0,
    val ultimaEscucha: Long = 0,
    val descargadaEl: Long = 0,
    /** Lugar donde se quedó (para seguir al volver a abrir AIO). */
    val posicionMs: Long = 0,
    /** La letra de LRCLIB que elegiste a mano para esta canción (su id); siempre se usa esa. */
    val letraManual: Long? = null,
)

/** Una playlist tuya. [enlace]/[servicio]: de dónde se importó (null si la creaste aquí). */
data class PlaylistGuardada(
    val id: String,
    val nombre: String,
    val canciones: List<String>,
    val creada: Long,
    val enlace: String? = null,
    val servicio: String? = null,
)

/** Un álbum, una playlist de internet o un artista guardado en tu biblioteca (o abierto hace poco). */
data class ListaGuardada(val ref: RefColeccion, val titulo: String, val detalle: String, val portada: String?, val fecha: Long)

/** Una canción oída (para el historial y lo más escuchado). */
data class Escucha(val id: String, val fecha: Long)

/** Todo lo que se guarda de Música (en «musica/biblioteca.json» de los datos de AIO). */
data class DatosMusica(
    val canciones: Map<String, CancionGuardada> = emptyMap(),
    /** Me gusta, la más reciente primero. */
    val meGusta: List<String> = emptyList(),
    val playlists: List<PlaylistGuardada> = emptyList(),
    val guardadas: List<ListaGuardada> = emptyList(),
    val historial: List<Escucha> = emptyList(),
    val listasRecientes: List<ListaGuardada> = emptyList(),
    val busquedas: List<String> = emptyList(),
    val ajustes: AjustesMusica = AjustesMusica(),
    /** La cola al cerrar AIO (ids) y cuál sonaba. */
    val ultimaCola: List<String> = emptyList(),
    val ultimoIndice: Int = -1,
)

/**
 * Guarda y lee [DatosMusica] como JSON (escritura atómica: se escribe a un temporal y se cambia). Sin estado de
 * Compose: el motor lo envuelve.
 */
class AlmacenMusica(val carpeta: File) {
    val archivo = File(carpeta, "biblioteca.json")

    fun cargar(): DatosMusica = runCatching {
        if (!archivo.isFile) DatosMusica() else leer(JSONObject(archivo.readText()))
    }.getOrElse {
        // un archivo dañado no se pierde: se aparta y se empieza de nuevo
        runCatching { archivo.copyTo(File(carpeta, "biblioteca.dañada.json"), overwrite = true) }
        DatosMusica()
    }

    @Synchronized
    fun guardar(d: DatosMusica) {
        carpeta.mkdirs()
        val tmp = File(carpeta, "biblioteca.json.tmp")
        tmp.writeText(escribir(d).toString(1))
        Files.move(tmp.toPath(), archivo.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    companion object {
        fun cancionJson(c: CancionMusica): JSONObject = JSONObject().apply {
            put("id", c.id); put("titulo", c.titulo)
            put("artistas", JSONArray(c.artistas.map { a -> JSONObject().put("nombre", a.nombre).put("id", a.id ?: JSONObject.NULL) }))
            c.album?.let { put("album", it) }; c.albumId?.let { put("albumId", it) }
            put("duracion", c.duracionSeg); c.portada?.let { put("portada", it) }
            put("origen", c.origen.name); c.anio?.let { put("anio", it) }; c.genero?.let { put("genero", it) }; c.video?.let { put("video", it) }
        }

        fun cancionDe(o: JSONObject): CancionMusica = CancionMusica(
            id = o.getString("id"), titulo = o.optString("titulo"),
            artistas = o.optJSONArray("artistas")?.let { a ->
                List(a.length()) { i -> a.getJSONObject(i).let { ArtistaRef(it.optString("nombre"), it.optString("id").takeIf { s -> s.isNotEmpty() && s != "null" }) } }
            }.orEmpty(),
            album = o.optString("album").ifEmpty { null }, albumId = o.optString("albumId").ifEmpty { null },
            duracionSeg = o.optInt("duracion"), portada = o.optString("portada").ifEmpty { null },
            origen = runCatching { OrigenCancion.valueOf(o.optString("origen")) }.getOrDefault(OrigenCancion.YouTube),
            anio = o.optString("anio").ifEmpty { null }, genero = o.optString("genero").ifEmpty { null }, video = o.optString("video").ifEmpty { null },
        )

        private fun refJson(r: RefColeccion) = JSONObject().put("tipo", r.tipo.name).put("id", r.id).put("titulo", r.titulo)
        private fun refDe(o: JSONObject) = RefColeccion(
            runCatching { TipoColeccion.valueOf(o.getString("tipo")) }.getOrDefault(TipoColeccion.PlaylistInternet), o.optString("id"), o.optString("titulo"),
        )
        private fun listaJson(l: ListaGuardada) = JSONObject().put("ref", refJson(l.ref)).put("titulo", l.titulo).put("detalle", l.detalle)
            .put("portada", l.portada ?: JSONObject.NULL).put("fecha", l.fecha)
        private fun listaDe(o: JSONObject) = ListaGuardada(refDe(o.getJSONObject("ref")), o.optString("titulo"), o.optString("detalle"),
            o.optString("portada").takeIf { it.isNotEmpty() && it != "null" }, o.optLong("fecha"))

        private fun ajustesJson(a: AjustesMusica) = JSONObject().apply {
            put("calidad", a.calidad.name); put("normalizar", a.normalizar); put("automatica", a.reproduccionAutomatica)
            put("carpeta", a.carpeta); put("mantenerMeGusta", a.mantenerMeGusta); put("borrar60", a.borrarSinEscuchar60)
            put("estilo", a.estilo.name); put("tamanoLetras", a.tamanoLetras); put("traduccion", a.traduccion)
            put("idiomaTraduccion", a.idiomaTraduccion); put("guardarLetras", a.guardarLetras)
            put("carpetasPc", JSONArray(a.carpetasPc)); put("buscarPcAlIniciar", a.buscarPcAlIniciar)
            put("salidaAudio", a.salidaAudio); put("volumen", a.volumen)
        }

        private fun ajustesDe(o: JSONObject?): AjustesMusica {
            val d = AjustesMusica()
            o ?: return d
            return AjustesMusica(
                calidad = runCatching { CalidadMusica.valueOf(o.optString("calidad")) }.getOrDefault(d.calidad),
                normalizar = o.optBoolean("normalizar", d.normalizar),
                reproduccionAutomatica = o.optBoolean("automatica", d.reproduccionAutomatica),
                carpeta = o.optString("carpeta", d.carpeta),
                mantenerMeGusta = o.optBoolean("mantenerMeGusta", d.mantenerMeGusta),
                borrarSinEscuchar60 = o.optBoolean("borrar60", d.borrarSinEscuchar60),
                estilo = runCatching { EstiloMusica.valueOf(o.optString("estilo")) }.getOrDefault(d.estilo),
                tamanoLetras = o.optInt("tamanoLetras", d.tamanoLetras),
                traduccion = o.optBoolean("traduccion", d.traduccion),
                idiomaTraduccion = o.optString("idiomaTraduccion", d.idiomaTraduccion),
                guardarLetras = o.optBoolean("guardarLetras", d.guardarLetras),
                carpetasPc = o.optJSONArray("carpetasPc")?.let { a -> List(a.length()) { a.getString(it) } } ?: d.carpetasPc,
                buscarPcAlIniciar = o.optBoolean("buscarPcAlIniciar", d.buscarPcAlIniciar),
                salidaAudio = o.optString("salidaAudio", d.salidaAudio),
                volumen = o.optInt("volumen", d.volumen),
            )
        }

        fun escribir(d: DatosMusica): JSONObject = JSONObject().apply {
            put("version", 1)
            put("canciones", JSONArray(d.canciones.values.map { g ->
                JSONObject().put("c", cancionJson(g.cancion)).apply {
                    g.archivo?.let { put("archivo", it) }; if (g.bytes > 0) put("bytes", g.bytes)
                    g.portadaArchivo?.let { put("portadaArchivo", it) }; g.letraArchivo?.let { put("letraArchivo", it) }
                    if (g.desfaseMs != 0L) put("desfase", g.desfaseMs)
                    if (g.reproducciones > 0) put("veces", g.reproducciones)
                    if (g.ultimaEscucha > 0) put("ultima", g.ultimaEscucha)
                    if (g.descargadaEl > 0) put("descargada", g.descargadaEl)
                    if (g.posicionMs > 0) put("posicion", g.posicionMs)
                    g.letraManual?.let { put("letraManual", it) }
                }
            }))
            put("meGusta", JSONArray(d.meGusta))
            put("playlists", JSONArray(d.playlists.map { p ->
                JSONObject().put("id", p.id).put("nombre", p.nombre).put("canciones", JSONArray(p.canciones)).put("creada", p.creada)
                    .put("enlace", p.enlace ?: JSONObject.NULL).put("servicio", p.servicio ?: JSONObject.NULL)
            }))
            put("guardadas", JSONArray(d.guardadas.map(::listaJson)))
            put("recientes", JSONArray(d.listasRecientes.map(::listaJson)))
            put("historial", JSONArray(d.historial.map { JSONObject().put("id", it.id).put("f", it.fecha) }))
            put("busquedas", JSONArray(d.busquedas))
            put("ajustes", ajustesJson(d.ajustes))
            put("ultimaCola", JSONArray(d.ultimaCola)); put("ultimoIndice", d.ultimoIndice)
        }

        fun leer(o: JSONObject): DatosMusica {
            fun <T> arr(k: String, f: (JSONObject) -> T): List<T> = o.optJSONArray(k)?.let { a -> List(a.length()) { f(a.getJSONObject(it)) } }.orEmpty()
            fun strs(k: String): List<String> = o.optJSONArray(k)?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty()
            val canciones = arr("canciones") { g ->
                CancionGuardada(
                    cancionDe(g.getJSONObject("c")), g.optString("archivo").ifEmpty { null }, g.optLong("bytes"),
                    g.optString("portadaArchivo").ifEmpty { null }, g.optString("letraArchivo").ifEmpty { null },
                    g.optLong("desfase"), g.optInt("veces"), g.optLong("ultima"), g.optLong("descargada"), g.optLong("posicion"),
                    letraManual = g.optLong("letraManual", 0L).takeIf { it > 0 },
                )
            }.associateBy { it.cancion.id }
            return DatosMusica(
                canciones = canciones,
                meGusta = strs("meGusta"),
                playlists = arr("playlists") { p ->
                    PlaylistGuardada(p.getString("id"), p.optString("nombre"), p.optJSONArray("canciones")?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty(),
                        p.optLong("creada"), p.optString("enlace").takeIf { it.isNotEmpty() && it != "null" }, p.optString("servicio").takeIf { it.isNotEmpty() && it != "null" })
                },
                guardadas = arr("guardadas", ::listaDe),
                listasRecientes = arr("recientes", ::listaDe),
                historial = arr("historial") { Escucha(it.getString("id"), it.optLong("f")) },
                busquedas = strs("busquedas"),
                ajustes = ajustesDe(o.optJSONObject("ajustes")),
                ultimaCola = strs("ultimaCola"),
                ultimoIndice = o.optInt("ultimoIndice", -1),
            )
        }
    }
}
