package com.aio.configuracion

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aio.app.FormatoHora
import com.aio.entrada.accion
import com.aio.sistema.InicioConWindows
import com.aio.ui.AioColores
import com.aio.ui.AioIcono
import com.aio.ui.AioIconos
import com.aio.ui.ColumnaCss
import com.aio.ui.Texto
import com.aio.ui.texto

/*
 * Configuración › General: las páginas que no tienen ilustración (Idioma y región, Inicio con Windows, Rendimiento y
 * ahorro, Actualizaciones y respaldo). Mismo acomodo que las demás páginas de ajustes (grupo con título, tarjeta de
 * filas) y solo ajustes y acciones que ya hacen algo.
 */

/** Una nota bajo un grupo: 12 px, #9AA3B5. */
@Composable
private fun Nota(t: String) = Texto(t, texto(12.sp, color = AioColores.Apagado), Modifier.padding(start = 4.dp))

/**
 * Idioma y región. AIO está en español de México y no tiene otros idiomas (se dice así, sin un selector que no cambia
 * nada); lo que sí se cambia es cómo se escribe la hora de la barra de arriba.
 */
@Composable
fun PaginaIdiomaRegion(
    formato: FormatoHora,
    horaAhora: String,
    /** El idioma de la traducción de letras de Música (null: no hay Música y no se muestra la fila). */
    idiomaLetras: String?,
    alCambiarFormato: () -> Unit = {},
    alAbrirLetras: () -> Unit = {},
) {
    Grupo("Idioma") {
        FilaAjuste(AioIconos.Navegador, "Idioma de AIO", "Todo AIO está en español. Por ahora no hay otros idiomas.", linea = true) {
            Texto("Español (México)", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
        }
        if (idiomaLetras != null) FilaValor("idiomaLetras", AioIconos.Microfono, "Traducción de letras", "El idioma al que Música traduce las letras (se cambia en Música › Letras)", idiomaLetras, alAbrirLetras)
    }
    Grupo("Región") {
        FilaAjuste(AioIconos.Tienda, "Precios y tiendas", "Los precios de Descubrir se muestran en pesos mexicanos (MXN) y los juegos gratis de Epic son los de México", linea = true) {
            Texto("México · MXN", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
        }
    }
    Grupo("Hora") {
        FilaValor(
            "formatoHora", AioIconos.Reloj, "Formato de hora", "La hora de la barra de arriba. Ahora se ve «$horaAhora»",
            formato.titulo, alCambiarFormato,
        )
    }
}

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

/** Lo que cambia Rendimiento y ahorro. */
class DatosRendimiento(
    val solidoSinCargador: Boolean,
    val pausarEfectoEnJuego: Boolean,
    val reducirSinCargador: Boolean,
    val transiciones: String,
    val minimizarAlJugar: Boolean,
    val volverAlSalir: Boolean,
    val prioridadBaja: Boolean,
)

class AccionesRendimiento(
    val alCambiarSolido: (Boolean) -> Unit = {},
    val alCambiarPausarEfecto: (Boolean) -> Unit = {},
    val alCambiarReducir: (Boolean) -> Unit = {},
    val alCambiarTransiciones: () -> Unit = {},
    val alCambiarMinimizar: (Boolean) -> Unit = {},
    val alCambiarVolver: (Boolean) -> Unit = {},
    val alCambiarPrioridad: (Boolean) -> Unit = {},
)

/** Rendimiento y ahorro: lo de AIO que gasta procesador, gráfica o batería, junto (son los mismos ajustes de otras páginas). */
@Composable
fun PaginaRendimientoAhorro(d: DatosRendimiento, a: AccionesRendimiento = AccionesRendimiento()) {
    Grupo("Mientras juegas") {
        FilaSi("minimizar", AioIconos.Menos, "Minimizar AIO", "Deja el procesador y la tarjeta de video al juego", d.minimizarAlJugar, a.alCambiarMinimizar)
        FilaSi("volver", AioIconos.Inicio, "Volver a AIO al cerrar el juego", "Cuando ya no queda ningún juego abierto", d.volverAlSalir, a.alCambiarVolver)
        FilaSi("pausarEfecto", AioIconos.Procesador, "Pausar el efecto mientras juegas", "No gasta nada dentro de los juegos", d.pausarEfectoEnJuego, a.alCambiarPausarEfecto)
        FilaSi("prioridadBaja", AioIconos.Velocimetro, "Prioridad baja de AIO", "Mientras hay un juego abierto, Windows le da el procesador primero al juego", d.prioridadBaja, a.alCambiarPrioridad)
    }
    Grupo("Sin cargador y animaciones") {
        FilaSi("solido", AioIconos.Rayo, "Usar «Sólido» cuando la PC esté sin cargador", "Ahorra batería y gráfica", d.solidoSinCargador, a.alCambiarSolido)
        FilaSi("reducir", AioIconos.i020, "Reducir animaciones sin cargador", "Ahorra batería y procesador", d.reducirSinCargador, a.alCambiarReducir)
        FilaValor("transiciones", AioIconos.i056, "Transiciones entre páginas", "Completas, sencillas o ninguna", d.transiciones, a.alCambiarTransiciones)
    }
}

/** Lo que dice Actualizaciones y respaldo. */
class DatosRespaldo(
    val version: String,
    /** Último respaldo de esta sesión («AIO-respaldo-2026-12-15.zip · 142 archivos · 3.2 MB») o lo que falló. */
    val aviso: String?,
    /** Hay un respaldo esperando a que se vuelva a abrir AIO. */
    val importacionPendiente: Boolean,
    val enlaceProyecto: String,
)

class AccionesRespaldo(
    val alExportar: () -> Unit = {},
    val alImportar: () -> Unit = {},
    val alCancelarImportacion: () -> Unit = {},
    val alAbrirProyecto: () -> Unit = {},
)

/**
 * Actualizaciones y respaldo. El proyecto de AIO es público en GitHub pero todavía no publica versiones (no hay
 * «Releases»), así que no hay nada que consultar: no se ofrece «Buscar actualizaciones» y se dice. El respaldo guarda
 * y trae toda la carpeta de datos de AIO en un solo archivo.
 */
@Composable
fun PaginaActualizacionesRespaldo(d: DatosRespaldo, a: AccionesRespaldo = AccionesRespaldo()) {
    Grupo("Actualizaciones") {
        FilaAjuste(AioIconos.Info, "Versión instalada", "AIO todavía no revisa versiones nuevas: el proyecto aún no publica versiones que bajar", linea = true) {
            Texto(d.version, texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
        }
        FilaAjuste(
            AioIconos.Enlace, "Página del proyecto", d.enlaceProyecto, linea = true,
            Modifier.accion("abrirProyecto", 12.dp, alElegir = a.alAbrirProyecto),
        ) {
            Texto("Abrir", texto(12.sp, color = AioColores.TextoSecundario), sinCorte = true)
            AioIcono(AioIconos.i043, AioColores.Apagado, 18.dp)
        }
    }
    Grupo("Respaldo") {
        FilaAjuste(
            AioIconos.Descargar, "Guardar un respaldo", "Todos tus ajustes, temas, biblioteca de juegos y de Música en un solo archivo .zip", linea = true,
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
