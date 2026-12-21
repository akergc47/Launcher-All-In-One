package com.aio.capturas

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.aio.cine.PaginaCine
import com.aio.configuracion.GrupoAjustes
import com.aio.configuracion.MarcoConfiguracion
import com.aio.configuracion.NavegacionAjustes
import com.aio.configuracion.NivelAjustes
import com.aio.configuracion.PaginaAjustes

/** Configuración abierta en [p] (con todos los grupos), como la ve quien entra desde el menú lateral. */
@Composable
internal fun MarcoEn(p: PaginaAjustes, nivel: NivelAjustes = NivelAjustes.Paginas, contenido: @Composable () -> Unit) =
    MarcoConfiguracion(remember(p, nivel) { NavegacionAjustes().apply { abrir(p, nivel) } }, GrupoAjustes.entries, pagina = contenido)

/** Configuración › Cine abierta en [p]: el marco que recibe PantallaAjustesCine. */
internal fun marcoCine(p: PaginaCine): @Composable (@Composable () -> Unit, @Composable () -> Unit) -> Unit = { pagina, encima ->
    MarcoConfiguracion(remember(p) { NavegacionAjustes().apply { abrirCine(p) } }, GrupoAjustes.entries, encima = encima, pagina = pagina)
}
