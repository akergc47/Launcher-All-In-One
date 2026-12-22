package com.aio.capturas

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import com.aio.configuracion.ContenidoPagina
import com.aio.configuracion.NavegacionAjustes
import com.aio.configuracion.PantallaAjustes

/**
 * Configuración con solo [paginas] (apartado → sus filas), abierta en la primera, con [ajuste] enfocado y, si [panel], su panel
 * abierto: para ver un apartado con los datos que se quieran.
 */
@Composable
internal fun MarcoEn(paginas: Map<out Any, ContenidoPagina>, ajuste: String? = null, panel: Boolean = false) {
    val nav = remember {
        NavegacionAjustes().apply {
            paginas.forEach { (p, c) -> publicar(p, c) }
            when (val p = paginas.keys.first()) {
                is com.aio.cine.PaginaCine -> abrirCine(p, ajuste)
                else -> abrir(p as com.aio.configuracion.PaginaAjustes, ajuste = ajuste)
            }
            resaltado = null
            if (panel) abrirPanel()
        }
    }
    SideEffect { paginas.forEach { (p, c) -> nav.publicar(p, c) } }
    PantallaAjustes(nav)
}

@Composable
internal fun MarcoEn(pagina: Any, contenido: ContenidoPagina, ajuste: String? = null, panel: Boolean = false) = MarcoEn(mapOf(pagina to contenido), ajuste, panel)
