package com.aio.avisos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Properties

/*
 * Avisos de AIO: lo que pasa mientras usas AIO (un control que se conecta, una descarga lista, algo que falló en
 * Juegos, Música o Cine). Cada aviso sale un momento abajo a la izquierda (si AIO está al frente) y se queda en el
 * centro de notificaciones (la campana de la barra) hasta que cierras AIO o lo vacías.
 */

/** De dónde viene un aviso: los grupos del centro de notificaciones y lo que se apaga en Configuración › Notificaciones. */
enum class CategoriaAviso(val titulo: String, val explicacion: String) {
    Dispositivos("Dispositivos", "Cuando conectas o desconectas un control"),
    Descargas("Descargas", "Juegos y episodios que terminan de bajar o no se pudieron bajar"),
    Juegos("Juegos", "Un juego que no se pudo abrir o Lossless Scaling que no respondió"),
    Musica("Música", "Playlists importadas y canciones que no se pudieron bajar o reproducir"),
    Cine("Cine", "Lo que avisa el motor de Cine (complementos, servidores, fuentes)"),
    Sistema("Sistema", "Capturas de pantalla y lo que hace el menú rápido"),
}

/** El dibujo del aviso. */
enum class IconoAviso { Control, Descarga, Error, Musica, Cine, Juego, Captura, Info }

/** Un aviso. [momento]: cuándo pasó (ms). [abrir]: a dónde lleva A o un clic en el centro (null: a ningún lado). */
class Aviso(
    val id: Long,
    val categoria: CategoriaAviso,
    val titulo: String,
    val detalle: String,
    val icono: IconoAviso,
    val momento: Long,
    /** Amarillo (batería baja, algo que falló) en lugar del color normal del ícono. */
    val alerta: Boolean = false,
    val abrir: DestinoAviso? = null,
)

/** A dónde lleva un aviso. */
enum class DestinoAviso { DescargasJuegos, DescargasCine, Musica, Cine, Juegos }

/** Cuánto dura un aviso en pantalla (segundos). */
val DuracionesAviso = listOf(4, 6, 10)

/** Configuración › General › Notificaciones (se guarda en aio.properties). */
class AjustesAvisos {
    /** Los avisos salen un momento abajo a la izquierda (si no, solo quedan en el centro). */
    var emergentes by mutableStateOf(true)
    var duracion by mutableIntStateOf(6)
    /** Lo que no se avisa ni se guarda. */
    var apagadas by mutableStateOf<Set<CategoriaAviso>>(emptySet())

    fun leer(p: Properties) {
        emergentes = p.getProperty("avisos.emergentes")?.toBooleanStrictOrNull() ?: true
        duracion = p.getProperty("avisos.duracion")?.toIntOrNull()?.takeIf { it in DuracionesAviso } ?: 6
        apagadas = p.getProperty("avisos.apagadas").orEmpty().split(',').mapNotNull { n -> CategoriaAviso.entries.find { it.name == n } }.toSet()
    }

    fun escribir(p: Properties) {
        p.setProperty("avisos.emergentes", emergentes.toString())
        p.setProperty("avisos.duracion", duracion.toString())
        p.setProperty("avisos.apagadas", apagadas.joinToString(",") { it.name })
    }
}

/**
 * Recibe los avisos de todo AIO. [historial]: los de esta sesión (el más nuevo primero); [enPantalla]: los que se ven
 * ahora abajo a la izquierda. [alFrente]: AIO está al frente (si no, el aviso solo queda en el centro). [reloj]: la hora
 * (en las pruebas, fija).
 */
class ServicioAvisos(
    val ajustes: AjustesAvisos = AjustesAvisos(),
    private val alFrente: () -> Boolean = { true },
    private val reloj: () -> Long = System::currentTimeMillis,
) {
    val historial = mutableStateListOf<Aviso>()
    val enPantalla = mutableStateListOf<Aviso>()
    /** Avisos que llegaron sin que se viera el centro (el punto de la campana). */
    var sinLeer by mutableIntStateOf(0)
        private set
    private var siguienteId = 1L

    /** Manda un aviso; null si su categoría está apagada. */
    fun mandar(
        categoria: CategoriaAviso,
        titulo: String,
        detalle: String = "",
        icono: IconoAviso = IconoAviso.Info,
        alerta: Boolean = false,
        abrir: DestinoAviso? = null,
        /** false: no sale abajo (la pantalla de donde viene ya lo muestra), solo queda en el centro. */
        emergente: Boolean = true,
    ): Aviso? {
        if (categoria in ajustes.apagadas) return null
        val a = Aviso(siguienteId++, categoria, titulo, detalle, icono, reloj(), alerta, abrir)
        historial.add(0, a)
        while (historial.size > MaxHistorial) historial.removeAt(historial.lastIndex)
        sinLeer++
        if (emergente && ajustes.emergentes && alFrente()) {
            enPantalla.add(a)
            while (enPantalla.size > MaxEnPantalla) enPantalla.removeAt(0)
        }
        return a
    }

    fun quitarDePantalla(a: Aviso) { enPantalla.remove(a) }

    fun vaciar() {
        historial.clear()
        enPantalla.clear()
        sinLeer = 0
    }

    fun marcarLeidos() { sinLeer = 0 }

    /** «ahora», «hace 12 min», «hace 2 h». */
    fun hace(a: Aviso): String = textoHace(reloj() - a.momento)

    private companion object {
        const val MaxHistorial = 100
        const val MaxEnPantalla = 4
    }
}

/** «ahora», «hace 12 min», «hace 1 h». */
fun textoHace(ms: Long): String {
    val min = ms / 60_000
    return when {
        min < 1 -> "ahora"
        min < 60 -> "hace $min min"
        else -> "hace ${min / 60} h"
    }
}

/** El servicio de avisos de AIO (en las capturas no hay: nadie avisa nada). */
val LocalAvisos = staticCompositionLocalOf<ServicioAvisos?> { null }
