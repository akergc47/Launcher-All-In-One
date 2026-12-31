package com.aio.cine.franquicias

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aio.cine.FichaCine
import com.aio.cine.MotorCine
import com.aio.cine.TituloCine
import org.json.JSONArray
import org.json.JSONObject

/*
 * La portada «Saga - Rambo» al final de la ficha de una película. Se abre el mapa de su saga (el mismo de Inicio › Mapas de
 * sagas) con esa película marcada como «Esta película» y enfocada.
 *
 * Qué saga: la de la app que tenga esa película (Harry Potter, Matrix, el MCU…), si no una de TMDB ya armada (la lista
 * [MasSagas] o lo buscado) y, si tampoco, la colección que trae la ficha (la fila «Rambo - Colección»), armada aquí mismo
 * con lo que ya viene en la ficha: no pide nada más a internet.
 */

/** Lo que dice la portada y lo que abre. */
@Immutable
internal class SagaDeFicha(
    /** «Rambo». */
    val nombre: String,
    /** «5 películas» (o «12 títulos» si también hay series). */
    val cuenta: String,
    /** «1982 – 2019». */
    val anios: String?,
    val fondo: String?,
    private val pack: FranchisePack,
    /** Armada desde la colección de la ficha: se agrega a las sagas al abrirla. */
    private val nueva: Boolean,
    /** Los ids con los que se reconoce esta película en el camino. */
    val aqui: Set<String>,
) {
    /** El id del mapa que se abre. */
    fun abrir(): String {
        if (nueva) CatalogoFranquicias.agregarBuscada(pack)
        return pack.id
    }
}

internal fun FranchiseNode.esDe(ids: Set<String>): Boolean = ids.isNotEmpty() && this.ids.any { it.lowercase() in ids }

private fun normal(t: String): String = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "").lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

/** La saga de la película de [f], o null si no tiene (o es una serie). */
@Composable
internal fun rememberSagaDeFicha(motor: MotorCine, f: FichaCine): SagaDeFicha? {
    val t = f.titulo
    if (t.esSerie) return null
    LaunchedEffect(motor) { CatalogoFranquicias.empezar(motor) }
    // con la clave de TMDB: su id, para reconocerla entre las películas de una colección (lo de Nuvio ya lo guardó)
    var tmdb by remember(t.id) { mutableStateOf<Int?>(null) }
    LaunchedEffect(t.id) { tmdb = runCatching { motor.idTmdb(t.tipo, t.id) }.getOrNull() }
    val packs = CatalogoFranquicias.todas()
    return remember(t.id, tmdb, packs, f.saga, f.deLaSaga) { sagaDeFicha(t, tmdb, packs.orEmpty(), f.saga, f.deLaSaga) }
}

internal fun sagaDeFicha(t: TituloCine, tmdb: Int?, packs: List<FranchisePack>, coleccion: String?, partes: List<TituloCine>): SagaDeFicha? {
    val ids = buildSet { add(t.id.lowercase()); tmdb?.let { add("tmdb:$it") } }
    fun tiene(p: FranchisePack) = p.nodes.any { !it.tv && it.esDe(ids) }
    val deApp = packs.firstOrNull { it.origen == OrigenSaga.App && tiene(it) } ?: packs.firstOrNull { it.origen != OrigenSaga.App && tiene(it) }
    val pack = deApp ?: armarDeColeccion(coleccion, partes) ?: return null
    val nodos = pack.nodesOf(pack.routes.first())
    if (nodos.size < 2) return null
    // sin id que coincida (sin clave de TMDB): la que se llame igual o, si no, la única de su año
    val aqui = if (nodos.any { it.esDe(ids) }) ids else {
        val anio = t.anio?.take(4)?.toIntOrNull()
        val nombre = normal(t.nombre)
        val misma = nodos.filter { !it.tv && normal(it.title) == nombre }.ifEmpty { nodos.filter { !it.tv && it.year == anio } }
        if (misma.size == 1) ids + misma.first().ids.map { it.lowercase() } else ids
    }
    val anios = nodos.map { it.year }.let { a -> if (a.min() == a.max()) "${a.min()}" else "${a.min()} – ${a.max()}" }
    val primero = nodos.first()
    return SagaDeFicha(
        nombre = pack.name, cuenta = if (nodos.all { !it.tv }) (if (nodos.size == 1) "1 película" else "${nodos.size} películas") else titulos(nodos.size), anios = anios,
        fondo = pack.fondo ?: artOf(primero, "background") ?: partes.firstOrNull()?.fondo ?: t.fondo,
        pack = pack, nueva = deApp == null, aqui = aqui,
    )
}

/** La colección de la ficha («Rambo - Colección» y sus películas, de la más vieja a la más nueva) como saga. */
private fun armarDeColeccion(coleccion: String?, partes: List<TituloCine>): FranchisePack? {
    val nombre = CatalogoFranquicias.nombreDeColeccion(coleccion) ?: return null
    if (partes.size < 2) return null
    val ordenadas = partes.sortedBy { it.anio?.take(4) ?: "9999" }
    val e = JSONObject().put("nombre", nombre).put("poster", "").put("fondo", ordenadas.firstOrNull { !it.fondo.isNullOrBlank() }?.fondo ?: "")
        .put("partes", JSONArray(ordenadas.map { p -> JSONObject().put("id", p.id).put("nombre", p.nombre).put("anio", p.anio ?: "").put("poster", p.poster ?: "").put("fondo", p.fondo ?: "") }))
    val slug = normal(nombre).replace(' ', '-').take(60).ifBlank { "saga" }
    return CatalogoFranquicias.packDeTmdb(e, 0, idPack = "col-$slug")
}
