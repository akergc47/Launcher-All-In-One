package com.aio.configuracion

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.entrada.accion
import com.aio.sistema.InicioConWindows
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.ColumnaCss
import com.aio.ui.Texto
import com.aio.ui.texto

/*
 * Sistema y datos (Inicio con Windows, Respaldo) y Acerca de: páginas sin ilustración, con el mismo acomodo que las
 * demás (grupo con título, tarjeta de filas) y solo ajustes y acciones que ya hacen algo.
 */

/** Una nota bajo un grupo: 12 px, #9AA3B5. */
@Composable
internal fun Nota(t: String) = Texto(t, texto(12.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp))

/**
 * Inicio con Windows: abrir AIO al iniciar sesión (clave Run del usuario, sin permisos de administrador).
 * [estado] NoDisponible: no es Windows o AIO no se abrió desde su programa instalado, y entonces no hay interruptor.
 */
@Composable
fun PaginaInicioConWindows(
    estado: InicioConWindows.Estado,
    programa: String?,
    alCambiar: (Boolean) -> Unit = {},
) {
    Grupo("Al iniciar sesión") {
        when (estado) {
            InicioConWindows.Estado.NoDisponible -> FilaAjuste(
                AioIconos.Apagar, "Abrir AIO al iniciar Windows",
                "No se puede activar aquí: solo funciona en Windows y con AIO abierta desde su programa instalado (no desde el código ni desde otra carpeta).",
                linea = true,
            )
            InicioConWindows.Estado.Desactualizado -> FilaAjuste(
                AioIconos.Apagar, "Abrir AIO al iniciar Windows",
                "Estaba activado, pero con otra ubicación de AIO. Toca para corregirlo.", linea = true,
                Modifier.accion("inicioWindows", 12.dp) { alCambiar(true) },
            ) { Interruptor(false) }
            else -> FilaSi(
                "inicioWindows", AioIconos.Apagar, "Abrir AIO al iniciar Windows",
                if (estado == InicioConWindows.Estado.Encendido) "AIO se abre sola cuando entras a tu cuenta" else "Apagado de fábrica",
                estado == InicioConWindows.Estado.Encendido, alCambiar,
            )
        }
    }
    if (estado != InicioConWindows.Estado.NoDisponible && programa != null) {
        Nota("Se guarda en el inicio de tu usuario de Windows (sin pedir permisos de administrador): $programa. Apagarlo lo quita.")
    }
}

/** Lo que dice Respaldo. */
class DatosRespaldo(
    /** Último respaldo de esta sesión («AIO-respaldo-2026-12-15.zip · 142 archivos · 3.2 MB») o lo que falló. */
    val aviso: String?,
    /** Hay un respaldo esperando a que se vuelva a abrir AIO. */
    val importacionPendiente: Boolean,
)

class AccionesRespaldo(
    val alExportar: () -> Unit = {},
    val alImportar: () -> Unit = {},
    val alCancelarImportacion: () -> Unit = {},
)

/**
 * Sistema y datos › Respaldo: guarda y trae toda la carpeta de datos de AIO en un solo archivo.
 */
@Composable
fun PaginaRespaldo(d: DatosRespaldo, a: AccionesRespaldo = AccionesRespaldo()) {
    Grupo("Respaldo") {
        FilaAjuste(
            AioIconos.Descargar, "Guardar un respaldo", "Todos tus ajustes, biblioteca de juegos y de Música en un solo archivo .zip", linea = true,
            Modifier.accion("respaldoExportar", 12.dp, alElegir = a.alExportar),
        ) {
            Texto("Guardar…", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
            AioIcono(AioIconos.i043, AioColores.Apagado, 18.dp)
        }
        FilaAjuste(
            AioIconos.Subir, "Traer un respaldo",
            if (d.importacionPendiente) "Listo: se pone la próxima vez que abras AIO. Toca para cancelarlo." else "Elige un respaldo de AIO. Se pone al volver a abrir AIO; antes se guarda lo que tienes ahora",
            linea = true,
            Modifier.accion("respaldoImportar", 12.dp) { if (d.importacionPendiente) a.alCancelarImportacion() else a.alImportar() },
        ) {
            Texto(if (d.importacionPendiente) "Cancelar" else "Elegir…", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
            AioIcono(AioIconos.i043, AioColores.Apagado, 18.dp)
        }
    }
    if (d.aviso != null) Nota(d.aviso)
    Nota("El respaldo lleva tus claves de servicios: guárdalo como una contraseña. No lleva tus videos de inicio, las portadas bajadas ni la música descargada.")
}

/**
 * Acerca de AIO: la versión y la página del proyecto. El proyecto es público en GitHub pero todavía no publica versiones
 * (no hay «Releases»), así que no se ofrece «Buscar actualizaciones» y se dice.
 */
@Composable
fun PaginaAcercaDe(version: String, enlaceProyecto: String, alAbrirLicencia: () -> Unit = {}, alAbrirProyecto: () -> Unit = {}) {
    Grupo("AIO") {
        FilaAjuste(AioIconos.Info, "Versión instalada", "AIO todavía no revisa versiones nuevas: el proyecto aún no publica versiones que bajar", linea = true) {
            Texto(version, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
        }
        FilaAjuste(
            AioIconos.Enlace, "Página del proyecto", enlaceProyecto, linea = true,
            Modifier.accion("abrirProyecto", 12.dp, alElegir = alAbrirProyecto),
        ) {
            Texto("Abrir", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
            AioIcono(AioIconos.i043, AioColores.Apagado, 18.dp)
        }
        FilaAjuste(
            AioIconos.Info, "Licencia", "AIO se distribuye bajo GPL-3.0", linea = false,
            Modifier.accion("licencia", 12.dp, alElegir = alAbrirLicencia),
        ) {
            Texto("GPL-3.0", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
            AioIcono(AioIconos.i043, AioColores.Apagado, 18.dp)
        }
    }
}
