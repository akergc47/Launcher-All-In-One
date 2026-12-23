package com.aio.configuracion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.aio.actualizar.EstadoActualizacion
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.cine.FilaDato
import com.aio.cine.GrupoCineAjustes
import com.aio.sistema.InicioConWindows

/* Sistema: actualizaciones, inicio con Windows, almacenamiento y respaldo. */

/**
 * Abrir AIO al iniciar sesión (clave Run del usuario, sin permisos de administrador). [estado] null: se está leyendo;
 * NoDisponible: no es Windows o AIO no se abrió desde su programa instalado, y entonces no hay interruptor.
 */
fun apartadoInicioConWindows(estado: InicioConWindows.Estado?, programa: String?, alCambiar: (Boolean) -> Unit = {}): ContenidoPagina {
    val titulo = "Abrir AIO al iniciar Windows"
    val nota = if (estado != null && estado != InicioConWindows.Estado.NoDisponible && programa != null)
        "Se guarda en el inicio de tu usuario de Windows (sin pedir permisos de administrador): $programa. Apagarlo lo quita." else null
    val fila = when (estado) {
        null -> FilaDato("inicioWindows", titulo, "AIO se abre sola cuando entras a tu cuenta.", "Leyendo…")
        InicioConWindows.Estado.NoDisponible -> FilaDato(
            "inicioWindows", titulo,
            "No se puede activar aquí: solo funciona en Windows y con AIO abierta desde su programa instalado (no desde el código ni desde otra carpeta).", "No disponible",
        )
        InicioConWindows.Estado.Desactualizado -> si("inicioWindows", titulo, "Estaba activado, pero con otra ubicación de AIO. Enciéndelo para corregirlo.", false, cambiar = alCambiar)
        else -> si("inicioWindows", titulo, "AIO se abre sola cuando entras a tu cuenta. Viene apagado de fábrica.", estado == InicioConWindows.Estado.Encendido, cambiar = alCambiar)
    }
    return ContenidoPagina(listOf(grupo("Inicio con Windows", fila, nota = nota)))
}

/** Una carpeta de AIO: para qué es, dónde está y cuánto ocupa. */
class CarpetaAio(val titulo: String, val explicacion: String, val ruta: String, val tamano: String)

/** Los límites que se eligen para la caché de imágenes (MB). */
val LimitesCache = listOf(100, 200, 500, 1000, 2000)

/**
 * La carpeta principal del primer inicio, las carpetas de AIO y las imágenes bajadas: su límite y «Borrar imágenes guardadas».
 * [principal]: la carpeta principal (null: AIO usa sus carpetas de siempre); [avisoPrincipal]: lo que pasó al cambiarla.
 * [imagenes]: lo que ocupan ahora («184 MB»).
 */
fun apartadoCarpetas(
    carpetas: List<CarpetaAio>, imagenes: String, limiteMb: Int, borrando: Boolean,
    alAbrir: (Int) -> Unit = {}, alCambiarLimite: (Int) -> Unit = {}, alBorrar: () -> Unit = {},
    principal: String? = null, avisoPrincipal: String? = null, alCambiarPrincipal: () -> Unit = {},
) = ContenidoPagina(
    listOf(
        grupo(
            "Imágenes de internet",
            boton(
                "borrarImagenes", "Borrar imágenes guardadas",
                "Portadas de Descubrir, pósteres de Cine y lo demás que AIO bajó para verse más rápido. Ahora ocupan $imagenes. Se vuelven a bajar conforme las ves; las portadas que elegiste se quedan.",
                if (borrando) "Borrando…" else imagenes, !borrando, confirmar = "Se borran $imagenes de imágenes. Se vuelven a bajar al verlas; las portadas que elegiste se quedan.", hacer = alBorrar,
            ),
            uno("limiteCache", "Cuánto pueden ocupar", "Al pasarlo, AIO borra las que llevas más tiempo sin ver.", LimitesCache, limiteMb, { if (it >= 1000) "${it / 1000} GB" else "$it MB" }, elegir = alCambiarLimite),
        ),
        grupo(
            "Carpetas",
            boton(
                "carpetaPrincipal", "Carpeta principal",
                avisoPrincipal ?: ((principal ?: "Sin elegir: AIO usa sus carpetas de siempre") + ". Ahí van los juegos que bajas, los videos de inicio, la música y los respaldos."),
                "Cambiar…", hacer = alCambiarPrincipal,
            ),
            com.aio.cine.FilaPanel("carpetas", "Abrir las carpetas de AIO", "Dónde guarda AIO cada cosa y cuánto ocupa.", "Ver") {
                listOf(GrupoCineAjustes("", carpetas.mapIndexed { i, c -> boton("carpeta:$i", c.titulo, "${c.explicacion}. ${c.ruta}", "${c.tamano} · Abrir") { alAbrir(i) } }))
            },
        ),
    ),
)

/** Actualizaciones: en qué va, buscar o poner la nueva, y si AIO lo hace sola. [version]: la de este AIO. */
fun apartadoActualizaciones(
    e: EstadoActualizacion, version: String, notas: List<String>, sola: Boolean,
    alBuscar: () -> Unit = {}, alActualizar: () -> Unit = {}, alCancelar: () -> Unit = {}, alCambiarSola: (Boolean) -> Unit = {},
): ContenidoPagina {
    // los paquetes chicos se dicen con un decimal
    fun megas(b: Long) = (b / 1_048_576.0).let { if (it < 10) "${String.format(java.util.Locale.ROOT, "%.1f", it)} MB" else "${Math.round(it)} MB" }
    val quePasa = "Se descarga, se instala encima y AIO se abre sola; tus datos no se tocan. Si Windows pide permiso, elige Sí."
    val trae = notas.firstOrNull()?.let { "Trae: ${notas.joinToString(" · ")}." }.orEmpty()
    val fila: com.aio.cine.FilaCineAjuste = when (e) {
        is EstadoActualizacion.NoDisponible -> FilaDato("actualizar", "Actualizar AIO", e.motivo, "No disponible aquí")
        EstadoActualizacion.SinRevisar -> boton("actualizar", "Actualizar AIO", "Todavía no se busca una versión nueva.", "Buscar ahora", hacer = alBuscar)
        EstadoActualizacion.Buscando -> boton("actualizar", "Buscando actualizaciones…", "Se pregunta en GitHub, en el repositorio de AIO.", "Buscando…", false) {}
        EstadoActualizacion.AlDia -> boton("actualizar", "Estás al día", "Tienes la última versión publicada.", "Buscar ahora", hacer = alBuscar)
        is EstadoActualizacion.Hay -> boton("actualizar", "Hay una actualización", "Compilación ${e.nueva.numero}, ${megas(e.bytes)}. $quePasa $trae".trim(), "Actualizar", hacer = alActualizar)
        is EstadoActualizacion.Descargando -> boton("actualizar", "Descargando · ${(e.parte * 100).toInt()} %", "${megas(e.van)} de ${megas(e.total)}. Puedes seguir usando AIO.", "Cancelar", hacer = alCancelar)
        is EstadoActualizacion.Preparando -> boton("actualizar", "Preparando la actualización…", "Se comprueba que llegó completa y que es la publicada.", "Un momento…", false) {}
        is EstadoActualizacion.Lista -> boton("actualizar", "Hay una actualización", "La compilación ${e.numero} ya se descargó. AIO se cierra, se instala encima y se abre sola; tus datos no se tocan. Si Windows pide permiso, elige Sí. $trae".trim(), "Actualizar", hacer = alActualizar)
        EstadoActualizacion.Reiniciando -> boton("actualizar", "Actualizando AIO…", "Se cierra y se vuelve a abrir en un momento. Si Windows pide permiso, elige Sí.", "Un momento…", false) {}
        is EstadoActualizacion.Fallo -> boton("actualizar", "No se pudo actualizar", e.mensaje, "Intentar otra vez", hacer = alBuscar)
    }
    return ContenidoPagina(
        listOf(
            grupo(
                "Actualizaciones", fila,
                if (e !is EstadoActualizacion.NoDisponible) si("actualizarSola", "Buscar actualizaciones automáticamente", "Al abrir AIO y cada seis horas; la descarga sola y te avisa para ponerla.", sola, cambiar = alCambiarSola) else null,
                FilaDato("version", "Versión de este AIO", "La que está abierta ahora.", version),
                nota = "Las versiones salen solo de github.com/akergc47/Launcher-All-In-One. Lo descargado se comprueba antes de usarse.",
            ),
        ),
        vistas = mapOf("actualizar" to { _ -> VistaActualizacion(e) }),
    )
}

/** Un ícono con el estado y, mientras descarga, su barra. */
@Composable
private fun VistaActualizacion(e: EstadoActualizacion) {
    val color = when (e) {
        EstadoActualizacion.AlDia -> AioColores.Verde
        is EstadoActualizacion.Fallo -> AioColores.Naranja
        else -> ColoresAjustes.acento
    }
    val icono = when (e) {
        EstadoActualizacion.AlDia -> AioIconos.Palomita
        is EstadoActualizacion.Fallo, is EstadoActualizacion.NoDisponible -> AioIconos.Info
        is EstadoActualizacion.Hay, is EstadoActualizacion.Descargando -> AioIconos.Descargar
        else -> AioIconos.Reloj
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 40.n), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.n)) {
        AioIcono(icono, color, 64.n)
        if (e is EstadoActualizacion.Descargando) Box(Modifier.fillMaxWidth().height(12.n).clip(CircleShape).background(ColoresAjustes.Riel)) {
            Box(Modifier.fillMaxWidth(e.parte).fillMaxHeight().clip(CircleShape).background(color))
        }
    }
}

/** Lo que dice Respaldo. */
class DatosRespaldo(
    /** Último respaldo de esta sesión («AIO-respaldo-2026-12-15.zip · 142 archivos · 3.2 MB») o lo que falló. */
    val aviso: String?,
    /** Hay un respaldo esperando a que se vuelva a abrir AIO. */
    val importacionPendiente: Boolean,
)

class AccionesRespaldo(val alExportar: () -> Unit = {}, val alImportar: () -> Unit = {}, val alCancelarImportacion: () -> Unit = {})

/** Guarda y trae toda la carpeta de datos de AIO en un solo archivo. */
fun apartadoRespaldo(d: DatosRespaldo, a: AccionesRespaldo = AccionesRespaldo()) = ContenidoPagina(
    listOf(
        grupo(
            "Respaldo",
            boton("respaldoExportar", "Guardar un respaldo", "Todos tus ajustes, biblioteca de juegos y de Música en un solo archivo .zip.", "Guardar…", hacer = a.alExportar),
            boton(
                "respaldoImportar", "Traer un respaldo",
                if (d.importacionPendiente) "Listo: se pone la próxima vez que abras AIO. Elígelo para cancelarlo." else "Elige un respaldo de AIO. Se pone al volver a abrir AIO; antes se guarda lo que tienes ahora.",
                if (d.importacionPendiente) "Cancelar" else "Elegir…",
            ) { if (d.importacionPendiente) a.alCancelarImportacion() else a.alImportar() },
            d.aviso?.let { FilaDato("respaldoAviso", "Último respaldo", it) },
            nota = "El respaldo lleva tus claves de servicios: guárdalo como una contraseña. No lleva tus videos de inicio, las portadas bajadas ni la música descargada.",
        ),
    ),
)
