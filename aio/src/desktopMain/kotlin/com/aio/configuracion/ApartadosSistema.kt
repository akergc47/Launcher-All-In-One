package com.aio.configuracion

import com.aio.cine.FilaDato
import com.aio.cine.GrupoCineAjustes
import com.aio.sistema.InicioConWindows

/* Sistema: inicio con Windows, carpetas y espacio, y respaldo. */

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
 * La carpeta principal del primer inicio, dónde guarda AIO lo suyo y la caché de portadas, con su límite y «Liberar espacio».
 * [principal]: la carpeta principal (null: AIO usa sus carpetas de siempre); [avisoPrincipal]: lo que pasó al cambiarla.
 */
fun apartadoCarpetas(
    carpetas: List<CarpetaAio>, cache: String, limiteMb: Int, liberando: Boolean,
    alAbrir: (Int) -> Unit = {}, alCambiarLimite: (Int) -> Unit = {}, alLiberar: () -> Unit = {},
    principal: String? = null, avisoPrincipal: String? = null, alCambiarPrincipal: () -> Unit = {},
) = ContenidoPagina(
    listOf(
        GrupoCineAjustes(
            "Carpetas",
            listOf(
                boton(
                    "carpetaPrincipal", "Carpeta principal",
                    avisoPrincipal ?: ((principal ?: "Sin elegir: AIO usa sus carpetas de siempre") + ". Ahí van los juegos que bajas, los videos de inicio, la música y los respaldos."),
                    "Cambiar…", hacer = alCambiarPrincipal,
                ),
            ) + carpetas.mapIndexed { i, c -> boton("carpeta:$i", "Carpeta: ${c.titulo.replaceFirstChar(Char::lowercase)}", "${c.explicacion}. ${c.ruta}", "${c.tamano} · Abrir") { alAbrir(i) } },
        ),
        grupo(
            "Caché de portadas",
            uno("limiteCache", "Límite de la caché de portadas", "Al pasarlo, AIO borra las imágenes bajadas más viejas (se vuelven a bajar al verlas).", LimitesCache, limiteMb, { if (it >= 1000) "${it / 1000} GB" else "$it MB" }, elegir = alCambiarLimite),
            boton("liberarCache", "Liberar espacio de portadas", "Borra las imágenes bajadas de Steam y SteamGridDB; tus portadas elegidas se quedan. Ahora ocupan $cache.", if (liberando) "Liberando…" else "Liberar", !liberando, hacer = alLiberar),
        ),
    ),
)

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
