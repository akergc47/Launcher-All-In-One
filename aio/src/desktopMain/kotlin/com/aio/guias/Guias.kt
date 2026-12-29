package com.aio.guias

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.toSize
import com.aio.cine.reproductor.ObjetivoFuente

/*
 * Las guías de primera vez: unos pasos que señalan los controles de una pantalla la primera vez que se entra a ella.
 *
 * Para agregar otra: (1) escribe su [Guia] en [Guias], con un paso por control; (2) marca cada control de la pantalla con
 * Modifier.anclaGuia("pantalla.control"); (3) llama a PedirGuia(...) en la pantalla. Lo demás (oscurecer, el aro, la burbuja, los
 * botones, que salga una sola vez y volver a verla desde Configuración › Ayuda) ya lo hace este motor.
 */

/** Un paso. [ancla]: el control que señala (null: una tarjeta al centro). En [texto], lo que va entre ** sale en negritas. */
class PasoGuia(val ancla: String?, val titulo: String, val texto: String)

/** Una guía; [id] es con lo que se recuerda que ya se vio. */
class Guia(val id: String, val pasos: List<PasoGuia>)

/** Las guías de AIO. */
object Guias {
    const val FichaCine = "cine-ficha"
    /** La primera descarga: una línea junto a la notificación, sin oscurecer ni esperar un botón (no debe estorbar). */
    const val AvisoDescarga = "aviso-descarga"
    /** La primera vez que AIO vuelve de un juego: una notificación que dice qué pasó y dónde se cambia. */
    const val ModoJuego = "modo-juego"
    const val AnclaRapidos = "cine-ficha.rapidos"
    const val AnclaReproducir = "cine-ficha.reproducir"

    const val BuscarCine = "cine-buscar"
    const val AnclaTeclado = "cine-buscar.teclado"
    const val AnclaFiltrosCine = "cine-buscar.filtros"

    const val Conexiones = "conexiones"
    const val AnclaConexiones = "conexiones.secciones"

    const val InicioJuegos = "inicio-juegos"
    const val AnclaFiltro = "juegos.filtro"

    /** Todas las que hay (Configuración › Ayuda las vuelve a mostrar). */
    val Todas = listOf(InicioJuegos, BuscarCine, FichaCine, Conexiones)

    /** La del Inicio: las pestañas de Juegos y el filtro con que empieza. */
    fun inicioJuegos(): Guia = Guia(
        InicioJuegos,
        listOf(
            PasoGuia(com.aio.juegos.AnclaPestanas, "Muévete con LB y RB", "Pasa del **Inicio** a **Biblioteca**, **Descubrir**, **Descargas** y **Estadísticas**. Para ir a **Música** o **Cine** abre el **Menú**."),
            PasoGuia(AnclaFiltro, "Solo los instalados", "El Inicio empieza con tus juegos **instalados**. Aquí, o con **Y**, puedes ver todos, los favoritos o los que ocultaste."),
        ),
    )

    /** La de Buscar en Cine: el teclado a un lado de los resultados, y los filtros. */
    fun buscarCine(): Guia = Guia(
        BuscarCine,
        listOf(
            PasoGuia(AnclaTeclado, "Escribe aquí", "Los resultados salen al lado mientras escribes. Pasa del teclado a los resultados con **X**, o con **→** desde la orilla. Para usar tu teclado, sube a la caja y presiona **A**."),
            PasoGuia(AnclaFiltrosCine, "Filtros", "Con **Y** llegas aquí. Mientras buscas, elige **año**, **género** y **calificación**; sin nada escrito, qué catálogo se ve."),
        ),
    )

    /** La del panel «Conexiones rápidas». */
    fun conexiones(): Guia = Guia(
        Conexiones,
        listOf(PasoGuia(AnclaConexiones, "Conexiones rápidas", "Cambia de sección con **LB** y **RB**, o tócalas. Aquí conectas **Bluetooth** y **Wi-Fi**, eliges **pantalla** y ajustas **sonido** y **brillo** sin salir del menú.")),
    )

    /** La de una película o serie. [objetivos]: los botones rápidos como están configurados; [automatica]: Reproducir elige sola la fuente. */
    fun fichaCine(objetivos: List<ObjetivoFuente>, automatica: Boolean): Guia = Guia(
        FichaCine,
        listOf(
            PasoGuia(AnclaRapidos, "Reproducción rápida", "Aquí puedes reproducir de manera rápida en ${objetivos.joinToString(" y ") { "**${it.nombre}**" }}, y en configuraciones puedes modificarlo."),
            PasoGuia(
                AnclaReproducir, "Reproducir",
                "Desde aquí puedes ver todas las fuentes disponibles y elegir la que prefieras." + if (automatica) " Ahora AIO elige sola la mejor: para escoger tú, presiona **X** y luego **Elegir la fuente**." else "",
            ),
            PasoGuia(null, "¡Listo!", "Ya conoces lo básico de Cine. Puedes volver a ver esta guía cuando quieras en **Configuración › Ayuda**."),
        ),
    )
}

/** Qué guía se está viendo, en qué paso va y cuáles ya se vieron. */
class EstadoGuias(private val vistas: () -> Set<String>, private val guardar: (Set<String>) -> Unit) {
    /** false: no sale ninguna sola (en las pruebas que no son de esto). */
    var habilitadas = true
    /** Dónde está cada control anotado, en píxeles de la ventana. */
    internal val anclas = mutableStateMapOf<String, Rect>()
    /** El tamaño de la ventana. */
    internal var ventana by mutableStateOf(Rect.Zero)
    var actual by mutableStateOf<Guia?>(null)
        private set
    var paso by mutableIntStateOf(0)
        private set
    /** Cambia al volver a pedirlas: la pantalla que esté abierta la muestra otra vez. */
    var vuelta by mutableIntStateOf(0)
        private set

    val pasoActual: PasoGuia? get() = actual?.pasos?.getOrNull(paso)

    fun vista(id: String): Boolean = id in vistas()

    private fun aLaVista(ancla: String): Boolean {
        val r = anclas[ancla] ?: return false
        return r.width > 1f && r.height > 1f && (ventana.isEmpty || (r.left >= ventana.left - 1f && r.top >= ventana.top - 1f && r.right <= ventana.right + 1f && r.bottom <= ventana.bottom + 1f))
    }

    /** Muestra [g] si no se ha visto. Los pasos cuyo control no está en la pantalla se saltan; si no queda ninguno que señale algo, no sale (y se intentará la próxima vez). */
    fun pedir(g: Guia): Boolean {
        if (!habilitadas || actual != null || vista(g.id)) return false
        val pasos = g.pasos.filter { it.ancla == null || aLaVista(it.ancla) }
        if (pasos.none { it.ancla != null }) return false
        actual = Guia(g.id, pasos)
        paso = 0
        return true
    }

    /** Una indicación que no es de pasos (no detiene nada) ya se mostró. */
    fun marcarVista(id: String) { if (!vista(id)) guardar(vistas() + id) }

    /** El paso que sigue; en el último, termina. */
    fun siguiente() { val g = actual ?: return; if (paso < g.pasos.lastIndex) paso++ else cerrar() }

    /** Termina (o se omite): no vuelve a salir sola. */
    fun cerrar() { val g = actual ?: return; actual = null; paso = 0; guardar(vistas() + g.id) }

    /** La pantalla de [id] se fue sin terminarla: no cuenta como vista. */
    fun retirar(id: String) { if (actual?.id == id) { actual = null; paso = 0 } }

    /** «Ver guía de nuevo». */
    fun reiniciar() { guardar(emptySet()); vuelta++ }
}

/** Las guías de la ventana (null: no hay). */
val LocalGuias = staticCompositionLocalOf<EstadoGuias?> { null }

/** Este control lo señala una guía con el nombre [ancla]. */
fun Modifier.anclaGuia(ancla: String): Modifier = composed {
    val g = LocalGuias.current ?: return@composed Modifier
    DisposableEffect(g, ancla) { onDispose { g.anclas.remove(ancla) } }
    Modifier.onGloballyPositioned { c ->
        val raiz = c.findRootCoordinates()
        // sin recortar: así se sabe si se sale de la ventana
        val r = Rect(raiz.localPositionOf(c, androidx.compose.ui.geometry.Offset.Zero), raiz.localPositionOf(c, androidx.compose.ui.geometry.Offset(c.size.width.toFloat(), c.size.height.toFloat())))
        g.ventana = Rect(androidx.compose.ui.geometry.Offset.Zero, raiz.size.toSize())
        if (g.anclas[ancla] != r) g.anclas[ancla] = r
    }
}

/** La pantalla tiene la [guia]: sale la primera vez, cuando está [lista] y ya se acomodó. */
@Composable
fun PedirGuia(guia: Guia, lista: Boolean) {
    val g = LocalGuias.current ?: return
    DisposableEffect(g, guia.id) { onDispose { g.retirar(guia.id) } }
    LaunchedEffect(g, guia.id, lista, g.vuelta) {
        if (!lista || !g.habilitadas || g.vista(guia.id)) return@LaunchedEffect
        // que terminen de entrar la página y sus botones
        val inicio = withFrameNanos { it }
        while (withFrameNanos { it } - inicio < EsperaGuiaNs) Unit
        g.pedir(guia)
    }
}

private const val EsperaGuiaNs = 700_000_000L
