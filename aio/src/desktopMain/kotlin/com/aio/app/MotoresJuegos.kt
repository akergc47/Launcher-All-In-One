package com.aio.app

import com.aio.datos.Rutas
import com.aio.juegos.EjecutableJuego
import com.aio.juegos.MotorDescargas
import com.aio.juegos.MotorDescubrir
import com.aio.juegos.MotorJuegos
import com.aio.juegos.appSteam
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.nio.file.Files
import java.nio.file.Path

/**
 * Los motores de Juegos, todos sobre la misma carpeta de datos (Juegos): la biblioteca, el catálogo de Descubrir
 * y la cola de descargas. [enLinea]: false en las pruebas (carpeta temporal, sin buscar en tiendas ni en internet).
 */
internal class MotoresJuegos(raiz: Path, val enLinea: Boolean, proveedor: com.aio.juegos.ProveedorCatalogo = com.aio.juegos.ProveedorReal, proveedorTienda: com.aio.juegos.ProveedorTienda = com.aio.juegos.ProveedorTiendaSteam) {
    val biblioteca = MotorJuegos(raiz)
    val descubrir = MotorDescubrir(raiz, proveedor)
    val descargas = MotorDescargas(raiz, descubrir.almacen)
    /** Los juegos de la tienda que se ven en Descubrir. */
    val tienda = com.aio.juegos.MotorTienda(raiz.resolve("Manifiestos").resolve("tienda"), proveedorTienda)
    /** De dónde salen las bandas sonoras y las imágenes de la página de un juego (las pruebas ponen las suyas, sin red). */
    var fuenteBanda: com.aio.juegos.FuenteBanda = com.aio.juegos.FuenteBandaYouTube
    var proveedorArte: com.aio.juegos.ProveedorArte = com.aio.juegos.ProveedorArteReal
    /** Tus logros de Steam (con tu clave de Steam Web API; sin ella, null). Bloquea: en IO. */
    var fuenteLogros: (com.aio.juegos.motor.Game) -> com.aio.juegos.LogrosJuego? = { g ->
        val clave = com.aio.configuracion.AlmacenClaves.cargar()[com.aio.configuracion.ServicioClave.SteamWeb]?.valor.orEmpty()
        val app = g.appSteam
        if (clave.isBlank() || app == null) null else com.aio.juegos.MotorAmigos.miCuenta()?.let { com.aio.juegos.MotorAmigos.logrosDe(clave, it, app) }
    }
    /** Los logros ya leídos, por juego. */
    internal val logros = androidx.compose.runtime.mutableStateMapOf<String, com.aio.juegos.LogrosJuego>()
    /** ¿Se buscan los parecidos, la banda sonora, los tráileres y las imágenes? (las pruebas lo encienden con sus fuentes). */
    var fichaEnLinea = enLinea
    /** Las bandas sonoras ya buscadas, por juego (null: no se encontró). */
    internal val bandas = androidx.compose.runtime.mutableStateMapOf<String, com.aio.juegos.BandaHallada?>()
    /** Ajustes de Juegos (en el mismo Ajustes.json de la carpeta de datos). */
    val ajustes = com.aio.juegos.motor.GamesSettings(descubrir.almacen)
    /** Configuración › Juegos y Pantalla y sonido › Sonidos y animaciones. */
    val preferencias = com.aio.juegos.PreferenciasJuegos(descubrir.almacen)

    init {
        biblioteca.atajoLossless = { preferencias.atajoLossless }
        com.aio.reproduccion.LosslessScaling.rutaManual = { preferencias.rutaLossless.ifBlank { null } }
        biblioteca.preferencias = preferencias
        biblioteca.arteEnLinea = enLinea
        // una descarga sin instalador (portable o preinstalada) se agrega sola a la biblioteca con su .exe
        descargas.alTerminar = { j ->
            if (j.installer == null && descargas.ajustes.addToLibrary) agregarDescarga(j.id) else if (j.installer != null) {
                descargas.anotar(j.id, "Listo · abre el instalador para terminar")
            }
        }
    }

    /** El .exe del juego de una descarga y lo que ocupa su carpeta. Lee el disco. */
    fun hallarJuego(id: String): Pair<java.nio.file.Path, Long?>? {
        val carpeta = java.nio.file.Paths.get(descargas.trabajos.firstOrNull { it.id == id }?.folder ?: return null)
        val exe = EjecutableJuego.buscar(carpeta) ?: EjecutableJuego.buscar(carpeta, 7) ?: return null
        return exe to tamanoCarpeta(carpeta)
    }

    /** Pone en la biblioteca el juego de una descarga que no necesita instalarse; devuelve su nombre (null: no se reconoció su .exe). */
    fun agregarDescarga(id: String, hallado: Pair<java.nio.file.Path, Long?>? = hallarJuego(id)): String? {
        val j = descargas.trabajos.firstOrNull { it.id == id } ?: return null
        val (exe, tamano) = hallado ?: return null
        val nombre = descargas.nombreJuego(j.title)
        val g = biblioteca.agregar(nombre, exe, esJuego = true)
        // lo que ocupa la carpeta (para «Espacio usado» en Estadísticas)
        tamano?.let { t -> biblioteca.juego(g.id)?.let { biblioteca.actualizar(it.copy(sizeBytes = t)) } }
        descargas.anotar(j.id, "Listo · instalado en ${carpetaCorta(j.folder)}")
        return nombre
    }

    /** Lo último que se supo de «Reducir animaciones sin cargador» (lo pone AppAio cada 15 s): se consulta al componer. */
    var reducirAnimacionesAhora by androidx.compose.runtime.mutableStateOf(false)

    fun iniciar() {
        // «Buscar juegos nuevos al iniciar» (Configuración › Juegos › Tiendas); si no, solo las calificaciones
        biblioteca.iniciar(buscarAlEmpezar = enLinea && preferencias.buscarAlIniciar, calificarAlEmpezar = enLinea, amigosEnLinea = enLinea)
        descargas.iniciar()
        // la caché de imágenes no pasa de su límite (Configuración › Sistema › Almacenamiento)
        val recortar = { kotlin.concurrent.thread(isDaemon = true, name = "cache-imagenes") { recortarImagenes(ajustes.coverCacheMb * 1_048_576L) } }
        recortar()
        if (enLinea) com.aio.ui.Miniaturas.alLlenarse = { recortar() }
    }

    /** Tus fuentes de juegos (los parecidos de la página de un juego y Configuración): leerlas es pesado, así que solo la primera vez que se ven. */
    fun abrirFuentes() = descubrir.iniciar(enLinea)

    fun detener() {
        descargas.detener()
        descubrir.detener()
        biblioteca.detener()
    }

    companion object {
        /** [proveedor]: de dónde salen los datos de Steam y las tiendas (las pruebas ponen uno sin red). */
        fun crear(persistir: Boolean, proveedor: com.aio.juegos.ProveedorCatalogo = com.aio.juegos.ProveedorReal, proveedorTienda: com.aio.juegos.ProveedorTienda = com.aio.juegos.ProveedorTiendaSteam): MotoresJuegos =
            if (persistir) MotoresJuegos(Rutas.datos.toPath().resolve("Juegos"), enLinea = true)
            else MotoresJuegos(Files.createTempDirectory("aio-prueba-juegos"), enLinea = false, proveedor, proveedorTienda)
    }
}

/** La PC está sin cargador (con «Reducir animaciones sin cargador», se quitan las animaciones). */
internal fun MotoresJuegos.reducirAnimaciones(): Boolean =
    preferencias.reducirSinCargador && com.aio.juegos.motor.SystemActions.stats().let { it.batteryPercent != null && it.charging == false }

/** La carpeta «Sonidos» de Juegos (los sonidos tuyos para navegar). */
internal val MotoresJuegos.carpetaSonidos: java.nio.file.Path
    get() = biblioteca.carpetas.root.resolve("Sonidos").also { runCatching { Files.createDirectories(it) } }

/** La carpeta de las imágenes bajadas (portadas de Steam y SteamGridDB que se ven en la app). */
internal val MotoresJuegos.carpetaImagenes: Path get() = biblioteca.carpetas.manifests.resolve("imagenes")

/**
 * Borra las imágenes bajadas más viejas (por última vez usadas) hasta que quepan en [limiteBytes] (0: todas). Las portadas que
 * elegiste ni se borran ni cuentan: antes contaban, y con muchas elegidas la caché se vaciaba en cada arranque. Devuelve lo borrado.
 */
internal fun MotoresJuegos.recortarImagenes(limiteBytes: Long): Long = runCatching {
    val dir = carpetaImagenes
    if (!Files.isDirectory(dir)) return@runCatching 0L
    val archivos = Files.list(dir).use { s -> s.filter { Files.isRegularFile(it) }.toList() }
        .map { Triple(it, runCatching { Files.size(it) }.getOrDefault(0L), runCatching { Files.getLastModifiedTime(it).toMillis() }.getOrDefault(0L)) }
        .sortedBy { it.third }
    var total = archivos.sumOf { it.second }
    var borrado = 0L
    for ((f, tam, _) in archivos) {
        if (total <= limiteBytes) break
        if (runCatching { Files.deleteIfExists(f) }.getOrDefault(false)) { total -= tam; borrado += tam }
    }
    borrado
}.getOrDefault(0L)

/** Lo que ocupan las imágenes bajadas: portadas de Descubrir, pósteres de Cine… (bytes). */
internal fun MotoresJuegos.tamanoImagenes(): Long = if (Files.isDirectory(carpetaImagenes)) tamanoCarpeta(carpetaImagenes) ?: 0L else 0L

/** Bytes de todos los archivos de [carpeta] (null si no se puede leer). */
internal fun tamanoCarpeta(carpeta: Path): Long? = runCatching {
    Files.walk(carpeta).use { s -> s.filter { Files.isRegularFile(it) }.mapToLong { runCatching { Files.size(it) }.getOrDefault(0L) }.sum() }
}.getOrNull()

/** «Juegos\Hades II»: las dos últimas partes de la carpeta. */
internal fun carpetaCorta(carpeta: String): String {
    val p = java.nio.file.Paths.get(carpeta)
    val n = p.nameCount
    return if (n >= 2) "${p.getName(n - 2)}\\${p.getName(n - 1)}" else carpeta
}
