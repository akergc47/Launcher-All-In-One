package com.aio.cine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.text.Normalizer

/** Qué se ve de lo encontrado. */
enum class FiltroBuscar(val titulo: String) { Todo("Todo"), Peliculas("Películas"), Series("Series"), Personas("Personas") }

/** Lo elegido en Buscar: qué se ve y los filtros de los resultados. */
class FiltrosBuscar {
    var tipo by mutableStateOf(FiltroBuscar.Todo)
    /** null: todos. */
    var anio by mutableStateOf<Int?>(null)
    var genero by mutableStateOf<String?>(null)
    /** Al menos esta calificación. */
    var minimo by mutableStateOf<Int?>(null)

    /** El renglón de teclas en el que se escribió por última vez: a él regresan X y B. */
    internal var renglonTeclas = FilasBuscar.renglon(FilasBuscar.Letras, 1)

    val hayFiltros: Boolean get() = anio != null || genero != null || minimo != null
    /** Estos dos no vienen al buscar: hay que leerlos de cada título. */
    val piden: Boolean get() = genero != null || minimo != null

    fun quitar() { anio = null; genero = null; minimo = null }

    /** Los de [titulos] que pasan los filtros. De lo que no se sabe (sin año, sin géneros o sin calificación), no pasa. */
    fun aplicar(titulos: List<TituloCine>): List<TituloCine> =
        if (!hayFiltros) titulos
        else titulos.filter { t -> (anio == null || t.anioInicial == anio) && (genero == null || genero in t.generos) && minimo.let { m -> m == null || (t.nota ?: -1f) >= m } }
}

/** El año (en una serie, el de su estreno). */
internal val TituloCine.anioInicial: Int? get() = anio?.trim()?.take(4)?.toIntOrNull()

internal val TituloCine.nota: Float? get() = calificacion?.trim()?.replace(',', '.')?.toFloatOrNull()

private fun sinAcentos(t: String) = Normalizer.normalize(t.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

/**
 * El que más se parece a lo escrito: el que se llama igual, luego el que empieza así y, si no, el primero. Entre los que se llaman
 * igual, el que su catálogo puso más arriba y, si también empatan (una película y una serie), el más nuevo.
 */
internal fun mejorResultado(texto: String, titulos: List<TituloCine>): TituloCine? {
    val q = sinAcentos(texto)
    val lugar = HashMap<Boolean, Int>()
    return titulos.map { t -> t to lugar.merge(t.esSerie, 1, Int::plus)!! }.minWithOrNull(
        compareBy<Pair<TituloCine, Int>> { (t, _) -> sinAcentos(t.nombre).let { n -> if (n == q) 0 else if (n.startsWith(q)) 1 else 2 } }
            .thenBy { it.second }.thenByDescending { it.first.anioInicial ?: 0 },
    )?.first
}

/** Los elementos de un renglón: el primero y dónde queda el centro de cada uno a lo ancho (0 a 1). */
internal data class RenglonChips(val desde: Int, val centros: List<Float>) { val hasta get() = desde + centros.size }

/** Reparte elementos de estos [anchos] en renglones de [total] de ancho. */
internal fun enRenglones(anchos: List<Float>, total: Float, separacion: Float): List<RenglonChips> {
    val r = mutableListOf<RenglonChips>()
    var x = 0f; var desde = 0; var centros = mutableListOf<Float>()
    anchos.forEachIndexed { i, w ->
        if (centros.isNotEmpty() && x + w > total) { r += RenglonChips(desde, centros); desde = i; centros = mutableListOf(); x = 0f }
        centros += (x + w / 2) / total
        x += w + separacion
    }
    if (centros.isNotEmpty()) r += RenglonChips(desde, centros)
    return r
}
