package com.aio.configuracion

import com.aio.cine.FilaBoton
import com.aio.cine.FilaCampo
import com.aio.cine.FilaCineAjuste
import com.aio.cine.FilaElemento
import com.aio.cine.FilaInterruptor
import com.aio.cine.FilaMarca
import com.aio.cine.FilaOpciones
import com.aio.cine.FilaPanel
import com.aio.cine.FilaTexto
import com.aio.cine.FilaVarias
import com.aio.cine.GrupoCineAjustes
import com.aio.ui.AioIconos

/**
 * Lo que sale en el panel de la fila [f], también como filas: las opciones de una lista, la caja para escribir un texto, la
 * pregunta antes de algo que no se deshace, mover y renombrar un elemento, o lo que traiga la fila. Se arma cada vez, así
 * refleja lo que cambia con el panel abierto.
 */
internal fun contenidoDePanel(f: FilaCineAjuste, nav: NavegacionAjustes, panel: PanelAbierto): List<GrupoCineAjustes> {
    fun solo(vararg filas: FilaCineAjuste?) = listOf(GrupoCineAjustes("", filas.filterNotNull()))
    return when (f) {
        is FilaPanel -> f.contenido()
        is FilaOpciones -> listOf(
            GrupoCineAjustes("", f.opciones.mapIndexed { i, o ->
                FilaMarca("op:$i", o, f.detalles.getOrNull(i).orEmpty(), i == f.elegida, unica = true) { f.elegir(i); nav.cerrarPanel() }
            }),
        )
        is FilaVarias -> listOf(
            GrupoCineAjustes("", f.opciones.mapIndexed { i, o -> FilaMarca("op:$i", o, "", i in f.marcadas) { f.marcar(i, i !in f.marcadas) } }),
        )
        is FilaTexto -> {
            val escrito = panel.borrador ?: f.valor
            solo(
                FilaCampo("campo", f.titulo, escrito, f.ejemplo, f.secreto) { panel.borrador = it },
                FilaBoton("guardar", "Guardar", "", "", icono = AioIconos.Palomita) { f.guardar(escrito.trim()); nav.cerrarPanel() },
                FilaBoton("pegar", "Pegar del portapapeles", "", "", icono = AioIconos.Portapapeles) { textoDelPortapapeles()?.let { panel.borrador = it; panel.foco = "guardar" } },
                FilaBoton("vaciar", "Borrar todo", "", "", activa = escrito.isNotEmpty(), icono = AioIconos.Cerrar) { panel.borrador = "" },
            )
        }
        is FilaElemento -> solo(
            FilaInterruptor("mostrar", "Mostrar", "", f.encendido, f.activa, cambiar = f.cambiar),
            f.subir?.let { FilaBoton("subir", "Subir un lugar", "", "", f.activa, hacer = it) },
            f.bajar?.let { FilaBoton("bajar", "Bajar un lugar", "", "", f.activa, hacer = it) },
            f.renombrar?.let { FilaTexto("nombre", "Cambiar el nombre", "", f.titulo, "Nombre", activa = f.activa, guardar = it) },
        )
        // «Cancelar» primero: es lo que queda enfocado
        is FilaBoton -> solo(
            FilaBoton("no", "Cancelar", "", "") { nav.cerrarPanel() },
            FilaBoton("si", f.boton.ifEmpty { f.titulo }, "", "") { nav.cerrarPanel(); f.hacer() },
        )
        else -> emptyList()
    }
}
