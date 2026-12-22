package com.aio.configuracion

import com.aio.cine.FilaBoton
import com.aio.cine.FilaCineAjuste
import com.aio.cine.FilaInterruptor
import com.aio.cine.FilaOpciones
import com.aio.cine.GrupoCineAjustes

/* Ayudas cortas para armar las filas de un apartado. */

internal fun grupo(titulo: String, vararg filas: FilaCineAjuste?, nota: String? = null) = GrupoCineAjustes(titulo, filas.filterNotNull(), nota)

internal fun si(clave: String, titulo: String, explicacion: String, valor: Boolean, activa: Boolean = true, cambiar: (Boolean) -> Unit) =
    FilaInterruptor(clave, titulo, explicacion, valor, activa, cambiar = cambiar)

internal fun <T> uno(
    clave: String, titulo: String, explicacion: String, opciones: List<T>, actual: T, nombre: (T) -> String,
    activa: Boolean = true, detalle: ((T) -> String)? = null, elegir: (T) -> Unit,
) = FilaOpciones(clave, titulo, explicacion, opciones.map(nombre), opciones.indexOf(actual), activa, detalles = detalle?.let { d -> opciones.map(d) }.orEmpty()) { elegir(opciones[it]) }

internal fun boton(clave: String, titulo: String, explicacion: String, texto: String, activa: Boolean = true, confirmar: String? = null, hacer: () -> Unit) =
    FilaBoton(clave, titulo, explicacion, texto, activa, confirmar = confirmar, hacer = hacer)
