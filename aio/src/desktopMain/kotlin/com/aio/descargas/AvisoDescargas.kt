package com.aio.descargas

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aio.entrada.Boton
import com.aio.juegos.motor.DownloadJob
import com.aio.juegos.motor.DownloadRoute
import com.aio.juegos.motor.DownloadState
import java.util.Locale

/*
 * La notificación de las descargas de juegos: una píldora con la barra verde que acompaña por toda la app hasta que termina. Aquí está
 * lo que muestra y cuándo; cómo se ve, en CapaDescargas.kt, y cómo se conecta con la app, en app/DescargasVivas.kt.
 *
 * Solo mira la cola de MotorDescargas: no cambia cómo ni de dónde se descarga. No dice carpetas, archivos ni enlaces, ni el mensaje de un
 * error (puede traerlos): eso se lee en Descargas.
 */

/** Dónde prefiere verla el usuario. AIO la cambia de lugar sola cuando ahí taparía algo (ver [elegirSitio]). */
enum class LugarDescarga(val titulo: String, val detalle: String) {
    AbajoIzquierda("Abajo a la izquierda", "Junto a las indicaciones de botones, donde no tapa nada"),
    AbajoDerecha("Abajo a la derecha", "Encima de las indicaciones; puede tapar algo de la pantalla"),
    ArribaDerecha("Arriba a la derecha", "Debajo de la música; puede tapar algo de la pantalla"),
}

/**
 * El botón que, mantenido, la oculta y la regresa. Un toque de ese botón sigue haciendo lo de siempre. No están L3, R3, B ni Vista (ya
 * hacen algo mantenidos) ni X (mantenida borra en la búsqueda de Cine).
 */
enum class AtajoDescarga(val titulo: String, val detalle: String, internal val botones: List<Boton>, /** Como se escribe en las indicaciones. */ internal val pista: String?) {
    Menu("Mantener Menú (≡)", "En el teclado, Inicio o F10", listOf(Boton.Menu, Boton.Guia), "Mantener ≡"),
    Y("Mantener Y", "En el teclado, F", listOf(Boton.Y), "Mantener Y"),
    Ninguno("Sin atajo", "Solo con el dedo o el ratón", emptyList(), null),
}

enum class FaseDescarga {
    EnCola, Preparando, Descargando, Revisando, Extrayendo, Pausada, Fallo,
    /** Se abrió en otra app (torrents o el navegador): AIO no sabe cómo va. */
    Afuera, Lista;

    val enMarcha get() = this == Preparando || this == Descargando || this == Revisando || this == Extrayendo
    /** Ya no va a cambiar sola: se puede quitar. */
    val detenida get() = this == Fallo || this == Afuera
}

/** Una descarga como se ve en la notificación. */
data class DescargaVista(
    val id: String, val nombre: String, val fase: FaseDescarga,
    /** De 0 a 1; null: no se sabe cuánto falta. */
    val avance: Float?,
    val porSegundo: Long = 0, val hechos: Long = 0, val total: Long? = null, val faltanSeg: Long? = null,
    val portada: String? = null,
    /** Con [FaseDescarga.Afuera], dónde sigue. */
    val afuera: String = "",
) {
    val detalle: String get() {
        val pct = avance?.let(::porciento)
        return when (fase) {
            FaseDescarga.EnCola -> "En cola" + (pct?.takeIf { avance > 0f }?.let { " · $it" } ?: "")
            FaseDescarga.Preparando -> if (pct != null) "Preparando · $pct" else "Preparando…"
            FaseDescarga.Descargando -> listOfNotNull(
                pct ?: if (hechos > 0) peso(hechos) else "Empezando…", porSegundo.takeIf { it > 0 }?.let(::velocidad), faltanSeg?.let(::falta),
            ).joinToString(" · ")
            FaseDescarga.Revisando -> "Revisando con Defender…"
            FaseDescarga.Extrayendo -> "Extrayendo · ${pct ?: "0 %"}"
            FaseDescarga.Pausada -> "En pausa" + (pct?.let { " · $it" } ?: "")
            FaseDescarga.Fallo -> "No se pudo descargar"
            FaseDescarga.Afuera -> afuera
            FaseDescarga.Lista -> "Descarga completa"
        }
    }

    /** Cuánto lleva para la barra de varias juntas: lo que ya se bajó cuenta completo aunque falte extraerlo. */
    internal val bajado: Float get() = when (fase) {
        FaseDescarga.Revisando, FaseDescarga.Extrayendo, FaseDescarga.Lista -> 1f
        FaseDescarga.Preparando -> 0f
        else -> avance ?: 0f
    }
}

/** Con qué color va la barra. */
enum class TonoDescarga { Avanza, Pausa, Fallo, Lista }

/** Lo que dice la píldora: una descarga, o todas en una. */
data class ResumenDescargas(val titulo: String, val detalle: String, val avance: Float?, val tono: TonoDescarga, val cuantas: Int, val portada: String?)

internal fun porciento(x: Float) = "${(x * 100).toInt().coerceIn(0, 100)} %"
internal fun peso(bytes: Long): String {
    val gb = bytes / 1_073_741_824.0
    return if (gb >= 1) "%.1f GB".format(Locale.US, gb) else "${Math.round(bytes / 1_048_576.0)} MB"
}
internal fun velocidad(bps: Long): String {
    val mb = bps / 1_048_576.0
    return if (mb >= 10) "${Math.round(mb)} MB/s" else if (mb >= 0.1) "%.1f MB/s".format(Locale.US, mb) else "${(bps / 1024).coerceAtLeast(1)} KB/s"
}
internal fun falta(s: Long): String = when {
    s < 60 -> "menos de 1 min"
    s < 3600 -> "${(s + 59) / 60} min"
    s < 48 * 3600 -> "${s / 3600} h ${(s % 3600) / 60} min"
    else -> "${s / 86_400} días"
}

/** Lo que se ve de [j]. [nombre]: el del juego, sin la fuente; [portada]: su imagen, si se conoce. */
internal fun vistaDe(j: DownloadJob, nombre: String, portada: String?): DescargaVista {
    val fase = when (j.state) {
        DownloadState.QUEUED -> FaseDescarga.EnCola
        DownloadState.RESOLVING, DownloadState.IN_SERVICE -> FaseDescarga.Preparando
        DownloadState.DOWNLOADING -> FaseDescarga.Descargando
        DownloadState.SCANNING -> FaseDescarga.Revisando
        DownloadState.EXTRACTING -> FaseDescarga.Extrayendo
        DownloadState.PAUSED -> FaseDescarga.Pausada
        DownloadState.FAILED, DownloadState.CANCELED -> FaseDescarga.Fallo
        DownloadState.HANDED_OFF -> FaseDescarga.Afuera
        DownloadState.DONE -> FaseDescarga.Lista
    }
    val seSabe = j.progress > 0f || (j.bytesTotal ?: 0L) > 0L
    val avance = when (fase) {
        FaseDescarga.Preparando -> j.serviceProgress
        FaseDescarga.Lista, FaseDescarga.Revisando -> 1f
        FaseDescarga.Extrayendo -> j.progress
        FaseDescarga.Afuera -> null
        else -> j.progress.takeIf { seSabe }
    }?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
    val baja = fase == FaseDescarga.Descargando
    return DescargaVista(
        j.id, nombre, fase, avance, if (baja) j.speedBps else 0L, j.bytesDone, j.bytesTotal?.takeIf { it > 0 }, j.etaSeconds.takeIf { baja }, portada,
        afuera = if (j.route == DownloadRoute.BROWSER) "Sigue en tu navegador" else "Sigue en tu app de torrents",
    )
}

/** Todas las [filas] en una sola línea (null: no hay). */
internal fun resumir(filas: List<DescargaVista>): ResumenDescargas? {
    val unica = filas.singleOrNull()
    if (unica != null) return ResumenDescargas(unica.nombre, unica.detalle, unica.avance, tonoDe(filas), 1, unica.portada)
    if (filas.isEmpty()) return null
    // las que cuentan para la barra: las que van, las que esperan y las pausadas
    val cuentan = filas.filterNot { it.fase.detenida }
    val fallaron = filas.count { it.fase == FaseDescarga.Fallo }
    val primera = filas.firstOrNull { it.fase.enMarcha } ?: cuentan.firstOrNull() ?: filas.first()
    val titulo = "${primera.nombre} y ${filas.size - 1} más"
    val nota = if (fallaron > 0) (if (fallaron == 1) "1 falló" else "$fallaron fallaron") else null
    if (cuentan.isEmpty()) return ResumenDescargas(titulo, nota ?: "Siguen fuera de AIO", null, tonoDe(filas), filas.size, primera.portada)
    // por tamaño si se sabe el de todas; si no, cada una pesa igual
    val pesos = cuentan.map { it.total }
    val avance = if (pesos.all { it != null }) (cuentan.sumOf { it.bajado.toDouble() * it.total!! } / pesos.sumOf { it!! }).toFloat() else cuentan.map { it.bajado }.average().toFloat()
    val rapidez = cuentan.sumOf { it.porSegundo }
    val resto = if (rapidez > 0 && pesos.all { it != null }) (cuentan.sumOf { (1.0 - it.bajado) * it.total!! } / rapidez).toLong() else null
    val quietas = cuentan.all { it.fase == FaseDescarga.Pausada }
    val detalle = listOfNotNull("En pausa".takeIf { quietas }, porciento(avance), rapidez.takeIf { it > 0 }?.let(::velocidad), resto?.let(::falta), nota).joinToString(" · ")
    return ResumenDescargas(titulo, detalle, avance, tonoDe(filas), filas.size, primera.portada)
}

private fun tonoDe(filas: List<DescargaVista>): TonoDescarga = when {
    filas.any { it.fase.enMarcha || it.fase == FaseDescarga.EnCola } -> TonoDescarga.Avanza
    filas.any { it.fase == FaseDescarga.Pausada } -> TonoDescarga.Pausa
    filas.any { it.fase == FaseDescarga.Fallo } -> TonoDescarga.Fallo
    else -> TonoDescarga.Pausa
}

/**
 * Qué descargas se están siguiendo y cómo está la notificación. Una descarga entra cuando empieza (o se reanuda, o se reintenta) en esta
 * sesión; lo que quedó en el historial de otros días no la hace salir. [desdeMs]: cuándo se abrió AIO.
 */
class EstadoAvisoDescargas(private val desdeMs: Long = System.currentTimeMillis()) {
    /** Las que se siguen, en el orden de la cola (sin las terminadas). */
    var filas by mutableStateOf<List<DescargaVista>>(emptyList())
        private set
    /** Guardada: solo queda su anillo. */
    var oculta by mutableStateOf(false)
        private set
    /** Con la lista de todas desplegada. */
    var desplegada by mutableStateOf(false)
        private set
    private var porCelebrar by mutableStateOf<List<DescargaVista>>(emptyList())

    /** La que acaba de terminar: se muestra completa un momento ([CelebracionMs]) y luego se va. */
    val celebrando: DescargaVista? get() = porCelebrar.firstOrNull()
    /** Hay algo que mostrar. */
    val hay: Boolean by derivedStateOf { filas.isNotEmpty() || porCelebrar.isNotEmpty() }
    /** Ya nada va a avanzar: guardarla es quitarla. */
    val terminada: Boolean by derivedStateOf { porCelebrar.isEmpty() && filas.isNotEmpty() && filas.all { it.fase.detenida } }
    val resumen: ResumenDescargas? by derivedStateOf {
        celebrando?.let { ResumenDescargas(it.nombre, it.detalle, 1f, TonoDescarga.Lista, 1, it.portada) } ?: resumir(filas)
    }

    private val seguidas = HashSet<String>()
    private val quitadas = HashSet<String>()
    private val listas = HashSet<String>()

    /**
     * Pone al día lo que se ve con la cola. Devuelve cuántas terminaron desde la vez anterior (para el sonido). [activa] false: el aviso
     * está apagado en Configuración; se sigue la cuenta para no celebrar lo viejo al prenderlo.
     */
    internal fun actualizar(trabajos: List<DownloadJob>, activa: Boolean = true, vista: (DownloadJob) -> DescargaVista): Int {
        val nuevas = ArrayList<DescargaVista>()
        val terminadas = ArrayList<DescargaVista>()
        for (j in trabajos) {
            val viva = j.state.active || j.state == DownloadState.QUEUED
            // la que falló o terminó tan rápido que nunca se vio en marcha también cuenta
            val deAhora = viva || (j.createdMs >= desdeMs && j.state != DownloadState.PAUSED)
            if (viva) quitadas -= j.id
            if (deAhora && j.id !in quitadas && seguidas.add(j.id) && viva) oculta = false
            if (j.id !in seguidas) continue
            when (j.state) {
                DownloadState.CANCELED -> seguidas -= j.id
                DownloadState.DONE -> if (listas.add(j.id)) terminadas += vista(j)
                else -> { listas -= j.id; if (j.id !in quitadas) nuevas += vista(j) }
            }
        }
        filas = nuevas
        if (nuevas.isEmpty()) desplegada = false
        if (!activa) { porCelebrar = emptyList(); return 0 }
        if (terminadas.isNotEmpty()) porCelebrar = porCelebrar + terminadas
        return terminadas.size
    }

    /** Ya se vio que terminó: se va por completo (y sigue la siguiente, si hay). */
    fun terminarCelebracion() { porCelebrar = porCelebrar.drop(1) }

    /** El atajo o su botón: la guarda, la regresa o, si ya nada avanza, la quita. */
    fun alternar() {
        desplegada = false
        if (terminada) { filas.forEach { quitadas += it.id }; filas = emptyList(); oculta = false } else oculta = !oculta
    }

    fun desplegar(si: Boolean = !desplegada) { desplegada = si && filas.isNotEmpty(); if (si) oculta = false }

    /** Quita del aviso una que falló o que sigue fuera de AIO (en Descargas se queda). */
    fun quitar(id: String) {
        if (filas.none { it.id == id && it.fase.detenida }) return
        quitadas += id
        filas = filas.filterNot { it.id == id }
        if (filas.isEmpty()) desplegada = false
    }

    /** Lo que hace el atajo ahora, dicho corto. */
    val queHaceElAtajo: String get() = if (terminada) "Quitar aviso" else if (oculta) "Ver descarga" else "Ocultar descarga"

    companion object {
        /** Cuánto se ve la que terminó. */
        const val CelebracionMs = 2_400L
    }
}

// ───────────── Dónde va

/** Medidas de la píldora, en puntos del diseño (1440 de ancho). */
internal object MedidasDescarga {
    const val Ancho = 336f
    const val Alto = 44f
    const val Borde = 24f
    /** Debajo de ella, abajo a la izquierda: queda dentro de la franja de las indicaciones (56). */
    const val Abajo = 6f
    /** Debajo de la etiqueta del mini reproductor (28). */
    const val Arriba = 34f
}

/** Dónde quedó: en qué esquina y a cuánto de sus orillas. */
data class SitioDescarga(val lugar: LugarDescarga, val lado: Float, val alto: Float)

/** Lo que hay en la pantalla que la notificación no debe tapar. */
internal data class EstorbosDescarga(
    /** En la sección Música: abajo está su reproductor, y arriba en la esquina, la ✕ de sus pantallas. */
    val enMusica: Boolean = false,
    val menuLateral: Boolean = false,
    /** El teclado en pantalla: true, arriba; false, abajo; null, cerrado. */
    val tecladoArriba: Boolean? = null,
    /** Cuánto ocupa a la derecha el mini reproductor desplegado (0: no está). */
    val anchoMini: Float = 0f,
    /** La película en imagen en imagen, en los puntos de la ventana de AIO. */
    val ventanita: java.awt.geom.Rectangle2D? = null,
)

/** El lugar preferido o, si ahí taparía algo, el primero que esté libre. [ancho] y [alto]: la ventana en puntos del diseño. */
internal fun elegirSitio(preferido: LugarDescarga, x: EstorbosDescarga, ancho: Float, alto: Float): SitioDescarga {
    val m = MedidasDescarga
    fun sitio(l: LugarDescarga) = when (l) {
        LugarDescarga.AbajoIzquierda -> SitioDescarga(l, m.Borde, m.Abajo)
        LugarDescarga.AbajoDerecha -> SitioDescarga(l, m.Borde, 64f)
        LugarDescarga.ArribaDerecha -> SitioDescarga(l, if (x.anchoMini > 0f) m.Borde + x.anchoMini + 12f else if (x.enMusica) 84f else m.Borde, m.Arriba)
    }
    fun libre(s: SitioDescarga): Boolean {
        val abajo = s.lugar != LugarDescarga.ArribaDerecha
        if (x.enMusica && abajo) return false
        if (x.menuLateral && s.lugar == LugarDescarga.AbajoIzquierda) return false
        if (x.tecladoArriba == !abajo) return false
        val izquierda = if (s.lugar == LugarDescarga.AbajoIzquierda) s.lado else ancho - s.lado - m.Ancho
        val arriba = if (abajo) alto - s.alto - m.Alto else s.alto
        return x.ventanita?.intersects(izquierda.toDouble(), arriba.toDouble(), m.Ancho.toDouble(), m.Alto.toDouble()) != true
    }
    val orden = listOf(preferido, LugarDescarga.AbajoIzquierda, LugarDescarga.ArribaDerecha, LugarDescarga.AbajoDerecha).distinct().map(::sitio)
    return orden.firstOrNull(::libre) ?: orden.first()
}
