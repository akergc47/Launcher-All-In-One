package com.aio.cine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/*
 * Configuración › Cine › Catálogos y Complementos: arma sus filas con lo que da el motor, sin saber de Nuvio. Los catálogos se ven
 * por complemento (con sus carpetas) o en el orden del Inicio; en las dos se levantan y se mueven.
 */

/** Un catálogo que puede ser una fila del Inicio, en el orden del Inicio. */
data class CatalogoCine(
    val clave: String,
    /** Como se lee en el Inicio. */
    val titulo: String,
    /** «movie», «series»… (vacío en las colecciones). */
    val tipo: String = "",
    /** Su complemento: identidad y nombre. */
    val origen: String,
    val nombreOrigen: String,
    /** La carpeta de su complemento (null: suelto) y cómo se llama dentro, sin repetirla (vacío: basta con el tipo). */
    val carpeta: String? = null,
    val enCarpeta: String = titulo,
    val activo: Boolean = true,
    /** El usuario le puso otro nombre: se ve ese en todos lados. */
    val renombrado: Boolean = false,
    /** Fijado arriba del Inicio: no se mueve. */
    val fijo: Boolean = false,
    /** Si es una colección, sus carpetas. */
    val carpetas: List<CarpetaCatalogoCine> = emptyList(),
)

data class CarpetaCatalogoCine(val id: String, val titulo: String, val visible: Boolean)

/** Un complemento instalado, aunque no tenga nada que mostrar. [aviso]: por qué no salen sus catálogos. [fuera]: los que no pueden ir al Inicio. */
data class OrigenCatalogos(val clave: String, val nombre: String, val aviso: String? = null, val fuera: Int = 0, /** [aviso] en una o dos palabras. */ val estado: String? = null)

interface AccionesCatalogos {
    fun activar(claves: Set<String>, activo: Boolean)
    /** Todas las claves en su orden nuevo. */
    fun ordenar(claves: List<String>)
    fun renombrar(clave: String, nombre: String)
    fun verCarpeta(clave: String, carpeta: String, visible: Boolean)
}

/** Cómo se están viendo los catálogos (dura mientras AIO está abierta). */
class EstadoCatalogos {
    var porComplemento by mutableStateOf(true)
    private val abiertas = mutableStateMapOf<String, Boolean>()
    fun abierta(clave: String, deFabrica: Boolean) = abiertas[clave] ?: deFabrica
    fun abrir(clave: String, si: Boolean) { abiertas[clave] = si }
}

/** Las claves de las colecciones van en este origen. */
const val OrigenColecciones = "colecciones"

/**
 * Mueve el bloque [desde] de [hermanos] al lugar [hasta] dentro de [orden] (todas las claves). Lo que no es del bloque conserva su
 * orden: el bloque se pone justo antes del hermano que ahora le sigue.
 */
internal fun moverBloque(orden: List<String>, hermanos: List<List<String>>, desde: Int, hasta: Int): List<String> {
    val mios = hermanos[desde].toSet()
    val otros = hermanos.filterIndexed { i, _ -> i != desde }
    if (otros.isEmpty()) return orden
    val sin = orden.filter { it !in mios }
    val sigue = otros.getOrNull(hasta)
    val en = if (sigue != null) sin.indexOfFirst { it in sigue } else sin.indexOfLast { it in otros.last() } + 1
    return sin.take(en) + orden.filter { it in mios } + sin.drop(en)
}

/** Las activas primero, sin cambiar el orden entre ellas ni entre las demás. */
internal fun activasArriba(catalogos: List<CatalogoCine>): List<String> = catalogos.sortedByDescending { it.activo }.map { it.clave }

fun gruposDeCatalogos(catalogos: List<CatalogoCine>, origenes: List<OrigenCatalogos>, estado: EstadoCatalogos, a: AccionesCatalogos): List<GrupoCineAjustes> {
    val todas = catalogos.map { it.clave }
    val activas = catalogos.count { it.activo }
    val controles = GrupoCineAjustes(
        "Todos",
        listOf(
            FilaOpciones("vista", "Cómo verlos", "Por complemento, con sus carpetas, o todos seguidos como salen en el Inicio", listOf("Por complemento", "En el orden del Inicio"), if (estado.porComplemento) 0 else 1) { estado.porComplemento = it == 0 },
            FilaBoton("todos:si", "Activar todos", "$activas de ${todas.size} están en el Inicio. Con muchos, el Inicio tarda más en llenarse", "Activar", activa = activas < todas.size) { a.activar(todas.toSet(), true) },
            FilaBoton("todos:no", "Desactivar todos", "El Inicio se queda sin filas de catálogos", "Desactivar", activa = activas > 0) { a.activar(todas.toSet(), false) },
            FilaBoton("arriba", "Activas arriba", "Pone primero las que están activas, sin cambiar el orden entre ellas", "Ordenar", activa = activasArriba(catalogos) != todas) { a.ordenar(activasArriba(catalogos)) },
        ),
    )
    if (catalogos.isEmpty() && origenes.isEmpty()) return listOf(GrupoCineAjustes("Catálogos", listOf(FilaDato("nada", "Aún no hay catálogos", "Instala un complemento en Configuración › Cine › Complementos."))))
    val lista = if (estado.porComplemento) porComplemento(catalogos, origenes, estado, a) else enOrden(catalogos, a)
    return listOf(controles, GrupoCineAjustes("Catálogos", lista, "A o un clic enciende o apaga. Para mover: arrastra con el mouse, mantén A y usa ↑ ↓, o Alt con ↑ ↓ en el teclado."))
}

private fun fila(c: CatalogoCine, titulo: String, explicacion: String, nivel: Int, bloque: String?, a: AccionesCatalogos, lugar: Int, total: Int, mover: (Int) -> Unit) = FilaElemento(
    "cat:${c.clave}", titulo, explicacion, c.activo, cambiar = { a.activar(setOf(c.clave), it) },
    subir = if (bloque != null && lugar > 0) ({ mover(lugar - 1) }) else null,
    bajar = if (bloque != null && lugar < total - 1) ({ mover(lugar + 1) }) else null,
    renombrar = { a.renombrar(c.clave, it) }, nivel = nivel, bloque = bloque, alSoltar = if (bloque != null) mover else null,
)

private fun enOrden(catalogos: List<CatalogoCine>, a: AccionesCatalogos): List<FilaCineAjuste> {
    val orden = catalogos.map { it.clave }
    val sueltos = catalogos.filter { !it.fijo }
    val bloques = sueltos.map { listOf(it.clave) }
    return catalogos.map { c ->
        val i = sueltos.indexOf(c)
        fila(c, c.titulo, listOfNotNull(c.nombreOrigen, c.carpeta, "fijada arriba".takeIf { c.fijo }).joinToString(" › "), 0, if (c.fijo) null else "orden", a, i, sueltos.size) { a.ordenar(moverBloque(orden, bloques, i, it)) }
    }
}

private fun porComplemento(catalogos: List<CatalogoCine>, origenes: List<OrigenCatalogos>, estado: EstadoCatalogos, a: AccionesCatalogos): List<FilaCineAjuste> = buildList {
    val orden = catalogos.map { it.clave }
    val deOrigen = catalogos.groupBy { it.origen }
    val bloques = deOrigen.values.map { l -> l.map { it.clave } }
    deOrigen.entries.forEachIndexed { i, (origen, suyos) ->
        val info = origenes.firstOrNull { it.clave == origen }
        val abierto = estado.abierta(origen, true)
        fun mover(h: Int) = a.ordenar(moverBloque(orden, bloques, i, h))
        add(
            carpeta(
                "comp:$origen", suyos.first().nombreOrigen,
                info?.fuera?.takeIf { it > 0 }?.let { "$it más solo ${if (it == 1) "sirve" else "sirven"} para buscar o para otra función" }.orEmpty(),
                suyos, 0, "complementos", i, bloques.size, abierto, { estado.abrir(origen, it) }, a, ::mover,
            ),
        )
        if (!abierto) return@forEachIndexed
        // carpetas y catálogos sueltos, en el orden en que sale lo primero de cada uno
        val hijos = suyos.groupBy { it.carpeta ?: "suelto ${it.clave}" }.values.toList()
        val clavesHijos = hijos.map { l -> l.map { it.clave } }
        hijos.forEachIndexed { j, dentro ->
            fun moverHijo(h: Int) = a.ordenar(moverBloque(orden, clavesHijos, j, h))
            val bloque = "en $origen"
            val nombre = dentro.first().carpeta
            if (nombre == null) {
                val c = dentro.single()
                if (c.carpetas.isEmpty()) add(fila(c, c.titulo, "", 1, bloque.takeIf { !c.fijo }, a, j, hijos.size, ::moverHijo))
                else coleccion(c, bloque.takeIf { !c.fijo }, j, hijos.size, estado, a, ::moverHijo)
                return@forEachIndexed
            }
            val clave = "$origen/$nombre"
            val abierta = estado.abierta(clave, false)
            add(carpeta("carp:$clave", nombre, "", dentro, 1, bloque, j, hijos.size, abierta, { estado.abrir(clave, it) }, a, ::moverHijo))
            if (abierta) dentro.forEachIndexed { k, c ->
                val titulo = if (c.renombrado) c.titulo else listOf(c.enCarpeta, nombreTipo(c.tipo)).filter { it.isNotEmpty() }.joinToString(" · ")
                add(fila(c, titulo, "", 2, "en $clave", a, k, dentro.size) { h -> a.ordenar(moverBloque(orden, dentro.map { listOf(it.clave) }, k, h)) })
            }
        }
    }
    // los que tienen catálogos que no salen: se dice por qué (los que solo dan fuentes o subtítulos no estorban aquí)
    origenes.filter { it.clave !in deOrigen && (it.aviso != null || it.fuera > 0) }.forEach { o ->
        add(FilaDato("sin:${o.clave}", o.nombre, o.aviso ?: "Sus catálogos solo sirven para buscar o para otra función", o.estado ?: "Solo para buscar"))
    }
}

private fun carpeta(
    clave: String, titulo: String, explicacion: String, dentro: List<CatalogoCine>, nivel: Int, bloque: String, lugar: Int, total: Int,
    abierta: Boolean, abrir: (Boolean) -> Unit, a: AccionesCatalogos, mover: (Int) -> Unit,
): FilaElemento {
    val activos = dentro.count { it.activo }
    return FilaElemento(
        clave, titulo, explicacion, activos == dentro.size, cambiar = { a.activar(dentro.map { it.clave }.toSet(), it) },
        subir = if (lugar > 0) ({ mover(lugar - 1) }) else null, bajar = if (lugar < total - 1) ({ mover(lugar + 1) }) else null,
        parcial = activos in 1 until dentro.size, valor = "$activos de ${dentro.size}", nivel = nivel, bloque = bloque, alSoltar = mover, abierta = abierta, abrir = abrir,
    )
}

/** Una colección: una sola fila del Inicio con carpetas que se muestran o se esconden. */
private fun MutableList<FilaCineAjuste>.coleccion(c: CatalogoCine, bloque: String?, lugar: Int, total: Int, estado: EstadoCatalogos, a: AccionesCatalogos, mover: (Int) -> Unit) {
    val abierta = estado.abierta(c.clave, false)
    val visibles = c.carpetas.count { it.visible }
    add(
        fila(c, c.titulo, if (c.fijo) "Fijada arriba del Inicio" else "Una fila del Inicio con sus carpetas", 1, bloque, a, lugar, total, mover)
            .copy(valor = "$visibles de ${c.carpetas.size} carpetas", abierta = abierta, abrir = { estado.abrir(c.clave, it) }),
    )
    if (abierta) c.carpetas.forEach { f -> add(FilaElemento("col:${c.clave}/${f.id}", f.titulo, "", f.visible, activa = c.activo, cambiar = { a.verCarpeta(c.clave, f.id, it) }, nivel = 2)) }
}

/** Los complementos instalados, para ordenarlos y encenderlos sin salir de Configuración. */
fun grupoDeComplementos(complementos: List<ComplementoCine>, motor: MotorCine): GrupoCineAjustes = GrupoCineAjustes(
    "Complementos instalados",
    if (complementos.isEmpty()) listOf(FilaDato("nada", "No tienes complementos", "Instálalos en «Instalar complementos y plugins»."))
    else complementos.mapIndexed { i, c ->
        FilaElemento(
            "inst:${c.url}", c.nombre,
            c.error ?: listOfNotNull(
                c.version?.let { "Versión $it" }, if (c.catalogos > 0) "${c.catalogos} catálogo${if (c.catalogos == 1) "" else "s"}" else null,
                c.recursos.filter { it != "Catálogos" }.joinToString(", ").ifEmpty { null }, "Actualizando…".takeIf { c.actualizando },
            ).joinToString(" · "),
            c.activo, cambiar = { motor.activarComplemento(c.url, it) },
            subir = if (i > 0) ({ motor.moverComplemento(i, i - 1) }) else null,
            bajar = if (i < complementos.lastIndex) ({ motor.moverComplemento(i, i + 1) }) else null,
            bloque = "instalados", alSoltar = { motor.moverComplemento(i, it) },
            extras = listOfNotNull(
                FilaBoton("actualizar", "Actualizar", "Vuelve a leer su manifiesto", "") { motor.actualizarComplemento(c.url) },
                if (c.configurable) FilaBoton("configurar", "Abrir su página de configuración", "", "") { motor.paginaConfiguracion(c.url) } else null,
                FilaBoton("quitar", "Quitar el complemento", "", "Quitar", confirmar = "Se quita ${c.nombre} y sus catálogos dejan de salir.") { motor.quitarComplemento(c.url) },
            ),
        )
    },
    "El de más arriba tiene prioridad: es el primero al que se le piden los datos de un título y el primero en Fuentes y en Buscar. Para mover: arrastra con el mouse, mantén A y usa ↑ ↓, o Alt con ↑ ↓ en el teclado.",
)
